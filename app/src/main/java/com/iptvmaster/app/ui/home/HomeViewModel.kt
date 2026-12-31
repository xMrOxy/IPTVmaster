package com.iptvmaster.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val epgRepository: EpgRepository,
) : ViewModel() {

    val activeProfile: StateFlow<Profile?> = profileRepository.observeActiveProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val syncState: StateFlow<SyncState> = catalogRepository.syncState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncState.Idle)

    fun syncNow() {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            val result = catalogRepository.syncProfile(profileId)
            if (result is AppResult.Success) {
                epgRepository.syncXmltv(profileId)
            }
        }
    }

    fun syncSection(mediaType: MediaType) {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            catalogRepository.syncSection(profileId, mediaType)
        }
    }
}
