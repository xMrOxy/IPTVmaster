package com.iptvmaster.app.core.network.parser

import com.iptvmaster.app.core.database.entity.EpgProgramEntity
import java.io.ByteArrayInputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class XmltvParserTest {

    private val parser = XmltvParser()

    @Test
    fun `parses valid programme elements and skips malformed ones`() = runTest {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE tv SYSTEM "xmltv.dtd">
            <tv generator-info-name="Cinevia">
              <channel id="rai1.it"><display-name>Rai 1</display-name></channel>
              <programme start="20261127140000 +0100" stop="20261127150000 +0100" channel="rai1.it">
                <title>TG1</title>
                <desc>Edizione del pomeriggio</desc>
              </programme>
              <programme start="invalid" stop="20261127160000 +0100" channel="rai1.it">
                <title>Invalid</title>
              </programme>
              <programme start="20261127150000 +0000" stop="20261127163000 +0000" channel="bbc1.uk">
                <title>BBC News</title>
              </programme>
            </tv>
        """.trimIndent()

        val programs = mutableListOf<EpgProgramEntity>()
        val count = parser.parseStreaming(
            profileId = 7L,
            inputStream = ByteArrayInputStream(xml.toByteArray()),
            batchSize = 1,
            onBatch = { programs.addAll(it) },
        )

        assertEquals(2, count)
        assertEquals(2, programs.size)
        assertEquals(7L, programs[0].profileId)
        assertEquals("rai1.it", programs[0].epgChannelId)
        assertEquals("TG1", programs[0].title)
        assertEquals("Edizione del pomeriggio", programs[0].description)
        assertEquals(3_600_000L, programs[0].endTimeMs - programs[0].startTimeMs)

        assertEquals("bbc1.uk", programs[1].epgChannelId)
        assertEquals("BBC News", programs[1].title)
        assertEquals(5_400_000L, programs[1].endTimeMs - programs[1].startTimeMs)
    }

    @Test
    fun `respects XML encoding declaration for ISO-8859-1 feeds`() = runTest {
        val xml = """
            <?xml version="1.0" encoding="ISO-8859-1"?>
            <tv>
              <programme start="20261127140000 +0100" stop="20261127150000 +0100" channel="rai1.it">
                <title>L'eredità - Caffè &amp; Più</title>
              </programme>
            </tv>
        """.trimIndent()

        val programs = mutableListOf<EpgProgramEntity>()
        val count = parser.parseStreaming(
            profileId = 1L,
            inputStream = ByteArrayInputStream(xml.toByteArray(Charsets.ISO_8859_1)),
            onBatch = { programs.addAll(it) },
        )

        assertEquals(1, count)
        assertEquals("L'eredità - Caffè & Più", programs.single().title)
    }
}
