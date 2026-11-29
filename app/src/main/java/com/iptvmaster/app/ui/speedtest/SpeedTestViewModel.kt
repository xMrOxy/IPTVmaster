package com.iptvmaster.app.ui.speedtest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptvmaster.app.core.network.SpeedTestRunner
import com.iptvmaster.app.core.network.SpeedTestState
import com.iptvmaster.app.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@HiltViewModel
class SpeedTestViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val speedTestRunner: SpeedTestRunner,
) : ViewModel() {

    private val _state = MutableStateFlow<SpeedTestState>(SpeedTestState.Idle)
    val state: StateFlow<SpeedTestState> = _state.asStateFlow()

    private var testJob: Job? = null

    fun startTest() {
        testJob?.cancel()
        testJob = viewModelScope.launch {
            val serverUrl = profileRepository.getActiveProfile()?.serverUrl?.takeIf { it.isNotBlank() }
            speedTestRunner.runSpeedTest(serverUrl)
                .catch { e ->
                    _state.value = SpeedTestState.Error(e.message ?: "Errore durante lo speedtest")
                }
                .collect { st ->
                    _state.value = st
                }
        }
    }

    override fun onCleared() {
        testJob?.cancel()
        super.onCleared()
    }
}
