package com.iptvmaster.app.core.player

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.SubtitleParser
import androidx.test.core.app.ApplicationProvider
import com.iptvmaster.app.core.datastore.PlayerPrefsSnapshot
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import io.mockk.every
import io.mockk.mockk
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater
import kotlinx.coroutines.flow.flowOf
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IptvSubtitleSupportTest {

    @Test
    fun subtitleParserFactorySupportsVobSubAndStandardFormats() {
        val factory = IptvSubtitleParserFactory()
        val mimes = listOf(
            MimeTypes.APPLICATION_VOBSUB,
            MimeTypes.APPLICATION_SUBRIP,
            MimeTypes.TEXT_SSA,
            MimeTypes.TEXT_VTT,
            MimeTypes.APPLICATION_TX3G,
            MimeTypes.APPLICATION_PGS,
        )
        mimes.forEach { mime ->
            val fmt = Format.Builder().setSampleMimeType(mime).build()
            assertTrue("Expected support for $mime", factory.supportsFormat(fmt))
        }
        val vobFmt = Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_VOBSUB).build()
        assertEquals(Format.CUE_REPLACEMENT_BEHAVIOR_REPLACE, factory.getCueReplacementBehavior(vobFmt))
        assertTrue(factory.create(vobFmt) is VobSubSubtitleParser)
    }

    @Test
    fun extractorsFactoryWrapsMatroskaForSsaCompatibility() {
        val factory = IptvExtractorsFactory(IptvSubtitleParserFactory())
        val extractors = factory.createExtractors()
        assertTrue(extractors.any { it is SsaCompatibleMatroskaExtractor && it.underlyingImplementation is MatroskaExtractor })
    }

    @Test
    fun ssaCodecIdIsRewrittenWithoutChangingOffsets() {
        val raw = byteArrayOf(0x86.toByte(), 0x8A.toByte()) +
            "S_TEXT/SSA".toByteArray(StandardCharsets.US_ASCII) +
            byteArrayOf(0x01, 0x02)
        SsaHeaderRewritingInput.rewriteSsaCodecId(raw, 0, raw.size)
        val expected = byteArrayOf(0x86.toByte(), 0x8A.toByte()) +
            "S_TEXT/ASS".toByteArray(StandardCharsets.US_ASCII) +
            byteArrayOf(0x01, 0x02)
        assertEquals(expected.toList(), raw.toList())
    }

    @Test
    fun vobSubParserDecodesCompressedIdxAndSpuPacket() {
        val idxText = "size: 720x576\npalette: 000000, ffffff, 112233, 445566\n"
            .toByteArray(StandardCharsets.UTF_8)
        val deflater = Deflater()
        deflater.setInput(idxText)
        deflater.finish()
        val compressedIdx = ByteArrayOutputStream().use { out ->
            val buf = ByteArray(128)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n > 0) out.write(buf, 0, n)
            }
            deflater.end()
            out.toByteArray()
        }

        // Build minimal SPU packet for a 4x2 box at (10, 20)
        // Top field at offset 4 (line 0: 4 pixels color 1 -> nibble 0x0, wait 4 pixels: 0x11 = run 4 color 1 -> 0x11, 0x00 align)
        // Wait: 4 pixels in 1st nibble>=4: run 3 color 1 (0xD = 1101) + run 1 color 1 (0x5 = 0101) => byte 0xD5
        // Bottom field at offset 5: 0xD5
        // Control sequence at offset 6:
        //   DCSQ1 @ 6: date=0, next=32 -> cmd 03(2B) + 04(2B) + 05(6B) + 06(4B) + 01(start) + FF(end)
        val spu = ByteArrayOutputStream()
        // placeholders for spuSize & ctrlOffset
        spu.write(0); spu.write(0)
        spu.write(0); spu.write(6) // ctrlOffset = 6
        spu.write(0xD5) // offset 4: top field (line 0, 4px color 1)
        spu.write(0xD5) // offset 5: bottom field (line 1, 4px color 1)

        // offset 6: DCSQ 1 (date=0, next=26)
        val dcsq2Offset = 6 + 4 + (3 + 3 + 7 + 5 + 1 + 1) // 6 + 24 = 30
        spu.write(0); spu.write(0)
        spu.write((dcsq2Offset ushr 8) and 0xFF); spu.write(dcsq2Offset and 0xFF)
        // 0x03 palette: [c3=3, c2=2, c1=1, c0=0]
        spu.write(0x03); spu.write(0x32); spu.write(0x10)
        // 0x04 alpha: [a3=F, a2=F, a1=F, a0=0]
        spu.write(0x04); spu.write(0xFF); spu.write(0xF0)
        // 0x05 area: x1=10, x2=13, y1=20, y2=21 -> b0=0x00, b1=0xA0, b2=0x0D, b3=0x01, b4=0x40, b5=0x15
        spu.write(0x05)
        spu.write(0x00); spu.write(0xA0); spu.write(0x0D)
        spu.write(0x01); spu.write(0x40); spu.write(0x15)
        // 0x06 field offsets: top=4, bottom=5
        spu.write(0x06); spu.write(0x00); spu.write(0x04); spu.write(0x00); spu.write(0x05)
        // 0x01 start, 0xFF end
        spu.write(0x01); spu.write(0xFF)

        // offset 30: DCSQ 2 (date=90 ticks -> ~1.024s, next=30, 0x02 stop, 0xFF)
        spu.write(0x00); spu.write(90)
        spu.write((dcsq2Offset ushr 8) and 0xFF); spu.write(dcsq2Offset and 0xFF)
        spu.write(0x02); spu.write(0xFF)

        val packet = spu.toByteArray()
        packet[0] = ((packet.size ushr 8) and 0xFF).toByte()
        packet[1] = (packet.size and 0xFF).toByte()

        val parser = VobSubSubtitleParser(listOf(compressedIdx))
        var emitted: CuesWithTiming? = null
        parser.parse(packet, 0, packet.size, SubtitleParser.OutputOptions.allCues()) {
            emitted = it
        }
        assertNotNull(emitted)
        assertEquals(1, emitted!!.cues.size)
        val cue = emitted!!.cues.first()
        assertNotNull(cue.bitmap)
        assertEquals(4, cue.bitmap!!.width)
        assertEquals(2, cue.bitmap!!.height)
        // Pixel (0, 0) uses colorIdx[1] = palette[1] = 0xFFFFFF with alpha FF
        assertEquals(0xFFFFFFFF.toInt(), cue.bitmap!!.getPixel(0, 0))
        assertTrue(emitted!!.durationUs > 1_000_000L)
    }

    @Test
    fun playerControllerAttachesLocalExternalSubtitleViaDefaultDataSource() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = mockk<UserPreferencesDataStore>(relaxed = true)
        every { prefs.playerUserAgent } returns flowOf("IPTVmaster/1.0")
        every { prefs.httpTimeoutSeconds } returns flowOf(15)
        every { prefs.playerBufferPreset } returns flowOf("balanced")
        every { prefs.latestPlayerPrefs } returns null
        every { prefs.playerPrefsSnapshot } returns flowOf(
            PlayerPrefsSnapshot(
                userAgent = "VLC/3.0.20",
                timeoutSeconds = 30L,
                bufferPreset = "balanced",
                decoderMode = "auto",
                preferredAudioLanguage = null,
                preferredSubtitleLanguage = null,
                subtitlesEnabled = false,
                defaultAudioBoostDb = 0,
            ),
        )

        val srtFile = File(context.cacheDir, "sub_unit_test.srt")
        srtFile.writeText("1\n00:00:00,000 --> 00:00:02,000\nCiao!\n")

        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(404))
            val controller = IptvPlayerController(context, OkHttpClient(), prefs)
            controller.play(server.url("/movie/1.mp4").toString())
            val track = ExternalSubtitleTrack(
                id = "online:1",
                uri = Uri.fromFile(srtFile),
                mimeType = MimeTypes.APPLICATION_SUBRIP,
                language = "it",
                label = "Italian (Online)",
            )
            controller.attachExternalSubtitle(track)
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(track, controller.state.value.activeExternalSubtitle)
            val player = controller.getOrCreatePlayer()
            assertEquals(false, player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT))
            assertEquals(1, player.currentMediaItem?.localConfiguration?.subtitleConfigurations?.size)
            assertEquals(
                Uri.fromFile(srtFile),
                player.currentMediaItem?.localConfiguration?.subtitleConfigurations?.first()?.uri,
            )
            controller.selectSubtitleTrack(null)
            assertEquals(null, controller.state.value.activeExternalSubtitle)
            controller.release()
        } finally {
            srtFile.delete()
            server.shutdown()
        }
    }

    @Test
    fun vobSubParserCapsOversizedHeaderWithoutCrashing() {
        val oversized = ByteArray(300 * 1024) { 0x41 }
        val parser = VobSubSubtitleParser(listOf(oversized))
        var emitted: CuesWithTiming? = null
        parser.parse(byteArrayOf(0, 4, 0, 0), 0, 4, SubtitleParser.OutputOptions.allCues()) {
            emitted = it
        }
        assertNotNull(emitted)
        assertTrue(emitted!!.cues.isEmpty())
    }
}
