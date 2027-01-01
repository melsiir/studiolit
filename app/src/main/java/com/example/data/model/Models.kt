// Defines domain models, saver presets, navigation tabs, traffic states, and AI Studio shortcuts.
package com.example.data.model

enum class AppTab(val label: String) {
    BROWSE("Browse"),
    TRAFFIC("Traffic"),
    SETTINGS("Settings"),
}

enum class DataSaverMode(val label: String, val description: String) {
    OFF("Off", "Full quality, logging only"),
    BALANCED("Balanced", "Gzip, cache & ad blocking"),
    ULTRA("Ultra", "Blocks video & decorative fonts"),
}

enum class TrafficAction(val label: String) {
    COMPRESSED("Compressed"),
    CACHED("Cached"),
    BLOCKED("Blocked"),
    DIRECT("Direct"),
}

enum class TrafficFilter(val label: String) {
    ALL("All"),
    COMPRESSED("Compressed"),
    CACHED("Cached"),
    BLOCKED("Blocked"),
    DIRECT("Direct"),
}

enum class RuleType {
    ALLOW,
    BLOCK,
}

enum class ConsumerTab(val label: String) {
    SECTION("Section"),
    TYPE("Type"),
    HOST("Host"),
    ASSETS("Assets"),
}

data class ConsumerStat(
    val id: String,
    val label: String,
    val subtitle: String,
    val transferredBytes: Long,
    val savedBytes: Long,
    val requestCount: Int,
    val sharePercent: Float,
    val filterQuery: String = "",
    val logId: Long? = null,
)

data class AppTrafficSnapshot(
    val totalUidBytes: Long = 0L,
    val unproxiedBytes: Long = 0L,
    val supported: Boolean = false,
)

data class AppSettings(
    val darkMode: Boolean = true,
    val dataSaverMode: DataSaverMode = DataSaverMode.BALANCED,
    val blockAdsAndTrackers: Boolean = true,
    val enableGzipAndCache: Boolean = true,
    val blockHeavyMedia: Boolean = false,
    val blockNonEssentialFonts: Boolean = false,
    val blockAppPreview: Boolean = false,
    val showSavedDataInUrlBar: Boolean = true,
)

data class TrafficSummary(
    val totalRequests: Int = 0,
    val compressedCount: Int = 0,
    val cachedCount: Int = 0,
    val blockedCount: Int = 0,
    val totalOriginalBytes: Long = 0L,
    val totalTransferredBytes: Long = 0L,
    val totalSavedBytes: Long = 0L,
    val avgDurationMs: Int = 0,
) {
    val savingsPercent: Float
        get() = if (totalOriginalBytes <= 0L) 0f
        else ((totalSavedBytes.toFloat() / totalOriginalBytes.toFloat()) * 100f).coerceIn(0f, 100f)
}

data class AiShortcut(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
)

object AiStudioShortcuts {
    const val HOME_URL = "https://aistudio.google.com/"

    val items = listOf(
        AiShortcut("home", "AI Studio Home", "Workspace & recent prompts", "https://aistudio.google.com/"),
        AiShortcut("prompts", "New Prompt", "Start a chat or prompt", "https://aistudio.google.com/prompts/new_chat"),
        AiShortcut("build", "Build Apps", "Prompt-to-app workspace", "https://aistudio.google.com/apps"),
        AiShortcut("keys", "API Keys", "Manage Gemini keys", "https://aistudio.google.com/app/apikey"),
        AiShortcut("docs", "Gemini Docs", "Models & guides", "https://ai.google.dev/gemini-api/docs"),
    )
}
