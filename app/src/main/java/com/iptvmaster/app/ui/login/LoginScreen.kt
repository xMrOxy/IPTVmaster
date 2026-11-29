package com.iptvmaster.app.ui.login

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.domain.model.Profile
import com.iptvmaster.app.domain.model.SyncState
import com.iptvmaster.app.ui.components.FocusableCard
import com.iptvmaster.app.ui.theme.IptvError
import com.iptvmaster.app.ui.theme.IptvFocusBorder
import com.iptvmaster.app.ui.theme.IptvPrimary
import com.iptvmaster.app.ui.theme.IptvPrimaryContainer
import com.iptvmaster.app.ui.theme.LocalSpacing

@Composable
fun LoginScreen(
    canNavigateBack: Boolean = false,
    onBack: () -> Unit = {},
    onNavigateHome: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val spacing = LocalSpacing.current
    val isTv = LocalIsTv.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isWide = isTv || screenWidthDp >= 600

    LaunchedEffect(Unit) {
        viewModel.navigateHome.collect {
            onNavigateHome()
        }
    }

    if (isWide) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (canNavigateBack) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Indietro",
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.LiveTv,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = "IPTVmaster",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "• Open Source IPTV Player (Xtream Codes & M3U)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (profiles.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xl),
                        verticalAlignment = Alignment.Top,
                    ) {
                        SavedProfilesSection(
                            profiles = profiles,
                            onSelect = viewModel::selectProfile,
                            onDelete = viewModel::deleteProfile,
                            isWide = true,
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(max = 380.dp),
                        )
                        AddProfileForm(
                            uiState = uiState,
                            syncState = syncState,
                            isWide = true,
                            viewModel = viewModel,
                            modifier = Modifier.weight(1.1f),
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    AddProfileForm(
                        uiState = uiState,
                        syncState = syncState,
                        isWide = true,
                        viewModel = viewModel,
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (canNavigateBack) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.CenterStart),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Indietro",
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Default.LiveTv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.height(48.dp),
            )
            Spacer(modifier = Modifier.height(spacing.sm))
            Text(
                text = "IPTVmaster",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Open Source IPTV Player (Xtream Codes & M3U)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(spacing.lg))

            if (profiles.isNotEmpty()) {
                SavedProfilesSection(
                    profiles = profiles,
                    onSelect = viewModel::selectProfile,
                    onDelete = viewModel::deleteProfile,
                    isWide = false,
                    modifier = Modifier.widthIn(max = 640.dp),
                )
                Spacer(modifier = Modifier.height(spacing.lg))
            }

            AddProfileForm(
                uiState = uiState,
                syncState = syncState,
                isWide = false,
                viewModel = viewModel,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AddProfileForm(
    uiState: LoginUiState,
    syncState: SyncState,
    isWide: Boolean,
    viewModel: LoginViewModel,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (isWide) spacing.sm else spacing.md),
    ) {
        Text(
            text = "Aggiungi nuovo profilo",
            style = MaterialTheme.typography.titleLarge,
        )

        var xtreamChipFocused by remember { mutableStateOf(false) }
        var m3uChipFocused by remember { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            FilterChip(
                selected = uiState.mode == LoginMode.XTREAM,
                onClick = { viewModel.setMode(LoginMode.XTREAM) },
                label = {
                    Text(
                        text = "Xtream Codes API",
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                border = if (xtreamChipFocused) {
                    FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = uiState.mode == LoginMode.XTREAM,
                        borderColor = IptvFocusBorder,
                        selectedBorderColor = IptvFocusBorder,
                        borderWidth = 2.dp,
                        selectedBorderWidth = 2.dp,
                    )
                } else {
                    FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = uiState.mode == LoginMode.XTREAM,
                    )
                },
                modifier = Modifier.onFocusChanged { xtreamChipFocused = it.isFocused },
            )
            FilterChip(
                selected = uiState.mode == LoginMode.M3U,
                onClick = { viewModel.setMode(LoginMode.M3U) },
                label = {
                    Text(
                        text = "Playlist M3U / M3U8",
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                border = if (m3uChipFocused) {
                    FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = uiState.mode == LoginMode.M3U,
                        borderColor = IptvFocusBorder,
                        selectedBorderColor = IptvFocusBorder,
                        borderWidth = 2.dp,
                        selectedBorderWidth = 2.dp,
                    )
                } else {
                    FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = uiState.mode == LoginMode.M3U,
                    )
                },
                modifier = Modifier.onFocusChanged { m3uChipFocused = it.isFocused },
            )
        }

        OutlinedTextField(
            value = uiState.profileName,
            onValueChange = viewModel::updateProfileName,
            label = { Text("Nome profilo (es. Casa, TV)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (uiState.mode == LoginMode.XTREAM) {
            OutlinedTextField(
                value = uiState.serverUrl,
                onValueChange = viewModel::updateServerUrl,
                label = { Text("Server URL (es. https://example.com)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    OutlinedTextField(
                        value = uiState.username,
                        onValueChange = viewModel::updateUsername,
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = uiState.password,
                        onValueChange = viewModel::updatePassword,
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                OutlinedTextField(
                    value = uiState.username,
                    onValueChange = viewModel::updateUsername,
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = uiState.password,
                    onValueChange = viewModel::updatePassword,
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            OutlinedTextField(
                value = uiState.m3uUrl,
                onValueChange = viewModel::updateM3uUrl,
                label = { Text("URL Playlist M3U / M3U8") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = uiState.xmltvUrl,
                onValueChange = viewModel::updateXmltvUrl,
                label = { Text("URL EPG XMLTV (opzionale)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        if (uiState.isLoading) {
            val syncLabel = when (val s = syncState) {
                is SyncState.InProgress -> s.stage
                else -> "Connessione e sincronizzazione in corso..."
            }
            val progress = (syncState as? SyncState.InProgress)?.progress
            Text(
                text = syncLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        var submitFocused by remember { mutableStateOf(false) }
        val submitScale by animateFloatAsState(
            targetValue = if (submitFocused) 1.02f else 1f,
            label = "submitButtonScale",
        )
        Button(
            onClick = viewModel::submit,
            enabled = !uiState.isLoading,
            border = if (submitFocused) BorderStroke(2.5.dp, IptvFocusBorder) else null,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (submitFocused) IptvPrimary else IptvPrimaryContainer,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .graphicsLayer {
                    scaleX = submitScale
                    scaleY = submitScale
                }
                .onFocusChanged { submitFocused = it.isFocused },
        ) {
            Text(
                text = if (uiState.isLoading) "Sincronizzazione..." else "Accedi e Sincronizza",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@Composable
private fun SavedProfilesSection(
    profiles: List<Profile>,
    onSelect: (Profile) -> Unit,
    onDelete: (Long) -> Unit,
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    var profilePendingDelete by remember { mutableStateOf<Profile?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
    ) {
        Text(
            text = "Profili salvati",
            style = MaterialTheme.typography.titleLarge,
        )
        LazyColumn(
            modifier = if (isWide) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
                    .fillMaxWidth()
                    .height((profiles.size.coerceAtMost(4) * 76).dp)
            },
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
        ) {
            items(profiles, key = { it.id }) { profile ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FocusableCard(
                        onClick = { onSelect(profile) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = LocalSpacing.current.md,
                                    vertical = LocalSpacing.current.sm,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm),
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${profile.type.name} • ${profile.serverUrl.ifBlank { profile.m3uUrl }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    FocusableCard(
                        onClick = { profilePendingDelete = profile },
                        contentDescription = "Elimina profilo ${profile.name}",
                        modifier = Modifier.size(52.dp),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Elimina profilo",
                                tint = IptvError,
                            )
                        }
                    }
                }
            }
        }
    }

    val targetDelete = profilePendingDelete
    if (targetDelete != null) {
        AlertDialog(
            onDismissRequest = { profilePendingDelete = null },
            title = { Text("Elimina profilo") },
            text = {
                Text("Vuoi eliminare il profilo \"${targetDelete.name}\"? Tutti i dati sincronizzati verranno rimossi.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(targetDelete.id)
                        profilePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IptvError,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Elimina")
                }
            },
            dismissButton = {
                TextButton(onClick = { profilePendingDelete = null }) {
                    Text("Annulla")
                }
            },
        )
    }
}
