package com.iptvmaster.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.TimestampUtils
import com.iptvmaster.app.core.player.OnlineSubtitleCandidate
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.ui.theme.IptvFocusBorder
import com.iptvmaster.app.ui.theme.IptvFocusGlow
import com.iptvmaster.app.ui.theme.IptvPrimary
import com.iptvmaster.app.ui.theme.IptvPrimaryContainer
import com.iptvmaster.app.ui.theme.LocalSpacing
import kotlinx.coroutines.delay

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AudioSettingsDialog(
    audioBoostDb: Int,
    audioTracks: List<com.iptvmaster.app.core.player.MediaTrackOption>,
    onSelectBoost: (Int) -> Unit,
    onSelectTrack: (com.iptvmaster.app.core.player.MediaTrackOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val boostFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { boostFocusRequester.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_audio_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.player_audio_boost_label), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val offLabel = stringResource(R.string.player_audio_boost_off)
                    listOf(0 to offLabel, 6 to "+6 dB", 8 to "+8 dB", 12 to "+12 dB", 16 to "+16 dB").forEachIndexed { index, (db, label) ->
                        val selected = audioBoostDb == db
                        var focused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = { onSelectBoost(db) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) IptvPrimaryContainer else Color.Transparent,
                            border = BorderStroke(
                                width = if (focused) 2.dp else 1.dp,
                                color = if (focused) IptvFocusBorder else if (selected) IptvPrimary else Color.Gray.copy(alpha = 0.4f),
                            ),
                            modifier = (if (index == 0) Modifier.focusRequester(boostFocusRequester) else Modifier)
                                .onFocusChanged { focused = it.isFocused },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Text(stringResource(R.string.player_audio_track_label), style = MaterialTheme.typography.titleSmall)
                if (audioTracks.isEmpty()) {
                    Text(stringResource(R.string.player_audio_track_default))
                } else {
                    audioTracks.forEach { track ->
                        TrackOptionRow(
                            label = track.label,
                            selected = track.isSelected,
                            onClick = { onSelectTrack(track) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            DialogCloseButton(onClick = onDismiss)
        },
    )
}

@Composable
internal fun SubtitleSelectionDialog(
    subtitlesDisabled: Boolean,
    subtitleTracks: List<com.iptvmaster.app.core.player.MediaTrackOption>,
    canSearchOnline: Boolean,
    onSearchOnline: () -> Unit,
    onSelectTrack: (com.iptvmaster.app.core.player.MediaTrackOption?) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstOptionFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { firstOptionFocusRequester.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_subtitles_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TrackOptionRow(
                    label = stringResource(R.string.player_subtitles_off),
                    selected = subtitlesDisabled,
                    onClick = { onSelectTrack(null) },
                    modifier = Modifier.focusRequester(firstOptionFocusRequester),
                )
                subtitleTracks.forEach { track ->
                    TrackOptionRow(
                        label = track.label,
                        selected = track.isSelected,
                        onClick = { onSelectTrack(track) },
                    )
                }
                if (canSearchOnline) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    var searchFocused by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = onSearchOnline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { searchFocused = it.isFocused }
                            .then(
                                if (searchFocused) {
                                    Modifier.border(2.dp, IptvFocusBorder, RoundedCornerShape(8.dp))
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.player_subtitles_search_online))
                    }
                }
            }
        },
        confirmButton = {
            DialogCloseButton(onClick = onDismiss)
        },
    )
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnlineSubtitleSearchDialog(
    state: OnlineSubtitleUiState,
    isSeries: Boolean,
    onQueryChange: (String) -> Unit,
    onSeasonChange: (Int) -> Unit,
    onEpisodeChange: (Int) -> Unit,
    onFilterLanguage: (String?) -> Unit,
    onSearch: () -> Unit,
    onSelectCandidate: (OnlineSubtitleCandidate) -> Unit,
    onDismiss: () -> Unit,
) {
    val searchBtnFocusRequester = remember { FocusRequester() }
    val firstResultFocusRequester = remember { FocusRequester() }

    val filteredResults = remember(state.results, state.languageFilter) {
        val filter = state.languageFilter
        if (filter == null) {
            state.results
        } else {
            state.results.filter { it.languageCode1 == filter }
        }
    }

    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { searchBtnFocusRequester.requestFocus() }
    }

    LaunchedEffect(filteredResults.size, state.isSearching) {
        if (!state.isSearching && filteredResults.isNotEmpty()) {
            delay(60L)
            runCatching { firstResultFocusRequester.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 780.dp)
                .fillMaxHeight(0.86f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Compact header row (title + matched IMDb + close button)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.player_subtitles_online_title),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        state.matchedTitle?.let { title ->
                            val display = if (state.matchedYear.isNullOrBlank()) title else "$title (${state.matchedYear})"
                            Text(
                                text = stringResource(R.string.player_subtitles_matched, display),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    DialogCloseButton(onClick = onDismiss)
                }

                HorizontalDivider()

                // Two-column landscape layout: controls on left, full-height results list on right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Left column: Search input, season/episode steppers, language filters
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = onQueryChange,
                            label = { Text(stringResource(R.string.player_subtitles_query_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        var btnFocused by remember { mutableStateOf(false) }
                        Button(
                            onClick = onSearch,
                            enabled = !state.isSearching && state.query.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchBtnFocusRequester)
                                .onFocusChanged { btnFocused = it.isFocused }
                                .then(
                                    if (btnFocused) {
                                        Modifier.border(2.dp, IptvFocusBorder, RoundedCornerShape(8.dp))
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.player_subtitles_search_action))
                        }

                        if (isSeries) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StepperChip(
                                    label = "${stringResource(R.string.player_subtitles_season)} ${state.season}",
                                    onDecrement = { onSeasonChange(state.season - 1) },
                                    onIncrement = { onSeasonChange(state.season + 1) },
                                )
                                StepperChip(
                                    label = "${stringResource(R.string.player_subtitles_episode)} ${state.episode}",
                                    onDecrement = { onEpisodeChange(state.episode - 1) },
                                    onIncrement = { onEpisodeChange(state.episode + 1) },
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val filters = listOf(
                                null to stringResource(R.string.player_subtitles_filter_all),
                                "it" to stringResource(R.string.player_subtitles_filter_it),
                                "en" to stringResource(R.string.player_subtitles_filter_en),
                            )
                            filters.forEach { (code, label) ->
                                val selected = state.languageFilter == code
                                var focused by remember { mutableStateOf(false) }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    border = if (focused) {
                                        BorderStroke(2.dp, IptvFocusBorder)
                                    } else if (selected) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .onFocusChanged { focused = it.isFocused }
                                        .clickable { onFilterLanguage(code) },
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    VerticalDivider(modifier = Modifier.fillMaxHeight())

                    // Right column: Full-height scrollable subtitle results list
                    Box(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                    ) {
                        when {
                            state.isSearching -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.align(Alignment.Center),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.width(22.dp))
                                    Text(
                                        text = stringResource(R.string.player_subtitles_searching),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            state.downloadingCandidateId != null -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.align(Alignment.Center),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.width(22.dp))
                                    Text(
                                        text = stringResource(R.string.player_subtitles_downloading),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            state.errorMessage != null -> {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                            state.hasSearched && filteredResults.isEmpty() -> {
                                Text(
                                    text = stringResource(R.string.player_subtitles_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    itemsIndexed(filteredResults, key = { _, item -> item.id + item.url }) { idx, candidate ->
                                        var focused by remember { mutableStateOf(false) }
                                        val rowMod = if (idx == 0) {
                                            Modifier.focusRequester(firstResultFocusRequester)
                                        } else {
                                            Modifier
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (focused) {
                                                IptvFocusGlow.copy(alpha = 0.22f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                            },
                                            border = if (focused) BorderStroke(2.dp, IptvFocusBorder) else null,
                                            modifier = rowMod
                                                .fillMaxWidth()
                                                .onFocusChanged { focused = it.isFocused }
                                                .clickable { onSelectCandidate(candidate) },
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = "${candidate.languageLabel} • ${candidate.formatLabel}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    text = candidate.fileName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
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

@Composable
private fun StepperChip(
    label: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        var decFocused by remember { mutableStateOf(false) }
        var incFocused by remember { mutableStateOf(false) }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = if (decFocused) BorderStroke(2.dp, IptvFocusBorder) else null,
            modifier = Modifier
                .onFocusChanged { decFocused = it.isFocused }
                .clickable(onClick = onDecrement),
        ) {
            Text("-", modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelMedium)
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = if (incFocused) BorderStroke(2.dp, IptvFocusBorder) else null,
            modifier = Modifier
                .onFocusChanged { incFocused = it.isFocused }
                .clickable(onClick = onIncrement),
        ) {
            Text("+", modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
        }
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (focused) {
                    Modifier
                        .background(IptvFocusGlow.copy(alpha = 0.20f))
                        .border(2.dp, IptvFocusBorder, RoundedCornerShape(8.dp))
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun DialogCloseButton(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (focused) {
                    Modifier.border(2.dp, IptvFocusBorder, RoundedCornerShape(8.dp))
                } else {
                    Modifier
                },
            ),
    ) {
        Text(stringResource(R.string.action_close))
    }
}

@Composable
internal fun AspectRatioSelectionDialog(
    selected: String,
    defaultAspectRatio: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstOptionFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { firstOptionFocusRequester.requestFocus() }
    }
    val defaultSuffix = stringResource(R.string.player_default_suffix)
    val options = listOf(
        "fit" to stringResource(R.string.settings_aspect_fit),
        "fill" to stringResource(R.string.settings_aspect_fill),
        "16_9" to stringResource(R.string.settings_aspect_16_9),
        "4_3" to stringResource(R.string.settings_aspect_4_3),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_aspect_ratio_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEachIndexed { index, (value, baseLabel) ->
                    val label = if (value == defaultAspectRatio) "$baseLabel $defaultSuffix" else baseLabel
                    TrackOptionRow(
                        label = label,
                        selected = selected == value,
                        onClick = { onSelect(value) },
                        modifier = if (index == 0) Modifier.focusRequester(firstOptionFocusRequester) else Modifier,
                    )
                }
            }
        },
        confirmButton = {
            DialogCloseButton(onClick = onDismiss)
        },
    )
}

@Composable
internal fun PlayerSettingsMenuDialog(
    showVideoQuality: Boolean,
    videoQualityLabel: String,
    audioLabel: String,
    subtitleLabel: String,
    aspectRatioLabel: String,
    onOpenVideoQuality: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onOpenAspectRatio: () -> Unit,
    onOpenNerdStats: () -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { firstFocus.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_settings_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showVideoQuality) {
                    PlayerMenuRow(
                        icon = Icons.Default.HighQuality,
                        title = stringResource(R.string.player_video_quality_title),
                        subtitle = videoQualityLabel,
                        onClick = onOpenVideoQuality,
                        modifier = Modifier.focusRequester(firstFocus),
                    )
                }
                PlayerMenuRow(
                    icon = Icons.Default.Audiotrack,
                    title = stringResource(R.string.player_audio_dialog_title),
                    subtitle = audioLabel,
                    onClick = onOpenAudio,
                    modifier = if (!showVideoQuality) Modifier.focusRequester(firstFocus) else Modifier,
                )
                PlayerMenuRow(
                    icon = Icons.Default.Subtitles,
                    title = stringResource(R.string.player_subtitles_cd),
                    subtitle = subtitleLabel,
                    onClick = onOpenSubtitles,
                )
                PlayerMenuRow(
                    icon = Icons.Default.AspectRatio,
                    title = stringResource(R.string.player_aspect_ratio_dialog_title),
                    subtitle = aspectRatioLabel,
                    onClick = onOpenAspectRatio,
                )
                PlayerMenuRow(
                    icon = Icons.Default.Info,
                    title = stringResource(R.string.player_info_title),
                    subtitle = stringResource(R.string.player_info_subtitle),
                    onClick = onOpenNerdStats,
                )
            }
        },
        confirmButton = {
            DialogCloseButton(onClick = onDismiss)
        },
    )
}

@Composable
private fun PlayerMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (focused) {
                    Modifier
                        .background(IptvFocusGlow.copy(alpha = 0.20f))
                        .border(2.dp, IptvFocusBorder, RoundedCornerShape(8.dp))
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun VideoQualitySelectionDialog(
    isAuto: Boolean,
    videoTracks: List<com.iptvmaster.app.core.player.MediaTrackOption>,
    onSelectTrack: (com.iptvmaster.app.core.player.MediaTrackOption?) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstOptionFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { firstOptionFocusRequester.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_video_quality_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TrackOptionRow(
                    label = stringResource(R.string.player_video_quality_auto),
                    selected = isAuto,
                    onClick = { onSelectTrack(null) },
                    modifier = Modifier.focusRequester(firstOptionFocusRequester),
                )
                videoTracks.forEach { track ->
                    TrackOptionRow(
                        label = track.label,
                        selected = !isAuto && track.isSelected,
                        onClick = { onSelectTrack(track) },
                    )
                }
            }
        },
        confirmButton = {
            DialogCloseButton(onClick = onDismiss)
        },
    )
}

@Composable
internal fun NerdStatsDialog(
    stats: com.iptvmaster.app.core.player.PlayerNerdStats,
    onDismiss: () -> Unit,
) {
    val rows = listOf(
        "Resolution" to stats.resolution,
        "FPS" to stats.fps,
        "Video Codec" to stats.videoCodec,
        "Video Bitrate" to stats.videoBitrate,
        "Dropped Frames" to stats.droppedFrames.toString(),
        "Audio Codec" to stats.audioCodec,
        "Audio Format" to stats.audioFormat,
        stringResource(R.string.player_info_subtitles_label) to stats.subtitlesSummary,
        "Buffer Ahead" to "${stats.bufferedAheadSec} (${stats.bufferedPercent}%)",
        "Buffer Preset" to stats.bufferPreset,
        "Stream Host" to stats.streamHost,
        "User-Agent" to stats.userAgent,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_info_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rows.forEach { (label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        },
        confirmButton = {
            DialogCloseButton(onClick = onDismiss)
        },
    )
}
