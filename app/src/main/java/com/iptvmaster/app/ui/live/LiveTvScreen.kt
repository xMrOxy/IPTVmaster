package com.iptvmaster.app.ui.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.compose.AsyncImage
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.core.common.TimestampUtils
import com.iptvmaster.app.domain.model.Channel
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.ui.components.CatalogBrowserScaffold
import com.iptvmaster.app.ui.components.EmptyState
import com.iptvmaster.app.ui.components.FocusableCard
import com.iptvmaster.app.ui.components.LoadingState
import com.iptvmaster.app.ui.theme.IptvFocusBorder
import com.iptvmaster.app.ui.theme.IptvOutline
import com.iptvmaster.app.ui.theme.IptvSurface
import com.iptvmaster.app.ui.theme.IptvSurfaceElevated
import com.iptvmaster.app.ui.theme.IptvSurfaceVariant
import com.iptvmaster.app.ui.theme.LocalSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LiveTvScreen(
    onBack: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit,
    viewModel: LiveTvViewModel = hiltViewModel(),
) {
    val isTv = LocalIsTv.current
    val isTablet = LocalIsTablet.current
    val gridMinSize = when {
        isTv -> 150.dp
        isTablet -> 170.dp
        else -> 130.dp
    }
    val gridPadding = if (isTablet) 16.dp else 12.dp
    val gridGap = if (isTablet) 14.dp else 10.dp
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val isFavoritesSelected by viewModel.isFavoritesSelected.collectAsStateWithLifecycle()
    val favoriteChannels by viewModel.favoriteChannels.collectAsStateWithLifecycle()
    val channels = viewModel.channelsPaged.collectAsLazyPagingItems()
    val selectedChannel by viewModel.selectedChannel.collectAsStateWithLifecycle()
    val selectedEpg by viewModel.selectedChannelEpg.collectAsStateWithLifecycle()
    val currentPrograms by viewModel.currentProgramsByChannel.collectAsStateWithLifecycle()
    val epgOffsetMinutes by viewModel.epgTimeOffsetMinutes.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteChannelIds.collectAsStateWithLifecycle()
    var showEpgSheet by remember { mutableStateOf(false) }
    var actionDialogChannel by remember { mutableStateOf<Channel?>(null) }
    val gridState = rememberLazyGridState()
    var previousCategoryId by rememberSaveable { mutableStateOf(selectedCategoryId) }

    LaunchedEffect(selectedCategoryId) {
        if (previousCategoryId != selectedCategoryId) {
            previousCategoryId = selectedCategoryId
            gridState.scrollToItem(0)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.ensureEpgLoaded()
    }

    CatalogBrowserScaffold(
        sectionTitle = stringResource(R.string.live_title),
        categories = categories,
        selectedCategoryId = selectedCategoryId,
        onSelectCategory = viewModel::selectCategory,
        onBack = onBack,
        onOpenSearch = onOpenSearch,
        isFavoritesSelected = isFavoritesSelected,
        onSelectFavorites = viewModel::selectFavorites,
    ) {
        if (isFavoritesSelected) {
            if (favoriteChannels.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.live_empty_favorites_title),
                    subtitle = stringResource(R.string.live_empty_favorites_subtitle),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = gridMinSize),
                    contentPadding = PaddingValues(gridPadding),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                    verticalArrangement = Arrangement.spacedBy(gridGap),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    gridItems(favoriteChannels, key = { it.id }) { channel ->
                        val epgKey = channel.epgChannelId?.takeIf { it.isNotBlank() } ?: channel.id.toString()
                        ChannelGridCard(
                            channel = channel,
                            currentProg = currentPrograms[epgKey],
                            epgOffsetMinutes = epgOffsetMinutes,
                            isFavorite = channel.id in favoriteIds,
                            isTv = isTv,
                            onPlay = onPlay,
                            onOpenEpg = {
                                viewModel.selectChannelForEpg(channel)
                                showEpgSheet = true
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(channel) },
                            onLongClick = { actionDialogChannel = channel },
                        )
                    }
                }
            }
        } else if (channels.itemCount == 0) {
            if (channels.loadState.refresh is LoadState.Loading) {
                LoadingState()
            } else {
                EmptyState(
                    title = stringResource(R.string.live_empty_title),
                    subtitle = stringResource(R.string.live_empty_subtitle),
                )
            }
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
                    count = channels.itemCount,
                    key = { idx -> channels.peek(idx)?.id ?: idx },
                ) { idx ->
                    val channel = channels[idx] ?: return@items
                    val epgKey = channel.epgChannelId?.takeIf { it.isNotBlank() } ?: channel.id.toString()
                    ChannelGridCard(
                        channel = channel,
                        currentProg = currentPrograms[epgKey],
                        epgOffsetMinutes = epgOffsetMinutes,
                        isFavorite = channel.id in favoriteIds,
                        isTv = isTv,
                        onPlay = onPlay,
                        onOpenEpg = {
                            viewModel.selectChannelForEpg(channel)
                            showEpgSheet = true
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(channel) },
                        onLongClick = { actionDialogChannel = channel },
                    )
                }
            }
        }
    }

    val targetChannel = actionDialogChannel
    if (targetChannel != null) {
        val isFav = targetChannel.id in favoriteIds
        var seenFreshKeyDown by remember(targetChannel.id) { mutableStateOf(false) }

        Dialog(onDismissRequest = { actionDialogChannel = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = IptvSurface,
                border = BorderStroke(1.dp, IptvOutline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .onPreviewKeyEvent { event ->
                        val isSelectKey = event.key == Key.DirectionCenter ||
                            event.key == Key.Enter ||
                            event.key == Key.NumPadEnter
                        if (!isSelectKey) return@onPreviewKeyEvent false

                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (!seenFreshKeyDown && event.nativeKeyEvent.repeatCount == 0 && !event.nativeKeyEvent.isLongPress) {
                                    seenFreshKeyDown = true
                                    false
                                } else if (!seenFreshKeyDown) {
                                    // Swallow ongoing key-repeat events from the long-press that opened this dialog.
                                    true
                                } else {
                                    false
                                }
                            }

                            KeyEventType.KeyUp -> {
                                if (!seenFreshKeyDown) {
                                    // Swallow the KeyUp from releasing the long-press that opened this dialog.
                                    true
                                } else {
                                    false
                                }
                            }

                            else -> false
                        }
                    },
            ) {
                Column(
                    modifier = Modifier.padding(LocalSpacing.current.lg),
                    verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
                ) {
                    Text(
                        text = targetChannel.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.live_action_dialog_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    DialogActionOption(
                        icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        iconTint = if (isFav) Color(0xFFE83A5F) else Color.White,
                        label = if (isFav) stringResource(R.string.live_action_remove_favorite) else stringResource(R.string.live_action_add_favorite),
                        onClick = {
                            viewModel.toggleFavorite(targetChannel)
                            actionDialogChannel = null
                        },
                    )
                    DialogActionOption(
                        icon = Icons.Default.Info,
                        iconTint = Color.White,
                        label = stringResource(R.string.live_action_epg),
                        onClick = {
                            viewModel.selectChannelForEpg(targetChannel)
                            actionDialogChannel = null
                            showEpgSheet = true
                        },
                    )
                    DialogActionOption(
                        icon = Icons.Default.Close,
                        iconTint = Color.White,
                        label = stringResource(R.string.action_close),
                        onClick = { actionDialogChannel = null },
                    )
                }
            }
        }
    }

    if (showEpgSheet && selectedChannel != null) {
        ModalBottomSheet(onDismissRequest = { showEpgSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(LocalSpacing.current.md),
                verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
            ) {
                Text(
                    text = "EPG • ${selectedChannel?.name.orEmpty()}",
                    style = MaterialTheme.typography.titleLarge,
                )
                if (selectedEpg.isEmpty()) {
                    Text(
                        text = stringResource(R.string.live_epg_sheet_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val offsetMs = epgOffsetMinutes * 60_000L
                    selectedEpg.take(8).forEach { prog ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${TimestampUtils.formatLocalTimeHm(prog.startTimeMs + offsetMs)} - ${TimestampUtils.formatLocalTimeHm(prog.endTimeMs + offsetMs)} • ${prog.title}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            prog.description?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(LocalSpacing.current.lg))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelGridCard(
    channel: Channel,
    currentProg: com.iptvmaster.app.domain.model.EpgProgram?,
    epgOffsetMinutes: Int,
    isFavorite: Boolean,
    isTv: Boolean,
    onPlay: (PlaybackRequest) -> Unit,
    onOpenEpg: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLongClick: () -> Unit,
) {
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
        onLongClick = onLongClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .background(Color(0xFF161C26)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp),
                ) {
                    val iconFocusModifier = if (isTv) {
                        Modifier.focusProperties { canFocus = false }
                    } else {
                        Modifier
                    }
                    IconButton(
                        onClick = onOpenEpg,
                        modifier = iconFocusModifier.size(28.dp),
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = stringResource(R.string.live_epg_cd),
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = iconFocusModifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = stringResource(R.string.live_favorite_cd),
                            tint = if (isFavorite) Color(0xFFE83A5F) else Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            val adjustedNowMs = System.currentTimeMillis() - epgOffsetMinutes * 60_000L
            val progProgress = currentProg?.progressFraction(adjustedNowMs) ?: 0f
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
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = currentProg?.title ?: stringResource(R.string.live_no_epg_info),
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

@Composable
private fun DialogActionOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) IptvSurfaceElevated else IptvSurfaceVariant)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) IptvFocusBorder else IptvOutline.copy(alpha = 0.35f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = LocalSpacing.current.md, vertical = LocalSpacing.current.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
    }
}
