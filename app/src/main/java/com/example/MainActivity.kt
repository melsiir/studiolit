// Entry point activity hosting edge-to-edge StudioLite with adaptive NavigationBar/NavigationRail and persistent WebView.
package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppTab
import com.example.ui.StudioLiteViewModel
import com.example.ui.browser.BrowserScreen
import com.example.ui.components.Formatters
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.StudioLiteTheme
import com.example.ui.traffic.TrafficScreen

class MainActivity : ComponentActivity() {
    private val viewModel: StudioLiteViewModel by viewModels {
        StudioLiteViewModel.Factory((application as StudioLiteApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            StudioLiteTheme(darkTheme = settings.darkMode) {
                StudioLiteApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun StudioLiteApp(viewModel: StudioLiteViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val pendingUrl by viewModel.pendingUrl.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val logs by viewModel.filteredLogs.collectAsStateWithLifecycle()
    val consumerTab by viewModel.consumerTab.collectAsStateWithLifecycle()
    val topConsumers by viewModel.topConsumers.collectAsStateWithLifecycle()
    val appTraffic by viewModel.appTrafficSnapshot.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedLog by viewModel.selectedLog.collectAsStateWithLifecycle()
    val domainRules by viewModel.domainRules.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = selectedTab != AppTab.BROWSE) {
        viewModel.selectTab(AppTab.BROWSE)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            // Keep BrowserScreen composed at all times so switching tabs preserves WebView session.
            Box(modifier = contentModifier) {
                BrowserScreen(
                    browserState = browserState,
                    settings = settings,
                    summary = summary,
                    pendingUrl = pendingUrl,
                    proxyEngine = viewModel.proxyEngine,
                    isActiveTab = selectedTab == AppTab.BROWSE,
                    onPendingUrlConsumed = viewModel::consumePendingUrl,
                    onUpdateState = viewModel::updateBrowserState,
                    onToggleDarkMode = viewModel::toggleDarkMode,
                    onToggleAppPreview = viewModel::setBlockAppPreview,
                    onSelectSaverMode = viewModel::setDataSaverMode,
                    onOpenTrafficTab = { viewModel.selectTab(AppTab.TRAFFIC) },
                    onShortcutSelected = viewModel::openShortcut,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (selectedTab != AppTab.BROWSE) Modifier.alpha(0f) else Modifier)
                        .zIndex(if (selectedTab == AppTab.BROWSE) 1f else 0f),
                )

                if (selectedTab == AppTab.TRAFFIC) {
                    TrafficScreen(
                        summary = summary,
                        logs = logs,
                        consumerTab = consumerTab,
                        topConsumers = topConsumers,
                        appTraffic = appTraffic,
                        selectedFilter = selectedFilter,
                        searchQuery = searchQuery,
                        selectedLog = selectedLog,
                        onSelectConsumerTab = viewModel::selectConsumerTab,
                        onConsumerItemClick = viewModel::onConsumerItemClicked,
                        onSelectFilter = viewModel::setFilter,
                        onSearchChange = viewModel::setSearchQuery,
                        onInspectLog = viewModel::inspectLog,
                        onAddDomainRule = viewModel::addDomainRule,
                        onClearLogs = viewModel::clearLogs,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(2f),
                    )
                }

                if (selectedTab == AppTab.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        domainRules = domainRules,
                        cacheSizeBytes = cacheSizeBytes,
                        onSelectSaverMode = viewModel::setDataSaverMode,
                        onToggleAds = viewModel::setBlockAds,
                        onToggleGzipCache = viewModel::setGzipAndCache,
                        onToggleMedia = viewModel::setBlockMedia,
                        onToggleFonts = viewModel::setBlockFonts,
                        onToggleAppPreview = viewModel::setBlockAppPreview,
                        onToggleDarkMode = viewModel::setDarkMode,
                        onAddRule = viewModel::addDomainRule,
                        onDeleteRule = viewModel::deleteDomainRule,
                        onClearCache = viewModel::clearCache,
                        onClearLogs = viewModel::clearLogs,
                        onOpenShortcut = viewModel::openShortcut,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(2f),
                    )
                }
            }
        }

        val ext = LocalStudioColors.current

        if (useRail) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { TabIcon(tab, selected, summary.blockedCount) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                    VerticalDivider(thickness = 0.5.dp, color = ext.hairline.copy(alpha = 0.5f))
                    mainContent(Modifier.weight(1f).fillMaxHeight())
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.statusBars,
                bottomBar = {
                    Box {
                        HorizontalDivider(thickness = 0.5.dp, color = ext.hairline.copy(alpha = 0.55f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                            modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                val trafficLabel = if (tab == AppTab.TRAFFIC && summary.totalSavedBytes > 0L) {
                                    Formatters.formatCompactBytes(summary.totalSavedBytes)
                                } else {
                                    tab.label
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { TabIcon(tab, selected, summary.blockedCount) },
                                    label = { Text(trafficLabel, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                mainContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean, blockedCount: Int) {
    val icon = when (tab) {
        AppTab.BROWSE -> if (selected) Icons.Rounded.Language else Icons.Outlined.Language
        AppTab.TRAFFIC -> if (selected) Icons.Rounded.DataUsage else Icons.Outlined.DataUsage
        AppTab.SETTINGS -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
    }
    if (tab == AppTab.TRAFFIC && blockedCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = LocalStudioColors.current.savingsAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text(text = if (blockedCount > 99) "99+" else "$blockedCount")
                }
            },
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
