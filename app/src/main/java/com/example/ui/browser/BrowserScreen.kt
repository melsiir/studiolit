// Displays the dedicated Google AI Studio WebView with Safari-inspired toolbar, live savings badge, shortcuts sheet, and offline card.
package com.example.ui.browser

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.AiStudioShortcuts
import com.example.data.model.AppSettings
import com.example.data.model.DataSaverMode
import com.example.data.model.TrafficSummary
import com.example.data.network.TrafficProxyEngine
import com.example.ui.BrowserUiState
import com.example.ui.components.Formatters
import com.example.ui.components.IosActionRow
import com.example.ui.components.IosGroupedCard
import com.example.ui.components.IosInsetDivider
import com.example.ui.components.IosSegmentedControl
import com.example.ui.components.IosToggleRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    browserState: BrowserUiState,
    settings: AppSettings,
    summary: TrafficSummary,
    pendingUrl: String?,
    proxyEngine: TrafficProxyEngine,
    isActiveTab: Boolean,
    onPendingUrlConsumed: () -> Unit,
    onUpdateState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    onToggleDarkMode: () -> Unit,
    onToggleAppPreview: (Boolean) -> Unit,
    onSelectSaverMode: (DataSaverMode) -> Unit,
    onOpenTrafficTab: () -> Unit,
    onShortcutSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var showShortcuts by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val ext = LocalStudioColors.current
    val context = LocalContext.current

    // Zero-permission SAF pickers for uploading reference files (PDFs, images, code, audio, video).
    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        pendingFileCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        pendingFileCallback = null
    }

    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        pendingFileCallback?.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
        pendingFileCallback = null
    }

    BackHandler(enabled = isActiveTab && browserState.canGoBack) {
        webViewRef?.goBack()
    }

    LaunchedEffect(settings.darkMode) {
        webViewRef?.let { StudioWebViewHelper.applyDarkMode(it, settings.darkMode) }
    }

    LaunchedEffect(settings.blockHeavyMedia, settings.blockNonEssentialFonts, settings.blockAppPreview) {
        webViewRef?.let { StudioWebViewHelper.injectOptimizationScript(it, settings) }
    }

    LaunchedEffect(showShortcuts) {
        if (showShortcuts) {
            webViewRef?.let { wv ->
                StudioWebViewHelper.inspectPageHealth(wv) { info ->
                    onUpdateState { it.copy(pageHealthInfo = info) }
                }
            }
        }
    }

    LaunchedEffect(pendingUrl) {
        if (pendingUrl != null && webViewRef != null) {
            webViewRef?.loadUrl(pendingUrl)
            onPendingUrlConsumed()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Compact Safari-inspired top address + live savings bar
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = browserState.canGoBack,
                        modifier = Modifier.testTag("browser_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    // Rounded URL + live saved counter pill
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(
                                width = 0.5.dp,
                                color = ext.hairline.copy(alpha = if (ext.isDark) 0.5f else 0.7f),
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { showShortcuts = true }
                            .padding(start = 10.dp, end = 6.dp)
                            .testTag("address_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.cd_secure_lock),
                            tint = ext.savingsAccent,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = Formatters.displayHost(browserState.currentUrl),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenTrafficTab)
                                .testTag("live_savings_badge"),
                            contentAlignment = Alignment.Center,
                        ) {
                            StatusPill(
                                text = if (summary.totalSavedBytes > 0L) {
                                    "↓ ${Formatters.formatCompactBytes(summary.totalSavedBytes)}"
                                } else {
                                    settings.dataSaverMode.label
                                },
                                textColor = if (settings.dataSaverMode == DataSaverMode.OFF) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    ext.savingsAccent
                                },
                                containerColor = if (settings.dataSaverMode == DataSaverMode.OFF) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    ext.savingsContainer
                                },
                                showDot = settings.dataSaverMode != DataSaverMode.OFF,
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleDarkMode,
                        modifier = Modifier.testTag("dark_mode_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (settings.darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.action_dark_mode),
                            tint = if (settings.darkMode) ext.warningAccent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            if (browserState.isLoading) {
                                webViewRef?.stopLoading()
                            } else {
                                onUpdateState { it.copy(hasError = false) }
                                webViewRef?.reload()
                            }
                        },
                        modifier = Modifier.testTag("browser_reload_button"),
                    ) {
                        Icon(
                            imageVector = if (browserState.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = stringResource(
                                if (browserState.isLoading) R.string.action_stop else R.string.action_reload,
                            ),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Subtle loading progress hairline
                val animatedProgress by animateFloatAsState(
                    targetValue = (browserState.progress / 100f).coerceIn(0f, 1f),
                    label = "webview_progress",
                )
                if (browserState.isLoading && browserState.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Transparent,
                    )
                } else {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = ext.hairline.copy(alpha = 0.45f),
                    )
                }
            }
        }

        // Main WebView canvas + offline fallback overlay
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            key(webViewKey) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            StudioWebViewHelper.configure(this, settings.darkMode)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    onUpdateState { state ->
                                        state.copy(
                                            progress = newProgress,
                                            isLoading = newProgress in 1..99,
                                        )
                                    }
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) {
                                        onUpdateState { it.copy(pageTitle = title) }
                                    }
                                }

                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                        val msg = consoleMessage.message().orEmpty().substringBefore('?').take(140)
                                        if (msg.isNotBlank()) {
                                            onUpdateState { state ->
                                                state.copy(consoleErrors = (state.consoleErrors + msg).takeLast(6))
                                            }
                                        }
                                    }
                                    return super.onConsoleMessage(consoleMessage)
                                }

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?,
                            ): Boolean {
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = filePathCallback ?: return false

                                val mimeTypes = normalizeAcceptTypes(fileChooserParams?.acceptTypes)
                                val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE

                                return runCatching {
                                    if (allowMultiple) {
                                        multiFileLauncher.launch(mimeTypes)
                                    } else {
                                        singleFileLauncher.launch(mimeTypes)
                                    }
                                    true
                                }.getOrElse {
                                    pendingFileCallback?.onReceiveValue(null)
                                    pendingFileCallback = null
                                    false
                                }
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ) = request?.let { proxyEngine.intercept(it) }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (!url.isNullOrBlank()) {
                                    proxyEngine.activePageUrl = url
                                }
                                onUpdateState { state ->
                                    state.copy(
                                        currentUrl = url ?: state.currentUrl,
                                        isLoading = true,
                                        hasError = false,
                                        canGoBack = view?.canGoBack() ?: false,
                                        canGoForward = view?.canGoForward() ?: false,
                                    )
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) {
                                    proxyEngine.activePageUrl = url
                                }
                                onUpdateState { state ->
                                    state.copy(
                                        currentUrl = url ?: state.currentUrl,
                                        isLoading = false,
                                        progress = 100,
                                        canGoBack = view?.canGoBack() ?: false,
                                        canGoForward = view?.canGoForward() ?: false,
                                    )
                                }
                                view?.let {
                                    CookieManager.getInstance().flush()
                                    val latestSettings = proxyEngine.currentSettings
                                    StudioWebViewHelper.applyDarkMode(it, latestSettings.darkMode)
                                    StudioWebViewHelper.injectOptimizationScript(it, latestSettings)
                                    StudioWebViewHelper.inspectPageHealth(it) { info ->
                                        onUpdateState { state -> state.copy(pageHealthInfo = info) }
                                    }
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    onUpdateState { state ->
                                        state.copy(
                                            isLoading = false,
                                            hasError = true,
                                            errorMessage = error?.description?.toString().orEmpty(),
                                        )
                                    }
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: WebResourceResponse?,
                            ) {
                                if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                                    onUpdateState { state ->
                                        state.copy(
                                            isLoading = false,
                                            hasError = true,
                                            errorMessage = "HTTP ${errorResponse?.statusCode}: ${errorResponse?.reasonPhrase.orEmpty()}",
                                        )
                                    }
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                val reason = if (detail?.didCrash() == true) {
                                    "WebView crashed while rendering Google AI Studio. Tap Retry to reload."
                                } else {
                                    "WebView was paused due to low memory. Tap Retry to reload."
                                }
                                webViewRef = null
                                onUpdateState { state ->
                                    state.copy(
                                        isLoading = false,
                                        hasError = true,
                                        errorMessage = reason,
                                    )
                                }
                                return true
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val scheme = request?.url?.scheme?.lowercase() ?: return false
                                return scheme != "http" && scheme != "https"
                            }
                        }
                        loadUrl(browserState.currentUrl.ifBlank { AiStudioShortcuts.HOME_URL })
                        webViewRef = this
                    }
                },
            )
            }

            // Offline / slow-network error state overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = browserState.hasError,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 420.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.offline_shield_banner_1798780266435),
                            contentDescription = stringResource(R.string.cd_offline_banner),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(20.dp)),
                        )
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = stringResource(R.string.offline_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = browserState.errorMessage.ifBlank { stringResource(R.string.offline_subtitle) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = {
                                onUpdateState { it.copy(hasError = false, errorMessage = "", consoleErrors = emptyList()) }
                                if (webViewRef == null) {
                                    webViewKey++
                                } else {
                                    webViewRef?.reload()
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("offline_retry_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }
    }

    // AI Studio quick shortcuts & saver sheet
    if (showShortcuts) {
        ModalBottomSheet(
            onDismissRequest = { showShortcuts = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "AI Studio Quick Bar",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row {
                        IconButton(
                            onClick = {
                                webViewRef?.goForward()
                                showShortcuts = false
                            },
                            enabled = browserState.canGoForward,
                            modifier = Modifier.testTag("sheet_forward_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(R.string.action_forward),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                IosSegmentedControl(
                    options = DataSaverMode.entries,
                    selected = settings.dataSaverMode,
                    label = { it.label },
                    onSelect = onSelectSaverMode,
                    testTagPrefix = "sheet_saver",
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = settings.dataSaverMode.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                Spacer(Modifier.height(16.dp))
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
                            onClick = {
                                showShortcuts = false
                                onShortcutSelected(shortcut.url)
                            },
                            testTag = "shortcut_${shortcut.id}",
                        )
                        if (index < AiStudioShortcuts.items.lastIndex) {
                            IosInsetDivider()
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                IosGroupedCard {
                    IosToggleRow(
                        title = stringResource(R.string.toggle_app_preview_title),
                        subtitle = stringResource(R.string.toggle_app_preview_subtitle),
                        icon = Icons.Rounded.VisibilityOff,
                        iconTint = ext.blockedAccent,
                        iconContainer = ext.blockedContainer,
                        checked = settings.blockAppPreview,
                        onCheckedChange = onToggleAppPreview,
                        testTag = "sheet_toggle_app_preview",
                    )
                    IosInsetDivider()
                    IosActionRow(
                        title = "Clear WebView Cache & Reload",
                        subtitle = "Fixes blank pages after toggling Data Saver",
                        icon = Icons.Rounded.CleaningServices,
                        iconTint = ext.cacheAccent,
                        iconContainer = ext.cacheContainer,
                        onClick = {
                            showShortcuts = false
                            proxyEngine.clearCache()
                            webViewRef?.clearCache(true)
                            onUpdateState { it.copy(hasError = false, consoleErrors = emptyList()) }
                            webViewRef?.reload()
                        },
                        testTag = "sheet_clear_webview_cache",
                    )
                    IosInsetDivider()
                    IosActionRow(
                        title = "Open in System Browser",
                        subtitle = "Compare this page in Chrome",
                        icon = Icons.Rounded.OpenInBrowser,
                        iconTint = MaterialTheme.colorScheme.primary,
                        iconContainer = MaterialTheme.colorScheme.primaryContainer,
                        onClick = {
                            showShortcuts = false
                            val safeUri = runCatching { Uri.parse(browserState.currentUrl) }.getOrNull()
                            if (safeUri != null && (safeUri.scheme == "https" || safeUri.scheme == "http")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, safeUri))
                                }
                            }
                        },
                        testTag = "sheet_open_external_browser",
                    )
                    IosInsetDivider()
                    IosActionRow(
                        title = "Live Traffic & Savings",
                        subtitle = "${summary.blockedCount} blocked • ${summary.cachedCount} cache hits",
                        trailingText = Formatters.formatBytes(summary.totalSavedBytes),
                        icon = Icons.Rounded.Shield,
                        iconTint = ext.savingsAccent,
                        iconContainer = ext.savingsContainer,
                        onClick = {
                            showShortcuts = false
                            onOpenTrafficTab()
                        },
                        testTag = "sheet_open_traffic",
                    )
                }

                Spacer(Modifier.height(12.dp))
                IosGroupedCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Page Diagnostics",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "URL: ${browserState.currentUrl.substringBefore('?')}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (browserState.pageHealthInfo.isNotBlank()) {
                            Text(
                                text = browserState.pageHealthInfo,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.cacheAccent,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        if (browserState.consoleErrors.isEmpty()) {
                            Text(
                                text = "No JS console errors reported.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.savingsAccent,
                            )
                        } else {
                            Text(
                                text = "Recent Page Errors (${browserState.consoleErrors.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.blockedAccent,
                            )
                            browserState.consoleErrors.forEach { err ->
                                Text(
                                    text = "• $err",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun normalizeAcceptTypes(rawAcceptTypes: Array<String>?): Array<String> {
    if (rawAcceptTypes.isNullOrEmpty()) return arrayOf("*/*")
    val cleaned = rawAcceptTypes
        .flatMap { it.split(',') }
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .map { type ->
            when {
                type.contains('/') -> type
                type == ".pdf" -> "application/pdf"
                type == ".txt" || type == ".md" || type == ".csv" -> "text/*"
                type == ".json" -> "application/json"
                type in listOf(".png", ".jpg", ".jpeg", ".webp", ".gif") -> "image/*"
                type in listOf(".mp3", ".wav", ".m4a", ".ogg") -> "audio/*"
                type in listOf(".mp4", ".webm", ".mov") -> "video/*"
                else -> "*/*"
            }
        }
        .distinct()
    return if (cleaned.isEmpty() || cleaned.contains("*/*")) arrayOf("*/*") else cleaned.toTypedArray()
}
