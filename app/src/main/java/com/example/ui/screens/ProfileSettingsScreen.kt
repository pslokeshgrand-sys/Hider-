package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.preferences.BackupFrequency
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.VaultSettings
import com.example.ui.components.GlassNavRow
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassToggleRow
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.GoogleAccountState

@Composable
fun ProfileSettingsScreen(
    settings: VaultSettings,
    googleAccount: GoogleAccountState,
    photoCount: Int,
    videoCount: Int,
    totalStorageBytes: Long,
    biometricAvailable: Boolean,
    onChangeDisplayName: (String) -> Unit,
    onChangePin: (currentPin: String, newPin: String) -> Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    onSetAutoLockSeconds: (Int) -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onSetBackupFrequency: (BackupFrequency) -> Unit,
    onExportAll: () -> Unit,
    onOpenRestore: () -> Unit,
    onLockNow: () -> Unit
) {
    val glass = LocalGlassPalette.current
    var showNameDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showAutoLockDialog by remember { mutableStateOf(false) }
    var showFrequencyDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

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
                Text(
                    text = "Profile & Security",
                    style = MaterialTheme.typography.displaySmall,
                    color = glass.onGlassPrimary
                )
            }

            // Profile Header Card
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(glass.accentGlow.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = glass.accentGlow,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = glass.onGlassPrimary
                            )
                            Text(
                                text = googleAccount.email ?: "Local encrypted vault only",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.onGlassSecondary
                            )
                        }
                        IconButton(onClick = { showNameDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit profile name", tint = glass.onGlassSecondary)
                        }
                    }
                }
            }

            // Security Section
            item {
                SectionLabel("Security")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    GlassNavRow(
                        icon = Icons.Default.Password,
                        title = "Change 6-Digit PIN",
                        subtitle = "Re-hash with PBKDF2-HMAC-SHA256",
                        onClick = { showChangePinDialog = true },
                        testTag = "settings_change_pin"
                    )
                    GlassDivider()
                    GlassToggleRow(
                        icon = Icons.Default.Fingerprint,
                        title = "Biometric Unlock",
                        subtitle = if (biometricAvailable) "Use fingerprint or face to unlock" else "No biometric hardware enrolled",
                        checked = settings.biometricEnabled && biometricAvailable,
                        enabled = biometricAvailable,
                        onCheckedChange = onToggleBiometric,
                        testTag = "settings_biometric_toggle"
                    )
                    GlassDivider()
                    GlassNavRow(
                        icon = Icons.Default.Timer,
                        title = "Auto-Lock Timeout",
                        subtitle = FormatUtils.autoLockLabel(settings.autoLockSeconds),
                        onClick = { showAutoLockDialog = true },
                        testTag = "settings_autolock"
                    )
                    GlassDivider()
                    GlassToggleRow(
                        icon = Icons.Default.Screenshot,
                        title = "Screenshot Protection",
                        subtitle = "Block screenshots, previews & screen mirroring (FLAG_SECURE)",
                        checked = settings.screenshotProtection,
                        onCheckedChange = onToggleScreenshotProtection,
                        testTag = "settings_screenshot_toggle"
                    )
                    GlassDivider()
                    GlassNavRow(
                        icon = Icons.Default.Lock,
                        title = "Lock Vault Now",
                        subtitle = "Clear active session key from memory",
                        onClick = onLockNow,
                        tint = glass.statusWarn,
                        testTag = "settings_lock_now"
                    )
                }
            }

            // Appearance & Cloud Section
            item {
                SectionLabel("Appearance & Backup")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    GlassNavRow(
                        icon = Icons.Default.DarkMode,
                        title = "Theme Mode",
                        subtitle = settings.themeMode.name.lowercase().replaceFirstChar { it.uppercase() },
                        onClick = { showThemeDialog = true },
                        testTag = "settings_theme_mode"
                    )
                    GlassDivider()
                    GlassToggleRow(
                        icon = Icons.Default.CloudSync,
                        title = "Automatic Cloud Backup",
                        subtitle = if (googleAccount.email != null) "Upload encrypted snapshots via WorkManager" else "Connect Google account in Backup tab first",
                        checked = settings.autoBackupEnabled,
                        enabled = googleAccount.email != null,
                        onCheckedChange = onToggleAutoBackup
                    )
                    GlassDivider()
                    GlassNavRow(
                        icon = Icons.Default.Schedule,
                        title = "Backup Frequency",
                        subtitle = settings.backupFrequency.label,
                        onClick = { showFrequencyDialog = true }
                    )
                }
            }

            // Storage & Data
            item {
                SectionLabel("Storage & Data")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.accentGlow.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Encrypted Vault Usage", style = MaterialTheme.typography.titleSmall, color = glass.onGlassPrimary)
                            Text(
                                "$photoCount photos • $videoCount videos",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.onGlassSecondary
                            )
                        }
                        GlassPillBadge(text = FormatUtils.formatBytes(totalStorageBytes), color = glass.accentGlow)
                    }
                    GlassDivider()
                    GlassNavRow(
                        icon = Icons.Default.Upload,
                        title = "Export All Media",
                        subtitle = "Decrypt and copy back to device gallery",
                        onClick = onExportAll,
                        testTag = "settings_export_all"
                    )
                    GlassDivider()
                    GlassNavRow(
                        icon = Icons.Default.CloudDownload,
                        title = "Restore Backup",
                        subtitle = "Download & decrypt from Google Drive",
                        onClick = onOpenRestore,
                        testTag = "settings_restore_backup"
                    )
                }
            }

            // About & Privacy
            item {
                SectionLabel("Legal & Info")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    GlassNavRow(
                        icon = Icons.Default.Policy,
                        title = "Privacy Policy",
                        subtitle = "Zero-knowledge storage & OAuth data policy",
                        onClick = { showPrivacyDialog = true }
                    )
                    GlassDivider()
                    GlassNavRow(
                        icon = Icons.Default.Info,
                        title = "About Glass Vault",
                        subtitle = "Version 1.0.0 • Android Keystore AES-256-GCM",
                        onClick = { showAboutDialog = true }
                    )
                }
            }
        }
    }

    if (showNameDialog) {
        var name by remember { mutableStateOf(settings.displayName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Display Name") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    onChangeDisplayName(name)
                    showNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showChangePinDialog) {
        var current by remember { mutableStateOf("") }
        var next by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("Change 6-Digit PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = current,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) current = it },
                        label = { Text("Current PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = next,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) next = it },
                        label = { Text("New 6-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (error != null) {
                        Text(error.orEmpty(), color = glass.statusError, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = current.length == 6 && next.length == 6,
                    onClick = {
                        if (onChangePin(current, next)) {
                            showChangePinDialog = false
                        } else {
                            error = "Current PIN is incorrect."
                        }
                    }
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAutoLockDialog) {
        val options = listOf(0, 15, 30, 60, 300)
        AlertDialog(
            onDismissRequest = { showAutoLockDialog = false },
            title = { Text("Auto-Lock Timeout") },
            text = {
                Column {
                    options.forEach { sec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetAutoLockSeconds(sec)
                                    showAutoLockDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.autoLockSeconds == sec, onClick = {
                                onSetAutoLockSeconds(sec)
                                showAutoLockDialog = false
                            })
                            Spacer(Modifier.width(8.dp))
                            Text(FormatUtils.autoLockLabel(sec))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAutoLockDialog = false }) { Text("Close") } }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Appearance") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.themeMode == mode, onClick = {
                                onSetThemeMode(mode)
                                showThemeDialog = false
                            })
                            Spacer(Modifier.width(8.dp))
                            Text(mode.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } }
        )
    }

    if (showFrequencyDialog) {
        AlertDialog(
            onDismissRequest = { showFrequencyDialog = false },
            title = { Text("Backup Frequency") },
            text = {
                Column {
                    BackupFrequency.entries.forEach { freq ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetBackupFrequency(freq)
                                    showFrequencyDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.backupFrequency == freq, onClick = {
                                onSetBackupFrequency(freq)
                                showFrequencyDialog = false
                            })
                            Spacer(Modifier.width(8.dp))
                            Text(freq.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFrequencyDialog = false }) { Text("Close") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy") },
            text = {
                Text(
                    "Glass Vault stores all imported media encrypted with AES-256-GCM inside private app storage protected by the Android Keystore. " +
                        "PINs are hashed with PBKDF2-HMAC-SHA256 and never stored in plaintext. " +
                        "Optional Google Drive backups use official Google OAuth with the restricted drive.appdata scope, encrypting every file on-device with your recovery key before upload. " +
                        "Glass Vault collects zero analytics, zero advertising identifiers, and never accesses your Gmail password."
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Glass Vault") },
            text = {
                Text(
                    "Glass Vault v1.0.0\n\n" +
                        "Premium private photo and video vault featuring Liquid Glass UI, chunked AES-256-GCM authenticated encryption, Android Keystore key wrapping, BiometricPrompt lock, and zero-knowledge Google Drive backup & restore."
                )
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    val glass = LocalGlassPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = glass.onGlassPrimary,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun GlassDivider() {
    val glass = LocalGlassPalette.current
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(glass.subtleDivider))
}
