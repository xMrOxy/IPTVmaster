package com.iptvmaster.app.ui.vod

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.data.repository.TmdbRepository
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.FavoriteItem
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.TmdbMovieEnrichment
import com.iptvmaster.app.domain.model.VodItem
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VodViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val tmdbRepository: TmdbRepository,
) : ViewModel() {

    private val activeProfile = profileRepository.observeActiveProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _isContinueWatchingSelected = MutableStateFlow(false)
    val isContinueWatchingSelected: StateFlow<Boolean> = _isContinueWatchingSelected.asStateFlow()

    private val _isFavoritesSelected = MutableStateFlow(false)
    val isFavoritesSelected: StateFlow<Boolean> = _isFavoritesSelected.asStateFlow()

    val continueWatchingVods: StateFlow<List<WatchHistoryItem>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else userLibraryRepository.observeContinueWatchingByType(profile.id, MediaType.VOD, limit = 50)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _detailItem = MutableStateFlow<VodItem?>(null)
    val detailItem: StateFlow<VodItem?> = _detailItem.asStateFlow()

    private val _detailTmdb = MutableStateFlow<TmdbMovieEnrichment?>(null)
    val detailTmdb: StateFlow<TmdbMovieEnrichment?> = _detailTmdb.asStateFlow()

    private val _isLoadingDetail = MutableStateFlow(true)
    val isLoadingDetail: StateFlow<Boolean> = _isLoadingDetail.asStateFlow()

    val categories: StateFlow<List<Category>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeCategories(profile.id, MediaType.VOD)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val vodsPaged: Flow<PagingData<VodItem>> = combine(
        activeProfile.mapNotNull { it?.id }.distinctUntilChanged(),
        _selectedCategoryId,
    ) { profileId, categoryId -> profileId to categoryId }
        .distinctUntilChanged()
        .flatMapLatest { (profileId, categoryId) ->
            catalogRepository.observeVodsPaged(profileId, categoryId)
        }
        .cachedIn(viewModelScope)

    val isDetailFavorite: StateFlow<Boolean> = combine(
        activeProfile,
        _detailItem,
    ) { profile, item -> profile?.id to item?.id }
        .flatMapLatest { (profileId, vodId) ->
            if (profileId == null || vodId == null) flowOf(false)
            else userLibraryRepository.isFavorite(profileId, MediaType.VOD, vodId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val favoriteVods: StateFlow<List<FavoriteItem>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else userLibraryRepository.observeFavoritesByType(profile.id, MediaType.VOD)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteVodIds: StateFlow<Set<Long>> = favoriteVods
        .map { list -> list.map { it.contentId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun selectCategory(categoryId: String?) {
        _isFavoritesSelected.value = false
        _isContinueWatchingSelected.value = false
        _selectedCategoryId.value = categoryId
    }

    fun selectContinueWatching() {
        _isFavoritesSelected.value = false
        _isContinueWatchingSelected.value = true
    }

    fun selectFavorites() {
        _isContinueWatchingSelected.value = false
        _isFavoritesSelected.value = true
    }

    private var loadDetailJob: Job? = null

    fun loadDetail(vodId: Long, locale: Locale = Locale.getDefault()) {
        loadDetailJob?.cancel()
        loadDetailJob = viewModelScope.launch {
            if (_detailItem.value?.id != vodId) {
                _detailTmdb.value = null
            }
            _isLoadingDetail.value = true
            var loadedVod: VodItem? = null
            try {
                val profileId = activeProfile.value?.id ?: profileRepository.getActiveProfile()?.id ?: return@launch
                when (val res = catalogRepository.getVodDetail(profileId, vodId)) {
                    is AppResult.Success -> {
                        loadedVod = res.data
                        _detailItem.value = res.data
                    }
                    is AppResult.Error -> Unit
                }
            } finally {
                _isLoadingDetail.value = false
            }

            val vod = loadedVod ?: return@launch
            val enrichment = tmdbRepository.enrichMovie(vod, locale)
            if (_detailItem.value?.id == vod.id) {
                _detailTmdb.value = enrichment
            }
        }
    }

    suspend fun getResumePositionMs(vod: VodItem): Long =
        userLibraryRepository.getResumePositionMs(vod.profileId, MediaType.VOD, vod.id)

    fun toggleFavorite(vod: VodItem) {
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                profileId = vod.profileId,
                type = MediaType.VOD,
                contentId = vod.id,
                title = vod.name,
                artworkUrl = vod.posterUrl,
            )
        }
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
}
