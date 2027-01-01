// Provides iOS-style grouped settings for data saver mode, blocker toggles, custom domain rules, cache control, and shortcuts.
package com.example.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FontDownloadOff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DomainRuleEntity
import com.example.data.model.AiStudioShortcuts
import com.example.data.model.AppSettings
import com.example.data.model.DataSaverMode
import com.example.data.model.RuleType
import com.example.ui.components.Formatters
import com.example.ui.components.IosActionRow
import com.example.ui.components.IosGroupedCard
import com.example.ui.components.IosInsetDivider
import com.example.ui.components.IosOverlayHeader
import com.example.ui.components.IosSectionHeader
import com.example.ui.components.IosSegmentedControl
import com.example.ui.components.IosToggleRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalStudioColors

@Composable
fun SettingsScreen(
    settings: AppSettings,
    domainRules: List<DomainRuleEntity>,
    cacheSizeBytes: Long,
    onSelectSaverMode: (DataSaverMode) -> Unit,
    onToggleAds: (Boolean) -> Unit,
    onToggleGzipCache: (Boolean) -> Unit,
    onToggleMedia: (Boolean) -> Unit,
    onToggleFonts: (Boolean) -> Unit,
    onToggleAppPreview: (Boolean) -> Unit,
    onToggleShowSavedInBar: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onAddRule: (String, RuleType) -> Unit,
    onDeleteRule: (String) -> Unit,
    onClearCache: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenShortcut: (String) -> Unit,
    onBack: () -> Unit,
    showDoneButton: Boolean = true,
    backLabel: String = stringResource(R.string.action_done),
    modifier: Modifier = Modifier,
) {
    val ext = LocalStudioColors.current
    var newDomain by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IosOverlayHeader(
            title = stringResource(R.string.settings_title),
            showDoneButton = showDoneButton,
            onDone = onBack,
            doneTestTag = "settings_done_button",
            doneLabel = backLabel,
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) {

            // Data Saver Preset Selector
            item {
                IosSectionHeader("Data Saver Preset", Modifier.padding(top = 4.dp))
                IosGroupedCard {
                    Column(modifier = Modifier.padding(12.dp)) {
                        IosSegmentedControl(
                            options = DataSaverMode.entries,
                            selected = settings.dataSaverMode,
                            label = { it.label },
                            onSelect = onSelectSaverMode,
                            testTagPrefix = "settings_saver",
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = settings.dataSaverMode.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            // Engine Toggles
            item {
                IosSectionHeader("Traffic Controls")
                IosGroupedCard {
                    IosToggleRow(
                        title = "Ad & Tracker Blocker",
                        subtitle = "Drops ads, analytics & telemetry beacons",
                        icon = Icons.Rounded.Shield,
                        iconTint = ext.blockedAccent,
                        iconContainer = ext.blockedContainer,
                        checked = settings.blockAdsAndTrackers,
                        onCheckedChange = onToggleAds,
                        testTag = "toggle_ad_blocker",
                    )
                    IosInsetDivider()
                    IosToggleRow(
                        title = "Gzip & Disk Cache",
                        subtitle = "Compresses wire bytes & reuses static assets",
                        icon = Icons.Rounded.Cached,
                        iconTint = ext.cacheAccent,
                        iconContainer = ext.cacheContainer,
                        checked = settings.enableGzipAndCache,
                        onCheckedChange = onToggleGzipCache,
                        testTag = "toggle_gzip_cache",
                    )
                    IosInsetDivider()
                    IosToggleRow(
                        title = "Block Heavy Videos",
                        subtitle = "Skips MP4/WebM streams & autoplay",
                        icon = Icons.Rounded.VideocamOff,
                        iconTint = ext.warningAccent,
                        iconContainer = ext.warningContainer,
                        checked = settings.blockHeavyMedia,
                        onCheckedChange = onToggleMedia,
                        testTag = "toggle_block_media",
                    )
                    IosInsetDivider()
                    IosToggleRow(
                        title = "Block Decorative Fonts",
                        subtitle = "Keeps Material icons intact",
                        icon = Icons.Rounded.FontDownloadOff,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        iconContainer = MaterialTheme.colorScheme.primaryContainer,
                        checked = settings.blockNonEssentialFonts,
                        onCheckedChange = onToggleFonts,
                        testTag = "toggle_block_fonts",
                    )
                    IosInsetDivider()
                    IosToggleRow(
                        title = stringResource(R.string.toggle_app_preview_title),
                        subtitle = stringResource(R.string.toggle_app_preview_subtitle),
                        icon = Icons.Rounded.VisibilityOff,
                        iconTint = ext.blockedAccent,
                        iconContainer = ext.blockedContainer,
                        checked = settings.blockAppPreview,
                        onCheckedChange = onToggleAppPreview,
                        testTag = "toggle_block_app_preview",
                    )
                    IosInsetDivider()
                    IosToggleRow(
                        title = "Dark Mode (Low Light)",
                        subtitle = "OLED theme + dims AI Studio web page",
                        icon = Icons.Rounded.DarkMode,
                        iconTint = ext.savingsAccent,
                        iconContainer = ext.savingsContainer,
                        checked = settings.darkMode,
                        onCheckedChange = onToggleDarkMode,
                        testTag = "toggle_dark_mode",
                    )
                    IosInsetDivider()
                    IosToggleRow(
                        title = stringResource(R.string.toggle_show_saved_bar_title),
                        subtitle = stringResource(R.string.toggle_show_saved_bar_subtitle),
                        icon = Icons.Rounded.DataUsage,
                        iconTint = ext.savingsAccent,
                        iconContainer = ext.savingsContainer,
                        checked = settings.showSavedDataInUrlBar,
                        onCheckedChange = onToggleShowSavedInBar,
                        testTag = "toggle_show_saved_url_bar",
                    )
                }
            }

            // Custom Domain Rules
            item {
                IosSectionHeader("Custom Domain Rules")
                IosGroupedCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        OutlinedTextField(
                            value = newDomain,
                            onValueChange = { newDomain = it },
                            placeholder = { Text(stringResource(R.string.domain_placeholder)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = ext.hairline.copy(alpha = 0.7f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_domain_input"),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (newDomain.isNotBlank()) {
                                        onAddRule(newDomain, RuleType.ALLOW)
                                        newDomain = ""
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("add_allow_rule_button"),
                            ) {
                                Text("Allow")
                            }
                            Button(
                                onClick = {
                                    if (newDomain.isNotBlank()) {
                                        onAddRule(newDomain, RuleType.BLOCK)
                                        newDomain = ""
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.blockedAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("add_block_rule_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = stringResource(R.string.cd_add_rule),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Block")
                            }
                        }
                    }

                    if (domainRules.isNotEmpty()) {
                        IosInsetDivider(14)
                        domainRules.forEachIndexed { index, rule ->
                            val isBlock = rule.ruleType == RuleType.BLOCK.name
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = rule.domain,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                StatusPill(
                                    text = rule.ruleType,
                                    textColor = if (isBlock) ext.blockedAccent else ext.savingsAccent,
                                    containerColor = if (isBlock) ext.blockedContainer else ext.savingsContainer,
                                )
                                IconButton(
                                    onClick = { onDeleteRule(rule.domain) },
                                    modifier = Modifier.testTag("delete_rule_${rule.domain}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_rule),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            if (index < domainRules.lastIndex) {
                                IosInsetDivider(14)
                            }
                        }
                    }
                }
            }

            // Storage & Stats
            item {
                IosSectionHeader("Storage & Counters")
                IosGroupedCard {
                    IosActionRow(
                        title = stringResource(R.string.action_clear_cache),
                        subtitle = "Local 50 MB static asset disk cache",
                        trailingText = Formatters.formatBytes(cacheSizeBytes),
                        icon = Icons.Rounded.CleaningServices,
                        iconTint = ext.cacheAccent,
                        iconContainer = ext.cacheContainer,
                        onClick = onClearCache,
                        testTag = "clear_cache_button",
                    )
                    IosInsetDivider()
                    IosActionRow(
                        title = stringResource(R.string.action_reset_stats),
                        subtitle = "Deletes saved history & byte counters",
                        icon = Icons.Rounded.DeleteSweep,
                        iconTint = ext.blockedAccent,
                        iconContainer = ext.blockedContainer,
                        titleColor = ext.blockedAccent,
                        onClick = onClearLogs,
                        testTag = "reset_stats_button",
                    )
                }
            }

            // AI Studio Shortcuts
            item {
                IosSectionHeader("AI Studio Shortcuts")
                IosGroupedCard {
                    AiStudioShortcuts.items.forEachIndexed { index, shortcut ->
                        val icon = when (shortcut.id) {
                            "home" -> Icons.Rounded.Home
                            "prompts" -> Icons.Rounded.AutoAwesome
                            "build" -> Icons.Rounded.Build
                            "keys" -> Icons.Rounded.Key
                            else -> Icons.Rounded.Description
                        }
                        IosActionRow(
                            title = shortcut.title,
                            subtitle = shortcut.subtitle,
                            icon = icon,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconContainer = MaterialTheme.colorScheme.primaryContainer,
                            onClick = { onOpenShortcut(shortcut.url) },
                            testTag = "settings_shortcut_${shortcut.id}",
                        )
                        if (index < AiStudioShortcuts.items.lastIndex) {
                            IosInsetDivider()
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Blocked tracker entries marked with * show estimated avoided payload sizes. Compression and disk cache savings are measured directly from HTTP headers and stream byte counts.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textTertiary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Spacer(Modifier.height(20.dp).navigationBarsPadding())
            }
        }
    }
}
