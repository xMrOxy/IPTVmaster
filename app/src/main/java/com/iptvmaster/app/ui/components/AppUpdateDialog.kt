package com.iptvmaster.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.iptvmaster.app.BuildConfig
import com.iptvmaster.app.R
import com.iptvmaster.app.core.update.AppUpdateInfo
import com.iptvmaster.app.core.update.AppUpdateManager
import com.iptvmaster.app.core.update.AppUpdateState
import com.iptvmaster.app.ui.theme.IptvPrimary
import com.iptvmaster.app.ui.theme.IptvPrimaryContainer
import java.io.File
import kotlinx.coroutines.delay

private val DialogSurfaceColor = Color(0xFF141C33)
private val DialogBorderColor = Color.White.copy(alpha = 0.14f)

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onStartDownload: (AppUpdateInfo) -> Unit,
    onSkipVersion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val primaryFocusRequester = remember { FocusRequester() }

    when (state) {
        is AppUpdateState.Available -> {
            LaunchedEffect(state.info.versionName) {
                delay(60L)
                runCatching { primaryFocusRequester.requestFocus() }
            }
            UpdateDialogShell(
                onDismissRequest = onDismiss,
                title = stringResource(R.string.update_available_title, state.info.versionName),
                badgeText = "v${BuildConfig.VERSION_NAME} → v${state.info.versionName}",
                body = {
                    val notes = state.info.releaseNotes.ifBlank {
                        stringResource(R.string.update_notes_empty)
                    }
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.82f),
                    )
                },
                actions = {
                    TextButton(onClick = { onSkipVersion(state.info.versionName) }) {
                        Text(stringResource(R.string.update_action_skip))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.update_action_later))
                    }
                    Button(
                        onClick = { onStartDownload(state.info) },
                        modifier = Modifier.focusRequester(primaryFocusRequester),
                    ) {
                        Text(stringResource(R.string.update_action_now))
                    }
                },
            )
        }

        is AppUpdateState.Downloading -> {
            val pct = (state.progress * 100f).toInt().coerceIn(0, 100)
            UpdateDialogShell(
                onDismissRequest = {},
                dismissOnBackPress = false,
                title = stringResource(R.string.update_downloading_title, state.info.versionName),
                badgeText = if (state.progress > 0f) "$pct%" else null,
                body = {
                    if (state.progress > 0f) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                },
                actions = {},
            )
        }

        is AppUpdateState.ReadyToInstall -> {
            var needsPermission by remember(state.apkFile) {
                mutableStateOf(!canInstallPackages(context))
            }
            var autoLaunched by remember(state.apkFile) { mutableStateOf(false) }
            val lifecycleOwner = LocalLifecycleOwner.current

            // Re-check install permission automatically when returning from Android Settings.
            DisposableEffect(lifecycleOwner, state.apkFile) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        needsPermission = !canInstallPackages(context)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(state.apkFile, needsPermission) {
                if (!needsPermission && !autoLaunched) {
                    autoLaunched = true
                    launchApkInstaller(context, state.apkFile)
                } else {
                    delay(60L)
                    runCatching { primaryFocusRequester.requestFocus() }
                }
            }

            UpdateDialogShell(
                onDismissRequest = onDismiss,
                title = stringResource(
                    if (needsPermission) R.string.update_permission_title
                    else R.string.update_ready_title,
                ),
                badgeText = "v${state.info.versionName}",
                body = {
                    Text(
                        text = stringResource(
                            if (needsPermission) R.string.update_permission_body
                            else R.string.update_ready_body,
                            state.info.versionName,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                },
                actions = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_close))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (needsPermission) {
                        OutlinedButton(
                            onClick = {
                                if (canInstallPackages(context)) {
                                    needsPermission = false
                                    launchApkInstaller(context, state.apkFile)
                                } else {
                                    openUnknownSourcesSettings(context)
                                }
                            },
                        ) {
                            Text(stringResource(R.string.update_install_action))
                        }
                        Button(
                            onClick = {
                                openUnknownSourcesSettings(context)
                                needsPermission = !canInstallPackages(context)
                            },
                            modifier = Modifier.focusRequester(primaryFocusRequester),
                        ) {
                            Text(stringResource(R.string.update_permission_action))
                        }
                    } else {
                        Button(
                            onClick = { launchApkInstaller(context, state.apkFile) },
                            modifier = Modifier.focusRequester(primaryFocusRequester),
                        ) {
                            Text(stringResource(R.string.update_install_action))
                        }
                    }
                },
            )
        }

        is AppUpdateState.Error -> {
            if (!state.isManual) return
            UpdateDialogShell(
                onDismissRequest = onDismiss,
                title = stringResource(R.string.update_error_title),
                badgeText = null,
                body = {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                },
                actions = {
                    Spacer(modifier = Modifier.weight(1f))
                    Button(onClick = onDismiss) {
                        Text(stringResource(R.string.action_close))
                    }
                },
            )
        }

        AppUpdateState.Idle,
        AppUpdateState.Checking,
        AppUpdateState.UpToDate,
        -> Unit
    }
}

@Composable
private fun UpdateDialogShell(
    onDismissRequest: () -> Unit,
    title: String,
    badgeText: String?,
    dismissOnBackPress: Boolean = true,
    body: @Composable () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnBackPress,
        ),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DialogSurfaceColor,
            border = BorderStroke(1.dp, DialogBorderColor),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .heightIn(max = 340.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = IptvPrimaryContainer,
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = IptvPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    body()
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

private fun canInstallPackages(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.packageManager.canRequestPackageInstalls()
    } else {
        true
    }
}

private fun launchApkInstaller(context: Context, apkFile: File) {
    runCatching {
        context.startActivity(AppUpdateManager.createInstallIntent(context, apkFile))
    }
}

private fun openUnknownSourcesSettings(context: Context) {
    val pkgUri = Uri.parse("package:${context.packageName}")
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkgUri)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    runCatching { context.startActivity(intent) }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
