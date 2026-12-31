package com.iptvmaster.app.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.TimestampUtils
import com.iptvmaster.app.domain.model.Category
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.EpgProgram
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.ui.theme.IptvBackground
import com.iptvmaster.app.ui.theme.IptvFocusBorder
import com.iptvmaster.app.ui.theme.IptvOnSurfaceVariant
import com.iptvmaster.app.ui.theme.IptvOutline
import com.iptvmaster.app.ui.theme.IptvPrimary
import com.iptvmaster.app.ui.theme.IptvPrimaryContainer
import com.iptvmaster.app.ui.theme.IptvSurface
import com.iptvmaster.app.ui.theme.IptvSurfaceVariant
import kotlinx.coroutines.delay

@Composable
internal fun LiveMiniPlayerOverlay(
    activeRequest: PlaybackRequest,
    categories: List<Category>,
    selectedCategoryId: String?,
    channels: List<Channel>,
    currentEpgByChannel: Map<String, EpgProgram>,
    activeChannelEpg: List<EpgProgram>,
    epgOffsetMinutes: Int,
    clockNowMs: Long,
    leftPanelWidth: Dp,
    outerPadding: Dp,
    panelGap: Dp,
    previewWidth: Dp,
    previewHeight: Dp,
    onStepCategory: (Int) -> Unit,
    onChannelClick: (Channel) -> Unit,
    onReturnFullscreen: () -> Unit,
) {
    val categoryTitle = remember(categories, selectedCategoryId) {
        if (selectedCategoryId == null) null
        else categories.firstOrNull { it.id == selectedCategoryId }?.name
    } ?: stringResource(R.string.player_mini_all_categories)

    val listState = rememberLazyListState()
    val activeFocusRequester = remember { FocusRequester() }
    val activeIndex = remember(channels, activeRequest.contentId) {
        channels.indexOfFirst { it.id == activeRequest.contentId }
    }

    LaunchedEffect(selectedCategoryId, channels.isNotEmpty()) {
        if (channels.isNotEmpty()) {
            val targetIdx = if (activeIndex >= 0) activeIndex else 0
            listState.scrollToItem((targetIdx - 1).coerceAtLeast(0))
            delay(60L)
            runCatching { activeFocusRequester.requestFocus() }
        }
    }

    val offsetMs = epgOffsetMinutes * 60_000L
    val adjustedNowMs = clockNowMs - offsetMs
    val currentProgram = activeChannelEpg.firstOrNull { it.startTimeMs <= adjustedNowMs && it.endTimeMs > adjustedNowMs }
        ?: activeChannelEpg.firstOrNull { it.endTimeMs > adjustedNowMs }
    val nextProgram = currentProgram?.let { curr ->
        activeChannelEpg.firstOrNull { it.startTimeMs >= curr.endTimeMs }
    }

    // Background framing drawn around the persistent PlayerView slot (top-right).
    Box(modifier = Modifier.fillMaxSize()) {
        // Left panel background + channel browser
        Column(
            modifier = Modifier
                .width(leftPanelWidth + outerPadding)
                .fillMaxHeight()
                .background(IptvBackground)
                .padding(start = outerPadding, top = outerPadding, bottom = outerPadding),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = IptvSurface,
                border = BorderStroke(1.dp, IptvOutline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Category header with < / > steppers
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(IptvPrimaryContainer.copy(alpha = 0.72f))
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryStepButton(
                            icon = Icons.Default.ChevronLeft,
                            contentDescription = stringResource(R.string.player_channel_prev_cd),
                            onClick = { onStepCategory(-1) },
                        )
                        Text(
                            text = categoryTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        CategoryStepButton(
                            icon = Icons.Default.ChevronRight,
                            contentDescription = stringResource(R.string.player_channel_next_cd),
                            onClick = { onStepCategory(+1) },
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    // Channel list with compact names and live EPG underneath
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = channels,
                            key = { _, ch -> ch.id },
                        ) { idx, channel ->
                            val isActive = channel.id == activeRequest.contentId
                            val epgKey = channel.epgChannelId?.takeIf { it.isNotBlank() } ?: channel.id.toString()
                            val epg = currentEpgByChannel[epgKey]
                            val attachFocus = idx == activeIndex || (activeIndex < 0 && idx == 0)
                                MiniChannelRow(
                                    channel = channel,
                                    currentProgram = epg,
                                    epgOffsetMs = offsetMs,
                                    adjustedNowMs = adjustedNowMs,
                                    isActive = isActive,
                                    onClick = { onChannelClick(channel) },
                                    modifier = if (attachFocus) Modifier.focusRequester(activeFocusRequester) else Modifier,
                                )
                        }
                    }
                }
            }
        }

        // Right column background strips (above, beside, below the transparent PlayerView slot)
        val rightStart = leftPanelWidth + outerPadding + panelGap
        // Gap strip between left and right panels
        Box(
            modifier = Modifier
                .padding(start = leftPanelWidth + outerPadding)
                .width(panelGap)
                .fillMaxHeight()
                .background(IptvBackground),
        )
        // Top strip above preview
        Box(
            modifier = Modifier
                .padding(start = rightStart)
                .fillMaxWidth()
                .height(outerPadding)
                .background(IptvBackground),
        )
        // Right side area beside the preview (channel badge, name, current EPG)
        Box(
            modifier = Modifier
                .padding(start = rightStart + previewWidth, top = outerPadding, end = outerPadding)
                .fillMaxWidth()
                .height(previewHeight)
                .background(IptvBackground)
                .padding(start = 14.dp, end = 6.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = IptvPrimaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = null,
                            tint = IptvPrimary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "LIVE TV",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = IptvPrimary,
                        )
                    }
                }
                Text(
                    text = activeRequest.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = currentProgram?.title ?: stringResource(R.string.player_mini_epg_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = IptvOnSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (currentProgram != null) {
                    Text(
                        text = "${TimestampUtils.formatLocalTimeHm(currentProgram.startTimeMs + offsetMs)} - ${TimestampUtils.formatLocalTimeHm(currentProgram.endTimeMs + offsetMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = IptvPrimary,
                    )
                    LinearProgressIndicator(
                        progress = { currentProgram.progressFraction(adjustedNowMs) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = LiveEpgAccent,
                        trackColor = Color.White.copy(alpha = 0.15f),
                    )
                }
            }
        }
        // Rightmost outer padding strip
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .width(outerPadding)
                .fillMaxHeight()
                .background(IptvBackground),
        )
        // Bottom EPG detail card below the video preview
        Box(
            modifier = Modifier
                .padding(start = rightStart, top = outerPadding + previewHeight, end = outerPadding, bottom = outerPadding)
                .fillMaxSize()
                .background(IptvBackground)
                .padding(top = 12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = IptvSurface,
                border = BorderStroke(1.dp, IptvOutline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.player_mini_now_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = IptvPrimary,
                        )
                        Text(
                            text = stringResource(R.string.player_mini_fullscreen_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = IptvOnSurfaceVariant,
                        )
                    }
                    if (currentProgram != null) {
                        Text(
                            text = "${TimestampUtils.formatLocalTimeHm(currentProgram.startTimeMs + offsetMs)} - ${TimestampUtils.formatLocalTimeHm(currentProgram.endTimeMs + offsetMs)} • ${currentProgram.title}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        currentProgram.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = IptvOnSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.player_mini_epg_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = IptvOnSurfaceVariant,
                        )
                    }

                    if (nextProgram != null) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Text(
                            text = stringResource(R.string.player_mini_next_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFFB74D),
                        )
                        Text(
                            text = "${TimestampUtils.formatLocalTimeHm(nextProgram.startTimeMs + offsetMs)} - ${TimestampUtils.formatLocalTimeHm(nextProgram.endTimeMs + offsetMs)} • ${nextProgram.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Subtle clickable border overlay directly over the live video preview slot
        Box(
            modifier = Modifier
                .padding(start = rightStart, top = outerPadding)
                .size(width = previewWidth, height = previewHeight)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, IptvOutline.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .clickable(onClick = onReturnFullscreen),
        )
    }
}

@Composable
private fun CategoryStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .then(
                if (focused) Modifier.border(2.dp, IptvFocusBorder, CircleShape)
                else Modifier,
            )
            .onFocusChanged { focused = it.isFocused },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

private val LiveEpgAccent = Color(0xFF1ED99A)

@Composable
private fun MiniChannelRow(
    channel: Channel,
    currentProgram: EpgProgram?,
    epgOffsetMs: Long,
    adjustedNowMs: Long,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val bgColor = when {
        focused && isActive -> IptvPrimaryContainer
        focused -> IptvSurfaceVariant
        isActive -> IptvPrimaryContainer.copy(alpha = 0.55f)
        else -> Color.Transparent
    }
    val border = when {
        focused -> BorderStroke(2.dp, IptvFocusBorder)
        isActive -> BorderStroke(1.dp, IptvPrimary.copy(alpha = 0.65f))
        else -> null
    }

    Surface(
        onClick = onClick,
        shape = shape,
        color = bgColor,
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!channel.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.28f)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(IptvSurfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = null,
                        tint = if (isActive) IptvPrimary else IptvOnSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (isActive || focused) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isActive || focused) Color.White else Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val epgLine = if (currentProgram != null) {
                    "${TimestampUtils.formatLocalTimeHm(currentProgram.startTimeMs + epgOffsetMs)} • ${currentProgram.title}"
                } else {
                    stringResource(R.string.player_mini_epg_empty)
                }
                Text(
                    text = epgLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (currentProgram != null) {
                        IptvOnSurfaceVariant
                    } else {
                        IptvOnSurfaceVariant.copy(alpha = 0.6f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val progProgress = currentProgram?.progressFraction(adjustedNowMs) ?: 0f
                if (progProgress > 0f) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = LiveEpgAccent,
                        trackColor = Color.White.copy(alpha = 0.15f),
                    )
                }
            }
        }
    }
}
