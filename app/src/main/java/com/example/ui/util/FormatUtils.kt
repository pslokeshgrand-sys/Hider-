package com.example.ui.util

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        val pattern = if (unitIndex == 0) "#,##0" else "#,##0.0"
        return "${DecimalFormat(pattern).format(value)} ${units[unitIndex]}"
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return if (minutes >= 60L) {
            val hours = minutes / 60L
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes % 60L, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatDateTime(epochMs: Long): String {
        val sdf = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        return sdf.format(Date(epochMs))
    }

    fun formatShortDate(epochMs: Long): String {
        val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        return sdf.format(Date(epochMs))
    }

    fun autoLockLabel(seconds: Int): String = when (seconds) {
        0 -> "Immediately"
        15 -> "After 15 seconds"
        30 -> "After 30 seconds"
        60 -> "After 1 minute"
        300 -> "After 5 minutes"
        else -> "After ${seconds}s"
    }
}
