package com.iptvmaster.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "favorites",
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
        Index(value = ["profileId", "contentType", "addedAtMs"]),
    ],
)
data class FavoriteEntity(
    val profileId: Long,
    val contentType: String, // MediaType.name: "LIVE" | "VOD" | "SERIES"
    val contentId: Long,
    val title: String,
    val artworkUrl: String? = null,
    val addedAtMs: Long,
)
