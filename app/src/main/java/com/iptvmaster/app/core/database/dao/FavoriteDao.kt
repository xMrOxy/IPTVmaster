package com.iptvmaster.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.iptvmaster.app.core.database.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE profileId = :profileId ORDER BY addedAtMs DESC")
    fun observeByProfile(profileId: Long): Flow<List<FavoriteEntity>>

    @Query(
        "SELECT * FROM favorites " +
            "WHERE profileId = :profileId AND contentType = :contentType " +
            "ORDER BY addedAtMs DESC",
    )
    fun observeByProfileAndType(profileId: Long, contentType: String): Flow<List<FavoriteEntity>>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM favorites " +
            "WHERE profileId = :profileId AND contentType = :contentType AND contentId = :contentId)",
    )
    fun isFavorite(profileId: Long, contentType: String, contentId: Long): Flow<Boolean>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM favorites " +
            "WHERE profileId = :profileId AND contentType = :contentType AND contentId = :contentId)",
    )
    suspend fun existsSync(profileId: Long, contentType: String, contentId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity)

    @Query(
        "DELETE FROM favorites " +
            "WHERE profileId = :profileId AND contentType = :contentType AND contentId = :contentId",
    )
    suspend fun delete(profileId: Long, contentType: String, contentId: Long)

    @Transaction
    suspend fun toggle(favorite: FavoriteEntity): Boolean {
        return if (existsSync(favorite.profileId, favorite.contentType, favorite.contentId)) {
            delete(favorite.profileId, favorite.contentType, favorite.contentId)
            false
        } else {
            insert(favorite)
            true
        }
    }
}
