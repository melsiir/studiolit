// Classifies AI Studio URLs into human-readable sections and reads app-level TrafficStats deltas safely.
package com.example.data.network

import android.net.TrafficStats
import android.net.Uri
import android.os.Process

object TrafficClassifier {
    fun classifySection(url: String, fallbackUrl: String = ""): String {
        val primary = parseSection(url)
        if (primary != null) return primary
        return parseSection(fallbackUrl) ?: "Studio Home"
    }

    private fun parseSection(raw: String): String? {
        if (raw.isBlank()) return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.encodedPath?.lowercase().orEmpty()
        if (host.isEmpty()) return null

        return when {
            host.endsWith(".run.app") || host.contains("usercontent.goog") -> "Build Preview"
            host.contains("accounts.google.") || path.contains("/oauth") -> "Sign-In"
            host.contains("ai.google.dev") || path.contains("/docs") -> "Docs"
            host.contains("aistudio.google.") -> when {
                path.contains("/apps") || path.contains("/build") -> "Build Apps"
                path.contains("/prompts") || path.contains("/new_chat") || path.contains("/chat") -> "Prompts"
                path.contains("/apikey") || path.contains("/api-keys") -> "API Keys"
                path.contains("/library") || path.contains("/gallery") -> "Library"
                path.contains("/tune") -> "Tuning"
                path.contains("/plan") || path.contains("/usage") || path.contains("/billing") -> "Usage"
                else -> "Studio Home"
            }
            else -> null
        }
    }

    fun readAppUidBytes(): Long {
        val uid = Process.myUid()
        val rx = TrafficStats.getUidRxBytes(uid)
        val tx = TrafficStats.getUidTxBytes(uid)
        if (rx < 0L || tx < 0L) return -1L
        return rx + tx
    }
}
