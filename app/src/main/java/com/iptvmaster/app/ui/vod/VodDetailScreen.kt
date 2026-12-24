package com.iptvmaster.app.ui.vod

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.LocalAppLocale
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.domain.model.CastMember
import com.iptvmaster.app.domain.model.MediaType
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.model.TmdbMovieEnrichment
import com.iptvmaster.app.domain.model.VodItem
import com.iptvmaster.app.ui.components.EmptyState
import com.iptvmaster.app.ui.components.LoadingState
import com.iptvmaster.app.ui.theme.IptvBackground
import com.iptvmaster.app.ui.theme.IptvFocusBorder
import com.iptvmaster.app.ui.theme.IptvOnBackground
import com.iptvmaster.app.ui.theme.IptvOnPrimary
import com.iptvmaster.app.ui.theme.IptvOnSurface
import com.iptvmaster.app.ui.theme.IptvOnSurfaceVariant
import com.iptvmaster.app.ui.theme.IptvOutline
import com.iptvmaster.app.ui.theme.IptvPrimary
import com.iptvmaster.app.ui.theme.IptvSurface
import com.iptvmaster.app.ui.theme.IptvSurfaceElevated
import com.iptvmaster.app.ui.theme.IptvSurfaceVariant
import com.iptvmaster.app.ui.theme.IptvTertiary
import com.iptvmaster.app.ui.theme.LocalSpacing
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VodDetailScreen(
    vodId: Long,
    onBack: () -> Unit,
    onPlay: (PlaybackRequest) -> Unit,
    viewModel: VodViewModel = hiltViewModel(),
) {
    val item by viewModel.detailItem.collectAsStateWithLifecycle()
    val tmdb by viewModel.detailTmdb.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoadingDetail.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isDetailFavorite.collectAsStateWithLifecycle()
    val appLocale = LocalAppLocale.current
    val isTv = LocalIsTv.current
    val isTablet = LocalIsTablet.current
    val config = LocalConfiguration.current
    val isWide = isTv || config.screenWidthDp >= 600 || config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHeightWide = isWide && config.screenHeightDp <= 580
    val scope = rememberCoroutineScope()
    val playFocusRequester = remember { FocusRequester() }
    var showTrailerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(vodId, appLocale) {
        viewModel.loadDetail(vodId, appLocale)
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

    val merged = remember(vod, tmdb) { mergeVodWithTmdb(vod, tmdb) }

    LaunchedEffect(vod.id) {
        delay(60L)
        runCatching { playFocusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IptvBackground),
    ) {
        // Full-bleed dark backdrop with multi-stop scrim matching IPTVmaster's dark palette.
        if (!merged.backdropUrl.isNullOrBlank()) {
            AsyncImage(
                model = merged.backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.34f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isWide) 420.dp else 300.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to IptvBackground.copy(alpha = 0.35f),
                            0.42f to IptvBackground.copy(alpha = 0.88f),
                            0.65f to IptvBackground,
                            1.0f to IptvBackground,
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to IptvBackground.copy(alpha = 0.85f),
                            0.55f to IptvBackground.copy(alpha = 0.45f),
                            1.0f to IptvBackground.copy(alpha = 0.72f),
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isTv) Modifier.safeDrawingPadding() else Modifier)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1200.dp)
                    .padding(
                        horizontal = if (isWide) 28.dp else LocalSpacing.current.md,
                        vertical = if (isCompactHeightWide) 6.dp else if (isWide) 10.dp else LocalSpacing.current.sm,
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeightWide) 10.dp else if (isWide) 14.dp else 14.dp),
            ) {
            // Plain back button matching the rest of the app.
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(if (isCompactHeightWide) 36.dp else 40.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = IptvOnBackground,
                    )
                }
            }

            // Hero section: Poster + Metadata + Actions + Plot + Director.
            val onPlayClick = {
                scope.launch {
                    val resumeMs = viewModel.getResumePositionMs(vod)
                    onPlay(
                        PlaybackRequest(
                            profileId = vod.profileId,
                            contentType = MediaType.VOD,
                            contentId = vod.id,
                            title = vod.name,
                            artworkUrl = merged.posterUrl,
                            streamUrl = vod.streamUrl,
                            resumePositionMs = resumeMs,
                        ),
                    )
                }
                Unit
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    PosterArtwork(
                        posterUrl = merged.posterUrl,
                        title = vod.name,
                        modifier = Modifier
                            .width(
                                when {
                                    isCompactHeightWide -> 148.dp
                                    isTablet -> 200.dp
                                    else -> 176.dp
                                },
                            )
                            .aspectRatio(2f / 3f),
                    )
                    MovieInfoColumn(
                        title = vod.name,
                        merged = merged,
                        isFavorite = isFavorite,
                        compactPlot = isCompactHeightWide,
                        playFocusRequester = playFocusRequester,
                        onPlay = onPlayClick,
                        onOpenTrailer = { showTrailerDialog = true },
                        onToggleFavorite = { viewModel.toggleFavorite(vod) },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        PosterArtwork(
                            posterUrl = merged.posterUrl,
                            title = vod.name,
                            modifier = Modifier
                                .width(120.dp)
                                .aspectRatio(2f / 3f),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = vod.name,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = IptvOnBackground,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            MetadataPillsRow(merged = merged)
                        }
                    }
                    ActionButtonsRow(
                        hasTrailer = merged.trailerYoutubeKey != null,
                        isFavorite = isFavorite,
                        playFocusRequester = playFocusRequester,
                        onPlay = onPlayClick,
                        onOpenTrailer = { showTrailerDialog = true },
                        onToggleFavorite = { viewModel.toggleFavorite(vod) },
                    )
                    PlotAndDirectorBlock(merged = merged)
                }
            }

            // Cast section (TMDB portrait cards or provider text fallback).
            if (merged.castMembers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.vod_detail_cast),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = IptvOnBackground,
                        )
                        Text(
                            text = stringResource(R.string.vod_detail_cast_count, merged.castMembers.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = IptvOnSurfaceVariant,
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(
                            horizontal = 6.dp,
                            vertical = if (isCompactHeightWide) 8.dp else 12.dp,
                        ),
                    ) {
                        items(
                            items = merged.castMembers,
                            key = { "${it.id}_${it.name}" },
                        ) { actor ->
                            CastMemberCard(
                                actor = actor,
                                cardWidthDp = when {
                                    isCompactHeightWide -> 104
                                    isTablet -> 136
                                    else -> 122
                                },
                            )
                        }
                    }
                }
            } else if (!merged.fallbackCastText.isNullOrBlank()) {
                Column(
                    modifier = Modifier.widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vod_detail_cast),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = IptvOnBackground,
                    )
                    Text(
                        text = merged.fallbackCastText,
                        style = MaterialTheme.typography.bodySmall,
                        color = IptvOnSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactHeightWide) 8.dp else 16.dp))
            }
        }
    }

    val trailerKey = merged.trailerYoutubeKey
    if (showTrailerDialog && trailerKey != null) {
        TrailerPlayerDialog(
            movieTitle = vod.name,
            youtubeKey = trailerKey,
            onDismiss = { showTrailerDialog = false },
        )
    }
}

