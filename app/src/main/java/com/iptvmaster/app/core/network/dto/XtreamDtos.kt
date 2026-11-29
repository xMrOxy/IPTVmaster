package com.iptvmaster.app.core.network.dto

import com.iptvmaster.app.core.network.serializer.EmptyArrayAsNullObjectSerializer
import com.iptvmaster.app.core.network.serializer.EpisodesMapSerializer
import com.iptvmaster.app.core.network.serializer.FlexibleBooleanSerializer
import com.iptvmaster.app.core.network.serializer.FlexibleDoubleSerializer
import com.iptvmaster.app.core.network.serializer.FlexibleIntSerializer
import com.iptvmaster.app.core.network.serializer.FlexibleLongSerializer
import com.iptvmaster.app.core.network.serializer.FlexibleStringListSerializer
import com.iptvmaster.app.core.network.serializer.SeasonsListSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class XtreamAuthResponseDto(
    @SerialName("user_info")
    val userInfo: XtreamUserInfoDto? = null,
    @SerialName("server_info")
    val serverInfo: XtreamServerInfoDto? = null,
)

@Serializable
data class XtreamUserInfoDto(
    val username: String? = null,
    val password: String? = null,
    val message: String? = null,
    @Serializable(with = FlexibleIntSerializer::class)
    val auth: Int = 0,
    val status: String? = null,
    @SerialName("exp_date")
    val expDate: String? = null,
    @SerialName("is_trial")
    val isTrial: String? = null,
    @SerialName("active_cons")
    @Serializable(with = FlexibleIntSerializer::class)
    val activeCons: Int = 0,
    @SerialName("max_connections")
    @Serializable(with = FlexibleIntSerializer::class)
    val maxConnections: Int = 1,
    @SerialName("allowed_output_formats")
    val allowedOutputFormats: List<String> = emptyList(),
)

@Serializable
data class XtreamServerInfoDto(
    val url: String? = null,
    val port: String? = null,
    @SerialName("https_port")
    val httpsPort: String? = null,
    @SerialName("server_protocol")
    val serverProtocol: String? = null,
    val timezone: String? = null,
)

