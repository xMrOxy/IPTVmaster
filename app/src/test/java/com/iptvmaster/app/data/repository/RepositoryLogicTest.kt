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
import com.iptvmaster.app.core.database.entity.ChannelEntity
import com.iptvmaster.app.core.database.entity.EpgProgramEntity
import com.iptvmaster.app.core.database.entity.ProfileEntity
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.core.network.NetworkClientFactory
import com.iptvmaster.app.core.network.XtreamApiService
import com.iptvmaster.app.core.network.parser.M3uParser
import com.iptvmaster.app.core.network.parser.XmltvParser
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.ProfileType
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.domain.usecase.SaveAndSyncM3uUseCase
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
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

    @Test
    fun `EpgRepository preserves cached EPG on download failure and parses raw xml gz`() = runTest {
        val xmltvUrl = mockWebServer.url("/guide.xml.gz").toString()
        val profileId = database.profileDao().insert(
            ProfileEntity(
                name = "Demo",
                type = ProfileType.M3U.name,
                m3uUrl = "http://example.com/list.m3u",
                xmltvUrl = xmltvUrl,
            ),
        )
        database.epgDao().insertAll(
            listOf(
                EpgProgramEntity(
                    profileId = profileId,
                    epgChannelId = "rai1.it",
                    title = "Cached Show",
                    startTimeMs = 1_000L,
                    endTimeMs = 2_000L,
                ),
            ),
        )

        val epgRepo = EpgRepositoryImpl(
            database = database,
            profileDao = database.profileDao(),
            epgDao = database.epgDao(),
            apiService = apiService,
            xmltvParser = XmltvParser(),
            dispatchers = testDispatchers,
        )

        mockWebServer.enqueue(MockResponse().setResponseCode(500))
        val failed = epgRepo.syncXmltv(profileId)
        assertTrue(failed is AppResult.Error)
        assertEquals(
            "Cached Show",
            epgRepo.observeProgramsForChannel(profileId, "rai1.it", 0L, 5_000L).first().single().title,
        )

        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <programme start="20261212100000 +0000" stop="20261212110000 +0000" channel="rai1.it">
                <title>Gzip Show</title>
              </programme>
            </tv>
        """.trimIndent()
        val gzBytes = ByteArrayOutputStream().apply {
            GZIPOutputStream(this).use { it.write(xml.toByteArray(Charsets.UTF_8)) }
        }.toByteArray()
        mockWebServer.enqueue(
            MockResponse()
                .addHeader("Content-Type", "application/gzip")
                .setBody(okio.Buffer().write(gzBytes)),
        )

        val ok = epgRepo.syncXmltv(profileId)
        assertTrue(ok is AppResult.Success)
        assertEquals(1, (ok as AppResult.Success).data)
        val programs = epgRepo.observeProgramsForChannel(profileId, "rai1.it", 0L, Long.MAX_VALUE).first()
        assertEquals(listOf("Gzip Show"), programs.map { it.title })
    }

    @Test
    fun `CatalogRepository M3U sync preserves cache on failure and creates playable episodes for series`() = runTest {
        val m3uUrl = mockWebServer.url("/playlist.m3u").toString()
        val profileId = database.profileDao().insert(
            ProfileEntity(
                name = "M3U Demo",
                type = ProfileType.M3U.name,
                m3uUrl = m3uUrl,
            ),
        )
        database.channelDao().insertAll(
            listOf(
                ChannelEntity(
                    id = 1L,
                    profileId = profileId,
                    num = 1,
                    name = "Cached Channel",
                    streamUrl = "http://example.com/cached.m3u8",
                    categoryId = "News",
                ),
            ),
        )

        val catalogRepo = CatalogRepositoryImpl(
            database = database,
            profileDao = database.profileDao(),
            categoryDao = database.categoryDao(),
            channelDao = database.channelDao(),
            vodDao = database.vodDao(),
            seriesDao = database.seriesDao(),
            episodeDao = database.episodeDao(),
            apiService = apiService,
            m3uParser = M3uParser(),
            preferences = preferences,
            json = NetworkClientFactory.createJson(),
            dispatchers = testDispatchers,
        )

        mockWebServer.enqueue(MockResponse().setResponseCode(500))
        val failed = catalogRepo.syncProfile(profileId)
        assertTrue(failed is AppResult.Error)
        assertEquals(listOf("Cached Channel"), catalogRepo.observeTopChannels(profileId).first().map { it.name })

        val m3uBody = """
            #EXTM3U
            #EXTINF:-1 group-title="Live",Rai 1
            http://example.com/live/1.m3u8
            #EXTINF:-1 group-title="Serie TV",Dark S01E01
            http://example.com/series/dark_s01e01.mp4
        """.trimIndent()
        mockWebServer.enqueue(MockResponse().setBody(m3uBody))

        val ok = catalogRepo.syncProfile(profileId)
        assertTrue(ok is AppResult.Success)
        val seriesList = catalogRepo.observeTopSeries(profileId).first()
        assertEquals(1, seriesList.size)
        val detail = catalogRepo.getSeriesDetail(profileId, seriesList.single().id)
        assertTrue(detail is AppResult.Success)
        val episodes = (detail as AppResult.Success).data.second
        assertEquals(1, episodes.size)
        assertEquals("http://example.com/series/dark_s01e01.mp4", episodes.single().streamUrl)
    }

    @Test
    fun `CatalogRepository Xtream sync succeeds when live and series succeed despite partial failure`() = runTest {
        val serverUrl = mockWebServer.url("/").toString().trimEnd('/')
        val profileId = database.profileDao().insert(
            ProfileEntity(
                name = "Xtream Demo",
                type = ProfileType.XTREAM.name,
                serverUrl = serverUrl,
                username = "u",
                password = "p",
            ),
        )
        val catalogRepo = CatalogRepositoryImpl(
            database = database,
            profileDao = database.profileDao(),
            categoryDao = database.categoryDao(),
            channelDao = database.channelDao(),
            vodDao = database.vodDao(),
            seriesDao = database.seriesDao(),
            episodeDao = database.episodeDao(),
            apiService = apiService,
            m3uParser = M3uParser(),
            preferences = preferences,
            json = NetworkClientFactory.createJson(),
            dispatchers = testDispatchers,
        )

        // 3 category calls
        mockWebServer.enqueue(MockResponse().setBody("""[{"category_id":"1","category_name":"News"}]"""))
        mockWebServer.enqueue(MockResponse().setBody("""[]"""))
        mockWebServer.enqueue(MockResponse().setBody("""[{"category_id":"2","category_name":"Drama"}]"""))
        // live streams
        mockWebServer.enqueue(MockResponse().setBody("""[{"num":1,"name":"Rai 1","stream_id":10,"category_id":"1"}]"""))
        // vod streams fail all 3 retry attempts
        repeat(3) { mockWebServer.enqueue(MockResponse().setResponseCode(500)) }
        // series streams succeed
        mockWebServer.enqueue(MockResponse().setBody("""[{"num":1,"name":"Dark","series_id":20,"category_id":"2"}]"""))

        val res = catalogRepo.syncProfile(profileId)
        assertTrue(res is AppResult.Success)
        assertEquals(listOf("Rai 1"), catalogRepo.observeTopChannels(profileId).first().map { it.name })
        assertEquals(listOf("Dark"), catalogRepo.observeTopSeries(profileId).first().map { it.name })
    }

    @Test
    fun `SaveAndSyncM3uUseCase deletes ghost profile and preserves catalog when server returns HTML error page`() = runTest {
        val profileRepo = ProfileRepositoryImpl(
            profileDao = database.profileDao(),
            preferences = preferences,
            apiService = apiService,
            dispatchers = testDispatchers,
        )
        val catalogRepo = CatalogRepositoryImpl(
            database = database,
            profileDao = database.profileDao(),
            categoryDao = database.categoryDao(),
            channelDao = database.channelDao(),
            vodDao = database.vodDao(),
            seriesDao = database.seriesDao(),
            episodeDao = database.episodeDao(),
            apiService = apiService,
            m3uParser = M3uParser(),
            preferences = preferences,
            json = NetworkClientFactory.createJson(),
            dispatchers = testDispatchers,
        )
        val useCase = SaveAndSyncM3uUseCase(profileRepo, catalogRepo)

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("<html><body><h1>Account expired</h1></body></html>"),
        )

        val result = useCase(
            profileName = "Expired",
            m3uUrl = mockWebServer.url("/expired.m3u").toString(),
        )
        assertTrue(result is AppResult.Error)
        assertTrue(profileRepo.observeProfiles().first().isEmpty())
        assertEquals(null, profileRepo.getActiveProfile())
    }

    @Test
    fun `CatalogRepository syncSection refreshes only Live TV without wiping cached VOD and Series`() = runTest {
        val serverUrl = mockWebServer.url("/").toString().trimEnd('/')
        val profileId = database.profileDao().insert(
            ProfileEntity(
                name = "Xtream Section Demo",
                type = ProfileType.XTREAM.name,
                serverUrl = serverUrl,
                username = "u",
                password = "p",
            ),
        )
        database.vodDao().insertAll(
            listOf(
                com.iptvmaster.app.core.database.entity.VodEntity(
                    id = 50L,
                    profileId = profileId,
                    num = 1,
                    name = "Cached Movie",
                    streamUrl = "http://example.com/movie/50.mp4",
                    categoryId = "Movies",
                ),
            ),
        )
        database.seriesDao().insertAll(
            listOf(
                com.iptvmaster.app.core.database.entity.SeriesEntity(
                    id = 60L,
                    profileId = profileId,
                    num = 1,
                    name = "Cached Series",
                    categoryId = "Series",
                ),
            ),
        )

        val catalogRepo = CatalogRepositoryImpl(
            database = database,
            profileDao = database.profileDao(),
            categoryDao = database.categoryDao(),
            channelDao = database.channelDao(),
            vodDao = database.vodDao(),
            seriesDao = database.seriesDao(),
            episodeDao = database.episodeDao(),
            apiService = apiService,
            m3uParser = M3uParser(),
            preferences = preferences,
            json = NetworkClientFactory.createJson(),
            dispatchers = testDispatchers,
        )

        mockWebServer.enqueue(MockResponse().setBody("""[{"category_id":"1","category_name":"News"}]"""))
        mockWebServer.enqueue(MockResponse().setBody("""[{"num":1,"name":"New Rai 1","stream_id":11,"category_id":"1"}]"""))

        val res = catalogRepo.syncSection(profileId, MediaType.LIVE)
        assertTrue(res is AppResult.Success)
        assertEquals(listOf("New Rai 1"), catalogRepo.observeTopChannels(profileId).first().map { it.name })
        assertEquals(listOf("Cached Movie"), catalogRepo.observeTopVods(profileId).first().map { it.name })
        assertEquals(listOf("Cached Series"), catalogRepo.observeTopSeries(profileId).first().map { it.name })
    }
}
