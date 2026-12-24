package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.GoogleAccountState
import com.example.ui.viewmodel.RestoreFlowState

@Composable
fun RestoreScreen(
    googleAccount: GoogleAccountState,
    restoreState: RestoreFlowState,
    onConnectGoogle: () -> Unit,
    onFetchManifest: (String) -> Unit,
    onToggleRestoreAll: (Boolean) -> Unit,
    onToggleAlbum: (String) -> Unit,
    onStartRestore: (String) -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalGlassPalette.current
    var recoveryKeyInput by remember { mutableStateOf("") }
    val isConnected = !googleAccount.email.isNullOrBlank()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        testTag = "restore_back_button"
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Cloud Recovery",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.onGlassSecondary
                        )
                        Text(
                            text = "Restore Vault",
                            style = MaterialTheme.typography.headlineMedium,
                            color = glass.onGlassPrimary
                        )
                    }
                }
            }

            // Step 1: Google Account
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassPillBadge(text = "Step 1", color = if (isConnected) glass.statusGood else glass.accentGlow)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Connect Google Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.onGlassPrimary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isConnected) {
                            "Signed in as ${googleAccount.email}"
                        } else {
                            "Sign in to the same Google account where your encrypted Glass Vault backup is stored."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.onGlassSecondary
                    )
                    if (!isConnected) {
                        Spacer(Modifier.height(12.dp))
                        GlassPrimaryButton(
                            text = "Connect Google Account",
                            icon = Icons.Default.CloudDone,
                            onClick = onConnectGoogle,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "restore_connect_google"
                        )
                    }
                }
            }

            // Step 2: Recovery Key
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassPillBadge(
                            text = "Step 2",
                            color = if (restoreState.manifest != null) glass.statusGood else glass.accentGlow
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Enter Recovery Key",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.onGlassPrimary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = recoveryKeyInput,
                        onValueChange = { recoveryKeyInput = it },
                        label = { Text("XXXX-XXXX-XXXX-XXXX-XXXX-XXXX") },
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = glass.statusWarn, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Glass Vault cannot recover your encrypted backups if the recovery key is lost.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.onGlassSecondary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    GlassPrimaryButton(
                        text = if (restoreState.isLoadingManifest) "Checking Drive…" else "Fetch Encrypted Backups",
                        icon = Icons.Default.CloudDownload,
                        loading = restoreState.isLoadingManifest,
                        enabled = recoveryKeyInput.isNotBlank() && !restoreState.isLoadingManifest,
                        onClick = { onFetchManifest(recoveryKeyInput) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "restore_fetch_manifest_button"
                    )
                }
            }

            // Error notice
            if (!restoreState.error.isNullOrBlank()) {
                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Text(
                            text = restoreState.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.statusError,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Step 3: Select Albums & Restore
            restoreState.manifest?.let { manifest ->
                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp), elevated = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassPillBadge(text = "Step 3", color = glass.accentGlow)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Select Content to Restore",
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.onGlassPrimary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Backup from ${manifest.deviceModel} • ${FormatUtils.formatDateTime(manifest.createdAt)} • ${manifest.items.size} items",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.onGlassSecondary
                        )
                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.chipFill)
                                .clickable { onToggleRestoreAll(true) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = restoreState.restoreAll,
                                onCheckedChange = { onToggleRestoreAll(it) }
                            )
                            Text(
                                text = "Restore all photos, videos & albums (${manifest.items.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.onGlassPrimary
                            )
                        }

                        if (manifest.albums.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            manifest.albums.forEach { album ->
                                val count = manifest.items.count { it.albumId == album.id }
                                val checked = restoreState.restoreAll || album.id in restoreState.selectedAlbumIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleAlbum(album.id) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { onToggleAlbum(album.id) }
                                    )
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = album.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.onGlassPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.onGlassSecondary
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        GlassPrimaryButton(
                            text = if (restoreState.isRestoring) "Decrypting & Restoring…" else "Decrypt & Restore Now",
                            icon = Icons.Default.CloudDownload,
                            loading = restoreState.isRestoring,
                            enabled = !restoreState.isRestoring && (restoreState.restoreAll || restoreState.selectedAlbumIds.isNotEmpty()),
                            onClick = { onStartRestore(recoveryKeyInput) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "restore_start_button"
                        )

                        AnimatedVisibility(visible = restoreState.isRestoring) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                Text(
                                    text = restoreState.stage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.accentGlow
                                )
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { restoreState.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                    color = glass.accentGlow,
                                    trackColor = glass.chipFill
                                )
                            }
                        }
                    }
                }
            }

            // Completion Card
            restoreState.completedResult?.let { summary ->
                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = glass.statusGood, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Restore Complete",
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.onGlassPrimary
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Restored ${summary.restoredMediaCount} items across ${summary.restoredAlbumsCount} albums (${summary.skippedDuplicates} duplicates skipped, ${summary.failedCount} failed).",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.onGlassSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        GlassSecondaryButton(
                            text = "Return to Vault",
                            onClick = onBack,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
