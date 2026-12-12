package com.iptvmaster.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.iptvmaster.app.BuildConfig
import com.iptvmaster.app.R
import com.iptvmaster.app.core.update.AppUpdateInfo
import com.iptvmaster.app.core.update.AppUpdateManager
import com.iptvmaster.app.core.update.AppUpdateState
import java.io.File
import kotlinx.coroutines.delay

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
            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(stringResource(R.string.update_available_title, state.info.versionName))
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.update_version_comparison,
                                BuildConfig.VERSION_NAME,
                                state.info.versionName,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val notes = state.info.releaseNotes.ifBlank {
                            stringResource(R.string.update_notes_empty)
                        }
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onStartDownload(state.info) },
                        modifier = Modifier.focusRequester(primaryFocusRequester),
                    ) {
                        Text(stringResource(R.string.update_action_now))
                    }
                },
                dismissButton = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.update_action_later))
                        }
                        TextButton(onClick = { onSkipVersion(state.info.versionName) }) {
                            Text(stringResource(R.string.update_action_skip))
                        }
                    }
                },
            )
        }

        is AppUpdateState.Downloading -> {
            val pct = (state.progress * 100f).toInt().coerceIn(0, 100)
            AlertDialog(
                onDismissRequest = {},
                title = { Text(stringResource(R.string.update_downloading_title, state.info.versionName)) },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.progress > 0f) {
                            LinearProgressIndicator(
                                progress = { state.progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                },
                confirmButton = {},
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

            AlertDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(
                        stringResource(
                            if (needsPermission) R.string.update_permission_title
                            else R.string.update_ready_title,
                        ),
                    )
                },
                text = {
                    Text(
                        text = stringResource(
                            if (needsPermission) R.string.update_permission_body
                            else R.string.update_ready_body,
                            state.info.versionName,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    if (needsPermission) {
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
                dismissButton = {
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
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.action_close))
                        }
                    }
                },
            )
        }

        is AppUpdateState.Error -> {
            if (!state.isManual) return
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.update_error_title)) },
                text = { Text(state.message) },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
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
