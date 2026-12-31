package com.iptvmaster.app.core.database

import android.content.Context
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.iptvmaster.app.core.database.entity.CategoryEntity
import com.iptvmaster.app.core.database.entity.ChannelEntity
import com.iptvmaster.app.core.database.entity.EpgProgramEntity
import com.iptvmaster.app.core.database.entity.EpisodeEntity
import com.iptvmaster.app.core.database.entity.FavoriteEntity
import com.iptvmaster.app.core.database.entity.ProfileEntity
import com.iptvmaster.app.core.database.entity.SeriesEntity
import com.iptvmaster.app.core.database.entity.VodEntity
import com.iptvmaster.app.core.database.entity.WatchHistoryEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun profileDao_saveProfileUpdatePreservesChildChannels() = runTest {
        val profileId = db.profileDao().saveProfile(
            ProfileEntity(
                name = "Main",
                type = "XTREAM",
                serverUrl = "https://example.com",
                username = "user",
                password = "secret",
                createdAtMs = 100L,
            ),
        )
        assertTrue(profileId > 0L)

        db.channelDao().insertAll(
            listOf(
                ChannelEntity(
                    id = 10L,
                    profileId = profileId,
                    num = 1,
                    name = "Channel 1",
                    streamUrl = "https://example.com/live/10.m3u8",
                    categoryId = "1",
                ),
            ),
        )

        val saved = db.profileDao().getById(profileId)!!
        val updatedId = db.profileDao().saveProfile(saved.copy(accountStatus = "Active", lastSyncAtMs = 200L))
        assertEquals(profileId, updatedId)
        assertEquals(1, db.channelDao().countByProfile(profileId))
    }

    @Test
    fun categoryDao_liveAndVodShareSameCategoryIdIndependently() = runTest {
        val profileId = db.profileDao().saveProfile(
            ProfileEntity(name = "P1", type = "XTREAM", createdAtMs = 1L),
        )

        db.categoryDao().replaceByProfileAndType(
            profileId = profileId,
            type = "LIVE",
            categories = listOf(CategoryEntity(id = "1", profileId = profileId, type = "LIVE", name = "Live News")),
        )
        db.categoryDao().replaceByProfileAndType(
            profileId = profileId,
            type = "VOD",
            categories = listOf(CategoryEntity(id = "1", profileId = profileId, type = "VOD", name = "Action Movies")),
        )

        val liveCats = db.categoryDao().observeByType(profileId, "LIVE").first()
        val vodCats = db.categoryDao().observeByType(profileId, "VOD").first()

        assertEquals(listOf("Live News"), liveCats.map { it.name })
        assertEquals(listOf("Action Movies"), vodCats.map { it.name })
    }

    @Test
    fun channelDao_handlesLargeLongIdsSearchAndPagingSource() = runTest {
        val p1 = db.profileDao().saveProfile(ProfileEntity(name = "P1", type = "XTREAM", createdAtMs = 1L))
        val p2 = db.profileDao().saveProfile(ProfileEntity(name = "P2", type = "XTREAM", createdAtMs = 2L))

        db.channelDao().insertBatch(
            listOf(
                ChannelEntity(
                    id = 2144287060L,
                    profileId = p1,
                    num = 1,
                    name = "Rai 1",
                    streamUrl = "https://example.com/1.ts",
                    categoryId = "10",
                ),
                ChannelEntity(
                    id = 3000000000L,
                    profileId = p1,
                    num = 2,
                    name = "Rai 2",
                    streamUrl = "https://example.com/2.ts",
                    categoryId = "10",
                ),
                ChannelEntity(
                    id = 3000000000L,
                    profileId = p2,
                    num = 1,
                    name = "Rai Other Profile",
                    streamUrl = "https://example.com/other.ts",
                    categoryId = "10",
                ),
            ),
        )

        assertNotNull(db.channelDao().getById(p1, 2144287060L))
        assertNotNull(db.channelDao().getById(p1, 3000000000L))

        val searchResults = db.channelDao().search(p1, "Rai").first()
        assertEquals(listOf("Rai 1", "Rai 2"), searchResults.map { it.name })

        val pagingSource = db.channelDao().pagingSource(p1, null)
        val loadResult = pagingSource.load(
            PagingSource.LoadParams.Refresh(
                key = null,
                loadSize = 10,
                placeholdersEnabled = false,
            ),
        )
        assertTrue(loadResult is PagingSource.LoadResult.Page)
        val page = loadResult as PagingSource.LoadResult.Page
        assertEquals(2, page.data.size)
    }

    @Test
    fun epgDao_returnsCurrentAndNextAndMaxEndTime() = runTest {
        val p1 = db.profileDao().saveProfile(ProfileEntity(name = "P1", type = "XTREAM", createdAtMs = 1L))

        db.epgDao().insertBatch(
            listOf(
                EpgProgramEntity(
                    profileId = p1,
                    epgChannelId = "rai1.it",
                    title = "Past Show",
                    startTimeMs = 1000L,
                    endTimeMs = 2000L,
                ),
                EpgProgramEntity(
                    profileId = p1,
                    epgChannelId = "rai1.it",
                    title = "Current Show",
                    startTimeMs = 2000L,
                    endTimeMs = 4000L,
                ),
                EpgProgramEntity(
                    profileId = p1,
                    epgChannelId = "rai1.it",
                    title = "Next Show",
                    startTimeMs = 4000L,
                    endTimeMs = 6000L,
                ),
            ),
        )

        val currentAndNext = db.epgDao().getCurrentAndNextForChannel(p1, "rai1.it", nowMs = 3000L)
        assertEquals(listOf("Current Show", "Next Show"), currentAndNext.map { it.title })
        assertEquals(6000L, db.epgDao().getMaxEndTimeMs(p1))
    }

    @Test
    fun favoriteDao_toggleAddsAndRemovesAndUpdatesFlow() = runTest {
        val p1 = db.profileDao().saveProfile(ProfileEntity(name = "P1", type = "M3U", createdAtMs = 1L))
        val fav = FavoriteEntity(
            profileId = p1,
            contentType = "LIVE",
            contentId = 99L,
            title = "Channel 99",
            addedAtMs = 500L,
        )

        db.favoriteDao().isFavorite(p1, "LIVE", 99L).test {
            assertFalse(awaitItem())
            assertTrue(db.favoriteDao().toggle(fav))
            assertTrue(awaitItem())
            assertFalse(db.favoriteDao().toggle(fav))
            assertFalse(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun watchHistoryDao_upsertsAndSortsByUpdatedAtDesc() = runTest {
        val p1 = db.profileDao().saveProfile(ProfileEntity(name = "P1", type = "XTREAM", createdAtMs = 1L))

        db.watchHistoryDao().upsert(
            WatchHistoryEntity(
                profileId = p1,
                contentType = "VOD",
                contentId = 100L,
                seriesId = null,
                title = "Movie A",
                streamUrl = "https://example.com/movie.mp4",
                positionMs = 12_000L,
                durationMs = 120_000L,
                updatedAtMs = 1000L,
            ),
        )
        db.watchHistoryDao().upsert(
            WatchHistoryEntity(
                profileId = p1,
                contentType = "SERIES",
                contentId = 201L,
                seriesId = 200L,
                title = "Episode 1",
                subtitle = "S1E1",
                streamUrl = "https://example.com/ep1.mp4",
                positionMs = 30_000L,
                durationMs = 60_000L,
                updatedAtMs = 2000L,
            ),
        )

        val history = db.watchHistoryDao().observeContinueWatching(p1).first()
        assertEquals(listOf("Episode 1", "Movie A"), history.map { it.title })
        assertEquals(200L, history.first().seriesId)

        val vodOnly = db.watchHistoryDao().observeContinueWatchingByType(p1, "VOD", limit = 10).first()
        assertEquals(listOf("Movie A"), vodOnly.map { it.title })
        val seriesOnly = db.watchHistoryDao().observeContinueWatchingByType(p1, "SERIES", limit = 10).first()
        assertEquals(listOf("Episode 1"), seriesOnly.map { it.title })
    }

    @Test
    fun profileDelete_cascadesAcrossAllChildTables() = runTest {
        val p1 = db.profileDao().saveProfile(ProfileEntity(name = "P1", type = "XTREAM", createdAtMs = 1L))

        db.categoryDao().insertAll(listOf(CategoryEntity("1", p1, "LIVE", "Cat")))
        db.channelDao().insertAll(
            listOf(ChannelEntity(1L, p1, 1, "Ch", "https://example.com/1.ts", categoryId = "1")),
        )
        db.vodDao().insertAll(
            listOf(VodEntity(2L, p1, 1, "Vod", "https://example.com/2.mp4", categoryId = "1")),
        )
        db.seriesDao().insertAll(
            listOf(SeriesEntity(3L, p1, 1, "Series", categoryId = "1")),
        )
        db.episodeDao().insertAll(
            listOf(EpisodeEntity(4L, p1, 3L, 1, episodeNumber = 1, title = "Ep 1", streamUrl = "https://example.com/e1.mp4")),
        )
        db.epgDao().insertAll(
            listOf(EpgProgramEntity(profileId = p1, epgChannelId = "c1", title = "Show", startTimeMs = 1L, endTimeMs = 2L)),
        )
        db.favoriteDao().insert(FavoriteEntity(p1, "LIVE", 1L, "Ch", addedAtMs = 1L))
        db.watchHistoryDao().upsert(
            WatchHistoryEntity(p1, "VOD", 2L, null, "Vod", null, null, "https://example.com/2.mp4", 10L, 100L, 5L),
        )

        db.profileDao().deleteById(p1)

        assertTrue(db.categoryDao().observeByType(p1, "LIVE").first().isEmpty())
        assertEquals(0, db.channelDao().countByProfile(p1))
        assertEquals(0, db.vodDao().countByProfile(p1))
        assertEquals(0, db.seriesDao().countByProfile(p1))
        assertTrue(db.episodeDao().getBySeries(p1, 3L).isEmpty())
        assertTrue(db.epgDao().observeAllProgramsInWindow(p1, 0L, 100L).first().isEmpty())
        assertTrue(db.favoriteDao().observeByProfile(p1).first().isEmpty())
        assertTrue(db.watchHistoryDao().observeContinueWatching(p1).first().isEmpty())
    }
}
