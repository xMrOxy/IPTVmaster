package com.iptvmaster.app.core.network.parser

import com.iptvmaster.app.core.common.TimestampUtils
import com.iptvmaster.app.core.database.entity.EpgProgramEntity
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

@Singleton
class XmltvParser @Inject constructor() {

    suspend fun parseStreaming(
        profileId: Long,
        inputStream: InputStream,
        batchSize: Int = 500,
        onBatch: suspend (List<EpgProgramEntity>) -> Unit,
    ): Int {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser().apply {
            runCatching { setFeature("http://xmlpull.org/v1/doc/features.html#process-docdecl", false) }
            setInput(inputStream, "UTF-8")
        }

        val batch = ArrayList<EpgProgramEntity>(batchSize)
        var totalParsed = 0

        var inProgramme = false
        var channelId = ""
        var startMs: Long? = null
        var stopMs: Long? = null
        var title: String? = null
        var description: String? = null
        var currentTag: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name?.lowercase()
                    if (currentTag == "programme") {
                        inProgramme = true
                        channelId = parser.getAttributeValue(null, "channel")?.trim().orEmpty()
                        startMs = TimestampUtils.parseXmltvTimestamp(parser.getAttributeValue(null, "start"))
                        stopMs = TimestampUtils.parseXmltvTimestamp(parser.getAttributeValue(null, "stop"))
                        title = null
                        description = null
                    }
                }

                XmlPullParser.TEXT -> {
                    if (inProgramme) {
                        val text = parser.text?.trim()
                        if (!text.isNullOrEmpty()) {
                            when (currentTag) {
                                "title" -> if (title == null) title = text
                                "desc" -> if (description == null) description = text
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tagName = parser.name?.lowercase()
                    if (tagName == "programme" && inProgramme) {
                        val sMs = startMs
                        val eMs = stopMs
                        val cleanTitle = title?.trim()
                        if (channelId.isNotEmpty() && sMs != null && eMs != null && eMs > sMs && !cleanTitle.isNullOrEmpty()) {
                            batch.add(
                                EpgProgramEntity(
                                    profileId = profileId,
                                    epgChannelId = channelId,
                                    title = cleanTitle,
                                    description = description?.takeIf { it.isNotBlank() },
                                    startTimeMs = sMs,
                                    endTimeMs = eMs,
                                ),
                            )
                            totalParsed++
                            if (batch.size >= batchSize) {
                                onBatch(batch.toList())
                                batch.clear()
                            }
                        }
                        inProgramme = false
                    }
                    currentTag = null
                }
            }
            eventType = parser.next()
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }

        return totalParsed
    }
}
