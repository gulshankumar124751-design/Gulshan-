package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.VideoLibrary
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
import com.example.ui.components.PermissionRequestView
import com.example.ui.viewmodel.GalleryUiState
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideosScreen(
    uiState: GalleryUiState,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSortSheet: () -> Unit,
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
    val displayedVideos = remember(uiState.videos, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) uiState.videos
        else uiState.videos.filter {
            it.displayName.lowercase().contains(q) || it.bucketName.lowercase().contains(q)
        }
    }

    val totalDurationMs = remember(displayedVideos) { displayedVideos.sumOf { it.durationMs } }
    val selectedItems = remember(displayedVideos, uiState.selectedKeys) {
        displayedVideos.filter { uiState.selectedKeys.contains(it.stableKey) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.isSelectionMode) {
            SelectionTopBar(
                selectedCount = selectedItems.size,
                onClear = onClearSelection,
                onSelectAll = { onSelectAll(displayedVideos) }
            )
        } else {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.nav_videos),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        if (uiState.permissionState != PermissionState.NONE && displayedVideos.isNotEmpty()) {
                            Text(
                                text = "${displayedVideos.size} videos • ${Formatters.formatDuration(totalDurationMs)}",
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
                            modifier = Modifier.testTag("videos_search_button")
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.action_search))
                        }
                        IconButton(
                            onClick = onOpenSortSheet,
                            modifier = Modifier.testTag("videos_sort_button")
                        ) {
                            Icon(Icons.Outlined.Sort, contentDescription = stringResource(R.string.action_sort))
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
                placeholder = stringResource(R.string.search_hint_videos),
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
                displayedVideos.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.Outlined.VideoLibrary,
                        title = stringResource(R.string.empty_videos_title),
                        subtitle = stringResource(R.string.empty_videos_subtitle)
                    )
                }
                else -> {
                    MediaGrid(
                        items = displayedVideos,
                        preferredColumns = (uiState.preferences.gridColumns - 1).coerceAtLeast(2),
                        sortOption = uiState.preferences.sortOption,
                        selectedKeys = uiState.selectedKeys,
                        isSelectionMode = uiState.isSelectionMode,
                        showFilenames = uiState.preferences.showFilenames,
                        contentPadding = PaddingValues(bottom = if (uiState.isSelectionMode) 80.dp else 18.dp),
                        onItemClick = { index, item ->
                            if (uiState.isSelectionMode) onToggleSelect(item.stableKey)
                            else onOpenViewer(displayedVideos, index, "Videos")
                        },
                        onItemLongClick = { item -> onToggleSelect(item.stableKey) }
                    )
                }
            }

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
