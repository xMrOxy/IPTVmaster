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
}
