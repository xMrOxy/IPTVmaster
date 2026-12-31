package com.iptvmaster.app.data.mapper

import com.iptvmaster.app.core.database.entity.CategoryEntity
import com.iptvmaster.app.core.database.entity.ChannelEntity
import com.iptvmaster.app.core.database.entity.EpgProgramEntity
import com.iptvmaster.app.core.database.entity.EpisodeEntity
import com.iptvmaster.app.core.database.entity.FavoriteEntity
import com.iptvmaster.app.core.database.entity.ProfileEntity
import com.iptvmaster.app.core.database.entity.SeriesEntity
import com.iptvmaster.app.core.database.entity.VodEntity
import com.iptvmaster.app.core.database.entity.WatchHistoryEntity
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.EpgProgram
import com.iptvmaster.app.domain.model.Episode
import com.iptvmaster.app.domain.model.FavoriteItem
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.ProfileType
import com.iptvmaster.app.domain.model.SeasonInfo
import com.iptvmaster.app.domain.model.SeriesItem
import com.iptvmaster.app.domain.model.VodItem
import com.iptvmaster.app.domain.model.WatchHistoryItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SeasonInfoJson(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int = 0,
    val coverUrl: String? = null,
)

fun ProfileEntity.toDomain(): Profile = Profile(
    id = id,
    name = name,
    type = runCatching { ProfileType.valueOf(type) }.getOrDefault(ProfileType.XTREAM),
    serverUrl = serverUrl,
    username = username,
    password = password,
    m3uUrl = m3uUrl,
    xmltvUrl = xmltvUrl,
    accountStatus = accountStatus,
    expDateEpochSec = expDateEpochSec,
    maxConnections = maxConnections,
    lastSyncAtMs = lastSyncAtMs,
    lastLiveSyncAtMs = lastLiveSyncAtMs,
    lastVodSyncAtMs = lastVodSyncAtMs,
    lastSeriesSyncAtMs = lastSeriesSyncAtMs,
    lastEpgSyncAtMs = lastEpgSyncAtMs,
    createdAtMs = createdAtMs,
)

fun Profile.toEntity(): ProfileEntity = ProfileEntity(
    id = id,
    name = name,
    type = type.name,
    serverUrl = serverUrl,
    username = username,
    password = password,
    m3uUrl = m3uUrl,
    xmltvUrl = xmltvUrl,
    accountStatus = accountStatus,
    expDateEpochSec = expDateEpochSec,
    maxConnections = maxConnections,
    lastSyncAtMs = lastSyncAtMs,
    lastLiveSyncAtMs = lastLiveSyncAtMs,
    lastVodSyncAtMs = lastVodSyncAtMs,
    lastSeriesSyncAtMs = lastSeriesSyncAtMs,
    lastEpgSyncAtMs = lastEpgSyncAtMs,
    createdAtMs = createdAtMs,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    profileId = profileId,
    type = runCatching { MediaType.valueOf(type) }.getOrDefault(MediaType.LIVE),
    name = name,
    sortOrder = sortOrder,
)

fun ChannelEntity.toDomain(): Channel = Channel(
    id = id,
    profileId = profileId,
    num = num,
    name = name,
    streamUrl = streamUrl,
    logoUrl = logoUrl,
    categoryId = categoryId,
    epgChannelId = epgChannelId,
    hasArchive = hasArchive,
)

fun VodEntity.toDomain(): VodItem = VodItem(
    id = id,
    profileId = profileId,
    num = num,
    name = name,
    streamUrl = streamUrl,
    posterUrl = posterUrl,
    categoryId = categoryId,
    rating = rating,
    containerExtension = containerExtension,
    tmdbId = tmdbId,
    backdropUrl = backdropUrl,
    plot = plot,
    cast = cast,
    director = director,
    genre = genre,
    releaseDate = releaseDate,
    duration = duration,
    durationSecs = durationSecs,
)

fun SeriesEntity.toDomain(json: Json): SeriesItem {
    val parsedSeasons = seasonsJson?.let { raw ->
        runCatching {
            json.decodeFromString<List<SeasonInfoJson>>(raw).map {
                SeasonInfo(
                    seasonNumber = it.seasonNumber,
                    name = it.name,
                    episodeCount = it.episodeCount,
                    coverUrl = it.coverUrl,
                )
            }
        }.getOrNull()
    }.orEmpty()

    return SeriesItem(
        id = id,
        profileId = profileId,
        num = num,
        name = name,
        coverUrl = coverUrl,
        categoryId = categoryId,
        plot = plot,
        genre = genre,
        rating = rating,
        releaseDate = releaseDate,
        cast = cast,
        director = director,
        backdropUrl = backdropUrl,
        tmdbId = tmdbId,
        seasons = parsedSeasons,
    )
}

fun List<SeasonInfo>.toSeasonsJson(json: Json): String =
    json.encodeToString(
        map {
            SeasonInfoJson(
                seasonNumber = it.seasonNumber,
                name = it.name,
                episodeCount = it.episodeCount,
                coverUrl = it.coverUrl,
            )
        },
    )

fun EpisodeEntity.toDomain(): Episode = Episode(
    id = id,
    profileId = profileId,
    seriesId = seriesId,
    seasonNumber = seasonNumber,
    seasonName = seasonName,
    episodeNumber = episodeNumber,
    title = title,
    streamUrl = streamUrl,
    coverUrl = coverUrl,
    plot = plot,
    duration = duration,
    durationSecs = durationSecs,
    containerExtension = containerExtension,
)

fun EpgProgramEntity.toDomain(): EpgProgram = EpgProgram(
    id = id,
    profileId = profileId,
    epgChannelId = epgChannelId,
    title = title,
    description = description,
    startTimeMs = startTimeMs,
    endTimeMs = endTimeMs,
)

fun FavoriteEntity.toDomain(): FavoriteItem = FavoriteItem(
    profileId = profileId,
    contentType = runCatching { MediaType.valueOf(contentType) }.getOrDefault(MediaType.LIVE),
    contentId = contentId,
    title = title,
    artworkUrl = artworkUrl,
    addedAtMs = addedAtMs,
)

fun WatchHistoryEntity.toDomain(): WatchHistoryItem = WatchHistoryItem(
    profileId = profileId,
    contentType = runCatching { MediaType.valueOf(contentType) }.getOrDefault(MediaType.VOD),
    contentId = contentId,
    seriesId = seriesId,
    title = title,
    subtitle = subtitle,
    artworkUrl = artworkUrl,
    streamUrl = streamUrl,
    positionMs = positionMs,
    durationMs = durationMs,
    updatedAtMs = updatedAtMs,
)

fun WatchHistoryItem.toEntity(): WatchHistoryEntity = WatchHistoryEntity(
    profileId = profileId,
    contentType = contentType.name,
    contentId = contentId,
    seriesId = seriesId,
    title = title,
    subtitle = subtitle,
    artworkUrl = artworkUrl,
    streamUrl = streamUrl,
    positionMs = positionMs,
    durationMs = durationMs,
    updatedAtMs = updatedAtMs,
)
