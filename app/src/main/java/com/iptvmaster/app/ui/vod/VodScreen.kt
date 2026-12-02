package com.iptvmaster.app.ui.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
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
fun VodScreen(
    onBack: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit = {},
    onOpenDetail: (Long) -> Unit,
    viewModel: VodViewModel = hiltViewModel(),
) {
    val isTv = LocalIsTv.current
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val isContinueSelected by viewModel.isContinueWatchingSelected.collectAsStateWithLifecycle()
    val isFavoritesSelected by viewModel.isFavoritesSelected.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatchingVods.collectAsStateWithLifecycle()
    val favoriteVods by viewModel.favoriteVods.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteVodIds.collectAsStateWithLifecycle()
    val vods = viewModel.vodsPaged.collectAsLazyPagingItems()
    val gridState = rememberLazyGridState()
    var previousCategoryId by rememberSaveable { mutableStateOf(selectedCategoryId) }

    LaunchedEffect(selectedCategoryId) {
        if (previousCategoryId != selectedCategoryId) {
            previousCategoryId = selectedCategoryId
            gridState.scrollToItem(0)
        }
    }

    CatalogBrowserScaffold(
        sectionTitle = stringResource(R.string.vod_title),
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
            if (favoriteVods.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.vod_empty_favorites_title),
                    subtitle = stringResource(R.string.vod_empty_favorites_subtitle),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isTv) 150.dp else 120.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    gridItems(favoriteVods, key = { it.contentId }) { fav ->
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
                    title = stringResource(R.string.vod_empty_continue_title),
                    subtitle = stringResource(R.string.vod_empty_continue_subtitle),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isTv) 150.dp else 120.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(LocalSpacing.current.xs),
                                )
                            }
                        }
                    }
                }
            }
        } else if (vods.itemCount == 0) {
            EmptyState(
                title = stringResource(R.string.vod_empty_title),
                subtitle = stringResource(R.string.vod_empty_subtitle),
            )
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = if (isTv) 150.dp else 120.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    count = vods.itemCount,
                    key = { idx -> vods.peek(idx)?.id ?: idx },
                ) { idx ->
                    val vod = vods[idx] ?: return@items
                    val isFavorite = vod.id in favoriteIds
                    FocusableCard(
                        onClick = { onOpenDetail(vod.id) },
                        onLongClick = { viewModel.toggleFavorite(vod) },
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f),
                            ) {
                                AsyncImage(
                                    model = vod.posterUrl,
                                    contentDescription = vod.name,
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
                                            else Modifier.clickable { viewModel.toggleFavorite(vod) },
                                        )
                                        .padding(5.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = if (isFavorite) stringResource(R.string.vod_remove_favorite_cd) else stringResource(R.string.vod_add_favorite_cd),
                                        tint = if (isFavorite) Color(0xFFE83A5F) else Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Text(
                                text = vod.name,
                                style = MaterialTheme.typography.labelMedium,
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
fun VodDetailScreen(
    vodId: Long,
    onBack: () -> Unit,
    onPlay: (PlaybackRequest) -> Unit,
    viewModel: VodViewModel = hiltViewModel(),
) {
    val item by viewModel.detailItem.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingDetail.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isDetailFavorite.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(vodId) {
        viewModel.loadDetail(vodId)
    }

    if (isLoading && item == null) {
        LoadingState(message = stringResource(R.string.vod_detail_loading))
        return
    }

    val vod = item
    if (vod == null) {
        EmptyState(
            title = stringResource(R.string.vod_detail_not_found_title),
            subtitle = stringResource(R.string.vod_detail_not_found_subtitle),
            actionLabel = stringResource(R.string.action_back),
            onAction = onBack,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(LocalSpacing.current.md),
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.md),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(
                text = vod.name,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.md),
        ) {
            AsyncImage(
                model = vod.posterUrl ?: vod.backdropUrl,
                contentDescription = vod.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(150.dp)
                    .aspectRatio(2f / 3f),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.xs),
            ) {
                vod.genre?.let { Text(stringResource(R.string.vod_detail_genre, it), style = MaterialTheme.typography.bodyMedium) }
                vod.releaseDate?.let { Text(stringResource(R.string.vod_detail_year, it), style = MaterialTheme.typography.bodyMedium) }
                vod.duration?.let { Text(stringResource(R.string.vod_detail_duration, it), style = MaterialTheme.typography.bodyMedium) }
                vod.rating?.let { Text(stringResource(R.string.vod_detail_rating, it), style = MaterialTheme.typography.bodyMedium) }
                vod.director?.let { Text(stringResource(R.string.vod_detail_director, it), style = MaterialTheme.typography.bodySmall) }

                Spacer(modifier = Modifier.height(LocalSpacing.current.sm))

                Row(horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm)) {
                    Button(
                        onClick = {
                            scope.launch {
                                val resumeMs = viewModel.getResumePositionMs(vod)
                                onPlay(
                                    PlaybackRequest(
                                        profileId = vod.profileId,
                                        contentType = MediaType.VOD,
                                        contentId = vod.id,
                                        title = vod.name,
                                        artworkUrl = vod.posterUrl,
                                        streamUrl = vod.streamUrl,
                                        resumePositionMs = resumeMs,
                                    ),
                                )
                            }
                        },
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_play))
                    }
                    OutlinedButton(onClick = { viewModel.toggleFavorite(vod) }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = stringResource(R.string.live_favorite_cd),
                        )
                    }
                }
            }
        }

        vod.plot?.let {
            Text(stringResource(R.string.vod_detail_plot), style = MaterialTheme.typography.titleMedium)
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        vod.cast?.let {
            Text(stringResource(R.string.vod_detail_cast), style = MaterialTheme.typography.titleMedium)
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
