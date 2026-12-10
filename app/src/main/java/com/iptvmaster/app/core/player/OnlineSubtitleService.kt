package com.iptvmaster.app.core.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MimeTypes
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.domain.model.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

data class OnlineSubtitleCandidate(
    val id: String,
    val url: String,
    val languageCode3: String,
    val languageCode1: String?,
    val languageLabel: String,
    val fileName: String,
    val releaseName: String?,
    val formatLabel: String,
)

data class OnlineSubtitleSearchResult(
    val matchedTitle: String?,
    val matchedYear: String?,
    val imdbId: String?,
    val candidates: List<OnlineSubtitleCandidate>,
)

data class CleanedTitleQuery(
    val title: String,
    val year: Int?,
)

@Serializable
private data class CinemetaSearchResponse(
    val metas: List<CinemetaMetaDto> = emptyList(),
)

@Serializable
private data class CinemetaMetaDto(
    val id: String = "",
    @SerialName("imdb_id")
    val imdbId: String? = null,
    val name: String = "",
    val releaseInfo: String? = null,
)

@Serializable
private data class OpenSubtitlesResponse(
    val subtitles: List<OpenSubtitleDto> = emptyList(),
)

@Serializable
private data class OpenSubtitleDto(
    val id: String = "",
    val url: String = "",
    val lang: String = "",
    val subtitleFileName: String? = null,
    val movieReleaseName: String? = null,
    val releaseFormat: String? = null,
)

