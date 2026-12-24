package com.example.data.web

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.RedCounterApp
import com.example.data.parser.CounterTextParser
import com.example.model.CounterReading
import com.example.model.FetchCounterResult
import com.example.model.MonitorTarget
import com.example.vip.VipBatchScrollScript
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume

internal object WebResourceBlocker {
    private val blockedTrackerDomains = hashSetOf(
        "googletagmanager.com",
        "google-analytics.com",
        "analytics.google.com",
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "app-measurement.com",
        "connect.facebook.net",
        "facebook.com",
        "hotjar.com",
        "clarity.ms",
        "newrelic.com",
        "nr-data.net",
        "sentry.io",
        "datadoghq.com",
        "tiktok.com",
        "snapchat.com",
        "sc-static.net",
        "criteo.com",
        "taboola.com",
        "outbrain.com",
        "bat.bing.com",
        "qualtrics.com",
        "zendesk.com",
        "zdassets.com",
        "intercom.io",
        "intercomcdn.com",
        "liveperson.net",
        "sprinklr.com",
        "use.typekit.net",
        "useinsider.com",
        "insider.com",
        "braze.com",
        "onesignal.com",
        "amplitude.com",
        "segment.com",
        "tealiumiq.com",
        "tiqcdn.com",
        "demdex.net",
        "omtrdc.net",
        "dynatrace.com",
        "appdynamics.com",
        "cloudflareinsights.com",
        "branch.io",
        "adjust.com",
        "appsflyer.com",
        "youtube.com",
        "youtu.be",
        "vimeo.com",
        "maps.googleapis.com",
        "fonts.googleapis.com",
        "fonts.gstatic.com",
    )

    private val headlessOnlyExtensions = hashSetOf(
        "png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "avif", "svg",
        "woff", "woff2", "ttf", "otf", "eot",
        "mp4", "webm", "ogg", "mp3", "wav", "m4a", "m3u8", "ts",
        "map",
    )

    private fun hostMatchesBlocked(host: String): Boolean {
        var cur = host
        while (true) {
            if (cur in blockedTrackerDomains) return true
            val dot = cur.indexOf('.')
            if (dot < 0 || dot + 1 >= cur.length) return false
            cur = cur.substring(dot + 1)
        }
    }

    fun isSameRegistrableDomain(hostA: String?, hostB: String?): Boolean {
        val a = hostA?.trim()?.lowercase()?.removePrefix("www.") ?: return false
        val b = hostB?.trim()?.lowercase()?.removePrefix("www.") ?: return false
        if (a == b) return true
        val rootA = registrableDomain(a)
        val rootB = registrableDomain(b)
        return rootA.isNotEmpty() && rootA == rootB
    }

    private fun registrableDomain(host: String): String {
        val parts = host.split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return host
        val secondLast = parts[parts.size - 2]
        val take = if (secondLast in setOf("co", "com", "org", "net", "edu", "gov") && parts.size >= 3) 3 else 2
        return parts.takeLast(take).joinToString(".")
    }

    fun isTrackerOrFont(uri: Uri?, pageHost: String?): Boolean {
        val host = uri?.host?.lowercase() ?: return false
        if (isSameRegistrableDomain(host, pageHost)) {
            return false
        }
        return hostMatchesBlocked(host)
    }

    fun shouldBlockForHeadless(uri: Uri?, pageHost: String?): Boolean {
        if (uri == null) return false
        if (isTrackerOrFont(uri, pageHost)) return true
        val path = uri.path ?: return false
        val lastDot = path.lastIndexOf('.')
        if (lastDot >= 0 && lastDot + 1 < path.length) {
            val slash = path.lastIndexOf('/')
            if (lastDot > slash) {
                val ext = path.substring(lastDot + 1).lowercase()
                if (ext in headlessOnlyExtensions) return true
            }
        }
        return false
    }

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
}

