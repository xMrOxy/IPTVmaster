package com.iptvmaster.app.core.player

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class PipManager @Inject constructor() {
    private val _isInPlayer = MutableStateFlow(false)
    val isInPlayer = _isInPlayer.asStateFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode = _isInPipMode.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _enterPipRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val enterPipRequests = _enterPipRequests.asSharedFlow()

    var togglePlayPauseAction: (() -> Unit)? = null
    var pauseAction: (() -> Unit)? = null

    fun setInPlayer(active: Boolean) {
        _isInPlayer.value = active
        if (!active) {
            togglePlayPauseAction = null
            pauseAction = null
        }
    }

    fun setInPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun setIsPlaying(playing: Boolean) {
        _isPlaying.value = playing
    }

    fun requestEnterPip() {
        _enterPipRequests.tryEmit(Unit)
    }
}