@Singleton
class OnlineSubtitleService(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
    private val cinemetaBaseUrl: String,
    private val openSubtitlesBaseUrl: String,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        okHttpClient: OkHttpClient,
        json: Json,
        dispatchers: DispatcherProvider,
    ) : this(
        context = context,
        okHttpClient = okHttpClient,
        json = json,
        dispatchers = dispatchers,
        cinemetaBaseUrl = DEFAULT_CINEMETA_BASE_URL,
        openSubtitlesBaseUrl = DEFAULT_OPENSUBTITLES_BASE_URL,
    )

    suspend fun searchSubtitles(
        rawQuery: String,
        mediaType: MediaType,
        season: Int? = null,
        episode: Int? = null,
        preferredLanguage: String? = null,
    ): Result<OnlineSubtitleSearchResult> = withContext(dispatchers.io) {
        runCatching {
            val cleaned = cleanTitleQuery(rawQuery)
            val queryText = cleaned.title.ifBlank { rawQuery.trim() }
            require(queryText.isNotBlank()) { "Query is empty" }

            val directImdb = IMDB_REGEX.find(rawQuery)?.value
            val meta = if (directImdb != null) {
                CinemetaMetaDto(id = directImdb, imdbId = directImdb, name = queryText, releaseInfo = cleaned.year?.toString())
            } else {
                resolveCinemetaMeta(
                    queryText = queryText,
                    preferredYear = cleaned.year,
                    mediaType = mediaType,
                )
            }

            val imdbId = meta?.imdbId?.takeIf { it.startsWith("tt") }
                ?: meta?.id?.takeIf { it.startsWith("tt") }
                ?: return@runCatching OnlineSubtitleSearchResult(
                    matchedTitle = null,
                    matchedYear = null,
                    imdbId = null,
                    candidates = emptyList(),
                )

            val subsUrl = when (mediaType) {
                MediaType.SERIES -> {
                    val s = (season ?: 1).coerceAtLeast(1)
                    val e = (episode ?: 1).coerceAtLeast(1)
                    "$openSubtitlesBaseUrl/subtitles/series/$imdbId:$s:$e.json"
                }
                else -> "$openSubtitlesBaseUrl/subtitles/movie/$imdbId.json"
            }

            val body = executeGet(subsUrl)
            val parsed = json.decodeFromString<OpenSubtitlesResponse>(body)
            val prefIso1 = normalizeIso1(preferredLanguage)

            val candidates = parsed.subtitles
                .asSequence()
                .filter { it.url.isNotBlank() }
                .distinctBy { it.url }
                .map { dto ->
                    val code3 = dto.lang.trim().lowercase(Locale.US)
                    val code1 = iso3ToIso1(code3)
                    val label = languageDisplayName(code1, code3)
                    val fileName = dto.subtitleFileName?.takeIf { it.isNotBlank() }
                        ?: dto.movieReleaseName?.takeIf { it.isNotBlank() }
                        ?: "${meta?.name ?: queryText}.srt"
                    val format = detectFormatBadge(dto.url, fileName)
                    OnlineSubtitleCandidate(
                        id = dto.id.ifBlank { dto.url.hashCode().toString() },
                        url = dto.url,
                        languageCode3 = code3,
                        languageCode1 = code1,
                        languageLabel = label,
                        fileName = fileName,
                        releaseName = dto.movieReleaseName?.takeIf { it.isNotBlank() && it != fileName },
                        formatLabel = format,
                    )
                }
                .sortedWith(
                    compareBy<OnlineSubtitleCandidate>(
                        { candidate ->
                            when {
                                prefIso1 != null && candidate.languageCode1 == prefIso1 -> 0
                                candidate.languageCode1 == "it" -> 1
                                candidate.languageCode1 == "en" -> 2
                                else -> 3
                            }
                        },
                        { it.languageLabel.lowercase(Locale.US) },
                        { it.fileName.lowercase(Locale.US) },
                    ),
                )
                .toList()

            OnlineSubtitleSearchResult(
                matchedTitle = meta?.name?.takeIf { it.isNotBlank() },
                matchedYear = meta?.releaseInfo?.takeIf { it.isNotBlank() },
                imdbId = imdbId,
                candidates = candidates,
            )
        }
    }

    suspend fun downloadSubtitle(
        candidate: OnlineSubtitleCandidate,
    ): Result<ExternalSubtitleTrack> = withContext(dispatchers.io) {
        runCatching {
            val bytes = executeGetBytes(candidate.url)
            require(bytes.isNotEmpty()) { "Empty subtitle file" }

            val mimeType = inferSubtitleMimeType(candidate.url, candidate.fileName, bytes)
            val ext = when (mimeType) {
                MimeTypes.TEXT_VTT -> "vtt"
                MimeTypes.TEXT_SSA -> "ass"
                else -> "srt"
            }

            val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
            val safeId = candidate.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val outFile = File(dir, "sub_${safeId}.$ext")
            outFile.writeBytes(bytes)

            val trackLabel = buildString {
                append(candidate.languageLabel)
                append(" (Online)")
            }

            ExternalSubtitleTrack(
                id = "online:${candidate.id}",
                uri = Uri.fromFile(outFile),
                mimeType = mimeType,
                language = candidate.languageCode1 ?: candidate.languageCode3.takeIf { it.isNotBlank() },
                label = trackLabel,
            )
        }
    }

    private fun resolveCinemetaMeta(
        queryText: String,
        preferredYear: Int?,
        mediaType: MediaType,
    ): CinemetaMetaDto? {
        val catalogType = if (mediaType == MediaType.SERIES) "series" else "movie"
        val encoded = URLEncoder.encode(queryText, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val url = "$cinemetaBaseUrl/catalog/$catalogType/top/search=$encoded.json"
        val body = executeGet(url)
        val metas = json.decodeFromString<CinemetaSearchResponse>(body).metas
        if (metas.isEmpty()) return null
        if (preferredYear != null) {
            val yearText = preferredYear.toString()
            metas.firstOrNull { it.releaseInfo?.contains(yearText) == true }?.let { return it }
        }
        return metas.first()
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} for $url")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun executeGetBytes(url: String): ByteArray {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} for $url")
            }
            return response.body?.bytes() ?: ByteArray(0)
        }
    }

    companion object {
        private const val DEFAULT_CINEMETA_BASE_URL = "https://v3-cinemeta.strem.io"
        private const val DEFAULT_OPENSUBTITLES_BASE_URL = "https://opensubtitles-v3.strem.io"

        private val IMDB_REGEX = Regex("\\btt\\d{6,10}\\b", RegexOption.IGNORE_CASE)
        private val YEAR_REGEX = Regex("(?:\\(|\\[|\\s)((?:19|20)\\d{2})(?:\\)|\\]|\\b)")
        private val BRACKET_TAG_REGEX = Regex("\\[[^\\]]*]|\\([^)]*(?:ita|eng|sub|4k|uhd|hdr|1080p|720p|h264|h265|hevc|x264|x265|bluray|web|dvd|rip|multi)[^)]*\\)", RegexOption.IGNORE_CASE)
        private val SERIES_EP_TOKEN_REGEX = Regex("\\bS\\d{1,2}E\\d{1,3}\\b|\\b\\d{1,2}x\\d{1,3}\\b", RegexOption.IGNORE_CASE)
        private val SEASON_EPISODE_EXTRACT_REGEX = Regex("S(\\d{1,2})\\s*E(\\d{1,3})", RegexOption.IGNORE_CASE)
        private val ALT_SEASON_EPISODE_REGEX = Regex("(\\d{1,2})x(\\d{1,3})", RegexOption.IGNORE_CASE)
        private val NOISE_TOKEN_REGEX = Regex(
            "\\b(?:2160p|1080p|720p|480p|4k|uhd|fhd|hd|hdr|hdr10|dv|dolby|h264|h265|hevc|x264|x265|web-?dl|webrip|bluray|bdrip|dvdrip|ita|eng|sub-?ita|multi|dual|ac3|aac|dts)\\b",
            RegexOption.IGNORE_CASE,
        )

        private val ISO3_TO_ISO1 = mapOf(
            "ita" to "it",
            "eng" to "en",
            "spa" to "es",
            "fra" to "fr",
            "fre" to "fr",
            "deu" to "de",
            "ger" to "de",
            "por" to "pt",
            "pob" to "pt",
            "nld" to "nl",
            "dut" to "nl",
            "rus" to "ru",
            "pol" to "pl",
            "tur" to "tr",
            "ara" to "ar",
            "jpn" to "ja",
            "kor" to "ko",
            "zho" to "zh",
            "chi" to "zh",
            "ron" to "ro",
            "rum" to "ro",
            "ces" to "cs",
            "cze" to "cs",
            "ell" to "el",
            "gre" to "el",
            "hun" to "hu",
            "swe" to "sv",
            "nor" to "no",
            "dan" to "da",
            "fin" to "fi",
            "heb" to "he",
            "hrv" to "hr",
            "srp" to "sr",
            "bul" to "bg",
            "ukr" to "uk",
            "ind" to "id",
        )

        fun cleanTitleQuery(rawTitle: String): CleanedTitleQuery {
            val year = YEAR_REGEX.findAll(rawTitle).lastOrNull()?.groupValues?.getOrNull(1)?.toIntOrNull()
            var normalized = rawTitle.replace('_', ' ')
            if (!normalized.contains(' ') && normalized.count { it == '.' } >= 2) {
                normalized = normalized.replace('.', ' ')
            }
            var cleaned = normalized
                .replace(BRACKET_TAG_REGEX, " ")
                .replace(SERIES_EP_TOKEN_REGEX, " ")
                .replace(NOISE_TOKEN_REGEX, " ")
            if (year != null) {
                cleaned = cleaned.replace("($year)", " ").replace("[$year]", " ").replace(Regex("\\b$year\\b"), " ")
            }
            cleaned = cleaned
                .replace(Regex("^[-|:•.\\s]+|[-|:•.\\s]+$"), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
            return CleanedTitleQuery(title = cleaned, year = year)
        }

        fun parseSeasonEpisode(subtitle: String?, title: String?): Pair<Int, Int>? {
            val sources = listOfNotNull(subtitle, title)
            for (src in sources) {
                SEASON_EPISODE_EXTRACT_REGEX.find(src)?.let { match ->
                    val s = match.groupValues[1].toIntOrNull()
                    val e = match.groupValues[2].toIntOrNull()
                    if (s != null && e != null) return s to e
                }
                ALT_SEASON_EPISODE_REGEX.find(src)?.let { match ->
                    val s = match.groupValues[1].toIntOrNull()
                    val e = match.groupValues[2].toIntOrNull()
                    if (s != null && e != null) return s to e
                }
            }
            return null
        }

        fun iso3ToIso1(code: String?): String? {
            val norm = code?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: return null
            if (norm.length == 2) return norm
            return ISO3_TO_ISO1[norm]
        }

        private fun normalizeIso1(code: String?): String? {
            val norm = code?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: return null
            val base = norm.substringBefore('-').substringBefore('_')
            return if (base.length == 2) base else iso3ToIso1(base)
        }

        private fun languageDisplayName(code1: String?, code3: String): String {
            val tag = code1 ?: code3
            if (tag.isBlank()) return "Unknown"
            val name = Locale.forLanguageTag(tag).getDisplayLanguage(Locale.getDefault())
            return if (name.isNotBlank() && !name.equals(tag, ignoreCase = true)) {
                name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            } else {
                tag.uppercase(Locale.US)
            }
        }

        private fun detectFormatBadge(url: String, fileName: String): String {
            val target = "${fileName.lowercase(Locale.US)} ${url.lowercase(Locale.US)}"
            return when {
                target.contains(".vtt") -> "VTT"
                target.contains(".ass") -> "ASS"
                target.contains(".ssa") -> "SSA"
                else -> "SRT"
            }
        }

        internal fun inferSubtitleMimeType(url: String, fileName: String, content: ByteArray): String {
            val lowerName = fileName.lowercase(Locale.US)
            val lowerUrl = url.substringBefore('?').lowercase(Locale.US)
            if (lowerName.endsWith(".vtt") || lowerUrl.endsWith(".vtt")) return MimeTypes.TEXT_VTT
            if (lowerName.endsWith(".ass") || lowerName.endsWith(".ssa") ||
                lowerUrl.endsWith(".ass") || lowerUrl.endsWith(".ssa")
            ) {
                return MimeTypes.TEXT_SSA
            }
            val head = String(content, 0, content.size.coerceAtMost(256), StandardCharsets.UTF_8).trimStart()
            return when {
                head.startsWith("WEBVTT", ignoreCase = true) -> MimeTypes.TEXT_VTT
                head.contains("[Script Info]", ignoreCase = true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
        }
    }
}
