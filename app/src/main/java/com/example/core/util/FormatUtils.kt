package com.example.core.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {
    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        return String.format(
            Locale.US,
            if (digitGroups >= 2) "%.1f %s" else "%.0f %s",
            bytes / 1024.0.pow(digitGroups.toDouble()),
            units[digitGroups]
        )
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private val idLocale: Locale = Locale.forLanguageTag("id-ID")

    fun formatDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "-"
        val fmt = SimpleDateFormat("dd MMM yyyy", idLocale)
        return fmt.format(Date(epochMillis))
    }

    fun formatDateTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return "-"
        val fmt = SimpleDateFormat("dd MMM yyyy • HH:mm", idLocale)
        return fmt.format(Date(epochMillis))
    }

    fun formatSpeed(speed: Float): String {
        val rounded = (kotlin.math.round(speed * 20f) / 20f).coerceIn(0.25f, 4.0f)
        val formatted = String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        return "${formatted}x"
    }

    fun greetingForHour(isIndonesian: Boolean): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return if (isIndonesian) {
            when (hour) {
                in 4..10 -> "Selamat Pagi"
                in 11..14 -> "Selamat Siang"
                in 15..17 -> "Selamat Sore"
                else -> "Selamat Malam"
            }
        } else {
            when (hour) {
                in 4..11 -> "Good Morning"
                in 12..17 -> "Good Afternoon"
                else -> "Good Evening"
            }
        }
    }
}
