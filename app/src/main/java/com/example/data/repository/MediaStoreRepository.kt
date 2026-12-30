package com.example.data.repository

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.example.data.model.MediaDetails
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

sealed interface OpResult {
    data class Success(val message: String? = null) : OpResult
    data class NeedsConsent(val intentSender: IntentSender) : OpResult
    data class Failure(val message: String) : OpResult
}

class MediaStoreRepository(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    fun observeMediaChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer
        )
        resolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer
        )
        awaitClose {
            resolver.unregisterContentObserver(observer)
        }
    }

    suspend fun loadAllMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        items.addAll(queryImages(trashedOnly = false))
        items.addAll(queryVideos(trashedOnly = false))
        items.sortByDescending { it.effectiveDateMs }
        items
    }

    suspend fun loadTrashedMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@withContext emptyList()
        val items = mutableListOf<MediaItem>()
        items.addAll(queryImages(trashedOnly = true))
        items.addAll(queryVideos(trashedOnly = true))
        items.sortByDescending { it.dateExpiresSec }
        items
    }

    private fun queryImages(trashedOnly: Boolean): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.BUCKET_ID)
            add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Images.Media.MIME_TYPE)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.DATE_ADDED)
            add(MediaStore.Images.Media.DATE_MODIFIED)
            add(MediaStore.Images.Media.DATE_TAKEN)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Images.Media.IS_FAVORITE)
                add(MediaStore.Images.Media.IS_TRASHED)
                add(MediaStore.Images.Media.DATE_EXPIRES)
            }
        }.toTypedArray()

        val cursor = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val args = Bundle().apply {
                    putInt(
                        MediaStore.QUERY_ARG_MATCH_TRASHED,
                        if (trashedOnly) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE
                    )
                    putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${MediaStore.Images.Media.DATE_ADDED} DESC")
                }
                resolver.query(collection, projection, args, null)
            } else {
                if (trashedOnly) return emptyList()
                resolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    "${MediaStore.Images.Media.DATE_ADDED} DESC"
                )
            }
        } catch (_: SecurityException) {
            return emptyList()
        } ?: return emptyList()

        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val bucketIdCol = c.getColumnIndex(MediaStore.Images.Media.BUCKET_ID)
            val bucketNameCol = c.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val mimeCol = c.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
            val sizeCol = c.getColumnIndex(MediaStore.Images.Media.SIZE)
            val dateAddedCol = c.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
            val dateModCol = c.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
            val dateTakenCol = c.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
            val widthCol = c.getColumnIndex(MediaStore.Images.Media.WIDTH)
            val heightCol = c.getColumnIndex(MediaStore.Images.Media.HEIGHT)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            } else -1
            val favCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Images.Media.IS_FAVORITE)
            } else -1
            val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Images.Media.IS_TRASHED)
            } else -1
            val expiresCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Images.Media.DATE_EXPIRES)
            } else -1

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                val name = c.getString(nameCol) ?: "IMG_$id.jpg"
                val bucketId = if (bucketIdCol >= 0) c.getLong(bucketIdCol) else 0L
                val bucketName = (if (bucketNameCol >= 0) c.getString(bucketNameCol) else null)
                    ?.takeIf { it.isNotBlank() } ?: "Pictures"
                val mime = (if (mimeCol >= 0) c.getString(mimeCol) else null) ?: "image/*"
                val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                val dateAdded = if (dateAddedCol >= 0) c.getLong(dateAddedCol) else 0L
                val dateMod = if (dateModCol >= 0) c.getLong(dateModCol) else 0L
                val dateTaken = if (dateTakenCol >= 0) c.getLong(dateTakenCol) else 0L
                val width = if (widthCol >= 0) c.getInt(widthCol) else 0
                val height = if (heightCol >= 0) c.getInt(heightCol) else 0
                val relPath = (if (relPathCol >= 0) c.getString(relPathCol) else null) ?: "Pictures/"
                val isFav = favCol >= 0 && c.getInt(favCol) == 1
                val isTrashed = trashedCol >= 0 && c.getInt(trashedCol) == 1
                val dateExpires = if (expiresCol >= 0) c.getLong(expiresCol) else 0L

                result.add(
                    MediaItem(
                        id = id,
                        uri = uri,
                        displayName = name,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        relativePath = relPath,
                        mimeType = mime,
                        sizeBytes = size,
                        dateAddedSec = dateAdded,
                        dateModifiedSec = dateMod,
                        dateTakenMs = dateTaken,
                        width = width,
                        height = height,
                        durationMs = 0L,
                        isVideo = false,
                        isFavorite = isFav,
                        isTrashed = isTrashed,
                        dateExpiresSec = dateExpires
                    )
                )
            }
        }
        return result
    }

    private fun queryVideos(trashedOnly: Boolean): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.DATE_TAKEN)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DURATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Video.Media.IS_FAVORITE)
                add(MediaStore.Video.Media.IS_TRASHED)
                add(MediaStore.Video.Media.DATE_EXPIRES)
            }
        }.toTypedArray()

        val cursor = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val args = Bundle().apply {
                    putInt(
                        MediaStore.QUERY_ARG_MATCH_TRASHED,
                        if (trashedOnly) MediaStore.MATCH_ONLY else MediaStore.MATCH_EXCLUDE
                    )
                    putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${MediaStore.Video.Media.DATE_ADDED} DESC")
                }
                resolver.query(collection, projection, args, null)
            } else {
                if (trashedOnly) return emptyList()
                resolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC"
                )
            }
        } catch (_: SecurityException) {
            return emptyList()
        } ?: return emptyList()

        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val bucketIdCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameCol = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val mimeCol = c.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
            val sizeCol = c.getColumnIndex(MediaStore.Video.Media.SIZE)
            val dateAddedCol = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
            val dateModCol = c.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
            val dateTakenCol = c.getColumnIndex(MediaStore.Video.Media.DATE_TAKEN)
            val widthCol = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
            val heightCol = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)
            val durCol = c.getColumnIndex(MediaStore.Video.Media.DURATION)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else -1
            val favCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Video.Media.IS_FAVORITE)
            } else -1
            val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Video.Media.IS_TRASHED)
            } else -1
            val expiresCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.Video.Media.DATE_EXPIRES)
            } else -1

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                val name = c.getString(nameCol) ?: "VID_$id.mp4"
                val bucketId = if (bucketIdCol >= 0) c.getLong(bucketIdCol) else 0L
                val bucketName = (if (bucketNameCol >= 0) c.getString(bucketNameCol) else null)
                    ?.takeIf { it.isNotBlank() } ?: "Movies"
                val mime = (if (mimeCol >= 0) c.getString(mimeCol) else null) ?: "video/*"
                val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                val dateAdded = if (dateAddedCol >= 0) c.getLong(dateAddedCol) else 0L
                val dateMod = if (dateModCol >= 0) c.getLong(dateModCol) else 0L
                val dateTaken = if (dateTakenCol >= 0) c.getLong(dateTakenCol) else 0L
                val width = if (widthCol >= 0) c.getInt(widthCol) else 0
                val height = if (heightCol >= 0) c.getInt(heightCol) else 0
                val duration = if (durCol >= 0) c.getLong(durCol) else 0L
                val relPath = (if (relPathCol >= 0) c.getString(relPathCol) else null) ?: "Movies/"
                val isFav = favCol >= 0 && c.getInt(favCol) == 1
                val isTrashed = trashedCol >= 0 && c.getInt(trashedCol) == 1
                val dateExpires = if (expiresCol >= 0) c.getLong(expiresCol) else 0L

                result.add(
                    MediaItem(
                        id = id,
                        uri = uri,
                        displayName = name,
                        bucketId = bucketId,
                        bucketName = bucketName,
                        relativePath = relPath,
                        mimeType = mime,
                        sizeBytes = size,
                        dateAddedSec = dateAdded,
                        dateModifiedSec = dateMod,
                        dateTakenMs = dateTaken,
                        width = width,
                        height = height,
                        durationMs = duration,
                        isVideo = true,
                        isFavorite = isFav,
                        isTrashed = isTrashed,
                        dateExpiresSec = dateExpires
                    )
                )
            }
        }
        return result
    }

    suspend fun loadDetails(item: MediaItem): MediaDetails = withContext(Dispatchers.IO) {
        val fullPath = if (item.isPrivate) {
            "Private Vault (app-encrypted local storage)"
        } else {
            val base = item.relativePath.trimEnd('/')
            if (base.isBlank()) item.displayName else "$base/${item.displayName}"
        }

        if (item.isVideo) {
            return@withContext MediaDetails(item = item, path = fullPath)
        }

        try {
            val stream = if (item.isPrivate && !item.privateFilePath.isNullOrBlank()) {
                FileInputStream(File(item.privateFilePath))
            } else {
                resolver.openInputStream(item.uri)
            }
            stream?.use { input ->
                val exif = ExifInterface(input)
                val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()?.takeIf { it.isNotEmpty() }
                val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()?.takeIf { it.isNotEmpty() }
                val fNum = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" }
                val exposure = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { sec ->
                    if (sec >= 1.0) String.format("%.1fs", sec)
                    else "1/${(1.0 / sec).toInt()}s"
                }
                val iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { "ISO $it" }
                val focal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0)
                    .takeIf { it > 0.0 }?.let { String.format("%.1f mm", it) }
                val latLong = exif.latLong
                val location = latLong?.let { String.format("%.4f, %.4f", it[0], it[1]) }
                val orient = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> "Rotated 90°"
                    ExifInterface.ORIENTATION_ROTATE_180 -> "Rotated 180°"
                    ExifInterface.ORIENTATION_ROTATE_270 -> "Rotated 270°"
                    ExifInterface.ORIENTATION_NORMAL -> "Normal"
                    else -> null
                }

                return@withContext MediaDetails(
                    item = item,
                    path = fullPath,
                    cameraMake = make,
                    cameraModel = model,
                    aperture = fNum,
                    exposureTime = exposure,
                    iso = iso,
                    focalLength = focal,
                    location = location,
                    orientationLabel = orient
                )
            }
        } catch (_: Exception) {
            // Fall through to basic details
        }

        MediaDetails(item = item, path = fullPath)
    }

    fun buildTrashIntentSender(items: List<MediaItem>, moveToTrash: Boolean): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val uris = items.filter { !it.isPrivate }.map { it.uri }
        if (uris.isEmpty()) return null
        return MediaStore.createTrashRequest(resolver, uris, moveToTrash).intentSender
    }

    fun buildDeleteIntentSender(items: List<MediaItem>): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val uris = items.filter { !it.isPrivate }.map { it.uri }
        if (uris.isEmpty()) return null
        return MediaStore.createDeleteRequest(resolver, uris).intentSender
    }

    fun buildWriteIntentSender(items: List<MediaItem>): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val uris = items.filter { !it.isPrivate }.map { it.uri }
        if (uris.isEmpty()) return null
        return MediaStore.createWriteRequest(resolver, uris).intentSender
    }

    suspend fun deleteLegacy(items: List<MediaItem>): OpResult = withContext(Dispatchers.IO) {
        try {
            var count = 0
            for (item in items) {
                count += resolver.delete(item.uri, null, null)
            }
            OpResult.Success("Deleted $count item(s)")
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                OpResult.NeedsConsent(e.userAction.actionIntent.intentSender)
            } else {
                OpResult.Failure("Permission denied to delete file")
            }
        } catch (e: Exception) {
            OpResult.Failure(e.message ?: "Failed to delete file")
        }
    }

    suspend fun renameMedia(item: MediaItem, requestedName: String): OpResult = withContext(Dispatchers.IO) {
        val trimmed = requestedName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (trimmed.isEmpty()) return@withContext OpResult.Failure("File name cannot be empty")

        val ext = item.displayName.substringAfterLast('.', "")
        val finalName = if (ext.isNotEmpty() && !trimmed.contains('.')) "$trimmed.$ext" else trimmed

        try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, finalName)
            }
            val updated = resolver.update(item.uri, values, null, null)
            if (updated > 0) {
                OpResult.Success("Renamed to $finalName")
            } else {
                OpResult.Failure("Could not rename file")
            }
        } catch (e: SecurityException) {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val sender = buildWriteIntentSender(listOf(item))
                    if (sender != null) OpResult.NeedsConsent(sender)
                    else OpResult.Failure("Write permission denied")
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException -> {
                    OpResult.NeedsConsent(e.userAction.actionIntent.intentSender)
                }
                else -> OpResult.Failure("Permission denied to rename file")
            }
        } catch (e: Exception) {
            OpResult.Failure(e.message ?: "Rename failed")
        }
    }

    suspend fun copyMediaToFolder(item: MediaItem, targetFolderName: String): Uri? = withContext(Dispatchers.IO) {
        val sanitizedFolder = targetFolderName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifEmpty { "MyGallery" }

        val targetCollection = if (item.isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
        }

        val rootDir = if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val relativePath = "$rootDir/$sanitizedFolder/"

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(rootDir), sanitizedFolder)
                if (!dir.exists()) dir.mkdirs()
                val outFile = uniqueFile(dir, item.displayName)
                put(MediaStore.MediaColumns.DATA, outFile.absolutePath)
            }
        }

        val destUri = resolver.insert(targetCollection, values) ?: return@withContext null
        try {
            val input = if (item.isPrivate && !item.privateFilePath.isNullOrBlank()) {
                FileInputStream(File(item.privateFilePath))
            } else {
                resolver.openInputStream(item.uri)
            }
            input?.use { inStream ->
                resolver.openOutputStream(destUri)?.use { outStream ->
                    inStream.copyTo(outStream, bufferSize = 64 * 1024)
                } ?: return@withContext null
            } ?: return@withContext null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(destUri, publish, null, null)
            }
            destUri
        } catch (_: Exception) {
            runCatching { resolver.delete(destUri, null, null) }
            null
        }
    }

    suspend fun moveMediaToFolder(item: MediaItem, targetFolderName: String): OpResult = withContext(Dispatchers.IO) {
        val sanitizedFolder = targetFolderName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifEmpty { "MyGallery" }
        val rootDir = if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val relativePath = "$rootDir/$sanitizedFolder/"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                }
                val updated = resolver.update(item.uri, values, null, null)
                if (updated > 0) {
                    return@withContext OpResult.Success("Moved to $sanitizedFolder")
                }
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val sender = buildWriteIntentSender(listOf(item))
                    if (sender != null) return@withContext OpResult.NeedsConsent(sender)
                } else if (e is RecoverableSecurityException) {
                    return@withContext OpResult.NeedsConsent(e.userAction.actionIntent.intentSender)
                }
            } catch (_: Exception) {
                // Fallback to copy+delete
            }
        }

        val copied = copyMediaToFolder(item, sanitizedFolder)
        if (copied != null) {
            runCatching { resolver.delete(item.uri, null, null) }
            OpResult.Success("Moved to $sanitizedFolder")
        } else {
            OpResult.Failure("Failed to move file")
        }
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val newName = if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx"
            candidate = File(dir, newName)
            idx++
        }
        return candidate
    }
}
