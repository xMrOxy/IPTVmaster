package com.iptvmaster.app.domain.usecase

import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.SeriesItem
import com.iptvmaster.app.domain.model.VodItem
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class SearchResults(
    val channels: List<Channel> = emptyList(),
    val vods: List<VodItem> = emptyList(),
    val series: List<SeriesItem> = emptyList(),
) {
    val isEmpty: Boolean
        get() = channels.isEmpty() && vods.isEmpty() && series.isEmpty()
}

class LoginAndSyncXtreamUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
) {
    suspend operator fun invoke(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String,
    ): AppResult<Profile> {
        val previousActiveProfileId = profileRepository.getActiveProfile()?.id
        val loginResult = profileRepository.loginXtream(
            profileName = profileName,
            serverUrl = serverUrl,
            username = username,
            password = password,
        )
        if (loginResult is AppResult.Success) {
            val syncResult = catalogRepository.syncProfile(loginResult.data.id)
            if (syncResult is AppResult.Error) {
                if (previousActiveProfileId != null) {
                    profileRepository.setActiveProfile(previousActiveProfileId)
                }
                profileRepository.deleteProfile(loginResult.data.id)
                return syncResult
            }
        }
        return loginResult
    }
}

class SaveAndSyncM3uUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
) {
    suspend operator fun invoke(
        profileName: String,
        m3uUrl: String,
        xmltvUrl: String = "",
    ): AppResult<Profile> {
        val previousActiveProfileId = profileRepository.getActiveProfile()?.id
        val saveResult = profileRepository.saveM3uProfile(
            profileName = profileName,
            m3uUrl = m3uUrl,
            xmltvUrl = xmltvUrl,
        )
        if (saveResult is AppResult.Success) {
            val syncResult = catalogRepository.syncProfile(saveResult.data.id)
            if (syncResult is AppResult.Error) {
                if (previousActiveProfileId != null) {
                    profileRepository.setActiveProfile(previousActiveProfileId)
                }
                profileRepository.deleteProfile(saveResult.data.id)
                return syncResult
            }
        }
        return saveResult
    }
}

class SearchCatalogUseCase @Inject constructor(
    private val catalogRepository: CatalogRepository,
) {
    operator fun invoke(profileId: Long, query: String): Flow<SearchResults> {
        val trimmed = query.trim()
        return combine(
            catalogRepository.searchChannels(profileId, trimmed),
            catalogRepository.searchVods(profileId, trimmed),
            catalogRepository.searchSeries(profileId, trimmed),
        ) { channels, vods, series ->
            SearchResults(channels = channels, vods = vods, series = series)
        }
    }
}
