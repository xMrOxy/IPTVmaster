package com.iptvmaster.app.core.network.parser

import com.iptvmaster.app.domain.model.MediaType
import java.io.ByteArrayInputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class M3uParserTest {

    private val parser = M3uParser()

    @Test
    fun `parses header url-tvg, attributes, EXTGRP, and classifies LIVE VOD SERIES`() = runTest {
        val m3u = """
            #EXTM3U url-tvg="https://epg.example.com/guide.xml"
            #EXTINF:-1 tvg-id="rai1.it" tvg-logo="https://img/rai1.png" group-title="Italia",Rai 1 HD
            http://stream.example.com/live/u/p/101.m3u8
            #EXTINF:-1 tvg-logo="https://img/movie.jpg" group-title="Movies",Inception (2010)
            http://stream.example.com/movie/u/p/202.mp4
            #EXTINF:-1 group-title="General",Breaking Bad S01E01
            #EXTGRP:TV Series
            http://stream.example.com/series/u/p/303.mkv
        """.trimIndent()

        var detectedXmltv: String? = null
        val collected = mutableListOf<M3uEntry>()

        val summary = parser.parseStreaming(
            inputStream = ByteArrayInputStream(m3u.toByteArray()),
            batchSize = 2,
            onHeaderXmltvUrl = { detectedXmltv = it },
            onBatch = { collected.addAll(it) },
        )

        assertEquals("https://epg.example.com/guide.xml", detectedXmltv)
        assertEquals("https://epg.example.com/guide.xml", summary.xmltvUrl)
        assertEquals(3, summary.totalCount)
        assertEquals(3, collected.size)

        assertEquals("Rai 1 HD", collected[0].name)
        assertEquals("rai1.it", collected[0].tvgId)
        assertEquals("Italia", collected[0].groupTitle)
        assertEquals(MediaType.LIVE, collected[0].mediaType)

        assertEquals("Inception (2010)", collected[1].name)
        assertEquals(MediaType.VOD, collected[1].mediaType)
        assertEquals("mp4", collected[1].containerExtension)

        assertEquals("Breaking Bad S01E01", collected[2].name)
        assertEquals("TV Series", collected[2].groupTitle)
        assertEquals(MediaType.SERIES, collected[2].mediaType)
        assertEquals("mkv", collected[2].containerExtension)
    }

    @Test
    fun `streams large playlists in batches`() = runTest {
        val sb = StringBuilder("#EXTM3U\n")
        repeat(1205) { idx ->
            sb.append("#EXTINF:-1 group-title=\"Group\",Channel $idx\n")
            sb.append("http://example.com/live/$idx.ts\n")
        }

        val batchSizes = mutableListOf<Int>()
        val summary = parser.parseStreaming(
            inputStream = ByteArrayInputStream(sb.toString().toByteArray()),
            batchSize = 500,
            onBatch = { batchSizes.add(it.size) },
        )

        assertNull(summary.xmltvUrl)
        assertEquals(1205, summary.totalCount)
        assertEquals(listOf(500, 500, 205), batchSizes)
    }

    @Test
    fun `ignores HTML error pages and keeps Serie A sports groups as LIVE`() = runTest {
        val html = "<html>\n<body>Account expired</body>\n</html>\n"
        val htmlCollected = mutableListOf<M3uEntry>()
        val htmlSummary = parser.parseStreaming(
            inputStream = ByteArrayInputStream(html.toByteArray()),
            onBatch = { htmlCollected.addAll(it) },
        )
        assertEquals(0, htmlSummary.totalCount)
        assertEquals(0, htmlCollected.size)

        val sportsM3u = """
            #EXTM3U
            #EXTINF:-1 group-title="DAZN Serie A",Inter vs Milan
            http://stream.example.com/live/1.m3u8
            #EXTINF:-1 group-title="Serie TV",Dark S01E01
            http://stream.example.com/vod/dark.mp4
        """.trimIndent()
        val collected = mutableListOf<M3uEntry>()
        parser.parseStreaming(
            inputStream = ByteArrayInputStream(sportsM3u.toByteArray()),
            onBatch = { collected.addAll(it) },
        )
        assertEquals(2, collected.size)
        assertEquals(MediaType.LIVE, collected[0].mediaType)
        assertEquals(MediaType.SERIES, collected[1].mediaType)
    }
}
