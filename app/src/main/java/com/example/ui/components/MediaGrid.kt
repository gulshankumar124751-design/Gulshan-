package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.data.model.MediaItem
import com.example.data.model.SortOption
import com.example.util.Formatters

private sealed interface GridEntry {
    data class Header(val title: String, val count: Int) : GridEntry
    data class Media(val item: MediaItem, val globalIndex: Int) : GridEntry
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGrid(
    items: List<MediaItem>,
    preferredColumns: Int,
    sortOption: SortOption,
    selectedKeys: Set<String>,
    isSelectionMode: Boolean,
    showFilenames: Boolean,
    groupByDate: Boolean = true,
    showTrashExpiry: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(bottom = 16.dp),
    onItemClick: (index: Int, item: MediaItem) -> Unit,
    onItemLongClick: (item: MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    topContent: (@Composable () -> Unit)? = null
) {
    val entries = remember(items, sortOption, groupByDate) {
        val shouldGroup = groupByDate && (sortOption == SortOption.DATE_DESC || sortOption == SortOption.DATE_ASC)
        if (!shouldGroup) {
            items.mapIndexed { idx, item -> GridEntry.Media(item, idx) }
        } else {
            val out = ArrayList<GridEntry>(items.size + 16)
            var currentHeader: String? = null
            var countPos = -1
            var runningCount = 0
            items.forEachIndexed { idx, item ->
                val header = Formatters.formatDateHeader(item.effectiveDateMs)
                if (header != currentHeader) {
                    if (countPos >= 0) {
                        val prev = out[countPos] as GridEntry.Header
                        out[countPos] = prev.copy(count = runningCount)
                    }
                    currentHeader = header
                    countPos = out.size
                    runningCount = 0
                    out.add(GridEntry.Header(header, 0))
                }
                runningCount++
                out.add(GridEntry.Media(item, idx))
            }
            if (countPos >= 0) {
                val prev = out[countPos] as GridEntry.Header
                out[countPos] = prev.copy(count = runningCount)
            }
            out
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptiveColumns = when {
            maxWidth >= 900.dp -> (preferredColumns + 3).coerceIn(5, 8)
            maxWidth >= 600.dp -> (preferredColumns + 2).coerceIn(4, 6)
            else -> preferredColumns.coerceIn(2, 5)
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(adaptiveColumns),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp)
                .testTag("media_grid")
        ) {
            if (topContent != null) {
                item(
                    key = "top_content",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "top_content"
                ) {
                    topContent()
                }
            }

            itemsIndexed(
                items = entries,
                key = { _, entry ->
                    when (entry) {
                        is GridEntry.Header -> "hdr_${entry.title}_${entry.count}"
                        is GridEntry.Media -> entry.item.stableKey
                    }
                },
                span = { _, entry ->
                    when (entry) {
                        is GridEntry.Header -> GridItemSpan(maxLineSpan)
                        is GridEntry.Media -> GridItemSpan(1)
                    }
                },
                contentType = { _, entry ->
                    when (entry) {
                        is GridEntry.Header -> "header"
                        is GridEntry.Media -> "media"
                    }
                }
            ) { _, entry ->
                when (entry) {
                    is GridEntry.Header -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${entry.count}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is GridEntry.Media -> {
                        val isSelected = selectedKeys.contains(entry.item.stableKey)
                        MediaThumbnailTile(
                            item = entry.item,
                            isSelected = isSelected,
                            isSelectionMode = isSelectionMode,
                            showFilename = showFilenames,
                            showTrashExpiry = showTrashExpiry,
                            onClick = { onItemClick(entry.globalIndex, entry.item) },
                            onLongClick = { onItemLongClick(entry.item) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaThumbnailTile(
    item: MediaItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    showFilename: Boolean,
    showTrashExpiry: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 0.88f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "thumb_scale"
    )
    val cornerRadius = if (isSelected) 14.dp else 6.dp

    val imageRequest = remember(item.uri, item.dateModifiedSec, item.isVideo) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(360)
            .crossfade(120)
            .apply {
                if (item.isVideo) videoFrameMillis(500L)
            }
            .build()
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(cornerRadius))
            .scale(scale)
            .clip(RoundedCornerShape(cornerRadius))
            .then(
                if (isSelected) {
                    Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(cornerRadius))
                } else Modifier
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("media_tile_${item.stableKey}")
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle scrim for video/filename/expiry badges
        if (item.isVideo || showFilename || showTrashExpiry) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            ) {
                if (showTrashExpiry) {
                    Text(
                        text = Formatters.formatDaysRemaining(item.dateExpiresSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (showFilename) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Video duration pill
        if (item.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.60f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Video",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = Formatters.formatDuration(item.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }
        }

        // Favorite heart indicator
        if (item.isFavorite && !isSelectionMode) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = "Favorite",
                tint = Color(0xFFFF6B8B),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .size(15.dp)
            )
        }

        // Selection badge
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else Color.Black.copy(alpha = 0.45f)
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
