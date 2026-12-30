package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaDetails
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailsSheet(
    details: MediaDetails,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val item = details.item

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Details",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(16.dp))

            DetailRow(
                icon = Icons.Outlined.Description,
                label = "File name",
                value = item.displayName
            )
            DetailRow(
                icon = Icons.Outlined.CalendarToday,
                label = "Date",
                value = Formatters.formatFullDate(item.effectiveDateMs)
            )
            DetailRow(
                icon = Icons.Outlined.DataUsage,
                label = "File size",
                value = "${Formatters.formatFileSize(item.sizeBytes)} • ${item.mimeType}"
            )
            val resSummary = buildString {
                append(item.resolutionText)
                item.megapixelsText?.let { append(" ($it)") }
            }
            DetailRow(
                icon = Icons.Outlined.AspectRatio,
                label = "Resolution",
                value = resSummary
            )
            if (item.isVideo && item.durationMs > 0L) {
                DetailRow(
                    icon = Icons.Outlined.Timer,
                    label = "Duration",
                    value = Formatters.formatDuration(item.durationMs)
                )
            }
            DetailRow(
                icon = Icons.Outlined.Folder,
                label = "Location on device",
                value = details.path
            )

            val cameraName = listOfNotNull(details.cameraMake, details.cameraModel)
                .joinToString(" ")
                .takeIf { it.isNotBlank() }
            val exposureParts = listOfNotNull(
                details.aperture,
                details.exposureTime,
                details.focalLength,
                details.iso
            ).joinToString("  •  ").takeIf { it.isNotBlank() }

            if (cameraName != null || exposureParts != null || details.location != null) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Camera & EXIF",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                if (cameraName != null || exposureParts != null) {
                    DetailRow(
                        icon = Icons.Outlined.CameraAlt,
                        label = cameraName ?: "Camera Info",
                        value = exposureParts ?: (details.orientationLabel ?: "Standard")
                    )
                }
                if (details.location != null) {
                    DetailRow(
                        icon = Icons.Outlined.LocationOn,
                        label = "GPS Coordinates",
                        value = details.location
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
