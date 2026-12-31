package com.iptvmaster.app.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.player.IptvPlayerController
import com.iptvmaster.app.core.player.MediaTrackOption
import com.iptvmaster.app.core.player.OnlineSubtitleCandidate
import com.iptvmaster.app.core.player.OnlineSubtitleService
import com.iptvmaster.app.core.player.PipManager
import com.iptvmaster.app.core.player.PlaybackProgress
import com.iptvmaster.app.core.player.PlayerNerdStats
import com.iptvmaster.app.core.player.PlayerState
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.EpgProgram
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class OnlineSubtitleUiState(
    val query: String = "",
    val season: Int = 1,
    val episode: Int = 1,
    val languageFilter: String? = null,
    val isSearching: Boolean = false,
    val downloadingCandidateId: String? = null,
    val matchedTitle: String? = null,
    val matchedYear: String? = null,
    val results: List<OnlineSubtitleCandidate> = emptyList(),
    val errorMessage: String? = null,
    val hasSearched: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerController: IptvPlayerController,
    private val onlineSubtitleService: OnlineSubtitleService,
    private val userLibraryRepository: UserLibraryRepository,
    private val catalogRepository: CatalogRepository,
    private val epgRepository: EpgRepository,
    private val pipManager: PipManager,
    private val userPreferencesDataStore: UserPreferencesDataStore,
    dispatchers: DispatcherProvider,
) : ViewModel() {

    // Outlives viewModelScope so final watch-progress writes in onCleared() are not cancelled.
    private val persistScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    private sealed interface LiveCategoryFilter {
        data object Unresolved : LiveCategoryFilter
        data class Selected(val categoryId: String?) : LiveCategoryFilter
    }

    val playerState: StateFlow<PlayerState> = playerController.state
    val playbackProgress: StateFlow<PlaybackProgress> = playerController.progress
    val nerdStats: StateFlow<PlayerNerdStats> = playerController.nerdStats
    val isInPipMode: StateFlow<Boolean> = pipManager.isInPipMode
    val playerAspectRatio: StateFlow<String> = userPreferencesDataStore.playerAspectRatio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_ASPECT_RATIO)
    val seekStepSeconds: StateFlow<Int> = userPreferencesDataStore.seekStepSeconds
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferencesDataStore.DEFAULT_SEEK_STEP_SECONDS)
    val liveMiniPlayerOnBack: StateFlow<Boolean> = userPreferencesDataStore.liveMiniPlayerOnBack
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val epgTimeOffsetMinutes: StateFlow<Int> = userPreferencesDataStore.epgTimeOffsetMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _currentPlaybackRequest = MutableStateFlow<PlaybackRequest?>(null)
    val currentPlaybackRequest: StateFlow<PlaybackRequest?> = _currentPlaybackRequest.asStateFlow()

    private val _liveCategoryFilter = MutableStateFlow<LiveCategoryFilter>(LiveCategoryFilter.Unresolved)
    val selectedLiveCategoryId: StateFlow<String?> = _liveCategoryFilter
        .map { (it as? LiveCategoryFilter.Selected)?.categoryId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var liveCategoryInitialized = false
    private var nerdStatsVisible = false

    val liveCategories: StateFlow<List<Category>> = _currentPlaybackRequest
        .flatMapLatest { req ->
            if (req == null || req.contentType != MediaType.LIVE) flowOf(emptyList())
            else catalogRepository.observeCategories(req.profileId, MediaType.LIVE)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val liveChannels: StateFlow<List<Channel>> = combine(
        _currentPlaybackRequest,
        _liveCategoryFilter,
    ) { req, filter -> req to filter }
        .flatMapLatest { (req, filter) ->
            if (req == null || req.contentType != MediaType.LIVE || filter !is LiveCategoryFilter.Selected) {
                flowOf(emptyList())
            } else {
                catalogRepository.observeChannelsByCategory(req.profileId, filter.categoryId, limitWhenAll = 500)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val epgWindowTickMs: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(3_600_000L)
        }
    }

    private val clockTickMs: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    val epgClockMs: StateFlow<Long> = clockTickMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    val currentEpgByChannel: StateFlow<Map<String, EpgProgram>> = combine(
        _currentPlaybackRequest,
        liveChannels,
        epgTimeOffsetMinutes,
        epgWindowTickMs,
    ) { req, channels, offsetMinutes, now -> arrayOf<Any?>(req, channels, offsetMinutes, now) }
        .flatMapLatest { args ->
            val req = args[0] as? PlaybackRequest
            @Suppress("UNCHECKED_CAST")
            val channels = args[1] as List<Channel>
            val offsetMinutes = args[2] as Int
            val now = args[3] as Long
            val epgIds = channels.map { it.epgChannelId?.takeIf(String::isNotBlank) ?: it.id.toString() }.distinct()
            if (req == null || req.contentType != MediaType.LIVE || epgIds.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val adjustedWindowNow = now - offsetMinutes * 60_000L
                combine(
                    epgRepository.observeProgramsInWindow(
                        profileId = req.profileId,
                        epgChannelIds = epgIds,
                        fromMs = adjustedWindowNow - 2 * 3_600_000L,
                        toMs = adjustedWindowNow + 4 * 3_600_000L,
                    ).debounce(200L),
                    epgTimeOffsetMinutes,
                    clockTickMs,
                ) { programs, offsetMin, nowMs ->
                    val adjustedNow = nowMs - offsetMin * 60_000L
                    programs.groupBy { it.epgChannelId }.mapValues { (_, list) ->
                        list.firstOrNull { it.startTimeMs <= adjustedNow && it.endTimeMs > adjustedNow }
                            ?: list.firstOrNull { it.endTimeMs > adjustedNow }
                            ?: list.first()
                    }
                }
            }
        }
        .flowOn(dispatchers.default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val activeChannelEpg: StateFlow<List<EpgProgram>> = combine(
        _currentPlaybackRequest,
        epgTimeOffsetMinutes,
        epgWindowTickMs,
    ) { req, offsetMinutes, now -> Triple(req, offsetMinutes, now) }
        .flatMapLatest { (req, offsetMinutes, now) ->
            if (req == null || req.contentType != MediaType.LIVE) {
                flowOf(emptyList())
            } else {
                val channel = catalogRepository.getChannelById(req.profileId, req.contentId)
                val epgId = channel?.epgChannelId?.takeIf { it.isNotBlank() }
                    ?: req.contentId.toString()
                val adjustedNow = now - offsetMinutes * 60_000L
                epgRepository.observeProgramsForChannel(
                    profileId = req.profileId,
                    epgChannelId = epgId,
                    fromMs = adjustedNow - 2 * 3_600_000L,
                    toMs = adjustedNow + 12 * 3_600_000L,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _onlineSubtitleState = MutableStateFlow(OnlineSubtitleUiState())
    val onlineSubtitleState: StateFlow<OnlineSubtitleUiState> = _onlineSubtitleState.asStateFlow()
    private var subtitleSearchJob: Job? = null

    private var currentRequest: PlaybackRequest? = null
    private var progressJob: Job? = null

    init {
        pipManager.setInPlayer(true)
        pipManager.togglePlayPauseAction = { togglePlayPause() }
        pipManager.pauseAction = {
            saveProgressNow()
            playerController.pause()
        }
        viewModelScope.launch {
            playerController.state.collect { st ->
                pipManager.setIsPlaying(st.isPlaying)
            }
        }
    }

    fun requestPictureInPicture() {
        pipManager.requestEnterPip()
    }

    fun getExoPlayer(): ExoPlayer = playerController.getOrCreatePlayer()

    fun startPlayback(request: PlaybackRequest) {
        if (currentRequest?.streamUrl == request.streamUrl && currentRequest?.contentId == request.contentId) {
            return
        }
        currentRequest = request
        _currentPlaybackRequest.value = request
        if (request.contentType == MediaType.LIVE && !liveCategoryInitialized) {
            liveCategoryInitialized = true
            viewModelScope.launch {
                val ch = catalogRepository.getChannelById(request.profileId, request.contentId)
                _liveCategoryFilter.value = LiveCategoryFilter.Selected(ch?.categoryId)
            }
        }
        playerController.play(
            streamUrl = request.streamUrl,
            resumePositionMs = request.resumePositionMs,
            isLive = request.contentType == MediaType.LIVE,
        )
        startProgressLoop()
    }

    fun switchChannel(channel: Channel) {
        val next = PlaybackRequest(
            profileId = channel.profileId,
            contentType = MediaType.LIVE,
            contentId = channel.id,
            title = channel.name,
            artworkUrl = channel.logoUrl,
            streamUrl = channel.streamUrl,
        )
        if (currentRequest?.contentId == next.contentId && currentRequest?.streamUrl == next.streamUrl) {
            return
        }
        currentRequest = next
        _currentPlaybackRequest.value = next
        playerController.play(streamUrl = next.streamUrl, resumePositionMs = 0L, isLive = true)
        startProgressLoop()
    }

    fun setNerdStatsVisible(visible: Boolean) {
        nerdStatsVisible = visible
        if (visible) {
            playerController.refreshProgress(includeNerdStats = true)
        }
    }

    fun zapChannel(delta: Int) {
        val channels = liveChannels.value
        if (channels.isEmpty()) return
        val currentId = currentRequest?.contentId
        val idx = channels.indexOfFirst { it.id == currentId }
        val nextIdx = if (idx < 0) {
            if (delta >= 0) 0 else channels.lastIndex
        } else {
            ((idx + delta) % channels.size + channels.size) % channels.size
        }
        switchChannel(channels[nextIdx])
    }

    fun selectLiveCategory(categoryId: String?) {
        _liveCategoryFilter.value = LiveCategoryFilter.Selected(categoryId)
    }

    fun stepLiveCategory(delta: Int) {
        val categories = liveCategories.value
        if (categories.isEmpty()) return
        val options: List<String?> = listOf(null) + categories.map { it.id }
        val currentIdx = options.indexOf(selectedLiveCategoryId.value).takeIf { it >= 0 } ?: 0
        val nextIdx = ((currentIdx + delta) % options.size + options.size) % options.size
        _liveCategoryFilter.value = LiveCategoryFilter.Selected(options[nextIdx])
    }

    fun togglePlayPause() = playerController.togglePlayPause()

    fun returnToLive() {
        val req = currentRequest ?: return
        playerController.restartLive(req.streamUrl)
    }

    fun seekForward() = playerController.seekBy(seekStepSeconds.value * 1_000L)

    fun seekBackward() = playerController.seekBy(-seekStepSeconds.value * 1_000L)

    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

    fun selectVideoTrack(option: MediaTrackOption?) = playerController.selectVideoTrack(option)

    fun selectAudioTrack(option: MediaTrackOption) = playerController.selectAudioTrack(option)

    fun setAudioBoostDb(db: Int) = playerController.setAudioBoostDb(db)

    fun selectSubtitleTrack(option: MediaTrackOption?) = playerController.selectSubtitleTrack(option)

    fun saveProgressNow() {
        val req = currentRequest ?: return
        if (req.contentType == MediaType.LIVE) return
        playerController.refreshProgress(includeNerdStats = false)
        val progress = playerController.progress.value
        if (progress.durationMs > 0L && progress.currentPositionMs >= (progress.durationMs * 0.95).toLong()) {
            persistScope.launch {
                userLibraryRepository.removeWatchHistoryItem(req.profileId, req.contentType, req.contentId)
            }
            return
        }
        if (progress.currentPositionMs <= 0L) return

        persistScope.launch {
            userLibraryRepository.saveWatchProgress(
                WatchHistoryItem(
                    profileId = req.profileId,
                    contentType = req.contentType,
                    contentId = req.contentId,
                    seriesId = req.seriesId,
                    title = req.title,
                    subtitle = req.subtitle,
                    artworkUrl = req.artworkUrl,
                    streamUrl = req.streamUrl,
                    positionMs = progress.currentPositionMs,
                    durationMs = progress.durationMs,
                    updatedAtMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            var tick = 0
            while (isActive) {
                delay(1_000L)
                playerController.refreshProgress(includeNerdStats = nerdStatsVisible)
                tick++
                if (tick % 10 == 0) {
                    saveProgressNow()
                }
            }
        }
    }

    fun openOnlineSubtitleSearch(request: PlaybackRequest) {
        val cleaned = OnlineSubtitleService.cleanTitleQuery(request.title)
        val initialQuery = cleaned.title.ifBlank { request.title }
        val seasonEpisode = OnlineSubtitleService.parseSeasonEpisode(request.subtitle, request.title)
        _onlineSubtitleState.value = OnlineSubtitleUiState(
            query = initialQuery,
            season = seasonEpisode?.first ?: 1,
            episode = seasonEpisode?.second ?: 1,
            languageFilter = _onlineSubtitleState.value.languageFilter,
        )
        searchOnlineSubtitles(request.contentType)
    }

    fun updateOnlineSubtitleQuery(query: String) {
        _onlineSubtitleState.update { it.copy(query = query) }
    }

    fun updateOnlineSubtitleSeason(season: Int) {
        _onlineSubtitleState.update { it.copy(season = season.coerceAtLeast(1)) }
    }

    fun updateOnlineSubtitleEpisode(episode: Int) {
        _onlineSubtitleState.update { it.copy(episode = episode.coerceAtLeast(1)) }
    }

    fun setOnlineSubtitleLanguageFilter(languageCode: String?) {
        _onlineSubtitleState.update { it.copy(languageFilter = languageCode) }
    }

    fun searchOnlineSubtitles(mediaType: MediaType) {
        val current = _onlineSubtitleState.value
        val query = current.query.trim()
        if (query.isBlank()) return

        subtitleSearchJob?.cancel()
        subtitleSearchJob = viewModelScope.launch {
            val preferredLang = userPreferencesDataStore.preferredSubtitleLanguage.first()
            val displayLocale = AppLanguage.fromCode(userPreferencesDataStore.currentAppLanguageCode())
                .resolveLocale(java.util.Locale.getDefault())
            _onlineSubtitleState.update {
                it.copy(
                    isSearching = true,
                    errorMessage = null,
                    hasSearched = true,
                )
            }
            onlineSubtitleService.searchSubtitles(
                rawQuery = query,
                mediaType = mediaType,
                season = if (mediaType == MediaType.SERIES) current.season else null,
                episode = if (mediaType == MediaType.SERIES) current.episode else null,
                preferredLanguage = preferredLang,
                displayLocale = displayLocale,
            ).onSuccess { result ->
                _onlineSubtitleState.update {
                    it.copy(
                        isSearching = false,
                        matchedTitle = result.matchedTitle,
                        matchedYear = result.matchedYear,
                        results = result.candidates,
                        errorMessage = null,
                    )
                }
            }.onFailure { error ->
                _onlineSubtitleState.update {
                    it.copy(
                        isSearching = false,
                        results = emptyList(),
                        errorMessage = error.localizedMessage ?: "Subtitle search failed",
                    )
                }
            }
        }
    }

    fun downloadAndAttachOnlineSubtitle(
        candidate: OnlineSubtitleCandidate,
        onAttached: () -> Unit,
    ) {
        viewModelScope.launch {
            _onlineSubtitleState.update {
                it.copy(
                    downloadingCandidateId = candidate.id,
                    errorMessage = null,
                )
            }
            onlineSubtitleService.downloadSubtitle(candidate)
                .onSuccess { track ->
                    playerController.attachExternalSubtitle(track)
                    _onlineSubtitleState.update { it.copy(downloadingCandidateId = null) }
                    onAttached()
                }
                .onFailure { error ->
                    _onlineSubtitleState.update {
                        it.copy(
                            downloadingCandidateId = null,
                            errorMessage = error.localizedMessage ?: "Subtitle download failed",
                        )
                    }
                }
        }
    }

    override fun onCleared() {
        pipManager.setInPlayer(false)
        saveProgressNow()
        progressJob?.cancel()
        playerController.release()
        super.onCleared()
    }
}
