package com.iptvmaster.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "episodes",
    primaryKeys = ["profileId", "seriesId", "id"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["profileId", "seriesId", "seasonNumber", "episodeNumber"]),
    ],
)
data class EpisodeEntity(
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
