package com.iptvmaster.app.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.common.runCatchingAppResult
import com.iptvmaster.app.core.database.AppDatabase
import com.iptvmaster.app.core.database.dao.CategoryDao
import com.iptvmaster.app.core.database.dao.ChannelDao
import com.iptvmaster.app.core.database.dao.EpisodeDao
import com.iptvmaster.app.core.database.dao.ProfileDao
import com.iptvmaster.app.core.database.dao.SeriesDao
import com.iptvmaster.app.core.database.dao.VodDao
import com.iptvmaster.app.core.database.entity.CategoryEntity
import com.iptvmaster.app.core.database.entity.ChannelEntity
import com.iptvmaster.app.core.database.entity.EpisodeEntity
import com.iptvmaster.app.core.database.entity.SeriesEntity
import com.iptvmaster.app.core.database.entity.VodEntity
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.network.XtreamApiService
import com.iptvmaster.app.core.network.XtreamUrlBuilder
import com.iptvmaster.app.core.network.parser.M3uParser
import com.iptvmaster.app.data.mapper.toDomain
import com.iptvmaster.app.data.mapper.toEntity
import com.iptvmaster.app.data.mapper.toSeasonsJson
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.Episode
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.ProfileType
import com.iptvmaster.app.domain.model.SeasonInfo
import com.iptvmaster.app.domain.model.SeriesItem
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.domain.model.VodItem
import com.iptvmaster.app.domain.repository.CatalogRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

