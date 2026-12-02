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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.AppLanguage
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.core.common.systemDefaultLocale
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.ui.components.FocusableCard
import com.iptvmaster.app.ui.home.HomeViewModel
import com.iptvmaster.app.ui.theme.IptvFocusBorder
import com.iptvmaster.app.ui.theme.IptvFocusGlow
import com.iptvmaster.app.ui.theme.LocalSpacing
import kotlinx.coroutines.delay

private val SettingsBgTop = Color(0xFF0A0E1F)
private val SettingsBgBottom = Color(0xFF101830)
private val SettingsCardBase = Color(0xFF141C33)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSpeedTest: () -> Unit,
    onSwitchProfile: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val isTv = LocalIsTv.current
    val context = LocalContext.current
    val profile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    var showLanguageDialog by remember { mutableStateOf(false) }

    val systemLocale = remember(context) { context.systemDefaultLocale() }
    val systemLanguageDisplay = remember(systemLocale) {
        systemLocale.displayLanguage.replaceFirstChar { it.uppercase() }
    }
    val currentLanguageLabel = when (appLanguage) {
        AppLanguage.SYSTEM -> stringResource(R.string.settings_language_system, systemLanguageDisplay)
        else -> appLanguage.nativeLabel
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
                text = stringResource(R.string.settings_title),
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

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (isTv) 260.dp else 240.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                SettingsActionCard(
                    title = stringResource(R.string.settings_speedtest_title),
                    subtitle = stringResource(R.string.settings_speedtest_subtitle),
                    actionLabel = stringResource(R.string.settings_speedtest_action),
                    icon = Icons.Default.Speed,
                    accentColor = Color(0xFF1ED99A),
                    onClick = onOpenSpeedTest,
                )
            }
            item {
                val syncSubtitle = when (val st = syncState) {
                    is SyncState.InProgress -> st.stage
                    is SyncState.Error -> stringResource(R.string.settings_sync_error_subtitle)
                    else -> stringResource(R.string.settings_sync_subtitle)
                }
                SettingsActionCard(
                    title = stringResource(R.string.settings_sync_title),
                    subtitle = syncSubtitle,
                    actionLabel = if (syncState is SyncState.InProgress) {
                        stringResource(R.string.settings_sync_action_running)
                    } else {
                        stringResource(R.string.settings_sync_action)
                    },
                    icon = Icons.Default.Refresh,
                    accentColor = Color(0xFF4C8DFF),
                    onClick = viewModel::syncNow,
                )
            }
            item {
                val profileName = profile?.name ?: stringResource(R.string.settings_profile_none)
                SettingsActionCard(
                    title = stringResource(R.string.settings_profile_title),
                    subtitle = stringResource(R.string.settings_profile_subtitle, profileName),
                    actionLabel = stringResource(R.string.settings_profile_action),
                    icon = Icons.Default.SwitchAccount,
                    accentColor = Color(0xFFFFB74D),
                    onClick = onSwitchProfile,
                )
            }
            item {
                SettingsActionCard(
                    title = stringResource(R.string.settings_language_title),
                    subtitle = stringResource(R.string.settings_language_subtitle, currentLanguageLabel),
                    actionLabel = stringResource(R.string.settings_language_action),
                    icon = Icons.Default.Language,
                    accentColor = Color(0xFFB388FF),
                    onClick = { showLanguageDialog = true },
                )
            }
        }
    }

    if (showLanguageDialog) {
        LanguageSelectionDialog(
            selected = appLanguage,
            systemLanguageDisplay = systemLanguageDisplay,
            onSelect = { lang ->
                viewModel.setAppLanguage(lang)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
        )
    }
}

@Composable
private fun LanguageSelectionDialog(
    selected: AppLanguage,
    systemLanguageDisplay: String,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstOptionFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { firstOptionFocus.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppLanguage.entries.forEachIndexed { index, lang ->
                    val label = if (lang == AppLanguage.SYSTEM) {
                        stringResource(R.string.settings_language_system, systemLanguageDisplay)
                    } else {
                        lang.nativeLabel
                    }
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
                            .clickable { onSelect(lang) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == lang, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            var closeFocused by remember { mutableStateOf(false) }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .onFocusChanged { closeFocused = it.isFocused }
                    .then(
                        if (closeFocused) {
                            Modifier.border(2.dp, IptvFocusBorder, RoundedCornerShape(8.dp))
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun SettingsActionCard(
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
