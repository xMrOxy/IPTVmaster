package com.iptvmaster.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptvmaster.app.core.common.DispatcherProvider
import com.iptvmaster.app.core.datastore.UserPreferencesDataStore
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.EpgProgram
import com.iptvmaster.app.domain.model.FavoriteItem
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import com.iptvmaster.app.domain.usecase.SearchCatalogUseCase
import com.iptvmaster.app.domain.usecase.SearchResults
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchFavoritesViewModel @Inject constructor(
    profileRepository: ProfileRepository,
    private val searchCatalog: SearchCatalogUseCase,
    private val catalogRepository: CatalogRepository,
    private val epgRepository: EpgRepository,
    private val userLibraryRepository: UserLibraryRepository,
    userPreferencesDataStore: UserPreferencesDataStore,
    dispatchers: DispatcherProvider,
) : ViewModel() {

    private val activeProfile = profileRepository.observeActiveProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val searchResults: StateFlow<SearchResults> = combine(
        activeProfile,
        _query.debounce(250),
    ) { profile, q -> profile?.id to q.trim() }
        .flatMapLatest { (profileId, q) ->
            if (profileId == null || q.length < 2) {
                flowOf(SearchResults())
            } else {
                searchCatalog(profileId, q)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())

    val favorites: StateFlow<List<FavoriteItem>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else userLibraryRepository.observeFavorites(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val favoriteLiveChannels: Flow<List<Channel>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeFavoriteChannels(profile.id)
        }

    private val epgWindowTickMs: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(3_600_000L)
        }
    }

    private val clockTickMs: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    val currentLiveFavoritePrograms: StateFlow<Map<Long, EpgProgram>> = combine(
        activeProfile,
        favoriteLiveChannels,
        epgWindowTickMs,
    ) { profile, channels, now -> Triple(profile?.id, channels, now) }
        .flatMapLatest { (profileId, channels, now) ->
            val epgIds = channels.mapNotNull { it.epgChannelId?.takeIf(String::isNotBlank) }.distinct()
            if (profileId == null || epgIds.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(
                    epgRepository.observeProgramsInWindow(
                        profileId = profileId,
                        epgChannelIds = epgIds,
                        fromMs = now - 3_600_000L,
                        toMs = now + 12 * 3_600_000L,
                    ).debounce(250L),
                    userPreferencesDataStore.epgTimeOffsetMinutes,
                    clockTickMs,
                ) { programs, offsetMinutes, nowMs ->
                    val adjustedNow = nowMs - offsetMinutes * 60_000L
                    val byEpgId = programs.groupBy { it.epgChannelId }.mapValues { (_, list) ->
                        list.firstOrNull { it.startTimeMs <= adjustedNow && it.endTimeMs > adjustedNow }
                            ?: list.firstOrNull { it.endTimeMs > adjustedNow }
                            ?: list.first()
                    }
                    buildMap {
                        for (ch in channels) {
                            val epgId = ch.epgChannelId
                            if (!epgId.isNullOrBlank()) {
                                byEpgId[epgId]?.let { put(ch.id, it) }
                            }
                        }
                    }
                }
            }
        }
        .flowOn(dispatchers.default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun updateQuery(value: String) {
        _query.value = value
    }

    fun removeFavorite(item: FavoriteItem) {
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                profileId = item.profileId,
                type = item.contentType,
                contentId = item.contentId,
                title = item.title,
                artworkUrl = item.artworkUrl,
            )
        }
    }

    suspend fun resolveStreamUrlForFavorite(item: FavoriteItem): String? {
        return when (item.contentType) {
            MediaType.LIVE -> catalogRepository.getChannelById(item.profileId, item.contentId)?.streamUrl
            MediaType.VOD -> when (val res = catalogRepository.getVodDetail(item.profileId, item.contentId)) {
                is com.iptvmaster.app.core.common.AppResult.Success -> res.data.streamUrl
                else -> null
            }
            MediaType.SERIES -> null
        }
    }
}
