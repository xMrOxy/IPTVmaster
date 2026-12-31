package com.iptvmaster.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.iptvmaster.app.core.database.entity.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Query(
        "SELECT * FROM watch_history " +
            "WHERE profileId = :profileId " +
            "ORDER BY updatedAtMs DESC LIMIT :limit",
    )
    fun observeContinueWatching(profileId: Long, limit: Int = 20): Flow<List<WatchHistoryEntity>>

    @Query(
        "SELECT * FROM watch_history " +
            "WHERE profileId = :profileId AND contentType = :contentType " +
            "ORDER BY updatedAtMs DESC LIMIT :limit",
    )
    fun observeContinueWatchingByType(
        profileId: Long,
        contentType: String,
        limit: Int = 20,
    ): Flow<List<WatchHistoryEntity>>

    @Query(
        "SELECT positionMs FROM watch_history " +
            "WHERE profileId = :profileId AND contentType = :contentType AND contentId = :contentId " +
            "LIMIT 1",
    )
    suspend fun getPositionMs(profileId: Long, contentType: String, contentId: Long): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WatchHistoryEntity)

    @Query(
        "DELETE FROM watch_history " +
            "WHERE profileId = :profileId AND contentType = :contentType AND contentId = :contentId",
    )
    suspend fun deleteItem(profileId: Long, contentType: String, contentId: Long)

    @Query("DELETE FROM watch_history WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)
}
