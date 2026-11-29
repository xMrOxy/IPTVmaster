package com.iptvmaster.app.core.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.iptvmaster.app.core.database.entity.SeriesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesDao {
    @Query(
        "SELECT * FROM series " +
            "WHERE profileId = :profileId AND (:categoryId IS NULL OR categoryId = :categoryId) " +
            "ORDER BY num ASC, name ASC",
    )
    fun pagingSource(profileId: Long, categoryId: String?): PagingSource<Int, SeriesEntity>

    @Query("SELECT * FROM series WHERE profileId = :profileId ORDER BY num ASC, name ASC LIMIT :limit")
    fun observeTop(profileId: Long, limit: Int = 20): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series WHERE profileId = :profileId AND id = :seriesId LIMIT 1")
    suspend fun getById(profileId: Long, seriesId: Long): SeriesEntity?

    @Query(
        "SELECT * FROM series " +
            "WHERE profileId = :profileId AND name LIKE '%' || :query || '%' " +
            "ORDER BY name ASC LIMIT :limit",
    )
    fun search(profileId: Long, query: String, limit: Int = 50): Flow<List<SeriesEntity>>

    @Query("SELECT COUNT(*) FROM series WHERE profileId = :profileId")
    suspend fun countByProfile(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(series: List<SeriesEntity>)

    @Transaction
    suspend fun insertBatch(series: List<SeriesEntity>) {
        if (series.isNotEmpty()) {
            insertAll(series)
        }
    }

    @Query(
        "UPDATE series SET " +
            "plot = COALESCE(:plot, plot), " +
            "`cast` = COALESCE(:cast, `cast`), " +
            "director = COALESCE(:director, director), " +
            "genre = COALESCE(:genre, genre), " +
            "releaseDate = COALESCE(:releaseDate, releaseDate), " +
            "rating = COALESCE(:rating, rating), " +
            "backdropUrl = COALESCE(:backdropUrl, backdropUrl), " +
            "tmdbId = COALESCE(:tmdbId, tmdbId), " +
            "seasonsJson = COALESCE(:seasonsJson, seasonsJson), " +
            "detailUpdatedAtMs = :detailUpdatedAtMs " +
            "WHERE profileId = :profileId AND id = :seriesId",
    )
    suspend fun updateDetail(
        profileId: Long,
        seriesId: Long,
        plot: String?,
        cast: String?,
        director: String?,
        genre: String?,
        releaseDate: String?,
        rating: Double?,
        backdropUrl: String?,
        tmdbId: String?,
        seasonsJson: String?,
        detailUpdatedAtMs: Long,
    )

    @Query("DELETE FROM series WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Transaction
    suspend fun replaceAll(profileId: Long, series: List<SeriesEntity>) {
        deleteByProfile(profileId)
        if (series.isNotEmpty()) {
            series.chunked(500).forEach { insertAll(it) }
        }
    }
}
