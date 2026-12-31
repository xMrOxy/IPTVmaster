package com.iptvmaster.app.ui.speedtest

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvmaster.app.R
import com.iptvmaster.app.core.network.SpeedTestPhase
import com.iptvmaster.app.core.network.SpeedTestState
import java.util.Locale
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

private val OoklaBgTop = Color(0xFF0A0D18)
private val OoklaBgBottom = Color(0xFF141B2D)
private val OoklaCyan = Color(0xFF00E5FF)
private val OoklaTeal = Color(0xFF1ED99A)
private val OoklaPurple = Color(0xFFB388FF)
private val OoklaTrack = Color(0xFF232C42)

@Composable
fun SpeedTestScreen(
    onBack: () -> Unit,
    viewModel: SpeedTestViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val gaugeMbps = when (val s = state) {
        is SpeedTestState.Idle -> 0.0
        is SpeedTestState.Running -> s.currentGaugeMbps
        is SpeedTestState.Completed -> s.downloadMbps
        is SpeedTestState.Error -> 0.0
    }
    val pingMs = when (val s = state) {
        is SpeedTestState.Running -> s.pingMs
        is SpeedTestState.Completed -> s.pingMs
        else -> null
    }
    val jitterMs = when (val s = state) {
        is SpeedTestState.Running -> s.jitterMs
        is SpeedTestState.Completed -> s.jitterMs
        else -> null
    }
    val downloadMbps = when (val s = state) {
        is SpeedTestState.Running -> s.downloadMbps
        is SpeedTestState.Completed -> s.downloadMbps
        else -> null
    }
    val uploadMbps = when (val s = state) {
        is SpeedTestState.Running -> s.uploadMbps
        is SpeedTestState.Completed -> s.uploadMbps
        else -> null
    }
    val pingServerHost = when (val s = state) {
        is SpeedTestState.Running -> s.pingServerHost
        is SpeedTestState.Completed -> s.pingServerHost
        else -> null
    }
    val isUploadPhase = (state as? SpeedTestState.Running)?.isUploadPhase == true

    val targetFraction = mbpsToGaugeFraction(gaugeMbps)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "speedGaugeFraction",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(OoklaBgTop, OoklaBgBottom)))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val isCompactHeight = maxHeight < 460.dp
        val isWide = maxWidth >= 560.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Header (puts quality pill on the right in compact landscape mode to save vertical space)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(if (isCompactHeight) 36.dp else 44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SPEEDTEST",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                        ),
                        color = Color.White,
                    )
                }

                if (state is SpeedTestState.Completed && isCompactHeight) {
                    QualityBadge((state as SpeedTestState.Completed).downloadMbps)
                }
            }

            // Middle Adaptive Area
            if (state !is SpeedTestState.Completed) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        MetricBadge(
                            label = "PING",
                            value = pingMs?.let { "$it ms" } ?: "--",
                            subtitle = pingServerHost,
                            accent = OoklaCyan,
                        )
                        MetricBadge(
                            label = "JITTER",
                            value = jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "--",
                            accent = OoklaCyan,
                        )
                        MetricBadge(
                            label = "DOWNLOAD",
                            value = downloadMbps?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                            subtitle = if (downloadMbps != null) "Mbps" else null,
                            accent = OoklaTeal,
                        )
                        MetricBadge(
                            label = "UPLOAD",
                            value = uploadMbps?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
                            subtitle = if (uploadMbps != null) "Mbps" else null,
                            accent = OoklaPurple,
                        )
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val gaugeSize = min(maxWidth, maxHeight).coerceIn(130.dp, 240.dp)
                        val activeBrush = if (isUploadPhase) {
                            Brush.sweepGradient(colors = listOf(OoklaPurple, OoklaCyan, OoklaPurple))
                        } else {
                            Brush.sweepGradient(colors = listOf(OoklaCyan, OoklaTeal, OoklaCyan))
                        }

                        Box(
                            modifier = Modifier.size(gaugeSize),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = if (isCompactHeight) 11.dp.toPx() else 14.dp.toPx()
                                val pad = strokeWidth / 2f + 6.dp.toPx()
                                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                                val topLeft = Offset(pad, pad)
                                val startAngle = 135f
                                val sweepTotal = 270f

                                drawArc(
                                    color = OoklaTrack,
                                    startAngle = startAngle,
                                    sweepAngle = sweepTotal,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                )

                                if (animatedFraction > 0.005f) {
                                    drawArc(
                                        brush = activeBrush,
                                        startAngle = startAngle,
                                        sweepAngle = sweepTotal * animatedFraction,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                    )
                                }

                                val center = Offset(size.width / 2f, size.height / 2f)
                                val outerR = arcSize.width / 2f - 10.dp.toPx()
                                val innerR = outerR - 6.dp.toPx()
                                for (i in 0..12) {
                                    val angleDeg = startAngle + (sweepTotal * i / 12f)
                                    val rad = Math.toRadians(angleDeg.toDouble())
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.35f),
                                        start = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                                        end = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                                        strokeWidth = 1.5.dp.toPx(),
                                    )
                                }

                                val needleAngleDeg = startAngle + sweepTotal * animatedFraction
                                val needleRad = Math.toRadians(needleAngleDeg.toDouble())
                                val ptrInner = arcSize.width / 2f - 16.dp.toPx()
                                val ptrOuter = arcSize.width / 2f + 2.dp.toPx()
                                drawLine(
                                    color = Color.White,
                                    start = Offset(center.x + (ptrInner * cos(needleRad)).toFloat(), center.y + (ptrInner * sin(needleRad)).toFloat()),
                                    end = Offset(center.x + (ptrOuter * cos(needleRad)).toFloat(), center.y + (ptrOuter * sin(needleRad)).toFloat()),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = String.format(Locale.US, "%.1f", gaugeMbps),
                                    style = (if (isCompactHeight) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge)
                                        .copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                                Text(
                                    text = if (isUploadPhase) "Mbps UP" else "Mbps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isUploadPhase) OoklaPurple else OoklaCyan,
                                )
                            }
                        }
                    }

                    val statusText = when (val s = state) {
                        SpeedTestState.Idle -> stringResource(R.string.speedtest_idle_hint)
                        is SpeedTestState.Running -> when (s.phaseType) {
                            SpeedTestPhase.CONNECTING -> stringResource(R.string.speedtest_phase_connecting, s.phaseHost)
                            SpeedTestPhase.PING -> stringResource(R.string.speedtest_phase_ping, s.phaseHost, s.pingSampleIndex, s.pingTotalSamples)
                            SpeedTestPhase.DOWNLOADING -> stringResource(R.string.speedtest_phase_downloading, s.phaseHost)
                            SpeedTestPhase.UPLOADING -> stringResource(R.string.speedtest_phase_uploading, s.phaseHost)
                        }
                        is SpeedTestState.Error -> stringResource(R.string.speedtest_error, s.message)
                        is SpeedTestState.Completed -> ""
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state is SpeedTestState.Error) MaterialTheme.colorScheme.error else Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                // Completed: all results fit comfortably with zero overflow on landscape & portrait!
                val done = state as SpeedTestState.Completed

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    if (!isCompactHeight) {
                        QualityBadge(done.downloadMbps)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BigResultCard(
                            title = "DOWNLOAD",
                            value = String.format(Locale.US, "%.1f", done.downloadMbps),
                            unit = "Mbps",
                            subtitle = "speed.cloudflare.com",
                            accent = OoklaTeal,
                            compact = isCompactHeight,
                            modifier = Modifier.weight(1f),
                        )
                        BigResultCard(
                            title = "UPLOAD",
                            value = String.format(Locale.US, "%.1f", done.uploadMbps),
                            unit = "Mbps",
                            subtitle = "speed.cloudflare.com",
                            accent = OoklaPurple,
                            compact = isCompactHeight,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.06f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isWide) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = if (isCompactHeight) 8.dp else 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                NerdStat("Ping (${done.pingServerHost})", "${done.pingMs} ms", Modifier.weight(1f))
                                NerdStat("Min / Max", "${done.pingMinMs}/${done.pingMaxMs} ms", Modifier.weight(1f))
                                NerdStat("Jitter", String.format(Locale.US, "%.1f ms", done.jitterMs), Modifier.weight(1f))
                                NerdStat(stringResource(R.string.speedtest_loss), "${done.packetLossPercent}%", Modifier.weight(1f))
                                NerdStat(stringResource(R.string.speedtest_peak_dl), String.format(Locale.US, "%.1f Mbps", done.downloadPeakMbps), Modifier.weight(1f))
                                NerdStat(stringResource(R.string.speedtest_data_dl_ul), String.format(Locale.US, "%.0f/%.0f MB", done.downloadedMb, done.uploadedMb), Modifier.weight(1f))
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    NerdStat("Ping (${done.pingServerHost})", "${done.pingMs} ms", Modifier.weight(1f))
                                    NerdStat("Min / Max", "${done.pingMinMs}/${done.pingMaxMs} ms", Modifier.weight(1f))
                                    NerdStat("Jitter", String.format(Locale.US, "%.1f ms", done.jitterMs), Modifier.weight(1f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    NerdStat(stringResource(R.string.speedtest_loss), "${done.packetLossPercent}%", Modifier.weight(1f))
                                    NerdStat(stringResource(R.string.speedtest_peak_dl), String.format(Locale.US, "%.1f Mbps", done.downloadPeakMbps), Modifier.weight(1f))
                                    NerdStat(stringResource(R.string.speedtest_data_dl_ul), String.format(Locale.US, "%.0f/%.0f MB", done.downloadedMb, done.uploadedMb), Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Action Button (compact on short landscape screens, larger on portrait/TV)
            val isRunning = state is SpeedTestState.Running
            var isFocused by remember { mutableStateOf(false) }
            val btnSize = if (isCompactHeight) 56.dp else 74.dp
            Surface(
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 2.dp)
                    .size(btnSize)
                    .clip(CircleShape)
                    .onFocusChanged { isFocused = it.isFocused }
                    .focusable()
                    .clickable(enabled = !isRunning) { viewModel.startTest() },
                shape = CircleShape,
                color = Color(0xFF10192D),
                border = BorderStroke(
                    width = if (isFocused) 4.dp else 2.5.dp,
                    color = if (isRunning) OoklaTrack else OoklaCyan,
                ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            isRunning -> "..."
                            state is SpeedTestState.Completed || state is SpeedTestState.Error -> stringResource(R.string.speedtest_repeat)
                            else -> stringResource(R.string.speedtest_go)
                        },
                        style = (if (isCompactHeight) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall)
                            .copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                        color = if (isRunning) Color.White.copy(alpha = 0.45f) else OoklaCyan,
                    )
                }
            }
        }
    }
}