internal class BackgroundVipJsBridge(
    private val isTrustedOrigin: () -> Boolean,
    private val onDone: (htmlChunks: String?) -> Unit,
) {
    @JavascriptInterface
    fun onProgress(
        batch: Int,
        scrollIndex: Int,
        stagnant: Int,
        detectedCount: Int,
        paragraphCount: Int,
        message: String,
    ) {
        // Silent background extraction
    }

    @JavascriptInterface
    fun onFinished(htmlChunks: String, detectedCount: Int, reason: String) {
        if (!isTrustedOrigin()) {
            onDone(null)
            return
        }
        onDone(htmlChunks.takeIf { it.isNotBlank() })
    }

    @JavascriptInterface
    fun onError(errorMessage: String) {
        onDone(null)
    }
}

internal suspend fun runWebViewBackgroundVipBatchCapture(
    webView: WebView,
    pageHost: String?,
    targetCount: Long,
    mainScope: CoroutineScope,
    isCurrentReusable: (WebView) -> Boolean,
    onDestroyWebView: (WebView?) -> Unit,
): String? = suspendCancellableCoroutine { cont ->
    if (RedCounterApp.isAppInForegroundFlow.value) {
        cont.resume(null)
        return@suspendCancellableCoroutine
    }

    var completed = false
    var foregroundWatchJob: Job? = null

    fun finish(result: String?) {
        if (completed) return
        completed = true
        foregroundWatchJob?.cancel()
        if (isCurrentReusable(webView)) {
            runCatching { webView.removeJavascriptInterface("VipExtractorBridge") }
        }
        if (cont.isActive) {
            cont.resume(result)
        }
    }

    val bridge = BackgroundVipJsBridge(
        isTrustedOrigin = {
            val currentHost = runCatching {
                webView.url?.let { Uri.parse(it).host?.lowercase() }
            }.getOrNull()
            !pageHost.isNullOrBlank() && currentHost == pageHost
        },
        onDone = { html ->
            Handler(Looper.getMainLooper()).post {
                finish(html)
            }
        },
    )

    webView.webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?,
        ): WebResourceResponse? {
            val reqUri = request?.url
            if (request?.isForMainFrame == false &&
                WebResourceBlocker.shouldBlockForHeadless(reqUri, pageHost)
            ) {
                return WebResourceBlocker.emptyResponse()
            }
            return super.shouldInterceptRequest(view, request)
        }

        override fun onRenderProcessGone(
            view: WebView?,
            detail: RenderProcessGoneDetail?,
        ): Boolean {
            onDestroyWebView(view)
            finish(null)
            return true
        }
    }

    webView.removeJavascriptInterface("VipExtractorBridge")
    webView.addJavascriptInterface(bridge, "VipExtractorBridge")

    foregroundWatchJob = mainScope.launch {
        RedCounterApp.isAppInForegroundFlow.first { it }
        if (!completed) {
            runCatching {
                webView.evaluateJavascript(VipBatchScrollScript.buildStopJs(), null)
            }
            delay(80L)
            finish(null)
        }
    }

    cont.invokeOnCancellation {
        foregroundWatchJob.cancel()
        Handler(Looper.getMainLooper()).post {
            if (isCurrentReusable(webView)) {
                runCatching {
                    webView.evaluateJavascript(VipBatchScrollScript.buildStopJs(), null)
                    webView.removeJavascriptInterface("VipExtractorBridge")
                }
            }
        }
    }

    runCatching {
        webView.evaluateJavascript(
            VipBatchScrollScript.buildBatch28ScrollJs(
                targetCount = targetCount,
                liteMode = true,
                preScrollDelayMs = 0L,
            ),
            null,
        )
    }.onFailure {
        finish(null)
    }
}

