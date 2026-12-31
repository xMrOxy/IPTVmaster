package com.iptvmaster.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.iptvmaster.app.core.common.LocalAppLocale
import java.text.SimpleDateFormat
import java.util.Date
import kotlinx.coroutines.delay

@Composable
fun rememberCurrentTimeMs(): Long {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val millisUntilNextMinute = (60_000L - (current % 60_000L)).coerceAtLeast(1_000L)
            delay(millisUntilNextMinute)
        }
    }
    return nowMs
}

@Composable
fun HeaderClockText(
    modifier: Modifier = Modifier,
    suffix: String? = null,
) {
    val appLocale = LocalAppLocale.current
    val nowMs = rememberCurrentTimeMs()
    val formatter = remember(appLocale) { SimpleDateFormat("HH:mm  •  dd MMM yyyy", appLocale) }
    val label = formatter.format(Date(nowMs))
    Text(
        text = if (suffix.isNullOrBlank()) label else "$label  •  $suffix",
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.68f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun HeaderClockStack(modifier: Modifier = Modifier) {
    val appLocale = LocalAppLocale.current
    val nowMs = rememberCurrentTimeMs()
    val timeFormatter = remember(appLocale) { SimpleDateFormat("HH:mm", appLocale) }
    val dateFormatter = remember(appLocale) { SimpleDateFormat("EEEE, dd MMM yyyy", appLocale) }
    val now = Date(nowMs)
    Column(modifier = modifier) {
        Text(
            text = timeFormatter.format(now),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
        )
        Text(
            text = dateFormatter.format(now),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f),
        )
    }
}
