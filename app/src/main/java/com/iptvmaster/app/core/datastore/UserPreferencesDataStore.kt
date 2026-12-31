package com.iptvmaster.app.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

@Singleton
class UserPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    @Volatile
    var latestPlayerPrefs: PlayerPrefsSnapshot? = null
        private set

    @Volatile
    private var cachedHttpTimeoutSeconds: Int = DEFAULT_HTTP_TIMEOUT_SECONDS

    @Volatile
    private var cachedAppLanguageCode: String = DEFAULT_APP_LANGUAGE

    fun currentHttpTimeoutSeconds(): Int = cachedHttpTimeoutSeconds

    fun currentAppLanguageCode(): String = cachedAppLanguageCode

    private val safeData: Flow<Preferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .onEach { prefs ->
            val snapshot = prefs.toPlayerPrefsSnapshot()
            latestPlayerPrefs = snapshot
            cachedHttpTimeoutSeconds = snapshot.timeoutSeconds.toInt()
            cachedAppLanguageCode = prefs[KEY_APP_LANGUAGE]?.takeIf { it.isNotBlank() } ?: DEFAULT_APP_LANGUAGE
        }

    val activeProfileId: Flow<Long?> = safeData.map { prefs ->
        prefs[KEY_ACTIVE_PROFILE_ID]?.takeIf { it > 0L }
    }

    val preferredLiveFormat: Flow<String> = safeData.map { prefs ->
        prefs[KEY_PREFERRED_LIVE_FORMAT] ?: DEFAULT_LIVE_FORMAT
    }

    val preferredAudioLanguage: Flow<String?> = safeData.map { prefs ->
        prefs[KEY_PREFERRED_AUDIO_LANGUAGE]?.takeIf { it.isNotBlank() }
    }

    val preferredSubtitleLanguage: Flow<String?> = safeData.map { prefs ->
        prefs[KEY_PREFERRED_SUBTITLE_LANGUAGE]?.takeIf { it.isNotBlank() }
    }

    val subtitlesEnabled: Flow<Boolean> = safeData.map { prefs ->
        prefs[KEY_SUBTITLES_ENABLED] ?: false
    }

    val epgTimeOffsetMinutes: Flow<Int> = safeData.map { prefs ->
        prefs[KEY_EPG_TIME_OFFSET_MINUTES] ?: 0
    }

    val epgRefreshIntervalHours: Flow<Int> = safeData.map { prefs ->
        prefs[KEY_EPG_REFRESH_INTERVAL_HOURS]
            ?.takeIf { it in VALID_EPG_REFRESH_INTERVALS }
            ?: DEFAULT_EPG_REFRESH_INTERVAL_HOURS
    }

    val playerUserAgent: Flow<String> = safeData.map { prefs ->
        prefs[KEY_PLAYER_USER_AGENT]?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT
    }

    val appLanguage: Flow<String> = safeData.map { prefs ->
        prefs[KEY_APP_LANGUAGE]?.takeIf { it.isNotBlank() } ?: DEFAULT_APP_LANGUAGE
    }

    val playerBufferPreset: Flow<String> = safeData.map { prefs ->
        prefs[KEY_PLAYER_BUFFER_PRESET]?.takeIf { it.isNotBlank() } ?: DEFAULT_BUFFER_PRESET
    }

    val videoDecoderMode: Flow<String> = safeData.map { prefs ->
        prefs[KEY_VIDEO_DECODER_MODE]?.takeIf { it.isNotBlank() } ?: DEFAULT_VIDEO_DECODER
    }

    val playerAspectRatio: Flow<String> = safeData.map { prefs ->
        prefs[KEY_PLAYER_ASPECT_RATIO]?.takeIf { it.isNotBlank() } ?: DEFAULT_ASPECT_RATIO
    }

    val defaultAudioBoostDb: Flow<Int> = safeData.map { prefs ->
        (prefs[KEY_DEFAULT_AUDIO_BOOST_DB] ?: 0).coerceIn(0, 16)
    }

    val seekStepSeconds: Flow<Int> = safeData.map { prefs ->
        prefs[KEY_SEEK_STEP_SECONDS]?.takeIf { it in listOf(5, 10, 30) } ?: DEFAULT_SEEK_STEP_SECONDS
    }

    val httpTimeoutSeconds: Flow<Int> = safeData.map { prefs ->
        prefs[KEY_HTTP_TIMEOUT_SECONDS]?.takeIf { it in listOf(10, 20, 30) } ?: DEFAULT_HTTP_TIMEOUT_SECONDS
    }

    val autoUpdateCheckEnabled: Flow<Boolean> = safeData.map { prefs ->
        prefs[KEY_AUTO_UPDATE_CHECK_ENABLED] ?: false
    }

    val skippedUpdateVersion: Flow<String?> = safeData.map { prefs ->
        prefs[KEY_SKIPPED_UPDATE_VERSION]?.takeIf { it.isNotBlank() }
    }

    val liveMiniPlayerOnBack: Flow<Boolean> = safeData.map { prefs ->
        prefs[KEY_LIVE_MINI_PLAYER_ON_BACK] ?: true
    }

    val autoSyncOnStartup: Flow<Boolean> = safeData.map { prefs ->
        prefs[KEY_AUTO_SYNC_ON_STARTUP] ?: false
    }

    val playerPrefsSnapshot: Flow<PlayerPrefsSnapshot> = safeData.map { it.toPlayerPrefsSnapshot() }

    private fun Preferences.toPlayerPrefsSnapshot(): PlayerPrefsSnapshot =
        PlayerPrefsSnapshot(
            userAgent = this[KEY_PLAYER_USER_AGENT]?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT,
            timeoutSeconds = (this[KEY_HTTP_TIMEOUT_SECONDS]?.takeIf { it in listOf(10, 20, 30) } ?: DEFAULT_HTTP_TIMEOUT_SECONDS).toLong(),
            bufferPreset = this[KEY_PLAYER_BUFFER_PRESET]?.takeIf { it.isNotBlank() } ?: DEFAULT_BUFFER_PRESET,
            decoderMode = this[KEY_VIDEO_DECODER_MODE]?.takeIf { it.isNotBlank() } ?: DEFAULT_VIDEO_DECODER,
            preferredAudioLanguage = this[KEY_PREFERRED_AUDIO_LANGUAGE]?.takeIf { it.isNotBlank() },
            preferredSubtitleLanguage = this[KEY_PREFERRED_SUBTITLE_LANGUAGE]?.takeIf { it.isNotBlank() },
            subtitlesEnabled = this[KEY_SUBTITLES_ENABLED] ?: false,
            defaultAudioBoostDb = (this[KEY_DEFAULT_AUDIO_BOOST_DB] ?: 0).coerceIn(0, 16),
            preferredLiveFormat = this[KEY_PREFERRED_LIVE_FORMAT]?.takeIf { it == "ts" || it == "m3u8" }
                ?: DEFAULT_LIVE_FORMAT,
        )

    suspend fun setActiveProfileId(profileId: Long?) {
        dataStore.edit { prefs ->
            if (profileId == null || profileId <= 0L) {
                prefs.remove(KEY_ACTIVE_PROFILE_ID)
            } else {
                prefs[KEY_ACTIVE_PROFILE_ID] = profileId
            }
        }
    }

    suspend fun setPreferredLiveFormat(format: String) {
        val normalized = format.trim().lowercase().let {
            if (it == "ts" || it == "m3u8") it else DEFAULT_LIVE_FORMAT
        }
        dataStore.edit { prefs ->
            prefs[KEY_PREFERRED_LIVE_FORMAT] = normalized
        }
        latestPlayerPrefs = latestPlayerPrefs?.copy(preferredLiveFormat = normalized)
    }

    suspend fun setPreferredAudioLanguage(languageCode: String?) {
        dataStore.edit { prefs ->
            if (languageCode.isNullOrBlank()) {
                prefs.remove(KEY_PREFERRED_AUDIO_LANGUAGE)
            } else {
                prefs[KEY_PREFERRED_AUDIO_LANGUAGE] = languageCode.trim()
            }
        }
    }

    suspend fun setPreferredSubtitleLanguage(languageCode: String?) {
        dataStore.edit { prefs ->
            if (languageCode.isNullOrBlank()) {
                prefs.remove(KEY_PREFERRED_SUBTITLE_LANGUAGE)
            } else {
                prefs[KEY_PREFERRED_SUBTITLE_LANGUAGE] = languageCode.trim()
            }
        }
    }

    suspend fun setSubtitlesEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SUBTITLES_ENABLED] = enabled
        }
    }

    suspend fun setEpgTimeOffsetMinutes(offsetMinutes: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_EPG_TIME_OFFSET_MINUTES] = offsetMinutes
        }
    }

    suspend fun setEpgRefreshIntervalHours(hours: Int) {
        val valid = if (hours in VALID_EPG_REFRESH_INTERVALS) {
            hours
        } else {
            DEFAULT_EPG_REFRESH_INTERVAL_HOURS
        }
        dataStore.edit { prefs ->
            prefs[KEY_EPG_REFRESH_INTERVAL_HOURS] = valid
        }
    }

    suspend fun setPlayerUserAgent(userAgent: String?) {
        dataStore.edit { prefs ->
            if (userAgent.isNullOrBlank()) {
                prefs.remove(KEY_PLAYER_USER_AGENT)
            } else {
                prefs[KEY_PLAYER_USER_AGENT] = userAgent.trim()
            }
        }
    }

    suspend fun setAppLanguage(languageCode: String) {
        val normalized = languageCode.trim().lowercase().ifBlank { DEFAULT_APP_LANGUAGE }
        dataStore.edit { prefs ->
            prefs[KEY_APP_LANGUAGE] = normalized
        }
        cachedAppLanguageCode = normalized
    }

    suspend fun setPlayerBufferPreset(preset: String) {
        val normalized = preset.trim().lowercase().let {
            if (it in listOf("fast", "balanced", "stable")) it else DEFAULT_BUFFER_PRESET
        }
        dataStore.edit { prefs -> prefs[KEY_PLAYER_BUFFER_PRESET] = normalized }
    }

    suspend fun setVideoDecoderMode(mode: String) {
        val normalized = mode.trim().lowercase().let {
            if (it in listOf("auto", "hardware", "software")) it else DEFAULT_VIDEO_DECODER
        }
        dataStore.edit { prefs -> prefs[KEY_VIDEO_DECODER_MODE] = normalized }
    }

    suspend fun setPlayerAspectRatio(ratio: String) {
        val normalized = ratio.trim().lowercase().let {
            if (it in listOf("fit", "fill", "16_9", "4_3")) it else DEFAULT_ASPECT_RATIO
        }
        dataStore.edit { prefs -> prefs[KEY_PLAYER_ASPECT_RATIO] = normalized }
    }

    suspend fun setDefaultAudioBoostDb(db: Int) {
        dataStore.edit { prefs -> prefs[KEY_DEFAULT_AUDIO_BOOST_DB] = db.coerceIn(0, 16) }
    }

    suspend fun setSeekStepSeconds(seconds: Int) {
        val valid = if (seconds in listOf(5, 10, 30)) seconds else DEFAULT_SEEK_STEP_SECONDS
        dataStore.edit { prefs -> prefs[KEY_SEEK_STEP_SECONDS] = valid }
    }

    suspend fun setHttpTimeoutSeconds(seconds: Int) {
        val valid = if (seconds in listOf(10, 20, 30)) seconds else DEFAULT_HTTP_TIMEOUT_SECONDS
        dataStore.edit { prefs -> prefs[KEY_HTTP_TIMEOUT_SECONDS] = valid }
        cachedHttpTimeoutSeconds = valid
        latestPlayerPrefs = latestPlayerPrefs?.copy(timeoutSeconds = valid.toLong())
    }

    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_AUTO_UPDATE_CHECK_ENABLED] = enabled }
    }

    suspend fun setSkippedUpdateVersion(versionName: String?) {
        dataStore.edit { prefs ->
            if (versionName.isNullOrBlank()) {
                prefs.remove(KEY_SKIPPED_UPDATE_VERSION)
            } else {
                prefs[KEY_SKIPPED_UPDATE_VERSION] = versionName.trim()
            }
        }
    }

    suspend fun setLiveMiniPlayerOnBack(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_LIVE_MINI_PLAYER_ON_BACK] = enabled }
    }

    suspend fun setAutoSyncOnStartup(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_AUTO_SYNC_ON_STARTUP] = enabled }
    }

    suspend fun resetTechnicalPreferences() {
        dataStore.edit { prefs ->
            val activeId = prefs[KEY_ACTIVE_PROFILE_ID]
            prefs.clear()
            if (activeId != null && activeId > 0L) {
                prefs[KEY_ACTIVE_PROFILE_ID] = activeId
            }
        }
        cachedHttpTimeoutSeconds = DEFAULT_HTTP_TIMEOUT_SECONDS
        cachedAppLanguageCode = DEFAULT_APP_LANGUAGE
        latestPlayerPrefs = null
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
        cachedHttpTimeoutSeconds = DEFAULT_HTTP_TIMEOUT_SECONDS
        cachedAppLanguageCode = DEFAULT_APP_LANGUAGE
        latestPlayerPrefs = null
    }

    companion object {
        const val PREFERENCES_FILE_NAME = "user_preferences"
        const val DEFAULT_LIVE_FORMAT = "m3u8"
        const val DEFAULT_USER_AGENT = "VLC/3.0.20"
        const val DEFAULT_APP_LANGUAGE = "system"
        const val DEFAULT_BUFFER_PRESET = "balanced"
        const val DEFAULT_VIDEO_DECODER = "auto"
        const val DEFAULT_ASPECT_RATIO = "fit"
        const val DEFAULT_SEEK_STEP_SECONDS = 10
        const val DEFAULT_HTTP_TIMEOUT_SECONDS = 30
        const val DEFAULT_EPG_REFRESH_INTERVAL_HOURS = 12
        const val EPG_REFRESH_ALWAYS = 0
        const val EPG_REFRESH_NEVER = -1
        val VALID_EPG_REFRESH_INTERVALS = listOf(
            EPG_REFRESH_ALWAYS,
            1,
            3,
            6,
            12,
            24,
            EPG_REFRESH_NEVER,
        )

        private val KEY_ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        private val KEY_PREFERRED_LIVE_FORMAT = stringPreferencesKey("preferred_live_format")
        private val KEY_PREFERRED_AUDIO_LANGUAGE = stringPreferencesKey("preferred_audio_language")
        private val KEY_PREFERRED_SUBTITLE_LANGUAGE = stringPreferencesKey("preferred_subtitle_language")
        private val KEY_SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
        private val KEY_EPG_TIME_OFFSET_MINUTES = intPreferencesKey("epg_time_offset_minutes")
        private val KEY_EPG_REFRESH_INTERVAL_HOURS = intPreferencesKey("epg_refresh_interval_hours")
        private val KEY_PLAYER_USER_AGENT = stringPreferencesKey("player_user_agent")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_PLAYER_BUFFER_PRESET = stringPreferencesKey("player_buffer_preset")
        private val KEY_VIDEO_DECODER_MODE = stringPreferencesKey("video_decoder_mode")
        private val KEY_PLAYER_ASPECT_RATIO = stringPreferencesKey("player_aspect_ratio")
        private val KEY_DEFAULT_AUDIO_BOOST_DB = intPreferencesKey("default_audio_boost_db")
        private val KEY_SEEK_STEP_SECONDS = intPreferencesKey("seek_step_seconds")
        private val KEY_HTTP_TIMEOUT_SECONDS = intPreferencesKey("http_timeout_seconds")
        private val KEY_AUTO_UPDATE_CHECK_ENABLED = booleanPreferencesKey("auto_update_check_enabled")
        private val KEY_SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")
        private val KEY_LIVE_MINI_PLAYER_ON_BACK = booleanPreferencesKey("live_mini_player_on_back")
        private val KEY_AUTO_SYNC_ON_STARTUP = booleanPreferencesKey("auto_sync_on_startup")
    }
}

data class PlayerPrefsSnapshot(
    val userAgent: String,
    val timeoutSeconds: Long,
    val bufferPreset: String,
    val decoderMode: String,
    val preferredAudioLanguage: String?,
    val preferredSubtitleLanguage: String?,
    val subtitlesEnabled: Boolean,
    val defaultAudioBoostDb: Int,
    val preferredLiveFormat: String = UserPreferencesDataStore.DEFAULT_LIVE_FORMAT,
)
