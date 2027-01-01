// Intercepts WebView static requests via OkHttp disk caching and gzip byte accounting.
package com.example.data.network

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import com.example.data.local.TrafficLogEntity
import com.example.data.model.AppSettings
import com.example.data.model.RuleType
import com.example.data.model.TrafficAction
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class TrafficProxyEngine(
    context: Context,
    private val onLogCaptured: (TrafficLogEntity) -> Unit,
) {
    private val cacheDir = File(context.cacheDir, "studiolite_http_cache")
    private val httpCache by lazy { Cache(cacheDir, 50L * 1024L * 1024L) } // 50 MB disk cache

    private class WireTracker(
        val encodedBytes: AtomicLong = AtomicLong(-1L),
        val wasGzipped: AtomicBoolean = AtomicBoolean(false),
    )

    private val publicCdnHosts = setOf(
        "www.gstatic.com",
        "fonts.gstatic.com",
        "fonts.googleapis.com",
        "cdn.jsdelivr.net",
        "unpkg.com",
    )

    private val sensitiveQueryParams = setOf(
        "key", "api_key", "apikey", "token", "access_token", "id_token", "refresh_token",
        "auth", "authorization", "sig", "signature", "secret", "password", "session",
        "sid", "cookie", "credential", "x-goog-signature", "x-amz-signature",
    )

    private val hopByHopResponseHeaders = setOf(
        "content-encoding",
        "content-length",
        "transfer-encoding",
        "connection",
        "keep-alive",
        "proxy-authenticate",
        "proxy-authorization",
        "te",
        "trailer",
        "upgrade",
        "set-cookie",
    )

    private val staticDocExcludeExtensions = listOf(
        ".js", ".mjs", ".css", ".png", ".jpg", ".jpeg", ".webp", ".gif", ".svg", ".ico",
        ".woff2", ".woff", ".ttf", ".otf", ".mp4", ".webm", ".json", ".map",
    )

    // Redirect-safe CookieJar: OkHttp resolves cookies per-hop for the target host and skips public CDNs.
    private val safeCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = Unit

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val host = url.host.lowercase()
            if (publicCdnHosts.any { host == it || host.endsWith(".$it") }) return emptyList()
            val raw = CookieManager.getInstance().getCookie(url.toString()) ?: return emptyList()
            if (raw.isBlank()) return emptyList()
            return raw.split(';')
                .mapNotNull { runCatching { Cookie.parse(url, it.trim()) }.getOrNull() }
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 96
            maxRequestsPerHost = 24
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .cache(httpCache)
            .cookieJar(safeCookieJar)
            .followRedirects(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addNetworkInterceptor { chain ->
                val response = chain.proceed(chain.request())
                val tracker = chain.request().tag(WireTracker::class.java)
                if (tracker != null) {
                    val encoding = response.header("Content-Encoding")?.lowercase().orEmpty()
                    if (encoding.contains("gzip") || encoding.contains("br")) {
                        tracker.wasGzipped.set(true)
                    }
                    val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                    if (contentLength >= 0L) {
                        tracker.encodedBytes.set(contentLength)
                    }
                }
                response
            }
            .build()
    }

    @Volatile
    var currentSettings: AppSettings = AppSettings()

    @Volatile
    var customRules: Map<String, RuleType> = emptyMap()

    @Volatile
    var activePageUrl: String = "https://aistudio.google.com/"

    fun intercept(request: WebResourceRequest): WebResourceResponse? {
        val uri = request.url ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (!request.method.equals("GET", ignoreCase = true)) return null
        if (request.isForMainFrame) return null

        val urlString = uri.toString()
        val safeLogUrl = redactSensitiveParams(urlString)
        val host = uri.host?.lowercase().orEmpty()
        val path = (uri.encodedPath ?: "/").ifEmpty { "/" }
        val referer = request.requestHeaders["Referer"] ?: request.requestHeaders["referer"].orEmpty()
        val pageSection = TrafficClassifier.classifySection(referer.ifBlank { urlString }, activePageUrl)
        val settings = currentSettings

        // 1. Evaluate ad, tracker, telemetry, media, font, and custom domain rules.
        val verdict = FilterRules.evaluate(uri, settings, customRules)
        if (verdict != null && verdict.shouldBlock) {
            onLogCaptured(
                TrafficLogEntity(
                    url = safeLogUrl,
                    host = host,
                    path = path,
                    resourceType = FilterRules.detectResourceType(urlString),
                    action = TrafficAction.BLOCKED.name,
                    category = verdict.category,
                    statusCode = 204,
                    originalBytes = verdict.estimatedAvoidedBytes,
                    transferredBytes = 0L,
                    savedBytes = verdict.estimatedAvoidedBytes,
                    durationMs = 1,
                    isEstimated = true,
                    pageSection = pageSection,
                )
            )
            return if (verdict.category == "App Preview" && isDocumentLike(path)) {
                previewPausedResponse(settings.darkMode)
            } else {
                emptyBlockedResponse(urlString)
            }
        }

        // 2. Skip proxy for scripts/workers/WASM (native Brotli, HTTP/3, V8 bytecode cache) or auth/API hosts.
        val fetchDest = request.requestHeaders["Sec-Fetch-Dest"] ?: request.requestHeaders["sec-fetch-dest"].orEmpty()
        if (!settings.enableGzipAndCache || !FilterRules.shouldProxyThroughOkHttp(uri, fetchDest)) {
            return null
        }

        // 3. Proxy cacheable static asset via OkHttp with real wire-byte tracking.
        val startNs = System.nanoTime()
        val tracker = WireTracker()
        return runCatching {
            val builder = Request.Builder()
                .url(urlString)
                .tag(WireTracker::class.java, tracker)

            // Forward safe headers; cookies are handled per-hop by safeCookieJar.
            request.requestHeaders.forEach { (key, value) ->
                if (key.equals("Origin", true) ||
                    key.equals("Referer", true) ||
                    key.equals("Accept", true) ||
                    key.equals("Accept-Language", true) ||
                    key.equals("User-Agent", true) ||
                    key.startsWith("Sec-Fetch-", ignoreCase = true)
                ) {
                    builder.header(key, value)
                }
            }

            val response = okHttpClient.newCall(builder.build()).execute()
            val body = response.body
            if (body == null || !response.isSuccessful) {
                response.close()
                return null
            }

            val contentTypeHeader = response.header("Content-Type") ?: "application/octet-stream"
            val mimeType = contentTypeHeader.substringBefore(';').trim().ifEmpty { "application/octet-stream" }
            val isBinary = mimeType.startsWith("image/") ||
                mimeType.startsWith("font/") ||
                mimeType.startsWith("video/") ||
                mimeType.startsWith("audio/") ||
                mimeType == "application/octet-stream" ||
                mimeType == "application/wasm"
            val charset = if (isBinary) {
                null
            } else {
                contentTypeHeader.substringAfter("charset=", "").substringBefore(';').trim()
                    .ifEmpty { "utf-8" }
            }
            val fromCache = response.cacheResponse != null && response.networkResponse == null
            val statusCode = response.code
            val resourceType = FilterRules.detectResourceType(urlString, mimeType)

            // Preserve all non-hop-by-hop headers (including CORP, CORS, Vary, X-Content-Type-Options).
            val responseHeaders = mutableMapOf<String, String>()
            response.headers.names().forEach { headerName ->
                if (!hopByHopResponseHeaders.contains(headerName.lowercase())) {
                    response.header(headerName)?.let { responseHeaders[headerName] = it }
                }
            }

            val countingStream = CountingInputStream(body.byteStream()) { decodedBytes ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                val encodedWire = tracker.encodedBytes.get()
                val action: TrafficAction
                val originalBytes: Long
                val transferredBytes: Long
                val savedBytes: Long

                when {
                    fromCache -> {
                        action = TrafficAction.CACHED
                        originalBytes = decodedBytes
                        transferredBytes = 0L
                        savedBytes = decodedBytes
                    }
                    tracker.wasGzipped.get() && encodedWire in 1 until decodedBytes -> {
                        action = TrafficAction.COMPRESSED
                        originalBytes = decodedBytes
                        transferredBytes = encodedWire
                        savedBytes = decodedBytes - encodedWire
                    }
                    else -> {
                        action = TrafficAction.DIRECT
                        val actual = if (encodedWire > 0L) encodedWire else decodedBytes
                        originalBytes = actual
                        transferredBytes = actual
                        savedBytes = 0L
                    }
                }

                if (originalBytes > 0L) {
                    onLogCaptured(
                        TrafficLogEntity(
                            url = safeLogUrl,
                            host = host,
                            path = path,
                            resourceType = resourceType,
                            action = action.name,
                            category = if (fromCache) "Disk Cache" else if (action == TrafficAction.COMPRESSED) "Gzip Wire" else "Static Asset",
                            statusCode = statusCode,
                            originalBytes = originalBytes,
                            transferredBytes = transferredBytes,
                            savedBytes = savedBytes,
                            durationMs = elapsedMs,
                            isEstimated = false,
                            pageSection = pageSection,
                        )
                    )
                }
                response.close()
            }

            WebResourceResponse(
                mimeType,
                charset,
                statusCode,
                response.message.ifBlank { "OK" },
                responseHeaders,
                countingStream,
            )
        }.getOrNull()
    }

    fun getCacheSizeBytes(): Long = runCatching { httpCache.size() }.getOrDefault(0L)

    fun clearCache() {
        runCatching { httpCache.evictAll() }
    }

    private fun redactSensitiveParams(rawUrl: String): String {
        val qIndex = rawUrl.indexOf('?')
        if (qIndex == -1) return rawUrl
        val base = rawUrl.substring(0, qIndex)
        val query = rawUrl.substring(qIndex + 1).substringBefore('#')
        val sanitized = query.split('&').joinToString("&") { pair ->
            val eqIndex = pair.indexOf('=')
            if (eqIndex == -1) {
                pair
            } else {
                val key = pair.substring(0, eqIndex)
                if (sensitiveQueryParams.contains(key.lowercase())) "$key=[REDACTED]" else pair
            }
        }
        return "$base?$sanitized"
    }

    private fun isDocumentLike(path: String): Boolean {
        val lower = path.lowercase()
        return staticDocExcludeExtensions.none { lower.endsWith(it) }
    }

    private fun previewPausedResponse(darkMode: Boolean): WebResourceResponse {
        val bg = if (darkMode) "#1C1D20" else "#F2F2F7"
        val fg = if (darkMode) "#F5F5F7" else "#000000"
        val muted = if (darkMode) "#B5B7BE" else "#636366"
        val card = if (darkMode) "#26272B" else "#FFFFFF"
        val html = """
            <!doctype html>
            <html><head><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{margin:0;height:100vh;display:flex;align-items:center;justify-content:center;
                   background:$bg;color:$fg;font-family:-apple-system,BlinkMacSystemFont,sans-serif;text-align:center;}
              .box{background:$card;padding:24px 20px;border-radius:16px;max-width:280px;margin:16px;}
              h3{margin:0 0 6px;font-size:16px;font-weight:600;}
              p{margin:0;font-size:13px;color:$muted;line-height:1.4;}
            </style></head>
            <body><div class="box"><h3>App Preview Paused</h3>
            <p>Disabled to save mobile data. Re-enable in Settings or the address bar quick menu.</p></div></body></html>
        """.trimIndent()
        return WebResourceResponse(
            "text/html",
            "utf-8",
            200,
            "Paused",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(html.toByteArray(Charsets.UTF_8)),
        )
    }

    private fun emptyBlockedResponse(url: String): WebResourceResponse {
        val lower = url.substringBefore('?').lowercase()
        val mime = when {
            lower.endsWith(".js") || lower.endsWith(".mjs") -> "application/javascript"
            lower.endsWith(".css") -> "text/css"
            lower.endsWith(".svg") -> "image/svg+xml"
            else -> "text/plain"
        }
        return WebResourceResponse(
            mime,
            "utf-8",
            200,
            "Blocked",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(ByteArray(0)),
        )
    }

    private class CountingInputStream(
        delegate: InputStream,
        private val onCloseCallback: (Long) -> Unit,
    ) : FilterInputStream(delegate) {
        private var bytesRead = 0L
        private val reported = AtomicBoolean(false)

        override fun read(): Int {
            val b = super.read()
            if (b != -1) bytesRead++
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = super.read(b, off, len)
            if (count > 0) bytesRead += count
            return count
        }

        override fun close() {
            try {
                super.close()
            } finally {
                if (reported.compareAndSet(false, true)) {
                    onCloseCallback(bytesRead)
                }
            }
        }
    }
}
