package com.iptvmaster.app.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.iptvmaster.app.core.player.IptvPlayerController
import com.iptvmaster.app.core.player.MediaTrackOption
import com.iptvmaster.app.core.player.PipManager
import com.iptvmaster.app.core.player.PlayerState
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerController: IptvPlayerController,
    private val userLibraryRepository: UserLibraryRepository,
    private val pipManager: PipManager,
) : ViewModel() {

    val playerState: StateFlow<PlayerState> = playerController.state
    val isInPipMode: StateFlow<Boolean> = pipManager.isInPipMode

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

    fun seekForward() = playerController.seekBy(10_000L)

    fun seekBackward() = playerController.seekBy(-10_000L)

    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

    fun selectAudioTrack(option: MediaTrackOption) = playerController.selectAudioTrack(option)

    fun setAudioBoostDb(db: Int) = playerController.setAudioBoostDb(db)

    fun selectSubtitleTrack(option: MediaTrackOption?) = playerController.selectSubtitleTrack(option)

    fun saveProgressNow() {
        val req = currentRequest ?: return
        if (req.contentType == MediaType.LIVE) return
        playerController.refreshProgress()
        val st = playerController.state.value
        if (st.currentPositionMs <= 0L) return

        viewModelScope.launch {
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

    override fun onCleared() {
        pipManager.setInPlayer(false)
        saveProgressNow()
        progressJob?.cancel()
        playerController.release()
        super.onCleared()
    }
}
