package com.iptvmaster.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.SingletonImageLoader
import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.core.database.dao.ChannelDao
import com.iptvmaster.app.core.database.dao.SeriesDao
import com.iptvmaster.app.core.database.dao.VodDao
import com.iptvmaster.app.core.database.dao.WatchHistoryDao
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.player.OnlineSubtitleService
import com.iptvmaster.app.core.update.AppUpdateManager
import com.iptvmaster.app.core.update.AppUpdateState
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogStats(
    val channelsCount: Int = 0,
    val vodsCount: Int = 0,
    val seriesCount: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val epgRepository: EpgRepository,
    private val onlineSubtitleService: OnlineSubtitleService,
    private val userPreferencesDataStore: UserPreferencesDataStore,
    private val appUpdateManager: AppUpdateManager,
    private val channelDao: ChannelDao,
    private val vodDao: VodDao,
    private val seriesDao: SeriesDao,
    private val watchHistoryDao: WatchHistoryDao,
) : ViewModel() {

    val activeProfile: StateFlow<Profile?> = profileRepository.observeActiveProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val syncState: StateFlow<SyncState> = catalogRepository.syncState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncState.Idle)

    val appLanguage: StateFlow<AppLanguage> = userPreferencesDataStore.appLanguage
        .map { AppLanguage.fromCode(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.SYSTEM)

    val preferredLiveFormat: StateFlow<String> = userPreferencesDataStore.preferredLiveFormat
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_LIVE_FORMAT)

    val playerUserAgent: StateFlow<String> = userPreferencesDataStore.playerUserAgent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_USER_AGENT)

    val playerBufferPreset: StateFlow<String> = userPreferencesDataStore.playerBufferPreset
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_BUFFER_PRESET)

    val httpTimeoutSeconds: StateFlow<Int> = userPreferencesDataStore.httpTimeoutSeconds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_HTTP_TIMEOUT_SECONDS)

    val preferredAudioLanguage: StateFlow<String?> = userPreferencesDataStore.preferredAudioLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val subtitlesEnabled: StateFlow<Boolean> = userPreferencesDataStore.subtitlesEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val preferredSubtitleLanguage: StateFlow<String?> = userPreferencesDataStore.preferredSubtitleLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val videoDecoderMode: StateFlow<String> = userPreferencesDataStore.videoDecoderMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_VIDEO_DECODER)

    val playerAspectRatio: StateFlow<String> = userPreferencesDataStore.playerAspectRatio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_ASPECT_RATIO)

    val defaultAudioBoostDb: StateFlow<Int> = userPreferencesDataStore.defaultAudioBoostDb
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val seekStepSeconds: StateFlow<Int> = userPreferencesDataStore.seekStepSeconds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferencesDataStore.DEFAULT_SEEK_STEP_SECONDS)

    val liveMiniPlayerOnBack: StateFlow<Boolean> = userPreferencesDataStore.liveMiniPlayerOnBack
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val epgTimeOffsetMinutes: StateFlow<Int> = userPreferencesDataStore.epgTimeOffsetMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val epgRefreshIntervalHours: StateFlow<Int> = userPreferencesDataStore.epgRefreshIntervalHours
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            UserPreferencesDataStore.DEFAULT_EPG_REFRESH_INTERVAL_HOURS,
        )

    val autoUpdateCheckEnabled: StateFlow<Boolean> = userPreferencesDataStore.autoUpdateCheckEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val autoSyncOnStartup: StateFlow<Boolean> = userPreferencesDataStore.autoSyncOnStartup
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val updateState: StateFlow<AppUpdateState> = appUpdateManager.state

    private val _maintenanceStatus = MutableStateFlow<String?>(null)
    val maintenanceStatus: StateFlow<String?> = _maintenanceStatus.asStateFlow()

    val catalogStats: StateFlow<CatalogStats> = combine(activeProfile, syncState) { profile, _ -> profile }
        .flatMapLatest { profile ->
            flow {
                if (profile == null) {
                    emit(CatalogStats())
                } else {
                    emit(
                        CatalogStats(
                            channelsCount = channelDao.countByProfile(profile.id),
                            vodsCount = vodDao.countByProfile(profile.id),
                            seriesCount = seriesDao.countByProfile(profile.id),
                        ),
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogStats())

    fun syncNow() {
        val profile = activeProfile.value ?: return
        viewModelScope.launch {
            val result = catalogRepository.syncProfile(profile.id)
            if (result is AppResult.Success) {
                epgRepository.syncXmltv(profile.id)
            }
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { userPreferencesDataStore.setAppLanguage(language.code) }
    }

    fun setPreferredLiveFormat(format: String) {
        viewModelScope.launch { userPreferencesDataStore.setPreferredLiveFormat(format) }
    }

    fun setPlayerUserAgent(userAgent: String?) {
        viewModelScope.launch { userPreferencesDataStore.setPlayerUserAgent(userAgent) }
    }

    fun setPlayerBufferPreset(preset: String) {
        viewModelScope.launch { userPreferencesDataStore.setPlayerBufferPreset(preset) }
    }

    fun setHttpTimeoutSeconds(seconds: Int) {
        viewModelScope.launch { userPreferencesDataStore.setHttpTimeoutSeconds(seconds) }
    }

    fun setPreferredAudioLanguage(code: String?) {
        viewModelScope.launch { userPreferencesDataStore.setPreferredAudioLanguage(code) }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferencesDataStore.setSubtitlesEnabled(enabled) }
    }

    fun setPreferredSubtitleLanguage(code: String?) {
        viewModelScope.launch { userPreferencesDataStore.setPreferredSubtitleLanguage(code) }
    }

    fun setVideoDecoderMode(mode: String) {
        viewModelScope.launch { userPreferencesDataStore.setVideoDecoderMode(mode) }
    }

    fun setPlayerAspectRatio(ratio: String) {
        viewModelScope.launch { userPreferencesDataStore.setPlayerAspectRatio(ratio) }
    }

    fun setDefaultAudioBoostDb(db: Int) {
        viewModelScope.launch { userPreferencesDataStore.setDefaultAudioBoostDb(db) }
    }

    fun setSeekStepSeconds(seconds: Int) {
        viewModelScope.launch { userPreferencesDataStore.setSeekStepSeconds(seconds) }
    }

    fun setLiveMiniPlayerOnBack(enabled: Boolean) {
        viewModelScope.launch { userPreferencesDataStore.setLiveMiniPlayerOnBack(enabled) }
    }

    fun setEpgTimeOffsetMinutes(minutes: Int) {
        viewModelScope.launch { userPreferencesDataStore.setEpgTimeOffsetMinutes(minutes) }
    }

    fun setEpgRefreshIntervalHours(hours: Int) {
        viewModelScope.launch { userPreferencesDataStore.setEpgRefreshIntervalHours(hours) }
    }

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferencesDataStore.setAutoUpdateCheckEnabled(enabled) }
    }

    fun setAutoSyncOnStartup(enabled: Boolean) {
        viewModelScope.launch { userPreferencesDataStore.setAutoSyncOnStartup(enabled) }
    }

    fun checkForUpdatesNow() {
        viewModelScope.launch { appUpdateManager.checkForUpdates(manual = true) }
    }

    fun clearImageCache(doneMessage: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(appContext)
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
            onlineSubtitleService.clearCachedSubtitles()
            _maintenanceStatus.value = doneMessage
        }
    }

    fun clearWatchHistory(doneMessage: String) {
        val profile = activeProfile.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            watchHistoryDao.deleteByProfile(profile.id)
            _maintenanceStatus.value = doneMessage
        }
    }

    fun resetPreferences(doneMessage: String) {
        viewModelScope.launch {
            userPreferencesDataStore.resetTechnicalPreferences()
            _maintenanceStatus.value = doneMessage
        }
    }

    fun clearMaintenanceStatus() {
        _maintenanceStatus.value = null
    }
}
