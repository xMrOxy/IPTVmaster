package com.iptvmaster.app.domain.repository

import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.domain.model.Profile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    fun observeProfiles(): Flow<List<Profile>>
    fun observeActiveProfile(): Flow<Profile?>
    suspend fun getActiveProfile(): Profile?
    suspend fun getProfileById(profileId: Long): Profile?
    suspend fun setActiveProfile(profileId: Long)

    suspend fun loginXtream(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String,
    ): AppResult<Profile>

    suspend fun saveM3uProfile(
        profileName: String,
        m3uUrl: String,
        xmltvUrl: String = "",
    ): AppResult<Profile>

    suspend fun deleteProfile(profileId: Long)
}
