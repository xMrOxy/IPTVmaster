package com.iptvmaster.app.data.mapper

import com.iptvmaster.app.core.network.dto.XtreamCategoryDto
import com.iptvmaster.app.core.network.dto.XtreamEpgListingDto
import com.iptvmaster.app.core.network.dto.XtreamEpisodeDto
import com.iptvmaster.app.core.network.dto.XtreamEpisodeInfoDto
import com.iptvmaster.app.core.network.dto.XtreamLiveStreamDto
import com.iptvmaster.app.core.network.dto.XtreamSeriesDto
import com.iptvmaster.app.core.network.dto.XtreamVodStreamDto
import com.iptvmaster.app.domain.model.MediaType
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XtreamDtoMappersTest {

    @Test
    fun `maps Xtream category, live, vod, series and episode DTOs accurately`() {
        val cat = XtreamCategoryDto(categoryId = "10", categoryName = "Sport", parentId = 0)
            .toEntity(profileId = 1L, type = MediaType.LIVE, sortOrder = 2)
        assertEquals("10", cat.id)
        assertEquals("Sport", cat.name)
        assertEquals("LIVE", cat.type)

        val live = XtreamLiveStreamDto(
            num = 5,
            name = "Sky Sport",
            streamId = 555L,
            streamIcon = "https://img/sky.png",
            epgChannelId = "sky.it",
            categoryId = "10",
            tvArchive = true,
        ).toEntity(1L, "https://host.tld", "user", "pass", "ts")
        assertEquals("https://host.tld/live/user/pass/555.ts", live.streamUrl)
        assertTrue(live.hasArchive)

        val vod = XtreamVodStreamDto(
            num = 1,
            name = "Dune",
            streamId = 888L,
            categoryId = "20",
            containerExtension = "mkv",
            rating = 8.4,
        ).toEntity(1L, "https://host.tld", "user", "pass")
        assertEquals("https://host.tld/movie/user/pass/888.mkv", vod.streamUrl)
        assertEquals(8.4, vod.rating!!, 0.01)

        val series = XtreamSeriesDto(
            num = 2,
            name = "Dark",
            seriesId = 999L,
            categoryId = "30",
        ).toEntity(1L)
        assertEquals(999L, series.id)
        assertEquals("Dark", series.name)

        val episode = XtreamEpisodeDto(
            id = 4444L,
            episodeNum = 3,
            title = "Past and Present",
            containerExtension = "mp4",
            season = 1,
            info = XtreamEpisodeInfoDto(plot = "Plot", duration = "50m"),
        ).toEntity(1L, 999L, 1, "Season 1", "https://host.tld", "user", "pass")
        assertEquals("https://host.tld/series/user/pass/4444.mp4", episode.streamUrl)
        assertEquals(1, episode.seasonNumber)
        assertEquals(3, episode.episodeNumber)
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun `maps Xtream short EPG listing with Base64 title and description`() {
        val encodedTitle = Base64.encode("Champions League".toByteArray())
        val encodedDesc = Base64.encode("Live match".toByteArray())

        val entity = XtreamEpgListingDto(
            id = "1",
            epgId = "sky.it",
            title = encodedTitle,
            description = encodedDesc,
            startTimestamp = 1_700_000_000L,
            stopTimestamp = 1_700_003_600L,
        ).toEntity(profileId = 2L, fallbackChannelId = "fallback")

        assertNotNull(entity)
        assertEquals("Champions League", entity!!.title)
        assertEquals("Live match", entity.description)
        assertEquals(1_700_000_000_000L, entity.startTimeMs)
        assertEquals(1_700_003_600_000L, entity.endTimeMs)
    }
}
