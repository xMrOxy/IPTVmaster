package com.iptvmaster.app.domain.repository

import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.domain.model.EpgProgram
import kotlinx.coroutines.flow.Flow

interface EpgRepository {
    fun observeProgramsForChannel(
        profileId: Long,
        epgChannelId: String,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgram>>

    fun observeProgramsInWindow(
        profileId: Long,
        epgChannelIds: List<String>,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgram>>

    fun observeAllProgramsInWindow(
        profileId: Long,
        fromMs: Long,
        toMs: Long,
    ): Flow<List<EpgProgram>>

    suspend fun getCurrentAndNext(
        profileId: Long,
        epgChannelId: String,
        nowMs: Long,
    ): List<EpgProgram>

    suspend fun refreshShortEpg(
        profileId: Long,
        streamId: Long,
        epgChannelId: String,
        limit: Int = 10,
    ): AppResult<List<EpgProgram>>

    suspend fun getMaxEndTimeMs(profileId: Long): Long?

    suspend fun syncXmltv(profileId: Long): AppResult<Int>
}
