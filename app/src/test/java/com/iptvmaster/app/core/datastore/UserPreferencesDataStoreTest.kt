package com.iptvmaster.app.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class UserPreferencesDataStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createDataStore(testScope: TestScope): UserPreferencesDataStore {
        val prefsFile = tempFolder.newFile("test_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope.backgroundScope,
            produceFile = { prefsFile },
        )
        return UserPreferencesDataStore(dataStore)
    }

    @Test
    fun defaultEmissions_matchExpectedDefaults() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createDataStore(this)

        prefs.activeProfileId.test {
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.preferredLiveFormat.test {
            assertEquals("m3u8", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.subtitlesEnabled.test {
            assertEquals(false, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.epgTimeOffsetMinutes.test {
            assertEquals(0, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.playerUserAgent.test {
            assertEquals(UserPreferencesDataStore.DEFAULT_USER_AGENT, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.liveMiniPlayerOnBack.test {
            assertEquals(true, awaitItem())
            prefs.setLiveMiniPlayerOnBack(false)
            assertEquals(false, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.autoSyncOnStartup.test {
            assertEquals(false, awaitItem())
            prefs.setAutoSyncOnStartup(true)
            assertEquals(true, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.epgRefreshIntervalHours.test {
            assertEquals(UserPreferencesDataStore.DEFAULT_EPG_REFRESH_INTERVAL_HOURS, awaitItem())
            prefs.setEpgRefreshIntervalHours(UserPreferencesDataStore.EPG_REFRESH_NEVER)
            assertEquals(UserPreferencesDataStore.EPG_REFRESH_NEVER, awaitItem())
            prefs.setEpgRefreshIntervalHours(999)
            assertEquals(UserPreferencesDataStore.DEFAULT_EPG_REFRESH_INTERVAL_HOURS, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun activeProfileId_updatesAndClearsCorrectly() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createDataStore(this)

        prefs.activeProfileId.test {
            assertNull(awaitItem())
            prefs.setActiveProfileId(7L)
            assertEquals(7L, awaitItem())
            prefs.setActiveProfileId(null)
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun preferredLiveFormat_normalizesValidAndRejectsInvalid() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createDataStore(this)

        prefs.preferredLiveFormat.test {
            assertEquals("m3u8", awaitItem())
            prefs.setPreferredLiveFormat("ts")
            assertEquals("ts", awaitItem())
            prefs.setPreferredLiveFormat("avi")
            assertEquals("m3u8", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clearAll_restoresDefaults() = runTest(UnconfinedTestDispatcher()) {
        val prefs = createDataStore(this)

        prefs.setActiveProfileId(5L)
        prefs.setPreferredLiveFormat("ts")
        prefs.setSubtitlesEnabled(true)
        prefs.setEpgTimeOffsetMinutes(60)
        prefs.setPlayerUserAgent("CustomPlayer/2.0")
        prefs.setAutoSyncOnStartup(true)

        prefs.clearAll()

        prefs.activeProfileId.test {
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.preferredLiveFormat.test {
            assertEquals("m3u8", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.subtitlesEnabled.test {
            assertEquals(false, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.epgTimeOffsetMinutes.test {
            assertEquals(0, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.playerUserAgent.test {
            assertEquals(UserPreferencesDataStore.DEFAULT_USER_AGENT, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        prefs.autoSyncOnStartup.test {
            assertEquals(false, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
