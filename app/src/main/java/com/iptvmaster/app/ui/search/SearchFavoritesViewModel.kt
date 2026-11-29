package com.iptvmaster.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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

    val currentLiveFavoritePrograms: StateFlow<Map<Long, EpgProgram>> = combine(
        activeProfile,
        favorites,
    ) { profile, favs -> profile?.id to favs.filter { it.contentType == MediaType.LIVE } }
        .flatMapLatest { (profileId, liveFavs) ->
            if (profileId == null || liveFavs.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val now = System.currentTimeMillis()
                epgRepository.observeAllProgramsInWindow(
                    profileId = profileId,
                    fromMs = now - 3_600_000L,
                    toMs = now + 12 * 3_600_000L,
                ).map { programs ->
                    val nowMs = System.currentTimeMillis()
                    val byEpgId = programs.groupBy { it.epgChannelId }.mapValues { (_, list) ->
                        list.firstOrNull { it.startTimeMs <= nowMs && it.endTimeMs > nowMs }
                            ?: list.firstOrNull { it.endTimeMs > nowMs }
                            ?: list.first()
                    }
                    buildMap {
                        for (fav in liveFavs) {
                            val ch = catalogRepository.getChannelById(profileId, fav.contentId)
                            val epgId = ch?.epgChannelId
                            if (!epgId.isNullOrBlank()) {
                                byEpgId[epgId]?.let { put(fav.contentId, it) }
                            }
                        }
                    }
                }
            }
        }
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
