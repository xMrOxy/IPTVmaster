package com.iptvmaster.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.iptvmaster.app.core.database.entity.EpisodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EpisodeDao {
    @Query(
        "SELECT * FROM episodes " +
            "WHERE profileId = :profileId AND seriesId = :seriesId " +
            "ORDER BY seasonNumber ASC, episodeNumber ASC",
    )
    fun observeBySeries(profileId: Long, seriesId: Long): Flow<List<EpisodeEntity>>

    @Query(
        "SELECT * FROM episodes " +
            "WHERE profileId = :profileId AND seriesId = :seriesId " +
            "ORDER BY seasonNumber ASC, episodeNumber ASC",
    )
    suspend fun getBySeries(profileId: Long, seriesId: Long): List<EpisodeEntity>

    @Query("SELECT * FROM episodes WHERE profileId = :profileId AND id = :episodeId LIMIT 1")
    suspend fun getById(profileId: Long, episodeId: Long): EpisodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(episodes: List<EpisodeEntity>)

    @Transaction
    suspend fun insertBatch(episodes: List<EpisodeEntity>) {
        if (episodes.isNotEmpty()) {
            insertAll(episodes)
        }
    }

    @Query("DELETE FROM episodes WHERE profileId = :profileId AND seriesId = :seriesId")
    suspend fun deleteBySeries(profileId: Long, seriesId: Long)

    @Query("DELETE FROM episodes WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Transaction
    suspend fun replaceForSeries(profileId: Long, seriesId: Long, episodes: List<EpisodeEntity>) {
        deleteBySeries(profileId, seriesId)
        if (episodes.isNotEmpty()) {
            episodes.chunked(500).forEach { insertAll(it) }
        }
    }
}
