// Formatting helpers for byte counts, savings percentages, URLs, and request timestamps.
package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object Formatters {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatCompactBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "${safe}B"
            safe < 1024L * 1024L -> "${(safe / 1024.0).roundToInt()}KB"
            else -> String.format(Locale.US, "%.1fMB", safe / (1024.0 * 1024.0))
        }
    }

    fun formatPercent(percent: Float): String {
        return "${percent.roundToInt()}%"
    }

    fun formatTime(timestamp: Long): String = timeFormat.format(Date(timestamp))

    fun displayHost(url: String): String {
        return runCatching {
            val host = android.net.Uri.parse(url).host.orEmpty()
            host.removePrefix("www.").ifEmpty { "aistudio.google.com" }
        }.getOrDefault("aistudio.google.com")
    }
}
