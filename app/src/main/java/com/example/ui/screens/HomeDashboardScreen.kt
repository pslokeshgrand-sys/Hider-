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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.BackupRecordEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaType
import com.example.ui.components.EncryptedThumbnailImage
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.util.FormatUtils
import com.example.ui.viewmodel.BackupProgressState
import com.example.ui.viewmodel.GoogleAccountState

@Composable
fun HomeDashboardScreen(
    displayName: String,
    photoCount: Int,
    videoCount: Int,
    totalStorageBytes: Long,
    recentMedia: List<MediaItemEntity>,
    googleAccount: GoogleAccountState,
    lastBackup: BackupRecordEntity?,
    backupProgress: BackupProgressState,
    isImporting: Boolean,
    thumbnailLoader: suspend (MediaItemEntity) -> ByteArray?,
    onQuickImport: () -> Unit,
    onQuickBackup: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenBackupTab: () -> Unit,
    onOpenMedia: (MediaItemEntity) -> Unit,
    onLockNow: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val previewShield = if (LocalInspectionMode.current) painterResource(R.drawable.img_vault_shield) else null

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Welcome back, $displayName",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.onGlassSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Glass Vault",
                            style = MaterialTheme.typography.displaySmall,
                            color = glass.onGlassPrimary
                        )
                    }
                    GlassCircleIconButton(
                        icon = Icons.Default.Lock,
                        contentDescription = "Lock vault now",
                        onClick = onLockNow,
                        testTag = "home_lock_button"
                    )
                }
            }

            // Hero Glass Shield Card
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp,
                    elevated = true,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            GlassPillBadge(
                                text = "AES-256-GCM",
                                color = glass.statusGood,
                                icon = Icons.Default.Shield
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = FormatUtils.formatBytes(totalStorageBytes),
                                style = MaterialTheme.typography.displaySmall,
                                color = glass.onGlassPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Encrypted vault storage • ${photoCount + videoCount} items",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.onGlassSecondary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .border(1.dp, glass.borderTopLeft.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                        ) {
                            AsyncImage(
                                model = R.drawable.img_vault_shield,
                                contentDescription = "Protected vault emblem",
                                placeholder = previewShield,
                                error = previewShield,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassPrimaryButton(
                            text = if (isImporting) "Encrypting…" else "Import",
                            icon = Icons.Default.AddPhotoAlternate,
                            loading = isImporting,
                            onClick = onQuickImport,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_import_button"
                        )
                        GlassSecondaryButton(
                            text = "Backup",
                            icon = Icons.Default.CloudUpload,
                            onClick = onQuickBackup,
                            modifier = Modifier.weight(1f),
                            testTag = "home_quick_backup_button"
                        )
                    }
                }
            }

            // Live Backup Progress Banner
            item {
                AnimatedVisibility(visible = backupProgress.isRunning) {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = null,
                                tint = glass.accentGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = backupProgress.stage.ifBlank { "Uploading encrypted backup…" },
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.onGlassPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { backupProgress.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = glass.accentGlow,
                            trackColor = glass.chipFill
                        )
                    }
                }
            }

            // Photos / Videos / Storage Stat Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatGlassTile(
                        icon = Icons.Default.Photo,
                        value = photoCount.toString(),
                        label = "Hidden Photos",
                        accent = glass.accentGlow,
                        onClick = onOpenVault,
                        modifier = Modifier.weight(1f)
                    )
                    StatGlassTile(
                        icon = Icons.Default.Videocam,
                        value = videoCount.toString(),
                        label = "Hidden Videos",
                        accent = Color(0xFF7DD3FC),
                        onClick = onOpenVault,
                        modifier = Modifier.weight(1f)
                    )
                    StatGlassTile(
                        icon = Icons.Default.Storage,
                        value = FormatUtils.formatBytes(totalStorageBytes).replace(" ", "\n"),
                        label = "Encrypted",
                        accent = glass.statusGood,
                        onClick = onOpenVault,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Cloud Backup Status Card
            item {
                val isConnected = !googleAccount.email.isNullOrBlank()
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenBackupTab,
                    contentPadding = PaddingValues(18.dp),
                    testTag = "home_cloud_status_card"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    (if (isConnected) glass.statusGood else glass.statusWarn).copy(alpha = 0.16f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = if (isConnected) glass.statusGood else glass.statusWarn,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Drive Backup",
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.onGlassPrimary
                            )
                            Text(
                                text = googleAccount.email ?: "Not connected • Tap to link account",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.onGlassSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        GlassPillBadge(
                            text = if (lastBackup != null) "Verified" else if (isConnected) "Ready" else "Setup",
                            color = if (lastBackup != null) glass.statusGood else glass.statusWarn
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(glass.subtleDivider)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (lastBackup?.completedAt != null) {
                                "Last backup: ${FormatUtils.formatShortDate(lastBackup.completedAt)}"
                            } else {
                                "No verified cloud backup yet"
                            },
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

            // Recent Imports Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Recent Imports",
                        style = MaterialTheme.typography.titleLarge,
                        color = glass.onGlassPrimary
                    )
                    TextButton(onClick = onOpenVault) {
                        Text(
                            text = "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.accentGlow
                        )
                    }
                }
            }

            // Recent Imports Horizontal Carousel or Empty State
            item {
                if (recentMedia.isEmpty()) {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onQuickImport,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val previewEmpty = if (LocalInspectionMode.current) {
                                painterResource(R.drawable.img_empty_vault)
                            } else null
                            AsyncImage(
                                model = R.drawable.img_empty_vault,
                                contentDescription = "Empty vault illustration",
                                placeholder = previewEmpty,
                                error = previewEmpty,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No private media yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.onGlassPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Tap Import to copy & encrypt photos or videos into your vault.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.onGlassSecondary
                                )
                            }
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentMedia.take(10), key = { it.id }) { item ->
                            Box(
                                modifier = Modifier
                                    .width(126.dp)
                                    .aspectRatio(0.84f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(1.dp, glass.borderTopLeft.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                                    .clickable { onOpenMedia(item) }
                            ) {
                                EncryptedThumbnailImage(
                                    item = item,
                                    loader = thumbnailLoader,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                                            )
                                        )
                                )
                                if (item.mediaType == MediaType.VIDEO) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.58f))
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = FormatUtils.formatDuration(item.durationMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatGlassTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = glass.onGlassPrimary,
            maxLines = 2
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = glass.onGlassSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
