package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.SandboxRuntimeCache

/**
 * Off-screen zero-opacity Chromium host that runs HeadlessJsTestRunner harnesses
 * (Babel + ReactDOM mount smoke test + custom *.spec.ts JS assertions) while
 * transparently reusing SandboxRuntimeCache for offline execution.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HeadlessJsTestHost(
    runToken: Long,
    harnessHtml: String,
    runtimeCache: SandboxRuntimeCache,
    onResults: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Lazy-init Chromium only when a real JS test harness run is requested
    if (runToken <= 0L || harnessHtml.isBlank()) return

    val context = LocalContext.current
    val currentOnResults by rememberUpdatedState(onResults)
    val webView = remember(context) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val hit = runtimeCache.interceptRequest(request?.url?.toString(), offlineCacheEnabled = true)
                    return hit ?: super.shouldInterceptRequest(view, request)
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return true
                }
            }
            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun onResults(rawJson: String) {
                        post { currentOnResults(rawJson) }
                    }
                },
                "ArtyTestBridge"
            )
        }
    }

    LaunchedEffect(runToken) {
        if (runToken > 0L && harnessHtml.isNotBlank()) {
            webView.loadDataWithBaseURL(
                "https://artyverse.testrunner/",
                harnessHtml,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    DisposableEffect(webView) {
        onDispose {
            try {
                webView.removeJavascriptInterface("ArtyTestBridge")
                webView.stopLoading()
                webView.destroy()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
            .size(1.dp)
            .alpha(0f)
    )
}
