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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import com.iptvmaster.app.ui.theme.IptvOnSurfaceVariant
import com.iptvmaster.app.ui.theme.IptvOutline
import com.iptvmaster.app.ui.theme.IptvPrimary
import com.iptvmaster.app.ui.theme.IptvPrimaryContainer
import com.iptvmaster.app.ui.theme.LocalSpacing
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val onlineSubtitleState by viewModel.onlineSubtitleState.collectAsStateWithLifecycle()
    val isInPipMode by viewModel.isInPipMode.collectAsStateWithLifecycle()
    val defaultAspectRatio by viewModel.playerAspectRatio.collectAsStateWithLifecycle()
    val seekStepSeconds by viewModel.seekStepSeconds.collectAsStateWithLifecycle()
    val liveMiniPlayerOnBack by viewModel.liveMiniPlayerOnBack.collectAsStateWithLifecycle()
    val currentPlaybackRequest by viewModel.currentPlaybackRequest.collectAsStateWithLifecycle()
    val liveCategories by viewModel.liveCategories.collectAsStateWithLifecycle()
    val selectedLiveCategoryId by viewModel.selectedLiveCategoryId.collectAsStateWithLifecycle()
    val liveChannels by viewModel.liveChannels.collectAsStateWithLifecycle()
    val currentEpgByChannel by viewModel.currentEpgByChannel.collectAsStateWithLifecycle()
    val activeChannelEpg by viewModel.activeChannelEpg.collectAsStateWithLifecycle()
    val epgOffsetMinutes by viewModel.epgTimeOffsetMinutes.collectAsStateWithLifecycle()
    val epgClockMs by viewModel.epgClockMs.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val activeRequest = currentPlaybackRequest ?: request
    val isLive = activeRequest.contentType == MediaType.LIVE

    var controlsVisible by remember { mutableStateOf(true) }
    var zapBannerVisible by remember { mutableStateOf(false) }
    var zapBannerTick by remember { mutableIntStateOf(0) }
    var isMiniPlayerMode by remember { mutableStateOf(false) }
    var showPlayerMenuDialog by remember { mutableStateOf(false) }
    var showVideoQualityDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showOnlineSubtitleDialog by remember { mutableStateOf(false) }
    var showAspectRatioDialog by remember { mutableStateOf(false) }
    var showNerdStatsDialog by remember { mutableStateOf(false) }
    LaunchedEffect(showNerdStatsDialog) {
        viewModel.setNerdStatsVisible(showNerdStatsDialog)
    }
    var aspectRatioOverride by remember { mutableStateOf<String?>(null) }
    val activeAspectRatio = aspectRatioOverride ?: defaultAspectRatio
    var interactionTick by remember { mutableIntStateOf(0) }

    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val settingsButtonFocusRequester = remember { FocusRequester() }

    val anyDialogOpen = showPlayerMenuDialog ||
        showVideoQualityDialog ||
        showAudioDialog ||
        showSubtitleDialog ||
        showOnlineSubtitleDialog ||
        showAspectRatioDialog ||
        showNerdStatsDialog

    val isLivePaused = isLive && !playerState.isPlaying && !playerState.isBuffering
    val overlayVisible = (controlsVisible || isLivePaused) && !isInPipMode && !isMiniPlayerMode

    LaunchedEffect(request) {
        viewModel.startPlayback(request)
    }

    // Auto-hide controls after 5s of inactivity when playing and no dialog is open
    LaunchedEffect(controlsVisible, playerState.isPlaying, anyDialogOpen, isMiniPlayerMode, interactionTick) {
        if (controlsVisible && playerState.isPlaying && !anyDialogOpen && !isMiniPlayerMode) {
            delay(5_000L)
            controlsVisible = false
        }
    }

    // Auto-hide lightweight zapping banner without stealing D-pad focus from root
    LaunchedEffect(zapBannerVisible, zapBannerTick, isMiniPlayerMode, overlayVisible) {
        if (zapBannerVisible && !isMiniPlayerMode && !overlayVisible) {
            delay(3_500L)
            zapBannerVisible = false
        } else if (isMiniPlayerMode || overlayVisible) {
            zapBannerVisible = false
        }
    }

    // Move focus to Play/Pause when overlay appears, and back to root when hidden
    LaunchedEffect(overlayVisible, isMiniPlayerMode) {
        if (isMiniPlayerMode) return@LaunchedEffect
        if (overlayVisible) {
            delay(60L)
            runCatching { playPauseFocusRequester.requestFocus() }
        } else if (!anyDialogOpen) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    // Keep screen awake for the entire duration of PlayerScreen (even when paused)
    DisposableEffect(context) {
        val activity = context.findActivity()
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            viewModel.saveProgressNow()
        }
    }

    val handleBackFromPlayer: () -> Unit = {
        when {
            isMiniPlayerMode -> {
                viewModel.saveProgressNow()
                onBack()
            }
            isLive && liveMiniPlayerOnBack && !isInPipMode -> {
                controlsVisible = false
                isMiniPlayerMode = true
            }
            else -> {
                viewModel.saveProgressNow()
                onBack()
            }
        }
    }

    val handleSystemBack: () -> Unit = {
        when {
            showVideoQualityDialog -> {
                showVideoQualityDialog = false
                showPlayerMenuDialog = true
            }
            showAudioDialog -> {
                showAudioDialog = false
                showPlayerMenuDialog = true
            }
            showOnlineSubtitleDialog -> {
                showOnlineSubtitleDialog = false
                showSubtitleDialog = true
            }
            showSubtitleDialog -> {
                showSubtitleDialog = false
                showPlayerMenuDialog = true
            }
            showPlayerMenuDialog -> {
                showPlayerMenuDialog = false
                runCatching { settingsButtonFocusRequester.requestFocus() }
            }
            showAspectRatioDialog -> {
                showAspectRatioDialog = false
                showPlayerMenuDialog = true
            }
            showNerdStatsDialog -> {
                showNerdStatsDialog = false
                showPlayerMenuDialog = true
            }
            isMiniPlayerMode || (isLive && liveMiniPlayerOnBack && !isInPipMode) -> handleBackFromPlayer()
            controlsVisible && !isLivePaused -> {
                controlsVisible = false
            }
            else -> handleBackFromPlayer()
        }
    }

    BackHandler(onBack = handleSystemBack)

    val offsetMs = epgOffsetMinutes * 60_000L
    val adjustedNowMs = epgClockMs - offsetMs
    val currentLiveProgram = if (isLive) {
        activeChannelEpg.firstOrNull { it.startTimeMs <= adjustedNowMs && it.endTimeMs > adjustedNowMs }
            ?: activeChannelEpg.firstOrNull { it.endTimeMs > adjustedNowMs }
    } else {
        null
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                val keyCode = native.keyCode
                // Intercept Esc/Back before Compose focus clearing eats the key and breaks D-pad navigation.
                if (!anyDialogOpen && (keyCode == KeyEvent.KEYCODE_ESCAPE || keyCode == KeyEvent.KEYCODE_BACK)) {
                    if (native.action == KeyEvent.ACTION_DOWN && native.repeatCount == 0) {
                        handleSystemBack()
                    }
                    true
                } else {
                    false
                }
            }
            .onKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN || isMiniPlayerMode) {
                    return@onKeyEvent false
                }
                val keyCode = keyEvent.nativeKeyEvent.keyCode
                if (isLive && !anyDialogOpen && !overlayVisible &&
                    (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN)
                ) {
                    val delta = if (keyCode == KeyEvent.KEYCODE_DPAD_UP) -1 else +1
                    viewModel.zapChannel(delta)
                    zapBannerVisible = true
                    zapBannerTick++
                    return@onKeyEvent true
                }
                if (!overlayVisible) {
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        -> {
                            viewModel.togglePlayPause()
                            controlsVisible = true
                            interactionTick++
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT,
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
                        -> {
                            if (!isLive) {
                                viewModel.seekForward()
                            }
                            controlsVisible = true
                            interactionTick++
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT,
                        KeyEvent.KEYCODE_MEDIA_REWIND,
                        -> {
                            if (!isLive) {
                                viewModel.seekBackward()
                            }
                            controlsVisible = true
                            interactionTick++
                            true
                        }
                        else -> false
                    }
                } else {
                    if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                        viewModel.togglePlayPause()
                        interactionTick++
                        true
                    } else {
                        false
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!isMiniPlayerMode) {
                    controlsVisible = !controlsVisible
                    interactionTick++
                }
            },
    ) {
        val outerPad = 12.dp
        val panelGap = 12.dp
        val leftPanelWidth = ((maxWidth - outerPad * 2 - panelGap) * 0.36f).coerceIn(220.dp, 360.dp)
        val rightColumnWidth = (maxWidth - outerPad * 2 - panelGap - leftPanelWidth).coerceAtLeast(160.dp)
        val previewWidth = (rightColumnWidth * 0.62f).coerceAtLeast(160.dp)
        val previewHeight = (previewWidth * 9f / 16f).coerceAtMost((maxHeight - outerPad * 2) * 0.56f)

        val playerContainerModifier = if (isMiniPlayerMode) {
            Modifier
                .padding(start = leftPanelWidth + outerPad + panelGap, top = outerPad)
                .width(previewWidth)
                .height(previewHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
        } else {
            Modifier.fillMaxSize()
        }

        val playerViewModifier = if (isMiniPlayerMode) {
            Modifier.fillMaxSize()
        } else {
            val containerRatio = if (maxHeight.value > 0f) maxWidth / maxHeight else 16f / 9f
            when (activeAspectRatio) {
                "4_3" -> Modifier
                    .align(Alignment.Center)
                    .aspectRatio(4f / 3f, matchHeightConstraintsFirst = containerRatio > (4f / 3f))
                "16_9" -> Modifier
                    .align(Alignment.Center)
                    .aspectRatio(16f / 9f, matchHeightConstraintsFirst = containerRatio > (16f / 9f))
                else -> Modifier.fillMaxSize()
            }
        }

        // PlayerView stays mounted at the same tree slot so switching to/from mini-player is seamless.
        Box(modifier = playerContainerModifier) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        keepScreenOn = true
                        player = viewModel.getExoPlayer()
                    }
                },
                update = { view ->
                    view.resizeMode = if (isMiniPlayerMode) {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    } else {
                        when (activeAspectRatio) {
                            "fill" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            "16_9", "4_3" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    }
                },
                modifier = playerViewModifier.align(Alignment.Center),
            )

            if (playerState.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (isMiniPlayerMode && isLive) {
            LiveMiniPlayerOverlay(
                activeRequest = activeRequest,
                categories = liveCategories,
                selectedCategoryId = selectedLiveCategoryId,
                channels = liveChannels,
                currentEpgByChannel = currentEpgByChannel,
                activeChannelEpg = activeChannelEpg,
                epgOffsetMinutes = epgOffsetMinutes,
                clockNowMs = epgClockMs,
                leftPanelWidth = leftPanelWidth,
                outerPadding = outerPad,
                panelGap = panelGap,
                previewWidth = previewWidth,
                previewHeight = previewHeight,
                onStepCategory = viewModel::stepLiveCategory,
                onChannelClick = { ch ->
                    if (ch.id == activeRequest.contentId) {
                        isMiniPlayerMode = false
                        controlsVisible = false
                    } else {
                        viewModel.switchChannel(ch)
                    }
                },
                onReturnFullscreen = {
                    isMiniPlayerMode = false
                    controlsVisible = false
                },
            )
        }

        playerState.errorMessage?.let { error ->
            var errorBtnFocused by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                    .padding(LocalSpacing.current.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = stringResource(R.string.player_error_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(text = error, style = MaterialTheme.typography.bodyMedium, color = Color.LightGray)
                TextButton(
                    onClick = onBack,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .onFocusChanged { errorBtnFocused = it.isFocused }
                        .then(
                            if (errorBtnFocused) {
                                Modifier.border(2.dp, IptvFocusBorder, RoundedCornerShape(8.dp))
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Text(stringResource(R.string.player_go_back))
                }
            }
        }

        // Lightweight non-focus-stealing zapping HUD shown on D-pad Up/Down channel change
        AnimatedVisibility(
            visible = zapBannerVisible && isLive && !overlayVisible && !isMiniPlayerMode && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(LocalSpacing.current.md),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, IptvOutline.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = activeRequest.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val epgLine = if (currentLiveProgram != null) {
                            "${TimestampUtils.formatLocalTimeHm(currentLiveProgram.startTimeMs + offsetMs)} - ${TimestampUtils.formatLocalTimeHm(currentLiveProgram.endTimeMs + offsetMs)} • ${currentLiveProgram.title}"
                        } else {
                            stringResource(R.string.player_mini_epg_empty)
                        }
                        Text(
                            text = epgLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = IptvOnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (liveChannels.size > 1) {
                    LiveZappingArrows(
                        onPrev = {
                            viewModel.zapChannel(-1)
                            zapBannerTick++
                        },
                        onNext = {
                            viewModel.zapChannel(+1)
                            zapBannerTick++
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = overlayVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(LocalSpacing.current.md)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                            interactionTick++
                        }
                        false
                    },
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayerIconButton(
                            onClick = handleBackFromPlayer,
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(text = activeRequest.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            val subtitleLine = if (isLive && currentLiveProgram != null) {
                                "${TimestampUtils.formatLocalTimeHm(currentLiveProgram.startTimeMs + offsetMs)} - ${TimestampUtils.formatLocalTimeHm(currentLiveProgram.endTimeMs + offsetMs)} • ${currentLiveProgram.title}"
                            } else {
                                activeRequest.subtitle?.takeIf { it.isNotBlank() }
                            }
                            subtitleLine?.let {
                                Text(text = it, style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PlayerIconButton(
                            onClick = viewModel::requestPictureInPicture,
                            icon = Icons.Default.PictureInPictureAlt,
                            contentDescription = stringResource(R.string.player_pip_cd),
                        )
                        PlayerIconButton(
                            onClick = { showPlayerMenuDialog = true },
                            icon = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.player_settings_cd),
                            modifier = Modifier.focusRequester(settingsButtonFocusRequester),
                        )
                    }
                }

                // Center Playback Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.xl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isLive) {
                        PlayerIconButton(
                            onClick = viewModel::seekBackward,
                            icon = Icons.Default.FastRewind,
                            contentDescription = "-${seekStepSeconds}s",
                        )
                    }
                    PlayerIconButton(
                        onClick = viewModel::togglePlayPause,
                        icon = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playerState.isPlaying) stringResource(R.string.action_pause) else stringResource(R.string.action_play),
                        modifier = Modifier.focusRequester(playPauseFocusRequester),
                    )
                    if (!isLive) {
                        PlayerIconButton(
                            onClick = viewModel::seekForward,
                            icon = Icons.Default.FastForward,
                            contentDescription = "+${seekStepSeconds}s",
                        )
                    }
                }

                // Right-side clickable channel zapping arrows for Live TV (touch & TV hint)
                if (isLive && liveChannels.size > 1) {
                    LiveZappingArrows(
                        onPrev = {
                            viewModel.zapChannel(-1)
                            interactionTick++
                        },
                        onNext = {
                            viewModel.zapChannel(+1)
                            interactionTick++
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp),
                    )
                }

                // Bottom Bar: "Torna Live" when Live TV is paused, or Seekbar for VOD / Series
                if (isLive && !playerState.isPlaying && !playerState.isBuffering) {
                    var liveBtnFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = viewModel::returnToLive,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE83A5F),
                            contentColor = Color.White,
                        ),
                        border = if (liveBtnFocused) BorderStroke(2.5.dp, IptvFocusBorder) else null,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .scale(if (liveBtnFocused) 1.06f else 1f)
                            .onFocusChanged { liveBtnFocused = it.isFocused },
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.player_return_live))
                    }
                } else if (!isLive) {
                    PlayerSeekBar(
                        viewModel = viewModel,
                        onInteraction = { interactionTick++ },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }

    if (showPlayerMenuDialog) {
        PlayerSettingsMenuDialog(
            showVideoQuality = playerState.videoTracks.size > 1,
            videoQualityLabel = if (playerState.isVideoQualityAuto) {
                val active = playerState.videoTracks.firstOrNull { it.isSelected }?.label
                if (active != null) "${stringResource(R.string.player_video_quality_auto)} ($active)"
                else stringResource(R.string.player_video_quality_auto)
            } else {
                playerState.videoTracks.firstOrNull { it.isSelected }?.label
                    ?: stringResource(R.string.player_video_quality_auto)
            },
            audioLabel = playerState.audioTracks.firstOrNull { it.isSelected }?.label
                ?: stringResource(R.string.player_audio_track_default),
            subtitleLabel = if (playerState.subtitlesDisabled) {
                stringResource(R.string.player_subtitles_off)
            } else {
                playerState.subtitleTracks.firstOrNull { it.isSelected }?.label
                    ?: stringResource(R.string.player_subtitles_off)
            },
            aspectRatioLabel = when (activeAspectRatio) {
                "fill" -> stringResource(R.string.settings_aspect_fill)
                "16_9" -> stringResource(R.string.settings_aspect_16_9)
                "4_3" -> stringResource(R.string.settings_aspect_4_3)
                else -> stringResource(R.string.settings_aspect_fit)
            },
            onOpenVideoQuality = {
                showPlayerMenuDialog = false
                showVideoQualityDialog = true
            },
            onOpenAudio = {
                showPlayerMenuDialog = false
                showAudioDialog = true
            },
            onOpenSubtitles = {
                showPlayerMenuDialog = false
                showSubtitleDialog = true
            },
            onOpenAspectRatio = {
                showPlayerMenuDialog = false
                showAspectRatioDialog = true
            },
            onOpenNerdStats = {
                showPlayerMenuDialog = false
                showNerdStatsDialog = true
            },
            onDismiss = {
                showPlayerMenuDialog = false
                runCatching { settingsButtonFocusRequester.requestFocus() }
            },
        )
    }

    if (showVideoQualityDialog) {
        VideoQualitySelectionDialog(
            isAuto = playerState.isVideoQualityAuto,
            videoTracks = playerState.videoTracks,
            onSelectTrack = { track ->
                viewModel.selectVideoTrack(track)
                showVideoQualityDialog = false
                runCatching { settingsButtonFocusRequester.requestFocus() }
            },
            onDismiss = {
                showVideoQualityDialog = false
                showPlayerMenuDialog = true
            },
        )
    }

    if (showAudioDialog) {
        AudioSettingsDialog(
            audioBoostDb = playerState.audioBoostDb,
            audioTracks = playerState.audioTracks,
            onSelectBoost = viewModel::setAudioBoostDb,
            onSelectTrack = { track ->
                viewModel.selectAudioTrack(track)
                showAudioDialog = false
                runCatching { settingsButtonFocusRequester.requestFocus() }
            },
            onDismiss = {
                showAudioDialog = false
                showPlayerMenuDialog = true
            },
        )
    }

    if (showSubtitleDialog) {
        SubtitleSelectionDialog(
            subtitlesDisabled = playerState.subtitlesDisabled,
            subtitleTracks = playerState.subtitleTracks,
            canSearchOnline = request.contentType != MediaType.LIVE,
            onSearchOnline = {
                showSubtitleDialog = false
                viewModel.openOnlineSubtitleSearch(request)
                showOnlineSubtitleDialog = true
            },
            onSelectTrack = { track ->
                viewModel.selectSubtitleTrack(track)
                showSubtitleDialog = false
                runCatching { settingsButtonFocusRequester.requestFocus() }
            },
            onDismiss = {
                showSubtitleDialog = false
                showPlayerMenuDialog = true
            },
        )
    }

    if (showOnlineSubtitleDialog) {
        OnlineSubtitleSearchDialog(
            state = onlineSubtitleState,
            isSeries = request.contentType == MediaType.SERIES,
            onQueryChange = viewModel::updateOnlineSubtitleQuery,
            onSeasonChange = viewModel::updateOnlineSubtitleSeason,
            onEpisodeChange = viewModel::updateOnlineSubtitleEpisode,
            onFilterLanguage = viewModel::setOnlineSubtitleLanguageFilter,
            onSearch = { viewModel.searchOnlineSubtitles(request.contentType) },
            onSelectCandidate = { candidate ->
                viewModel.downloadAndAttachOnlineSubtitle(candidate) {
                    showOnlineSubtitleDialog = false
                    showSubtitleDialog = false
                    runCatching { settingsButtonFocusRequester.requestFocus() }
                }
            },
            onDismiss = {
                showOnlineSubtitleDialog = false
                showSubtitleDialog = true
            },
        )
    }

    if (showAspectRatioDialog) {
        AspectRatioSelectionDialog(
            selected = activeAspectRatio,
            defaultAspectRatio = defaultAspectRatio,
            onSelect = { ratio ->
                aspectRatioOverride = ratio
                showAspectRatioDialog = false
                runCatching { settingsButtonFocusRequester.requestFocus() }
            },
            onDismiss = {
                showAspectRatioDialog = false
                showPlayerMenuDialog = true
            },
        )
    }

    if (showNerdStatsDialog) {
        val nerdStats by viewModel.nerdStats.collectAsStateWithLifecycle()
        NerdStatsDialog(
            stats = nerdStats,
            onDismiss = {
                showNerdStatsDialog = false
                showPlayerMenuDialog = true
            },
        )
    }
}

