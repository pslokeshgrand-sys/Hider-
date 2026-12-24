package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AlbumEntity
import com.example.data.local.BackupStatus
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaType
import com.example.data.preferences.AlbumSortOrder
import com.example.ui.components.EncryptedThumbnailImage
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSearchBar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.util.FormatUtils

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultScreen(
    albums: List<AlbumEntity>,
    mediaItems: List<MediaItemEntity>,
    sortOrder: AlbumSortOrder,
    isImporting: Boolean,
    thumbnailLoader: suspend (MediaItemEntity) -> ByteArray?,
    onImportMedia: (targetAlbumId: String?) -> Unit,
    onOpenMedia: (MediaItemEntity) -> Unit,
    onOpenAlbum: (AlbumEntity) -> Unit,
    onCreateAlbum: (String) -> Unit,
    onRenameAlbum: (String, String) -> Unit,
    onDeleteAlbum: (String) -> Unit,
    onMoveItems: (List<String>, String?) -> Unit,
    onExportItems: (List<String>) -> Unit,
    onDeleteItems: (List<String>) -> Unit,
    onChangeSortOrder: (AlbumSortOrder) -> Unit,
    activeAlbum: AlbumEntity? = null,
    onBack: (() -> Unit)? = null
) {
    val glass = LocalGlassPalette.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) } // 0 = All Media, 1 = Albums
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreateAlbumDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AlbumEntity?>(null) }
    var deleteAlbumTarget by remember { mutableStateOf<AlbumEntity?>(null) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    val inSelectionMode = selectedIds.isNotEmpty()
    val filteredMedia = remember(mediaItems, searchQuery, sortOrder, activeAlbum) {
        val scoped = if (activeAlbum != null) mediaItems.filter { it.albumId == activeAlbum.id } else mediaItems
        val searched = if (searchQuery.isBlank()) scoped else {
            scoped.filter { it.displayName.contains(searchQuery, ignoreCase = true) }
        }
        when (sortOrder) {
            AlbumSortOrder.RECENT -> searched.sortedByDescending { it.importedAt }
            AlbumSortOrder.NAME_ASC -> searched.sortedBy { it.displayName.lowercase() }
            AlbumSortOrder.NAME_DESC -> searched.sortedByDescending { it.displayName.lowercase() }
        }
    }

    val filteredAlbums = remember(albums, searchQuery, sortOrder) {
        val searched = if (searchQuery.isBlank()) albums else {
            albums.filter { it.name.contains(searchQuery, ignoreCase = true) }
        }
        when (sortOrder) {
            AlbumSortOrder.RECENT -> searched.sortedByDescending { it.updatedAt }
            AlbumSortOrder.NAME_ASC -> searched.sortedBy { it.name.lowercase() }
            AlbumSortOrder.NAME_DESC -> searched.sortedByDescending { it.name.lowercase() }
        }
    }

    val albumCounts = remember(mediaItems) {
        mediaItems.groupingBy { it.albumId }.eachCount()
    }
    val albumCovers = remember(mediaItems) {
        mediaItems.filter { it.albumId != null }.groupBy { it.albumId }.mapValues { it.value.firstOrNull() }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeAlbum != null && onBack != null) {
                    GlassCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        testTag = "album_back_button"
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (inSelectionMode) "${selectedIds.size} selected" else (activeAlbum?.name ?: "Private Vault"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.onGlassPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeAlbum != null && !inSelectionMode) {
                        Text(
                            text = "${filteredMedia.size} encrypted items",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.onGlassSecondary
                        )
                    }
                }

                if (inSelectionMode) {
                    GlassCircleIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Clear selection",
                        onClick = { selectedIds = emptySet() },
                        testTag = "vault_clear_selection"
                    )
                } else {
                    Box {
                        GlassCircleIconButton(
                            icon = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort order",
                            onClick = { showSortMenu = true },
                            testTag = "vault_sort_button"
                        )
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Most Recent") },
                                onClick = {
                                    onChangeSortOrder(AlbumSortOrder.RECENT)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Name (A–Z)") },
                                onClick = {
                                    onChangeSortOrder(AlbumSortOrder.NAME_ASC)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Name (Z–A)") },
                                onClick = {
                                    onChangeSortOrder(AlbumSortOrder.NAME_DESC)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    GlassCircleIconButton(
                        icon = if (selectedTab == 1 && activeAlbum == null) Icons.Default.CreateNewFolder else Icons.Default.AddPhotoAlternate,
                        contentDescription = if (selectedTab == 1 && activeAlbum == null) "Create album" else "Import media",
                        onClick = {
                            if (selectedTab == 1 && activeAlbum == null) showCreateAlbumDialog = true
                            else onImportMedia(activeAlbum?.id)
                        },
                        tint = glass.accentGlow,
                        testTag = "vault_primary_action_button"
                    )
                }
            }

            // Multi-select action bar
            AnimatedVisibility(visible = inSelectionMode) {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TextButton(onClick = { showMoveDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Move", color = glass.onGlassPrimary)
                        }
                        TextButton(
                            onClick = {
                                onExportItems(selectedIds.toList())
                                selectedIds = emptySet()
                            }
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export", color = glass.onGlassPrimary)
                        }
                        TextButton(onClick = { showDeleteConfirmDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = glass.statusError, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete", color = glass.statusError)
                        }
                    }
                }
            }

            // Search bar
            GlassSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = if (selectedTab == 1 && activeAlbum == null) "Search private albums" else "Search encrypted media",
                leadingIcon = Icons.Default.Search,
                trailing = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = glass.onGlassSecondary)
                        }
                    }
                },
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            // Segmented Tabs (only on root Vault)
            if (activeAlbum == null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.cardFillBottom)
                        .border(1.dp, glass.subtleDivider, RoundedCornerShape(18.dp))
                        .padding(4.dp)
                ) {
                    listOf("All Media (${mediaItems.size})", "Albums (${albums.size})").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("vault_tab_$idx")
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) glass.navActivePill else Color.Transparent)
                                .clickable {
                                    selectedTab = idx
                                    selectedIds = emptySet()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) glass.accentGlow else glass.onGlassSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Grid Content
            if (selectedTab == 0 || activeAlbum != null) {
                if (filteredMedia.isEmpty()) {
                    VaultEmptyState(
                        title = if (searchQuery.isNotBlank()) "No matching media" else "Your vault is empty",
                        subtitle = if (searchQuery.isNotBlank()) {
                            "Try a different filename search."
                        } else {
                            "Import photos or videos from your phone gallery. They are immediately encrypted with AES-256-GCM."
                        },
                        actionLabel = if (isImporting) "Encrypting…" else "Import Photos & Videos",
                        loading = isImporting,
                        onAction = { onImportMedia(activeAlbum?.id) }
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 110.dp),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredMedia, key = { it.id }) { item ->
                            val isSelected = item.id in selectedIds
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) glass.accentGlow else glass.borderTopLeft.copy(alpha = 0.30f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (inSelectionMode) {
                                                selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                            } else {
                                                onOpenMedia(item)
                                            }
                                        },
                                        onLongClick = {
                                            selectedIds = selectedIds + item.id
                                        }
                                    )
                            ) {
                                EncryptedThumbnailImage(
                                    item = item,
                                    loader = thumbnailLoader,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (item.mediaType == MediaType.VIDEO) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.62f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Video", tint = Color.White, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = FormatUtils.formatDuration(item.durationMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                if (item.backupStatus == BackupStatus.BACKED_UP && !isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDone,
                                            contentDescription = "Backed up to Google Drive",
                                            tint = glass.statusGood,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(glass.accentGlow.copy(alpha = 0.25f))
                                    )
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = glass.accentGlow,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Albums Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(1) }) {
                        LiquidGlassCard(
                            modifier = Modifier.aspectRatio(0.95f),
                            cornerRadius = 22.dp,
                            onClick = { showCreateAlbumDialog = true },
                            contentPadding = PaddingValues(16.dp),
                            testTag = "create_album_card"
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(glass.accentGlow.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(26.dp))
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "New Album",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.onGlassPrimary
                                    )
                                }
                            }
                        }
                    }

                    items(filteredAlbums, key = { it.id }) { album ->
                        var menuOpen by remember { mutableStateOf(false) }
                        val cover = albumCovers[album.id]
                        val count = albumCounts[album.id] ?: 0
                        LiquidGlassCard(
                            modifier = Modifier.aspectRatio(0.95f),
                            cornerRadius = 22.dp,
                            onClick = { onOpenAlbum(album) },
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.chipFill),
                                contentAlignment = Alignment.Center
                            ) {
                                if (cover != null) {
                                    EncryptedThumbnailImage(
                                        item = cover,
                                        loader = thumbnailLoader,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = glass.accentGlow.copy(alpha = 0.7f),
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                                    Text(
                                        text = album.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.onGlassPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$count items",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.onGlassSecondary
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Album options", tint = glass.onGlassSecondary)
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                renameTarget = album
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete") },
                                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                deleteAlbumTarget = album
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Album Dialog
    if (showCreateAlbumDialog) {
        AlbumNameDialog(
            title = "Create Private Album",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showCreateAlbumDialog = false },
            onConfirm = {
                onCreateAlbum(it)
                showCreateAlbumDialog = false
            }
        )
    }

    // Rename Album Dialog
    renameTarget?.let { target ->
        AlbumNameDialog(
            title = "Rename Album",
            initialName = target.name,
            confirmLabel = "Save",
            onDismiss = { renameTarget = null },
            onConfirm = {
                onRenameAlbum(target.id, it)
                renameTarget = null
            }
        )
    }

    // Delete Album Confirmation
    deleteAlbumTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteAlbumTarget = null },
            title = { Text("Delete \"${target.name}\"?") },
            text = { Text("Encrypted photos and videos inside this album will remain safe in All Media.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAlbum(target.id)
                    deleteAlbumTarget = null
                }) {
                    Text("Delete", color = glass.statusError)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteAlbumTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Delete Media Confirmation
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Securely wipe ${selectedIds.size} item(s)?") },
            text = { Text("This overwrites and deletes the encrypted files from local storage.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteItems(selectedIds.toList())
                    selectedIds = emptySet()
                    showDeleteConfirmDialog = false
                }) {
                    Text("Wipe & Delete", color = glass.statusError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Move Items to Album Dialog
    if (showMoveDialog) {
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("Move to Album") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onMoveItems(selectedIds.toList(), null)
                            selectedIds = emptySet()
                            showMoveDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("No Album (All Media)", modifier = Modifier.weight(1f))
                    }
                    albums.forEach { album ->
                        TextButton(
                            onClick = {
                                onMoveItems(selectedIds.toList(), album.id)
                                selectedIds = emptySet()
                                showMoveDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(album.name, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun VaultEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String,
    loading: Boolean,
    onAction: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_vault) else null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = R.drawable.img_empty_vault,
                    contentDescription = "Empty private vault",
                    placeholder = preview,
                    error = preview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(18.dp))
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.onGlassPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.onGlassSecondary
                )
                Spacer(Modifier.height(18.dp))
                GlassPrimaryButton(
                    text = actionLabel,
                    icon = Icons.Default.AddPhotoAlternate,
                    loading = loading,
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "vault_empty_import_button"
                )
            }
        }
    }
}

@Composable
private fun AlbumNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Album name") }
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name.trim()) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
