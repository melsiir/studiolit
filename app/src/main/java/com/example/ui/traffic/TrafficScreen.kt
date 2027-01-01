// Displays the real-time data savings dashboard, Canvas gauge, filters, and searchable traffic log.
package com.example.ui.traffic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrafficLogEntity
import com.example.data.model.AppTrafficSnapshot
import com.example.data.model.ConsumerStat
import com.example.data.model.ConsumerTab
import com.example.data.model.RuleType
import com.example.data.model.TrafficAction
import com.example.data.model.TrafficFilter
import com.example.data.model.TrafficSummary
import com.example.ui.components.Formatters
import com.example.ui.components.IosGroupedCard
import com.example.ui.components.IosIconBadge
import com.example.ui.components.IosInsetDivider
import com.example.ui.components.IosOverlayHeader
import com.example.ui.components.MetricTile
import com.example.ui.components.SavingsGauge
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalStudioColors

@Composable
fun TrafficScreen(
    summary: TrafficSummary,
    logs: List<TrafficLogEntity>,
    consumerTab: ConsumerTab,
    topConsumers: List<ConsumerStat>,
    appTraffic: AppTrafficSnapshot,
    selectedFilter: TrafficFilter,
    searchQuery: String,
    selectedLog: TrafficLogEntity?,
    onSelectConsumerTab: (ConsumerTab) -> Unit,
    onConsumerItemClick: (ConsumerStat) -> Unit,
    onSelectFilter: (TrafficFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onInspectLog: (TrafficLogEntity?) -> Unit,
    onAddDomainRule: (String, RuleType) -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    showDoneButton: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val ext = LocalStudioColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IosOverlayHeader(
            title = stringResource(R.string.traffic_title),
            showDoneButton = showDoneButton,
            onDone = onBack,
            doneTestTag = "traffic_done_button",
            actions = {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("traffic_open_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.action_open_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onClearLogs,
                    enabled = summary.totalRequests > 0,
                    modifier = Modifier.testTag("clear_logs_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.action_clear_logs),
                        tint = if (summary.totalRequests > 0) ext.blockedAccent else ext.textTertiary,
                    )
                }
            },
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {

            // Hero Gauge Card
            item {
                IosGroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SavingsGauge(percent = summary.savingsPercent)
                        Spacer(Modifier.width(18.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column {
                                Text(
                                    text = "Total Data Saved",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = Formatters.formatBytes(summary.totalSavedBytes),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMonoFamily,
                                    ),
                                    color = ext.savingsAccent,
                                )
                            }
                            Column {
                                Text(
                                    text = "Mobile Data Used",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = Formatters.formatBytes(summary.totalTransferredBytes),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "${summary.totalRequests} intercepted requests",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textTertiary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Breakdown Metric Tiles
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricTile(
                        label = "Gzip",
                        value = "${summary.compressedCount}",
                        accent = ext.savingsAccent,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Cached",
                        value = "${summary.cachedCount}",
                        accent = ext.cacheAccent,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Blocked",
                        value = "${summary.blockedCount}",
                        accent = ext.blockedAccent,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Avg ms",
                        value = "${summary.avgDurationMs}",
                        accent = ext.warningAccent,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
            }

            // Top Data Consumers Breakdown Card
            if (topConsumers.isNotEmpty() || (appTraffic.supported && appTraffic.totalUidBytes > 0L)) {
                item {
                    TopConsumersCard(
                        selectedTab = consumerTab,
                        items = topConsumers,
                        appTraffic = appTraffic,
                        onSelectTab = onSelectConsumerTab,
                        onItemClick = onConsumerItemClick,
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }

            // Search Field
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_logs_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.hairline.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("traffic_search_input"),
                )
                Spacer(Modifier.height(10.dp))
            }

            // Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrafficFilter.entries.forEach { filter ->
                        val selected = filter == selectedFilter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ext.hairline.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("filter_chip_${filter.name.lowercase()}"),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Empty State or Live Log Rows
            if (logs.isEmpty()) {
                item {
                    IosGroupedCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.empty_log_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.empty_log_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(logs, key = { _, item -> item.id }) { index, log ->
                    val isFirst = index == 0
                    val isLast = index == logs.lastIndex
                    val shape = RoundedCornerShape(
                        topStart = if (isFirst) 16.dp else 0.dp,
                        topEnd = if (isFirst) 16.dp else 0.dp,
                        bottomStart = if (isLast) 16.dp else 0.dp,
                        bottomEnd = if (isLast) 16.dp else 0.dp,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surface)
                            .then(
                                if (isFirst || isLast) {
                                    Modifier.border(
                                        width = 0.5.dp,
                                        color = ext.hairline.copy(alpha = if (ext.isDark) 0.4f else 0.6f),
                                        shape = shape,
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        TrafficLogRow(
                            log = log,
                            onClick = { onInspectLog(log) },
                        )
                        if (!isLast) {
                            IosInsetDivider(startPaddingDp = 56)
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(20.dp).navigationBarsPadding())
            }
        }
    }

    if (selectedLog != null) {
        LogDetailSheet(
            log = selectedLog,
            onDismiss = { onInspectLog(null) },
            onAddRule = onAddDomainRule,
        )
    }
}

@Composable
private fun TrafficLogRow(
    log: TrafficLogEntity,
    onClick: () -> Unit,
) {
    val ext = LocalStudioColors.current
    val (accent, container, badgeText) = when (log.action) {
        TrafficAction.COMPRESSED.name -> Triple(ext.savingsAccent, ext.savingsContainer, "GZIP")
        TrafficAction.CACHED.name -> Triple(ext.cacheAccent, ext.cacheContainer, "CACHE")
        TrafficAction.BLOCKED.name -> Triple(ext.blockedAccent, ext.blockedContainer, "BLOCK")
        else -> Triple(MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant, "DIRECT")
    }
    val icon = when {
        log.action == TrafficAction.BLOCKED.name -> Icons.Rounded.Block
        log.action == TrafficAction.CACHED.name -> Icons.Rounded.Cached
        log.action == TrafficAction.COMPRESSED.name -> Icons.Rounded.Compress
        log.resourceType == "JS" || log.resourceType == "CSS" -> Icons.Rounded.Code
        log.resourceType == "IMG" -> Icons.Rounded.Image
        log.resourceType == "FONT" -> Icons.Rounded.FontDownload
        log.resourceType == "VIDEO" -> Icons.Rounded.Videocam
        else -> Icons.Rounded.Public
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .testTag("traffic_log_row_${log.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IosIconBadge(icon = icon, tint = accent, containerColor = container)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = log.host,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                StatusPill(text = badgeText, textColor = accent, containerColor = container)
            }
            Text(
                text = "${log.pageSection} • ${log.resourceType} • ${log.path}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            val deltaLabel = when {
                log.savedBytes > 0L && log.isEstimated -> "-${Formatters.formatCompactBytes(log.savedBytes)}*"
                log.savedBytes > 0L -> "-${Formatters.formatCompactBytes(log.savedBytes)}"
                else -> Formatters.formatCompactBytes(log.transferredBytes)
            }
            Text(
                text = deltaLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (log.savedBytes > 0L) ext.savingsAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${log.durationMs}ms",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = ext.textTertiary,
            )
        }
    }
}
