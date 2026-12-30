package com.iptvmaster.app.ui.home

import android.content.res.Configuration
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvmaster.app.BuildConfig
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.LocalAppLocale
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.ui.components.EmptyState
import com.iptvmaster.app.ui.theme.LocalSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val BgTop = Color(0xFF0A0E1F)
private val BgBottom = Color(0xFF10162E)
private val LiveGradient = listOf(Color(0xFF1ED99A), Color(0xFF3E55E6))
private val MoviesGradient = listOf(Color(0xFFE83A5F), Color(0xFFF68A35))
private val SeriesGradient = listOf(Color(0xFF9C47DF), Color(0xFF478EE8))
private val CardFooterBg = Color(0x4D000000)

@Composable
fun HomeScreen(
    onOpenLiveTv: () -> Unit,
    onOpenVod: () -> Unit,
    onOpenSeries: () -> Unit,
    onOpenEpg: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenVodDetail: (Long) -> Unit = {},
    onOpenSeriesDetail: (Long) -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit,
    onSwitchProfile: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val profile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val isTv = LocalIsTv.current
    val isTablet = LocalIsTablet.current
    val appLocale = LocalAppLocale.current
    val config = LocalConfiguration.current
    val isWide = isTv || config.screenWidthDp >= 500 || config.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (profile == null) {
        EmptyState(
            title = stringResource(R.string.home_no_profile_title),
            subtitle = stringResource(R.string.home_no_profile_subtitle),
            actionLabel = stringResource(R.string.home_go_to_login),
            onAction = onSwitchProfile,
        )
        return
    }

    val currentProfile = profile!!
    val liveUpdatedLabel = formatLastUpdated(
        if (currentProfile.lastLiveSyncAtMs > 0L) currentProfile.lastLiveSyncAtMs else currentProfile.lastSyncAtMs,
        appLocale,
    )
    val vodUpdatedLabel = formatLastUpdated(
        if (currentProfile.lastVodSyncAtMs > 0L) currentProfile.lastVodSyncAtMs else currentProfile.lastSyncAtMs,
        appLocale,
    )
    val seriesUpdatedLabel = formatLastUpdated(
        if (currentProfile.lastSeriesSyncAtMs > 0L) currentProfile.lastSeriesSyncAtMs else currentProfile.lastSyncAtMs,
        appLocale,
    )
    val expirationLabel = formatExpiration(currentProfile.expDateEpochSec, appLocale)
    val clockLabel = remember(appLocale) {
        SimpleDateFormat("HH:mm  •  dd MMM yyyy", appLocale).format(Date())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
            .then(if (!isWide) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = LocalSpacing.current.lg, vertical = LocalSpacing.current.md),
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.md),
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.LiveTv,
                    contentDescription = null,
                    tint = Color(0xFF4B7BEC),
                    modifier = Modifier.size(30.dp),
                )
                Text(
                    text = "IPTVmaster",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                if (isWide) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$clockLabel  •  ${stringResource(R.string.home_long_press_sync_hint)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    onClick = onOpenSearch,
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.home_search),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        if (isWide) {
                            Text(
                                text = stringResource(R.string.home_search),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = viewModel::syncNow,
                    enabled = syncState !is SyncState.InProgress,
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.home_refresh_catalog),
                        tint = Color.White.copy(alpha = if (syncState is SyncState.InProgress) 0.4f else 1f),
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.home_settings), tint = Color.White)
                }
            }
        }

        // Sync error banner only (progress is rendered as liquid fill inside the cards)
        if (syncState is SyncState.Error) {
            val err = syncState as SyncState.Error
            Text(
                text = stringResource(R.string.home_sync_error, err.message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        val activeSync = syncState as? SyncState.InProgress
        val isSyncingLive = activeSync != null && (activeSync.targetType == null || activeSync.targetType == MediaType.LIVE)
        val isSyncingVod = activeSync != null && (activeSync.targetType == null || activeSync.targetType == MediaType.VOD)
        val isSyncingSeries = activeSync != null && (activeSync.targetType == null || activeSync.targetType == MediaType.SERIES)
        val syncProgress = activeSync?.progress ?: 0f

        // Main 3 Hero Cards (LIVE TV, FILM, SERIE TV)
        var lastOpenedSection by rememberSaveable { mutableStateOf("live") }
        val liveRequester = remember { FocusRequester() }
        val moviesRequester = remember { FocusRequester() }
        val seriesRequester = remember { FocusRequester() }

        LaunchedEffect(Unit) {
            val target = when (lastOpenedSection) {
                "movies" -> moviesRequester
                "series" -> seriesRequester
                else -> liveRequester
            }
            runCatching { target.requestFocus() }
        }

        if (isWide) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = if (isTablet) 1180.dp else 980.dp)
                        .fillMaxWidth()
                        .heightIn(max = if (isTablet) 330.dp else 250.dp)
                        .fillMaxHeight(if (isTablet) 0.75f else 0.85f),
                    horizontalArrangement = Arrangement.spacedBy(
                        if (isTablet) 24.dp else if (config.screenWidthDp >= 900) 20.dp else 14.dp,
                    ),
                ) {
                    DashboardHeroCard(
                        title = stringResource(R.string.home_section_live),
                        icon = Icons.Default.LiveTv,
                        gradientColors = LiveGradient,
                        lastUpdatedLabel = liveUpdatedLabel,
                        isSyncing = isSyncingLive,
                        syncProgress = syncProgress,
                        onClick = {
                            lastOpenedSection = "live"
                            onOpenLiveTv()
                        },
                        onLongPress2s = { viewModel.syncSection(MediaType.LIVE) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .focusRequester(liveRequester),
                    )
                    DashboardHeroCard(
                        title = stringResource(R.string.home_section_movies),
                        icon = Icons.Default.PlayCircleOutline,
                        gradientColors = MoviesGradient,
                        lastUpdatedLabel = vodUpdatedLabel,
                        isSyncing = isSyncingVod,
                        syncProgress = syncProgress,
                        onClick = {
                            lastOpenedSection = "movies"
                            onOpenVod()
                        },
                        onLongPress2s = { viewModel.syncSection(MediaType.VOD) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .focusRequester(moviesRequester),
                    )
                    DashboardHeroCard(
                        title = stringResource(R.string.home_section_series),
                        icon = Icons.Default.Movie,
                        gradientColors = SeriesGradient,
                        lastUpdatedLabel = seriesUpdatedLabel,
                        isSyncing = isSyncingSeries,
                        syncProgress = syncProgress,
                        onClick = {
                            lastOpenedSection = "series"
                            onOpenSeries()
                        },
                        onLongPress2s = { viewModel.syncSection(MediaType.SERIES) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .focusRequester(seriesRequester),
                    )
                }
            }
        } else {
            DashboardHeroCard(
                title = stringResource(R.string.home_section_live),
                icon = Icons.Default.LiveTv,
                gradientColors = LiveGradient,
                lastUpdatedLabel = liveUpdatedLabel,
                isSyncing = isSyncingLive,
                syncProgress = syncProgress,
                onClick = {
                    lastOpenedSection = "live"
                    onOpenLiveTv()
                },
                onLongPress2s = { viewModel.syncSection(MediaType.LIVE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .focusRequester(liveRequester),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DashboardHeroCard(
                    title = stringResource(R.string.home_section_movies),
                    icon = Icons.Default.PlayCircleOutline,
                    gradientColors = MoviesGradient,
                    lastUpdatedLabel = vodUpdatedLabel,
                    isSyncing = isSyncingVod,
                    syncProgress = syncProgress,
                    onClick = {
                        lastOpenedSection = "movies"
                        onOpenVod()
                    },
                    onLongPress2s = { viewModel.syncSection(MediaType.VOD) },
                    modifier = Modifier
                        .weight(1f)
                        .height(175.dp)
                        .focusRequester(moviesRequester),
                )
                DashboardHeroCard(
                    title = stringResource(R.string.home_section_series),
                    icon = Icons.Default.Movie,
                    gradientColors = SeriesGradient,
                    lastUpdatedLabel = seriesUpdatedLabel,
                    isSyncing = isSyncingSeries,
                    syncProgress = syncProgress,
                    onClick = {
                        lastOpenedSection = "series"
                        onOpenSeries()
                    },
                    onLongPress2s = { viewModel.syncSection(MediaType.SERIES) },
                    modifier = Modifier
                        .weight(1f)
                        .height(175.dp)
                        .focusRequester(seriesRequester),
                )
            }
            LongPressSyncHint(modifier = Modifier.align(Alignment.CenterHorizontally))
        }

        // Bottom account/status footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_expiration_label, expirationLabel),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
            )
            Text(
                text = "IPTVmaster • v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
            )
            Text(
                text = stringResource(R.string.home_profile_label, currentProfile.name),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun LongPressSyncHint(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.50f),
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.home_long_press_sync_hint),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DashboardHeroCard(
    title: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    lastUpdatedLabel: String,
    isSyncing: Boolean,
    syncProgress: Float,
    onClick: () -> Unit,
    onLongPress2s: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTablet = LocalIsTablet.current
    val currentIsSyncing by rememberUpdatedState(isSyncing)
    var isFocused by remember { mutableStateOf(false) }
    var isHolding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var holdJob by remember { mutableStateOf<Job?>(null) }
    var longPressTriggered by remember { mutableStateOf(false) }
    val holdProgress = remember { Animatable(0f) }

    val scale by animateFloatAsState(
        targetValue = if (isHolding) 0.96f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "heroPressScale",
    )

    val animatedProgress by animateFloatAsState(
        targetValue = if (isSyncing) syncProgress.coerceIn(0.06f, 1f) else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "heroLiquidFill",
    )

    val wavePhase = if (isSyncing) {
        val infiniteTransition = rememberInfiniteTransition(label = "heroWave")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "heroWavePhase",
        ).value
    } else {
        0f
    }

    LaunchedEffect(isSyncing) {
        if (isSyncing) {
            holdJob?.cancel()
            holdJob = null
            isHolding = false
            holdProgress.snapTo(0f)
        }
    }

    fun startHoldTimer() {
        if (currentIsSyncing) return
        longPressTriggered = false
        isHolding = true
        holdJob?.cancel()
        holdJob = scope.launch {
            holdProgress.snapTo(0f)
            holdProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2_000, easing = LinearEasing),
            )
            longPressTriggered = true
            isHolding = false
            holdProgress.snapTo(0f)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongPress2s()
        }
    }

    fun finishHold(triggerClick: Boolean) {
        holdJob?.cancel()
        holdJob = null
        scope.launch { holdProgress.snapTo(0f) }
        val consumed = longPressTriggered
        longPressTriggered = false
        isHolding = false
        if (triggerClick && !consumed && !currentIsSyncing) {
            onClick()
        }
    }

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                val isSelect = native.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    native.keyCode == KeyEvent.KEYCODE_ENTER ||
                    native.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                if (!isSelect) return@onPreviewKeyEvent false

                when (native.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (native.repeatCount == 0) {
                            startHoldTimer()
                        }
                        true
                    }
                    KeyEvent.ACTION_UP -> {
                        finishHold(triggerClick = true)
                        true
                    }
                    else -> false
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    startHoldTimer()
                    val up = waitForUpOrCancellation()
                    finishHold(triggerClick = up != null)
                }
            },
        shape = RoundedCornerShape(14.dp),
        border = if (isFocused && holdProgress.value <= 0f) BorderStroke(3.dp, Color.White) else if (isFocused) BorderStroke(2.dp, Color.White.copy(alpha = 0.28f)) else null,
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(gradientColors)),
        ) {
            if (isSyncing) {
                // Darken base card and fill back up with an animated wave using the card's own gradient.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.64f)),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val baseY = h * (1f - animatedProgress)
                    val amplitude = (6.dp.toPx()).coerceAtMost(h * 0.08f)
                    val backWave = Path().apply {
                        moveTo(0f, h)
                        val steps = 40
                        for (i in 0..steps) {
                            val x = w * (i.toFloat() / steps)
                            val y = baseY + sin((x / w) * 2f * PI.toFloat() + wavePhase + (PI / 2).toFloat()) * (amplitude * 0.7f)
                            lineTo(x, y)
                        }
                        lineTo(w, h)
                        close()
                    }
                    drawPath(
                        path = backWave,
                        brush = Brush.linearGradient(gradientColors),
                        alpha = 0.42f,
                    )

                    val frontWave = Path().apply {
                        moveTo(0f, h)
                        val crest = Path()
                        val steps = 40
                        for (i in 0..steps) {
                            val x = w * (i.toFloat() / steps)
                            val y = baseY + sin((x / w) * 2f * PI.toFloat() + wavePhase) * amplitude
                            if (i == 0) {
                                lineTo(x, y)
                                crest.moveTo(x, y)
                            } else {
                                lineTo(x, y)
                                crest.lineTo(x, y)
                            }
                        }
                        lineTo(w, h)
                        close()
                        drawPath(
                            path = this,
                            brush = Brush.linearGradient(gradientColors),
                        )
                        drawPath(
                            path = crest,
                            color = Color.White.copy(alpha = 0.28f),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    frontWave.reset()
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(if (isTablet) 64.dp else 54.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                if (isSyncing) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${(syncProgress * 100).toInt().coerceIn(0, 100)}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.92f),
                    )
                }
            }

            // Per-section last updated pill anchored at the bottom of the card.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp, start = 8.dp, end = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = if (isSyncing) 0.48f else 0.28f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (isSyncing) stringResource(R.string.home_updating_status) else lastUpdatedLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSyncing) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isSyncing) Color(0xFF1ED99A) else Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 2s hold-to-sync perimeter progress border.
            if (holdProgress.value > 0f) {
                val pathMeasure = remember { PathMeasure() }
                val fullPath = remember { Path() }
                val segmentPath = remember { Path() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 4.dp.toPx()
                    val inset = strokePx / 2f
                    val radius = (14.dp.toPx() - inset).coerceAtLeast(0f)
                    fullPath.reset()
                    fullPath.addRoundRect(
                        RoundRect(
                            rect = Rect(inset, inset, size.width - inset, size.height - inset),
                            cornerRadius = CornerRadius(radius, radius),
                        ),
                    )
                    drawPath(
                        path = fullPath,
                        color = Color.White.copy(alpha = 0.22f),
                        style = Stroke(width = strokePx),
                    )
                    pathMeasure.setPath(fullPath, forceClosed = true)
                    segmentPath.reset()
                    pathMeasure.getSegment(
                        startDistance = 0f,
                        stopDistance = pathMeasure.length * holdProgress.value.coerceIn(0f, 1f),
                        destination = segmentPath,
                        startWithMoveTo = true,
                    )
                    drawPath(
                        path = segmentPath,
                        color = Color.White,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}

@Composable
private fun formatLastUpdated(lastSyncAtMs: Long, locale: Locale): String {
    if (lastSyncAtMs <= 0L) return stringResource(R.string.home_updated_never)
    val diffSec = ((System.currentTimeMillis() - lastSyncAtMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> stringResource(R.string.home_updated_just_now)
        diffSec < 3600L -> stringResource(R.string.home_updated_minutes_ago, diffSec / 60L)
        diffSec < 86400L -> stringResource(R.string.home_updated_hours_ago, diffSec / 3600L)
        else -> SimpleDateFormat("dd/MM", locale).format(Date(lastSyncAtMs))
    }
}

@Composable
private fun formatExpiration(expEpochSec: Long?, locale: Locale): String {
    if (expEpochSec == null || expEpochSec <= 0L) return stringResource(R.string.home_expiration_unlimited)
    return SimpleDateFormat("dd MMM yyyy", locale).format(Date(expEpochSec * 1000L))
}