@Serializable
data class XtreamCategoryDto(
    @SerialName("category_id")
    val categoryId: String = "",
    @SerialName("category_name")
    val categoryName: String = "",
    @SerialName("parent_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val parentId: Int = 0,
)

@Serializable
data class XtreamLiveStreamDto(
    @Serializable(with = FlexibleIntSerializer::class)
    val num: Int = 0,
    val name: String = "",
    @SerialName("stream_type")
    val streamType: String? = null,
    @SerialName("stream_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val streamId: Long = 0L,
    @SerialName("stream_icon")
    val streamIcon: String? = null,
    @SerialName("epg_channel_id")
    val epgChannelId: String? = null,
    @SerialName("category_id")
    val categoryId: String? = null,
    @SerialName("tv_archive")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val tvArchive: Boolean = false,
)

@Serializable
data class XtreamVodStreamDto(
    @Serializable(with = FlexibleIntSerializer::class)
    val num: Int = 0,
    val name: String = "",
    @SerialName("stream_type")
    val streamType: String? = null,
    @SerialName("stream_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val streamId: Long = 0L,
    @SerialName("stream_icon")
    val streamIcon: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val rating: Double? = null,
    @SerialName("category_id")
    val categoryId: String? = null,
    @SerialName("container_extension")
    val containerExtension: String? = null,
)

@Serializable
data class XtreamVodInfoResponseDto(
    @Serializable(with = VodInfoObjectSerializer::class)
    val info: XtreamVodInfoDto? = null,
    @SerialName("movie_data")
    @Serializable(with = VodMovieDataObjectSerializer::class)
    val movieData: XtreamVodMovieDataDto? = null,
)

object VodInfoObjectSerializer :
    EmptyArrayAsNullObjectSerializer<XtreamVodInfoDto>(XtreamVodInfoDto.serializer())

object VodMovieDataObjectSerializer :
    EmptyArrayAsNullObjectSerializer<XtreamVodMovieDataDto>(XtreamVodMovieDataDto.serializer())

@Serializable
data class XtreamVodInfoDto(
    @SerialName("tmdb_id")
    val tmdbId: String? = null,
    val name: String? = null,
    @SerialName("movie_image")
    val movieImage: String? = null,
    @SerialName("backdrop_path")
    @Serializable(with = FlexibleStringListSerializer::class)
    val backdropPath: List<String> = emptyList(),
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    @SerialName("releasedate")
    val releaseDate: String? = null,
    val duration: String? = null,
    @SerialName("duration_secs")
    @Serializable(with = FlexibleLongSerializer::class)
    val durationSecs: Long? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val rating: Double? = null,
)

@Serializable
data class XtreamVodMovieDataDto(
    @SerialName("stream_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val streamId: Long = 0L,
    val name: String? = null,
    @SerialName("container_extension")
    val containerExtension: String? = null,
)

@Serializable
data class XtreamSeriesDto(
    @Serializable(with = FlexibleIntSerializer::class)
    val num: Int = 0,
    val name: String = "",
    @SerialName("series_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val seriesId: Long = 0L,
    val cover: String? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    @SerialName("releaseDate")
    val releaseDate: String? = null,
    @SerialName("release_date")
    val releaseDateSnake: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val rating: Double? = null,
    @SerialName("backdrop_path")
    @Serializable(with = FlexibleStringListSerializer::class)
    val backdropPath: List<String> = emptyList(),
    @SerialName("category_id")
    val categoryId: String? = null,
)

@Serializable
data class XtreamSeriesInfoResponseDto(
    @Serializable(with = SeasonsListSerializer::class)
    val seasons: List<XtreamSeasonDto> = emptyList(),
    @Serializable(with = SeriesInfoObjectSerializer::class)
    val info: XtreamSeriesDetailDto? = null,
    @Serializable(with = EpisodesMapSerializer::class)
    val episodes: Map<String, List<XtreamEpisodeDto>> = emptyMap(),
)

object SeriesInfoObjectSerializer :
    EmptyArrayAsNullObjectSerializer<XtreamSeriesDetailDto>(XtreamSeriesDetailDto.serializer())

@Serializable
data class XtreamSeasonDto(
    @SerialName("season_number")
    @Serializable(with = FlexibleIntSerializer::class)
    val seasonNumber: Int = 0,
    val name: String? = null,
    @SerialName("episode_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val episodeCount: Int = 0,
    val cover: String? = null,
)

@Serializable
data class XtreamSeriesDetailDto(
    val name: String? = null,
    val cover: String? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    @SerialName("releaseDate")
    val releaseDate: String? = null,
    @SerialName("release_date")
    val releaseDateSnake: String? = null,
    @Serializable(with = FlexibleDoubleSerializer::class)
    val rating: Double? = null,
    @SerialName("backdrop_path")
    @Serializable(with = FlexibleStringListSerializer::class)
    val backdropPath: List<String> = emptyList(),
    @SerialName("tmdb_id")
    val tmdbId: String? = null,
)

@Serializable
data class XtreamEpisodeDto(
    @Serializable(with = FlexibleLongSerializer::class)
    val id: Long = 0L,
    @SerialName("episode_num")
    @Serializable(with = FlexibleIntSerializer::class)
    val episodeNum: Int = 0,
    val title: String = "",
    @SerialName("container_extension")
    val containerExtension: String? = null,
    @Serializable(with = FlexibleIntSerializer::class)
    val season: Int = 0,
    @Serializable(with = EpisodeInfoObjectSerializer::class)
    val info: XtreamEpisodeInfoDto? = null,
)

object EpisodeInfoObjectSerializer :
    EmptyArrayAsNullObjectSerializer<XtreamEpisodeInfoDto>(XtreamEpisodeInfoDto.serializer())

@Serializable
data class XtreamEpisodeInfoDto(
    @SerialName("movie_image")
    val movieImage: String? = null,
    val plot: String? = null,
    val duration: String? = null,
    @SerialName("duration_secs")
    @Serializable(with = FlexibleLongSerializer::class)
    val durationSecs: Long? = null,
)

@Serializable
data class XtreamShortEpgResponseDto(
    @SerialName("epg_listings")
    val epgListings: List<XtreamEpgListingDto> = emptyList(),
)

@Serializable
data class XtreamEpgListingDto(
    val id: String? = null,
    @SerialName("epg_id")
    val epgId: String? = null,
    val title: String? = null,
    val lang: String? = null,
    val start: String? = null,
    val end: String? = null,
    val description: String? = null,
    @SerialName("channel_id")
    val channelId: String? = null,
    @SerialName("start_timestamp")
    @Serializable(with = FlexibleLongSerializer::class)
    val startTimestamp: Long? = null,
    @SerialName("stop_timestamp")
    @Serializable(with = FlexibleLongSerializer::class)
    val stopTimestamp: Long? = null,
)
