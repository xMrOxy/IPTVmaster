package com.iptvmaster.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.iptvmaster.app.core.database.entity.ProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY createdAtMs ASC, id ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    fun observeById(profileId: Long): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    suspend fun getById(profileId: Long): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(profile: ProfileEntity): Long

    @Update
    suspend fun update(profile: ProfileEntity)

    @Transaction
    suspend fun saveProfile(profile: ProfileEntity): Long {
        return if (profile.id == 0L) {
            insert(profile)
        } else {
            update(profile)
            profile.id
        }
    }

    @Query(
        "UPDATE profiles SET lastSyncAtMs = :lastSyncAtMs, " +
            "lastLiveSyncAtMs = :lastSyncAtMs, " +
            "lastVodSyncAtMs = :lastSyncAtMs, " +
            "lastSeriesSyncAtMs = :lastSyncAtMs " +
            "WHERE id = :profileId",
    )
    suspend fun updateLastSync(profileId: Long, lastSyncAtMs: Long)

    @Query("UPDATE profiles SET lastSyncAtMs = :ts, lastLiveSyncAtMs = :ts WHERE id = :profileId")
    suspend fun updateLastLiveSync(profileId: Long, ts: Long)

    @Query("UPDATE profiles SET lastSyncAtMs = :ts, lastVodSyncAtMs = :ts WHERE id = :profileId")
    suspend fun updateLastVodSync(profileId: Long, ts: Long)

    @Query("UPDATE profiles SET lastSyncAtMs = :ts, lastSeriesSyncAtMs = :ts WHERE id = :profileId")
    suspend fun updateLastSeriesSync(profileId: Long, ts: Long)

    @Query("UPDATE profiles SET lastEpgSyncAtMs = :ts WHERE id = :profileId")
    suspend fun updateLastEpgSync(profileId: Long, ts: Long)

    @Query("DELETE FROM profiles WHERE id = :profileId")
    suspend fun deleteById(profileId: Long)
}
