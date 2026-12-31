package com.iptvmaster.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptvmaster.app.domain.repository.ProfileRepository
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
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchFavoritesViewModel @Inject constructor(
    profileRepository: ProfileRepository,
    private val searchCatalog: SearchCatalogUseCase,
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

    fun updateQuery(value: String) {
        _query.value = value
    }
}
