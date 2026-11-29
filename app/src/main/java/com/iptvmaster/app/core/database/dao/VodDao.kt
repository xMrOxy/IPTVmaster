package com.iptvmaster.app.core.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.iptvmaster.app.core.database.entity.VodEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VodDao {
    @Query(
        "SELECT * FROM vods " +
            "WHERE profileId = :profileId AND (:categoryId IS NULL OR categoryId = :categoryId) " +
            "ORDER BY num ASC, name ASC",
    )
    fun pagingSource(profileId: Long, categoryId: String?): PagingSource<Int, VodEntity>

    @Query("SELECT * FROM vods WHERE profileId = :profileId ORDER BY num ASC, name ASC LIMIT :limit")
    fun observeTop(profileId: Long, limit: Int = 20): Flow<List<VodEntity>>

    @Query("SELECT * FROM vods WHERE profileId = :profileId AND id = :vodId LIMIT 1")
    suspend fun getById(profileId: Long, vodId: Long): VodEntity?

    @Query(
        "SELECT * FROM vods " +
            "WHERE profileId = :profileId AND name LIKE '%' || :query || '%' " +
            "ORDER BY name ASC LIMIT :limit",
    )
    fun search(profileId: Long, query: String, limit: Int = 50): Flow<List<VodEntity>>

    @Query("SELECT COUNT(*) FROM vods WHERE profileId = :profileId")
    suspend fun countByProfile(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(vods: List<VodEntity>)

    @Transaction
    suspend fun insertBatch(vods: List<VodEntity>) {
        if (vods.isNotEmpty()) {
            insertAll(vods)
        }
    }

    @Query(
        "UPDATE vods SET " +
            "tmdbId = COALESCE(:tmdbId, tmdbId), " +
            "backdropUrl = COALESCE(:backdropUrl, backdropUrl), " +
            "plot = COALESCE(:plot, plot), " +
            "`cast` = COALESCE(:cast, `cast`), " +
            "director = COALESCE(:director, director), " +
            "genre = COALESCE(:genre, genre), " +
            "releaseDate = COALESCE(:releaseDate, releaseDate), " +
            "duration = COALESCE(:duration, duration), " +
            "durationSecs = COALESCE(:durationSecs, durationSecs), " +
            "rating = COALESCE(:rating, rating), " +
            "detailUpdatedAtMs = :detailUpdatedAtMs " +
            "WHERE profileId = :profileId AND id = :vodId",
    )
    suspend fun updateDetail(
        profileId: Long,
        vodId: Long,
        tmdbId: String?,
        backdropUrl: String?,
        plot: String?,
        cast: String?,
        director: String?,
        genre: String?,
        releaseDate: String?,
        duration: String?,
        durationSecs: Long?,
        rating: Double?,
        detailUpdatedAtMs: Long,
    )

    @Query("DELETE FROM vods WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Transaction
    suspend fun replaceAll(profileId: Long, vods: List<VodEntity>) {
        deleteByProfile(profileId)
        if (vods.isNotEmpty()) {
            vods.chunked(500).forEach { insertAll(it) }
        }
    }
}
