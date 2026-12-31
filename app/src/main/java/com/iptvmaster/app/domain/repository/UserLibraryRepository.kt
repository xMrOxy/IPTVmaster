package com.iptvmaster.app.domain.repository

import com.iptvmaster.app.domain.model.FavoriteItem
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.WatchHistoryItem
import kotlinx.coroutines.flow.Flow

interface UserLibraryRepository {
    fun observeFavorites(profileId: Long): Flow<List<FavoriteItem>>
    fun observeFavoritesByType(profileId: Long, type: MediaType): Flow<List<FavoriteItem>>
    fun isFavorite(profileId: Long, type: MediaType, contentId: Long): Flow<Boolean>
    suspend fun toggleFavorite(
        profileId: Long,
        type: MediaType,
        contentId: Long,
        title: String,
        artworkUrl: String?,
    ): Boolean

    fun observeContinueWatching(profileId: Long, limit: Int = 20): Flow<List<WatchHistoryItem>>
    fun observeContinueWatchingByType(
        profileId: Long,
        type: MediaType,
        limit: Int = 20,
    ): Flow<List<WatchHistoryItem>>
    suspend fun getResumePositionMs(profileId: Long, type: MediaType, contentId: Long): Long
    suspend fun saveWatchProgress(item: WatchHistoryItem)
    suspend fun removeWatchHistoryItem(profileId: Long, type: MediaType, contentId: Long)
}
