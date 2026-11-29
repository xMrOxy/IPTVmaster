package com.iptvmaster.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.iptvmaster.app.core.database.entity.EpgProgramEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EpgDao {
    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE profileId = :profileId AND epgChannelId = :epgChannelId " +
            "AND endTimeMs > :fromMs AND startTimeMs < :toMs " +
            "ORDER BY startTimeMs ASC",
    )
    fun observeProgramsForChannel(
        profileId: Long,
        epgChannelId: String,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgramEntity>>

    // Note: pass at most ~500 channel IDs to stay well below SQLite's 999 bind variable limit.
    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE profileId = :profileId AND epgChannelId IN (:epgChannelIds) " +
            "AND endTimeMs > :fromMs AND startTimeMs < :toMs " +
            "ORDER BY epgChannelId ASC, startTimeMs ASC",
    )
    fun observeProgramsInWindow(
        profileId: Long,
        epgChannelIds: List<String>,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgramEntity>>

    // Safe unbounded alternative when observing all channels for a profile in a time window.
    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE profileId = :profileId " +
            "AND endTimeMs > :fromMs AND startTimeMs < :toMs " +
            "ORDER BY epgChannelId ASC, startTimeMs ASC",
    )
    fun observeAllProgramsInWindow(
        profileId: Long,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgramEntity>>

    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE profileId = :profileId AND epgChannelId = :epgChannelId " +
            "AND endTimeMs > :nowMs " +
            "ORDER BY startTimeMs ASC LIMIT 2",
    )
    suspend fun getCurrentAndNextForChannel(
        profileId: Long,
        epgChannelId: String,
        nowMs: Long,
    ): List<EpgProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<EpgProgramEntity>)

    @Transaction
    suspend fun insertBatch(programs: List<EpgProgramEntity>) {
        if (programs.isNotEmpty()) {
            insertAll(programs)
        }
    }

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId AND epgChannelId = :epgChannelId")
    suspend fun deleteByProfileAndChannel(profileId: Long, epgChannelId: String)

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId AND endTimeMs < :cutoffMs")
    suspend fun deleteExpired(profileId: Long, cutoffMs: Long)

    @Transaction
    suspend fun replaceForChannel(
        profileId: Long,
        epgChannelId: String,
        programs: List<EpgProgramEntity>,
    ) {
        deleteByProfileAndChannel(profileId, epgChannelId)
        if (programs.isNotEmpty()) {
            programs.chunked(500).forEach { insertAll(it) }
        }
    }

    @Transaction
    suspend fun replaceAll(profileId: Long, programs: List<EpgProgramEntity>) {
        deleteByProfile(profileId)
        if (programs.isNotEmpty()) {
            programs.chunked(500).forEach { insertAll(it) }
        }
    }
}
