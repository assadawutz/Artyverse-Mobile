package com.example.engine

import android.content.Context
import android.webkit.WebResourceResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.TimeUnit

data class SandboxCacheEntry(
    val id: String,
    val label: String,
    val url: String,
    val fileName: String,
    val mimeType: String = "application/javascript"
)

data class SandboxCacheStatus(
    val cachedCount: Int = 0,
    val totalCount: Int = 4,
    val totalBytes: Long = 0L,
    val isPrefetching: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val errorMessage: String? = null
) {
    val isFullyCached: Boolean get() = cachedCount >= totalCount && totalCount > 0
    val formattedSize: String
        get() = when {
            totalBytes >= 1_048_576L -> String.format(java.util.Locale.US, "%.1f MB", totalBytes / 1_048_576.0)
            totalBytes >= 1_024L -> "${totalBytes / 1_024L} KB"
            else -> "${totalBytes} B"
        }
}

/**
 * Persistent offline-first cache for core sandbox runtime scripts (Tailwind, React 18,
 * ReactDOM 18, Babel Standalone). Serves cached files transparently via WebViewClient
 * shouldInterceptRequest so full React/TSX live compilation runs offline.
 */
class SandboxRuntimeCache(context: Context) {
    private val cacheDir: File = File(context.applicationContext.filesDir, "sandbox_cdn").apply {
        if (!exists()) mkdirs()
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val entries: List<SandboxCacheEntry> = listOf(
        SandboxCacheEntry(
            id = "tailwind",
            label = "Tailwind CDN",
            url = "https://cdn.tailwindcss.com",
            fileName = "tailwind.js"
        ),
        SandboxCacheEntry(
            id = "react",
            label = "React 18 UMD",
            url = "https://unpkg.com/react@18/umd/react.production.min.js",
            fileName = "react_18.js"
        ),
        SandboxCacheEntry(
            id = "react_dom",
            label = "ReactDOM 18 UMD",
            url = "https://unpkg.com/react-dom@18/umd/react-dom.production.min.js",
            fileName = "react_dom_18.js"
        ),
        SandboxCacheEntry(
            id = "babel",
            label = "Babel Standalone",
            url = "https://unpkg.com/@babel/standalone/babel.min.js",
            fileName = "babel_standalone.js"
        )
    )

    private val _status = MutableStateFlow(computeStatus(isPrefetching = false))
    val status: StateFlow<SandboxCacheStatus> = _status.asStateFlow()

    fun refreshStatus() {
        _status.value = computeStatus(isPrefetching = _status.value.isPrefetching)
    }

    private fun computeStatus(
        isPrefetching: Boolean = false,
        errorMessage: String? = null
    ): SandboxCacheStatus {
        var count = 0
        var bytes = 0L
        var latest = 0L
        for (entry in entries) {
            val f = File(cacheDir, entry.fileName)
            if (f.exists() && f.length() > 100L) {
                count++
                bytes += f.length()
                if (f.lastModified() > latest) latest = f.lastModified()
            }
        }
        return SandboxCacheStatus(
            cachedCount = count,
            totalCount = entries.size,
            totalBytes = bytes,
            isPrefetching = isPrefetching,
            lastUpdatedMs = latest,
            errorMessage = errorMessage
        )
    }

    suspend fun prefetchAll(forceRefresh: Boolean = false): SandboxCacheStatus = withContext(Dispatchers.IO) {
        _status.value = computeStatus(isPrefetching = true, errorMessage = null)
        var lastErr: String? = null
        for (entry in entries) {
            val target = File(cacheDir, entry.fileName)
            if (!forceRefresh && target.exists() && target.length() > 100L) {
                continue
            }
            try {
                val req = Request.Builder()
                    .url(entry.url)
                    .header("User-Agent", "ARTYVERSE-StudioIDE/3.0")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastErr = "${entry.label}: HTTP ${resp.code}"
                        return@use
                    }
                    val bodyBytes = resp.body?.bytes()
                    if (bodyBytes != null && bodyBytes.size > 100) {
                        val tmp = File(cacheDir, "${entry.fileName}.tmp")
                        tmp.writeBytes(bodyBytes)
                        if (target.exists()) target.delete()
                        tmp.renameTo(target)
                    }
                }
            } catch (e: Exception) {
                lastErr = "${entry.label}: ${e.localizedMessage ?: "offline"}"
            }
        }
        val next = computeStatus(isPrefetching = false, errorMessage = lastErr)
        _status.value = next
        next
    }

    fun clearCache(): SandboxCacheStatus {
        try {
            cacheDir.listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {
        }
        val next = computeStatus(isPrefetching = false, errorMessage = null)
        _status.value = next
        return next
    }

    fun interceptRequest(url: String?, offlineCacheEnabled: Boolean): WebResourceResponse? {
        if (!offlineCacheEnabled || url.isNullOrBlank()) return null
        val matched = matchEntry(url) ?: return null
        val file = File(cacheDir, matched.fileName)
        if (!file.exists() || file.length() <= 100L) return null
        return try {
            val headers = mapOf(
                "Access-Control-Allow-Origin" to "*",
                "Cache-Control" to "public, max-age=31536000, immutable",
                "X-Artyverse-Cache" to "DISK-HIT"
            )
            WebResourceResponse(
                matched.mimeType,
                "UTF-8",
                200,
                "OK",
                headers,
                FileInputStream(file)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun matchEntry(url: String): SandboxCacheEntry? {
        val clean = url.substringBefore('?').trimEnd('/')
        return entries.firstOrNull { entry ->
            val target = entry.url.trimEnd('/')
            clean.equals(target, ignoreCase = true) ||
                (entry.id == "tailwind" && clean.startsWith("https://cdn.tailwindcss.com", ignoreCase = true)) ||
                (entry.id == "react" && clean.contains("react@18") && clean.endsWith("react.production.min.js", true)) ||
                (entry.id == "react_dom" && clean.contains("react-dom@18") && clean.endsWith("react-dom.production.min.js", true)) ||
                (entry.id == "babel" && clean.contains("@babel/standalone") && clean.endsWith("babel.min.js", true))
        }
    }
}
