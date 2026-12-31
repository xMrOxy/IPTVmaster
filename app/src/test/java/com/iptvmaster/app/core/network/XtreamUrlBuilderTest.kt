package com.iptvmaster.app.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class XtreamUrlBuilderTest {

    @Test
    fun `normalizes clean, multi-line pasted, and endpoint-suffixed Xtream server URLs`() {
        assertEquals(
            "https://iptv.example.com",
            XtreamUrlBuilder.normalizeServerBaseUrl("https://iptv.example.com/"),
        )
        assertEquals(
            "https://iptv.example.com",
            XtreamUrlBuilder.normalizeServerBaseUrl(
                "Url server: https://iptv.example.com\nUsername: 123\nPassword: abc",
            ),
        )
        assertEquals(
            "https://iptv.example.com",
            XtreamUrlBuilder.normalizeServerBaseUrl(
                "https://iptv.example.com/get.php?username=123&password=abc",
            ),
        )
        assertEquals(
            "http://example.com:8080",
            XtreamUrlBuilder.normalizeServerBaseUrl("example.com:8080"),
        )
        assertEquals(
            "https://iptv.example.com/player_api.php",
            XtreamUrlBuilder.playerApiUrl("https://iptv.example.com"),
        )
    }

    @Test
    fun `encodes special characters in Xtream credentials for xmltv and media URLs`() {
        val user = "u/ser#1"
        val pass = "p&ss?w%20+d/x"

        assertEquals(
            "https://iptv.example.com/xmltv.php?username=u%2Fser%231&password=p%26ss%3Fw%2520%2Bd%2Fx",
            XtreamUrlBuilder.xmltvUrl("https://iptv.example.com", user, pass),
        )
        assertEquals(
            "https://iptv.example.com/live/u%2Fser%231/p&ss%3Fw%2520+d%2Fx/101.m3u8",
            XtreamUrlBuilder.liveStreamUrl("https://iptv.example.com", user, pass, 101L, "m3u8"),
        )
        assertEquals(
            "https://iptv.example.com/movie/u%2Fser%231/p&ss%3Fw%2520+d%2Fx/202.mp4",
            XtreamUrlBuilder.vodStreamUrl("https://iptv.example.com", user, pass, 202L, "mp4"),
        )
        assertEquals(
            "https://iptv.example.com/series/u%2Fser%231/p&ss%3Fw%2520+d%2Fx/303.mkv",
            XtreamUrlBuilder.seriesEpisodeUrl("https://iptv.example.com", user, pass, 303L, "mkv"),
        )
    }

    @Test
    fun `applyLiveFormat rewrites live stream extension without touching vod or series`() {
        assertEquals(
            "https://iptv.example.com/live/u/p/101.ts",
            XtreamUrlBuilder.applyLiveFormat("https://iptv.example.com/live/u/p/101.m3u8", "ts"),
        )
        assertEquals(
            "https://iptv.example.com/live/u/p/101.m3u8",
            XtreamUrlBuilder.applyLiveFormat("https://iptv.example.com/live/u/p/101.ts", "m3u8"),
        )
        assertEquals(
            "https://iptv.example.com/movie/u/p/202.mp4",
            XtreamUrlBuilder.applyLiveFormat("https://iptv.example.com/movie/u/p/202.mp4", "ts"),
        )
    }
}
