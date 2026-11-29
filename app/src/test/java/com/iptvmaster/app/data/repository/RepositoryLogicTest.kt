package com.iptvmaster.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.database.AppDatabase
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.network.NetworkClientFactory
import com.iptvmaster.app.core.network.XtreamApiService
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.ProfileType
import com.iptvmaster.app.domain.model.WatchHistoryItem
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RepositoryLogicTest {

    private lateinit var database: AppDatabase
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var preferences: UserPreferencesDataStore
    private lateinit var mockWebServer: MockWebServer
    private lateinit var apiService: XtreamApiService
    private lateinit var tempFile: File

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempFile = File.createTempFile("repo_test_prefs", ".preferences_pb", context.cacheDir)
        dataStore = PreferenceDataStoreFactory.create(produceFile = { tempFile })
        preferences = UserPreferencesDataStore(dataStore)
        mockWebServer = MockWebServer().apply { start() }
        val json = NetworkClientFactory.createJson()
        val okHttp = NetworkClientFactory.createOkHttpClient()
        val retrofit = NetworkClientFactory.createRetrofit(okHttp, json)
        apiService = retrofit.create(XtreamApiService::class.java)
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
        database.close()
        tempFile.delete()
    }

    @Test
    fun `ProfileRepository logs into Xtream API and saves active profile`() = runTest {
        mockWebServer.enqueue(
            MockResponse().setBody(
                """
                {
                  "user_info": {
                    "username": "testuser",
                    "auth": 1,
                    "status": "Active",
                    "exp_date": "1893456000",
                    "max_connections": "2"
                  },
                  "server_info": {
                    "url": "127.0.0.1"
                  }
                }
                """.trimIndent(),
            ),
        )

        val repo = ProfileRepositoryImpl(
            profileDao = database.profileDao(),
            preferences = preferences,
            apiService = apiService,
            dispatchers = testDispatchers,
        )

        val serverUrl = mockWebServer.url("/").toString().trimEnd('/')
        val res = repo.loginXtream("Casa", serverUrl, "testuser", "secret")
        assertTrue(res is AppResult.Success)
        val profile = (res as AppResult.Success).data
        assertEquals("Casa", profile.name)
        assertEquals(ProfileType.XTREAM, profile.type)
        assertEquals("Active", profile.accountStatus)

        val active = repo.getActiveProfile()
        assertNotNull(active)
        assertEquals(profile.id, active!!.id)
    }

    @Test
    fun `UserLibraryRepository toggles favorites and persists watch history resume position`() = runTest {
        val profileId = database.profileDao().insert(
            com.iptvmaster.app.core.database.entity.ProfileEntity(
                name = "Demo",
                type = ProfileType.M3U.name,
                m3uUrl = "http://example.com/list.m3u",
            ),
        )
        val libraryRepo = UserLibraryRepositoryImpl(
            favoriteDao = database.favoriteDao(),
            watchHistoryDao = database.watchHistoryDao(),
            dispatchers = testDispatchers,
        )

        val added = libraryRepo.toggleFavorite(profileId, MediaType.LIVE, 100L, "Rai 1", null)
        assertTrue(added)
        assertEquals(1, libraryRepo.observeFavorites(profileId).first().size)

        val removed = libraryRepo.toggleFavorite(profileId, MediaType.LIVE, 100L, "Rai 1", null)
        assertFalse(removed)
        assertEquals(0, libraryRepo.observeFavorites(profileId).first().size)

        libraryRepo.saveWatchProgress(
            WatchHistoryItem(
                profileId = profileId,
                contentType = MediaType.VOD,
                contentId = 200L,
                title = "Inception",
                streamUrl = "http://example.com/movie.mp4",
                positionMs = 123_456L,
                durationMs = 600_000L,
                updatedAtMs = 1_000L,
            ),
        )
        val resume = libraryRepo.getResumePositionMs(profileId, MediaType.VOD, 200L)
        assertEquals(123_456L, resume)
    }
}
