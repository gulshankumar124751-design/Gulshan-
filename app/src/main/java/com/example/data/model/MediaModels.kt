package com.example.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val dateTakenMs: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long = 0L,
    val isVideo: Boolean = false,
    val isFavorite: Boolean = false,
    val isTrashed: Boolean = false,
    val dateExpiresSec: Long = 0L,
    val isPrivate: Boolean = false,
    val privateFilePath: String? = null,
    val privateId: Long? = null
) {
    val effectiveDateMs: Long
        get() = when {
            dateTakenMs > 0L -> dateTakenMs
            dateAddedSec > 0L -> dateAddedSec * 1000L
            else -> dateModifiedSec * 1000L
        }

    val stableKey: String
        get() = if (isPrivate) "vault_${privateId ?: id}" else "${if (isVideo) "v" else "i"}_$id"

    val resolutionText: String
        get() = if (width > 0 && height > 0) "$width × $height" else "Unknown"

    val megapixelsText: String?
        get() = if (!isVideo && width > 0 && height > 0) {
            val mp = (width.toLong() * height.toLong()) / 1_000_000.0
            if (mp >= 0.1) String.format("%.1f MP", mp) else null
        } else null
}

enum class AlbumKind {
    DEVICE,
    CUSTOM,
    FAVORITES,
    TRASH,
    PRIVATE_VAULT
}

@Immutable
data class Album(
    val id: String,
    val name: String,
    val kind: AlbumKind,
    val coverUri: Uri? = null,
    val coverIsVideo: Boolean = false,
    val itemCount: Int = 0,
    val customAlbumDbId: Long? = null,
    val bucketId: Long? = null,
    val relativePath: String? = null
)

enum class SortOption(val label: String) {
    DATE_DESC("Newest first"),
    DATE_ASC("Oldest first"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    SIZE_DESC("Largest first"),
    SIZE_ASC("Smallest first")
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class PermissionState {
    NONE,
    PARTIAL,
    FULL
}

@Immutable
data class MediaDetails(
    val item: MediaItem,
    val path: String,
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val aperture: String? = null,
    val exposureTime: String? = null,
    val iso: String? = null,
    val focalLength: String? = null,
    val location: String? = null,
    val orientationLabel: String? = null
)

enum class MainTab {
    PHOTOS,
    ALBUMS,
    VIDEOS,
    SETTINGS
}

sealed interface AppScreen {
    data object Main : AppScreen
    data class AlbumDetail(val album: Album) : AppScreen
    data object Trash : AppScreen
    data object PrivateVault : AppScreen
}

sealed interface PendingMediaAction {
    data class Trash(val items: List<MediaItem>, val moveToTrash: Boolean) : PendingMediaAction
    data class DeleteForever(val items: List<MediaItem>) : PendingMediaAction
    data class Rename(val item: MediaItem, val newName: String) : PendingMediaAction
    data class Move(val items: List<MediaItem>, val targetFolder: String, val targetCustomAlbumId: Long? = null) : PendingMediaAction
    data class HideToVault(val items: List<MediaItem>) : PendingMediaAction
}
