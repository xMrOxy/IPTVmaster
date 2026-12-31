package com.iptvmaster.app.domain.model

data class Profile(
    val id: Long = 0L,
    val name: String,
    val type: ProfileType,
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
