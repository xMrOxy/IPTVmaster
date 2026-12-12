package com.iptvmaster.app.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.TimestampUtils
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.ui.components.EmptyState
import com.iptvmaster.app.ui.components.FocusableCard
import com.iptvmaster.app.ui.theme.LocalSpacing

@Composable
fun EpgGuideScreen(
    onBack: () -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit,
    viewModel: LiveTvViewModel = hiltViewModel(),
) {
    val channels by viewModel.topChannels.collectAsStateWithLifecycle()
    val programs by viewModel.guideWindowEpg.collectAsStateWithLifecycle()
    val epgOffsetMinutes by viewModel.epgTimeOffsetMinutes.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncingEpg.collectAsStateWithLifecycle()
    val nowMs = System.currentTimeMillis()
    val programsByChannel = remember(programs) { programs.groupBy { it.epgChannelId } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LocalSpacing.current.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(
                    text = stringResource(R.string.epg_guide_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            Button(
                onClick = viewModel::syncXmltv,
                enabled = !isSyncing,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(LocalSpacing.current.xs))
                Text(if (isSyncing) stringResource(R.string.epg_syncing) else stringResource(R.string.epg_sync_xmltv))
            }
        }

        if (isSyncing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (channels.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.live_empty_title),
                subtitle = stringResource(R.string.epg_empty_subtitle),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(LocalSpacing.current.md),
                verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.md),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(channels, key = { it.id }) { channel ->
                    val channelPrograms = channel.epgChannelId?.let { programsByChannel[it] }.orEmpty()
                    FocusableCard(
                        onClick = {
                            onPlay(
                                PlaybackRequest(
                                    profileId = channel.profileId,
                                    contentType = MediaType.LIVE,
                                    contentId = channel.id,
                                    title = channel.name,
                                    artworkUrl = channel.logoUrl,
                                    streamUrl = channel.streamUrl,
                                ),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(LocalSpacing.current.md)) {
                            Text(
                                text = "${channel.num}. ${channel.name}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(LocalSpacing.current.xs))
                            if (channelPrograms.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.epg_no_data),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                val offsetMs = epgOffsetMinutes * 60_000L
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm)) {
                                    items(channelPrograms, key = { it.id }) { prog ->
                                        Column(modifier = Modifier.width(220.dp)) {
                                            Text(
                                                text = "${TimestampUtils.formatLocalTimeHm(prog.startTimeMs + offsetMs)} - ${TimestampUtils.formatLocalTimeHm(prog.endTimeMs + offsetMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = prog.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val progress = prog.progressFraction(nowMs - offsetMs)
                                            if (progress in 0.01f..0.99f) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                LinearProgressIndicator(
                                                    progress = { progress },
                                                    modifier = Modifier.fillMaxWidth(),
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
        }
    }
}
