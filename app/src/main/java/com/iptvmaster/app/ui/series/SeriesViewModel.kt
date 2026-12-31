package com.iptvmaster.app.ui.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.iptvmaster.app.core.common.AppResult
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.Episode
import com.iptvmaster.app.domain.model.FavoriteItem
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.SeriesItem
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class SeriesViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val catalogRepository: CatalogRepository,
    private val userLibraryRepository: UserLibraryRepository,
) : ViewModel() {

    private val activeProfile = profileRepository.observeActiveProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _isContinueWatchingSelected = MutableStateFlow(false)
    val isContinueWatchingSelected: StateFlow<Boolean> = _isContinueWatchingSelected.asStateFlow()

    private val _isFavoritesSelected = MutableStateFlow(false)
    val isFavoritesSelected: StateFlow<Boolean> = _isFavoritesSelected.asStateFlow()

    val continueWatchingSeries: StateFlow<List<WatchHistoryItem>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else userLibraryRepository.observeContinueWatchingByType(profile.id, MediaType.SERIES, limit = 50)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _seriesDetail = MutableStateFlow<SeriesItem?>(null)
    val seriesDetail: StateFlow<SeriesItem?> = _seriesDetail.asStateFlow()

    private val _episodes = MutableStateFlow<List<Episode>>(emptyList())
    val episodes: StateFlow<List<Episode>> = _episodes.asStateFlow()

    private val _selectedSeason = MutableStateFlow<Int?>(null)
    val selectedSeason: StateFlow<Int?> = _selectedSeason.asStateFlow()

    private val _isLoadingDetail = MutableStateFlow(true)
    val isLoadingDetail: StateFlow<Boolean> = _isLoadingDetail.asStateFlow()

    val categories: StateFlow<List<Category>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else catalogRepository.observeCategories(profile.id, MediaType.SERIES)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val seriesPaged: Flow<PagingData<SeriesItem>> = combine(
        activeProfile.mapNotNull { it?.id }.distinctUntilChanged(),
        _selectedCategoryId,
    ) { profileId, categoryId -> profileId to categoryId }
        .distinctUntilChanged()
        .flatMapLatest { (profileId, categoryId) ->
            catalogRepository.observeSeriesPaged(profileId, categoryId)
        }
        .cachedIn(viewModelScope)

    val isDetailFavorite: StateFlow<Boolean> = combine(
        activeProfile,
        _seriesDetail,
    ) { profile, item -> profile?.id to item?.id }
        .flatMapLatest { (profileId, seriesId) ->
            if (profileId == null || seriesId == null) flowOf(false)
            else userLibraryRepository.isFavorite(profileId, MediaType.SERIES, seriesId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val favoriteSeries: StateFlow<List<FavoriteItem>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else userLibraryRepository.observeFavoritesByType(profile.id, MediaType.SERIES)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteSeriesIds: StateFlow<Set<Long>> = favoriteSeries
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

    fun selectSeason(seasonNumber: Int) {
        _selectedSeason.value = seasonNumber
    }

    fun loadDetail(seriesId: Long) {
        viewModelScope.launch {
            _isLoadingDetail.value = true
            try {
                val profileId = activeProfile.value?.id ?: profileRepository.getActiveProfile()?.id ?: return@launch
                when (val res = catalogRepository.getSeriesDetail(profileId, seriesId)) {
                    is AppResult.Success -> {
                        _seriesDetail.value = res.data.first
                        _episodes.value = res.data.second
                        val firstSeason = res.data.second.minOfOrNull { it.seasonNumber }
                            ?: res.data.first.seasons.firstOrNull()?.seasonNumber
                        _selectedSeason.value = firstSeason
                    }

                    is AppResult.Error -> Unit
                }
            } finally {
                _isLoadingDetail.value = false
            }
        }
    }

    suspend fun getEpisodeResumePositionMs(episode: Episode): Long =
        userLibraryRepository.getResumePositionMs(episode.profileId, MediaType.SERIES, episode.id)

    fun toggleFavorite(series: SeriesItem) {
        viewModelScope.launch {
            userLibraryRepository.toggleFavorite(
                profileId = series.profileId,
                type = MediaType.SERIES,
                contentId = series.id,
                title = series.name,
                artworkUrl = series.coverUrl,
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
