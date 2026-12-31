package com.iptvmaster.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import coil3.compose.AsyncImage
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.FavoriteItem
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.model.WatchHistoryItem
import com.iptvmaster.app.ui.theme.LocalSpacing

@Composable
fun <T : Any> CatalogMediaBrowser(
    sectionTitle: String,
    categories: List<Category>,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    isFavoritesSelected: Boolean,
    onSelectFavorites: () -> Unit,
    isContinueSelected: Boolean,
    onSelectContinueWatching: () -> Unit,
    favoriteItems: List<FavoriteItem>,
    favoriteIds: Set<Long>,
    continueWatching: List<WatchHistoryItem>,
    pagedItems: LazyPagingItems<T>,
    itemId: (T) -> Long,
    itemTitle: (T) -> String,
    itemArtworkUrl: (T) -> String?,
    emptyFavoritesTitle: String,
    emptyFavoritesSubtitle: String,
    emptyContinueTitle: String,
    emptyContinueSubtitle: String,
    emptyCatalogTitle: String,
    emptyCatalogSubtitle: String,
    onOpenDetail: (Long) -> Unit,
    onPlay: (PlaybackRequest) -> Unit,
    onRemoveFavorite: (FavoriteItem) -> Unit,
    onToggleFavorite: (T) -> Unit,
    showContinueSubtitle: Boolean = false,
) {
    val isTv = LocalIsTv.current
    val isTablet = LocalIsTablet.current
    val gridMinSize = when {
        isTv -> 150.dp
        isTablet -> 165.dp
        else -> 120.dp
    }
    val gridPadding = if (isTablet) 16.dp else 12.dp
    val gridGap = if (isTablet) 14.dp else 10.dp
    val favIconSize = if (isTablet) 20.dp else 16.dp
    val favBadgePadding = if (isTablet) 7.dp else 5.dp
    val gridState = rememberLazyGridState()
    var previousCategoryId by rememberSaveable { mutableStateOf(selectedCategoryId) }

    LaunchedEffect(selectedCategoryId) {
        if (previousCategoryId != selectedCategoryId) {
            previousCategoryId = selectedCategoryId
            gridState.scrollToItem(0)
        }
    }

    CatalogBrowserScaffold(
        sectionTitle = sectionTitle,
        categories = categories,
        selectedCategoryId = selectedCategoryId,
        onSelectCategory = onSelectCategory,
        onBack = onBack,
        onOpenSearch = onOpenSearch,
        isFavoritesSelected = isFavoritesSelected,
        onSelectFavorites = onSelectFavorites,
        isContinueWatchingSelected = isContinueSelected,
        onSelectContinueWatching = onSelectContinueWatching,
    ) {
        when {
            isFavoritesSelected -> {
                if (favoriteItems.isEmpty()) {
                    EmptyState(title = emptyFavoritesTitle, subtitle = emptyFavoritesSubtitle)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = gridMinSize),
                        contentPadding = PaddingValues(gridPadding),
                        horizontalArrangement = Arrangement.spacedBy(gridGap),
                        verticalArrangement = Arrangement.spacedBy(gridGap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        gridItems(favoriteItems, key = { it.contentId }) { fav ->
                            PosterMediaCard(
                                title = fav.title,
                                artworkUrl = fav.artworkUrl,
                                isFavorite = true,
                                isTv = isTv,
                                favIconSize = favIconSize,
                                favBadgePadding = favBadgePadding,
                                onClick = { onOpenDetail(fav.contentId) },
                                onToggleFavorite = { onRemoveFavorite(fav) },
                            )
                        }
                    }
                }
            }

            isContinueSelected -> {
                if (continueWatching.isEmpty()) {
                    EmptyState(title = emptyContinueTitle, subtitle = emptyContinueSubtitle)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = gridMinSize),
                        contentPadding = PaddingValues(gridPadding),
                        horizontalArrangement = Arrangement.spacedBy(gridGap),
                        verticalArrangement = Arrangement.spacedBy(gridGap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        gridItems(continueWatching, key = { it.contentId }) { item ->
                            FocusableCard(
                                onClick = {
                                    onPlay(
                                        PlaybackRequest(
                                            profileId = item.profileId,
                                            contentType = item.contentType,
                                            contentId = item.contentId,
                                            seriesId = item.seriesId,
                                            title = item.title,
                                            subtitle = item.subtitle,
                                            artworkUrl = item.artworkUrl,
                                            streamUrl = item.streamUrl,
                                            resumePositionMs = item.positionMs,
                                        ),
                                    )
                                },
                            ) {
                                Column {
                                    AsyncImage(
                                        model = item.artworkUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(2f / 3f),
                                    )
                                    LinearProgressIndicator(
                                        progress = { item.progressFraction },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (showContinueSubtitle) {
                                        Column(modifier = Modifier.padding(LocalSpacing.current.xs)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = item.subtitle.orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                minLines = 1,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            minLines = 2,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(LocalSpacing.current.xs),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            pagedItems.itemCount == 0 -> {
                if (pagedItems.loadState.refresh is LoadState.Loading) {
                    LoadingState()
                } else {
                    EmptyState(title = emptyCatalogTitle, subtitle = emptyCatalogSubtitle)
                }
            }

            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = gridMinSize),
                    contentPadding = PaddingValues(gridPadding),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                    verticalArrangement = Arrangement.spacedBy(gridGap),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        count = pagedItems.itemCount,
                        key = { idx -> pagedItems.peek(idx)?.let(itemId) ?: idx },
                    ) { idx ->
                        val item = pagedItems[idx] ?: return@items
                        val id = itemId(item)
                        PosterMediaCard(
                            title = itemTitle(item),
                            artworkUrl = itemArtworkUrl(item),
                            isFavorite = id in favoriteIds,
                            isTv = isTv,
                            favIconSize = favIconSize,
                            favBadgePadding = favBadgePadding,
                            onClick = { onOpenDetail(id) },
                            onToggleFavorite = { onToggleFavorite(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterMediaCard(
    title: String,
    artworkUrl: String?,
    isFavorite: Boolean,
    isTv: Boolean,
    favIconSize: androidx.compose.ui.unit.Dp,
    favBadgePadding: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    FocusableCard(
        onClick = onClick,
        onLongClick = onToggleFavorite,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f),
            ) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .then(
                            if (isTv) Modifier.focusProperties { canFocus = false }
                            else Modifier.clickable(onClick = onToggleFavorite),
                        )
                        .padding(favBadgePadding),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavorite) {
                            stringResource(R.string.vod_remove_favorite_cd)
                        } else {
                            stringResource(R.string.vod_add_favorite_cd)
                        },
                        tint = if (isFavorite) Color(0xFFE83A5F) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(favIconSize),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(LocalSpacing.current.xs),
            )
        }
    }
}
