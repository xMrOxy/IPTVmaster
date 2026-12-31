package com.iptvmaster.app.core.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MimeTypes
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.common.TitleCleaner
import com.iptvmaster.app.core.common.runCatchingCancellable
import com.iptvmaster.app.domain.model.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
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
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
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
    private val requireHttpsDownloads: Boolean = true,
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
        displayLocale: Locale = Locale.getDefault(),
    ): Result<OnlineSubtitleSearchResult> = withContext(dispatchers.io) {
        runCatchingCancellable {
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
                ?: return@runCatchingCancellable OnlineSubtitleSearchResult(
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
                    val label = languageDisplayName(code1, code3, displayLocale)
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
        runCatchingCancellable {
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

    suspend fun clearCachedSubtitles() {
        withContext(dispatchers.io) {
            File(context.cacheDir, SUBTITLES_DIR).listFiles()?.forEach { it.delete() }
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

    private fun executeGet(url: String): String =
        String(executeGetBytes(url), StandardCharsets.UTF_8)

    private fun executeGetBytes(url: String): ByteArray {
        val safeClient = okHttpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        var currentUrl = url
        var hops = 0
        while (true) {
            val parsed = currentUrl.toHttpUrlOrNull()
                ?: throw IllegalStateException("Invalid subtitle URL: $currentUrl")
            if (requireHttpsDownloads && !parsed.isHttps) {
                throw IllegalStateException("Refusing non-HTTPS subtitle URL")
            }
            val request = Request.Builder()
                .url(parsed)
                .get()
                .build()
            val response = safeClient.newCall(request).execute()
            if (response.code in REDIRECT_CODES) {
                val location = response.header("Location")
                response.close()
                if (location.isNullOrBlank() || hops >= MAX_REDIRECTS) {
                    throw IllegalStateException("Too many or invalid redirects for subtitle")
                }
                currentUrl = parsed.resolve(location)?.toString()
                    ?: throw IllegalStateException("Invalid redirect URL for subtitle")
                hops++
                continue
            }
            response.use { res ->
                if (!res.isSuccessful) {
                    throw IllegalStateException("HTTP ${res.code} for $currentUrl")
                }
                val body = res.body ?: return ByteArray(0)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                var total = 0
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        total += read
                        if (total > MAX_SUBTITLE_BYTES) {
                            throw IllegalStateException("Subtitle exceeds 2 MB limit")
                        }
                        out.write(buf, 0, read)
                    }
                }
                return out.toByteArray()
            }
        }
    }

    companion object {
        private const val DEFAULT_CINEMETA_BASE_URL = "https://v3-cinemeta.strem.io"
        private const val DEFAULT_OPENSUBTITLES_BASE_URL = "https://opensubtitles-v3.strem.io"
        private const val SUBTITLES_DIR = "subtitles"
        private const val MAX_SUBTITLE_BYTES = 2 * 1024 * 1024
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        private val IMDB_REGEX = Regex("\\btt\\d{6,10}\\b", RegexOption.IGNORE_CASE)
        private val SEASON_EPISODE_EXTRACT_REGEX = Regex("S(\\d{1,2})\\s*E(\\d{1,3})", RegexOption.IGNORE_CASE)
        private val ALT_SEASON_EPISODE_REGEX = Regex("(\\d{1,2})x(\\d{1,3})", RegexOption.IGNORE_CASE)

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
            val cleaned = TitleCleaner.cleanTitleAndExtractYear(rawTitle)
            return CleanedTitleQuery(title = cleaned.title, year = cleaned.year)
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

        private fun languageDisplayName(code1: String?, code3: String, displayLocale: Locale): String {
            val tag = code1 ?: code3
            if (tag.isBlank()) return "Unknown"
            val name = Locale.forLanguageTag(tag).getDisplayLanguage(displayLocale)
            return if (name.isNotBlank() && !name.equals(tag, ignoreCase = true)) {
                name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(displayLocale) else it.toString() }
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