@Composable
private fun PosterArtwork(
    posterUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = IptvSurface,
        border = BorderStroke(1.dp, IptvOutline.copy(alpha = 0.55f)),
        shadowElevation = 10.dp,
    ) {
        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = posterUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = IptvOnSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(44.dp),
                )
            }
        }
    }
}

@Composable
private fun MovieInfoColumn(
    title: String,
    merged: MergedVodDetail,
    isFavorite: Boolean,
    compactPlot: Boolean,
    playFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onOpenTrailer: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (compactPlot) 8.dp else 12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
            ),
            color = IptvOnBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        MetadataPillsRow(merged = merged)

        ActionButtonsRow(
            hasTrailer = merged.trailerYoutubeKey != null,
            isFavorite = isFavorite,
            playFocusRequester = playFocusRequester,
            onPlay = onPlay,
            onOpenTrailer = onOpenTrailer,
            onToggleFavorite = onToggleFavorite,
        )

        PlotAndDirectorBlock(merged = merged, maxPlotLines = if (compactPlot) 4 else Int.MAX_VALUE)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetadataPillsRow(merged: MergedVodDetail) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        merged.ratingLabel?.let { rating ->
            MetaPill(
                text = rating,
                icon = Icons.Default.Star,
                iconTint = IptvTertiary,
            )
        }
        merged.releaseYear?.let { year ->
            MetaPill(
                text = year,
                icon = Icons.Default.CalendarToday,
                iconTint = IptvOnSurfaceVariant,
            )
        }
        merged.durationLabel?.let { dur ->
            MetaPill(
                text = dur,
                icon = Icons.Default.Schedule,
                iconTint = IptvOnSurfaceVariant,
            )
        }
        merged.genres.forEach { genre ->
            MetaPill(text = genre)
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    icon: ImageVector? = null,
    iconTint: Color = IptvOnSurfaceVariant,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(IptvSurfaceVariant.copy(alpha = 0.85f))
            .border(1.dp, IptvOutline.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = IptvOnSurface,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionButtonsRow(
    hasTrailer: Boolean,
    isFavorite: Boolean,
    playFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onOpenTrailer: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        var playFocused by remember { mutableStateOf(false) }
        Button(
            onClick = onPlay,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = IptvPrimary,
                contentColor = IptvOnPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp),
            modifier = Modifier
                .focusRequester(playFocusRequester)
                .onFocusChanged { playFocused = it.isFocused }
                .then(
                    if (playFocused) Modifier.border(2.5.dp, IptvFocusBorder, RoundedCornerShape(10.dp))
                    else Modifier,
                ),
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_play),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
        }

        if (hasTrailer) {
            var trailerFocused by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (trailerFocused) IptvSurfaceElevated else IptvSurfaceVariant,
                border = BorderStroke(
                    width = if (trailerFocused) 2.5.dp else 1.dp,
                    color = if (trailerFocused) IptvFocusBorder else IptvOutline.copy(alpha = 0.6f),
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .onFocusChanged { trailerFocused = it.isFocused }
                    .clickable(role = Role.Button, onClick = onOpenTrailer),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = IptvOnSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.vod_detail_trailer),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = IptvOnSurface,
                    )
                }
            }
        }

        var favFocused by remember { mutableStateOf(false) }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (favFocused) IptvSurfaceElevated else IptvSurfaceVariant,
            border = BorderStroke(
                width = if (favFocused) 2.5.dp else 1.dp,
                color = if (favFocused) IptvFocusBorder else IptvOutline.copy(alpha = 0.6f),
            ),
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .onFocusChanged { favFocused = it.isFocused }
                .clickable(role = Role.Button, onClick = onToggleFavorite),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) {
                        stringResource(R.string.vod_remove_favorite_cd)
                    } else {
                        stringResource(R.string.vod_add_favorite_cd)
                    },
                    tint = if (isFavorite) Color(0xFFE83A5F) else IptvOnSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PlotAndDirectorBlock(
    merged: MergedVodDetail,
    maxPlotLines: Int = Int.MAX_VALUE,
) {
    var expanded by remember(merged.plot) { mutableStateOf(false) }
    Column(
        modifier = Modifier.widthIn(max = 680.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        merged.plot?.let { plot ->
            Text(
                text = plot,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                color = IptvOnBackground.copy(alpha = 0.86f),
                maxLines = if (expanded) Int.MAX_VALUE else maxPlotLines,
                overflow = TextOverflow.Ellipsis,
                modifier = if (maxPlotLines != Int.MAX_VALUE) {
                    Modifier.clickable { expanded = !expanded }
                } else {
                    Modifier
                },
            )
        }
        merged.director?.let { director ->
            val label = stringResource(R.string.vod_detail_director_label)
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = IptvOnBackground)) {
                        append(label)
                        append(" ")
                    }
                    withStyle(SpanStyle(color = IptvOnSurfaceVariant)) {
                        append(director)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun CastMemberCard(
    actor: CastMember,
    cardWidthDp: Int = 114,
) {
    var focused by remember { mutableStateOf(false) }
    val cardScale by animateFloatAsState(
        targetValue = if (focused) 1.04f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "castCardScale",
    )
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (focused) IptvSurfaceElevated else IptvSurface,
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) IptvFocusBorder else IptvOutline.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .width(cardWidthDp.dp)
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .onFocusChanged { focused = it.isFocused }
            .focusable(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .background(IptvSurfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (!actor.profileUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = actor.profileUrl,
                        contentDescription = actor.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = IptvOnSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = actor.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = IptvOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!actor.character.isNullOrBlank()) {
                    Text(
                        text = actor.character,
                        style = MaterialTheme.typography.bodySmall,
                        color = IptvOnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

internal data class MergedVodDetail(
    val posterUrl: String?,
    val backdropUrl: String?,
    val ratingLabel: String?,
    val releaseYear: String?,
    val durationLabel: String?,
    val genres: List<String>,
    val plot: String?,
    val director: String?,
    val castMembers: List<CastMember>,
    val fallbackCastText: String?,
    val trailerYoutubeKey: String?,
)

internal fun mergeVodWithTmdb(
    vod: VodItem,
    tmdb: TmdbMovieEnrichment?,
): MergedVodDetail {
    val providerRating = vod.rating?.takeIf { it > 0.0 }
    val ratingValue = providerRating ?: tmdb?.rating
    val ratingLabel = ratingValue?.let { String.format(Locale.US, "%.1f", it) }

    val providerYear = vod.releaseDate?.trim()?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }
    val releaseYear = providerYear ?: tmdb?.releaseYear

    val durationLabel = formatDurationLabel(
        rawDuration = vod.duration,
        durationSecs = vod.durationSecs,
        tmdbRuntimeMinutes = tmdb?.runtimeMinutes,
    )

    val providerGenres = vod.genre
        ?.split(",", "/", "|")
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        .orEmpty()
    val genres = if (providerGenres.isNotEmpty()) providerGenres else tmdb?.genres.orEmpty()

    val plot = vod.plot?.trim()?.takeIf { it.isNotBlank() } ?: tmdb?.plot
    val director = vod.director?.trim()?.takeIf { it.isNotBlank() } ?: tmdb?.director

    return MergedVodDetail(
        posterUrl = vod.posterUrl?.takeIf { it.isNotBlank() } ?: tmdb?.posterUrl,
        backdropUrl = vod.backdropUrl?.takeIf { it.isNotBlank() } ?: tmdb?.backdropUrl ?: vod.posterUrl,
        ratingLabel = ratingLabel,
        releaseYear = releaseYear,
        durationLabel = durationLabel,
        genres = genres.take(4),
        plot = plot,
        director = director,
        castMembers = tmdb?.cast.orEmpty(),
        fallbackCastText = vod.cast?.trim()?.takeIf { it.isNotBlank() },
        trailerYoutubeKey = tmdb?.trailerYoutubeKey,
    )
}

internal fun formatDurationLabel(
    rawDuration: String?,
    durationSecs: Long?,
    tmdbRuntimeMinutes: Int?,
): String? {
    val cleanRaw = rawDuration?.trim()?.takeIf { it.isNotBlank() && it != "0" && it != "00:00:00" }
    if (cleanRaw != null) {
        if (cleanRaw.contains(":")) return cleanRaw
        val numericMinutes = cleanRaw.toIntOrNull()
        if (numericMinutes != null && numericMinutes > 0) {
            return formatMinutesAsHms(numericMinutes)
        }
        return cleanRaw
    }
    if (durationSecs != null && durationSecs > 0L) {
        val hours = durationSecs / 3600L
        val mins = (durationSecs % 3600L) / 60L
        val secs = durationSecs % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
    }
    if (tmdbRuntimeMinutes != null && tmdbRuntimeMinutes > 0) {
        return formatMinutesAsHms(tmdbRuntimeMinutes)
    }
    return null
}

private fun formatMinutesAsHms(totalMinutes: Int): String {
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return String.format(Locale.US, "%02d:%02d:00", hours, mins)
}
