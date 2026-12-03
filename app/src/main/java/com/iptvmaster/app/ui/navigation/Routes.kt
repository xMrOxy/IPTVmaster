package com.iptvmaster.app.ui.navigation

import android.net.Uri
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest

sealed class Route(val route: String) {
    data object Login : Route("login")
    data object Home : Route("home")
    data object LiveTv : Route("live")
    data object Vod : Route("vod")
    data object Series : Route("series")
    data object Epg : Route("epg")
    data object Search : Route("search")
    data object Settings : Route("settings")
    data object SettingsCategory : Route("settings/{category}") {
        fun create(categoryName: String): String = "settings/$categoryName"
    }
    data object SpeedTest : Route("speedtest")

    data object VodDetail : Route("vod_detail/{vodId}") {
        fun create(vodId: Long): String = "vod_detail/$vodId"
    }

    data object SeriesDetail : Route("series_detail/{seriesId}") {
        fun create(seriesId: Long): String = "series_detail/$seriesId"
    }

    data object Player : Route(
        "player?profileId={profileId}&contentType={contentType}&contentId={contentId}" +
            "&seriesId={seriesId}&title={title}&subtitle={subtitle}&artworkUrl={artworkUrl}" +
            "&streamUrl={streamUrl}&resumeMs={resumeMs}",
    ) {
        fun create(req: PlaybackRequest): String {
            val encodedTitle = Uri.encode(req.title)
            val encodedSubtitle = Uri.encode(req.subtitle.orEmpty())
            val encodedArtwork = Uri.encode(req.artworkUrl.orEmpty())
            val encodedStream = Uri.encode(req.streamUrl)
            val sId = req.seriesId ?: -1L
            return "player?profileId=${req.profileId}&contentType=${req.contentType.name}" +
                "&contentId=${req.contentId}&seriesId=$sId&title=$encodedTitle" +
                "&subtitle=$encodedSubtitle&artworkUrl=$encodedArtwork" +
                "&streamUrl=$encodedStream&resumeMs=${req.resumePositionMs}"
        }
    }
}

enum class TopLevelDestination(
    val route: String,
    val label: String,
) {
    HOME(Route.Home.route, "Home"),
    LIVE(Route.LiveTv.route, "Live TV"),
    VOD(Route.Vod.route, "Film"),
    SERIES(Route.Series.route, "Serie TV"),
    EPG(Route.Epg.route, "Guida EPG"),
    SEARCH(Route.Search.route, "Cerca"),
}

fun parseMediaType(raw: String?): MediaType =
    runCatching { MediaType.valueOf(raw ?: MediaType.LIVE.name) }.getOrDefault(MediaType.LIVE)