@Composable
private fun PlayerSeekBar(
    viewModel: PlayerViewModel,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress by viewModel.playbackProgress.collectAsStateWithLifecycle()
    if (progress.durationMs <= 0L) return

    var sliderFocused by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableStateOf<Float?>(null) }
    val displayPosFloat = (scrubPositionMs ?: progress.currentPositionMs.toFloat())
        .coerceIn(0f, progress.durationMs.toFloat().coerceAtLeast(1f))

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .then(
                    if (sliderFocused) {
                        Modifier
                            .background(IptvFocusGlow.copy(alpha = 0.18f))
                            .border(2.dp, IptvFocusBorder, RoundedCornerShape(8.dp))
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 8.dp)
                .onFocusChanged { sliderFocused = it.hasFocus }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                viewModel.seekBackward()
                                onInteraction()
                                true
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                viewModel.seekForward()
                                onInteraction()
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                },
        ) {
            Slider(
                value = displayPosFloat,
                onValueChange = {
                    scrubPositionMs = it
                    onInteraction()
                },
                onValueChangeFinished = {
                    scrubPositionMs?.let { target ->
                        viewModel.seekTo(target.toLong())
                    }
                    scrubPositionMs = null
                },
                valueRange = 0f..progress.durationMs.toFloat().coerceAtLeast(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = TimestampUtils.formatDuration(displayPosFloat.toLong()),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
            )
            Text(
                text = TimestampUtils.formatDuration(progress.durationMs),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun LiveZappingArrows(
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            PlayerIconButton(
                onClick = onPrev,
                icon = Icons.Default.KeyboardArrowUp,
                contentDescription = stringResource(R.string.player_channel_prev_cd),
                tint = IptvPrimary,
            )
            PlayerIconButton(
                onClick = onNext,
                icon = Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.player_channel_next_cd),
                tint = IptvPrimary,
            )
        }
    }
}

@Composable
private fun PlayerIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    var focused by remember { mutableStateOf(false) }
    IconButton(
        onClick = onClick,
        modifier = modifier
            .scale(if (focused) 1.15f else 1f)
            .clip(CircleShape)
            .then(
                if (focused) {
                    Modifier
                        .background(IptvFocusGlow.copy(alpha = 0.30f), CircleShape)
                        .border(2.dp, IptvFocusBorder, CircleShape)
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focused = it.isFocused },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
