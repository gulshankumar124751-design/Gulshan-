package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.log10
import kotlin.math.pow

object Formatters {

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups <= 1) {
            String.format(Locale.US, "%.0f %s", value, units[digitGroups])
        } else {
            String.format(Locale.US, "%.2f %s", value, units[digitGroups])
        }
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatDateHeader(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Earlier"
        val cal = Calendar.getInstance()
        val todayYear = cal.get(Calendar.YEAR)
        val todayDay = cal.get(Calendar.DAY_OF_YEAR)

        val itemCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val itemYear = itemCal.get(Calendar.YEAR)
        val itemDay = itemCal.get(Calendar.DAY_OF_YEAR)

        return when {
            itemYear == todayYear && itemDay == todayDay -> "Today"
            itemYear == todayYear && itemDay == todayDay - 1 -> "Yesterday"
            itemYear == todayYear -> SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(timestampMs))
            else -> SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(timestampMs))
        }
    }

    fun formatFullDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Unknown"
        return SimpleDateFormat("EEE, MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(timestampMs))
    }

    fun formatDaysRemaining(dateExpiresSec: Long): String {
        if (dateExpiresSec <= 0L) return "30 days left"
        val nowSec = System.currentTimeMillis() / 1000L
        val diffSec = (dateExpiresSec - nowSec).coerceAtLeast(0L)
        val days = TimeUnit.SECONDS.toDays(diffSec)
        return when {
            days <= 0L -> "Expires today"
            days == 1L -> "1 day left"
            else -> "$days days left"
        }
    }
}
