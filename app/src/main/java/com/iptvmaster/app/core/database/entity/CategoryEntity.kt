package com.iptvmaster.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "categories",
    primaryKeys = ["profileId", "type", "id"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["profileId", "type", "sortOrder"]),
    ],
)
data class CategoryEntity(
    val id: String,
    val profileId: Long,
    val type: String, // MediaType.name: "LIVE" | "VOD" | "SERIES"
    val name: String,
    val sortOrder: Int = 0,
)
