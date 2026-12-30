package com.example.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.PermissionState

object PermissionUtils {

    fun requiredMediaPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        }
    }

    fun checkMediaPermissionState(context: Context): PermissionState {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val images = hasPermission(context, Manifest.permission.READ_MEDIA_IMAGES)
                val video = hasPermission(context, Manifest.permission.READ_MEDIA_VIDEO)
                val selected = hasPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                when {
                    images || video -> PermissionState.FULL
                    selected -> PermissionState.PARTIAL
                    else -> PermissionState.NONE
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val images = hasPermission(context, Manifest.permission.READ_MEDIA_IMAGES)
                val video = hasPermission(context, Manifest.permission.READ_MEDIA_VIDEO)
                if (images || video) PermissionState.FULL else PermissionState.NONE
            }
            else -> {
                if (hasPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)) {
                    PermissionState.FULL
                } else {
                    PermissionState.NONE
                }
            }
        }
    }

    private fun hasPermission(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }
}
