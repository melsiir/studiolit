// Entry point activity hosting full-bleed edge-to-edge StudioLite with smooth iOS-style overlay transitions.
package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppTab
import com.example.ui.StudioLiteViewModel
import com.example.ui.browser.BrowserScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.LocalStudioColors
import com.example.ui.theme.StudioLiteTheme
import com.example.ui.traffic.TrafficScreen

// Deceleration curve matching Apple iOS sheet and navigation push transitions.
private val IosEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val SHEET_DURATION_MS = 320
private const val PUSH_DURATION_MS = 300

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
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var settingsReturnToTraffic by remember { mutableStateOf(false) }

    val openTab: (AppTab) -> Unit = { target ->
        if (target == AppTab.SETTINGS) {
            settingsReturnToTraffic = (selectedTab == AppTab.TRAFFIC)
        } else if (target == AppTab.BROWSE) {
            settingsReturnToTraffic = false
        }
        viewModel.selectTab(target)
    }

    val closeSettings: () -> Unit = {
        val dest = if (settingsReturnToTraffic) AppTab.TRAFFIC else AppTab.BROWSE
        settingsReturnToTraffic = false
        viewModel.selectTab(dest)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = selectedTab != AppTab.BROWSE) {
        if (selectedTab == AppTab.SETTINGS) {
            closeSettings()
        } else {
            viewModel.selectTab(AppTab.BROWSE)
        }
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (selectedTab == AppTab.BROWSE) 0f else 0.28f,
        animationSpec = tween(durationMillis = SHEET_DURATION_MS, easing = IosEase),
        label = "overlay_scrim",
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val ext = LocalStudioColors.current

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            // Keep BrowserScreen mounted underneath overlays so Traffic/Settings never reload WebView.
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
                    onOpenTrafficTab = { openTab(AppTab.TRAFFIC) },
                    onOpenSettingsTab = { openTab(AppTab.SETTINGS) },
                    onShortcutSelected = { url ->
                        settingsReturnToTraffic = false
                        viewModel.openShortcut(url)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(0f),
                )

                // Soft backdrop dimming as sheets rise over the live browser
                if (scrimAlpha > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = scrimAlpha))
                            .zIndex(1f),
                    )
                }

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { overlayTransition(initialState, targetState) },
                    label = "overlay_navigation",
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f),
                ) { tab ->
                    when (tab) {
                        AppTab.BROWSE -> Box(modifier = Modifier.fillMaxSize())
                        AppTab.TRAFFIC -> {
                            val logs by viewModel.filteredLogs.collectAsStateWithLifecycle()
                            val consumerTab by viewModel.consumerTab.collectAsStateWithLifecycle()
                            val topConsumers by viewModel.topConsumers.collectAsStateWithLifecycle()
                            val appTraffic by viewModel.appTrafficSnapshot.collectAsStateWithLifecycle()
                            val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
                            val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                            val selectedLog by viewModel.selectedLog.collectAsStateWithLifecycle()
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
                                onBack = { openTab(AppTab.BROWSE) },
                                onOpenSettings = { openTab(AppTab.SETTINGS) },
                                showDoneButton = !useRail,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        AppTab.SETTINGS -> {
                            val domainRules by viewModel.domainRules.collectAsStateWithLifecycle()
                            val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
                            val settingsBackLabel = if (settingsReturnToTraffic && !useRail) {
                                stringResource(R.string.action_back_short)
                            } else {
                                stringResource(R.string.action_done)
                            }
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
                                onToggleShowSavedInBar = viewModel::setShowSavedDataInUrlBar,
                                onToggleDarkMode = viewModel::setDarkMode,
                                onAddRule = viewModel::addDomainRule,
                                onDeleteRule = viewModel::deleteDomainRule,
                                onClearCache = viewModel::clearCache,
                                onClearLogs = viewModel::clearLogs,
                                onOpenShortcut = { url ->
                                    settingsReturnToTraffic = false
                                    viewModel.openShortcut(url)
                                },
                                onBack = closeSettings,
                                showDoneButton = !useRail,
                                backLabel = settingsBackLabel,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = if (!useRail && selectedTab == AppTab.BROWSE) 72.dp else 0.dp),
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.Start,
                        ),
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { openTab(tab) },
                                icon = { TabIcon(tab, selected, summary.blockedCount) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier
                                    .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                                    .testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                    VerticalDivider(thickness = 0.5.dp, color = ext.hairline.copy(alpha = 0.5f))
                    mainContent(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                mainContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }
}

private fun overlayTransition(from: AppTab, to: AppTab): ContentTransform {
    return when {
        // Opening Traffic or Settings from Browse: smooth iOS bottom sheet rise.
        from == AppTab.BROWSE && to != AppTab.BROWSE -> {
            (slideInVertically(
                animationSpec = tween(durationMillis = SHEET_DURATION_MS, easing = IosEase),
                initialOffsetY = { it },
            ) + fadeIn(animationSpec = tween(durationMillis = 200))) togetherWith fadeOut(
                animationSpec = tween(durationMillis = 120),
            )
        }
        // Closing Traffic or Settings back to Browse: smooth iOS sheet drop.
        from != AppTab.BROWSE && to == AppTab.BROWSE -> {
            fadeIn(animationSpec = tween(durationMillis = 120)) togetherWith (slideOutVertically(
                animationSpec = tween(durationMillis = SHEET_DURATION_MS, easing = IosEase),
                targetOffsetY = { it },
            ) + fadeOut(animationSpec = tween(durationMillis = 220)))
        }
        // Pushing Settings from Traffic: horizontal iOS push left (Settings slides in on top).
        from == AppTab.TRAFFIC && to == AppTab.SETTINGS -> {
            (slideInHorizontally(
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = IosEase),
                initialOffsetX = { it },
            ) togetherWith (slideOutHorizontally(
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = IosEase),
                targetOffsetX = { -it / 4 },
            ) + fadeOut(animationSpec = tween(durationMillis = 220)))).apply {
                targetContentZIndex = 1f
            }
        }
        // Popping Settings back to Traffic: horizontal iOS pop right (Settings slides off on top).
        from == AppTab.SETTINGS && to == AppTab.TRAFFIC -> {
            ((slideInHorizontally(
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = IosEase),
                initialOffsetX = { -it / 4 },
            ) + fadeIn(animationSpec = tween(durationMillis = 220))) togetherWith slideOutHorizontally(
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = IosEase),
                targetOffsetX = { it },
            )).apply {
                targetContentZIndex = -1f
            }
        }
        else -> fadeIn(tween(200)) togetherWith fadeOut(tween(150))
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
