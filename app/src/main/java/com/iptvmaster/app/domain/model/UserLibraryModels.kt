package com.iptvmaster.app.domain.model

data class FavoriteItem(
    val profileId: Long,
    val contentType: MediaType,
    val contentId: Long,
    val title: String,
    val artworkUrl: String? = null,
    val addedAtMs: Long,
)

data class WatchHistoryItem(
    val profileId: Long,
    val contentType: MediaType,
    val contentId: Long,
    val seriesId: Long? = null,
    val title: String,
    val subtitle: String? = null,
    val artworkUrl: String? = null,
    val streamUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class PlaybackRequest(
    val profileId: Long,
    val contentType: MediaType,
    val contentId: Long,
    val seriesId: Long? = null,
    val title: String,
    val subtitle: String? = null,
    val artworkUrl: String? = null,
    val streamUrl: String,
    val resumePositionMs: Long = 0L,
)

sealed interface SyncState {
    data object Idle : SyncState
    data class InProgress(
        val stage: String,
        val progress: Float,
        val itemsProcessed: Int = 0,
        val targetType: MediaType? = null,
    ) : SyncState

    data class Completed(
        val channelsCount: Int,
        val vodsCount: Int,
        val seriesCount: Int,
    ) : SyncState

    data class Error(val message: String) : SyncState
}
