package com.iptvmaster.app.ui.vod

import android.net.Uri
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrailerUrlFilterTest {

    @Test
    fun allowsOnlyHttpsYoutubeDomains() {
        assertTrue(isAllowedTrailerUrl(Uri.parse("https://www.youtube-nocookie.com/embed/YoHD9XEInc0")))
        assertTrue(isAllowedTrailerUrl(Uri.parse("https://youtube.com/watch?v=YoHD9XEInc0")))
        assertTrue(isAllowedTrailerUrl(Uri.parse("https://rr1---sn.googlevideo.com/videoplayback")))
        assertTrue(isAllowedTrailerUrl(Uri.parse("https://i.ytimg.com/vi/YoHD9XEInc0/hqdefault.jpg")))

        assertFalse(isAllowedTrailerUrl(Uri.parse("http://www.youtube.com/watch?v=YoHD9XEInc0")))
        assertFalse(isAllowedTrailerUrl(Uri.parse("https://youtube.attacker.com/phish")))
        assertFalse(isAllowedTrailerUrl(Uri.parse("https://evil-youtube.example/x")))
        assertFalse(isAllowedTrailerUrl(Uri.parse("file:///etc/passwd")))
        assertFalse(isAllowedTrailerUrl(null))
    }
}
