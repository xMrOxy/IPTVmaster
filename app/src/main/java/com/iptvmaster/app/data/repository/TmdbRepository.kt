package com.iptvmaster.app.data.repository

import com.iptvmaster.app.BuildConfig
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.network.TmdbApiService
import com.iptvmaster.app.core.network.TmdbMovieDetailDto
import com.iptvmaster.app.core.network.TmdbVideoDto
import com.iptvmaster.app.domain.model.CastMember
import com.iptvmaster.app.domain.model.TmdbMovieEnrichment
import com.iptvmaster.app.domain.model.VodItem
import java.util.Calendar
import java.util.Collections
import java.util.LinkedHashMap
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

@Singleton
class TmdbRepository @Inject constructor(
    private val apiService: TmdbApiService,
    private val dispatchers: DispatcherProvider,
) {
    private val cache: MutableMap<String, TmdbMovieEnrichment> = Collections.synchronizedMap(
        object : LinkedHashMap<String, TmdbMovieEnrichment>(MAX_CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TmdbMovieEnrichment>?): Boolean =
                size > MAX_CACHE_ENTRIES
        },
    )

    suspend fun enrichMovie(
        vod: VodItem,
        locale: Locale,
        apiKeyOverride: String? = null,
    ): TmdbMovieEnrichment? = withContext(dispatchers.io) {
        val apiKey = apiKeyOverride?.trim().takeUnless { it.isNullOrBlank() }
            ?: BuildConfig.TMDB_API_KEY.trim()
        if (apiKey.isBlank()) return@withContext null

        val langTag = toTmdbLanguage(locale)
        val langCode = locale.language.lowercase(Locale.US).ifBlank { "en" }
        val parsedTmdbId = vod.tmdbId?.trim()?.toLongOrNull()?.takeIf { it > 0L }
        val (cleanedTitle, extractedYear) = cleanTitleAndExtractYear(vod.name, vod.releaseDate)

        val cacheKey = if (parsedTmdbId != null) {
            "id:$parsedTmdbId:$langTag"
        } else {
            "q:${cleanedTitle.lowercase(Locale.US)}:${extractedYear ?: ""}:$langTag"
        }
        cache[cacheKey]?.let { return@withContext it }

        runCatching {
            val movieId = parsedTmdbId ?: resolveMovieId(
                apiKey = apiKey,
                cleanedTitle = cleanedTitle,
                year = extractedYear,
                language = langTag,
            ) ?: return@withContext null

            val videoLangFilter = if (langCode == "en") "en,null" else "$langCode,en,null"
            val primary = apiService.getMovieDetails(
                movieId = movieId,
                apiKey = apiKey,
                language = langTag,
                includeVideoLanguage = videoLangFilter,
            )

            // Fall back to en-US only if plot or trailer is missing in the app's language.
            val needsEnglishFallback = langCode != "en" && (
                primary.overview.isNullOrBlank() ||
                    selectBestTrailerKey(primary.videos?.results.orEmpty(), langCode) == null
                )
            val fallback = if (needsEnglishFallback) {
                runCatching {
                    apiService.getMovieDetails(
                        movieId = movieId,
                        apiKey = apiKey,
                        language = "en-US",
                        appendToResponse = "videos",
                        includeVideoLanguage = "en,null",
                    )
                }.getOrNull()
            } else {
                null
            }

            val enrichment = mapToEnrichment(primary, fallback, langCode)
            cache[cacheKey] = enrichment
            cache["id:$movieId:$langTag"] = enrichment
            enrichment
        }.getOrNull()
    }

    private suspend fun resolveMovieId(
        apiKey: String,
        cleanedTitle: String,
        year: Int?,
        language: String,
    ): Long? {
        if (cleanedTitle.isBlank()) return null
        val withYear = apiService.searchMovie(
            apiKey = apiKey,
            query = cleanedTitle,
            language = language,
            year = year,
        ).results
        if (withYear.isNotEmpty()) return withYear.first().id

        // Retry without year filter in case provider release year is off by 1.
        if (year != null) {
            val withoutYear = apiService.searchMovie(
                apiKey = apiKey,
                query = cleanedTitle,
                language = language,
                year = null,
            ).results
            if (withoutYear.isNotEmpty()) return withoutYear.first().id
        }
        return null
    }

    private fun mapToEnrichment(
        primary: TmdbMovieDetailDto,
        fallback: TmdbMovieDetailDto?,
        preferredLangCode: String,
    ): TmdbMovieEnrichment {
        val allVideos = primary.videos?.results.orEmpty() + fallback?.videos?.results.orEmpty()
        val trailerKey = selectBestTrailerKey(allVideos, preferredLangCode)

        val directors = primary.credits?.crew.orEmpty()
            .filter { it.job.equals("Director", ignoreCase = true) && it.name.isNotBlank() }
            .map { it.name.trim() }
            .distinct()
            .joinToString(", ")
            .ifBlank { null }

        val cast = primary.credits?.cast.orEmpty()
            .filter { it.name.isNotBlank() }
            .sortedBy { it.order }
            .take(MAX_CAST_MEMBERS)
            .map { member ->
                CastMember(
                    id = member.id,
                    name = member.name.trim(),
                    character = member.character?.trim()?.takeIf { it.isNotBlank() },
                    profileUrl = member.profilePath?.takeIf { it.isNotBlank() }?.let { "$IMAGE_BASE_PROFILE$it" },
                )
            }

        val releaseYear = (primary.releaseDate ?: fallback?.releaseDate)
            ?.trim()
            ?.take(4)
            ?.takeIf { it.length == 4 && it.all(Char::isDigit) }

        val plot = primary.overview?.trim()?.takeIf { it.isNotBlank() }
            ?: fallback?.overview?.trim()?.takeIf { it.isNotBlank() }

        return TmdbMovieEnrichment(
            tmdbId = primary.id,
            rating = primary.voteAverage?.takeIf { it > 0.0 },
            releaseYear = releaseYear,
            runtimeMinutes = primary.runtime?.takeIf { it > 0 },
            genres = primary.genres.map { it.name.trim() }.filter { it.isNotBlank() },
            plot = plot,
            director = directors,
            posterUrl = primary.posterPath?.takeIf { it.isNotBlank() }?.let { "$IMAGE_BASE_POSTER$it" },
            backdropUrl = primary.backdropPath?.takeIf { it.isNotBlank() }?.let { "$IMAGE_BASE_BACKDROP$it" },
            cast = cast,
            trailerYoutubeKey = trailerKey,
        )
    }

    companion object {
        private const val IMAGE_BASE_PROFILE = "https://image.tmdb.org/t/p/w300"
        private const val IMAGE_BASE_POSTER = "https://image.tmdb.org/t/p/w500"
        private const val IMAGE_BASE_BACKDROP = "https://image.tmdb.org/t/p/w1280"
        private const val MAX_CAST_MEMBERS = 12
        private const val MAX_CACHE_ENTRIES = 100
        private val YOUTUBE_KEY_REGEX = Regex("""^[A-Za-z0-9_-]{6,20}$""")

        internal fun isValidYoutubeKey(key: String): Boolean = YOUTUBE_KEY_REGEX.matches(key)

        private val LEADING_PROVIDER_PREFIX = Regex(
            """^\s*(?:\[[^\]]*\]|\([^)]*\)|[A-Z]{2,4}\s*[:|\-–]\s*)+""",
        )
        private val BRACKET_TAG = Regex("""\[[^\]]*\]""")
        private val QUALITY_TOKEN = Regex(
            """\b(?:4K|UHD|FHD|HD|SD|HEVC|H\.?265|H\.?264|X265|X264|1080P|720P|2160P|HDR|MULTI|SUB\s*ITA|ITA|ENG|VOSTFR)\b""",
            RegexOption.IGNORE_CASE,
        )
        private val YEAR_IN_PARENS = Regex("""\(\s*((?:19|20)\d{2})\s*\)""")
        private val TRAILING_YEAR = Regex("""(?:\s+|-)\s*((?:19|20)\d{2})\s*$""")
        private val MULTI_SPACE = Regex("""\s+""")

        internal fun toTmdbLanguage(locale: Locale): String {
            val lang = locale.language.lowercase(Locale.US).ifBlank { "en" }
            val country = locale.country.uppercase(Locale.US)
            return if (country.isNotBlank()) "$lang-$country" else when (lang) {
                "it" -> "it-IT"
                "es" -> "es-ES"
                "fr" -> "fr-FR"
                "de" -> "de-DE"
                "pt" -> "pt-BR"
                else -> "en-US"
            }
        }

        internal fun cleanTitleAndExtractYear(
            rawName: String,
            releaseDate: String? = null,
        ): Pair<String, Int?> {
            val maxValidYear = Calendar.getInstance().get(Calendar.YEAR) + 1
            var title = rawName.trim()
            var year = releaseDate?.trim()?.take(4)?.toIntOrNull()?.takeIf { it in 1900..maxValidYear }

            title = title.replace(LEADING_PROVIDER_PREFIX, "").trim()
            title = title.replace(BRACKET_TAG, " ")

            YEAR_IN_PARENS.find(title)?.let { match ->
                val candidate = match.groupValues[1].toIntOrNull()
                if (candidate != null && candidate in 1900..maxValidYear) {
                    if (year == null) {
                        year = candidate
                    }
                    title = title.removeRange(match.range)
                }
            }

            title = title.replace(QUALITY_TOKEN, " ")

            TRAILING_YEAR.find(title)?.let { match ->
                val candidate = match.groupValues[1].toIntOrNull()
                if (candidate != null && candidate in 1900..maxValidYear) {
                    if (year == null) {
                        year = candidate
                    }
                    title = title.removeRange(match.range)
                }
            }

            title = title
                .replace(MULTI_SPACE, " ")
                .trim(' ', '-', '|', ':', '.', '_')

            return title to year
        }

        internal fun selectBestTrailerKey(
            videos: List<TmdbVideoDto>,
            preferredLangCode: String,
        ): String? {
            val youtube = videos.filter {
                it.site.equals("YouTube", ignoreCase = true) && isValidYoutubeKey(it.key)
            }
            if (youtube.isEmpty()) return null

            fun score(v: TmdbVideoDto): Int {
                var s = 0
                if (v.type.equals("Trailer", ignoreCase = true)) s += 100
                else if (v.type.equals("Teaser", ignoreCase = true)) s += 50
                if (v.official) s += 30
                val lang = v.iso6391?.lowercase(Locale.US)
                if (lang == preferredLangCode) s += 20
                else if (lang == "en") s += 10
                return s
            }

            return youtube.maxByOrNull(::score)?.key
        }
    }
}
