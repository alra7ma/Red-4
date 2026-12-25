package com.example.vip

import android.content.Context
import android.webkit.WebView
import org.json.JSONArray

internal fun parseCollectedNumbersJson(rawJson: String?): List<String> {
    if (rawJson.isNullOrBlank()) return emptyList()
    val clean = rawJson.trim('"').replace("\\\"", "\"").replace("\\\\", "\\")
    return runCatching {
        val arr = JSONArray(clean)
        List(arr.length()) { idx -> arr.optString(idx) }
            .filter { it.length == 11 && it.startsWith("010") }
            .distinct()
    }.getOrElse { emptyList() }
}

internal fun captureCheckpointFromWebView(
    webView: WebView?,
    sourceUrl: String,
    batchNumber: Int,
    scrollIndex: Int,
    targetCount: Long?,
    onCaptured: (VipExtractionCheckpoint) -> Unit,
) {
    val wv = webView ?: return
    wv.post {
        wv.evaluateJavascript(VipBatchScrollScript.buildGetCollectedNumbersJs()) { rawJson ->
            val numbers = parseCollectedNumbersJson(rawJson)
            if (numbers.isNotEmpty()) {
                onCaptured(
                    VipExtractionCheckpoint(
                        sourceUrl = normalizeVipSourceUrl(sourceUrl),
                        numbers = numbers,
                        batchNumber = batchNumber,
                        scrollIndex = scrollIndex,
                        targetCount = targetCount,
                        savedAtMs = System.currentTimeMillis(),
                    )
                )
            }
        }
    }
}

internal fun runLiveExtractionDiagnostics(
    context: Context,
    webView: WebView?,
    pageLoadPercent: Int,
    fallbackDetected: Int,
    targetCount: Long?,
    onResult: (VipDiagnosticReport) -> Unit,
) {
    val online = VipExtractionEnhancements.isNetworkOnline(context)
    val wv = webView
    if (wv == null) {
        onResult(
            VipExtractionEnhancements.buildDiagnosticReport(
                rawJson = null,
                isOnline = online,
                pageLoadPercent = pageLoadPercent,
                fallbackDetected = fallbackDetected,
                targetCount = targetCount,
            )
        )
        return
    }
    wv.post {
        wv.evaluateJavascript(VipExtractionEnhancements.buildDiagnosticProbeJs()) { rawJson ->
            onResult(
                VipExtractionEnhancements.buildDiagnosticReport(
                    rawJson = rawJson,
                    isOnline = online,
                    pageLoadPercent = pageLoadPercent,
                    fallbackDetected = fallbackDetected,
                    targetCount = targetCount,
                )
            )
        }
    }
}
