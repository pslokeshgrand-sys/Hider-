package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BackupRecordEntity
import com.example.data.local.BackupStatus
import com.example.data.preferences.VaultSettings
import com.example.ui.components.GlassNavRow
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassToggleRow
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoFontFamily
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.BackupProgressState
import com.example.ui.viewmodel.GoogleAccountState

@Composable
fun BackupScreen(
    googleAccount: GoogleAccountState,
    settings: VaultSettings,
    lastBackup: BackupRecordEntity?,
    backupHistory: List<BackupRecordEntity>,
    backupProgress: BackupProgressState,
    recoveryKeyProvider: () -> String,
    onConnectGoogle: () -> Unit,
    onDisconnectGoogle: () -> Unit,
    onBackupNow: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onOpenRestore: () -> Unit,
    onMessage: (String) -> Unit
) {
    val glass = LocalGlassPalette.current
    val clipboard = LocalClipboardManager.current
    var showRecoveryKey by remember { mutableStateOf(false) }
    val recoveryKey = remember(showRecoveryKey) { if (showRecoveryKey) recoveryKeyProvider() else "" }
    val isConnected = !googleAccount.email.isNullOrBlank()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Zero-Knowledge Sync",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.onGlassSecondary
                    )
                    Text(
                        text = "Cloud Backup",
                        style = MaterialTheme.typography.displaySmall,
                        color = glass.onGlassPrimary
                    )
                }
            }

            // OAuth Setup Notice if client ID is missing
            if (!googleAccount.isOAuthConfigured) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = glass.statusWarn,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Google OAuth Setup Required",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.onGlassPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Add your Google Cloud OAuth 2.0 Web Client ID as GOOGLE_OAUTH_CLIENT_ID in Secrets (or google_oauth_web_client_id in strings.xml) to enable real Google Sign-In and Google Drive uploads. Glass Vault never asks for your Gmail password.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.onGlassSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Google Account Card
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (isConnected) glass.statusGood else glass.chipFill).copy(alpha = 0.2f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isConnected) Icons.Default.AccountCircle else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = if (isConnected) glass.statusGood else glass.onGlassSecondary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isConnected) (googleAccount.displayName ?: "Google Account") else "Not Connected",
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.onGlassPrimary
                            )
                            Text(
                                text = googleAccount.email ?: "Connect via official Google OAuth",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.onGlassSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isConnected) {
                            GlassPillBadge(text = "Linked", color = glass.statusGood)
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    if (isConnected) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            GlassPrimaryButton(
                                text = if (backupProgress.isRunning) "Uploading…" else "Backup Now",
                                icon = Icons.Default.CloudUpload,
                                loading = backupProgress.isRunning,
                                onClick = onBackupNow,
                                modifier = Modifier.weight(1f),
                                testTag = "backup_now_button"
                            )
                            GlassSecondaryButton(
                                text = "Disconnect",
                                onClick = onDisconnectGoogle,
                                tint = glass.statusError,
                                testTag = "disconnect_google_button"
                            )
                        }
                    } else {
                        GlassPrimaryButton(
                            text = "Connect Google Account",
                            icon = Icons.Default.CloudDone,
                            onClick = onConnectGoogle,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "connect_google_button"
                        )
                    }

                    AnimatedVisibility(visible = backupProgress.isRunning) {
                        Column(modifier = Modifier.padding(top = 14.dp)) {
                            Text(
                                text = backupProgress.stage,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.accentGlow
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { backupProgress.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                color = glass.accentGlow,
                                trackColor = glass.chipFill
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(glass.subtleDivider))
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = lastBackup?.completedAt?.let {
                                "Last verified: ${FormatUtils.formatShortDate(it)}"
                            } ?: "Last verified: Never",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.onGlassSecondary
                        )
                        if (lastBackup != null) {
                            Text(
                                text = FormatUtils.formatBytes(lastBackup.totalBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentGlow
                            )
                        }
                    }
                }
            }

            // Backup Options Card
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    GlassToggleRow(
                        icon = Icons.Default.Schedule,
                        title = "Automatic Cloud Backup",
                        subtitle = "Schedule encrypted uploads (${settings.backupFrequency.label})",
                        checked = settings.autoBackupEnabled,
                        enabled = isConnected,
                        onCheckedChange = onToggleAutoBackup,
                        testTag = "toggle_auto_backup"
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(glass.subtleDivider))
                    GlassToggleRow(
                        icon = Icons.Default.Wifi,
                        title = "Wi-Fi Only",
                        subtitle = "Avoid mobile data charges during uploads",
                        checked = settings.backupWifiOnly,
                        onCheckedChange = onToggleWifiOnly,
                        testTag = "toggle_wifi_only"
                    )
                }
            }

            // Recovery Key Card
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Encryption Recovery Key",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.onGlassPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showRecoveryKey = !showRecoveryKey }) {
                            Icon(
                                imageVector = if (showRecoveryKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showRecoveryKey) "Hide recovery key" else "Reveal recovery key",
                                tint = glass.onGlassSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.chipFill)
                            .border(1.dp, glass.subtleDivider, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (showRecoveryKey) recoveryKey else "••••-••••-••••-••••-••••-••••",
                            fontFamily = MonoFontFamily,
                            fontSize = 14.sp,
                            color = if (showRecoveryKey) glass.accentGlow else glass.onGlassSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = glass.statusWarn, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "All media is encrypted on-device before upload. Losing your recovery key may make encrypted backups permanently unrecoverable.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.onGlassSecondary
                        )
                    }
                    if (showRecoveryKey) {
                        Spacer(Modifier.height(10.dp))
                        GlassSecondaryButton(
                            text = "Copy Key",
                            icon = Icons.Default.ContentCopy,
                            onClick = {
                                clipboard.setText(AnnotatedString(recoveryKey))
                                onMessage("Recovery key copied")
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Restore Entry Card
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    GlassNavRow(
                        icon = Icons.Default.CloudDownload,
                        title = "Restore from Google Drive",
                        subtitle = "Decrypt and rebuild albums after reinstalling",
                        onClick = onOpenRestore,
                        testTag = "open_restore_screen_row"
                    )
                }
            }

            // Backup History
            item {
                Text(
                    text = "Backup History",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.onGlassPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (backupHistory.isEmpty()) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Text(
                            text = "No cloud backup attempts recorded yet. Once Drive confirms an upload, verified snapshots appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.onGlassSecondary
                        )
                    }
                }
            } else {
                items(backupHistory, key = { it.id }) { record ->
                    BackupHistoryRowCard(record)
                }
            }
        }
    }
}

@Composable
private fun BackupHistoryRowCard(record: BackupRecordEntity) {
    val glass = LocalGlassPalette.current
    val ok = record.status == BackupStatus.BACKED_UP
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Error,
                contentDescription = null,
                tint = if (ok) glass.statusGood else glass.statusError,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (ok) "Verified Backup" else "Backup Failed",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.onGlassPrimary
                )
                Text(
                    text = FormatUtils.formatDateTime(record.completedAt ?: record.startedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.onGlassSecondary
                )
                if (!record.errorMessage.isNullOrBlank()) {
                    Text(
                        text = record.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.statusError
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FormatUtils.formatBytes(record.totalBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentGlow
                )
                Text(
                    text = "${record.uploadedCount}↑ ${record.skippedDuplicateCount}=",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.onGlassSecondary
                )
            }
        }
    }
}
