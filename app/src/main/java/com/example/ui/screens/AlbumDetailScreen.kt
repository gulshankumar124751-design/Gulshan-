package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Album
import com.example.data.model.AlbumKind
import com.example.data.model.MediaItem
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MediaGrid
import com.example.ui.viewmodel.GalleryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    album: Album,
    uiState: GalleryUiState,
    onBack: () -> Unit,
    onOpenSortSheet: () -> Unit,
    onRenameAlbum: (Album) -> Unit,
    onDeleteAlbum: (Album) -> Unit,
    onOpenViewer: (List<MediaItem>, Int, String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (List<MediaItem>) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: (List<MediaItem>) -> Unit,
    onFavoriteSelected: (List<MediaItem>) -> Unit,
    onMoveSelected: (List<MediaItem>) -> Unit,
    onHideSelected: (List<MediaItem>) -> Unit,
    onDeleteSelected: (List<MediaItem>) -> Unit
) {
    BackHandler { onBack() }

    val items = remember(album, uiState.allMedia, uiState.favorites, uiState.allAlbumMediaMap) {
        when (album.kind) {
            AlbumKind.FAVORITES -> uiState.favorites
            AlbumKind.DEVICE -> uiState.allMedia.filter { it.bucketId == album.bucketId }
            AlbumKind.CUSTOM -> {
                val keys = uiState.allAlbumMediaMap[album.customAlbumDbId].orEmpty()
                uiState.allMedia.filter { keys.contains(it.stableKey) }
            }
            else -> emptyList()
        }
    }

    val selectedItems = remember(items, uiState.selectedKeys) {
        items.filter { uiState.selectedKeys.contains(it.stableKey) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.isSelectionMode) {
            SelectionTopBar(
                selectedCount = selectedItems.size,
                onClear = onClearSelection,
                onSelectAll = { onSelectAll(items) }
            )
        } else {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = album.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${items.size} items",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSortSheet) {
                        Icon(Icons.Outlined.Sort, contentDescription = stringResource(R.string.action_sort))
                    }
                    if (album.kind == AlbumKind.CUSTOM) {
                        IconButton(onClick = { onRenameAlbum(album) }) {
                            Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = stringResource(R.string.album_rename))
                        }
                        IconButton(onClick = { onDeleteAlbum(album) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.album_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (items.isEmpty()) {
                EmptyStateView(
                    icon = if (album.kind == AlbumKind.FAVORITES) Icons.Outlined.FavoriteBorder else Icons.Outlined.FolderOpen,
                    title = if (album.kind == AlbumKind.FAVORITES) stringResource(R.string.empty_favorites_title) else "This album is empty",
                    subtitle = if (album.kind == AlbumKind.FAVORITES) stringResource(R.string.empty_favorites_subtitle) else "Long-press any photo or video in your library and choose Move/Copy to add items here."
                )
            } else {
                MediaGrid(
                    items = items,
                    preferredColumns = uiState.preferences.gridColumns,
                    sortOption = uiState.preferences.sortOption,
                    selectedKeys = uiState.selectedKeys,
                    isSelectionMode = uiState.isSelectionMode,
                    showFilenames = uiState.preferences.showFilenames,
                    contentPadding = PaddingValues(bottom = if (uiState.isSelectionMode) 80.dp else 18.dp),
                    onItemClick = { index, item ->
                        if (uiState.isSelectionMode) onToggleSelect(item.stableKey)
                        else onOpenViewer(items, index, album.name)
                    },
                    onItemLongClick = { item -> onToggleSelect(item.stableKey) }
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.isSelectionMode && selectedItems.isNotEmpty(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                MultiSelectActionBar(
                    showFavorite = album.kind != AlbumKind.FAVORITES,
                    showMove = true,
                    showHide = true,
                    onShare = { onShareSelected(selectedItems) },
                    onFavorite = { onFavoriteSelected(selectedItems) },
                    onMove = { onMoveSelected(selectedItems) },
                    onHide = { onHideSelected(selectedItems) },
                    onDelete = { onDeleteSelected(selectedItems) }
                )
            }
        }
    }
}
