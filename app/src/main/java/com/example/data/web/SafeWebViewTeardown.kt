package com.example.data.web

import android.content.Context
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import java.util.Collections
import java.util.WeakHashMap

private val WEBVIEW_CACHE_SUBPATHS = listOf(
    "WebView/Default/HTTP Cache/Code Cache/js",
    "WebView/Default/HTTP Cache/Code Cache/wasm",
    "WebView/Default/HTTP Cache/Cache_Data",
)

private val cacheDirLock = Any()
private val disposedWebViews = Collections.newSetFromMap(WeakHashMap<WebView, Boolean>())

private fun markWebViewDisposed(webView: WebView): Boolean =
    synchronized(disposedWebViews) {
        disposedWebViews.add(webView)
    }

/**
 * Ensures Chromium's nested SimpleCache directories exist under [cacheDir] before
 * a [WebView] initializes so `simple_backend_impl` does not fail creating
 * `Code Cache/js` when parent directories are missing or temporarily cleared.
 */
fun ensureWebViewCacheDirs(cacheDir: File?): Boolean {
    if (cacheDir == null) return false
    return synchronized(cacheDirLock) {
        runCatching {
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }
            var allReady = true
            for (subPath in WEBVIEW_CACHE_SUBPATHS) {
                val target = File(cacheDir, subPath)
                if (target.isDirectory) continue
                // Clear any unexpected regular file occupying a directory segment.
                var cursor: File? = target
                while (cursor != null && cursor != cacheDir) {
                    if (cursor.exists() && !cursor.isDirectory) {
                        cursor.delete()
                    }
                    cursor = cursor.parentFile
                }
                if (!target.mkdirs() && !target.isDirectory) {
                    allReady = false
                }
            }
            allReady
        }.getOrDefault(false)
    }
}

fun ensureWebViewCacheDirs(context: Context): Boolean =
    runCatching {
        ensureWebViewCacheDirs(context.applicationContext.cacheDir)
    }.getOrDefault(false)

/**
 * Replacement WebViewClient installed during teardown so that any late
 * Chromium renderer crash (e.g., code -1 / OOM kill) is always absorbed
 * instead of terminating the host app process.
 */
object SafeTeardownWebViewClient : WebViewClient() {
    override fun onRenderProcessGone(
        view: WebView?,
        detail: RenderProcessGoneDetail?,
    ): Boolean {
        runCatching {
            (view?.parent as? ViewGroup)?.removeView(view)
        }
        return true
    }
}

fun WebView.applyImportantRendererPriority() {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
    }
}

@android.annotation.SuppressLint("SetJavaScriptEnabled")
fun WebView.applyHardenedDefaults(
    userAgent: String? = null,
    blockImages: Boolean = false,
    disableZoom: Boolean = false,
    requireUserGestureForMedia: Boolean = false,
) {
    applyImportantRendererPriority()
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        if (requireUserGestureForMedia) {
            mediaPlaybackRequiresUserGesture = true
        }
        if (disableZoom) {
            setSupportZoom(false)
            builtInZoomControls = false
        }
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
        @Suppress("DEPRECATION")
        setGeolocationEnabled(false)
        allowFileAccess = false
        allowContentAccess = false
        if (blockImages) {
            loadsImagesAutomatically = false
            blockNetworkImage = true
        }
        if (userAgent != null) {
            userAgentString = userAgent
        }
    }
}

/**
 * Detaches, clears callbacks/JS bridges, installs [SafeTeardownWebViewClient],
 * and destroys a [WebView] at most once without throwing or allowing late
 * renderer crashes to propagate into the host app process.
 */
fun WebView.disposeSafely(jsInterfaceNames: List<String> = emptyList()) {
    if (!markWebViewDisposed(this)) {
        return
    }
    runCatching {
        for (name in jsInterfaceNames) {
            removeJavascriptInterface(name)
        }
        stopLoading()
        onPause()
        webViewClient = SafeTeardownWebViewClient
        (parent as? ViewGroup)?.removeView(this)
        removeAllViews()
        destroy()
    }
}

