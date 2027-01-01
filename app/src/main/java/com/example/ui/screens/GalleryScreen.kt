package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.database.MediaItemEntity
import com.example.core.database.PlaylistEntity
import com.example.core.util.FormatUtils
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LuxuryEmptyState
import com.example.ui.components.LuxuryTopBar
import com.example.ui.components.MediaInfoDialog
import com.example.ui.components.RenameMediaDialog
import com.example.ui.components.shareMedia
import com.example.ui.theme.LocalLembataColors
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay

@Composable
fun GalleryScreen(
    images: List<MediaItemEntity>,
    gridColumns: Int,
    onScanNow: () -> Unit,
    onOpenPhoto: (List<MediaItemEntity>, Int) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onDeleteItem: (MediaItemEntity) -> Unit,
    onRenameItem: (MediaItemEntity, String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    val categories = listOf("Semua Foto", "Terbaru", "Favorit", "Screenshot", "Folder", "Album")
    var selectedCategory by remember { mutableStateOf("Semua Foto") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var isGrid by remember { mutableStateOf(true) }
    var searchText by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("NEWEST") }
    var showSortMenu by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf(setOf<String>()) }
    var confirmBatchDelete by remember { mutableStateOf(false) }

    val folders = remember(images) {
        images.groupBy { it.bucketName.ifBlank { "Pictures" } }
            .entries.sortedByDescending { it.value.size }
    }

    BackHandler(enabled = selectedUris.isNotEmpty() || showSearch || selectedFolder != null) {
        when {
            selectedUris.isNotEmpty() -> selectedUris = emptySet()
            showSearch -> {
                showSearch = false
                searchText = ""
            }
            selectedFolder != null -> selectedFolder = null
        }
    }

    val filtered = remember(images, selectedCategory, selectedFolder, searchText, sortMode) {
        var list = when (selectedCategory) {
            "Favorit" -> images.filter { it.isFavorite }
            "Screenshot" -> images.filter {
                it.bucketName.contains("screen", true) || it.displayName.contains("screenshot", true)
            }
            "Folder", "Album" -> if (selectedFolder != null) {
                images.filter { it.bucketName.ifBlank { "Pictures" } == selectedFolder }
            } else images
            else -> images
        }
        if (searchText.isNotBlank()) {
            list = list.filter {
                it.displayName.contains(searchText, true) || it.bucketName.contains(searchText, true)
            }
        }
        when (sortMode) {
            "OLDEST" -> list.sortedBy { it.dateAdded }
            "NAME" -> list.sortedBy { it.displayName.lowercase() }
            "SIZE" -> list.sortedByDescending { it.sizeBytes }
            else -> list.sortedByDescending { it.dateAdded }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (selectedUris.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedUris = emptySet() }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear selection")
                }
                Text(
                    "${selectedUris.size} dipilih",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    filtered.filter { it.uri in selectedUris }.forEach { onToggleFavorite(it) }
                    selectedUris = emptySet()
                }) { Icon(Icons.Default.Favorite, contentDescription = "Toggle favorites", tint = ext.goldAccent) }
                IconButton(onClick = {
                    filtered.firstOrNull { it.uri in selectedUris }?.let { shareMedia(context, it) }
                }) { Icon(Icons.Default.Share, contentDescription = "Share selected") }
                IconButton(onClick = { confirmBatchDelete = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            LuxuryTopBar(
                title = "Galeri Foto",
                subtitle = "${images.size} foto • ${folders.size} album",
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }, modifier = Modifier.testTag("gallery_search_toggle")) {
                        Icon(Icons.Default.Search, contentDescription = "Cari foto", tint = ext.goldAccent)
                    }
                    IconButton(onClick = { isGrid = !isGrid }, modifier = Modifier.testTag("gallery_layout_toggle")) {
                        Icon(
                            if (isGrid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = "Ubah tampilan grid atau daftar"
                        )
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Urutkan foto")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            DropdownMenuItem(text = { Text("Terbaru") }, onClick = { sortMode = "NEWEST"; showSortMenu = false })
                            DropdownMenuItem(text = { Text("Terlama") }, onClick = { sortMode = "OLDEST"; showSortMenu = false })
                            DropdownMenuItem(text = { Text("Nama A–Z") }, onClick = { sortMode = "NAME"; showSortMenu = false })
                            DropdownMenuItem(text = { Text("Ukuran Terbesar") }, onClick = { sortMode = "SIZE"; showSortMenu = false })
                        }
                    }
                }
            )
        }

        if (showSearch) {
            val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text("Cari nama foto atau folder...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ext.goldAccent) },
                trailingIcon = if (searchText.isNotBlank()) {
                    {
                        IconButton(onClick = { searchText = "" }, modifier = Modifier.testTag("gallery_search_clear")) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("gallery_search_input"),
                shape = RoundedCornerShape(14.dp)
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat; selectedFolder = null },
                    label = { Text(cat) }
                )
            }
        }

        if ((selectedCategory == "Folder" || selectedCategory == "Album") && selectedFolder == null) {
            if (folders.isEmpty()) {
                LuxuryEmptyState(
                    icon = Icons.Default.Folder,
                    title = "Belum ada folder foto",
                    description = "Pindai media perangkat untuk melihat album dan folder.",
                    actionLabel = "Pindai Sekarang",
                    onAction = onScanNow
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(folders) { _, entry ->
                        Surface(
                            modifier = Modifier
                                .border(1.dp, ext.borderSubtle, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { selectedFolder = entry.key },
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column {
                                AsyncImage(
                                    model = entry.value.firstOrNull()?.uri?.let(Uri::parse),
                                    contentDescription = entry.key,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.25f)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentScale = ContentScale.Crop
                                )
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(entry.key, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${entry.value.size} item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            LuxuryEmptyState(
                icon = Icons.Default.PhotoLibrary,
                title = "Belum ada foto",
                description = "Berikan izin media atau pindai perangkat untuk menampilkan koleksi foto Anda.",
                actionLabel = "Pindai Media",
                onAction = onScanNow
            )
        } else if (isGrid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns.coerceIn(2, 4)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.uri }) { idx, item ->
                    val isSelected = item.uri in selectedUris
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (isSelected) 2.5.dp else 0.5.dp,
                                color = if (isSelected) ext.goldAccent else ext.borderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .combinedClickable(
                                onClick = {
                                    if (selectedUris.isNotEmpty()) {
                                        selectedUris = if (isSelected) selectedUris - item.uri else selectedUris + item.uri
                                    } else {
                                        onOpenPhoto(filtered, idx)
                                    }
                                },
                                onLongClick = {
                                    selectedUris = if (isSelected) selectedUris - item.uri else selectedUris + item.uri
                                }
                            )
                    ) {
                        AsyncImage(
                            model = Uri.parse(item.uri),
                            contentDescription = item.displayName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        if (item.isFavorite) {
                            Icon(
                                Icons.Default.Favorite,
                                contentDescription = "Favorite",
                                tint = ext.goldAccent,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                        if (isSelected) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Selected",
                                tint = ext.goldAccent,
                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp)
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(filtered, key = { _, it -> it.uri }) { idx, item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenPhoto(filtered, idx) },
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = Uri.parse(item.uri),
                                contentDescription = item.displayName,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${FormatUtils.formatSize(item.sizeBytes)} • ${item.bucketName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(FormatUtils.formatDate(item.dateAdded), style = MaterialTheme.typography.labelSmall, color = ext.goldAccent)
                            }
                            IconButton(onClick = { onToggleFavorite(item) }) {
                                Icon(
                                    if (item.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = ext.goldAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmBatchDelete) {
        ConfirmDeleteDialog(
            itemName = "${selectedUris.size} foto",
            onConfirm = {
                filtered.filter { it.uri in selectedUris }.forEach { onDeleteItem(it) }
                selectedUris = emptySet()
                confirmBatchDelete = false
            },
            onDismiss = { confirmBatchDelete = false }
        )
    }
}

@Composable
fun PhotoViewerScreen(
    photos: List<MediaItemEntity>,
    initialIndex: Int,
    playlists: List<PlaylistEntity>,
    onBack: () -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onRename: (MediaItemEntity, String) -> Unit,
    onDelete: (MediaItemEntity) -> Unit,
    onAddToPlaylist: (Long, String) -> Unit,
    onCreatePlaylist: (String) -> Unit
) {
    val context = LocalContext.current
    val ext = LocalLembataColors.current
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0))) { photos.size }
    val current = photos.getOrNull(pagerState.currentPage) ?: photos.first()
    var showInfo by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showPlaylist by remember { mutableStateOf(false) }
    var slideshow by remember { mutableStateOf(false) }

    BackHandler {
        if (slideshow) {
            slideshow = false
        } else {
            onBack()
        }
    }

    LaunchedEffect(slideshow, photos.size) {
        while (slideshow && photos.size > 1) {
            delay(3200L)
            val next = (pagerState.currentPage + 1) % photos.size
            pagerState.animateScrollToPage(next)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val item = photos.getOrNull(page) ?: return@HorizontalPager
            var scale by remember { mutableFloatStateOf(1f) }
            var offsetX by remember { mutableFloatStateOf(0f) }
            var offsetY by remember { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.uri) {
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
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = Uri.parse(item.uri),
                    contentDescription = item.displayName,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        ),
                    contentScale = ContentScale.Fit
                )
            }
        }

        // Top overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBlack.copy(alpha = 0.72f))
                .padding(horizontal = 8.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(current.displayName, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${pagerState.currentPage + 1} / ${photos.size} • ${FormatUtils.formatSize(current.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
            }
            IconButton(onClick = { slideshow = !slideshow }) {
                Icon(
                    if (slideshow) Icons.Default.PlayArrow else Icons.Default.Slideshow,
                    contentDescription = "Slideshow",
                    tint = if (slideshow) ext.goldAccent else Color.White
                )
            }
            IconButton(onClick = { showInfo = true }) {
                Icon(Icons.Default.Info, contentDescription = "Photo info", tint = Color.White)
            }
        }

        // Bottom actions bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(ObsidianBlack.copy(alpha = 0.78f))
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = { onToggleFavorite(current) }) {
                Icon(if (current.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favorite", tint = ext.goldAccent)
            }
            IconButton(onClick = { shareMedia(context, current) }) {
                Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White)
            }
            IconButton(onClick = { showPlaylist = true }) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add to playlist", tint = Color.White)
            }
            IconButton(onClick = { showRename = true }) {
                Icon(Icons.Default.Edit, contentDescription = "Rename", tint = Color.White)
            }
            IconButton(onClick = { showDelete = true }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showInfo) MediaInfoDialog(current) { showInfo = false }
    if (showRename) RenameMediaDialog(current.displayName, { onRename(current, it) }) { showRename = false }
    if (showDelete) ConfirmDeleteDialog(current.displayName, { onDelete(current); onBack() }) { showDelete = false }
    if (showPlaylist) AddToPlaylistDialog(playlists, { onAddToPlaylist(it, current.uri) }, onCreatePlaylist) { showPlaylist = false }
}
