package com.iptvmaster.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "watch_history",
    primaryKeys = ["profileId", "contentType", "contentId"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["profileId", "updatedAtMs"]),
        Index(value = ["profileId", "seriesId"]),
    ],
)
data class WatchHistoryEntity(
    val profileId: Long,
    val contentType: String, // MediaType.name: "LIVE" | "VOD" | "SERIES" (episode uses SERIES or VOD)
    val contentId: Long,
    val seriesId: Long? = null,
    val title: String,
    val subtitle: String? = null,
    val artworkUrl: String? = null,
    val streamUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
)
