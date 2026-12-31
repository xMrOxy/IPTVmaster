package com.iptvmaster.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.iptvmaster.app.R
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.ui.components.EmptyState
import com.iptvmaster.app.ui.components.FocusableCard
import com.iptvmaster.app.ui.theme.LocalSpacing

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
