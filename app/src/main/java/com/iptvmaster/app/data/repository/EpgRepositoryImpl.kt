package com.iptvmaster.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.common.runCatchingAppResult
import com.iptvmaster.app.core.database.AppDatabase
import com.iptvmaster.app.core.database.dao.EpgDao
import com.iptvmaster.app.core.database.dao.ProfileDao
import com.iptvmaster.app.core.network.XtreamApiService
import com.iptvmaster.app.core.network.XtreamUrlBuilder
import com.iptvmaster.app.core.network.parser.XmltvParser
import com.iptvmaster.app.data.mapper.toDomain
import com.iptvmaster.app.data.mapper.toEntity
import com.iptvmaster.app.domain.model.EpgProgram
import com.iptvmaster.app.domain.model.ProfileType
import com.iptvmaster.app.domain.repository.EpgRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class EpgRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val profileDao: ProfileDao,
    private val epgDao: EpgDao,
    private val apiService: XtreamApiService,
    private val xmltvParser: XmltvParser,
    private val dispatchers: DispatcherProvider,
) : EpgRepository {

    private val syncMutex = Mutex()

    override fun observeProgramsForChannel(
        profileId: Long,
        epgChannelId: String,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgram>> =
        epgDao.observeProgramsForChannel(profileId, epgChannelId, fromMs, toMs)
            .map { list -> list.map { it.toDomain() } }

    override fun observeProgramsInWindow(
        profileId: Long,
        epgChannelIds: List<String>,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgram>> {
        if (epgChannelIds.isEmpty()) return flowOf(emptyList())
        if (epgChannelIds.size > 500) {
            return observeAllProgramsInWindow(profileId, fromMs, toMs)
        }
        return epgDao.observeProgramsInWindow(profileId, epgChannelIds, fromMs, toMs)
            .map { list -> list.map { it.toDomain() } }
    }

    override fun observeAllProgramsInWindow(
        profileId: Long,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgram>> =
        epgDao.observeAllProgramsInWindow(profileId, fromMs, toMs)
            .map { list -> list.map { it.toDomain() } }

    override suspend fun getCurrentAndNext(
        profileId: Long,
        epgChannelId: String,
        nowMs: Long,
    ): List<EpgProgram> = withContext(dispatchers.io) {
        epgDao.getCurrentAndNextForChannel(profileId, epgChannelId, nowMs)
            .map { it.toDomain() }
    }

    override suspend fun refreshShortEpg(
        profileId: Long,
        streamId: Long,
        epgChannelId: String,
        limit: Int,
    ): AppResult<List<EpgProgram>> = withContext(dispatchers.io) {
        runCatchingAppResult {
            val profile = profileDao.getById(profileId)?.toDomain()
                ?: error("Profile $profileId not found")
            val fallbackChannel = epgChannelId.ifBlank { streamId.toString() }
            if (profile.type != ProfileType.XTREAM) {
                return@runCatchingAppResult epgDao.getCurrentAndNextForChannel(
                    profileId = profileId,
                    epgChannelId = fallbackChannel,
                    nowMs = System.currentTimeMillis(),
                ).map { it.toDomain() }
            }

            val response = apiService.getShortEpg(
                playerApiUrl = XtreamUrlBuilder.playerApiUrl(profile.serverUrl),
                username = profile.username,
                password = profile.password,
                streamId = streamId,
                limit = limit,
            )
            val entities = response.epgListings.mapNotNull { dto ->
                dto.toEntity(profileId = profileId, fallbackChannelId = fallbackChannel)
                    ?.copy(epgChannelId = fallbackChannel)
            }
            if (entities.isNotEmpty()) {
                epgDao.replaceForChannel(profileId, fallbackChannel, entities)
            }
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getMaxEndTimeMs(profileId: Long): Long? = withContext(dispatchers.io) {
        epgDao.getMaxEndTimeMs(profileId)
    }

    override suspend fun syncXmltv(profileId: Long): AppResult<Int> = withContext(dispatchers.io) {
        syncMutex.withLock {
            runCatchingAppResult {
                val profile = profileDao.getById(profileId)?.toDomain()
                    ?: error("Profile $profileId not found")
                val xmltvUrl = profile.xmltvUrl.takeIf { it.isNotBlank() }
                    ?: if (profile.type == ProfileType.XTREAM) {
                        XtreamUrlBuilder.xmltvUrl(profile.serverUrl, profile.username, profile.password)
                    } else {
                        error("No XMLTV URL configured for this profile")
                    }

                val tempFile = File.createTempFile("xmltv_${profileId}_", ".tmp", context.cacheDir)
                try {
                    // Download to cacheDir first so the SQLite write transaction is only held during local parsing.
                    val responseBody = apiService.downloadStreaming(xmltvUrl)
                    responseBody.use { body ->
                        body.byteStream().use { input ->
                            FileOutputStream(tempFile).use { output ->
                                input.copyTo(output, bufferSize = 16 * 1024)
                            }
                        }
                    }

                    var clearedExisting = false
                    val parsedCount = FileInputStream(tempFile).use { raw ->
                        unwrapGzipIfNeeded(raw).use { stream ->
                            database.withTransaction {
                                xmltvParser.parseStreaming(
                                    profileId = profileId,
                                    inputStream = stream,
                                    batchSize = 500,
                                    onBatch = { batch ->
                                        if (!clearedExisting) {
                                            epgDao.deleteByProfile(profileId)
                                            clearedExisting = true
                                        }
                                        epgDao.insertBatch(batch)
                                    },
                                )
                            }
                        }
                    }
                    if (parsedCount > 0) {
                        profileDao.updateLastEpgSync(profileId, System.currentTimeMillis())
                    }
                    parsedCount
                } finally {
                    tempFile.delete()
                }
            }
        }
    }

    private fun unwrapGzipIfNeeded(raw: InputStream): InputStream {
        val buffered = BufferedInputStream(raw, 8 * 1024)
        buffered.mark(2)
        val b0 = buffered.read()
        val b1 = buffered.read()
        buffered.reset()
        return if (b0 == 0x1F && b1 == 0x8B) GZIPInputStream(buffered) else buffered
    }
}
