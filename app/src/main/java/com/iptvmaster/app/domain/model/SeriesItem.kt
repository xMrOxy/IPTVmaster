package com.iptvmaster.app.domain.model

data class SeriesItem(
    val id: Long,
    val profileId: Long,
    val num: Int = 0,
    val name: String,
    val coverUrl: String? = null,
    val categoryId: String,
    val plot: String? = null,
    val genre: String? = null,
    val rating: Double? = null,
    val releaseDate: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val backdropUrl: String? = null,
    val tmdbId: String? = null,
    val seasons: List<SeasonInfo> = emptyList(),
)

data class SeasonInfo(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int = 0,
    val coverUrl: String? = null,
)

data class Episode(
    val id: Long,
    val profileId: Long,
    val seriesId: Long,
    val seasonNumber: Int,
    val seasonName: String? = null,
    val episodeNumber: Int,
    val title: String,
    val streamUrl: String,
    val coverUrl: String? = null,
    val plot: String? = null,
    val duration: String? = null,
    val durationSecs: Long? = null,
    val containerExtension: String = "mp4",
)
