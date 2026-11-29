package com.iptvmaster.app.data.mapper

import com.iptvmaster.app.core.common.Base64Utils
import com.iptvmaster.app.core.common.TimestampUtils
import com.iptvmaster.app.core.database.entity.CategoryEntity
import com.iptvmaster.app.core.database.entity.ChannelEntity
import com.iptvmaster.app.core.database.entity.EpgProgramEntity
import com.iptvmaster.app.core.database.entity.EpisodeEntity
import com.iptvmaster.app.core.database.entity.SeriesEntity
import com.iptvmaster.app.core.database.entity.VodEntity
import com.iptvmaster.app.core.network.XtreamUrlBuilder
import com.iptvmaster.app.core.network.dto.XtreamCategoryDto
import com.iptvmaster.app.core.network.dto.XtreamEpgListingDto
import com.iptvmaster.app.core.network.dto.XtreamEpisodeDto
import com.iptvmaster.app.core.network.dto.XtreamLiveStreamDto
import com.iptvmaster.app.core.network.dto.XtreamSeasonDto
import com.iptvmaster.app.core.network.dto.XtreamSeriesDto
import com.iptvmaster.app.core.network.dto.XtreamVodStreamDto
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.SeasonInfo

fun XtreamCategoryDto.toEntity(
    profileId: Long,
    type: MediaType,
    sortOrder: Int,
): CategoryEntity = CategoryEntity(
    id = categoryId.ifBlank { "0" },
    profileId = profileId,
    type = type.name,
    name = categoryName.ifBlank { "Uncategorized" },
    sortOrder = sortOrder,
)

fun XtreamLiveStreamDto.toEntity(
    profileId: Long,
    serverUrl: String,
    username: String,
    password: String,
    preferredFormat: String = "m3u8",
): ChannelEntity = ChannelEntity(
    id = streamId,
    profileId = profileId,
    num = num,
    name = name.ifBlank { "Channel $streamId" },
    streamUrl = XtreamUrlBuilder.liveStreamUrl(
        serverUrl = serverUrl,
        username = username,
        password = password,
        streamId = streamId,
        extension = preferredFormat,
    ),
    logoUrl = streamIcon?.takeIf { it.isNotBlank() },
    categoryId = categoryId?.takeIf { it.isNotBlank() } ?: "0",
    epgChannelId = epgChannelId?.takeIf { it.isNotBlank() },
    hasArchive = tvArchive,
)

fun XtreamVodStreamDto.toEntity(
    profileId: Long,
    serverUrl: String,
    username: String,
    password: String,
): VodEntity {
    val ext = containerExtension?.takeIf { it.isNotBlank() } ?: "mp4"
    return VodEntity(
        id = streamId,
        profileId = profileId,
        num = num,
        name = name.ifBlank { "Movie $streamId" },
        streamUrl = XtreamUrlBuilder.vodStreamUrl(
            serverUrl = serverUrl,
            username = username,
            password = password,
            streamId = streamId,
            extension = ext,
        ),
        posterUrl = streamIcon?.takeIf { it.isNotBlank() },
        categoryId = categoryId?.takeIf { it.isNotBlank() } ?: "0",
        rating = rating,
        containerExtension = ext,
    )
}

fun XtreamSeriesDto.toEntity(profileId: Long): SeriesEntity = SeriesEntity(
    id = seriesId,
    profileId = profileId,
    num = num,
    name = name.ifBlank { "Series $seriesId" },
    coverUrl = cover?.takeIf { it.isNotBlank() },
    categoryId = categoryId?.takeIf { it.isNotBlank() } ?: "0",
    plot = plot?.takeIf { it.isNotBlank() },
    genre = genre?.takeIf { it.isNotBlank() },
    rating = rating,
    releaseDate = (releaseDate ?: releaseDateSnake)?.takeIf { it.isNotBlank() },
    cast = cast?.takeIf { it.isNotBlank() },
    director = director?.takeIf { it.isNotBlank() },
    backdropUrl = backdropPath.firstOrNull { it.isNotBlank() },
)

fun XtreamSeasonDto.toDomain(): SeasonInfo = SeasonInfo(
    seasonNumber = seasonNumber,
    name = name?.takeIf { it.isNotBlank() } ?: "Season $seasonNumber",
    episodeCount = episodeCount,
    coverUrl = cover?.takeIf { it.isNotBlank() },
)

fun XtreamEpisodeDto.toEntity(
    profileId: Long,
    seriesId: Long,
    seasonKey: Int,
    seasonName: String?,
    serverUrl: String,
    username: String,
    password: String,
): EpisodeEntity {
    val ext = containerExtension?.takeIf { it.isNotBlank() } ?: "mp4"
    val resolvedSeason = if (season > 0) season else seasonKey
    return EpisodeEntity(
        id = id,
        profileId = profileId,
        seriesId = seriesId,
        seasonNumber = resolvedSeason,
        seasonName = seasonName,
        episodeNumber = episodeNum,
        title = title.ifBlank { "Episode $episodeNum" },
        streamUrl = XtreamUrlBuilder.seriesEpisodeUrl(
            serverUrl = serverUrl,
            username = username,
            password = password,
            episodeId = id,
            extension = ext,
        ),
        coverUrl = info?.movieImage?.takeIf { it.isNotBlank() },
        plot = info?.plot?.takeIf { it.isNotBlank() },
        duration = info?.duration?.takeIf { it.isNotBlank() },
        durationSecs = info?.durationSecs,
        containerExtension = ext,
    )
}

fun XtreamEpgListingDto.toEntity(
    profileId: Long,
    fallbackChannelId: String,
): EpgProgramEntity? {
    val startMs = TimestampUtils.parseEpochSecondsToMillis(startTimestamp)
        ?: TimestampUtils.parseEpgTimestampToMillis(start)
        ?: return null
    val endMs = TimestampUtils.parseEpochSecondsToMillis(stopTimestamp)
        ?: TimestampUtils.parseEpgTimestampToMillis(end)
        ?: return null
    if (endMs <= startMs) return null

    val decodedTitle = Base64Utils.decodeSafely(title).ifBlank { return null }
    val decodedDesc = Base64Utils.decodeSafely(description).takeIf { it.isNotBlank() }
    val resolvedChannelId = channelId?.takeIf { it.isNotBlank() }
        ?: epgId?.takeIf { it.isNotBlank() }
        ?: fallbackChannelId

    return EpgProgramEntity(
        profileId = profileId,
        epgChannelId = resolvedChannelId,
        title = decodedTitle,
        description = decodedDesc,
        startTimeMs = startMs,
        endTimeMs = endMs,
    )
}