internal fun parseCounterJsEvaluationResult(
    rawJsResult: String,
    url: String,
    isCustomSelector: Boolean,
): FetchCounterResult {
    val unquoted = unquoteJsString(rawJsResult) ?: return FetchCounterResult.Failure("استجابة غير صالحة")
    return try {
        val json = JSONObject(unquoted)
        val found = json.optBoolean("found", false)
        val rawText = json.optString("rawText", "").trim()
        val source = json.optString("source", "DOM_BELOW_NUMBERS")
        val selector = json.optString("selector", "")

        if (!found || rawText.isBlank()) {
            return FetchCounterResult.Failure("قيد التحميل", rawSnippet = source)
        }

        val allowStandalone = isCustomSelector || source == "VODAFONE_FOOTER_COUNTER"
        val parsedCount = CounterTextParser.parseTotalCount(
            rawText = rawText,
            allowStandaloneInteger = allowStandalone,
        )

        val invalidLow = if (parsedCount == null) {
            CounterTextParser.parseInvalidLowCount(rawText, allowStandaloneInteger = allowStandalone)
        } else {
            null
        }
        if (parsedCount != null && parsedCount >= MonitorTarget.MIN_VALID_COUNT) {
            FetchCounterResult.Success(
                CounterReading(
                    totalCount = parsedCount,
                    rawCounterText = rawText,
                    extractionSource = source,
                    cssSelector = selector,
                    pageUrl = url,
                )
            )
        } else if (invalidLow == 0L) {
            FetchCounterResult.Failure(
                reason = "أظهر الموقع القيمة (0) ويُرجح أنه خطأ مؤقت في الخادم — لم تُحتسب كقراءة صحيحة",
                rawSnippet = "ZERO_COUNT",
            )
        } else if (invalidLow != null) {
            FetchCounterResult.Failure(
                reason = "أظهر الموقع القيمة ($invalidLow) وهي أقل من ${MonitorTarget.MIN_VALID_COUNT} — لم تُحتسب كقراءة صحيحة",
                rawSnippet = "LOW_COUNT:$invalidLow",
            )
        } else {
            FetchCounterResult.Failure(
                reason = "تم العثور على نص ($rawText) لكن تعذر استخراج الرقم الإجمالي منه",
                rawSnippet = rawText,
            )
        }
    } catch (_: Exception) {
        FetchCounterResult.Failure("تعذر تحليل نتيجة الصفحة")
    }
}

private fun unquoteJsString(raw: String): String? {
    if (raw.isBlank() || raw == "null") return null
    return runCatching {
        JSONObject("{\"v\":$raw}").getString("v")
    }.getOrElse {
        raw.trim().removeSurrounding("\"")
    }
}

internal fun hasCounterFetcherNetwork(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

internal fun buildAggregatedFetchFailure(
    sawZeroCount: Boolean,
    sawLowCount: Long?,
    lastFailure: FetchCounterResult.Failure?,
    attemptsCount: Int,
    totalTimeoutSec: Long,
): FetchCounterResult.Failure {
    val lastReason = lastFailure?.reason?.takeIf { it.isNotBlank() }
    val resolvedRawSnippet = when {
        sawZeroCount -> "ZERO_COUNT"
        sawLowCount != null -> "LOW_COUNT:$sawLowCount"
        else -> lastFailure?.rawSnippet.orEmpty()
    }
    val finalReason = buildString {
        when {
            sawZeroCount -> append("أظهر الموقع القيمة (0) ولم تُحتسب كقراءة صحيحة بعد ")
            sawLowCount != null -> append("أظهر الموقع القيمة ($sawLowCount) وهي أقل من ${MonitorTarget.MIN_VALID_COUNT} ولم تُحتسب كقراءة صحيحة بعد ")
            else -> append("تعذر العثور على قراءة صحيحة بعد ")
        }
        append("$attemptsCount محاولات بإجمالي مهلة $totalTimeoutSec ثانية")
        val skipDuplicate = (sawZeroCount && lastReason?.contains("(0)") == true) ||
            (sawLowCount != null && lastReason?.contains("($sawLowCount)") == true)
        if (lastReason != null && !skipDuplicate) {
            append(" — ")
            append(lastReason)
        }
    }
    return FetchCounterResult.Failure(
        reason = finalReason,
        rawSnippet = resolvedRawSnippet,
    )
}
