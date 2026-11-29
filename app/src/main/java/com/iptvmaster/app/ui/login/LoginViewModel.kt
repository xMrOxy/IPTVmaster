package com.iptvmaster.app.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.domain.usecase.LoginAndSyncXtreamUseCase
import com.iptvmaster.app.domain.usecase.SaveAndSyncM3uUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LoginMode {
    XTREAM,
    M3U,
}

data class LoginUiState(
    val mode: LoginMode = LoginMode.XTREAM,
    val profileName: String = "",
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val m3uUrl: String = "",
    val xmltvUrl: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val loginAndSyncXtream: LoginAndSyncXtreamUseCase,
    private val saveAndSyncM3u: SaveAndSyncM3uUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    val profiles: StateFlow<List<Profile>> = profileRepository.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val syncState: StateFlow<SyncState> = catalogRepository.syncState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncState.Idle)

    private val _navigateHome = MutableSharedFlow<Unit>()
    val navigateHome: SharedFlow<Unit> = _navigateHome.asSharedFlow()

    fun setMode(mode: LoginMode) {
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun updateProfileName(value: String) {
        _uiState.update { it.copy(profileName = value.replace("\n", "").replace("\r", ""), errorMessage = null) }
    }

    fun updateServerUrl(value: String) {
        val sanitized = value.replace("\r", "").trim()
        val extractedUrl = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
            .find(sanitized)?.value
        val extractedUser = Regex("""Username:\s*(\S+)""", RegexOption.IGNORE_CASE)
            .find(sanitized)?.groupValues?.getOrNull(1)
        val extractedPass = Regex("""Password:\s*(\S+)""", RegexOption.IGNORE_CASE)
            .find(sanitized)?.groupValues?.getOrNull(1)

        _uiState.update { state ->
            val cleanUrl = if (sanitized.contains('\n') && extractedUrl != null) {
                extractedUrl
            } else {
                sanitized.replace("\n", "")
            }
            state.copy(
                serverUrl = cleanUrl,
                username = extractedUser ?: state.username,
                password = extractedPass ?: state.password,
                errorMessage = null,
            )
        }
    }

    fun updateUsername(value: String) {
        _uiState.update { it.copy(username = value.replace("\n", "").replace("\r", ""), errorMessage = null) }
    }

    fun updatePassword(value: String) {
        _uiState.update { it.copy(password = value.replace("\n", "").replace("\r", ""), errorMessage = null) }
    }

    fun updateM3uUrl(value: String) {
        _uiState.update { it.copy(m3uUrl = value.replace("\n", "").replace("\r", ""), errorMessage = null) }
    }

    fun updateXmltvUrl(value: String) {
        _uiState.update { it.copy(xmltvUrl = value.replace("\n", "").replace("\r", ""), errorMessage = null) }
    }

    fun submit() {
        val current = _uiState.value
        if (current.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = when (current.mode) {
                LoginMode.XTREAM -> loginAndSyncXtream(
                    profileName = current.profileName,
                    serverUrl = current.serverUrl,
                    username = current.username,
                    password = current.password,
                )

                LoginMode.M3U -> saveAndSyncM3u(
                    profileName = current.profileName,
                    m3uUrl = current.m3uUrl,
                    xmltvUrl = current.xmltvUrl,
                )
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _navigateHome.emit(Unit)
                }

                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun selectProfile(profile: Profile) {
        viewModelScope.launch {
            profileRepository.setActiveProfile(profile.id)
            if (profile.lastSyncAtMs == 0L) {
                catalogRepository.syncProfile(profile.id)
            }
            _navigateHome.emit(Unit)
        }
    }

    fun deleteProfile(profileId: Long) {
        viewModelScope.launch {
            profileRepository.deleteProfile(profileId)
        }
    }
}
