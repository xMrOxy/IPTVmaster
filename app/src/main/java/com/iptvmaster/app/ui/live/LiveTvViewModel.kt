package com.iptvmaster.app.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.EpgProgram
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class LiveTvViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val epgRepository: EpgRepository,
    private val userLibraryRepository: UserLibraryRepository,
    userPreferencesDataStore: UserPreferencesDataStore,
    dispatchers: DispatcherProvider,
) : ViewModel() {

    val epgTimeOffsetMinutes: StateFlow<Int> = userPreferencesDataStore.epgTimeOffsetMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val activeProfile = profileRepository.observeActiveProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _isFavoritesSelected = MutableStateFlow(false)
    val isFavoritesSelected: StateFlow<Boolean> = _isFavoritesSelected.asStateFlow()

    private val _selectedChannel = MutableStateFlow<Channel?>(null)
    val selectedChannel: StateFlow<Channel?> = _selectedChannel.asStateFlow()

    private val _isSyncingEpg = MutableStateFlow(false)
    val isSyncingEpg: StateFlow<Boolean> = _isSyncingEpg.asStateFlow()

    val categories: StateFlow<List<Category>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeCategories(profile.id, MediaType.LIVE)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val channelsPaged: Flow<PagingData<Channel>> = combine(
        activeProfile,
        _selectedCategoryId,
    ) { profile, categoryId -> profile?.id to categoryId }
        .flatMapLatest { (profileId, categoryId) ->
            if (profileId == null) flowOf(PagingData.empty())
            else catalogRepository.observeChannelsPaged(profileId, categoryId)
        }
        .cachedIn(viewModelScope)

    private val epgWindowTickMs: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(3_600_000L)
        }
    }

    val topChannels: StateFlow<List<Channel>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeTopChannels(profile.id, limit = 100)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selectedChannelEpg: StateFlow<List<EpgProgram>> = combine(
        activeProfile,
        _selectedChannel,
        epgWindowTickMs,
    ) { profile, channel, now -> Triple(profile?.id, channel, now) }
        .flatMapLatest { (profileId, channel, now) ->
            val epgId = channel?.epgChannelId
            if (profileId == null || epgId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                epgRepository.observeProgramsForChannel(
                    profileId = profileId,
                    epgChannelId = epgId,
                    fromMs = now - 3_600_000L,
                    toMs = now + 24 * 3_600_000L,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Scoped to the 100 channels rendered by EpgGuideScreen instead of all profile channels.
    val guideWindowEpg: StateFlow<List<EpgProgram>> = combine(
        activeProfile,
        topChannels,
        epgWindowTickMs,
    ) { profile, channels, now ->
        Triple(profile?.id, channels.mapNotNull { it.epgChannelId?.takeIf(String::isNotBlank) }.distinct(), now)
    }
        .flatMapLatest { (profileId, epgIds, now) ->
            if (profileId == null || epgIds.isEmpty()) {
                flowOf(emptyList())
            } else {
                epgRepository.observeProgramsInWindow(
                    profileId = profileId,
                    epgChannelIds = epgIds,
                    fromMs = now - 3_600_000L,
                    toMs = now + 12 * 3_600_000L,
                ).debounce(250L)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val clockTickMs: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    private val currentWindowEpg: Flow<List<EpgProgram>> = combine(
        activeProfile,
        epgTimeOffsetMinutes,
        epgWindowTickMs,
    ) { profile, offsetMinutes, now -> Triple(profile?.id, offsetMinutes, now) }
        .flatMapLatest { (profileId, offsetMinutes, now) ->
            if (profileId == null) {
                flowOf(emptyList())
            } else {
                val adjustedNow = now - offsetMinutes * 60_000L
                epgRepository.observeAllProgramsInWindow(
                    profileId = profileId,
                    fromMs = adjustedNow - 2 * 3_600_000L,
                    toMs = adjustedNow + 2 * 3_600_000L,
                ).debounce(250L)
            }
        }

    val currentProgramsByChannel: StateFlow<Map<String, EpgProgram>> = combine(
        currentWindowEpg,
        epgTimeOffsetMinutes,
        clockTickMs,
    ) { programs, offsetMinutes, nowMs ->
        val adjustedNow = nowMs - offsetMinutes * 60_000L
        programs
            .groupBy { it.epgChannelId }
            .mapValues { (_, list) ->
                list.firstOrNull { it.startTimeMs <= adjustedNow && it.endTimeMs > adjustedNow }
                    ?: list.firstOrNull { it.endTimeMs > adjustedNow }
                    ?: list.first()
            }
    }
        .flowOn(dispatchers.default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private var epgAutoSyncAttempted = false

    fun ensureEpgLoaded() {
        if (epgAutoSyncAttempted) return
        viewModelScope.launch {
            if (guideWindowEpg.value.isNotEmpty() || currentProgramsByChannel.value.isNotEmpty()) {
                epgAutoSyncAttempted = true
                return@launch
            }
            val profileId = activeProfile.value?.id ?: profileRepository.getActiveProfile()?.id ?: return@launch
            epgAutoSyncAttempted = true
            _isSyncingEpg.value = true
            epgRepository.syncXmltv(profileId)
            _isSyncingEpg.value = false
        }
    }

    val favoriteChannelIds: StateFlow<Set<Long>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptySet())
            else userLibraryRepository.observeFavoritesByType(profile.id, MediaType.LIVE)
                .map { list -> list.map { it.contentId }.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favoriteChannels: StateFlow<List<Channel>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeFavoriteChannels(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectCategory(categoryId: String?) {
        _isFavoritesSelected.value = false
        _selectedCategoryId.value = categoryId
    }

    fun selectFavorites() {
        _isFavoritesSelected.value = true
    }

    fun selectChannelForEpg(channel: Channel) {
        _selectedChannel.value = channel
        viewModelScope.launch {
            val profileId = activeProfile.value?.id ?: profileRepository.getActiveProfile()?.id ?: return@launch
            epgRepository.refreshShortEpg(
                profileId = profileId,
                streamId = channel.id,
                epgChannelId = channel.epgChannelId ?: channel.id.toString(),
            )
        }
    }

    fun syncXmltv() {
        if (_isSyncingEpg.value) return
        viewModelScope.launch {
            val profileId = activeProfile.value?.id ?: profileRepository.getActiveProfile()?.id ?: return@launch
            _isSyncingEpg.value = true
            epgRepository.syncXmltv(profileId)
            _isSyncingEpg.value = false
        }
    }

    fun toggleFavorite(channel: Channel) {
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                profileId = channel.profileId,
                type = MediaType.LIVE,
                contentId = channel.id,
                title = channel.name,
                artworkUrl = channel.logoUrl,
            )
        }
    }
}
