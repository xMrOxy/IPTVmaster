package com.iptvmaster.app.data.repository

import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.common.runCatchingAppResult
import com.iptvmaster.app.core.database.dao.ProfileDao
import com.iptvmaster.app.core.database.entity.ProfileEntity
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.network.XtreamApiService
import com.iptvmaster.app.core.network.XtreamUrlBuilder
import com.iptvmaster.app.data.mapper.toDomain
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.ProfileType
import com.iptvmaster.app.domain.repository.ProfileRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class ProfileRepositoryImpl @Inject constructor(
    private val profileDao: ProfileDao,
    private val preferences: UserPreferencesDataStore,
    private val apiService: XtreamApiService,
    private val dispatchers: DispatcherProvider,
) : ProfileRepository {

    override fun observeProfiles(): Flow<List<Profile>> =
        profileDao.observeAll().map { list -> list.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActiveProfile(): Flow<Profile?> =
        preferences.activeProfileId.flatMapLatest { id ->
            if (id == null) {
                flowOf(null)
            } else {
                profileDao.observeById(id).map { it?.toDomain() }
            }
        }

    override suspend fun getActiveProfile(): Profile? = withContext(dispatchers.io) {
        val activeId = preferences.activeProfileId.firstOrNull() ?: return@withContext null
        profileDao.getById(activeId)?.toDomain()
    }

    override suspend fun getProfileById(profileId: Long): Profile? = withContext(dispatchers.io) {
        profileDao.getById(profileId)?.toDomain()
    }

    override suspend fun setActiveProfile(profileId: Long) {
        preferences.setActiveProfileId(profileId)
    }

    override suspend fun loginXtream(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String,
    ): AppResult<Profile> = withContext(dispatchers.io) {
        runCatchingAppResult {
            val normalizedUrl = XtreamUrlBuilder.normalizeServerBaseUrl(serverUrl)
            require(normalizedUrl.isNotBlank()) { "Server URL is required" }
            require(username.isNotBlank()) { "Username is required" }
            require(password.isNotBlank()) { "Password is required" }

            val authUrl = XtreamUrlBuilder.playerApiUrl(normalizedUrl)
            val response = try {
                apiService.authenticate(
                    playerApiUrl = authUrl,
                    username = username.trim(),
                    password = password.trim(),
                )
            } catch (e: retrofit2.HttpException) {
                if (e.code() == 429) {
                    val isItalian = AppLanguage.fromCode(preferences.currentAppLanguageCode())
                        .resolveLocale(java.util.Locale.getDefault()).language == "it"
                    error(
                        if (isItalian) {
                            "Troppe richieste al server (HTTP 429). Attendi circa 1 minuto e riprova."
                        } else {
                            "Too many requests to the server (HTTP 429). Please wait about 1 minute and try again."
                        },
                    )
                }
                throw e
            }
            val userInfo = response.userInfo
                ?: error("Invalid server response: missing user_info")

            if (userInfo.auth != 1) {
                error(userInfo.message?.takeIf { it.isNotBlank() } ?: "Authentication failed")
            }

            val now = System.currentTimeMillis()
            val entity = ProfileEntity(
                name = profileName.trim().ifBlank { username.trim() },
                type = ProfileType.XTREAM.name,
                serverUrl = normalizedUrl,
                username = username.trim(),
                password = password.trim(),
                xmltvUrl = XtreamUrlBuilder.xmltvUrl(normalizedUrl, username, password),
                accountStatus = userInfo.status.orEmpty(),
                expDateEpochSec = userInfo.expDate?.trim()?.toLongOrNull(),
                maxConnections = userInfo.maxConnections,
                createdAtMs = now,
            )
            val newId = profileDao.saveProfile(entity)
            preferences.setActiveProfileId(newId)
            entity.copy(id = newId).toDomain()
        }
    }

    override suspend fun saveM3uProfile(
        profileName: String,
        m3uUrl: String,
        xmltvUrl: String,
    ): AppResult<Profile> = withContext(dispatchers.io) {
        runCatchingAppResult {
            val cleanUrl = m3uUrl.trim()
            require(cleanUrl.startsWith("http://", ignoreCase = true) ||
                cleanUrl.startsWith("https://", ignoreCase = true)
            ) {
                "Valid HTTP/HTTPS M3U URL is required"
            }

            val now = System.currentTimeMillis()
            val entity = ProfileEntity(
                name = profileName.trim().ifBlank { "M3U Playlist" },
                type = ProfileType.M3U.name,
                m3uUrl = cleanUrl,
                xmltvUrl = xmltvUrl.trim(),
                accountStatus = "Active",
                createdAtMs = now,
            )
            val newId = profileDao.saveProfile(entity)
            preferences.setActiveProfileId(newId)
            entity.copy(id = newId).toDomain()
        }
    }

    override suspend fun deleteProfile(profileId: Long) {
        withContext(dispatchers.io) {
            val currentActive = preferences.activeProfileId.firstOrNull()
            profileDao.deleteById(profileId)
            if (currentActive == profileId) {
                val remaining = profileDao.observeAll().firstOrNull().orEmpty()
                preferences.setActiveProfileId(remaining.firstOrNull()?.id)
            }
        }
    }
}
