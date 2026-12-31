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
import androidx.compose.foundation.layout.widthIn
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
import com.iptvmaster.app.core.common.LocalAppLocale
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.core.common.systemDefaultLocale
import com.iptvmaster.app.core.update.AppUpdateState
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

internal enum class ActiveDialog {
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
    EPG_REFRESH_INTERVAL,
    CONFIRM_CLEAR_CACHE,
    CONFIRM_CLEAR_HISTORY,
    CONFIRM_RESET_PREFS,
    CREDITS,
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCategory: (SettingsCategory) -> Unit,
) {
    val isTv = LocalIsTv.current
    val isTablet = LocalIsTablet.current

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
            columns = if (isTablet) {
                GridCells.Fixed(2)
            } else {
                GridCells.Adaptive(minSize = if (isTv) 280.dp else 240.dp)
            },
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isTablet) 20.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (isTablet) 20.dp else 16.dp),
            modifier = Modifier
                .then(
                    if (isTablet) Modifier.widthIn(max = 980.dp).align(Alignment.CenterHorizontally)
                    else Modifier,
                )
                .fillMaxSize(),
        ) {
            item {
                SettingsCategoryCard(
                    title = stringResource(R.string.settings_cat_general_title),
                    subtitle = stringResource(R.string.settings_cat_general_subtitle),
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
    val liveMiniPlayerOnBack by viewModel.liveMiniPlayerOnBack.collectAsStateWithLifecycle()
    val epgOffset by viewModel.epgTimeOffsetMinutes.collectAsStateWithLifecycle()
    val epgRefreshIntervalHours by viewModel.epgRefreshIntervalHours.collectAsStateWithLifecycle()
    val autoUpdateEnabled by viewModel.autoUpdateCheckEnabled.collectAsStateWithLifecycle()
    val autoSyncOnStartup by viewModel.autoSyncOnStartup.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val catalogStats by viewModel.catalogStats.collectAsStateWithLifecycle()
    val maintenanceStatus by viewModel.maintenanceStatus.collectAsStateWithLifecycle()

    val appLocale = LocalAppLocale.current
    val systemLocale = remember(context) { context.systemDefaultLocale() }
    val systemLanguageDisplay = remember(systemLocale, appLocale) {
        systemLocale.getDisplayLanguage(appLocale).replaceFirstChar { it.titlecase(appLocale) }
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

        val isTablet = LocalIsTablet.current
        LazyColumn(
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .then(
                    if (isTablet) Modifier.widthIn(max = 920.dp).align(Alignment.CenterHorizontally)
                    else Modifier,
                )
                .fillMaxWidth(),
        ) {
            when (category) {
                    SettingsCategory.GENERAL -> {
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
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_auto_sync_title),
                                subtitle = stringResource(R.string.settings_auto_sync_subtitle),
                                value = if (autoSyncOnStartup) stringResource(R.string.settings_on) else stringResource(R.string.settings_off),
                                onClick = { viewModel.setAutoSyncOnStartup(!autoSyncOnStartup) },
                            )
                        }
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
                            val refreshLabel = epgRefreshIntervalLabel(epgRefreshIntervalHours)
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_epg_refresh_title),
                                subtitle = stringResource(R.string.settings_epg_refresh_subtitle),
                                value = refreshLabel,
                                onClick = { activeDialog = ActiveDialog.EPG_REFRESH_INTERVAL },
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
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_live_mini_player_title),
                                subtitle = stringResource(R.string.settings_live_mini_player_subtitle),
                                value = if (liveMiniPlayerOnBack) stringResource(R.string.settings_on) else stringResource(R.string.settings_off),
                                onClick = { viewModel.setLiveMiniPlayerOnBack(!liveMiniPlayerOnBack) },
                            )
                        }
                    }

                    SettingsCategory.EPG_MAINTENANCE -> {
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_language_title),
                                subtitle = stringResource(R.string.settings_language_subtitle, currentLanguageLabel),
                                value = currentLanguageLabel,
                                onClick = { activeDialog = ActiveDialog.LANGUAGE },
                            )
                        }
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_auto_update_title),
                                subtitle = stringResource(R.string.settings_auto_update_subtitle),
                                value = if (autoUpdateEnabled) stringResource(R.string.settings_on) else stringResource(R.string.settings_off),
                                onClick = { viewModel.setAutoUpdateCheckEnabled(!autoUpdateEnabled) },
                            )
                        }
                        item {
                            val checkValue = when (val st = updateState) {
                                is AppUpdateState.Checking -> stringResource(R.string.settings_check_updates_checking)
                                is AppUpdateState.UpToDate -> stringResource(R.string.settings_check_updates_uptodate)
                                is AppUpdateState.Available -> stringResource(
                                    R.string.settings_check_updates_available,
                                    st.info.versionName,
                                )
                                else -> stringResource(R.string.settings_check_updates_action)
                            }
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_check_updates_title),
                                subtitle = stringResource(R.string.settings_check_updates_subtitle, BuildConfig.VERSION_NAME),
                                value = checkValue,
                                onClick = viewModel::checkForUpdatesNow,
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
                        item {
                            SettingsOptionRow(
                                title = stringResource(R.string.settings_credits_title),
                                subtitle = stringResource(R.string.settings_credits_subtitle),
                                value = null,
                                onClick = { activeDialog = ActiveDialog.CREDITS },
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
        epgRefreshIntervalHours = epgRefreshIntervalHours,
    )
}

@Composable
internal fun epgRefreshIntervalLabel(hours: Int): String = when (hours) {
    0 -> stringResource(R.string.settings_epg_refresh_always)
    -1 -> stringResource(R.string.settings_epg_refresh_never)
    else -> stringResource(R.string.settings_epg_refresh_hours, hours)
}

@Composable
private fun SettingsCategoryCard(
    title: String,
    subtitle: String,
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
