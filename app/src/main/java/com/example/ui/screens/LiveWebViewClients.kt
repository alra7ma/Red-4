package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.example.data.parser.CounterTextParser
import com.example.data.web.VodafoneCounterScript
import com.example.data.web.WebResourceBlocker
import com.example.data.web.WebViewThemeScript
import com.example.data.web.WebViewThemeSpec
import com.example.data.web.applyHardenedDefaults
import com.example.data.web.disposeSafely
import com.example.data.web.ensureWebViewCacheDirs
import com.example.model.MonitorTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
internal fun createConfiguredLiveWebView(
    context: Context,
    backgroundArgb: Int,
): WebView {
    ensureWebViewCacheDirs(context)
    return WebView(context).apply {
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        )
        applyHardenedDefaults()
        settings.apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                isAlgorithmicDarkeningAllowed = false
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                forceDark = WebSettings.FORCE_DARK_OFF
            }
        }
        setBackgroundColor(backgroundArgb)
    }
}

internal fun isTrustedLivePageUrl(url: String?, expectedHost: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val schemeOk = parsed.scheme?.equals("https", ignoreCase = true) == true
    if (!schemeOk) return false
    val host = parsed.host?.lowercase() ?: return false
    return WebResourceBlocker.isSameRegistrableDomain(host, expectedHost)
}

