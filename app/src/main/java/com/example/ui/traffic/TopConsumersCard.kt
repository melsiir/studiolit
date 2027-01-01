// Reusable iOS-style Top Data Consumers card ranking bandwidth by section, resource type, host, or heaviest assets.
package com.example.ui.traffic

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppTrafficSnapshot
import com.example.data.model.ConsumerStat
import com.example.data.model.ConsumerTab
import com.example.ui.components.Formatters
import com.example.ui.components.IosGroupedCard
import com.example.ui.components.IosInsetDivider
import com.example.ui.components.IosSegmentedControl
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalStudioColors

@Composable
fun TopConsumersCard(
    selectedTab: ConsumerTab,
    items: List<ConsumerStat>,
    appTraffic: AppTrafficSnapshot,
    onSelectTab: (ConsumerTab) -> Unit,
    onItemClick: (ConsumerStat) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalStudioColors.current
    val maxBytes = remember(items) {
        items.maxOfOrNull { maxOf(it.transferredBytes, it.savedBytes) }?.coerceAtLeast(1L) ?: 1L
    }

    IosGroupedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Top Data Consumers",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Tap to filter",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textTertiary,
                )
            }
            Spacer(Modifier.height(10.dp))
            IosSegmentedControl(
                options = ConsumerTab.entries,
                selected = selectedTab,
                label = { it.label },
                onSelect = onSelectTab,
                testTagPrefix = "consumer_tab",
            )
        }

        if (items.isNotEmpty()) {
            IosInsetDivider(startPaddingDp = 14)
            items.forEachIndexed { index, item ->
                val accent = when (index) {
                    0 -> ext.blockedAccent
                    1 -> ext.warningAccent
                    2 -> MaterialTheme.colorScheme.primary
                    else -> ext.cacheAccent
                }
                val basis = if (item.transferredBytes > 0L) item.transferredBytes else item.savedBytes
                val barFraction by animateFloatAsState(
                    targetValue = (basis.toFloat() / maxBytes.toFloat()).coerceIn(0.03f, 1f),
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "consumer_bar_$index",
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onItemClick(item) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("consumer_row_${selectedTab.name.lowercase()}_$index"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(20.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = accent,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            val primaryValue = if (item.transferredBytes > 0L) {
                                Formatters.formatCompactBytes(item.transferredBytes)
                            } else {
                                "0B"
                            }
                            Text(
                                text = primaryValue,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (item.savedBytes > 0L) {
                                    "↓ ${Formatters.formatCompactBytes(item.savedBytes)}"
                                } else {
                                    Formatters.formatPercent(item.sharePercent)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = if (item.savedBytes > 0L) ext.savingsAccent else ext.textTertiary,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.55f else 0.7f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(barFraction)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(accent),
                        )
                    }
                }
                if (index < items.lastIndex) {
                    IosInsetDivider(startPaddingDp = 38)
                }
            }
        }

        // Honest app-wide UID traffic delta covering unproxied POST/WebSocket/Gemini streams
        if (appTraffic.supported && appTraffic.totalUidBytes > 0L) {
            IosInsetDivider(startPaddingDp = 14)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "API, Sign-In & Streaming (Unproxied)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Total app network: ${Formatters.formatBytes(appTraffic.totalUidBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = Formatters.formatCompactBytes(appTraffic.unproxiedBytes),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = ext.warningAccent,
                )
            }
        }
    }
}
