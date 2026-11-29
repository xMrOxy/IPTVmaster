package com.iptvmaster.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "channels",
    primaryKeys = ["profileId", "id"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["profileId", "categoryId"]),
        Index(value = ["profileId", "name"]),
        Index(value = ["profileId", "epgChannelId"]),
    ],
)
data class ChannelEntity(
    val id: Long,
    val profileId: Long,
    val num: Int,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val categoryId: String,
    val epgChannelId: String? = null,
    val hasArchive: Boolean = false,
)
