package com.iptvmaster.app.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "vods",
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
data class VodEntity(
    val id: Long,
    val profileId: Long,
    val num: Int = 0,
    val name: String,
    val streamUrl: String,
    val posterUrl: String? = null,
    val categoryId: String,
    val rating: Double? = null,
    val containerExtension: String = "mp4",
    // On-demand detail cache populated by get_vod_info (M3)
    val tmdbId: String? = null,
    val backdropUrl: String? = null,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null,
    val duration: String? = null,
    val durationSecs: Long? = null,
    val detailUpdatedAtMs: Long? = null,
)
