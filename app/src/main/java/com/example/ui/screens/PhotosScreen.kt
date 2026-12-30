package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItem
import com.example.data.model.PermissionState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GallerySearchBar
import com.example.ui.components.MediaGrid
import com.example.ui.components.PartialAccessBanner
import com.example.ui.components.PermissionRequestView
import com.example.ui.viewmodel.GalleryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(
    uiState: GalleryUiState,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSortSheet: () -> Unit,
    onCycleGridColumns: () -> Unit,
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
    val displayedMedia = remember(uiState.allMedia, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) uiState.allMedia
        else uiState.allMedia.filter {
            it.displayName.lowercase().contains(q) ||
                it.bucketName.lowercase().contains(q) ||
                it.mimeType.lowercase().contains(q)
        }
    }

    val selectedItems = remember(displayedMedia, uiState.selectedKeys) {
        displayedMedia.filter { uiState.selectedKeys.contains(it.stableKey) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.isSelectionMode) {
            SelectionTopBar(
                selectedCount = selectedItems.size,
                onClear = onClearSelection,
                onSelectAll = { onSelectAll(displayedMedia) }
            )
        } else {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        if (uiState.permissionState != PermissionState.NONE) {
                            Text(
                                text = "${uiState.allMedia.size} items",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.permissionState != PermissionState.NONE) {
                        IconButton(
                            onClick = onToggleSearch,
                            modifier = Modifier.testTag("photos_search_button")
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.action_search))
                        }
                        IconButton(
                            onClick = onOpenSortSheet,
                            modifier = Modifier.testTag("photos_sort_button")
                        ) {
                            Icon(Icons.Outlined.Sort, contentDescription = stringResource(R.string.action_sort))
                        }
                        IconButton(
                            onClick = onCycleGridColumns,
                            modifier = Modifier.testTag("photos_grid_button")
                        ) {
                            Icon(Icons.Outlined.GridView, contentDescription = "Grid size")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }

        AnimatedVisibility(visible = uiState.isSearchActive && !uiState.isSelectionMode) {
            GallerySearchBar(
                query = uiState.searchQuery,
                placeholder = stringResource(R.string.search_hint_photos),
                onQueryChange = onSearchQueryChange,
                onClose = onToggleSearch
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                uiState.permissionState == PermissionState.NONE -> {
                    PermissionRequestView(
                        onRequestPermission = onRequestPermission,
                        onOpenSettings = onOpenAppSettings
                    )
                }
                uiState.isLoading && uiState.allMedia.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                displayedMedia.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.Outlined.PhotoLibrary,
                        title = if (uiState.searchQuery.isNotBlank()) "No matches found" else stringResource(R.string.empty_photos_title),
                        subtitle = if (uiState.searchQuery.isNotBlank()) "Try searching with a different file name or album." else stringResource(R.string.empty_photos_subtitle)
                    )
                }
                else -> {
                    MediaGrid(
                        items = displayedMedia,
                        preferredColumns = uiState.preferences.gridColumns,
                        sortOption = uiState.preferences.sortOption,
                        selectedKeys = uiState.selectedKeys,
                        isSelectionMode = uiState.isSelectionMode,
                        showFilenames = uiState.preferences.showFilenames,
                        contentPadding = PaddingValues(bottom = if (uiState.isSelectionMode) 80.dp else 18.dp),
                        onItemClick = { index, item ->
                            if (uiState.isSelectionMode) {
                                onToggleSelect(item.stableKey)
                            } else {
                                onOpenViewer(displayedMedia, index, "All Photos")
                            }
                        },
                        onItemLongClick = { item ->
                            onToggleSelect(item.stableKey)
                        },
                        topContent = if (uiState.permissionState == PermissionState.PARTIAL) {
                            { PartialAccessBanner(onManageClick = onRequestPermission) }
                        } else null
                    )
                }
            }

            // Floating multi-select action bar
            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.isSelectionMode && selectedItems.isNotEmpty(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                MultiSelectActionBar(
                    showFavorite = true,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    selectedCount: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit
) {
    TopAppBar(
        navigationIcon = {
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("selection_clear_button")
            ) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_clear_selection))
            }
        },
        title = {
            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        actions = {
            IconButton(
                onClick = onSelectAll,
                modifier = Modifier.testTag("selection_all_button")
            ) {
                Icon(Icons.Outlined.SelectAll, contentDescription = stringResource(R.string.action_select_all))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )
}

@Composable
fun MultiSelectActionBar(
    showFavorite: Boolean,
    showMove: Boolean,
    showHide: Boolean,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onShare, modifier = Modifier.testTag("batch_share_button")) {
                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share))
            }
            if (showFavorite) {
                IconButton(onClick = onFavorite, modifier = Modifier.testTag("batch_favorite_button")) {
                    Icon(Icons.Outlined.FavoriteBorder, contentDescription = stringResource(R.string.action_favorite))
                }
            }
            if (showMove) {
                IconButton(onClick = onMove, modifier = Modifier.testTag("batch_move_button")) {
                    Icon(Icons.Outlined.DriveFileMove, contentDescription = stringResource(R.string.action_move))
                }
            }
            if (showHide) {
                IconButton(onClick = onHide, modifier = Modifier.testTag("batch_hide_button")) {
                    Icon(Icons.Outlined.Lock, contentDescription = stringResource(R.string.action_hide))
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.testTag("batch_delete_button")) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
