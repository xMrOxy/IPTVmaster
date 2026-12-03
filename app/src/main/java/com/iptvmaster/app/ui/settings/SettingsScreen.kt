package com.iptvmaster.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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

private val SettingsBgTop = Color(0xFF0A0E1F)
private val SettingsBgBottom = Color(0xFF101830)
private val SettingsCardBase = Color(0xFF141C33)

enum class SettingsCategory {
    GENERAL,
    NETWORK,
    PLAYER,
    EPG_MAINTENANCE,
}

private enum class ActiveDialog {
    LANGUAGE,
    LIVE_FORMAT,
    USER_AGENT,
    BUFFER_PRESET,
    HTTP_TIMEOUT,
    AUDIO_LANG,
    SUBTITLE_LANG,
    VIDEO_DECODER,
    ASPECT_RATIO,
    AUDIO_BOOST,
    SEEK_STEP,
    EPG_OFFSET,
    CONFIRM_CLEAR_CACHE,
    CONFIRM_CLEAR_HISTORY,
    CONFIRM_RESET_PREFS,
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCategory: (SettingsCategory) -> Unit,
) {
    val isTv = LocalIsTv.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SettingsBgTop, SettingsBgBottom)))
            .padding(horizontal = LocalSpacing.current.lg, vertical = LocalSpacing.current.md),
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = Color.White,
                )
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (isTv) 280.dp else 240.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                SettingsCategoryCard(
                    title = stringResource(R.string.settings_cat_general_title),
                    subtitle = stringResource(R.string.settings_cat_general_subtitle),
                    badge = stringResource(R.string.settings_cat_general_badge),
                    actionLabel = stringResource(R.string.settings_open_category),
                    icon = Icons.Default.Settings,
                    accentColor = Color(0xFFB388FF),
                    onClick = { onOpenCategory(SettingsCategory.GENERAL) },
                )
            }
            item {
                SettingsCategoryCard(
                    title = stringResource(R.string.settings_cat_network_title),
                    subtitle = stringResource(R.string.settings_cat_network_subtitle),
                    badge = stringResource(R.string.settings_cat_network_badge),
                    actionLabel = stringResource(R.string.settings_open_category),
                    icon = Icons.Default.NetworkCheck,
                    accentColor = Color(0xFF1ED99A),
                    onClick = { onOpenCategory(SettingsCategory.NETWORK) },
                )
            }
            item {
                SettingsCategoryCard(
                    title = stringResource(R.string.settings_cat_player_title),
                    subtitle = stringResource(R.string.settings_cat_player_subtitle),
                    badge = stringResource(R.string.settings_cat_player_badge),
                    actionLabel = stringResource(R.string.settings_open_category),
                    icon = Icons.Default.PlayCircleOutline,
                    accentColor = Color(0xFF4C8DFF),
                    onClick = { onOpenCategory(SettingsCategory.PLAYER) },
                )
            }
            item {
                SettingsCategoryCard(
                    title = stringResource(R.string.settings_cat_epg_title),
                    subtitle = stringResource(R.string.settings_cat_epg_subtitle),
                    badge = stringResource(R.string.settings_cat_epg_badge),
                    actionLabel = stringResource(R.string.settings_open_category),
                    icon = Icons.Default.Build,
                    accentColor = Color(0xFFFFB74D),
                    onClick = { onOpenCategory(SettingsCategory.EPG_MAINTENANCE) },
                )
            }
        }
    }
}

