package com.iptvmaster.app.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.player.IptvPlayerController
import com.iptvmaster.app.core.player.MediaTrackOption
import com.iptvmaster.app.core.player.OnlineSubtitleCandidate
import com.iptvmaster.app.core.player.OnlineSubtitleService
import com.iptvmaster.app.core.player.PipManager
import com.iptvmaster.app.core.player.PlayerState
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerController: IptvPlayerController,
    private val onlineSubtitleService: OnlineSubtitleService,
    private val userLibraryRepository: UserLibraryRepository,
    private val pipManager: PipManager,
    private val userPreferencesDataStore: UserPreferencesDataStore,
    dispatchers: DispatcherProvider,
) : ViewModel() {

    // Outlives viewModelScope so final watch-progress writes in onCleared() are not cancelled.
    private val persistScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    val playerState: StateFlow<PlayerState> = playerController.state
    val isInPipMode: StateFlow<Boolean> = pipManager.isInPipMode
    val playerAspectRatio: StateFlow<String> = userPreferencesDataStore.playerAspectRatio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_ASPECT_RATIO)
    val seekStepSeconds: StateFlow<Int> = userPreferencesDataStore.seekStepSeconds
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferencesDataStore.DEFAULT_SEEK_STEP_SECONDS)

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
        playerController.play(
            streamUrl = request.streamUrl,
            resumePositionMs = request.resumePositionMs,
        )
        startProgressLoop()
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
        playerController.refreshProgress()
        val st = playerController.state.value
        if (st.currentPositionMs <= 0L) return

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
                    positionMs = st.currentPositionMs,
                    durationMs = st.durationMs,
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
                playerController.refreshProgress()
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
