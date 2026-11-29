package com.iptvmaster.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.domain.model.PlaybackRequest
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.ui.components.EmptyState
import com.iptvmaster.app.ui.theme.LocalSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    onOpenFavorites: () -> Unit = {},
    onOpenSpeedTest: () -> Unit = {},
    onOpenVodDetail: (Long) -> Unit = {},
    onOpenSeriesDetail: (Long) -> Unit = {},
    onPlay: (PlaybackRequest) -> Unit,
    onSwitchProfile: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val profile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val isTv = LocalIsTv.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isWide = isTv || screenWidthDp >= 600

    if (profile == null) {
        EmptyState(
            title = "Nessun profilo attivo",
            subtitle = "Configura o seleziona un profilo Xtream Codes o M3U per iniziare.",
            actionLabel = "Vai al Login",
            onAction = onSwitchProfile,
        )
        return
    }

    val currentProfile = profile!!
    val lastUpdatedLabel = remember(currentProfile.lastSyncAtMs) {
        formatLastUpdated(currentProfile.lastSyncAtMs)
    }
    val expirationLabel = remember(currentProfile.expDateEpochSec) {
        formatExpiration(currentProfile.expDateEpochSec)
    }
    val clockLabel = remember {
        SimpleDateFormat("HH:mm  •  dd MMM yyyy", Locale.getDefault()).format(Date())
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
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "$clockLabel  •  Aggiornato: $lastUpdatedLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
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
                            contentDescription = "Cerca",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        if (isWide) {
                            Text(
                                text = "Ricerca",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                            )
                        }
                    }
                }
                IconButton(onClick = onOpenSpeedTest) {
                    Icon(Icons.Default.Speed, contentDescription = "Speedtest", tint = Color.White)
                }
                IconButton(onClick = onOpenFavorites) {
                    Icon(Icons.Default.Favorite, contentDescription = "Preferiti", tint = Color.White)
                }
                IconButton(onClick = viewModel::syncNow) {
                    Icon(Icons.Default.Refresh, contentDescription = "Aggiorna", tint = Color.White)
                }
                IconButton(onClick = onSwitchProfile) {
                    Icon(Icons.Default.SwitchAccount, contentDescription = "Cambia profilo", tint = Color.White)
                }
            }
        }

        // Sync progress / error banner
        if (syncState is SyncState.InProgress) {
            val progress = syncState as SyncState.InProgress
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = progress.stage,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF1ED99A),
                )
                LinearProgressIndicator(
                    progress = { progress.progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (syncState is SyncState.Error) {
            val err = syncState as SyncState.Error
            Text(
                text = "Errore sincronizzazione: ${err.message}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        // Main 3 Hero Cards (LIVE TV, FILM, SERIE TV)
        if (isWide) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 980.dp)
                        .fillMaxWidth()
                        .height(250.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    DashboardHeroCard(
                        title = "LIVE TV",
                        icon = Icons.Default.LiveTv,
                        gradientColors = LiveGradient,
                        onClick = onOpenLiveTv,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    DashboardHeroCard(
                        title = "FILM",
                        icon = Icons.Default.PlayCircleOutline,
                        gradientColors = MoviesGradient,
                        onClick = onOpenVod,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    DashboardHeroCard(
                        title = "SERIE TV",
                        icon = Icons.Default.Movie,
                        gradientColors = SeriesGradient,
                        onClick = onOpenSeries,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        } else {
            DashboardHeroCard(
                title = "LIVE TV",
                icon = Icons.Default.LiveTv,
                gradientColors = LiveGradient,
                onClick = onOpenLiveTv,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DashboardHeroCard(
                    title = "FILM",
                    icon = Icons.Default.PlayCircleOutline,
                    gradientColors = MoviesGradient,
                    onClick = onOpenVod,
                    modifier = Modifier
                        .weight(1f)
                        .height(175.dp),
                )
                DashboardHeroCard(
                    title = "SERIE TV",
                    icon = Icons.Default.Movie,
                    gradientColors = SeriesGradient,
                    onClick = onOpenSeries,
                    modifier = Modifier
                        .weight(1f)
                        .height(175.dp),
                )
            }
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
                text = "Scadenza: $expirationLabel",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
            )
            if (isWide) {
                Text(
                    text = "IPTVmaster • 100% Open Source",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
            Text(
                text = if (isWide) "Profilo: ${currentProfile.name}" else "Profilo: ${currentProfile.name} • Aggiornato: $lastUpdatedLabel",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun DashboardHeroCard(
    title: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = if (isFocused) BorderStroke(3.dp, Color.White) else null,
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(gradientColors)),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(58.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
        }
    }
}

private fun formatLastUpdated(lastSyncAtMs: Long): String {
    if (lastSyncAtMs <= 0L) return "Mai"
    val diffSec = ((System.currentTimeMillis() - lastSyncAtMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "${diffSec}s fa"
        diffSec < 3600L -> "${diffSec / 60L}m fa"
        diffSec < 86400L -> "${diffSec / 3600L}h fa"
        else -> SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(lastSyncAtMs))
    }
}

private fun formatExpiration(expEpochSec: Long?): String {
    if (expEpochSec == null || expEpochSec <= 0L) return "Illimitata"
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(expEpochSec * 1000L))
}
