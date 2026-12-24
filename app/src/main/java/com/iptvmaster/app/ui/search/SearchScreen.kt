package com.iptvmaster.app.ui.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.domain.model.FavoriteItem
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.ui.components.EmptyState
import com.iptvmaster.app.ui.components.FocusableCard
import com.iptvmaster.app.ui.theme.LocalSpacing
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    onBack: () -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit,
    onOpenVodDetail: (Long) -> Unit,
    onOpenSeriesDetail: (Long) -> Unit,
    viewModel: SearchFavoritesViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.searchResults.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(LocalSpacing.current.md),
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.xs),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::updateQuery,
                label = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.search_clear_cd))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        if (query.trim().length < 2) {
            EmptyState(
                title = stringResource(R.string.search_idle_title),
                subtitle = stringResource(R.string.search_idle_subtitle),
            )
        } else if (results.isEmpty) {
            EmptyState(
                title = stringResource(R.string.search_empty_title),
                subtitle = stringResource(R.string.search_empty_subtitle, query),
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (results.channels.isNotEmpty()) {
                    item {
                        Text(stringResource(R.string.search_section_live, results.channels.size), style = MaterialTheme.typography.titleMedium)
                    }
                    items(results.channels, key = { "ch_${it.id}" }) { ch ->
                        SearchResultRow(
                            title = ch.name,
                            subtitle = stringResource(R.string.search_type_live),
                            artworkUrl = ch.logoUrl,
                            onClick = {
                                onPlay(
                                    PlaybackRequest(
                                        profileId = ch.profileId,
                                        contentType = MediaType.LIVE,
                                        contentId = ch.id,
                                        title = ch.name,
                                        artworkUrl = ch.logoUrl,
                                        streamUrl = ch.streamUrl,
                                    ),
                                )
                            },
                        )
                    }
                }

                if (results.vods.isNotEmpty()) {
                    item {
                        Text(stringResource(R.string.search_section_vod, results.vods.size), style = MaterialTheme.typography.titleMedium)
                    }
                    items(results.vods, key = { "vod_${it.id}" }) { vod ->
                        SearchResultRow(
                            title = vod.name,
                            subtitle = stringResource(R.string.search_type_vod),
                            artworkUrl = vod.posterUrl,
                            onClick = { onOpenVodDetail(vod.id) },
                        )
                    }
                }

                if (results.series.isNotEmpty()) {
                    item {
                        Text(stringResource(R.string.search_section_series, results.series.size), style = MaterialTheme.typography.titleMedium)
                    }
                    items(results.series, key = { "ser_${it.id}" }) { ser ->
                        SearchResultRow(
                            title = ser.name,
                            subtitle = stringResource(R.string.search_type_series),
                            artworkUrl = ser.coverUrl,
                            onClick = { onOpenSeriesDetail(ser.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(
    mediaType: MediaType,
    onBack: () -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit,
    onOpenVodDetail: (Long) -> Unit,
    onOpenSeriesDetail: (Long) -> Unit,
    viewModel: SearchFavoritesViewModel = hiltViewModel(),
) {
    val isTv = LocalIsTv.current
    val isTablet = LocalIsTablet.current
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val liveFavoritePrograms by viewModel.currentLiveFavoritePrograms.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val displayed = remember(favorites, mediaType) {
        favorites.filter { it.contentType == mediaType }
    }
    val categoryTitle = when (mediaType) {
        MediaType.LIVE -> "Live TV"
        MediaType.VOD -> "Film"
        MediaType.SERIES -> "Serie TV"
    }
    val emptySubtitle = when (mediaType) {
        MediaType.LIVE -> "Aggiungi canali Live TV ai preferiti per ritrovarli qui."
        MediaType.VOD -> "Aggiungi film ai preferiti per ritrovarli qui."
        MediaType.SERIES -> "Aggiungi serie TV ai preferiti per ritrovarle qui."
    }

    val openFavorite: (FavoriteItem) -> Unit = { fav ->
        when (fav.contentType) {
            MediaType.VOD -> onOpenVodDetail(fav.contentId)
            MediaType.SERIES -> onOpenSeriesDetail(fav.contentId)
            MediaType.LIVE -> scope.launch {
                val url = viewModel.resolveStreamUrlForFavorite(fav)
                if (url != null) {
                    onPlay(
                        PlaybackRequest(
                            profileId = fav.profileId,
                            contentType = MediaType.LIVE,
                            contentId = fav.contentId,
                            title = fav.title,
                            artworkUrl = fav.artworkUrl,
                            streamUrl = url,
                        ),
                    )
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F1A)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro", tint = Color.White)
            }
            Text(
                text = "Preferiti • $categoryTitle (${displayed.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
            )
        }

        if (displayed.isEmpty()) {
            EmptyState(
                title = "Nessun preferito in $categoryTitle",
                subtitle = emptySubtitle,
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(
                    minSize = when {
                        isTv -> 150.dp
                        isTablet -> 165.dp
                        else -> 125.dp
                    },
                ),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                gridItems(displayed, key = { "${it.contentType}_${it.contentId}" }) { fav ->
                        FocusableCard(onClick = { openFavorite(fav) }) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(if (fav.contentType == MediaType.LIVE) 1.25f else 2f / 3f)
                                        .background(Color(0xFF161C26)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AsyncImage(
                                        model = fav.artworkUrl,
                                        contentDescription = fav.title,
                                        contentScale = if (fav.contentType == MediaType.LIVE) ContentScale.Fit else ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(if (fav.contentType == MediaType.LIVE) Modifier.padding(10.dp) else Modifier),
                                    )
                                    IconButton(
                                        onClick = { viewModel.removeFavorite(fav) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Favorite,
                                            contentDescription = "Rimuovi dai preferiti",
                                            tint = Color(0xFFE83A5F),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                val currentProg = if (fav.contentType == MediaType.LIVE) liveFavoritePrograms[fav.contentId] else null
                                val progProgress = currentProg?.progressFraction(System.currentTimeMillis()) ?: 0f
                                if (progProgress > 0f) {
                                    LinearProgressIndicator(
                                        progress = { progProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp),
                                        color = Color(0xFF1ED99A),
                                        trackColor = Color.White.copy(alpha = 0.15f),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF0E131B))
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = fav.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        minLines = if (fav.contentType == MediaType.LIVE) 1 else 2,
                                        maxLines = if (fav.contentType == MediaType.LIVE) 1 else 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (fav.contentType == MediaType.LIVE) {
                                        Text(
                                            text = currentProg?.title ?: "Live • Nessuna info EPG",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (currentProg != null) Color(0xFF1ED99A) else Color.White.copy(alpha = 0.45f),
                                            maxLines = 1,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .basicMarquee(),
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun SearchResultRow(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    onClick: () -> Unit,
) {
    FocusableCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LocalSpacing.current.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
        ) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
