package com.iptvmaster.app.core.common

import java.util.Calendar

data class CleanedTitle(
    val title: String,
    val year: Int? = null,
)

object TitleCleaner {
    private val YEAR_IN_BRACKETS = Regex("""[\(\[]\s*((?:19|20)\d{2})\s*[\)\]]""")
    private val LEADING_PROVIDER_PREFIX = Regex(
        """^\s*(?:\[[^\]]*\]|\([^)]*\)|[A-Z]{2,4}(?:\s*[:|]\s*|\s+[-–]\s+))+""",
    )
    private val BRACKETED_TAG = Regex("""\[[^\]]*\]|\([^)]*\)""")
    private val EPISODE_TAG = Regex("""\bS\d{1,2}\s*E\d{1,3}\b""", RegexOption.IGNORE_CASE)
    private val QUALITY_TOKEN = Regex(
        """\b(?:4K|UHD|FHD|HD|SD|2160p|1080p|720p|480p|WEB[\s\-]?DL|WEBRip|BluRay|BDRip|HDRip|BRRip|DVDRip|HEVC|H\.?26[45]|x26[45]|AAC|AC3|DTS|MULTI|SUB[\s\-]?ITA|ITA|ENG|EXTENDED|REMASTERED|UNRATED|PROPER|REPACK|CAM|TS)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING_YEAR = Regex("""(?:\s+|\s*[-–]\s*)((?:19|20)\d{2})$""")
    private val DOT_BETWEEN_WORD_CHARS = Regex("""(?<=\p{L})\.(?=\p{L}|\d)|(?<=\d)\.(?=\p{L})""")
    private val MULTI_DOT = Regex("""\.{2,}""")
    private val MULTI_SPACE = Regex("""\s+""")
    private val H26X_DOT = Regex("""\b([Hh])\.(26[45])\b""")

    fun cleanTitleAndExtractYear(
        rawTitle: String,
        maxYear: Int = Calendar.getInstance().get(Calendar.YEAR) + 1,
    ): CleanedTitle {
        val original = rawTitle.trim()
        if (original.isEmpty()) return CleanedTitle(title = "", year = null)

        val bracketYear = YEAR_IN_BRACKETS.findAll(original)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .lastOrNull { it in 1900..maxYear }

        var working = original.replace(LEADING_PROVIDER_PREFIX, " ")
        working = working.replace(BRACKETED_TAG, " ")
        working = working.replace(H26X_DOT, "$1$2")
        working = working.replace('_', ' ')
        if (!working.contains(' ') && working.count { it == '.' } >= 2) {
            working = working.replace('.', ' ')
        }
        working = working.replace(MULTI_DOT, " ")
        working = working.replace(DOT_BETWEEN_WORD_CHARS, " ")
        working = working.replace(EPISODE_TAG, " ")
        working = working.replace(QUALITY_TOKEN, " ")
        working = working.replace(MULTI_SPACE, " ").trim().trim('-', '–', '|', ':', '.', ',')

        var extractedYear = bracketYear
        if (extractedYear == null) {
            val match = TRAILING_YEAR.find(working)
            val candidate = match?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (match != null && candidate != null && candidate in 1900..maxYear) {
                val withoutYear = working.removeRange(match.range)
                    .trim()
                    .trim('-', '–', '|', ':', '.', ',')
                if (withoutYear.isNotBlank()) {
                    working = withoutYear
                    extractedYear = candidate
                }
            }
        }

        val cleaned = working.ifBlank { original }
        return CleanedTitle(title = cleaned, year = extractedYear)
    }
}
