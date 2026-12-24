package com.iptvmaster.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("movie/{movieId}")
    suspend fun getMovieDetails(
        @Path("movieId") movieId: Long,
        @Query("api_key") apiKey: String,
        @Query("language") language: String,
        @Query("append_to_response") appendToResponse: String = "credits,videos",
        @Query("include_video_language") includeVideoLanguage: String? = null,
    ): TmdbMovieDetailDto

    @GET("search/movie")
    suspend fun searchMovie(
        @Query("api_key") apiKey: String,
        @Query("query") query: String,
        @Query("language") language: String,
        @Query("year") year: Int? = null,
    ): TmdbSearchResponseDto
}

@Serializable
data class TmdbSearchResponseDto(
    val results: List<TmdbSearchMovieDto> = emptyList(),
)

@Serializable
data class TmdbSearchMovieDto(
    val id: Long,
    val title: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    val popularity: Double = 0.0,
)

@Serializable
data class TmdbMovieDetailDto(
    val id: Long,
    val title: String? = null,
    val overview: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    val runtime: Int? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    val credits: TmdbCreditsDto? = null,
    val videos: TmdbVideosDto? = null,
)

@Serializable
data class TmdbGenreDto(
    val id: Long = 0L,
    val name: String = "",
)

@Serializable
data class TmdbCreditsDto(
    val cast: List<TmdbCastDto> = emptyList(),
    val crew: List<TmdbCrewDto> = emptyList(),
)

@Serializable
data class TmdbCastDto(
    val id: Long = 0L,
    val name: String = "",
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    val order: Int = Int.MAX_VALUE,
)

@Serializable
data class TmdbCrewDto(
    val name: String = "",
    val job: String? = null,
)

@Serializable
data class TmdbVideosDto(
    val results: List<TmdbVideoDto> = emptyList(),
)

@Serializable
data class TmdbVideoDto(
    val key: String = "",
    val site: String = "",
    val type: String = "",
    val official: Boolean = false,
    @SerialName("iso_639_1") val iso6391: String? = null,
)