internal fun inspectAndHighlightLiveCounter(
    webView: WebView,
    activeSelector: String,
    forceSyncReading: Boolean,
    highlightElement: Boolean,
    isWebViewAlive: () -> Boolean,
    isPageTrusted: () -> Boolean,
    getDetectedCount: () -> Long?,
    getLastSyncedCount: () -> Long?,
    getLastSyncAtMs: () -> Long,
    onSelectorDetected: (String) -> Unit,
    onCountDetected: (Long) -> Unit,
    onSynced: (Long, Long) -> Unit,
    onLiveReadingDetected: (totalCount: Long, rawText: String, source: String) -> Unit,
) {
    if (!isWebViewAlive() || !isPageTrusted()) return
    val js = VodafoneCounterScript.buildExtractCounterJs(activeSelector)
    runCatching {
        webView.evaluateJavascript(js) { rawResult ->
            if (!isWebViewAlive() || !isPageTrusted()) return@evaluateJavascript
            val json = parseWebViewJsonObject(rawResult) ?: return@evaluateJavascript
            try {
                val found = json.optBoolean("found", false)
                val text = json.optString("rawText", "")
                val selector = json.optString("selector", "")
                val source = json.optString("source", "DOM_BELOW_NUMBERS")
                if (found && text.isNotBlank()) {
                    if (selector.isNotBlank()) {
                        onSelectorDetected(selector)
                    }
                    val count = CounterTextParser.parseTotalCount(
                        rawText = text,
                        allowStandaloneInteger = activeSelector.isNotBlank() ||
                            source == "VODAFONE_FOOTER_COUNTER",
                    )
                    val validCount = count?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
                    val isFirstDetection = getDetectedCount() == null && validCount != null
                    if (validCount != null) {
                        onCountDetected(validCount)
                        val now = System.currentTimeMillis()
                        val changedSinceSync = getLastSyncedCount() != validCount
                        val syncThrottleElapsed = now - getLastSyncAtMs() >= 3_000L
                        if (forceSyncReading || isFirstDetection || (changedSinceSync && syncThrottleElapsed)) {
                            onSynced(validCount, now)
                            onLiveReadingDetected(validCount, text, source)
                        }
                    }
                    if (highlightElement && selector.isNotBlank() && isWebViewAlive()) {
                        webView.evaluateJavascript(
                            VodafoneCounterScript.buildHighlightJs(selector),
                            null,
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }
}

internal fun attachLiveWebViewClients(
    webView: WebView,
    containerLayout: FrameLayout,
    targetUrl: String,
    pageHost: String?,
    scope: CoroutineScope,
    getThemeSpec: () -> WebViewThemeSpec,
    isWebViewAlive: () -> Boolean,
    onSetWebViewAlive: (Boolean) -> Unit,
    isPageTrusted: () -> Boolean,
    onSetPageTrusted: (Boolean) -> Unit,
    isLoading: () -> Boolean,
    onSetLoading: (Boolean) -> Unit,
    onSetProgress: (Int) -> Unit,
    onSetMainFrameError: (String?) -> Unit,
    getDetectedCount: () -> Long?,
    getSelectorToWatch: () -> String,
    onCancelFillDetailsJob: () -> Unit,
    onRenderProcessGoneWhileAlive: () -> Unit,
    onInspectAndHighlight: (activeSelector: String, forceSyncReading: Boolean, highlightElement: Boolean) -> Unit,
): () -> Unit {
    var pollJob: Job? = null
    webView.onResume()
    webView.webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            onSetProgress(newProgress.coerceIn(0, 100))
        }
    }
    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
        ): Boolean {
            val uri = request?.url ?: return true
            val scheme = uri.scheme?.lowercase()
            if (scheme == "http") {
                if (request.isForMainFrame) {
                    val upgraded = uri.buildUpon().scheme("https").build().toString()
                    view?.loadUrl(upgraded)
                }
                return true
            }
            if (scheme != "https") return true
            return false
        }

        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?,
        ): WebResourceResponse? {
            val activeHost = runCatching { Uri.parse(view?.url).host?.lowercase() }.getOrNull()
                ?: pageHost
            if (request?.isForMainFrame == false &&
                WebResourceBlocker.isTrackerOrFont(request.url, activeHost)
            ) {
                return WebResourceBlocker.emptyResponse()
            }
            return super.shouldInterceptRequest(view, request)
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (!isWebViewAlive()) return
            val spec = getThemeSpec()
            onSetMainFrameError(null)
            onSetPageTrusted(isTrustedLivePageUrl(url, pageHost))
            view?.setBackgroundColor(spec.backgroundArgb)
            runCatching {
                view?.evaluateJavascript(WebViewThemeScript.buildApplyThemeJs(spec), null)
            }
        }

        override fun onPageCommitVisible(view: WebView?, url: String?) {
            if (!isWebViewAlive()) return
            val spec = getThemeSpec()
            runCatching {
                view?.evaluateJavascript(WebViewThemeScript.buildApplyThemeJs(spec), null)
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            if (!isWebViewAlive()) return
            val spec = getThemeSpec()
            onSetLoading(false)
            onSetProgress(100)
            runCatching {
                view?.evaluateJavascript(WebViewThemeScript.buildApplyThemeJs(spec), null)
            }
            val trusted = isTrustedLivePageUrl(url, pageHost)
            onSetPageTrusted(trusted)
            if (!trusted) {
                pollJob?.cancel()
                return
            }
            pollJob?.cancel()
            pollJob = scope.launch {
                var ticks = 0
                while (isWebViewAlive() && isPageTrusted()) {
                    delay(500L)
                    ticks += 1
                    if (!isWebViewAlive() || !isPageTrusted() || isLoading()) continue
                    val shouldPoll = getDetectedCount() == null
                    if (!shouldPoll && ticks >= 5) break
                    if (shouldPoll || ticks < 5) {
                        onInspectAndHighlight(
                            getSelectorToWatch(),
                            false,
                            ticks == 1 || getDetectedCount() == null,
                        )
                    }
                }
            }
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            if (!isWebViewAlive() || request?.isForMainFrame != true) return
            onSetLoading(false)
            val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
            onSetMainFrameError(desc ?: "تعذر تحميل الصفحة")
        }

        override fun onRenderProcessGone(
            view: WebView?,
            detail: RenderProcessGoneDetail?,
        ): Boolean {
            val wasAlive = isWebViewAlive()
            onSetWebViewAlive(false)
            onSetPageTrusted(false)
            pollJob?.cancel()
            pollJob = null
            onCancelFillDetailsJob()
            onSetLoading(false)
            containerLayout.removeAllViews()
            view?.disposeSafely()
            if (!wasAlive) return true
            onRenderProcessGoneWhileAlive()
            return true
        }
    }
    webView.loadUrl(targetUrl)

    return {
        onSetWebViewAlive(false)
        onSetPageTrusted(false)
        pollJob?.cancel()
        pollJob = null
        onCancelFillDetailsJob()
        containerLayout.removeAllViews()
        webView.disposeSafely()
    }
}
