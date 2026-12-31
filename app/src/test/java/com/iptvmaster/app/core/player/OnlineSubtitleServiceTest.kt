package com.iptvmaster.app.core.player

import android.content.Context
import androidx.media3.common.MimeTypes
import androidx.test.core.app.ApplicationProvider
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.network.NetworkClientFactory
import com.iptvmaster.app.domain.model.MediaType
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineSubtitleServiceTest {
    private lateinit var server: MockWebServer
    private lateinit var service: OnlineSubtitleService

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dispatchers = object : DispatcherProvider {
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
            override val default: CoroutineDispatcher = Dispatchers.Unconfined
            override val main: CoroutineDispatcher = Dispatchers.Unconfined
        }
        val baseUrl = server.url("/").toString().trimEnd('/')
        service = OnlineSubtitleService(
            context = context,
            okHttpClient = OkHttpClient(),
            json = NetworkClientFactory.createJson(),
            dispatchers = dispatchers,
            cinemetaBaseUrl = baseUrl,
            openSubtitlesBaseUrl = baseUrl,
            requireHttpsDownloads = false,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun cleanTitleQueryStripsIptvNoiseAndExtractsYear() {
        val vod = OnlineSubtitleService.cleanTitleQuery("[ITA] WALL-E (2008) 1080p H265 [Sub-ITA]")
        assertEquals("WALL-E", vod.title)
        assertEquals(2008, vod.year)

        val dotted = OnlineSubtitleService.cleanTitleQuery("Breaking.Bad.S01E01.720p.BluRay.x264")
        assertEquals("Breaking Bad", dotted.title)

        val futureYear = OnlineSubtitleService.cleanTitleQuery("Blade Runner 2049")
        assertEquals("Blade Runner 2049", futureYear.title)
        assertEquals(null, futureYear.year)
    }

    @Test
    fun downloadRejectsHttpWhenHttpsRequiredAndClearsCache() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dispatchers = object : DispatcherProvider {
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
            override val default: CoroutineDispatcher = Dispatchers.Unconfined
            override val main: CoroutineDispatcher = Dispatchers.Unconfined
        }
        val baseUrl = server.url("/").toString().trimEnd('/')
        val strictService = OnlineSubtitleService(
            context = context,
            okHttpClient = OkHttpClient(),
            json = NetworkClientFactory.createJson(),
            dispatchers = dispatchers,
            cinemetaBaseUrl = baseUrl,
            openSubtitlesBaseUrl = baseUrl,
            requireHttpsDownloads = true,
        )
        val candidate = OnlineSubtitleCandidate(
            id = "http-1",
            url = "$baseUrl/sub.srt",
            languageCode3 = "ita",
            languageCode1 = "it",
            languageLabel = "Italian",
            fileName = "sub.srt",
            releaseName = null,
            formatLabel = "SRT",
        )
        assertTrue(strictService.downloadSubtitle(candidate).isFailure)

        val dir = java.io.File(context.cacheDir, "subtitles").apply { mkdirs() }
        val dummy = java.io.File(dir, "dummy.srt").apply { writeText("test") }
        assertTrue(dummy.exists())
        strictService.clearCachedSubtitles()
        assertTrue(!dummy.exists())
    }

    @Test
    fun parseSeasonEpisodeExtractsSeriesNumbers() {
        assertEquals(2 to 5, OnlineSubtitleService.parseSeasonEpisode("S2E5 • Five", "Breaking Bad"))
        assertEquals(1 to 12, OnlineSubtitleService.parseSeasonEpisode(null, "Show 1x12 Title"))
    }

    @Test
    fun searchAndDownloadMovieSubtitlesPrioritizesPreferredLanguage() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/catalog/movie/top/") -> MockResponse().setBody(
                        """{"metas":[{"id":"tt0910970","imdb_id":"tt0910970","name":"WALL·E","releaseInfo":"2008"}]}""",
                    )
                    path == "/subtitles/movie/tt0910970.json" -> MockResponse().setBody(
                        """
                        {
                          "subtitles": [
                            {"id":"1","url":"$baseUrl/dl/eng.srt","lang":"eng","subtitleFileName":"walle.en.srt"},
                            {"id":"2","url":"$baseUrl/dl/ita.srt","lang":"ita","subtitleFileName":"walle.it.srt"}
                          ]
                        }
                        """.trimIndent(),
                    )
                    path == "/dl/ita.srt" -> MockResponse().setBody("1\n00:00:01,000 --> 00:00:03,000\nCiao EVA\n")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val searchResult = service.searchSubtitles(
            rawQuery = "WALL-E (2008) 1080p",
            mediaType = MediaType.VOD,
            preferredLanguage = "it",
        ).getOrThrow()

        assertEquals("WALL·E", searchResult.matchedTitle)
        assertEquals("tt0910970", searchResult.imdbId)
        assertEquals(2, searchResult.candidates.size)
        assertEquals("it", searchResult.candidates.first().languageCode1)

        val downloaded = service.downloadSubtitle(searchResult.candidates.first()).getOrThrow()
        assertEquals(MimeTypes.APPLICATION_SUBRIP, downloaded.mimeType)
        assertEquals("it", downloaded.language)
        assertTrue(java.io.File(downloaded.uri.path!!).exists())
    }

    @Test
    fun searchSeriesQueriesSeasonAndEpisode() = runTest {
        val baseUrl = server.url("/").toString().trimEnd('/')
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/catalog/series/top/") -> MockResponse().setBody(
                        """{"metas":[{"id":"tt0903747","imdb_id":"tt0903747","name":"Breaking Bad","releaseInfo":"2008-2013"}]}""",
                    )
                    path == "/subtitles/series/tt0903747:2:3.json" -> MockResponse().setBody(
                        """{"subtitles":[{"id":"9","url":"$baseUrl/dl/bb.vtt","lang":"eng","subtitleFileName":"bb.vtt"}]}""",
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val res = service.searchSubtitles(
            rawQuery = "Breaking Bad",
            mediaType = MediaType.SERIES,
            season = 2,
            episode = 3,
        ).getOrThrow()

        assertEquals("tt0903747", res.imdbId)
        assertEquals(1, res.candidates.size)
        assertEquals("VTT", res.candidates.first().formatLabel)
        assertEquals(
            MimeTypes.TEXT_VTT,
            OnlineSubtitleService.inferSubtitleMimeType("http://x/sub", "sub.vtt", ByteArray(0)),
        )
        assertEquals(
            MimeTypes.TEXT_SSA,
            OnlineSubtitleService.inferSubtitleMimeType("http://x/sub", "sub.txt", "[Script Info]\n".toByteArray(StandardCharsets.UTF_8)),
        )
    }
}
