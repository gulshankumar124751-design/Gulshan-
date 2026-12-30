package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.GalleryDao
import com.example.data.local.VaultItemEntity
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class VaultRepository(
    private val context: Context,
    private val dao: GalleryDao,
    private val mediaStoreRepository: MediaStoreRepository
) {
    private val vaultDir: File by lazy {
        File(context.filesDir, "private_vault").apply {
            if (!exists()) mkdirs()
            // Ensure MediaScanner never indexes private files
            File(this, ".nomedia").apply { if (!exists()) createNewFile() }
        }
    }

    fun observeVaultMedia(): Flow<List<MediaItem>> = dao.observeVaultItems().map { list ->
        list.map { it.toMediaItem(vaultDir) }
    }

    fun observeTrashedVaultMedia(): Flow<List<MediaItem>> = dao.observeTrashedVaultItems().map { list ->
        list.map { it.toMediaItem(vaultDir) }
    }

    suspend fun hideCopyToVault(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        val ext = item.displayName.substringAfterLast('.', if (item.isVideo) "mp4" else "jpg")
        val storedName = "${UUID.randomUUID()}.$ext"
        val destFile = File(vaultDir, storedName)

        try {
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return@withContext false

            dao.insertVaultItem(
                VaultItemEntity(
                    displayName = item.displayName,
                    storedFileName = storedName,
                    originalBucketName = item.bucketName,
                    originalRelativePath = item.relativePath,
                    mimeType = item.mimeType,
                    sizeBytes = destFile.length().takeIf { it > 0 } ?: item.sizeBytes,
                    width = item.width,
                    height = item.height,
                    durationMs = item.durationMs,
                    isVideo = item.isVideo,
                    dateTakenMs = item.effectiveDateMs
                )
            )
            true
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            false
        }
    }

    suspend fun unhideItem(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        val vaultId = item.privateId ?: return@withContext false
        val entity = dao.getVaultItemById(vaultId) ?: return@withContext false
        val file = File(vaultDir, entity.storedFileName)
        if (!file.exists()) {
            dao.deleteVaultItem(vaultId)
            return@withContext false
        }

        val targetFolder = entity.originalBucketName.ifBlank { "MyGallery" }
        val copiedUri = mediaStoreRepository.copyMediaToFolder(item, targetFolder)
        if (copiedUri != null) {
            runCatching { file.delete() }
            dao.deleteVaultItem(vaultId)
            true
        } else {
            false
        }
    }

    suspend fun renameVaultItem(item: MediaItem, newName: String): Boolean = withContext(Dispatchers.IO) {
        val vaultId = item.privateId ?: return@withContext false
        val trimmed = newName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (trimmed.isEmpty()) return@withContext false
        val ext = item.displayName.substringAfterLast('.', "")
        val finalName = if (ext.isNotEmpty() && !trimmed.contains('.')) "$trimmed.$ext" else trimmed
        dao.renameVaultItem(vaultId, finalName)
        true
    }

    suspend fun trashVaultItem(item: MediaItem, trash: Boolean) = withContext(Dispatchers.IO) {
        val vaultId = item.privateId ?: return@withContext
        dao.setVaultItemTrashed(vaultId, trash, if (trash) System.currentTimeMillis() else 0L)
    }

    suspend fun deleteVaultItemPermanently(item: MediaItem) = withContext(Dispatchers.IO) {
        val vaultId = item.privateId ?: return@withContext
        val entity = dao.getVaultItemById(vaultId)
        if (entity != null) {
            runCatching { File(vaultDir, entity.storedFileName).delete() }
        }
        dao.deleteVaultItem(vaultId)
    }

    private fun VaultItemEntity.toMediaItem(dir: File): MediaItem {
        val file = File(dir, storedFileName)
        val expiresSec = if (isTrashed && trashedAtMs > 0L) {
            (trashedAtMs / 1000L) + (30L * 24L * 3600L)
        } else 0L
        return MediaItem(
            id = id,
            uri = Uri.fromFile(file),
            displayName = displayName,
            bucketId = -999L,
            bucketName = "Private Vault",
            relativePath = "Private Vault/",
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            dateAddedSec = hiddenAtMs / 1000L,
            dateModifiedSec = hiddenAtMs / 1000L,
            dateTakenMs = dateTakenMs,
            width = width,
            height = height,
            durationMs = durationMs,
            isVideo = isVideo,
            isFavorite = false,
            isTrashed = isTrashed,
            dateExpiresSec = expiresSec,
            isPrivate = true,
            privateFilePath = file.absolutePath,
            privateId = id
        )
    }
}
