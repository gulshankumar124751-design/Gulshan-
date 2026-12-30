package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.PermissionState
import com.example.data.model.ThemeMode
import com.example.ui.viewmodel.GalleryUiState
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: GalleryUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectGridColumns: (Int) -> Unit,
    onOpenSortSheet: () -> Unit,
    onToggleVideoAutoplay: (Boolean) -> Unit,
    onToggleShowFilenames: (Boolean) -> Unit,
    onOpenVault: () -> Unit,
    onOpenTrash: () -> Unit,
    onRescanMedia: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val prefs = uiState.preferences

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                // Appearance section
                item {
                    SectionLabel(stringResource(R.string.settings_appearance))
                    SettingsGroupCard {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBox(Icons.Outlined.DarkMode)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.settings_theme),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = prefs.themeMode == mode,
                                        onClick = { onSelectTheme(mode) },
                                        label = { Text(mode.label) },
                                        modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        SectionDivider()

                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBox(Icons.Outlined.GridView)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.settings_grid_columns),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4, 5).forEach { cols ->
                                    FilterChip(
                                        selected = prefs.gridColumns == cols,
                                        onClick = { onSelectGridColumns(cols) },
                                        label = { Text("$cols cols") },
                                        modifier = Modifier.testTag("grid_col_$cols")
                                    )
                                }
                            }
                        }

                        SectionDivider()

                        SettingsActionRow(
                            icon = Icons.Outlined.Sort,
                            title = stringResource(R.string.settings_default_sort),
                            subtitle = prefs.sortOption.label,
                            onClick = onOpenSortSheet
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            icon = Icons.Outlined.PlayCircle,
                            title = stringResource(R.string.settings_video_autoplay),
                            subtitle = "Automatically play videos when opened",
                            checked = prefs.videoAutoplay,
                            onCheckedChange = onToggleVideoAutoplay
                        )

                        SectionDivider()

                        SettingsSwitchRow(
                            icon = Icons.Outlined.Subtitles,
                            title = stringResource(R.string.settings_show_filenames),
                            subtitle = "Overlay file names on thumbnails",
                            checked = prefs.showFilenames,
                            onCheckedChange = onToggleShowFilenames
                        )
                    }
                }

                // Library & Security section
                item {
                    SectionLabel(stringResource(R.string.settings_library))
                    SettingsGroupCard {
                        SettingsActionRow(
                            icon = Icons.Outlined.Lock,
                            title = stringResource(R.string.settings_private_vault),
                            subtitle = if (prefs.hasVaultPin) "PIN enabled • ${uiState.vaultMedia.size} hidden items" else "Set up a 4-digit PIN",
                            onClick = onOpenVault
                        )
                        SectionDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.DeleteOutline,
                            title = stringResource(R.string.settings_recently_deleted),
                            subtitle = "${uiState.trashedMedia.size} items in trash",
                            onClick = onOpenTrash
                        )
                        SectionDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Refresh,
                            title = stringResource(R.string.settings_rescan_media),
                            subtitle = "Refresh all photos and videos from MediaStore",
                            onClick = onRescanMedia
                        )
                        SectionDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Shield,
                            title = stringResource(R.string.settings_media_access),
                            subtitle = when (uiState.permissionState) {
                                PermissionState.FULL -> "Full photo & video access"
                                PermissionState.PARTIAL -> "Selected media only"
                                PermissionState.NONE -> "Not granted"
                            },
                            onClick = onOpenAppSettings
                        )
                    }
                }

                // About section
                item {
                    SectionLabel(stringResource(R.string.settings_about))
                    SettingsGroupCard {
                        SettingsInfoRow(
                            icon = Icons.Outlined.Storage,
                            title = stringResource(R.string.settings_storage_used),
                            value = Formatters.formatFileSize(uiState.totalLibraryBytes)
                        )
                        SectionDivider()
                        SettingsInfoRow(
                            icon = Icons.Outlined.Info,
                            title = stringResource(R.string.settings_version),
                            value = BuildConfig.VERSION_NAME
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun IconBox(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBox(icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBox(icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBox(icon)
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
