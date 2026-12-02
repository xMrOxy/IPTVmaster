package com.iptvmaster.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.network.SpeedTestRunner
import com.iptvmaster.app.core.network.SpeedTestState
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.SeriesItem
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.domain.model.VodItem
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val speedTestRunner: SpeedTestRunner,
    private val userPreferencesDataStore: UserPreferencesDataStore,
) : ViewModel() {

    val appLanguage: StateFlow<AppLanguage> = userPreferencesDataStore.appLanguage
        .map { AppLanguage.fromCode(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.SYSTEM)

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            userPreferencesDataStore.setAppLanguage(language.code)
        }
    }

    private val _speedTestState = MutableStateFlow<SpeedTestState>(SpeedTestState.Idle)
    val speedTestState: StateFlow<SpeedTestState> = _speedTestState.asStateFlow()

    private var speedTestJob: Job? = null

    val activeProfile: StateFlow<Profile?> = profileRepository.observeActiveProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val syncState: StateFlow<SyncState> = catalogRepository.syncState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncState.Idle)

    val continueWatching: StateFlow<List<WatchHistoryItem>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else userLibraryRepository.observeContinueWatching(profile.id, limit = 15)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val topChannels: StateFlow<List<Channel>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeTopChannels(profile.id, limit = 20)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val topVods: StateFlow<List<VodItem>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeTopVods(profile.id, limit = 20)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val topSeries: StateFlow<List<SeriesItem>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeTopSeries(profile.id, limit = 20)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun syncNow() {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            catalogRepository.syncProfile(profileId)
        }
    }

    fun startSpeedTest() {
        speedTestJob?.cancel()
        val serverUrl = activeProfile.value?.serverUrl?.takeIf { it.isNotBlank() }
        speedTestJob = viewModelScope.launch {
            speedTestRunner.runSpeedTest(serverUrl)
                .catch { e ->
                    _speedTestState.value = SpeedTestState.Error(e.message ?: "Speed test error")
                }
                .collect { state ->
                    _speedTestState.value = state
                }
        }
    }

    fun resetSpeedTest() {
        speedTestJob?.cancel()
        _speedTestState.value = SpeedTestState.Idle
    }
}
