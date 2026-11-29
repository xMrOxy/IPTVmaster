package com.iptvmaster.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.iptvmaster.app.core.database.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query(
        "SELECT * FROM categories " +
            "WHERE profileId = :profileId AND type = :type " +
            "ORDER BY sortOrder ASC, name ASC",
    )
    fun observeByType(profileId: Long, type: String): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE profileId = :profileId AND type = :type")
    suspend fun deleteByProfileAndType(profileId: Long, type: String)

    @Query("DELETE FROM categories WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Transaction
    suspend fun replaceByProfileAndType(
        profileId: Long,
        type: String,
        categories: List<CategoryEntity>,
    ) {
        deleteByProfileAndType(profileId, type)
        if (categories.isNotEmpty()) {
            categories.chunked(500).forEach { insertAll(it) }
        }
    }

    @Transaction
    suspend fun replaceAllForProfile(profileId: Long, categories: List<CategoryEntity>) {
        deleteByProfile(profileId)
        if (categories.isNotEmpty()) {
            categories.chunked(500).forEach { insertAll(it) }
        }
    }
}
