package com.example.ui.vip

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JsResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.web.WebResourceBlocker
import com.example.data.web.applyHardenedDefaults
import com.example.data.web.disposeSafely
import com.example.data.web.ensureWebViewCacheDirs
import com.example.vip.VipNumbersViewModel
import java.util.concurrent.atomic.AtomicBoolean

private const val VIP_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
internal fun createVipBackgroundWebView(
    context: Context,
    vipViewModel: VipNumbersViewModel,
    webViewAliveRef: AtomicBoolean,
    pageHostProvider: () -> String?,
    onRenderProcessRecovered: () -> Unit,
): WebView {
    ensureWebViewCacheDirs(context)
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        applyHardenedDefaults(
            userAgent = VIP_MOBILE_USER_AGENT,
            blockImages = true,
            disableZoom = true,
            requireUserGestureForMedia = true,
        )
        addJavascriptInterface(vipViewModel.WebExtractorJsBridge(), "VipExtractorBridge")
        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (!webViewAliveRef.get()) return
                vipViewModel.onWebProgressChanged(newProgress, view?.url)
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                result?.cancel()
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                result?.cancel()
                return true
            }
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val scheme = request?.url?.scheme?.lowercase()
                return scheme != "https"
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?,
            ): WebResourceResponse? {
                val reqUri = request?.url
                val currentHost = pageHostProvider()
                    ?: runCatching { Uri.parse(view?.url ?: "").host?.lowercase() }.getOrNull()
                if (request?.isForMainFrame == false &&
                    WebResourceBlocker.shouldBlockForHeadless(reqUri, currentHost)
                ) {
                    return WebResourceBlocker.emptyResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (webViewAliveRef.get() && url != "about:blank") {
                    vipViewModel.onWebPageStarted(url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (webViewAliveRef.get() && url != null && url != "about:blank") {
                    vipViewModel.onWebPageFinished(url)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (webViewAliveRef.get() && request?.isForMainFrame == true) {
                    val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                        ?: "تعذر الاتصال بالموقع"
                    vipViewModel.onWebPageError(desc)
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?,
            ): Boolean {
                val wasAlive = webViewAliveRef.getAndSet(false)
                val deadView = view ?: return true
                vipViewModel.detachWebView(deadView)
                deadView.disposeSafely(jsInterfaceNames = listOf("VipExtractorBridge"))
                if (!wasAlive) return true
                vipViewModel.onWebPageError("توقف محرك الصفحة مؤقتًا، تم تجهيز محرك جديد.")
                onRenderProcessRecovered()
                return true
            }
        }
    }
}
