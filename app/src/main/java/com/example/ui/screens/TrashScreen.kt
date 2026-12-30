package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.SortOption
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MediaGrid
import com.example.ui.viewmodel.GalleryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    uiState: GalleryUiState,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, Int, String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (List<MediaItem>) -> Unit,
    onClearSelection: () -> Unit,
    onRestoreSelected: (List<MediaItem>) -> Unit,
    onDeleteForeverSelected: (List<MediaItem>) -> Unit,
    onEmptyTrash: () -> Unit
) {
    BackHandler { onBack() }

    val items = uiState.trashedMedia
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
                            text = stringResource(R.string.album_recently_deleted),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${items.size} items • 30-day retention",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (items.isNotEmpty()) {
                        TextButton(
                            onClick = onEmptyTrash,
                            modifier = Modifier.testTag("empty_trash_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_empty_trash),
                                color = MaterialTheme.colorScheme.error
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
                    icon = Icons.Outlined.DeleteOutline,
                    title = stringResource(R.string.empty_trash_title),
                    subtitle = stringResource(R.string.empty_trash_subtitle)
                )
            } else {
                MediaGrid(
                    items = items,
                    preferredColumns = uiState.preferences.gridColumns,
                    sortOption = SortOption.NAME_ASC,
                    selectedKeys = uiState.selectedKeys,
                    isSelectionMode = uiState.isSelectionMode,
                    showFilenames = false,
                    groupByDate = false,
                    showTrashExpiry = true,
                    contentPadding = PaddingValues(bottom = if (uiState.isSelectionMode) 84.dp else 18.dp),
                    onItemClick = { index, item ->
                        if (uiState.isSelectionMode) onToggleSelect(item.stableKey)
                        else onOpenViewer(items, index, "Recently Deleted")
                    },
                    onItemLongClick = { item -> onToggleSelect(item.stableKey) }
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.isSelectionMode && selectedItems.isNotEmpty(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { onRestoreSelected(selectedItems) },
                            modifier = Modifier.testTag("trash_restore_button")
                        ) {
                            Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null)
                            Text("  ${stringResource(R.string.action_restore)}")
                        }
                        TextButton(
                            onClick = { onDeleteForeverSelected(selectedItems) },
                            modifier = Modifier.testTag("trash_delete_forever_button")
                        ) {
                            Icon(
                                Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                "  ${stringResource(R.string.action_delete_permanently)}",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
