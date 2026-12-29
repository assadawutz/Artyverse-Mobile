package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.ConsoleEntry
import com.example.data.ConsoleLevel
import com.example.data.DeviceViewport
import com.example.engine.SandboxRuntimeCache
import com.example.ui.StudioUiState
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
import com.example.ui.theme.ArtyHairline
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyMuted
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtySurface
import com.example.ui.theme.ArtySurfaceAlt
import com.example.ui.theme.ArtyText
import com.example.ui.theme.ArtyWarn
import com.example.ui.theme.JetBrainsMono

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SandboxWebView(
    htmlContent: String,
    versionKey: Long,
    offlineCacheEnabled: Boolean,
    onBridgeMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    runtimeCache: SandboxRuntimeCache? = null
) {
    val context = LocalContext.current
    val currentOnBridgeMessage by rememberUpdatedState(onBridgeMessage)
    val currentOfflineCache by rememberUpdatedState(offlineCacheEnabled)
    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(0xFF070709.toInt())
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.cacheMode = if (currentOfflineCache) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_NO_CACHE
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                    val cm = consoleMessage ?: return false
                    if (cm.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                        val payload = org.json.JSONObject().apply {
                            put("type", "console")
                            put("payload", org.json.JSONObject().apply {
                                put("level", "ERR")
                                put("message", cm.message().orEmpty())
                                put("detail", "${cm.sourceId()}:${cm.lineNumber()}")
                                put("source", cm.sourceId().substringAfterLast('/').ifBlank { "WebView" })
                            })
                        }
                        post { currentOnBridgeMessage(payload.toString()) }
                    }
                    return super.onConsoleMessage(consoleMessage)
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val hit = runtimeCache?.interceptRequest(request?.url?.toString(), currentOfflineCache)
                    return hit ?: super.shouldInterceptRequest(view, request)
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    return !(url.startsWith("https://") || url.startsWith("about:"))
                }
            }
            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun onMessage(json: String) {
                        post { currentOnBridgeMessage(json) }
                    }
                },
                "ArtyBridge"
            )
        }
    }

    LaunchedEffect(offlineCacheEnabled) {
        webView.settings.cacheMode = if (offlineCacheEnabled) {
            WebSettings.LOAD_CACHE_ELSE_NETWORK
        } else {
            WebSettings.LOAD_NO_CACHE
        }
    }

    LaunchedEffect(versionKey, htmlContent) {
        if (htmlContent.isNotBlank()) {
            webView.loadDataWithBaseURL(
                "https://artyverse.sandbox/",
                htmlContent,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    DisposableEffect(webView) {
        onDispose {
            try {
                webView.removeJavascriptInterface("ArtyBridge")
                webView.stopLoading()
                webView.destroy()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
    )
}

@Composable
fun PreviewPanel(
    state: StudioUiState,
    onSelectViewport: (DeviceViewport) -> Unit,
    onToggleFlip: () -> Unit,
    onReload: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleOfflineCache: () -> Unit,
    onBridgeMessage: (String) -> Unit,
    onConsoleFilter: (String) -> Unit,
    onClearConsole: () -> Unit,
    onFixErrorWithAi: (message: String, detail: String, source: String) -> Unit,
    modifier: Modifier = Modifier,
    runtimeCache: SandboxRuntimeCache? = null,
    onPrefetchCache: () -> Unit = {},
    onOpenNetworkRecorder: () -> Unit = {}
) {
    var consoleExpanded by remember { mutableStateOf(true) }
    val filteredLogs = remember(state.consoleEntries, state.consoleFilter) {
        when (state.consoleFilter) {
            "LOG" -> state.consoleEntries.filter { it.level == ConsoleLevel.LOG || it.level == ConsoleLevel.INFO }
            "WARN" -> state.consoleEntries.filter { it.level == ConsoleLevel.WARN }
            "ERR" -> state.consoleEntries.filter { it.level == ConsoleLevel.ERR }
            else -> state.consoleEntries
        }
    }
    val errCount = state.consoleEntries.count { it.level == ConsoleLevel.ERR }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ArtyBg)
    ) {
        // Viewport Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DeviceViewport.entries.forEach { vp ->
                    val active = state.viewport == vp
                    Surface(
                        color = if (active) ArtySurfaceAlt else ArtySurface,
                        border = BorderStroke(1.dp, if (active) ArtyLime else ArtyHairline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vp_${vp.name}")
                            .clickable { onSelectViewport(vp) }
                    ) {
                        Text(
                            text = vp.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) ArtyLime else ArtyMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleFlip, modifier = Modifier.testTag("preview_flip_button")) {
                    Icon(Icons.Filled.ScreenRotation, "Flip orientation", tint = if (state.landscapeFlip) ArtyCyan else ArtyMuted, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onToggleOfflineCache, modifier = Modifier.testTag("preview_cache_button")) {
                    Icon(
                        when {
                            !state.offlineCacheEnabled -> Icons.Filled.CloudOff
                            state.cacheStatus.isFullyCached -> Icons.Filled.CloudDone
                            else -> Icons.Filled.CloudQueue
                        },
                        "Toggle offline cache",
                        tint = when {
                            !state.offlineCacheEnabled -> ArtyMuted
                            state.cacheStatus.isFullyCached -> ArtySuccess
                            else -> ArtyWarn
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onReload, modifier = Modifier.testTag("preview_reload_button")) {
                    Icon(Icons.Filled.Refresh, "Reload sandbox", tint = ArtyLime, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onOpenExternal, modifier = Modifier.testTag("preview_open_external_button")) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open in browser", tint = ArtyCyan, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Runtime Cache + Network Recorder + ESM Import Map Pill Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurfaceAlt)
                .border(1.dp, ArtyHairline)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = ArtyBg,
                border = BorderStroke(
                    1.dp,
                    when {
                        state.cacheStatus.isPrefetching -> ArtyCyan
                        state.cacheStatus.isFullyCached -> ArtySuccess
                        else -> ArtyWarn
                    }
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("preview_prefetch_cache_chip")
                    .clickable(enabled = !state.cacheStatus.isPrefetching) { onPrefetchCache() }
            ) {
                Text(
                    text = when {
                        state.cacheStatus.isPrefetching -> "CACHE: SYNCING..."
                        state.cacheStatus.isFullyCached -> "CACHE: ${state.cacheStatus.cachedCount}/${state.cacheStatus.totalCount} (${state.cacheStatus.formattedSize})"
                        else -> "PREFETCH ${state.cacheStatus.cachedCount}/${state.cacheStatus.totalCount}"
                    },
                    fontFamily = JetBrainsMono,
                    fontSize = 9.sp,
                    color = when {
                        state.cacheStatus.isPrefetching -> ArtyCyan
                        state.cacheStatus.isFullyCached -> ArtySuccess
                        else -> ArtyWarn
                    },
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                )
            }
            Surface(
                color = ArtyBg,
                border = BorderStroke(1.dp, if (state.networkRequests.isNotEmpty()) ArtyCyan else ArtyHairline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("preview_net_chip")
                    .clickable { onOpenNetworkRecorder() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Http, null, tint = ArtyCyan, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "NET:${state.networkRequests.size}",
                        fontFamily = JetBrainsMono,
                        fontSize = 9.sp,
                        color = ArtyCyan
                    )
                }
            }
            if (state.barePackages.isNotEmpty()) {
                Text("ESM.SH:", style = MaterialTheme.typography.labelSmall, color = ArtyMuted)
                state.barePackages.forEach { pkg ->
                    StatusTag(pkg, ArtyCyan)
                }
            }
        }

        // Live Sandbox Frame Container
        BoxWithConstraints(
            modifier = Modifier
                .weight(if (consoleExpanded) 0.60f else 0.90f)
                .fillMaxWidth()
                .background(ArtyBg)
                .padding(if (state.viewport == DeviceViewport.DESKTOP) 0.dp else 10.dp),
            contentAlignment = Alignment.Center
        ) {
            val targetW = when (state.viewport) {
                DeviceViewport.DESKTOP -> maxWidth
                DeviceViewport.MOBILE -> (if (state.landscapeFlip) 844.dp else 390.dp).coerceAtMost(maxWidth)
                DeviceViewport.TABLET -> (if (state.landscapeFlip) 1024.dp else 768.dp).coerceAtMost(maxWidth)
            }
            val targetH = when (state.viewport) {
                DeviceViewport.DESKTOP -> maxHeight
                DeviceViewport.MOBILE -> (if (state.landscapeFlip) 390.dp else 844.dp).coerceAtMost(maxHeight)
                DeviceViewport.TABLET -> (if (state.landscapeFlip) 768.dp else 1024.dp).coerceAtMost(maxHeight)
            }

            Box(
                modifier = Modifier
                    .width(targetW)
                    .height(targetH)
                    .border(1.dp, if (state.viewport == DeviceViewport.DESKTOP) ArtyHairline else ArtyLime)
            ) {
                SandboxWebView(
                    htmlContent = state.sandboxHtml,
                    versionKey = state.sandboxVersion,
                    offlineCacheEnabled = state.offlineCacheEnabled,
                    onBridgeMessage = onBridgeMessage,
                    runtimeCache = runtimeCache,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Two-Way Console Drawer
        Column(
            modifier = Modifier
                .weight(if (consoleExpanded) 0.40f else 0.10f)
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurfaceAlt)
                    .clickable { consoleExpanded = !consoleExpanded }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    Icon(Icons.Filled.Terminal, null, tint = ArtyLime, modifier = Modifier.size(14.dp))
                    Text("CONSOLE (${state.consoleEntries.size})", style = MaterialTheme.typography.labelMedium, color = ArtyText)
                    if (errCount > 0) {
                        StatusTag("$errCount ERR", ArtyError)
                    }
                    listOf("ALL", "LOG", "WARN", "ERR").forEach { f ->
                        val active = state.consoleFilter == f
                        Surface(
                            color = if (active) ArtyBg else ArtySurfaceAlt,
                            border = BorderStroke(1.dp, if (active) ArtyCyan else ArtyHairline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onConsoleFilter(f) }
                        ) {
                            Text(
                                text = f,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ArtyCyan else ArtyMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onClearConsole, modifier = Modifier.testTag("clear_console_button")) {
                    Icon(Icons.Filled.DeleteSweep, "Clear console", tint = ArtyMuted, modifier = Modifier.size(16.dp))
                }
            }

            if (consoleExpanded) {
                if (filteredLogs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No console output yet. Sandbox logs, warnings, and /api/* traffic stream here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArtyMuted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredLogs, key = { it.id }) { entry ->
                            ConsoleLogRow(
                                entry = entry,
                                onFix = { onFixErrorWithAi(entry.message, entry.detail, entry.sourceFile) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleLogRow(
    entry: ConsoleEntry,
    onFix: () -> Unit
) {
    var expanded by remember(entry.id) { mutableStateOf(entry.level == ConsoleLevel.ERR) }
    val ctx = LocalContext.current
    val color = when (entry.level) {
        ConsoleLevel.ERR -> ArtyError
        ConsoleLevel.WARN -> ArtyWarn
        ConsoleLevel.INFO -> ArtyCyan
        ConsoleLevel.LOG -> ArtyMuted
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ArtyBg)
            .border(1.dp, color.copy(alpha = 0.5f))
            .clickable { expanded = !expanded }
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                StatusTag(entry.level.name, color)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = entry.sourceFile.ifBlank { "sandbox" },
                    fontFamily = JetBrainsMono,
                    fontSize = 9.sp,
                    color = ArtyMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = ArtySurface,
                    border = BorderStroke(1.dp, ArtyHairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                            cm?.setPrimaryClip(ClipData.newPlainText("console_log", "${entry.message}\n${entry.detail}".trim()))
                        }
                ) {
                    Text(
                        text = "COPY",
                        fontFamily = JetBrainsMono,
                        fontSize = 8.sp,
                        color = ArtyMuted,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                if (entry.level == ConsoleLevel.ERR) {
                    SwissActionButton(
                        label = "FIX WITH AI",
                        icon = Icons.Filled.Build,
                        accent = ArtyError,
                        filled = true,
                        onClick = onFix,
                        testTag = "fix_with_ai_console"
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = entry.message,
            fontFamily = JetBrainsMono,
            fontSize = 11.sp,
            color = if (entry.level == ConsoleLevel.ERR) ArtyError else ArtyText,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis
        )
        if (expanded && entry.detail.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = entry.detail.take(600),
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
                color = ArtyMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurface)
                    .border(1.dp, ArtyHairline)
                    .padding(6.dp)
            )
        }
    }
}