@Composable
fun SettingsCategoryScreen(
    category: SettingsCategory,
    onBack: () -> Unit,
    onOpenSpeedTest: () -> Unit,
    onSwitchProfile: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf<ActiveDialog?>(null) }

    val profile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val liveFormat by viewModel.preferredLiveFormat.collectAsStateWithLifecycle()
    val userAgent by viewModel.playerUserAgent.collectAsStateWithLifecycle()
    val bufferPreset by viewModel.playerBufferPreset.collectAsStateWithLifecycle()
    val httpTimeout by viewModel.httpTimeoutSeconds.collectAsStateWithLifecycle()
    val audioLang by viewModel.preferredAudioLanguage.collectAsStateWithLifecycle()
    val subtitlesEnabled by viewModel.subtitlesEnabled.collectAsStateWithLifecycle()
    val subtitleLang by viewModel.preferredSubtitleLanguage.collectAsStateWithLifecycle()
    val videoDecoder by viewModel.videoDecoderMode.collectAsStateWithLifecycle()
    val aspectRatio by viewModel.playerAspectRatio.collectAsStateWithLifecycle()
    val audioBoost by viewModel.defaultAudioBoostDb.collectAsStateWithLifecycle()
    val seekStep by viewModel.seekStepSeconds.collectAsStateWithLifecycle()
    val epgOffset by viewModel.epgTimeOffsetMinutes.collectAsStateWithLifecycle()
    val catalogStats by viewModel.catalogStats.collectAsStateWithLifecycle()
    val maintenanceStatus by viewModel.maintenanceStatus.collectAsStateWithLifecycle()

    val systemLocale = remember(context) { context.systemDefaultLocale() }
    val systemLanguageDisplay = remember(systemLocale) {
        systemLocale.displayLanguage.replaceFirstChar { it.uppercase() }
    }
    val currentLanguageLabel = when (appLanguage) {
        AppLanguage.SYSTEM -> stringResource(R.string.settings_language_system, systemLanguageDisplay)
        else -> appLanguage.nativeLabel
    }

    LaunchedEffect(maintenanceStatus) {
        if (maintenanceStatus != null) {
            delay(3_000L)
            viewModel.clearMaintenanceStatus()
        }
    }

    val headerTitle = when (category) {
        SettingsCategory.GENERAL -> stringResource(R.string.settings_cat_general_title)
        SettingsCategory.NETWORK -> stringResource(R.string.settings_cat_network_title)
        SettingsCategory.PLAYER -> stringResource(R.string.settings_cat_player_title)
        SettingsCategory.EPG_MAINTENANCE -> stringResource(R.string.settings_cat_epg_title)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SettingsBgTop, SettingsBgBottom)))
            .padding(horizontal = LocalSpacing.current.lg, vertical = LocalSpacing.current.md),
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = Color.White,
                )
            }
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }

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
                text = stringResource(R.string.home_sync_error, err.message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        maintenanceStatus?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF1ED99A),
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            when (category) {
                    SettingsCategory.GENERAL -> {
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_language_title),
                                subtitle = stringResource(R.string.settings_language_subtitle, currentLanguageLabel),
                                value = currentLanguageLabel,
                                onClick = { activeDialog = ActiveDialog.LANGUAGE },
                            )
                        }
                        item {
                            val profileName = profile?.name ?: stringResource(R.string.settings_profile_none)
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_profile_title),
                                subtitle = stringResource(R.string.settings_profile_subtitle, profileName),
                                value = profileName,
                                onClick = onSwitchProfile,
                            )
                        }
                        item {
                            val syncValue = if (syncState is SyncState.InProgress) {
                                stringResource(R.string.settings_sync_action_running)
                            } else {
                                stringResource(R.string.settings_sync_action)
                            }
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_sync_title),
                                subtitle = stringResource(R.string.settings_sync_subtitle),
                                value = syncValue,
                                onClick = viewModel::syncNow,
                            )
                        }
                    }

                    SettingsCategory.NETWORK -> {
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_speedtest_title),
                                subtitle = stringResource(R.string.settings_speedtest_subtitle),
                                value = stringResource(R.string.settings_speedtest_action),
                                onClick = onOpenSpeedTest,
                            )
                        }
                        item {
                            val fmtLabel = if (liveFormat == "ts") {
                                stringResource(R.string.settings_live_format_ts)
                            } else {
                                stringResource(R.string.settings_live_format_m3u8)
                            }
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_live_format_title),
                                subtitle = stringResource(R.string.settings_live_format_subtitle),
                                value = fmtLabel,
                                onClick = { activeDialog = ActiveDialog.LIVE_FORMAT },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_user_agent_title),
                                subtitle = stringResource(R.string.settings_user_agent_subtitle),
                                value = userAgent,
                                onClick = { activeDialog = ActiveDialog.USER_AGENT },
                            )
                        }
                        item {
                            val bufLabel = when (bufferPreset) {
                                "fast" -> stringResource(R.string.settings_buffer_fast)
                                "stable" -> stringResource(R.string.settings_buffer_stable)
                                else -> stringResource(R.string.settings_buffer_balanced)
                            }
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_buffer_title),
                                subtitle = stringResource(R.string.settings_buffer_subtitle),
                                value = bufLabel,
                                onClick = { activeDialog = ActiveDialog.BUFFER_PRESET },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_timeout_title),
                                subtitle = stringResource(R.string.settings_timeout_subtitle),
                                value = stringResource(R.string.settings_seconds_value, httpTimeout),
                                onClick = { activeDialog = ActiveDialog.HTTP_TIMEOUT },
                            )
                        }
                    }

                    SettingsCategory.PLAYER -> {
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_audio_lang_title),
                                subtitle = stringResource(R.string.settings_audio_lang_subtitle),
                                value = trackLanguageLabel(audioLang),
                                onClick = { activeDialog = ActiveDialog.AUDIO_LANG },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_sub_enabled_title),
                                subtitle = stringResource(R.string.settings_sub_enabled_subtitle),
                                value = if (subtitlesEnabled) stringResource(R.string.settings_on) else stringResource(R.string.settings_off),
                                onClick = { viewModel.setSubtitlesEnabled(!subtitlesEnabled) },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_sub_lang_title),
                                subtitle = stringResource(R.string.settings_sub_lang_subtitle),
                                value = trackLanguageLabel(subtitleLang),
                                onClick = { activeDialog = ActiveDialog.SUBTITLE_LANG },
                            )
                        }
                        item {
                            val decLabel = when (videoDecoder) {
                                "hardware" -> stringResource(R.string.settings_decoder_hw)
                                "software" -> stringResource(R.string.settings_decoder_sw)
                                else -> stringResource(R.string.settings_decoder_auto)
                            }
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_decoder_title),
                                subtitle = stringResource(R.string.settings_decoder_subtitle),
                                value = decLabel,
                                onClick = { activeDialog = ActiveDialog.VIDEO_DECODER },
                            )
                        }
                        item {
                            val aspectLabel = when (aspectRatio) {
                                "fill" -> stringResource(R.string.settings_aspect_fill)
                                "16_9" -> stringResource(R.string.settings_aspect_16_9)
                                "4_3" -> stringResource(R.string.settings_aspect_4_3)
                                else -> stringResource(R.string.settings_aspect_fit)
                            }
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_aspect_title),
                                subtitle = stringResource(R.string.settings_aspect_subtitle),
                                value = aspectLabel,
                                onClick = { activeDialog = ActiveDialog.ASPECT_RATIO },
                            )
                        }
                        item {
                            val boostLabel = if (audioBoost == 0) {
                                stringResource(R.string.player_audio_boost_off)
                            } else {
                                "+$audioBoost dB"
                            }
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_boost_title),
                                subtitle = stringResource(R.string.settings_boost_subtitle),
                                value = boostLabel,
                                onClick = { activeDialog = ActiveDialog.AUDIO_BOOST },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_seek_step_title),
                                subtitle = stringResource(R.string.settings_seek_step_subtitle),
                                value = stringResource(R.string.settings_seconds_value, seekStep),
                                onClick = { activeDialog = ActiveDialog.SEEK_STEP },
                            )
                        }
                    }

                    SettingsCategory.EPG_MAINTENANCE -> {
                        item {
                            val offsetLabel = if (epgOffset == 0) {
                                stringResource(R.string.settings_epg_offset_zero)
                            } else {
                                stringResource(R.string.settings_epg_offset_value, epgOffset)
                            }
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_epg_offset_title),
                                subtitle = stringResource(R.string.settings_epg_offset_subtitle),
                                value = offsetLabel,
                                onClick = { activeDialog = ActiveDialog.EPG_OFFSET },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_clear_cache_title),
                                subtitle = stringResource(R.string.settings_clear_cache_subtitle),
                                value = null,
                                onClick = { activeDialog = ActiveDialog.CONFIRM_CLEAR_CACHE },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_clear_history_title),
                                subtitle = stringResource(R.string.settings_clear_history_subtitle),
                                value = null,
                                onClick = { activeDialog = ActiveDialog.CONFIRM_CLEAR_HISTORY },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_reset_prefs_title),
                                subtitle = stringResource(R.string.settings_reset_prefs_subtitle),
                                value = null,
                                onClick = { activeDialog = ActiveDialog.CONFIRM_RESET_PREFS },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_diagnostics_title),
                                subtitle = stringResource(
                                    R.string.settings_diagnostics_value,
                                    BuildConfig.VERSION_NAME,
                                    catalogStats.channelsCount,
                                    catalogStats.vodsCount,
                                    catalogStats.seriesCount,
                                ),
                                value = "v${BuildConfig.VERSION_NAME}",
                                onClick = {},
                            )
                        }
                    }
                }
            }
        }

    SettingsDialogsHost(
        activeDialog = activeDialog,
        onDismiss = { activeDialog = null },
        viewModel = viewModel,
        appLanguage = appLanguage,
        systemLanguageDisplay = systemLanguageDisplay,
        liveFormat = liveFormat,
        userAgent = userAgent,
        bufferPreset = bufferPreset,
        httpTimeout = httpTimeout,
        audioLang = audioLang,
        subtitleLang = subtitleLang,
        videoDecoder = videoDecoder,
        aspectRatio = aspectRatio,
        audioBoost = audioBoost,
        seekStep = seekStep,
        epgOffset = epgOffset,
    )
}

