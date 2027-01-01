// Coordinates Room traffic logs, custom domain rules, DataStore settings, and the OkHttp traffic proxy.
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class StudioLiteRepository(
    private val dao: StudioLiteDao,
    private val prefs: PreferencesStore,
    val proxyEngine: TrafficProxyEngine,
    private val scope: CoroutineScope,
) {
    private val insertCounter = AtomicInteger(0)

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
    }

    fun recordLog(log: TrafficLogEntity) {
        scope.launch(Dispatchers.IO) {
            dao.insertLog(log)
            if (insertCounter.incrementAndGet() % 50 == 0) {
                dao.trimLogs()
            }
        }
    }

    suspend fun clearLogs() = dao.clearAllLogs()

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
}
