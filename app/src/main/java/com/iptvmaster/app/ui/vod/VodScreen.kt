package com.iptvmaster.app.ui.vod

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.iptvmaster.app.R
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.ui.components.CatalogMediaBrowser

@Composable
fun VodScreen(
    onBack: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit = {},
    onOpenDetail: (Long) -> Unit,
    viewModel: VodViewModel = hiltViewModel(),
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val isContinueSelected by viewModel.isContinueWatchingSelected.collectAsStateWithLifecycle()
    val isFavoritesSelected by viewModel.isFavoritesSelected.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatchingVods.collectAsStateWithLifecycle()
    val favoriteVods by viewModel.favoriteVods.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteVodIds.collectAsStateWithLifecycle()
    val vods = viewModel.vodsPaged.collectAsLazyPagingItems()

    CatalogMediaBrowser(
        sectionTitle = stringResource(R.string.vod_title),
        categories = categories,
        selectedCategoryId = selectedCategoryId,
        onSelectCategory = viewModel::selectCategory,
        onBack = onBack,
        onOpenSearch = onOpenSearch,
        isFavoritesSelected = isFavoritesSelected,
        onSelectFavorites = viewModel::selectFavorites,
        isContinueSelected = isContinueSelected,
        onSelectContinueWatching = viewModel::selectContinueWatching,
        favoriteItems = favoriteVods,
        favoriteIds = favoriteIds,
        continueWatching = continueWatching,
        pagedItems = vods,
        itemId = { it.id },
        itemTitle = { it.name },
        itemArtworkUrl = { it.posterUrl },
        emptyFavoritesTitle = stringResource(R.string.vod_empty_favorites_title),
        emptyFavoritesSubtitle = stringResource(R.string.vod_empty_favorites_subtitle),
        emptyContinueTitle = stringResource(R.string.vod_empty_continue_title),
        emptyContinueSubtitle = stringResource(R.string.vod_empty_continue_subtitle),
        emptyCatalogTitle = stringResource(R.string.vod_empty_title),
        emptyCatalogSubtitle = stringResource(R.string.vod_empty_subtitle),
        onOpenDetail = onOpenDetail,
        onPlay = onPlay,
        onRemoveFavorite = viewModel::removeFavorite,
        onToggleFavorite = viewModel::toggleFavorite,
        showContinueSubtitle = false,
    )
}
