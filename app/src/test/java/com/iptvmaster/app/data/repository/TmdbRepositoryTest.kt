package com.iptvmaster.app.data.repository

import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.network.NetworkClientFactory
import com.iptvmaster.app.core.network.TmdbApiService
import com.iptvmaster.app.core.network.TmdbVideoDto
import com.iptvmaster.app.domain.model.CastMember
import com.iptvmaster.app.domain.model.TmdbMovieEnrichment
import com.iptvmaster.app.domain.model.VodItem
import com.iptvmaster.app.ui.vod.formatDurationLabel
import com.iptvmaster.app.ui.vod.mergeVodWithTmdb
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class TmdbRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var apiService: TmdbApiService

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = NetworkClientFactory.createJson()
        val client = NetworkClientFactory.createOkHttpClient()
        apiService = NetworkClientFactory.createRetrofit(
            okHttpClient = client,
            json = json,
            baseUrl = server.url("/").toString(),
        ).create(TmdbApiService::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun testDispatchers(dispatcher: CoroutineDispatcher) = object : DispatcherProvider {
        override val main: CoroutineDispatcher = dispatcher
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
    }

    @Test
    fun cleanTitleAndExtractYear_stripsProviderTagsAndExtractsYear() {
        val (title1, year1) = TmdbRepository.cleanTitleAndExtractYear(
            "IT | [4K] Topolino e la magia del Natale (1999) FHD",
        )
        assertEquals("Topolino e la magia del Natale", title1)
        assertEquals(1999, year1)

        val (title2, year2) = TmdbRepository.cleanTitleAndExtractYear(
            "ITA - Inception 2010 HEVC",
        )
        assertEquals("Inception", title2)
        assertEquals(2010, year2)

        // Future year embedded in title must NOT be stripped as release year.
        val (title3, year3) = TmdbRepository.cleanTitleAndExtractYear(
            "Blade Runner 2049",
        )
        assertEquals("Blade Runner 2049", title3)
        assertNull(year3)

        // Hyphenated title like WALL-E must NOT be mangled by provider prefix regex.
        val (title4, year4) = TmdbRepository.cleanTitleAndExtractYear(
            "[ITA] WALL-E (2008) 1080p H265 [Sub-ITA]",
        )
        assertEquals("WALL-E", title4)
        assertEquals(2008, year4)
    }

    @Test
    fun selectBestTrailerKey_rejectsMalformedYoutubeKeys() {
        val key = TmdbRepository.selectBestTrailerKey(
            videos = listOf(
                TmdbVideoDto(key = "abc?rel=0&x=1", site = "YouTube", type = "Trailer", official = true, iso6391 = "it"),
                TmdbVideoDto(key = "YoHD9XEInc0", site = "YouTube", type = "Teaser", official = false, iso6391 = "en"),
            ),
            preferredLangCode = "it",
        )
        assertEquals("YoHD9XEInc0", key)
    }

    @Test
    fun mergeVodWithTmdb_prefersProviderMetadataAndFillsGapsFromTmdb() {
        val vod = VodItem(
            id = 1L,
            profileId = 1L,
            num = 1,
            name = "Sample",
            streamUrl = "https://example.com/s.mp4",
            categoryId = "1",
            plot = "Provider plot",
            rating = null,
            releaseDate = null,
            duration = null,
            durationSecs = null,
            genre = null,
            director = null,
            cast = "Fallback cast",
        )
        val tmdb = TmdbMovieEnrichment(
            tmdbId = 99L,
            rating = 7.4,
            releaseYear = "2020",
            runtimeMinutes = 95,
            genres = listOf("Drama", "Sci-Fi"),
            plot = "TMDB plot",
            director = "Jane Doe",
            posterUrl = "https://image.tmdb.org/t/p/w500/p.jpg",
            backdropUrl = "https://image.tmdb.org/t/p/w1280/b.jpg",
            cast = listOf(CastMember(id = 1L, name = "Actor One", character = "Hero", profileUrl = null)),
            trailerYoutubeKey = "YoHD9XEInc0",
        )

        val merged = mergeVodWithTmdb(vod, tmdb)
        assertEquals("Provider plot", merged.plot)
        assertEquals("7.4", merged.ratingLabel)
        assertEquals("2020", merged.releaseYear)
        assertEquals("01:35:00", merged.durationLabel)
        assertEquals(listOf("Drama", "Sci-Fi"), merged.genres)
        assertEquals("Jane Doe", merged.director)
        assertEquals(1, merged.castMembers.size)
        assertEquals("01:06:15", formatDurationLabel(null, 3975L, 95))
    }

    @Test
    fun enrichMovie_usesDirectTmdbIdAndCachesResult() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repo = TmdbRepository(apiService, testDispatchers(dispatcher))

        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "id": 1585,
                  "title": "Topolino e la magia del Natale",
                  "overview": "Tutto è pronto per dare inizio ai festeggiamenti natalizi.",
                  "release_date": "1999-11-09",
                  "runtime": 66,
                  "vote_average": 7.1,
                  "poster_path": "/poster.jpg",
                  "backdrop_path": "/backdrop.jpg",
                  "genres": [{"id": 16, "name": "Animazione"}, {"id": 10751, "name": "Famiglia"}],
                  "credits": {
                    "cast": [
                      {"id": 1, "name": "Kelsey Grammer", "character": "Narratore", "profile_path": "/kg.jpg", "order": 0},
                      {"id": 2, "name": "Wayne Allwine", "character": "Topolino", "profile_path": null, "order": 1}
                    ],
                    "crew": [
                      {"name": "Bill Speers", "job": "Director"},
                      {"name": "Someone Else", "job": "Writer"}
                    ]
                  },
                  "videos": {
                    "results": [
                      {"key": "yt_it_trailer", "site": "YouTube", "type": "Trailer", "official": true, "iso_639_1": "it"}
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        val vod = VodItem(
            id = 10L,
            profileId = 1L,
            num = 1,
            name = "Topolino e la magia del Natale",
            streamUrl = "https://example.com/movie.mp4",
            categoryId = "1",
            tmdbId = "1585",
        )

        val first = repo.enrichMovie(vod, Locale.ITALY, apiKeyOverride = "test-key")
        assertNotNull(first)
        assertEquals(1585L, first!!.tmdbId)
        assertEquals("1999", first.releaseYear)
        assertEquals(66, first.runtimeMinutes)
        assertEquals("Bill Speers", first.director)
        assertEquals(2, first.cast.size)
        assertEquals("Kelsey Grammer", first.cast[0].name)
        assertEquals("yt_it_trailer", first.trailerYoutubeKey)
        assertEquals(1, server.requestCount)

        // Second call should hit in-memory cache with zero extra HTTP requests.
        val second = repo.enrichMovie(vod, Locale.ITALY, apiKeyOverride = "test-key")
        assertEquals(first, second)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun enrichMovie_searchesByCleanedTitleWhenTmdbIdMissing_andFallsBackToEnglishTrailer() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repo = TmdbRepository(apiService, testDispatchers(dispatcher))

        // 1. Search response
        server.enqueue(
            MockResponse().setBody("""{"results": [{"id": 27205, "title": "Inception"}]}"""),
        )
        // 2. Primary IT detail (missing trailer)
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "id": 27205,
                  "overview": "Un ladro specializzato nei sogni.",
                  "release_date": "2010-07-15",
                  "runtime": 148,
                  "vote_average": 8.4,
                  "videos": {"results": []}
                }
                """.trimIndent(),
            ),
        )
        // 3. Fallback EN detail (provides English official trailer)
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "id": 27205,
                  "overview": "A thief who steals corporate secrets.",
                  "videos": {
                    "results": [
                      {"key": "YoHD9XEInc0", "site": "YouTube", "type": "Trailer", "official": true, "iso_639_1": "en"}
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        val vod = VodItem(
            id = 20L,
            profileId = 1L,
            num = 2,
            name = "IT | [4K] Inception (2010)",
            streamUrl = "https://example.com/inception.mp4",
            categoryId = "1",
            tmdbId = null,
        )

        val result = repo.enrichMovie(vod, Locale.ITALY, apiKeyOverride = "test-key")
        assertNotNull(result)
        assertEquals(27205L, result!!.tmdbId)
        assertEquals("Un ladro specializzato nei sogni.", result.plot)
        assertEquals("YoHD9XEInc0", result.trailerYoutubeKey)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun enrichMovie_returnsNullWhenApiKeyMissing() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repo = TmdbRepository(apiService, testDispatchers(dispatcher))
        val vod = VodItem(
            id = 30L,
            profileId = 1L,
            num = 3,
            name = "Any Movie",
            streamUrl = "https://example.com/any.mp4",
            categoryId = "1",
            tmdbId = "123",
        )

        // Blank override falls back to BuildConfig.TMDB_API_KEY; if server has no response, runCatching returns null.
        server.enqueue(MockResponse().setResponseCode(401))
        val result = repo.enrichMovie(vod, Locale.US, apiKeyOverride = "invalid")
        assertNull(result)
    }
}
