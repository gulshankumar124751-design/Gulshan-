package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.MediaItem
import java.io.File

object ShareUtils {

    fun shareMedia(context: Context, items: List<MediaItem>) {
        if (items.isEmpty()) return
        val authority = "${context.packageName}.fileprovider"

        val shareUris = ArrayList<Uri>()
        var hasImage = false
        var hasVideo = false

        for (item in items) {
            val uri = if (item.isPrivate && !item.privateFilePath.isNullOrBlank()) {
                val file = File(item.privateFilePath)
                if (!file.exists()) continue
                FileProvider.getUriForFile(context, authority, file)
            } else {
                item.uri
            }
            shareUris.add(uri)
            if (item.isVideo) hasVideo = true else hasImage = true
        }

        if (shareUris.isEmpty()) return

        val mimeType = when {
            hasImage && hasVideo -> "*/*"
            hasVideo -> "video/*"
            else -> "image/*"
        }

        val intent = if (shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType.ifBlank { mimeType }
                putExtra(Intent.EXTRA_STREAM, shareUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, shareUris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        val chooser = Intent.createChooser(intent, "Share via")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}
