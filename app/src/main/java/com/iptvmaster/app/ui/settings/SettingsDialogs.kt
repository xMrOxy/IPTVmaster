package com.iptvmaster.app.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvmaster.app.BuildConfig
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.core.common.systemDefaultLocale
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.ui.components.FocusableCard
import com.iptvmaster.app.ui.theme.IptvFocusBorder
import com.iptvmaster.app.ui.theme.IptvFocusGlow
import com.iptvmaster.app.ui.theme.IptvSurfaceElevated
import com.iptvmaster.app.ui.theme.IptvSurfaceVariant
import com.iptvmaster.app.ui.theme.LocalSpacing
import kotlinx.coroutines.delay

@Composable
internal fun SettingsDialogsHost(
    activeDialog: ActiveDialog?,
    onDismiss: () -> Unit,
    viewModel: SettingsViewModel,
    appLanguage: AppLanguage,
    systemLanguageDisplay: String,
    liveFormat: String,
    userAgent: String,
    bufferPreset: String,
    httpTimeout: Int,
    audioLang: String?,
    subtitleLang: String?,
    videoDecoder: String,
    aspectRatio: String,
    audioBoost: Int,
    seekStep: Int,
    epgOffset: Int,
) {
    when (activeDialog) {
        null -> Unit
        ActiveDialog.LANGUAGE -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_language_dialog_title),
                options = AppLanguage.entries.map { lang ->
                    val label = if (lang == AppLanguage.SYSTEM) {
                        stringResource(R.string.settings_language_system, systemLanguageDisplay)
                    } else {
                        lang.nativeLabel
                    }
                    lang to label
                },
                selected = appLanguage,
                onSelect = {
                    viewModel.setAppLanguage(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.LIVE_FORMAT -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_live_format_title),
                options = listOf(
                    "m3u8" to stringResource(R.string.settings_live_format_m3u8),
                    "ts" to stringResource(R.string.settings_live_format_ts),
                ),
                selected = liveFormat,
                onSelect = {
                    viewModel.setPreferredLiveFormat(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.USER_AGENT -> {
            UserAgentDialog(
                current = userAgent,
                onSave = {
                    viewModel.setPlayerUserAgent(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.BUFFER_PRESET -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_buffer_title),
                options = listOf(
                    "fast" to stringResource(R.string.settings_buffer_fast),
                    "balanced" to stringResource(R.string.settings_buffer_balanced),
                    "stable" to stringResource(R.string.settings_buffer_stable),
                ),
                selected = bufferPreset,
                onSelect = {
                    viewModel.setPlayerBufferPreset(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.HTTP_TIMEOUT -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_timeout_title),
                options = listOf(10, 20, 30).map { it to stringResource(R.string.settings_seconds_value, it) },
                selected = httpTimeout,
                onSelect = {
                    viewModel.setHttpTimeoutSeconds(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.AUDIO_LANG -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_audio_lang_title),
                options = trackLanguageOptions(),
                selected = audioLang,
                onSelect = {
                    viewModel.setPreferredAudioLanguage(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.SUBTITLE_LANG -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_sub_lang_title),
                options = trackLanguageOptions(),
                selected = subtitleLang,
                onSelect = {
                    viewModel.setPreferredSubtitleLanguage(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.VIDEO_DECODER -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_decoder_title),
                options = listOf(
                    "auto" to stringResource(R.string.settings_decoder_auto),
                    "hardware" to stringResource(R.string.settings_decoder_hw),
                    "software" to stringResource(R.string.settings_decoder_sw),
                ),
                selected = videoDecoder,
                onSelect = {
                    viewModel.setVideoDecoderMode(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.ASPECT_RATIO -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_aspect_title),
                options = listOf(
                    "fit" to stringResource(R.string.settings_aspect_fit),
                    "fill" to stringResource(R.string.settings_aspect_fill),
                    "16_9" to stringResource(R.string.settings_aspect_16_9),
                    "4_3" to stringResource(R.string.settings_aspect_4_3),
                ),
                selected = aspectRatio,
                onSelect = {
                    viewModel.setPlayerAspectRatio(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.AUDIO_BOOST -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_boost_title),
                options = listOf(0, 6, 8, 12, 16).map { db ->
                    val label = if (db == 0) stringResource(R.string.player_audio_boost_off) else "+$db dB"
                    db to label
                },
                selected = audioBoost,
                onSelect = {
                    viewModel.setDefaultAudioBoostDb(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.SEEK_STEP -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_seek_step_title),
                options = listOf(5, 10, 30).map { it to stringResource(R.string.settings_seconds_value, it) },
                selected = seekStep,
                onSelect = {
                    viewModel.setSeekStepSeconds(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.EPG_OFFSET -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_epg_offset_title),
                options = listOf(-120, -60, -30, 0, 30, 60, 120).map { mins ->
                    val label = if (mins == 0) {
                        stringResource(R.string.settings_epg_offset_zero)
                    } else {
                        stringResource(R.string.settings_epg_offset_value, mins)
                    }
                    mins to label
                },
                selected = epgOffset,
                onSelect = {
                    viewModel.setEpgTimeOffsetMinutes(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.CONFIRM_CLEAR_CACHE -> {
            val doneMsg = stringResource(R.string.settings_clear_cache_done)
            ConfirmMaintenanceDialog(
                title = stringResource(R.string.settings_clear_cache_title),
                message = stringResource(R.string.settings_clear_cache_subtitle),
                onConfirm = {
                    viewModel.clearImageCache(doneMsg)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.CONFIRM_CLEAR_HISTORY -> {
            val doneMsg = stringResource(R.string.settings_clear_history_done)
            ConfirmMaintenanceDialog(
                title = stringResource(R.string.settings_clear_history_title),
                message = stringResource(R.string.settings_clear_history_subtitle),
                onConfirm = {
                    viewModel.clearWatchHistory(doneMsg)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.CONFIRM_RESET_PREFS -> {
            val doneMsg = stringResource(R.string.settings_reset_prefs_done)
            ConfirmMaintenanceDialog(
                title = stringResource(R.string.settings_reset_prefs_title),
                message = stringResource(R.string.settings_reset_prefs_subtitle),
                onConfirm = {
                    viewModel.resetPreferences(doneMsg)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
        ActiveDialog.CREDITS -> {
            CreditsDialog(onDismiss = onDismiss)
        }
    }
}

@Composable
private fun CreditsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_credits_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_tmdb_logo),
                    contentDescription = "TMDB",
                    modifier = Modifier
                        .width(136.dp)
                        .aspectRatio(273.42f / 35.52f),
                )
                Text(
                    text = stringResource(R.string.settings_credits_tmdb_notice),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstOptionFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { firstOptionFocus.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEachIndexed { index, (value, label) ->
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (index == 0) Modifier.focusRequester(firstOptionFocus) else Modifier)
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
                            .clickable { onSelect(value) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == value, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun UserAgentDialog(
    current: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(current) { mutableStateOf(current) }
    val presets = listOf("IPTVmaster/1.0", "VLC/3.0.20", "Kodi/21.0", "ExoPlayerLib/2.19")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_user_agent_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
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
                            .clickable { text = preset }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = text == preset, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(preset)
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.settings_user_agent_custom_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(text.ifBlank { "VLC/3.0.20" }) }) {
                Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun ConfirmMaintenanceDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(R.string.settings_confirm_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun trackLanguageOptions(): List<Pair<String?, String>> = listOf(
    null to stringResource(R.string.settings_track_auto),
    "it" to stringResource(R.string.settings_track_it),
    "en" to stringResource(R.string.settings_track_en),
    "es" to stringResource(R.string.settings_track_es),
    "fr" to stringResource(R.string.settings_track_fr),
    "de" to stringResource(R.string.settings_track_de),
)

@Composable
internal fun trackLanguageLabel(code: String?): String = when (code?.lowercase()) {
    "it", "ita" -> stringResource(R.string.settings_track_it)
    "en", "eng" -> stringResource(R.string.settings_track_en)
    "es", "spa" -> stringResource(R.string.settings_track_es)
    "fr", "fra", "fre" -> stringResource(R.string.settings_track_fr)
    "de", "deu", "ger" -> stringResource(R.string.settings_track_de)
    null -> stringResource(R.string.settings_track_auto)
    else -> code
}