@Composable
private fun SettingsCategoryCard(
    title: String,
    subtitle: String,
    badge: String,
    actionLabel: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val cardShape = RoundedCornerShape(18.dp)
    FocusableCard(
        onClick = onClick,
        shape = cardShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.16f),
                            SettingsCardBase,
                        ),
                    ),
                )
                .border(1.dp, accentColor.copy(alpha = 0.28f), cardShape)
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(accentColor.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.15f),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsOptionRow(
    title: String,
    subtitle: String,
    value: String?,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) IptvSurfaceElevated else IptvSurfaceVariant.copy(alpha = 0.75f))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) IptvFocusBorder else Color.White.copy(alpha = 0.08f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (value != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White.copy(alpha = 0.08f),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9EC5FF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsDialogsHost(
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
    }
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
private fun trackLanguageLabel(code: String?): String = when (code?.lowercase()) {
    "it", "ita" -> stringResource(R.string.settings_track_it)
    "en", "eng" -> stringResource(R.string.settings_track_en)
    "es", "spa" -> stringResource(R.string.settings_track_es)
    "fr", "fra", "fre" -> stringResource(R.string.settings_track_fr)
    "de", "deu", "ger" -> stringResource(R.string.settings_track_de)
    null -> stringResource(R.string.settings_track_auto)
    else -> code
}
