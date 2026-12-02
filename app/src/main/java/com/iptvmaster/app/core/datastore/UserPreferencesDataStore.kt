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

@Singleton
class UserPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val safeData: Flow<Preferences> = dataStore.data.catch { exception ->
        if (exception is IOException) {
            emit(emptyPreferences())
        } else {
            throw exception
        }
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

    val playerUserAgent: Flow<String> = safeData.map { prefs ->
        prefs[KEY_PLAYER_USER_AGENT]?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT
    }

    val appLanguage: Flow<String> = safeData.map { prefs ->
        prefs[KEY_APP_LANGUAGE]?.takeIf { it.isNotBlank() } ?: DEFAULT_APP_LANGUAGE
    }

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
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    companion object {
        const val PREFERENCES_FILE_NAME = "user_preferences"
        const val DEFAULT_LIVE_FORMAT = "m3u8"
        const val DEFAULT_USER_AGENT = "IPTVmaster/1.0"
        const val DEFAULT_APP_LANGUAGE = "system"

        private val KEY_ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
        private val KEY_PREFERRED_LIVE_FORMAT = stringPreferencesKey("preferred_live_format")
        private val KEY_PREFERRED_AUDIO_LANGUAGE = stringPreferencesKey("preferred_audio_language")
        private val KEY_PREFERRED_SUBTITLE_LANGUAGE = stringPreferencesKey("preferred_subtitle_language")
        private val KEY_SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
        private val KEY_EPG_TIME_OFFSET_MINUTES = intPreferencesKey("epg_time_offset_minutes")
        private val KEY_PLAYER_USER_AGENT = stringPreferencesKey("player_user_agent")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
    }
}
