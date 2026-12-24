package com.iptvmaster.app.ui.series

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.compose.AsyncImage
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.ui.components.CatalogBrowserScaffold
import com.iptvmaster.app.ui.components.EmptyState
import com.iptvmaster.app.ui.components.FocusableCard
import com.iptvmaster.app.ui.components.LoadingState
import com.iptvmaster.app.ui.theme.LocalSpacing
import kotlinx.coroutines.launch

@Composable
fun SeriesScreen(
    onBack: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit = {},
    onOpenDetail: (Long) -> Unit,
    viewModel: SeriesViewModel = hiltViewModel(),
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
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val isContinueSelected by viewModel.isContinueWatchingSelected.collectAsStateWithLifecycle()
    val isFavoritesSelected by viewModel.isFavoritesSelected.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatchingSeries.collectAsStateWithLifecycle()
    val favoriteSeries by viewModel.favoriteSeries.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteSeriesIds.collectAsStateWithLifecycle()
    val series = viewModel.seriesPaged.collectAsLazyPagingItems()
    val gridState = rememberLazyGridState()
    var previousCategoryId by rememberSaveable { mutableStateOf(selectedCategoryId) }

    LaunchedEffect(selectedCategoryId) {
        if (previousCategoryId != selectedCategoryId) {
            previousCategoryId = selectedCategoryId
            gridState.scrollToItem(0)
        }
    }

    CatalogBrowserScaffold(
        sectionTitle = stringResource(R.string.series_title),
        categories = categories,
        selectedCategoryId = selectedCategoryId,
        onSelectCategory = viewModel::selectCategory,
        onBack = onBack,
        onOpenSearch = onOpenSearch,
        isFavoritesSelected = isFavoritesSelected,
        onSelectFavorites = viewModel::selectFavorites,
        isContinueWatchingSelected = isContinueSelected,
        onSelectContinueWatching = viewModel::selectContinueWatching,
    ) {
        if (isFavoritesSelected) {
            if (favoriteSeries.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.series_empty_favorites_title),
                    subtitle = stringResource(R.string.series_empty_favorites_subtitle),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = gridMinSize),
                    contentPadding = PaddingValues(gridPadding),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                    verticalArrangement = Arrangement.spacedBy(gridGap),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    gridItems(favoriteSeries, key = { it.contentId }) { fav ->
                        FocusableCard(
                            onClick = { onOpenDetail(fav.contentId) },
                            onLongClick = { viewModel.removeFavorite(fav) },
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f),
                                ) {
                                    AsyncImage(
                                        model = fav.artworkUrl,
                                        contentDescription = fav.title,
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
                                                else Modifier.clickable { viewModel.removeFavorite(fav) },
                                            )
                                            .padding(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Favorite,
                                            contentDescription = stringResource(R.string.vod_remove_favorite_cd),
                                            tint = Color(0xFFE83A5F),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = fav.title,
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
        } else if (isContinueSelected) {
            if (continueWatching.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.series_empty_continue_title),
                    subtitle = stringResource(R.string.series_empty_continue_subtitle),
                )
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
                            }
                        }
                    }
                }
            }
        } else if (series.itemCount == 0) {
            EmptyState(
                title = stringResource(R.string.series_empty_title),
                subtitle = stringResource(R.string.series_empty_subtitle),
            )
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = gridMinSize),
                contentPadding = PaddingValues(gridPadding),
                horizontalArrangement = Arrangement.spacedBy(gridGap),
                verticalArrangement = Arrangement.spacedBy(gridGap),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    count = series.itemCount,
                    key = { idx -> series.peek(idx)?.id ?: idx },
                ) { idx ->
                    val item = series[idx] ?: return@items
                    val isFavorite = item.id in favoriteIds
                    FocusableCard(
                        onClick = { onOpenDetail(item.id) },
                        onLongClick = { viewModel.toggleFavorite(item) },
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f),
                            ) {
                                AsyncImage(
                                    model = item.coverUrl,
                                    contentDescription = item.name,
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
                                            else Modifier.clickable { viewModel.toggleFavorite(item) },
                                        )
                                        .padding(favBadgePadding),
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = if (isFavorite) stringResource(R.string.vod_remove_favorite_cd) else stringResource(R.string.vod_add_favorite_cd),
                                        tint = if (isFavorite) Color(0xFFE83A5F) else Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.size(favIconSize),
                                    )
                                }
                            }
                            Text(
                                text = item.name,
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

@Composable
fun SeriesDetailScreen(
    seriesId: Long,
    onBack: () -> Unit,
    onPlay: (PlaybackRequest) -> Unit,
    viewModel: SeriesViewModel = hiltViewModel(),
) {
    val series by viewModel.seriesDetail.collectAsStateWithLifecycle()
    val episodes by viewModel.episodes.collectAsStateWithLifecycle()
    val selectedSeason by viewModel.selectedSeason.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingDetail.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isDetailFavorite.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(seriesId) {
        viewModel.loadDetail(seriesId)
    }

    if (isLoading && series == null) {
        LoadingState(message = stringResource(R.string.series_detail_loading))
        return
    }

    val currentSeries = series
    if (currentSeries == null) {
        EmptyState(
            title = stringResource(R.string.series_detail_not_found_title),
            subtitle = stringResource(R.string.series_detail_not_found_subtitle),
            actionLabel = stringResource(R.string.action_back),
            onAction = onBack,
        )
        return
    }

    val seasonNumbers = episodes.map { it.seasonNumber }.distinct().sorted()
    val filteredEpisodes = episodes.filter { selectedSeason == null || it.seasonNumber == selectedSeason }
    val spacing = LocalSpacing.current
    val isTablet = LocalIsTablet.current

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .then(if (isTablet) Modifier.widthIn(max = 1200.dp) else Modifier)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = spacing.screenHorizontal,
                vertical = spacing.md,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    Text(
                        text = currentSeries.name,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(onClick = { viewModel.toggleFavorite(currentSeries) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = stringResource(R.string.live_favorite_cd),
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.md)) {
                AsyncImage(
                    model = currentSeries.coverUrl,
                    contentDescription = currentSeries.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(if (isTablet) 185.dp else 120.dp)
                        .aspectRatio(2f / 3f),
                )
                Column(verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.xs)) {
                    currentSeries.genre?.let { Text(stringResource(R.string.vod_detail_genre, it), style = MaterialTheme.typography.bodyMedium) }
                    currentSeries.rating?.let { Text(stringResource(R.string.vod_detail_rating, it), style = MaterialTheme.typography.bodyMedium) }
                    currentSeries.plot?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (seasonNumbers.isNotEmpty()) {
            item {
                val selectedSeasonRequester = remember { FocusRequester() }
                @OptIn(ExperimentalComposeUiApi::class)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
                    modifier = Modifier
                        .focusGroup()
                        .focusProperties {
                            enter = {
                                if (selectedSeason != null) selectedSeasonRequester else FocusRequester.Default
                            }
                        },
                ) {
                    items(seasonNumbers, key = { it }) { season ->
                        val isSelected = selectedSeason == season
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.selectSeason(season) },
                            label = { Text(stringResource(R.string.series_detail_season, season)) },
                            modifier = if (isSelected) Modifier.focusRequester(selectedSeasonRequester) else Modifier,
                        )
                    }
                }
            }
        }

        items(filteredEpisodes, key = { it.id }) { ep ->
            FocusableCard(
                onClick = {
                    scope.launch {
                        val resumeMs = viewModel.getEpisodeResumePositionMs(ep)
                        onPlay(
                            PlaybackRequest(
                                profileId = ep.profileId,
                                contentType = MediaType.SERIES,
                                contentId = ep.id,
                                seriesId = currentSeries.id,
                                title = currentSeries.name,
                                subtitle = "S${ep.seasonNumber}E${ep.episodeNumber} • ${ep.title}",
                                artworkUrl = ep.coverUrl ?: currentSeries.coverUrl,
                                streamUrl = ep.streamUrl,
                                resumePositionMs = resumeMs,
                            ),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(LocalSpacing.current.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.series_detail_episode, ep.episodeNumber, ep.title),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        ep.duration?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.series_detail_play_episode_cd))
                }
            }
        }
        }
    }
}
