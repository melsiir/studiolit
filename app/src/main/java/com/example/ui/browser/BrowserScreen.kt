// Full-bleed Google AI Studio WebView with floating Safari bottom capsule, scroll-collapse, Page Menu sheet, and file uploads.
package com.example.ui.browser

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.example.ui.theme.LocalStudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    onOpenSettingsTab: () -> Unit,
    onShortcutSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewKey by remember { mutableIntStateOf(0) }
    var showPageMenu by remember { mutableStateOf(false) }
    var isBarCollapsed by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingMicRequest by remember { mutableStateOf<PermissionRequest?>(null) }
    val ext = LocalStudioColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imeInsets = WindowInsets.ime
    val density = LocalDensity.current
    val imeVisible by remember(imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val req = pendingMicRequest
        pendingMicRequest = null
        if (req != null) {
            if (granted) {
                req.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
            } else {
                req.deny()
            }
        }
    }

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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, webViewRef) {
        val wv = webViewRef
        val observer = LifecycleEventObserver { _, event ->
            if (wv == null) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> wv.onPause()
                Lifecycle.Event.ON_RESUME -> {
                    wv.onResume()
                    wv.resumeTimers()
                    // Force a one-shot surface repaint so One UI/Chromium doesn't stay blank until tapped.
                    wv.post {
                        wv.invalidate()
                        wv.postInvalidateOnAnimation()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(settings.darkMode) {
        webViewRef?.let { StudioWebViewHelper.applyDarkMode(it, settings.darkMode) }
    }

    LaunchedEffect(settings.blockHeavyMedia, settings.blockNonEssentialFonts, settings.blockAppPreview) {
        webViewRef?.let { StudioWebViewHelper.injectOptimizationScript(it, settings) }
    }

    LaunchedEffect(showPageMenu) {
        if (showPageMenu) {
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (settings.darkMode) Color(0xFF131314) else Color.White)
            .statusBarsPadding()
            .imePadding(),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
        // Full-bleed WebView canvas
        key(webViewKey) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        StudioWebViewHelper.configure(this, settings.darkMode)
                        setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                            val delta = scrollY - oldScrollY
                            if (delta > 18 && scrollY > 120) {
                                isBarCollapsed = true
                            } else if (delta < -14 || scrollY <= 24) {
                                isBarCollapsed = false
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                val loading = newProgress in 1..99
                                onUpdateState { state ->
                                    if (state.progress == newProgress && state.isLoading == loading) {
                                        state
                                    } else {
                                        state.copy(progress = newProgress, isLoading = loading)
                                    }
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

                            override fun onPermissionRequest(request: PermissionRequest?) {
                                if (request == null) return
                                val origin = request.origin
                                val host = origin?.host?.lowercase().orEmpty()
                                val trustedOrigin = origin?.scheme.equals("https", ignoreCase = true) &&
                                    (host == "aistudio.google.com" || host.endsWith(".google.com"))
                                val wantsAudio = request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                                if (!trustedOrigin || !wantsAudio) {
                                    request.deny()
                                    return
                                }
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    request.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                                } else {
                                    pendingMicRequest?.deny()
                                    pendingMicRequest = request
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }

                            override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                                if (pendingMicRequest == request) {
                                    pendingMicRequest = null
                                }
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ) = request?.let { proxyEngine.intercept(it) }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isBarCollapsed = false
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
                                    scope.launch(Dispatchers.IO) {
                                        CookieManager.getInstance().flush()
                                    }
                                    val latestSettings = proxyEngine.currentSettings
                                    StudioWebViewHelper.applyDarkMode(it, latestSettings.darkMode)
                                    StudioWebViewHelper.injectOptimizationScript(it, latestSettings)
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

        // Razor-thin Safari loading hairline at top edge
        val animatedProgress by animateFloatAsState(
            targetValue = (browserState.progress / 100f).coerceIn(0f, 1f),
            label = "webview_progress",
        )
        if (browserState.isLoading && browserState.progress in 1..99) {
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent,
            )
        }

        // Offline / crash recovery overlay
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

        } // end WebView Box

        // Docked Safari bottom capsule (hidden immediately while keyboard is open to prevent resize jank)
        if (!imeVisible) {
            SafariBottomBar(
                host = Formatters.displayHost(browserState.currentUrl),
                savedBytes = summary.totalSavedBytes,
                showSavedBadge = settings.showSavedDataInUrlBar,
                saverMode = settings.dataSaverMode,
                canGoBack = browserState.canGoBack,
                isLoading = browserState.isLoading,
                isCollapsed = isBarCollapsed,
                onBack = { webViewRef?.goBack() },
                onReloadOrStop = {
                    if (browserState.isLoading) {
                        webViewRef?.stopLoading()
                    } else {
                        onUpdateState { it.copy(hasError = false) }
                        webViewRef?.reload()
                    }
                },
                onOpenPageMenu = { showPageMenu = true },
                onOpenTraffic = onOpenTrafficTab,
                onExpand = { isBarCollapsed = false },
            )
        }
    }

    // Safari-inspired Page Menu bottom sheet
    if (showPageMenu) {
        ModalBottomSheet(
            onDismissRequest = { showPageMenu = false },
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
                Text(
                    text = Formatters.displayHost(browserState.currentUrl),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.height(14.dp))

                // Minimalist Safari top action tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickTileButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        label = "Back",
                        enabled = browserState.canGoBack,
                        onClick = {
                            webViewRef?.goBack()
                            showPageMenu = false
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_back_button",
                    )
                    QuickTileButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        label = "Forward",
                        enabled = browserState.canGoForward,
                        onClick = {
                            webViewRef?.goForward()
                            showPageMenu = false
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_forward_button",
                    )
                    QuickTileButton(
                        icon = if (settings.darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        label = if (settings.darkMode) "Light" else "Dark",
                        enabled = true,
                        tint = if (settings.darkMode) ext.warningAccent else MaterialTheme.colorScheme.onSurface,
                        onClick = onToggleDarkMode,
                        modifier = Modifier.weight(1f),
                        testTag = "dark_mode_toggle_button",
                    )
                    QuickTileButton(
                        icon = Icons.Rounded.Refresh,
                        label = "Reload",
                        enabled = true,
                        onClick = {
                            showPageMenu = false
                            onUpdateState { it.copy(hasError = false) }
                            webViewRef?.reload()
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_reload_button",
                    )
                }

                Spacer(Modifier.height(14.dp))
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

                Spacer(Modifier.height(14.dp))
                IosGroupedCard {
                    IosActionRow(
                        title = "Privacy & Traffic Report",
                        subtitle = "${summary.blockedCount} blocked • ${summary.cachedCount} cache hits",
                        trailingText = Formatters.formatBytes(summary.totalSavedBytes),
                        icon = Icons.Rounded.Shield,
                        iconTint = ext.savingsAccent,
                        iconContainer = ext.savingsContainer,
                        onClick = {
                            showPageMenu = false
                            onOpenTrafficTab()
                        },
                        testTag = "sheet_open_traffic",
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
                        testTag = "sheet_toggle_app_preview",
                    )
                    IosInsetDivider()
                    IosActionRow(
                        title = "Optimization Settings",
                        subtitle = "Rules, cache, fonts & media controls",
                        icon = Icons.Rounded.Tune,
                        iconTint = MaterialTheme.colorScheme.onSurface,
                        iconContainer = MaterialTheme.colorScheme.surfaceVariant,
                        onClick = {
                            showPageMenu = false
                            onOpenSettingsTab()
                        },
                        testTag = "sheet_open_settings",
                    )
                }

                Spacer(Modifier.height(12.dp))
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
                                showPageMenu = false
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
                    IosActionRow(
                        title = "Clear WebView Cache & Reload",
                        subtitle = "Fixes blank pages after toggling Data Saver",
                        icon = Icons.Rounded.CleaningServices,
                        iconTint = ext.cacheAccent,
                        iconContainer = ext.cacheContainer,
                        onClick = {
                            showPageMenu = false
                            scope.launch(Dispatchers.IO) {
                                proxyEngine.clearCache()
                            }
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
                            showPageMenu = false
                            val safeUri = runCatching { Uri.parse(browserState.currentUrl) }.getOrNull()
                            if (safeUri != null && (safeUri.scheme == "https" || safeUri.scheme == "http")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, safeUri))
                                }
                            }
                        },
                        testTag = "sheet_open_external_browser",
                    )
                }

                Spacer(Modifier.height(12.dp))
                IosGroupedCard {
                    var copiedDiagnostics by remember { mutableStateOf(false) }
                    val cleanUrl = browserState.currentUrl.substringBefore('?')
                    val fullDiagnostics = buildString {
                        appendLine("URL: $cleanUrl")
                        if (browserState.pageHealthInfo.isNotBlank()) {
                            appendLine(browserState.pageHealthInfo)
                        }
                        if (browserState.consoleErrors.isEmpty()) {
                            append("No JS console errors reported.")
                        } else {
                            appendLine("Recent Page Errors (${browserState.consoleErrors.size}):")
                            browserState.consoleErrors.forEach { appendLine("• $it") }
                        }
                    }.trimEnd()

                    LaunchedEffect(copiedDiagnostics) {
                        if (copiedDiagnostics) {
                            delay(1800)
                            copiedDiagnostics = false
                        }
                    }

                    Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Page Diagnostics",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Page Diagnostics", fullDiagnostics))
                                    copiedDiagnostics = true
                                },
                                modifier = Modifier.testTag("copy_diagnostics_button"),
                            ) {
                                Icon(
                                    imageVector = if (copiedDiagnostics) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = if (copiedDiagnostics) "Diagnostics copied" else "Copy page diagnostics",
                                    tint = if (copiedDiagnostics) ext.savingsAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        SelectionContainer {
                            Column(modifier = Modifier.padding(end = 8.dp)) {
                                Text(
                                    text = "URL: $cleanUrl",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (browserState.pageHealthInfo.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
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
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTileButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String,
) {
    val ext = LocalStudioColors.current
    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 0.5.dp,
                color = ext.hairline.copy(alpha = if (ext.isDark) 0.5f else 0.7f),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else ext.textTertiary.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = if (enabled) MaterialTheme.colorScheme.onSurface else ext.textTertiary.copy(alpha = 0.55f),
            maxLines = 1,
        )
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
