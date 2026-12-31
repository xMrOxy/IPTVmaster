package com.iptvmaster.app.core.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.iptvmaster.app.core.database.entity.ChannelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelDao {
    @Query(
        "SELECT * FROM channels " +
            "WHERE profileId = :profileId AND (:categoryId IS NULL OR categoryId = :categoryId) " +
            "ORDER BY num ASC, name ASC",
    )
    fun pagingSource(profileId: Long, categoryId: String?): PagingSource<Int, ChannelEntity>

    @Query(
        "SELECT * FROM channels " +
            "WHERE profileId = :profileId " +
            "ORDER BY num ASC, name ASC LIMIT :limit",
    )
    fun observeAllLimited(profileId: Long, limit: Int = 500): Flow<List<ChannelEntity>>

    @Query(
        "SELECT * FROM channels " +
            "WHERE profileId = :profileId AND (:categoryId IS NULL OR categoryId = :categoryId) " +
            "ORDER BY num ASC, name ASC",
    )
    fun observeByProfileAndCategory(profileId: Long, categoryId: String?): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE profileId = :profileId ORDER BY num ASC, name ASC LIMIT :limit")
    fun observeTop(profileId: Long, limit: Int = 20): Flow<List<ChannelEntity>>

    @Query(
        "SELECT c.* FROM channels c " +
            "INNER JOIN favorites f ON f.profileId = c.profileId AND f.contentId = c.id AND f.contentType = 'LIVE' " +
            "WHERE c.profileId = :profileId " +
            "ORDER BY f.addedAtMs DESC",
    )
    fun observeFavoriteChannels(profileId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE profileId = :profileId AND id = :channelId LIMIT 1")
    suspend fun getById(profileId: Long, channelId: Long): ChannelEntity?

    @Query(
        "SELECT * FROM channels " +
            "WHERE profileId = :profileId AND name LIKE '%' || :query || '%' " +
            "ORDER BY num ASC, name ASC LIMIT :limit",
    )
    fun search(profileId: Long, query: String, limit: Int = 50): Flow<List<ChannelEntity>>

    @Query("SELECT COUNT(*) FROM channels WHERE profileId = :profileId")
    suspend fun countByProfile(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<ChannelEntity>)

    @Transaction
    suspend fun insertBatch(channels: List<ChannelEntity>) {
        if (channels.isNotEmpty()) {
            insertAll(channels)
        }
    }

    @Query("DELETE FROM channels WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Transaction
    suspend fun replaceAll(profileId: Long, channels: List<ChannelEntity>) {
        deleteByProfile(profileId)
        if (channels.isNotEmpty()) {
            channels.chunked(500).forEach { insertAll(it) }
        }
    }
}
