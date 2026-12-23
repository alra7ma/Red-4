package com.example.data.web

import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient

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
        view?.disposeSafely()
        return true
    }
}

/**
 * Detaches, clears callbacks/JS bridges, installs [SafeTeardownWebViewClient],
 * and destroys a [WebView] without throwing or allowing late renderer crashes
 * to propagate into the host app process.
 */
fun WebView.disposeSafely(jsInterfaceNames: List<String> = emptyList()) {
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
