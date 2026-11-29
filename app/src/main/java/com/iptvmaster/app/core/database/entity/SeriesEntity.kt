package com.iptvmaster.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "series",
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
    ],
)
data class SeriesEntity(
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
    // Extended / on-demand detail fields
    val cast: String? = null,
    val director: String? = null,
    val backdropUrl: String? = null,
    val tmdbId: String? = null,
    val seasonsJson: String? = null,
    val detailUpdatedAtMs: Long? = null,
)
