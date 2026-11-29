package com.iptvmaster.app.domain.model

data class VodItem(
    val id: Long,
    val profileId: Long,
    val num: Int = 0,
    val name: String,
    val streamUrl: String,
    val posterUrl: String? = null,
    val categoryId: String,
    val rating: Double? = null,
    val containerExtension: String = "mp4",
    val tmdbId: String? = null,
    val backdropUrl: String? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null,
    val duration: String? = null,
    val durationSecs: Long? = null,
)
