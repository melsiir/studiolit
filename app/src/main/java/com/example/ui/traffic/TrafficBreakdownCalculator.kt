// Computes ranked Top Data Consumers breakdowns by AI Studio section, resource type, host, and heaviest assets.
package com.example.ui.traffic

import com.example.data.local.TrafficLogEntity
import com.example.data.model.ConsumerStat
import com.example.data.model.ConsumerTab

object TrafficBreakdownCalculator {
    private const val MAX_ITEMS = 6

    fun build(logs: List<TrafficLogEntity>, tab: ConsumerTab): List<ConsumerStat> {
        if (logs.isEmpty()) return emptyList()

        return when (tab) {
            ConsumerTab.SECTION -> groupByKey(
                logs = logs,
                keySelector = { it.pageSection.ifBlank { "Studio Home" } },
                subtitleBuilder = { count, blocked ->
                    if (blocked > 0) "$count req • $blocked blocked" else "$count req"
                },
            )
            ConsumerTab.TYPE -> groupByKey(
                logs = logs,
                keySelector = { it.resourceType },
                subtitleBuilder = { count, blocked ->
                    if (blocked > 0) "$count files • $blocked blocked" else "$count files"
                },
            )
            ConsumerTab.HOST -> groupByKey(
                logs = logs,
                keySelector = { it.host },
                subtitleBuilder = { count, blocked ->
                    if (blocked > 0) "$count req • $blocked blocked" else "$count req"
                },
            )
            ConsumerTab.ASSETS -> topAssets(logs)
        }
    }

    private fun groupByKey(
        logs: List<TrafficLogEntity>,
        keySelector: (TrafficLogEntity) -> String,
        subtitleBuilder: (count: Int, blocked: Int) -> String,
    ): List<ConsumerStat> {
        val grouped = logs.groupBy(keySelector)
        val totalTransferred = logs.sumOf { it.transferredBytes }
        val denominator = if (totalTransferred > 0L) totalTransferred else logs.sumOf { it.originalBytes }

        return grouped.entries.map { (key, entries) ->
            val transferred = entries.sumOf { it.transferredBytes }
            val saved = entries.sumOf { it.savedBytes }
            val blocked = entries.count { it.action == "BLOCKED" }
            val basis = if (totalTransferred > 0L) transferred else entries.sumOf { it.originalBytes }
            val share = if (denominator > 0L) (basis.toFloat() / denominator.toFloat()) * 100f else 0f

            ConsumerStat(
                id = key,
                label = key,
                subtitle = subtitleBuilder(entries.size, blocked),
                transferredBytes = transferred,
                savedBytes = saved,
                requestCount = entries.size,
                sharePercent = share.coerceIn(0f, 100f),
                filterQuery = key,
            )
        }.sortedWith(
            compareByDescending<ConsumerStat> { it.transferredBytes }
                .thenByDescending { it.savedBytes },
        ).take(MAX_ITEMS)
    }

    private fun topAssets(logs: List<TrafficLogEntity>): List<ConsumerStat> {
        val sorted = logs.sortedWith(
            compareByDescending<TrafficLogEntity> { it.transferredBytes }
                .thenByDescending { it.originalBytes },
        ).take(MAX_ITEMS)

        val totalTransferred = logs.sumOf { it.transferredBytes }
        val denominator = if (totalTransferred > 0L) totalTransferred else logs.sumOf { it.originalBytes }

        return sorted.map { log ->
            val fileName = log.path.substringAfterLast('/').ifBlank { log.host }
            val basis = if (totalTransferred > 0L) log.transferredBytes else log.originalBytes
            val share = if (denominator > 0L) (basis.toFloat() / denominator.toFloat()) * 100f else 0f
            ConsumerStat(
                id = "asset_${log.id}",
                label = fileName,
                subtitle = "${log.resourceType} • ${log.host}",
                transferredBytes = log.transferredBytes,
                savedBytes = log.savedBytes,
                requestCount = 1,
                sharePercent = share.coerceIn(0f, 100f),
                logId = log.id,
            )
        }
    }
}
