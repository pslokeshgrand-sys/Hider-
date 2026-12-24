package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.local.BackupStatus
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaType
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPillBadge
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.util.FormatUtils
import java.io.File

@Composable
fun MediaViewerScreen(
    item: MediaItemEntity,
    loadPhotoBytes: suspend (MediaItemEntity) -> ByteArray,
    prepareVideoFile: suspend (MediaItemEntity) -> File,
    wipeTempFile: (File) -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val context = LocalContext.current

    var showDeleteDialog by remember { mutableStateOf(false) }
    var photoBytes by remember(item.id) { mutableStateOf<ByteArray?>(null) }
    var tempVideoFile by remember(item.id) { mutableStateOf<File?>(null) }
    var errorMessage by remember(item.id) { mutableStateOf<String?>(null) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(item.id) {
        errorMessage = null
        runCatching {
            if (item.mediaType == MediaType.VIDEO) {
                tempVideoFile = prepareVideoFile(item)
            } else {
                photoBytes = loadPhotoBytes(item)
            }
        }.onFailure {
            errorMessage = it.message ?: "Unable to decrypt media"
        }
    }

    val exoPlayer = remember(tempVideoFile) {
        tempVideoFile?.let { file ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(file.toUri()))
                prepare()
                playWhenReady = true
            }
        }
    }

    DisposableEffect(item.id, exoPlayer, tempVideoFile) {
        onDispose {
            exoPlayer?.release()
            tempVideoFile?.let { wipeTempFile(it) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF040E12))
    ) {
        // Content Area
        when {
            errorMessage != null -> {
                Text(
                    text = errorMessage.orEmpty(),
                    color = glass.statusError,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            }
            item.mediaType == MediaType.VIDEO -> {
                if (exoPlayer != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(
                        color = glass.accentGlow,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            else -> {
                val bitmap = remember(photoBytes) {
                    photoBytes?.let { bytes ->
                        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                    }
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = newScale
                                    if (newScale > 1f) {
                                        offsetX += pan.x
                                        offsetY += pan.y
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            }
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX,
                                translationY = offsetY
                            )
                    )
                } else {
                    CircularProgressIndicator(
                        color = glass.accentGlow,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }

        // Top Liquid Glass Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassCircleIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                tint = Color.White,
                testTag = "viewer_back_button"
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatBytes(item.sizeBytes)} • ${FormatUtils.formatShortDate(item.importedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
            if (item.backupStatus == BackupStatus.BACKED_UP) {
                GlassPillBadge(
                    text = "Cloud",
                    color = glass.statusGood,
                    icon = Icons.Default.CloudDone
                )
            }
        }

        // Bottom Action Capsule
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF0A242B).copy(alpha = 0.80f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(28.dp))
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onExport, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Default.Upload, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export", color = Color.White)
            }
            TextButton(onClick = { showDeleteDialog = true }, modifier = Modifier.height(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = glass.statusError, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete", color = glass.statusError)
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete permanently?") },
            text = { Text("This encrypted file will be overwritten and wiped from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDelete()
                }) {
                    Text("Wipe & Delete", color = glass.statusError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}
