package com.iptvmaster.app.core.network.parser

import com.iptvmaster.app.domain.model.MediaType
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

data class M3uEntry(
    val id: Long,
    val num: Int,
    val name: String,
    val streamUrl: String,
    val logoUrl: String?,
    val groupTitle: String,
    val tvgId: String?,
    val mediaType: MediaType,
    val containerExtension: String,
)

data class M3uParseSummary(
    val xmltvUrl: String?,
    val totalCount: Int,
)

@Singleton
class M3uParser @Inject constructor() {

    suspend fun parseStreaming(
        inputStream: InputStream,
        batchSize: Int = 500,
        onHeaderXmltvUrl: suspend (String) -> Unit = {},
        onBatch: suspend (List<M3uEntry>) -> Unit,
    ): M3uParseSummary {
        val reader = BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8), 64 * 1024)
        var detectedXmltvUrl: String? = null
        var pendingMeta: PendingExtInf? = null
        var pendingGroupOverride: String? = null
        val batch = ArrayList<M3uEntry>(batchSize)
        var index = 0

        reader.useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim().removePrefix("\uFEFF")
                if (line.isEmpty()) continue

                if (line.startsWith("#EXTM3U", ignoreCase = true)) {
                    val xmltv = extractAttribute(line, "url-tvg")
                        ?: extractAttribute(line, "x-tvg-url")
                    if (!xmltv.isNullOrBlank()) {
                        detectedXmltvUrl = xmltv.trim()
                        onHeaderXmltvUrl(detectedXmltvUrl!!)
                    }
                    continue
                }

                if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                    pendingMeta = parseExtInf(line)
                    continue
                }

                if (line.startsWith("#EXTGRP:", ignoreCase = true)) {
                    pendingGroupOverride = line.substringAfter(':').trim().takeIf { it.isNotEmpty() }
                    continue
                }

                if (line.startsWith("#")) continue
                if (!line.contains("://")) {
                    pendingMeta = null
                    pendingGroupOverride = null
                    continue
                }

                // Stream URL line
                index++
                val meta = pendingMeta
                val group = pendingGroupOverride ?: meta?.groupTitle ?: UNCATEGORIZED
                val name = meta?.displayName?.ifBlank { null } ?: "Channel $index"
                val mediaType = classifyMediaType(line, group)
                val extension = extractExtension(line)
                val entryId = stableIdForUrl(line, index)

                batch.add(
                    M3uEntry(
                        id = entryId,
                        num = index,
                        name = name,
                        streamUrl = line,
                        logoUrl = meta?.tvgLogo,
                        groupTitle = group,
                        tvgId = meta?.tvgId,
                        mediaType = mediaType,
                        containerExtension = extension,
                    ),
                )

                pendingMeta = null
                pendingGroupOverride = null

                if (batch.size >= batchSize) {
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
        }

        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }

        return M3uParseSummary(
            xmltvUrl = detectedXmltvUrl,
            totalCount = index,
        )
    }

    private fun parseExtInf(line: String): PendingExtInf {
        val commaIndex = findMetadataCommaIndex(line)
        val headerPart = if (commaIndex >= 0) line.substring(0, commaIndex) else line
        val titlePart = if (commaIndex >= 0) line.substring(commaIndex + 1).trim() else ""

        val tvgId = extractAttribute(headerPart, "tvg-id")?.takeIf { it.isNotBlank() }
        val tvgName = extractAttribute(headerPart, "tvg-name")?.takeIf { it.isNotBlank() }
        val tvgLogo = extractAttribute(headerPart, "tvg-logo")?.takeIf { it.isNotBlank() }
        val groupTitle = extractAttribute(headerPart, "group-title")?.takeIf { it.isNotBlank() }

        return PendingExtInf(
            tvgId = tvgId,
            tvgLogo = tvgLogo,
            groupTitle = groupTitle,
            displayName = titlePart.ifBlank { tvgName.orEmpty() },
        )
    }

    private fun findMetadataCommaIndex(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return -1
    }

    private fun extractAttribute(source: String, key: String): String? {
        val (quotedRegex, unquotedRegex) = ATTRIBUTE_REGEXES[key] ?: buildAttributeRegexPair(key)
        quotedRegex.find(source)?.let { return it.groupValues[1].trim() }
        return unquotedRegex.find(source)?.groupValues?.get(1)?.trim()
    }

    private fun classifyMediaType(url: String, groupTitle: String): MediaType {
        val lowerUrl = url.lowercase()
        val lowerGroup = groupTitle.lowercase()
        return when {
            "/series/" in lowerUrl ||
                "series" in lowerGroup ||
                "serie tv" in lowerGroup ||
                "serietv" in lowerGroup -> MediaType.SERIES
            "/movie/" in lowerUrl ||
                lowerUrl.endsWith(".mp4") ||
                lowerUrl.endsWith(".mkv") ||
                lowerUrl.endsWith(".avi") ||
                "vod" in lowerGroup ||
                "film" in lowerGroup ||
                "movie" in lowerGroup -> MediaType.VOD
            else -> MediaType.LIVE
        }
    }

    private fun extractExtension(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val ext = clean.substringAfterLast('.', "").lowercase()
        return if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) ext else "m3u8"
    }

    private fun stableIdForUrl(url: String, fallbackIndex: Int): Long {
        var hash = 1125899906842597L
        for (ch in url) {
            hash = 31L * hash + ch.code
        }
        val positive = hash and 0x7FFFFFFFFFFFFFFFL
        return if (positive == 0L) fallbackIndex.toLong() else positive
    }

    private data class PendingExtInf(
        val tvgId: String?,
        val tvgLogo: String?,
        val groupTitle: String?,
        val displayName: String,
    )

    companion object {
        const val UNCATEGORIZED = "Uncategorized"

        private val ATTRIBUTE_REGEXES: Map<String, Pair<Regex, Regex>> = listOf(
            "url-tvg",
            "x-tvg-url",
            "tvg-id",
            "tvg-name",
            "tvg-logo",
            "group-title",
        ).associateWith { buildAttributeRegexPair(it) }

        private fun buildAttributeRegexPair(key: String): Pair<Regex, Regex> {
            val escaped = Regex.escape(key)
            return Regex("""(?:^|\s)$escaped\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE) to
                Regex("""(?:^|\s)$escaped\s*=\s*([^\s,]+)""", RegexOption.IGNORE_CASE)
        }
    }
}
