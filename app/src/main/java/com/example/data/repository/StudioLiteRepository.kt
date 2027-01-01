// Coordinates Room traffic logs (batched writes), custom domain rules, DataStore settings, and the OkHttp traffic proxy.
package com.example.data.repository

import com.example.data.local.DomainRuleEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.StudioLiteDao
import com.example.data.local.TrafficLogEntity
import com.example.data.model.AppSettings
import com.example.data.model.DataSaverMode
import com.example.data.model.RuleType
import com.example.data.model.TrafficSummary
import com.example.data.network.TrafficProxyEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class StudioLiteRepository(
    private val dao: StudioLiteDao,
    private val prefs: PreferencesStore,
    val proxyEngine: TrafficProxyEngine,
    private val scope: CoroutineScope,
) {
    private val logChannel = Channel<TrafficLogEntity>(capacity = Channel.UNLIMITED)
    private val insertsSinceTrim = AtomicInteger(0)

    val settings: Flow<AppSettings> = prefs.settingsFlow
    val recentLogs: Flow<List<TrafficLogEntity>> = dao.observeRecentLogs()
    val domainRules: Flow<List<DomainRuleEntity>> = dao.observeDomainRules()

    val summary: Flow<TrafficSummary> = dao.observeAggregate().map { agg ->
        TrafficSummary(
            totalRequests = agg.totalRequests,
            compressedCount = agg.compressedCount,
            cachedCount = agg.cachedCount,
            blockedCount = agg.blockedCount,
            totalOriginalBytes = agg.totalOriginalBytes,
            totalTransferredBytes = agg.totalTransferredBytes,
            totalSavedBytes = agg.totalSavedBytes,
            avgDurationMs = agg.avgDurationMs.toInt(),
        )
    }

    init {
        scope.launch(Dispatchers.IO) {
            prefs.settingsFlow.collect { proxyEngine.currentSettings = it }
        }
        scope.launch(Dispatchers.IO) {
            dao.observeDomainRules().collect { rules ->
                proxyEngine.customRules = rules.associate { rule ->
                    rule.domain.lowercase() to (runCatching { RuleType.valueOf(rule.ruleType) }.getOrDefault(RuleType.BLOCK))
                }
            }
        }
        // Batch high-frequency request logs into single SQLite transactions to avoid DB/Flow storms.
        scope.launch(Dispatchers.IO) {
            val buffer = ArrayList<TrafficLogEntity>(BATCH_SIZE)
            while (isActive) {
                val first = logChannel.receive()
                buffer.add(first)
                delay(BATCH_WINDOW_MS)
                while (buffer.size < BATCH_SIZE) {
                    val next = logChannel.tryReceive().getOrNull() ?: break
                    buffer.add(next)
                }
                flushBuffer(buffer)
                // Drain any remaining queued entries if load burst exceeded one batch.
                while (true) {
                    while (buffer.size < BATCH_SIZE) {
                        val next = logChannel.tryReceive().getOrNull() ?: break
                        buffer.add(next)
                    }
                    if (buffer.isEmpty()) break
                    flushBuffer(buffer)
                }
            }
        }
    }

    private suspend fun flushBuffer(buffer: ArrayList<TrafficLogEntity>) {
        if (buffer.isEmpty()) return
        val batch = buffer.toList()
        buffer.clear()
        dao.insertLogs(batch)
        if (insertsSinceTrim.addAndGet(batch.size) >= TRIM_THRESHOLD) {
            insertsSinceTrim.set(0)
            dao.trimLogs()
        }
    }

    fun recordLog(log: TrafficLogEntity) {
        logChannel.trySend(log)
    }

    suspend fun clearLogs() {
        while (logChannel.tryReceive().isSuccess) {
            // Drop any buffered pre-clear entries so cleared stats stay at zero.
        }
        insertsSinceTrim.set(0)
        dao.clearAllLogs()
    }

    suspend fun addDomainRule(domain: String, type: RuleType) {
        val normalized = normalizeDomain(domain)
        if (normalized.isNotEmpty()) {
            dao.upsertRule(DomainRuleEntity(domain = normalized, ruleType = type.name))
        }
    }

    suspend fun deleteDomainRule(domain: String) = dao.deleteRule(domain)

    suspend fun setDarkMode(enabled: Boolean) = prefs.setDarkMode(enabled)

    suspend fun setDataSaverMode(mode: DataSaverMode) = prefs.setDataSaverMode(mode)

    suspend fun setBlockAds(enabled: Boolean) = prefs.setBlockAds(enabled)

    suspend fun setGzipAndCache(enabled: Boolean) = prefs.setGzipAndCache(enabled)

    suspend fun setBlockMedia(enabled: Boolean) = prefs.setBlockMedia(enabled)

    suspend fun setBlockFonts(enabled: Boolean) = prefs.setBlockFonts(enabled)

    suspend fun setBlockAppPreview(enabled: Boolean) = prefs.setBlockAppPreview(enabled)

    suspend fun setShowSavedDataInUrlBar(enabled: Boolean) = prefs.setShowSavedDataInUrlBar(enabled)

    fun getCacheSizeBytes(): Long = proxyEngine.getCacheSizeBytes()

    fun clearHttpCache() = proxyEngine.clearCache()

    private fun normalizeDomain(raw: String): String {
        return raw.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore('?')
            .trim()
    }

    private companion object {
        const val BATCH_SIZE = 25
        const val BATCH_WINDOW_MS = 400L
        const val TRIM_THRESHOLD = 100
    }
}
