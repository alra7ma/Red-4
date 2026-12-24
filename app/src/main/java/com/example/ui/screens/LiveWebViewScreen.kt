package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.parser.CounterTextParser
import com.example.data.web.VodafoneCounterScript
import com.example.data.web.VodafoneReserveScript
import com.example.data.web.WebResourceBlocker
import com.example.data.web.WebViewThemeScript
import com.example.data.web.disposeSafely
import com.example.data.web.ensureWebViewCacheDirs
import com.example.data.web.WebViewThemeSpec
import com.example.model.MonitorPreset
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalOledProMode
import com.example.util.ReserveUserProfile
import com.example.util.ReserveUsersStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiveWebViewScreen(
    monitorPreset: MonitorPreset,
    targetUrl: String,
    counterSelector: String,
    onLiveReadingDetected: (totalCount: Long, rawText: String, source: String) -> Unit,
    pendingReserveNumber: String? = null,
    reserveRequestNonce: Long = 0L,
    onReserveHandled: () -> Unit = {},
    isReserveFlowActive: Boolean = false,
    onExitReserveFlow: () -> Unit = {},
    onOpenUsersSettings: () -> Unit = {},
    loadReserveUsers: (() -> List<ReserveUserProfile>)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val usersStore = remember(context) { ReserveUsersStore(context.applicationContext) }
    val isDarkTheme = LocalIsDarkTheme.current
    val isOledMode = LocalOledProMode.current
    val colorScheme = MaterialTheme.colorScheme
    val themeSpec = remember(
        isDarkTheme,
        isOledMode,
        colorScheme.background,
        colorScheme.surface,
        colorScheme.surfaceVariant,
        colorScheme.outline,
        colorScheme.onBackground,
        colorScheme.onSurfaceVariant,
        colorScheme.primary,
    ) {
        WebViewThemeSpec.from(
            isDark = isDarkTheme,
            isOled = isOledMode,
            background = colorScheme.background,
            surface = colorScheme.surface,
            surfaceVariant = colorScheme.surfaceVariant,
            outline = colorScheme.outline,
            onBackground = colorScheme.onBackground,
            onSurfaceVariant = colorScheme.onSurfaceVariant,
            primary = colorScheme.primary,
        )
    }
    val currentThemeSpec by rememberUpdatedState(themeSpec)

    var isLoading by remember { mutableStateOf(true) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var detectedCount by remember { mutableStateOf<Long?>(null) }
    var detectedSelector by remember { mutableStateOf("") }
    var lastSyncedCount by remember { mutableStateOf<Long?>(null) }
    var lastSyncAtMs by remember { mutableStateOf(0L) }
    var mainFrameError by remember { mutableStateOf<String?>(null) }
    var webViewGeneration by remember { mutableIntStateOf(0) }
    var webViewAlive by remember(webViewGeneration) { mutableStateOf(true) }
    var currentPageTrusted by remember(targetUrl, webViewGeneration) { mutableStateOf(false) }
    var reserveStatusText by remember { mutableStateOf<String?>(null) }
    var reserveClearToken by remember { mutableIntStateOf(0) }
    var lastHandledReserveNonce by remember { mutableStateOf(0L) }
    var manualReserveNumber by remember { mutableStateOf<String?>(null) }
    var manualReserveNonce by remember { mutableLongStateOf(0L) }
    var lastHandledManualReserveNonce by remember { mutableLongStateOf(0L) }
    var lastProgrammaticReserveDigits by remember { mutableStateOf<String?>(null) }
    var lastTriggeredManualDigits by remember { mutableStateOf<String?>(null) }
    var lastTriggeredSelectedDigits by remember { mutableStateOf<String?>(null) }
    var manualResumeStage by remember { mutableStateOf(VodafoneReserveScript.STAGE_START) }
    var isReserveRunnerActive by remember { mutableStateOf(false) }
    var showChooseMyselfPrompt by remember { mutableStateOf(false) }
    var showNoUsersBanner by remember { mutableStateOf(false) }
    var pickerUsers by remember { mutableStateOf<List<ReserveUserProfile>?>(null) }
    var selectedReserveUser by remember { mutableStateOf<ReserveUserProfile?>(null) }
    var myselfReadyForFill by remember { mutableStateOf(false) }
    var pickerDismissedForNonce by remember { mutableLongStateOf(0L) }
    var pendingAutoFillUser by remember { mutableStateOf<ReserveUserProfile?>(null) }
    var checkoutPhase by remember { mutableStateOf<String?>(null) }
    var fillDetailsJob by remember { mutableStateOf<Job?>(null) }
    val hostView = LocalView.current

    val expectedHost = remember(targetUrl) {
        runCatching { Uri.parse(targetUrl).host?.lowercase() }.getOrNull()
    }

    fun isTrustedTargetPageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val schemeOk = parsed.scheme?.equals("https", ignoreCase = true) == true
        if (!schemeOk) return false
        val host = parsed.host?.lowercase() ?: return false
        return WebResourceBlocker.isSameRegistrableDomain(host, expectedHost)
    }

    LaunchedEffect(monitorPreset, targetUrl) {
        isLoading = true
        loadProgress = 0
        mainFrameError = null
        currentPageTrusted = false
        detectedCount = null
        detectedSelector = ""
        lastSyncedCount = null
        lastSyncAtMs = 0L
        manualReserveNumber = null
        manualReserveNonce = 0L
        manualResumeStage = VodafoneReserveScript.STAGE_START
        lastTriggeredManualDigits = null
        lastTriggeredSelectedDigits = null
    }

    val containerLayout = remember(context) {
        FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }

    val webView = remember(context, webViewGeneration) {
        ensureWebViewCacheDirs(context)
        WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    isAlgorithmicDarkeningAllowed = false
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    forceDark = WebSettings.FORCE_DARK_OFF
                }
                @Suppress("DEPRECATION")
                setGeolocationEnabled(false)
            }
            setBackgroundColor(currentThemeSpec.backgroundArgb)
        }
    }

    LaunchedEffect(containerLayout, webView, webViewAlive, themeSpec) {
        containerLayout.setBackgroundColor(themeSpec.backgroundArgb)
        if (webViewAlive) {
            webView.setBackgroundColor(themeSpec.backgroundArgb)
            runCatching {
                webView.evaluateJavascript(WebViewThemeScript.buildApplyThemeJs(themeSpec), null)
            }
        }
    }

    val effectiveKeepScreenOn = isReserveRunnerActive || showChooseMyselfPrompt || checkoutPhase != null
    DisposableEffect(hostView, webView, webViewAlive, effectiveKeepScreenOn) {
        hostView.keepScreenOn = effectiveKeepScreenOn
        if (webViewAlive) {
            runCatching { webView.keepScreenOn = effectiveKeepScreenOn }
        }
        onDispose {
            hostView.keepScreenOn = false
            if (webViewAlive) {
                runCatching { webView.keepScreenOn = false }
            }
        }
    }

    val isReserveBackInterceptActive = isReserveFlowActive ||
        (reserveRequestNonce > 0L && !pendingReserveNumber.isNullOrBlank())
    BackHandler(enabled = isReserveBackInterceptActive && webViewAlive) {
        when (
            resolveReserveBackAction(
                isReserveFlowActive = isReserveBackInterceptActive,
                isUserPickerOpen = pickerUsers != null,
                canWebViewGoBack = runCatching { webView.canGoBack() }.getOrDefault(false),
            )
        ) {
            ReserveBackAction.DISMISS_USER_PICKER -> {
                pickerDismissedForNonce = if (reserveRequestNonce > 0L) reserveRequestNonce else manualReserveNonce
                pickerUsers = null
            }
            ReserveBackAction.WEBVIEW_GO_BACK -> {
                fillDetailsJob?.cancel()
                fillDetailsJob = null
                checkoutPhase = null
                manualReserveNumber = null
                manualReserveNonce = 0L
                selectedReserveUser = null
                myselfReadyForFill = false
                pendingAutoFillUser = null
                showChooseMyselfPrompt = false
                reserveStatusText = null
                runCatching { webView.goBack() }
            }
            ReserveBackAction.EXIT_TO_APP -> {
                fillDetailsJob?.cancel()
                fillDetailsJob = null
                checkoutPhase = null
                manualReserveNumber = null
                manualReserveNonce = 0L
                selectedReserveUser = null
                myselfReadyForFill = false
                pendingAutoFillUser = null
                showChooseMyselfPrompt = false
                onExitReserveFlow()
            }
        }
    }

    val hasPendingExternalReserve = reserveRequestNonce > 0L &&
        !pendingReserveNumber.isNullOrBlank() &&
        reserveRequestNonce != lastHandledReserveNonce
    val hasPendingManualReserve = !hasPendingExternalReserve &&
        manualReserveNonce > 0L &&
        !manualReserveNumber.isNullOrBlank() &&
        manualReserveNonce != lastHandledManualReserveNonce

    LaunchedEffect(
        reserveRequestNonce,
        pendingReserveNumber,
        manualReserveNonce,
        manualReserveNumber,
        webViewAlive,
        currentPageTrusted,
        isLoading,
    ) {
        val isExternal = reserveRequestNonce > 0L &&
            !pendingReserveNumber.isNullOrBlank() &&
            reserveRequestNonce != lastHandledReserveNonce
        val isManual = !isExternal &&
            manualReserveNonce > 0L &&
            !manualReserveNumber.isNullOrBlank() &&
            manualReserveNonce != lastHandledManualReserveNonce
        if (!isExternal && !isManual) {
            return@LaunchedEffect
        }

        val activeNonce = if (isExternal) reserveRequestNonce else manualReserveNonce
        val numberToReserve = normalizeManualReserveDigits(
            if (isExternal) pendingReserveNumber.orEmpty() else manualReserveNumber.orEmpty(),
        )
        if (numberToReserve.isBlank()) {
            return@LaunchedEffect
        }
        if (isExternal) {
            checkoutPhase = null
            lastProgrammaticReserveDigits = numberToReserve
            lastTriggeredManualDigits = numberToReserve
            lastTriggeredSelectedDigits = numberToReserve
            manualReserveNumber = null
            manualReserveNonce = 0L
            manualResumeStage = VodafoneReserveScript.STAGE_START
        }
        val startingStage = if (isExternal) VodafoneReserveScript.STAGE_START else manualResumeStage
        // Do not display any status badge until the matching line is confirmed to exist on the page.
        reserveStatusText = null
        if (!webViewAlive || !currentPageTrusted || isLoading) {
            return@LaunchedEffect
        }

        isReserveRunnerActive = true
        showChooseMyselfPrompt = false
        showNoUsersBanner = false
        selectedReserveUser = null
        myselfReadyForFill = false
        pendingAutoFillUser = null
        var buyerPromptAttempted = startingStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED
        if (startingStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED) {
            val users = loadReserveUsers?.invoke() ?: usersStore.loadUsers()
            when {
                users.size == 1 -> selectedReserveUser = users.first()
                users.size > 1 && pickerDismissedForNonce != activeNonce -> pickerUsers = users
            }
            reserveStatusText = selectedReserveUser?.let {
                "تم رصد الرقم المختار $numberToReserve لـ ${it.fullName} • جاري المتابعة…"
            } ?: "تم رصد الرقم المختار $numberToReserve • جاري الضغط على «إختر هذا الخط»…"
        }
        val summary = try {
            runReserveNumberLoop(
                webView = webView,
                numberToReserve = numberToReserve,
                activeNonce = activeNonce,
                isManual = isManual,
                startingStage = startingStage,
                isWebViewAlive = { webViewAlive },
                isPageTrusted = { currentPageTrusted },
                getSelectedUser = { selectedReserveUser },
                onCardClickedForBuyerPrompt = {
                    // Open buyer picker in parallel once line existence is confirmed, so the user
                    // only picks who buys the line with zero idle wait.
                    if (!buyerPromptAttempted && selectedReserveUser == null && pickerUsers == null && pickerDismissedForNonce != activeNonce) {
                        buyerPromptAttempted = true
                        val users = loadReserveUsers?.invoke() ?: usersStore.loadUsers()
                        when {
                            users.size == 1 -> selectedReserveUser = users.first()
                            users.size > 1 -> pickerUsers = users
                        }
                    }
                },
                onStatusChange = { reserveStatusText = it },
                onMyselfConfirmed = {
                    myselfReadyForFill = true
                    showChooseMyselfPrompt = false
                    resolveBuyerAfterMyselfSelected(
                        alreadySelectedUser = selectedReserveUser,
                        loadUsers = { loadReserveUsers?.invoke() ?: usersStore.loadUsers() },
                        onAutoFillUser = { user, message ->
                            reserveStatusText = message
                            pendingAutoFillUser = user
                        },
                        onSelectSingleUser = { selectedReserveUser = it },
                        onShowNoUsers = { message ->
                            reserveStatusText = message
                            showNoUsersBanner = true
                        },
                        onShowPicker = { users, message ->
                            showNoUsersBanner = false
                            pickerUsers = users
                            reserveStatusText = message
                        },
                    )
                },
                onWaitingUserMyself = {
                    reserveStatusText = null
                    showChooseMyselfPrompt = true
                },
            )
        } finally {
            isReserveRunnerActive = false
        }

        if (isExternal) {
            lastHandledReserveNonce = activeNonce
        } else {
            lastHandledManualReserveNonce = activeNonce
            manualReserveNumber = null
            manualResumeStage = VodafoneReserveScript.STAGE_START
        }
        if (summary.lineNotFoundAborted && !summary.cardEverClicked) {
            if (isManual) {
                lastTriggeredManualDigits = null
            } else {
                lastProgrammaticReserveDigits = null
            }
        }
        if (!summary.finished && !summary.myselfConfirmed) {
            reserveStatusText = when {
                summary.whoDropdownOpened -> {
                    showChooseMyselfPrompt = true
                    null
                }
                summary.planEverClicked -> {
                    showChooseMyselfPrompt = true
                    "تم اختيار الباقة • اختر «لنفسي» ثم اضغط «إتمام العملية»"
                }
                summary.lineButtonClicked -> "تم اختيار $numberToReserve • اضغط «إختار باقة» عند ظهورها"
                summary.cardEverClicked -> "تم اختيار الخط $numberToReserve • اضغط «إختر هذا الخط» أسفل الصفحة"
                else -> null
            }
        }
        if (!summary.myselfConfirmed) {
            reserveClearToken += 1
        }
        if (isExternal) {
            onReserveHandled()
        }
    }

    LaunchedEffect(
        webViewAlive,
        currentPageTrusted,
        isLoading,
        isReserveRunnerActive,
        hasPendingExternalReserve,
        hasPendingManualReserve,
        showChooseMyselfPrompt,
        checkoutPhase != null,
        pickerUsers != null,
        fillDetailsJob != null,
    ) {
        if (!webViewAlive ||
            !currentPageTrusted ||
            isLoading ||
            isReserveRunnerActive ||
            hasPendingExternalReserve ||
            hasPendingManualReserve ||
            showChooseMyselfPrompt ||
            checkoutPhase != null ||
            pickerUsers != null ||
            fillDetailsJob != null
        ) {
            return@LaunchedEffect
        }

        runManualReserveDetectorLoop(
            webView = webView,
            isWebViewAlive = { webViewAlive },
            isPageTrusted = { currentPageTrusted },
            isLoading = { isLoading },
            getLastTriggeredManualDigits = { lastTriggeredManualDigits },
            getLastTriggeredSelectedDigits = { lastTriggeredSelectedDigits },
            getLastProgrammaticDigits = { lastProgrammaticReserveDigits },
            onClearSelectedDigits = { lastTriggeredSelectedDigits = null },
            onClearManualAndProgrammaticDigits = {
                lastTriggeredManualDigits = null
                lastProgrammaticReserveDigits = null
            },
            onTriggerReserve = { digits, resumeStage, nonce ->
                if (resumeStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED) {
                    lastTriggeredSelectedDigits = digits
                }
                lastTriggeredManualDigits = digits
                manualResumeStage = resumeStage
                manualReserveNumber = digits
                manualReserveNonce = nonce
            },
        )
    }

    fun startFillingUserDetails(user: ReserveUserProfile) {
        if (!webViewAlive || !currentPageTrusted) {
            reserveStatusText = "تعذر إدخال البيانات لأن الصفحة غير جاهزة"
            reserveClearToken += 1
            return
        }
        fillDetailsJob?.cancel()
        fillDetailsJob = scope.launch {
            runFillUserDetailsLoop(
                webView = webView,
                user = user,
                isWebViewAlive = { webViewAlive },
                isPageTrusted = { currentPageTrusted },
                onStatusChange = { reserveStatusText = it },
                onGoToPaymentClicked = {
                    checkoutPhase = VodafoneReserveScript.CHECKOUT_PHASE_CART_PROCEED
                    reserveStatusText = "تم الضغط على «الذهاب للدفع» • بانتظار زر «المتابعة إلى الدفع»…"
                },
                onIncompleteFinished = { message ->
                    reserveStatusText = message
                    reserveClearToken += 1
                },
            )
        }
    }

    // Read-only detector: waits for the user to tap "لنفسي" manually, then resumes automatically.
    LaunchedEffect(showChooseMyselfPrompt, webViewAlive, currentPageTrusted, isLoading) {
        if (!showChooseMyselfPrompt || !webViewAlive || !currentPageTrusted || isLoading) {
            return@LaunchedEffect
        }
        runMyselfSelectedDetectorLoop(
            webView = webView,
            isPromptShowing = { showChooseMyselfPrompt },
            isWebViewAlive = { webViewAlive },
            isPageTrusted = { currentPageTrusted },
            isLoading = { isLoading },
            onMyselfSelected = {
                showChooseMyselfPrompt = false
                myselfReadyForFill = true
                resolveBuyerAfterMyselfSelected(
                    alreadySelectedUser = selectedReserveUser,
                    loadUsers = { loadReserveUsers?.invoke() ?: usersStore.loadUsers() },
                    onAutoFillUser = { user, message ->
                        reserveStatusText = message
                        startFillingUserDetails(user)
                    },
                    onSelectSingleUser = { selectedReserveUser = it },
                    onShowNoUsers = { message ->
                        reserveStatusText = message
                        showNoUsersBanner = true
                    },
                    onShowPicker = { users, message ->
                        showNoUsersBanner = false
                        pickerUsers = users
                        reserveStatusText = message
                    },
                )
            },
        )
    }

    // Post-payment checkout runner: clicks "المتابعة إلى الدفع" on cart page, then centers
    // "إتمام عملية الشراء" on the final page without clicking it.
    LaunchedEffect(checkoutPhase, webViewAlive, currentPageTrusted) {
        val initialPhase = checkoutPhase ?: return@LaunchedEffect
        if (!webViewAlive || !currentPageTrusted) return@LaunchedEffect
        runCheckoutPhaseLoop(
            webView = webView,
            initialPhase = initialPhase,
            isWebViewAlive = { webViewAlive },
            isPageTrusted = { currentPageTrusted },
            isLoading = { isLoading },
            getCheckoutPhase = { checkoutPhase },
            onPhaseChange = { checkoutPhase = it },
            onStatusChange = { reserveStatusText = it },
            onTimeout = { message ->
                reserveStatusText = message
                reserveClearToken += 1
            },
        )
    }

    LaunchedEffect(pendingAutoFillUser) {
        val user = pendingAutoFillUser ?: return@LaunchedEffect
        pendingAutoFillUser = null
        startFillingUserDetails(user)
    }

    LaunchedEffect(reserveClearToken) {
        if (reserveClearToken > 0) {
            delay(3_500L)
            reserveStatusText = null
        }
    }

    fun runInspectAndHighlight(
        activeSelector: String,
        forceSyncReading: Boolean = false,
        highlightElement: Boolean = true,
    ) {
        if (!webViewAlive || !currentPageTrusted) return
        val js = VodafoneCounterScript.buildExtractCounterJs(activeSelector)
        runCatching {
            webView.evaluateJavascript(js) { rawResult ->
                if (!webViewAlive || !currentPageTrusted) return@evaluateJavascript
                val json = parseWebViewJsonObject(rawResult) ?: return@evaluateJavascript
                try {
                    val found = json.optBoolean("found", false)
                    val text = json.optString("rawText", "")
                    val selector = json.optString("selector", "")
                    val source = json.optString("source", "DOM_BELOW_NUMBERS")
                    if (found && text.isNotBlank()) {
                        if (selector.isNotBlank()) {
                            detectedSelector = selector
                        }
                        val count = CounterTextParser.parseTotalCount(
                            rawText = text,
                            allowStandaloneInteger = activeSelector.isNotBlank() ||
                                source == "VODAFONE_FOOTER_COUNTER",
                        )
                        val validCount = count?.takeIf { it >= com.example.model.MonitorTarget.MIN_VALID_COUNT }
                        val isFirstDetection = detectedCount == null && validCount != null
                        if (validCount != null) {
                            detectedCount = validCount
                            val now = System.currentTimeMillis()
                            val changedSinceSync = lastSyncedCount != validCount
                            val syncThrottleElapsed = now - lastSyncAtMs >= 10_000L
                            if (forceSyncReading || isFirstDetection || (changedSinceSync && syncThrottleElapsed)) {
                                lastSyncedCount = validCount
                                lastSyncAtMs = now
                                onLiveReadingDetected(validCount, text, source)
                            }
                        }
                        if (highlightElement && selector.isNotBlank() && webViewAlive) {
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

    DisposableEffect(webView, targetUrl) {
        webViewAlive = true
        currentPageTrusted = false
        containerLayout.removeAllViews()
        containerLayout.addView(webView)

        var pollJob: Job? = null
        val pageHost = expectedHost
        webView.onResume()
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loadProgress = newProgress.coerceIn(0, 100)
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
                if (!webViewAlive) return
                mainFrameError = null
                currentPageTrusted = isTrustedTargetPageUrl(url)
                view?.setBackgroundColor(currentThemeSpec.backgroundArgb)
                runCatching {
                    view?.evaluateJavascript(WebViewThemeScript.buildApplyThemeJs(currentThemeSpec), null)
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                if (!webViewAlive) return
                runCatching {
                    view?.evaluateJavascript(WebViewThemeScript.buildApplyThemeJs(currentThemeSpec), null)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (!webViewAlive) return
                isLoading = false
                loadProgress = 100
                runCatching {
                    view?.evaluateJavascript(WebViewThemeScript.buildApplyThemeJs(currentThemeSpec), null)
                }
                val trusted = isTrustedTargetPageUrl(url)
                currentPageTrusted = trusted
                if (!trusted) {
                    pollJob?.cancel()
                    return
                }
                pollJob?.cancel()
                pollJob = scope.launch {
                    var ticks = 0
                    while (webViewAlive && currentPageTrusted) {
                        delay(1500L)
                        ticks += 1
                        if (!webViewAlive || !currentPageTrusted || isLoading) continue
                        val shouldPoll = detectedCount == null
                        if (!shouldPoll && ticks >= 5) break
                        if (shouldPoll || ticks < 5) {
                            val selectorToWatch = counterSelector.ifBlank { detectedSelector }
                            runInspectAndHighlight(
                                activeSelector = selectorToWatch,
                                forceSyncReading = false,
                                highlightElement = ticks == 1 || detectedCount == null,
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
                if (!webViewAlive || request?.isForMainFrame != true) return
                isLoading = false
                val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                mainFrameError = desc ?: "تعذر تحميل الصفحة"
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?,
            ): Boolean {
                val wasAlive = webViewAlive
                webViewAlive = false
                currentPageTrusted = false
                pollJob?.cancel()
                pollJob = null
                fillDetailsJob?.cancel()
                fillDetailsJob = null
                isLoading = false
                containerLayout.removeAllViews()
                view?.disposeSafely()
                if (!wasAlive) return true
                if (webViewGeneration < 3) {
                    webViewGeneration += 1
                } else {
                    mainFrameError = "توقف محرك الصفحة، يرجى إعادة المحاولة."
                }
                return true
            }
        }
        webView.loadUrl(targetUrl)

        onDispose {
            webViewAlive = false
            currentPageTrusted = false
            pollJob?.cancel()
            pollJob = null
            fillDetailsJob?.cancel()
            fillDetailsJob = null
            containerLayout.removeAllViews()
            webView.disposeSafely()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        AndroidView(
            factory = { containerLayout },
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background),
        )

        if (isLoading) {
            LinearProgressIndicator(
                progress = { if (loadProgress in 1..99) loadProgress / 100f else 0.2f },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding(),
            )
        }

        if (showChooseMyselfPrompt) {
            ChooseMyselfPromptCard(
                onDismiss = { showChooseMyselfPrompt = false },
                onContinueNow = {
                    val users = loadReserveUsers?.invoke() ?: usersStore.loadUsers()
                    showChooseMyselfPrompt = false
                    when {
                        users.isEmpty() -> {
                            reserveStatusText = null
                            showNoUsersBanner = true
                        }
                        users.size == 1 -> {
                            showNoUsersBanner = false
                            startFillingUserDetails(users.first())
                        }
                        else -> {
                            showNoUsersBanner = false
                            pickerUsers = users
                        }
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        } else if (showNoUsersBanner) {
            NoUsersSavedBanner(
                onDismiss = { showNoUsersBanner = false },
                onAddUser = {
                    showNoUsersBanner = false
                    onOpenUsersSettings()
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        } else {
            reserveStatusText?.let { statusMsg ->
                ReserveStatusBadge(
                    statusMessage = statusMsg,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }

        pickerUsers?.let { candidates ->
            ReserveUserPickerDialog(
                candidates = candidates,
                onSelectUser = { user ->
                    pickerUsers = null
                    selectedReserveUser = user
                    if (myselfReadyForFill || (!isReserveRunnerActive && !showChooseMyselfPrompt)) {
                        startFillingUserDetails(user)
                    } else {
                        reserveStatusText = "سيتم إدخال بيانات ${user.fullName} فور اختيار «لنفسي»…"
                    }
                },
                onDismiss = {
                    pickerDismissedForNonce = if (reserveRequestNonce > 0L) reserveRequestNonce else manualReserveNonce
                    pickerUsers = null
                },
            )
        }

        mainFrameError?.let { errorMsg ->
            LiveWebViewErrorCard(
                errorMessage = errorMsg,
                onReload = {
                    mainFrameError = null
                    isLoading = true
                    if (webViewAlive) webView.loadUrl(targetUrl) else webViewGeneration += 1
                },
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}
