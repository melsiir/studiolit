// Curates ad, tracker, telemetry, and heavy-media filter rules with OAuth-safe bypass detection.
package com.example.data.network

import android.net.Uri
import com.example.data.model.AppSettings
import com.example.data.model.RuleType

data class FilterVerdict(
    val shouldBlock: Boolean,
    val category: String,
    val estimatedAvoidedBytes: Long = 0L,
)

object FilterRules {
    // Hosts and paths required for Google Sign-In, OAuth, and Gemini live streaming.
    private val authAndApiBypassHosts = setOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "oauth2.googleapis.com",
        "apis.google.com",
        "myaccount.google.com",
        "content.googleapis.com",
        "generativelanguage.googleapis.com",
        "alkalimakersuite-pa.clients6.google.com",
        "aiplatform.googleapis.com",
        "ssl.gstatic.com",
        "consent.google.com",
    )

    private val adAndTrackerDomains = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "googletagmanager.com",
        "google-analytics.com",
        "analytics.google.com",
        "ssl.google-analytics.com",
        "stats.g.doubleclick.net",
        "fundingchoicesmessages.google.com",
        "imasdk.googleapis.com",
        "connect.facebook.net",
        "analytics.tiktok.com",
        "ads.linkedin.com",
        "static.hotjar.com",
        "script.hotjar.com",
        "clarity.ms",
        "sentry.io",
        "mixpanel.com",
        "amplitude.com",
        "segment.io",
        "segment.com",
        "fullstory.com",
        "datadoghq.com",
        "newrelic.com",
        "criteo.com",
        "taboola.com",
        "outbrain.com",
        "adnxs.com",
        "scorecardresearch.com",
        "quantserve.com",
        "bugsnag.com",
    )

    private val telemetryPaths = listOf(
        "/log?",
        "/log/",
        "/jserror",
        "/client_204",
        "/gen_204",
        "/generate_204",
        "/api/stats/",
        "/ptracking",
        "/collect?",
        "/cspreport",
        "/_ah/telemetry",
    )

    private val heavyMediaExtensions = listOf(".mp4", ".webm", ".mov", ".m3u8", ".mpd", ".avi", ".mkv")
    private val fontExtensions = listOf(".woff2", ".woff", ".ttf", ".otf", ".eot")
    private val imageExtensions = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".svg", ".ico")
    private val previewImageExtensions = listOf(".png", ".jpg", ".jpeg", ".webp", ".gif")
    private val proxyableExtensions = listOf(
        ".css", ".png", ".jpg", ".jpeg", ".webp", ".gif", ".svg", ".ico",
        ".woff2", ".woff", ".ttf", ".otf",
    )
    private val proxyableHosts = listOf(
        "www.gstatic.com",
        "fonts.gstatic.com",
        "fonts.googleapis.com",
        "lh3.googleusercontent.com",
        "lh4.googleusercontent.com",
        "lh5.googleusercontent.com",
        "cdn.jsdelivr.net",
        "unpkg.com",
    )

    fun isAppPreviewHost(host: String): Boolean {
        val h = host.lowercase()
        return h.endsWith(".run.app") ||
            h == "usercontent.goog" ||
            h.endsWith(".usercontent.goog") ||
            h.endsWith(".webcontainer.io") ||
            h.endsWith(".cloudshell.dev")
    }

    fun isBypassHost(host: String, path: String): Boolean {
        val h = host.lowercase()
        val p = path.lowercase()
        if (h == "play.google.com" && (p.startsWith("/log") || p.startsWith("/play/log"))) {
            return false
        }
        return authAndApiBypassHosts.any { h == it || h.endsWith(".$it") } ||
            h.contains("accounts.google.") ||
            p.contains("/oauth") ||
            p.contains("/_/bscframe")
    }

    fun evaluate(
        uri: Uri,
        settings: AppSettings,
        customRules: Map<String, RuleType>,
    ): FilterVerdict? {
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.encodedPath?.lowercase().orEmpty()
        val fullPath = buildString {
            append(path)
            uri.encodedQuery?.let { append("?").append(it.lowercase()) }
        }
        if (host.isEmpty()) return null

        // Check custom user rules first.
        val matchedRule = customRules.entries.firstOrNull { (domain, _) ->
            host == domain || host.endsWith(".$domain")
        }
        if (matchedRule != null) {
            return if (matchedRule.value == RuleType.ALLOW) {
                null
            } else {
                FilterVerdict(true, "Custom Rule", estimateBytesForPath(path))
            }
        }

        // Optional AI Studio Build preview blocker (skips live preview iframes & assets).
        if (settings.blockAppPreview && isAppPreviewHost(host)) {
            return FilterVerdict(true, "App Preview", estimatePreviewBytes(path))
        }

        // Ad, telemetry & analytics blocking.
        if (settings.blockAdsAndTrackers) {
            if (host == "play.google.com" && fullPath.startsWith("/log")) {
                return FilterVerdict(true, "Telemetry", 18_432L)
            }
            if (adAndTrackerDomains.any { host == it || host.endsWith(".$it") }) {
                val category = if (host.contains("ad") || host.contains("doubleclick") ||
                    host.contains("syndication") || host.contains("criteo") || host.contains("taboola")
                ) "Ad Network" else "Tracker"
                val est = if (category == "Ad Network") 92_160L else 32_768L
                return FilterVerdict(true, category, est)
            }
            if (telemetryPaths.any { fullPath.contains(it) }) {
                return FilterVerdict(true, "Telemetry", 12_288L)
            }
        }

        // Heavy video blocking.
        if (settings.blockHeavyMedia && heavyMediaExtensions.any { path.endsWith(it) }) {
            return FilterVerdict(true, "Heavy Video", 1_572_864L)
        }

        // Non-essential font blocking (always keep Material icon fonts so AI Studio UI stays crisp).
        if (settings.blockNonEssentialFonts &&
            fontExtensions.any { path.endsWith(it) } &&
            !fullPath.contains("material") &&
            !fullPath.contains("symbol") &&
            !fullPath.contains("icon")
        ) {
            return FilterVerdict(true, "Web Font", 68_608L)
        }

        return null
    }

    fun shouldProxyThroughOkHttp(uri: Uri, fetchDest: String = ""): Boolean {
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.encodedPath?.lowercase().orEmpty()
        if (host.isEmpty() || isBypassHost(host, path)) return false
        val dest = fetchDest.lowercase()
        if (dest == "script" || dest == "worker" || dest == "sharedworker" ||
            path.endsWith(".js") || path.endsWith(".mjs") || path.endsWith(".wasm") ||
            path.contains("/_/js/")
        ) {
            return false
        }
        return proxyableExtensions.any { path.endsWith(it) } ||
            proxyableHosts.any { host == it || host.endsWith(".$it") }
    }

    fun detectResourceType(url: String, mimeType: String? = null): String {
        val clean = url.substringBefore('?').lowercase()
        val mime = mimeType?.lowercase().orEmpty()
        return when {
            mime.contains("javascript") || clean.endsWith(".js") || clean.endsWith(".mjs") -> "JS"
            mime.contains("css") || clean.endsWith(".css") -> "CSS"
            mime.contains("font") || fontExtensions.any { clean.endsWith(it) } -> "FONT"
            mime.contains("video") || heavyMediaExtensions.any { clean.endsWith(it) } -> "VIDEO"
            mime.contains("image") || imageExtensions.any { clean.endsWith(it) } -> "IMG"
            mime.contains("json") -> "JSON"
            mime.contains("html") -> "HTML"
            else -> "DATA"
        }
    }

    private fun estimatePreviewBytes(path: String): Long = when {
        path.endsWith(".js") || path.endsWith(".mjs") -> 184_320L
        path.endsWith(".css") -> 32_768L
        heavyMediaExtensions.any { path.endsWith(it) } -> 1_048_576L
        fontExtensions.any { path.endsWith(it) } -> 65_536L
        previewImageExtensions.any { path.endsWith(it) } -> 98_304L
        else -> 49_152L
    }

    private fun estimateBytesForPath(path: String): Long = when {
        heavyMediaExtensions.any { path.endsWith(it) } -> 1_048_576L
        fontExtensions.any { path.endsWith(it) } -> 65_536L
        path.endsWith(".js") || path.endsWith(".mjs") -> 78_848L
        path.endsWith(".css") -> 24_576L
        else -> 28_672L
    }
}
