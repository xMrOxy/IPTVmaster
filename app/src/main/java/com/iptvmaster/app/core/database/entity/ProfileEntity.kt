package com.iptvmaster.app.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val type: String, // ProfileType.name: "XTREAM" | "M3U"
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val m3uUrl: String = "",
    val xmltvUrl: String = "",
    val accountStatus: String = "",
    val expDateEpochSec: Long? = null,
    val maxConnections: Int? = null,
    val lastSyncAtMs: Long = 0L,
    val lastLiveSyncAtMs: Long = 0L,
    val lastVodSyncAtMs: Long = 0L,
    val lastSeriesSyncAtMs: Long = 0L,
    val lastEpgSyncAtMs: Long = 0L,
    val createdAtMs: Long = 0L,
)
