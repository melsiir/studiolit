// Bottom sheet displaying full details for a single intercepted traffic request with block/allow controls.
package com.example.ui.traffic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrafficLogEntity
import com.example.data.model.RuleType
import com.example.data.model.TrafficAction
import com.example.ui.components.Formatters
import com.example.ui.components.IosGroupedCard
import com.example.ui.components.IosInsetDivider
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogDetailSheet(
    log: TrafficLogEntity,
    onDismiss: () -> Unit,
    onAddRule: (String, RuleType) -> Unit,
) {
    val ext = LocalStudioColors.current
    val (accent, container) = when (log.action) {
        TrafficAction.COMPRESSED.name -> ext.savingsAccent to ext.savingsContainer
        TrafficAction.CACHED.name -> ext.cacheAccent to ext.cacheContainer
        TrafficAction.BLOCKED.name -> ext.blockedAccent to ext.blockedContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = "${log.action} • ${log.resourceType}",
                    textColor = accent,
                    containerColor = container,
                    showDot = true,
                )
                Text(
                    text = Formatters.formatTime(log.timestamp),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = log.host,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = log.url,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(16.dp))
            IosGroupedCard {
                DetailRow("Section", log.pageSection.ifBlank { "Studio Home" })
                IosInsetDivider(14)
                DetailRow("Category", log.category)
                IosInsetDivider(14)
                DetailRow("HTTP Status", "${log.statusCode}")
                IosInsetDivider(14)
                DetailRow(
                    label = if (log.isEstimated) "Avoided Payload (est.)" else "Original Size",
                    value = Formatters.formatBytes(log.originalBytes),
                    mono = true,
                )
                IosInsetDivider(14)
                DetailRow(
                    label = "Mobile Data Used",
                    value = Formatters.formatBytes(log.transferredBytes),
                    mono = true,
                )
                IosInsetDivider(14)
                DetailRow(
                    label = if (log.isEstimated) "Saved (est.)" else "Saved",
                    value = Formatters.formatBytes(log.savedBytes),
                    valueColor = ext.savingsAccent,
                    mono = true,
                )
                IosInsetDivider(14)
                DetailRow("Latency", "${log.durationMs} ms", mono = true)
            }

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onAddRule(log.host, RuleType.ALLOW)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detail_allow_domain"),
                ) {
                    Text("Allow Host")
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = {
                        onAddRule(log.host, RuleType.BLOCK)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.blockedAccent),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detail_block_domain"),
                ) {
                    Text("Block Host")
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    mono: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (mono) JetBrainsMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily,
            ),
            color = valueColor,
        )
    }
}
