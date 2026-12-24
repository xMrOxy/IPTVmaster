package com.iptvmaster.app.domain.model

data class CastMember(
    val id: Long,
    val name: String,
    val character: String? = null,
    val profileUrl: String? = null,
)

data class TmdbMovieEnrichment(
    val tmdbId: Long,
    val rating: Double? = null,
    val releaseYear: String? = null,
    val runtimeMinutes: Int? = null,
    val genres: List<String> = emptyList(),
    val plot: String? = null,
    val director: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val cast: List<CastMember> = emptyList(),
    val trailerYoutubeKey: String? = null,
)
