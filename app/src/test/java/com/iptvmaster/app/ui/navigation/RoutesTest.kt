package com.iptvmaster.app.ui.navigation

import android.net.Uri
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoutesTest {

    @Test
    fun playerRoute_preservesPercentEncodedTokensAndSpecialCharsWithoutDoubleDecode() {
        val streamUrl = "https://cdn.example.com/live/123.m3u8?token=abc%2Fdef%3D%3D&sig=a%2Bb"
        val title = "100% Wolf & Co."
        val route = Route.Player.create(
            PlaybackRequest(
                profileId = 1L,
                contentType = MediaType.LIVE,
                contentId = 42L,
                title = title,
                streamUrl = streamUrl,
            ),
        )

        // Navigation Compose decodes query parameters once when parsing the route URI.
        val parsed = Uri.parse("android-app://androidx.navigation/$route")
        assertEquals(streamUrl, parsed.getQueryParameter("streamUrl"))
        assertEquals(title, parsed.getQueryParameter("title"))
    }
}