@Singleton
class CatalogRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val profileDao: ProfileDao,
    private val categoryDao: CategoryDao,
    private val channelDao: ChannelDao,
    private val vodDao: VodDao,
    private val seriesDao: SeriesDao,
    private val episodeDao: EpisodeDao,
    private val apiService: XtreamApiService,
    private val m3uParser: M3uParser,
    private val preferences: UserPreferencesDataStore,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : CatalogRepository {

    private val syncScope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val syncMutex = Mutex()
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    override val syncState: Flow<SyncState> = _syncState.asStateFlow()

    override suspend fun syncProfile(profileId: Long): AppResult<Unit> = syncScope.async {
        syncMutex.withLock {
            val result = runCatchingAppResult {
                val profile = profileDao.getById(profileId)?.toDomain()
                    ?: error("Profile $profileId not found")

                when (profile.type) {
                    ProfileType.XTREAM -> syncXtream(profile)
                    ProfileType.M3U -> syncM3u(profile, targetType = null)
                }
                profileDao.updateLastSync(profileId, System.currentTimeMillis())
            }
            if (result is AppResult.Error) {
                _syncState.value = SyncState.Error(result.message)
            }
            result
        }
    }.await()

    override suspend fun syncSection(profileId: Long, mediaType: MediaType): AppResult<Unit> = syncScope.async {
        syncMutex.withLock {
            val result = runCatchingAppResult {
                val profile = profileDao.getById(profileId)?.toDomain()
                    ?: error("Profile $profileId not found")

                when (profile.type) {
                    ProfileType.XTREAM -> syncXtreamSingleSection(profile, mediaType)
                    ProfileType.M3U -> syncM3u(profile, targetType = mediaType)
                }
                val now = System.currentTimeMillis()
                when (mediaType) {
                    MediaType.LIVE -> profileDao.updateLastLiveSync(profileId, now)
                    MediaType.VOD -> profileDao.updateLastVodSync(profileId, now)
                    MediaType.SERIES -> profileDao.updateLastSeriesSync(profileId, now)
                }
            }
            if (result is AppResult.Error) {
                _syncState.value = SyncState.Error(result.message)
            }
            result
        }
    }.await()

    private suspend fun syncXtreamSingleSection(profile: Profile, mediaType: MediaType) {
        val playerApiUrl = XtreamUrlBuilder.playerApiUrl(profile.serverUrl)
        val liveFormat = preferences.preferredLiveFormat.firstOrNull() ?: "m3u8"

        val (catAction, stageCats, stageItems) = when (mediaType) {
            MediaType.LIVE -> Triple("get_live_categories", "Fetching Live TV categories...", "Syncing Live TV channels...")
            MediaType.VOD -> Triple("get_vod_categories", "Fetching Movie categories...", "Syncing Movies (VOD)...")
            MediaType.SERIES -> Triple("get_series_categories", "Fetching Series categories...", "Syncing TV Series...")
        }

        _syncState.value = SyncState.InProgress(stageCats, 0.2f, targetType = mediaType)
        val cats = retryWithBackoff {
            apiService.getCategories(playerApiUrl, profile.username, profile.password, catAction)
        }.getOrDefault(emptyList())
        if (cats.isNotEmpty()) {
            categoryDao.replaceByProfileAndType(
                profileId = profile.id,
                type = mediaType.name,
                categories = cats.mapIndexed { idx, dto -> dto.toEntity(profile.id, mediaType, idx) },
            )
        }

        delay(250L)
        _syncState.value = SyncState.InProgress(stageItems, 0.55f, targetType = mediaType)
        val count = when (mediaType) {
            MediaType.LIVE -> {
                val res = retryWithBackoff {
                    apiService.getLiveStreams(playerApiUrl, profile.username, profile.password)
                }
                val dtos = res.getOrThrow()
                channelDao.replaceAll(
                    profile.id,
                    dtos.map { it.toEntity(profile.id, profile.serverUrl, profile.username, profile.password, liveFormat) },
                )
                dtos.size
            }
            MediaType.VOD -> {
                val res = retryWithBackoff {
                    apiService.getVodStreams(playerApiUrl, profile.username, profile.password)
                }
                val dtos = res.getOrThrow()
                vodDao.replaceAll(
                    profile.id,
                    dtos.map { it.toEntity(profile.id, profile.serverUrl, profile.username, profile.password) },
                )
                dtos.size
            }
            MediaType.SERIES -> {
                val res = retryWithBackoff {
                    apiService.getSeries(playerApiUrl, profile.username, profile.password)
                }
                val dtos = res.getOrThrow()
                seriesDao.replaceAll(profile.id, dtos.map { it.toEntity(profile.id) })
                dtos.size
            }
        }

        _syncState.value = SyncState.Completed(
            channelsCount = if (mediaType == MediaType.LIVE) count else channelDao.countByProfile(profile.id),
            vodsCount = if (mediaType == MediaType.VOD) count else vodDao.countByProfile(profile.id),
            seriesCount = if (mediaType == MediaType.SERIES) count else seriesDao.countByProfile(profile.id),
        )
    }

    private suspend fun syncXtream(profile: Profile) {
        val playerApiUrl = XtreamUrlBuilder.playerApiUrl(profile.serverUrl)
        val liveFormat = preferences.preferredLiveFormat.firstOrNull() ?: "m3u8"

        _syncState.value = SyncState.InProgress("Fetching categories...", 0.1f)
        val liveCats = retryWithBackoff {
            apiService.getCategories(playerApiUrl, profile.username, profile.password, "get_live_categories")
        }.getOrDefault(emptyList())
        delay(300L)
        val vodCats = retryWithBackoff {
            apiService.getCategories(playerApiUrl, profile.username, profile.password, "get_vod_categories")
        }.getOrDefault(emptyList())
        delay(300L)
        val seriesCats = retryWithBackoff {
            apiService.getCategories(playerApiUrl, profile.username, profile.password, "get_series_categories")
        }.getOrDefault(emptyList())

        val allCategories = buildList {
            liveCats.forEachIndexed { idx, dto -> add(dto.toEntity(profile.id, MediaType.LIVE, idx)) }
            vodCats.forEachIndexed { idx, dto -> add(dto.toEntity(profile.id, MediaType.VOD, idx)) }
            seriesCats.forEachIndexed { idx, dto -> add(dto.toEntity(profile.id, MediaType.SERIES, idx)) }
        }
        if (allCategories.isNotEmpty()) {
            categoryDao.replaceAllForProfile(profile.id, allCategories)
        }

        delay(350L)
        _syncState.value = SyncState.InProgress("Syncing Live TV channels...", 0.3f)
        val liveResult = retryWithBackoff {
            apiService.getLiveStreams(playerApiUrl, profile.username, profile.password)
        }
        val liveDtos = liveResult.getOrNull()
        if (liveDtos != null) {
            val channelEntities = liveDtos.map { dto ->
                dto.toEntity(
                    profileId = profile.id,
                    serverUrl = profile.serverUrl,
                    username = profile.username,
                    password = profile.password,
                    preferredFormat = liveFormat,
                )
            }
            channelDao.replaceAll(profile.id, channelEntities)
        }

        delay(350L)
        val currentChannelsCount = liveDtos?.size ?: channelDao.countByProfile(profile.id)
        _syncState.value = SyncState.InProgress("Syncing Movies (VOD)...", 0.6f, currentChannelsCount)
        val vodResult = retryWithBackoff {
            apiService.getVodStreams(playerApiUrl, profile.username, profile.password)
        }
        val vodDtos = vodResult.getOrNull()
        if (vodDtos != null) {
            val vodEntities = vodDtos.map { dto ->
                dto.toEntity(
                    profileId = profile.id,
                    serverUrl = profile.serverUrl,
                    username = profile.username,
                    password = profile.password,
                )
            }
            vodDao.replaceAll(profile.id, vodEntities)
        }

        delay(350L)
        val currentVodsCount = vodDtos?.size ?: vodDao.countByProfile(profile.id)
        _syncState.value = SyncState.InProgress(
            "Syncing TV Series...",
            0.85f,
            currentChannelsCount + currentVodsCount,
        )
        val seriesResult = retryWithBackoff {
            apiService.getSeries(playerApiUrl, profile.username, profile.password)
        }
        val seriesDtos = seriesResult.getOrNull()
        if (seriesDtos != null) {
            val seriesEntities = seriesDtos.map { it.toEntity(profile.id) }
            seriesDao.replaceAll(profile.id, seriesEntities)
        }

        if (liveResult.isFailure && vodResult.isFailure && seriesResult.isFailure) {
            val err = liveResult.exceptionOrNull() ?: vodResult.exceptionOrNull() ?: seriesResult.exceptionOrNull()
            throw err ?: IllegalStateException("Sync failed")
        }

        _syncState.value = SyncState.Completed(
            channelsCount = currentChannelsCount,
            vodsCount = currentVodsCount,
            seriesCount = seriesDtos?.size ?: seriesDao.countByProfile(profile.id),
        )
    }

    private suspend fun syncM3u(profile: Profile, targetType: MediaType?) {
        _syncState.value = SyncState.InProgress("Downloading M3U playlist...", 0.1f, targetType = targetType)
        val responseBody = apiService.downloadStreaming(profile.m3uUrl)

        val liveCategories = linkedMapOf<String, CategoryEntity>()
        val vodCategories = linkedMapOf<String, CategoryEntity>()
        val seriesCategories = linkedMapOf<String, CategoryEntity>()
        var clearedExisting = false
        var channelsCount = 0
        var vodsCount = 0
        var seriesCount = 0

        responseBody.use { body ->
            body.byteStream().use { stream ->
                // Wrap delete + batch inserts in one transaction so mid-stream failures roll back.
                database.withTransaction {
                    m3uParser.parseStreaming(
                        inputStream = stream,
                        batchSize = 500,
                        onHeaderXmltvUrl = { detectedXmltv ->
                            if (profile.xmltvUrl.isBlank()) {
                                val current = profileDao.getById(profile.id)
                                if (current != null) {
                                    profileDao.update(current.copy(xmltvUrl = detectedXmltv))
                                }
                            }
                        },
                        onBatch = { entries ->
                            if (!clearedExisting) {
                                channelDao.deleteByProfile(profile.id)
                                vodDao.deleteByProfile(profile.id)
                                seriesDao.deleteByProfile(profile.id)
                                episodeDao.deleteByProfile(profile.id)
                                categoryDao.deleteByProfile(profile.id)
                                clearedExisting = true
                            }

                            val channels = ArrayList<ChannelEntity>()
                            val vods = ArrayList<VodEntity>()
                            val series = ArrayList<SeriesEntity>()
                            val episodes = ArrayList<EpisodeEntity>()
                            val newCategories = ArrayList<CategoryEntity>()

                            for (entry in entries) {
                                val catId = entry.groupTitle
                                when (entry.mediaType) {
                                    MediaType.LIVE -> {
                                        if (catId !in liveCategories) {
                                            val cat = CategoryEntity(catId, profile.id, MediaType.LIVE.name, catId, liveCategories.size)
                                            liveCategories[catId] = cat
                                            newCategories.add(cat)
                                        }
                                        channels.add(
                                            ChannelEntity(
                                                id = entry.id,
                                                profileId = profile.id,
                                                num = entry.num,
                                                name = entry.name,
                                                streamUrl = entry.streamUrl,
                                                logoUrl = entry.logoUrl,
                                                categoryId = catId,
                                                epgChannelId = entry.tvgId,
                                            ),
                                        )
                                    }

                                    MediaType.VOD -> {
                                        if (catId !in vodCategories) {
                                            val cat = CategoryEntity(catId, profile.id, MediaType.VOD.name, catId, vodCategories.size)
                                            vodCategories[catId] = cat
                                            newCategories.add(cat)
                                        }
                                        vods.add(
                                            VodEntity(
                                                id = entry.id,
                                                profileId = profile.id,
                                                num = entry.num,
                                                name = entry.name,
                                                streamUrl = entry.streamUrl,
                                                posterUrl = entry.logoUrl,
                                                categoryId = catId,
                                                containerExtension = entry.containerExtension,
                                            ),
                                        )
                                    }

                                    MediaType.SERIES -> {
                                        if (catId !in seriesCategories) {
                                            val cat = CategoryEntity(catId, profile.id, MediaType.SERIES.name, catId, seriesCategories.size)
                                            seriesCategories[catId] = cat
                                            newCategories.add(cat)
                                        }
                                        series.add(
                                            SeriesEntity(
                                                id = entry.id,
                                                profileId = profile.id,
                                                num = entry.num,
                                                name = entry.name,
                                                coverUrl = entry.logoUrl,
                                                categoryId = catId,
                                            ),
                                        )
                                        episodes.add(
                                            EpisodeEntity(
                                                id = entry.id,
                                                profileId = profile.id,
                                                seriesId = entry.id,
                                                seasonNumber = 1,
                                                episodeNumber = 1,
                                                title = entry.name,
                                                streamUrl = entry.streamUrl,
                                                coverUrl = entry.logoUrl,
                                                containerExtension = entry.containerExtension,
                                            ),
                                        )
                                    }
                                }
                            }

                            if (newCategories.isNotEmpty()) {
                                categoryDao.insertAll(newCategories)
                            }
                            if (channels.isNotEmpty()) {
                                channelDao.insertBatch(channels)
                                channelsCount += channels.size
                            }
                            if (vods.isNotEmpty()) {
                                vodDao.insertBatch(vods)
                                vodsCount += vods.size
                            }
                            if (series.isNotEmpty()) {
                                seriesDao.insertBatch(series)
                                episodeDao.insertBatch(episodes)
                                seriesCount += series.size
                            }

                            val total = channelsCount + vodsCount + seriesCount
                            _syncState.value = SyncState.InProgress(
                                stage = "Parsed $total items...",
                                progress = 0.65f,
                                itemsProcessed = total,
                                targetType = targetType,
                            )
                        },
                    )
                }
            }
        }

        if (channelsCount + vodsCount + seriesCount == 0) {
            error("M3U playlist is empty or invalid")
        }

        _syncState.value = SyncState.Completed(
            channelsCount = channelsCount,
            vodsCount = vodsCount,
            seriesCount = seriesCount,
        )
    }

    override fun observeCategories(profileId: Long, type: MediaType): Flow<List<Category>> =
        categoryDao.observeByType(profileId, type.name).map { list -> list.map { it.toDomain() } }

    override fun observeChannelsPaged(profileId: Long, categoryId: String?): Flow<PagingData<Channel>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
            channelDao.pagingSource(profileId, categoryId)
        }.flow.map { pagingData -> pagingData.map { it.toDomain() } }

    override fun observeChannelsByCategory(profileId: Long, categoryId: String?): Flow<List<Channel>> =
        channelDao.observeByProfileAndCategory(profileId, categoryId).map { list -> list.map { it.toDomain() } }

    override fun observeTopChannels(profileId: Long, limit: Int): Flow<List<Channel>> =
        channelDao.observeTop(profileId, limit).map { list -> list.map { it.toDomain() } }

    override fun observeFavoriteChannels(profileId: Long): Flow<List<Channel>> =
        channelDao.observeFavoriteChannels(profileId).map { list -> list.map { it.toDomain() } }

    override suspend fun getChannelById(profileId: Long, channelId: Long): Channel? =
        withContext(dispatchers.io) {
            channelDao.getById(profileId, channelId)?.toDomain()
        }

    override fun searchChannels(profileId: Long, query: String, limit: Int): Flow<List<Channel>> =
        channelDao.search(profileId, query, limit).map { list -> list.map { it.toDomain() } }

    override fun observeVodsPaged(profileId: Long, categoryId: String?): Flow<PagingData<VodItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
            vodDao.pagingSource(profileId, categoryId)
        }.flow.map { pagingData -> pagingData.map { it.toDomain() } }

    override fun observeTopVods(profileId: Long, limit: Int): Flow<List<VodItem>> =
        vodDao.observeTop(profileId, limit).map { list -> list.map { it.toDomain() } }

    override suspend fun getVodDetail(
        profileId: Long,
        vodId: Long,
        forceRefresh: Boolean,
    ): AppResult<VodItem> = withContext(dispatchers.io) {
        runCatchingAppResult {
            val cached = vodDao.getById(profileId, vodId)
                ?: error("Movie $vodId not found")
            val profile = profileDao.getById(profileId)?.toDomain()
            if (profile?.type == ProfileType.XTREAM && (forceRefresh || cached.detailUpdatedAtMs == null)) {
                runCatching {
                    val infoResponse = apiService.getVodInfo(
                        playerApiUrl = XtreamUrlBuilder.playerApiUrl(profile.serverUrl),
                        username = profile.username,
                        password = profile.password,
                        vodId = vodId,
                    )
                    val info = infoResponse.info
                    if (info != null) {
                        vodDao.updateDetail(
                            profileId = profileId,
                            vodId = vodId,
                            tmdbId = info.tmdbId,
                            backdropUrl = info.backdropPath.firstOrNull { it.isNotBlank() },
                            plot = info.plot,
                            cast = info.cast,
                            director = info.director,
                            genre = info.genre,
                            releaseDate = info.releaseDate,
                            duration = info.duration,
                            durationSecs = info.durationSecs,
                            rating = info.rating,
                            detailUpdatedAtMs = System.currentTimeMillis(),
                        )
                    }
                }
            }
            vodDao.getById(profileId, vodId)!!.toDomain()
        }
    }

    override fun searchVods(profileId: Long, query: String, limit: Int): Flow<List<VodItem>> =
        vodDao.search(profileId, query, limit).map { list -> list.map { it.toDomain() } }

    override fun observeSeriesPaged(profileId: Long, categoryId: String?): Flow<PagingData<SeriesItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
            seriesDao.pagingSource(profileId, categoryId)
        }.flow.map { pagingData -> pagingData.map { it.toDomain(json) } }

    override fun observeTopSeries(profileId: Long, limit: Int): Flow<List<SeriesItem>> =
        seriesDao.observeTop(profileId, limit).map { list -> list.map { it.toDomain(json) } }

    override suspend fun getSeriesDetail(
        profileId: Long,
        seriesId: Long,
        forceRefresh: Boolean,
    ): AppResult<Pair<SeriesItem, List<Episode>>> = withContext(dispatchers.io) {
        runCatchingAppResult {
            val cachedSeries = seriesDao.getById(profileId, seriesId)
                ?: error("Series $seriesId not found")
            val cachedEpisodes = episodeDao.getBySeries(profileId, seriesId)
            val profile = profileDao.getById(profileId)?.toDomain()

            if (profile?.type == ProfileType.XTREAM &&
                (forceRefresh || cachedSeries.detailUpdatedAtMs == null || cachedEpisodes.isEmpty())
            ) {
                runCatching {
                    val response = apiService.getSeriesInfo(
                        playerApiUrl = XtreamUrlBuilder.playerApiUrl(profile.serverUrl),
                        username = profile.username,
                        password = profile.password,
                        seriesId = seriesId,
                    )
                    val seasonInfoList = response.seasons.map { it.toDomain() }.ifEmpty {
                        response.episodes.keys.mapNotNull { key ->
                            key.toIntOrNull()?.let { SeasonInfo(it, "Season $it", response.episodes[key]?.size ?: 0) }
                        }.sortedBy { it.seasonNumber }
                    }
                    val seasonNames = seasonInfoList.associate { it.seasonNumber to it.name }

                    val detail = response.info
                    seriesDao.updateDetail(
                        profileId = profileId,
                        seriesId = seriesId,
                        plot = detail?.plot,
                        cast = detail?.cast,
                        director = detail?.director,
                        genre = detail?.genre,
                        releaseDate = detail?.releaseDate ?: detail?.releaseDateSnake,
                        rating = detail?.rating,
                        backdropUrl = detail?.backdropPath?.firstOrNull { it.isNotBlank() },
                        tmdbId = detail?.tmdbId,
                        seasonsJson = seasonInfoList.toSeasonsJson(json),
                        detailUpdatedAtMs = System.currentTimeMillis(),
                    )

                    val episodeEntities = response.episodes.flatMap { (seasonKeyStr, epDtos) ->
                        val seasonKey = seasonKeyStr.toIntOrNull() ?: 1
                        epDtos.map { ep ->
                            val resolvedSeason = if (ep.season > 0) ep.season else seasonKey
                            ep.toEntity(
                                profileId = profileId,
                                seriesId = seriesId,
                                seasonKey = resolvedSeason,
                                seasonName = seasonNames[resolvedSeason],
                                serverUrl = profile.serverUrl,
                                username = profile.username,
                                password = profile.password,
                            )
                        }
                    }
                    episodeDao.replaceForSeries(profileId, seriesId, episodeEntities)
                }
            }

            val updatedSeries = seriesDao.getById(profileId, seriesId)!!.toDomain(json)
            val updatedEpisodes = episodeDao.getBySeries(profileId, seriesId).map { it.toDomain() }
            updatedSeries to updatedEpisodes
        }
    }

    override fun observeEpisodes(profileId: Long, seriesId: Long): Flow<List<Episode>> =
        episodeDao.observeBySeries(profileId, seriesId).map { list -> list.map { it.toDomain() } }

    override suspend fun getEpisodeById(profileId: Long, episodeId: Long): Episode? =
        withContext(dispatchers.io) {
            episodeDao.getById(profileId, episodeId)?.toDomain()
        }

    override fun searchSeries(profileId: Long, query: String, limit: Int): Flow<List<SeriesItem>> =
        seriesDao.search(profileId, query, limit).map { list -> list.map { it.toDomain(json) } }

    private suspend inline fun <T> retryWithBackoff(block: () -> T): Result<T> {
        val delaysMs = longArrayOf(1_500L, 4_000L)
        var lastResult = runCatching { block() }
        if (lastResult.isSuccess) return lastResult
        for (waitMs in delaysMs) {
            delay(waitMs)
            lastResult = runCatching { block() }
            if (lastResult.isSuccess) return lastResult
        }
        return lastResult
    }

    companion object {
        private const val PAGE_SIZE = 40
    }
}
