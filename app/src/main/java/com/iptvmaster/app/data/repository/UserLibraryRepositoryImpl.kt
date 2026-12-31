package com.iptvmaster.app.data.repository

import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.database.dao.FavoriteDao
import com.iptvmaster.app.core.database.dao.WatchHistoryDao
import com.iptvmaster.app.core.database.entity.FavoriteEntity
import com.iptvmaster.app.data.mapper.toDomain
import com.iptvmaster.app.data.mapper.toEntity
import com.iptvmaster.app.domain.model.FavoriteItem
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class UserLibraryRepositoryImpl @Inject constructor(
    private val favoriteDao: FavoriteDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val dispatchers: DispatcherProvider,
) : UserLibraryRepository {

    override fun observeFavorites(profileId: Long): Flow<List<FavoriteItem>> =
        favoriteDao.observeByProfile(profileId).map { list -> list.map { it.toDomain() } }

    override fun observeFavoritesByType(profileId: Long, type: MediaType): Flow<List<FavoriteItem>> =
        favoriteDao.observeByProfileAndType(profileId, type.name).map { list -> list.map { it.toDomain() } }

    override fun isFavorite(profileId: Long, type: MediaType, contentId: Long): Flow<Boolean> =
        favoriteDao.isFavorite(profileId, type.name, contentId)

    override suspend fun toggleFavorite(
        profileId: Long,
        type: MediaType,
        contentId: Long,
        title: String,
        artworkUrl: String?,
    ): Boolean = withContext(dispatchers.io) {
        favoriteDao.toggle(
            FavoriteEntity(
                profileId = profileId,
                contentType = type.name,
                contentId = contentId,
                title = title,
                artworkUrl = artworkUrl,
                addedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    override fun observeContinueWatching(profileId: Long, limit: Int): Flow<List<WatchHistoryItem>> =
        watchHistoryDao.observeContinueWatching(profileId, limit).map { list -> list.map { it.toDomain() } }

    override fun observeContinueWatchingByType(
        profileId: Long,
        type: MediaType,
        limit: Int,
    ): Flow<List<WatchHistoryItem>> =
        watchHistoryDao.observeContinueWatchingByType(profileId, type.name, limit)
            .map { list -> list.map { it.toDomain() } }

    override suspend fun getResumePositionMs(
        profileId: Long,
        type: MediaType,
        contentId: Long,
    ): Long = withContext(dispatchers.io) {
        watchHistoryDao.getPositionMs(profileId, type.name, contentId) ?: 0L
    }

    override suspend fun saveWatchProgress(item: WatchHistoryItem) = withContext(dispatchers.io) {
        watchHistoryDao.upsert(item.toEntity())
    }

    override suspend fun removeWatchHistoryItem(profileId: Long, type: MediaType, contentId: Long) =
        withContext(dispatchers.io) {
            watchHistoryDao.deleteItem(profileId, type.name, contentId)
        }
}