@Composable
private fun QualityBadge(downloadMbps: Double) {
    val qualityText = when {
        downloadMbps >= 25.0 -> stringResource(R.string.speedtest_quality_4k)
        downloadMbps >= 10.0 -> stringResource(R.string.speedtest_quality_fhd)
        downloadMbps >= 4.0 -> stringResource(R.string.speedtest_quality_hd)
        else -> stringResource(R.string.speedtest_quality_slow)
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = OoklaTeal.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, OoklaTeal.copy(alpha = 0.5f)),
    ) {
        Text(
            text = qualityText,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = OoklaTeal,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun MetricBadge(
    label: String,
    value: String,
    accent: Color,
    subtitle: String? = null,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = Color.White.copy(alpha = 0.6f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BigResultCard(
    title: String,
    value: String,
    unit: String,
    subtitle: String,
    accent: Color,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.07f),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (compact) 8.dp else 16.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.5.sp),
                color = accent,
            )
            Text(
                text = value,
                style = (if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge)
                    .copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = accent.copy(alpha = 0.85f),
            )
            if (!compact) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NerdStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun mbpsToGaugeFraction(mbps: Double): Float {
    if (mbps <= 0.0) return 0f
    val maxLog = ln(501.0)
    return (ln(mbps.coerceAtMost(500.0) + 1.0) / maxLog).toFloat().coerceIn(0f, 1f)
}
