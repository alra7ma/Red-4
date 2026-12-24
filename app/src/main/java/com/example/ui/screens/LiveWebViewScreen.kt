package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.parser.CounterTextParser
import com.example.data.web.VodafoneCounterScript
import com.example.data.web.VodafoneReserveScript
import com.example.data.web.WebResourceBlocker
import com.example.data.web.WebViewThemeScript
import com.example.data.web.disposeSafely
import com.example.data.web.ensureWebViewCacheDirs
import com.example.data.web.WebViewThemeSpec
import com.example.model.MonitorPreset
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalOledProMode
import com.example.util.ReserveUserProfile
import com.example.util.ReserveUsersStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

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
        var finished = false
        var myselfConfirmed = false
        var lineNotFoundAborted = false
        var buyerPromptAttempted = false
        var notFoundConsecutive = 0
        var cardEverClicked = startingStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED
        var lineButtonClicked = false
        var planEverClicked = false
        var whoDropdownOpened = false
        var lastRealTapAtMs = 0L
        var resumeStage = startingStage
        if (startingStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED) {
            buyerPromptAttempted = true
            val users = loadReserveUsers?.invoke() ?: usersStore.loadUsers()
            when {
                users.size == 1 -> selectedReserveUser = users.first()
                users.size > 1 && pickerDismissedForNonce != activeNonce -> pickerUsers = users
            }
            reserveStatusText = selectedReserveUser?.let {
                "تم رصد الرقم المختار $numberToReserve لـ ${it.fullName} • جاري المتابعة…"
            } ?: "تم رصد الرقم المختار $numberToReserve • جاري الضغط على «إختر هذا الخط»…"
        }
        var attempt = 0
        try {
            while (attempt < 150 && !finished && webViewAlive && currentPageTrusted) {
                attempt += 1
                val js = VodafoneReserveScript.buildReserveNumberJs(
                    phoneNumber = numberToReserve,
                    attemptNonce = activeNonce,
                    resumeStage = resumeStage,
                )
                val rawResult = kotlinx.coroutines.suspendCancellableCoroutine<String?> { cont ->
                    runCatching {
                        webView.evaluateJavascript(js) { res ->
                            if (cont.isActive) cont.resumeWith(Result.success(res))
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resumeWith(Result.success(null))
                    }
                }
                var nextDelayMs = 180L
                if (rawResult != null && rawResult != "null") {
                    val parsed = runCatching {
                        val unquoted = JSONObject("{\"v\":$rawResult}").getString("v")
                        JSONObject(unquoted)
                    }.getOrNull()
                    val status = parsed?.optString("status").orEmpty()
                    val remainingMs = parsed?.optLong("remainingMs", 0L) ?: 0L
                    if (parsed?.optBoolean("cardClicked") == true) {
                        cardEverClicked = true
                        // Open buyer picker in parallel once line existence is confirmed, so the user
                        // only picks who buys the line with zero idle wait!
                        if (!buyerPromptAttempted && selectedReserveUser == null && pickerUsers == null && pickerDismissedForNonce != activeNonce) {
                            buyerPromptAttempted = true
                            val users = loadReserveUsers?.invoke() ?: usersStore.loadUsers()
                            when {
                                users.size == 1 -> selectedReserveUser = users.first()
                                users.size > 1 -> pickerUsers = users
                            }
                        }
                    }
                    if (parsed?.optBoolean("buttonClicked") == true) {
                        lineButtonClicked = true
                        if (resumeStage == VodafoneReserveScript.STAGE_START) {
                            resumeStage = VodafoneReserveScript.STAGE_AFTER_LINE_CHOSEN
                        }
                    }
                    if (parsed?.optBoolean("planClicked") == true) {
                        planEverClicked = true
                        resumeStage = VodafoneReserveScript.STAGE_AFTER_PLAN_CHOSEN
                    }
                    // Dispatch genuine OS-level isTrusted MotionEvent tap if JS requests it
                    if (parsed?.optBoolean("needsRealTap") == true && webViewAlive) {
                        val nowMs = SystemClock.uptimeMillis()
                        if (nowMs - lastRealTapAtMs >= 120L) {
                            lastRealTapAtMs = nowMs
                            val tapX = parsed.optDouble("tapX", -1.0).toFloat()
                            val tapY = parsed.optDouble("tapY", -1.0).toFloat()
                            val vpW = parsed.optDouble("viewportW", 0.0).toFloat()
                            val vpH = parsed.optDouble("viewportH", 0.0).toFloat()
                            dispatchRealWebViewTap(webView, tapX, tapY, vpW, vpH)
                        }
                    }
                    when (status) {
                        "LINE_NOT_FOUND" -> {
                            notFoundConsecutive += 1
                            reserveStatusText = null
                            val maxNotFound = if (isManual) 3 else 10
                            if (!cardEverClicked && notFoundConsecutive >= maxNotFound) {
                                lineNotFoundAborted = true
                                break
                            }
                            nextDelayMs = 220L
                        }
                        "INPUT_FILLED_WAITING_CARD" -> {
                            notFoundConsecutive = 0
                            reserveStatusText = null
                            nextDelayMs = 180L
                        }
                        "CARD_CLICKED_WAITING_DELAY" -> {
                            notFoundConsecutive = 0
                            reserveStatusText = selectedReserveUser?.let {
                                "تم اختيار الخط $numberToReserve لـ ${it.fullName}…"
                            } ?: "تم اختيار الخط $numberToReserve • جاري المتابعة…"
                            nextDelayMs = remainingMs.coerceIn(50L, VodafoneReserveScript.POST_CARD_CLICK_DELAY_MS) + 25L
                        }
                        "WAITING_BOTTOM_BUTTON" -> {
                            reserveStatusText = "جاري الضغط على «إختر هذا الخط»…"
                            nextDelayMs = 150L
                        }
                        "LINE_CHOSEN_WAITING_PLAN", "WAITING_PLAN_BUTTON" -> {
                            reserveStatusText = "تم اختيار الخط • جاري اختيار الباقة…"
                            nextDelayMs = 180L
                        }
                        "PLAN_CLICKED_WAITING_SUMMARY", "WAITING_BUYING_FOR_WHO" -> {
                            reserveStatusText = "تم اختيار الباقة • بانتظار ظهور خيار «لنفسي»…"
                            nextDelayMs = 180L
                        }
                        "MYSELF_SELECTED", "DONE" -> {
                            finished = true
                            myselfConfirmed = true
                            myselfReadyForFill = true
                            showChooseMyselfPrompt = false
                            val chosen = selectedReserveUser
                            if (chosen != null) {
                                reserveStatusText = "تم اختيار «لنفسي» • جاري إدخال بيانات ${chosen.fullName}…"
                                pendingAutoFillUser = chosen
                            } else {
                                val users = loadReserveUsers?.invoke() ?: usersStore.loadUsers()
                                when {
                                    users.isEmpty() -> {
                                        reserveStatusText = "تم اختيار «لنفسي»"
                                        showNoUsersBanner = true
                                    }
                                    users.size == 1 -> {
                                        val single = users.first()
                                        selectedReserveUser = single
                                        reserveStatusText = "تم اختيار «لنفسي» • جاري إدخال بيانات ${single.fullName}…"
                                        pendingAutoFillUser = single
                                    }
                                    else -> {
                                        showNoUsersBanner = false
                                        pickerUsers = users
                                        reserveStatusText = "تم اختيار «لنفسي» • اختر المستخدم لشراء الخط"
                                    }
                                }
                            }
                            break
                        }
                        "WAITING_USER_MYSELF" -> {
                            finished = true
                            whoDropdownOpened = true
                            reserveStatusText = null
                            showChooseMyselfPrompt = true
                            break
                        }
                    }
                }
                delay(nextDelayMs)
            }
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
        if (lineNotFoundAborted && !cardEverClicked) {
            if (isManual) {
                lastTriggeredManualDigits = null
            } else {
                lastProgrammaticReserveDigits = null
            }
        }
        if (!finished && !myselfConfirmed) {
            reserveStatusText = when {
                whoDropdownOpened -> {
                    showChooseMyselfPrompt = true
                    null
                }
                planEverClicked -> {
                    showChooseMyselfPrompt = true
                    "تم اختيار الباقة • اختر «لنفسي» ثم اضغط «إتمام العملية»"
                }
                lineButtonClicked -> "تم اختيار $numberToReserve • اضغط «إختار باقة» عند ظهورها"
                cardEverClicked -> "تم اختيار الخط $numberToReserve • اضغط «إختر هذا الخط» أسفل الصفحة"
                else -> null
            }
        }
        if (!myselfConfirmed) {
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

        val detectJs = VodafoneReserveScript.buildDetectSearchInputPhoneJs()
        var pendingDigits: String? = null
        var pendingSinceMs = 0L
        var pendingSelectedDigits: String? = null
        var pendingSelectedSinceMs = 0L

        while (webViewAlive && currentPageTrusted && !isLoading) {
            delay(250L)
            val rawResult = kotlinx.coroutines.suspendCancellableCoroutine<String?> { cont ->
                runCatching {
                    webView.evaluateJavascript(detectJs) { res ->
                        if (cont.isActive) cont.resumeWith(Result.success(res))
                    }
                }.onFailure {
                    if (cont.isActive) cont.resumeWith(Result.success(null))
                }
            }
            if (rawResult == null || rawResult == "null") {
                pendingDigits = null
                pendingSinceMs = 0L
                pendingSelectedDigits = null
                pendingSelectedSinceMs = 0L
                continue
            }
            val parsed = runCatching {
                val unquoted = JSONObject("{\"v\":$rawResult}").getString("v")
                JSONObject(unquoted)
            }.getOrNull() ?: continue
            val hasSelectedNumber = parsed.optBoolean("hasSelectedNumber", false)
            val selectedDigits = normalizeManualReserveDigits(parsed.optString("selectedNumberDigits"))
            if (shouldResumeFromSelectedArea(hasSelectedNumber, selectedDigits)) {
                pendingDigits = null
                pendingSinceMs = 0L
                if (isSameManualOrProgrammaticNumber(selectedDigits, lastTriggeredSelectedDigits) ||
                    isSameManualOrProgrammaticNumber(selectedDigits, lastProgrammaticReserveDigits)
                ) {
                    pendingSelectedDigits = null
                    pendingSelectedSinceMs = 0L
                    continue
                }
                val nowMs = System.currentTimeMillis()
                if (pendingSelectedDigits != selectedDigits) {
                    pendingSelectedDigits = selectedDigits
                    pendingSelectedSinceMs = nowMs
                } else if (nowMs - pendingSelectedSinceMs >= 250L) {
                    lastTriggeredSelectedDigits = selectedDigits
                    lastTriggeredManualDigits = selectedDigits
                    manualResumeStage = VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED
                    manualReserveNumber = selectedDigits
                    manualReserveNonce = nowMs
                    break
                }
                continue
            } else {
                pendingSelectedDigits = null
                pendingSelectedSinceMs = 0L
                if (!hasSelectedNumber) {
                    lastTriggeredSelectedDigits = null
                }
            }

            val found = parsed.optBoolean("found", false)
            if (!found) {
                pendingDigits = null
                pendingSinceMs = 0L
                continue
            }
            val digits = normalizeManualReserveDigits(parsed.optString("digits"))
            val maxLen = parsed.optInt("maxLength", -1)
            if (digits.length < 8) {
                pendingDigits = null
                pendingSinceMs = 0L
                if (digits.isEmpty()) {
                    lastTriggeredManualDigits = null
                    lastProgrammaticReserveDigits = null
                }
                continue
            }
            if (isSameManualOrProgrammaticNumber(digits, lastTriggeredManualDigits) ||
                isSameManualOrProgrammaticNumber(digits, lastProgrammaticReserveDigits)
            ) {
                pendingDigits = null
                pendingSinceMs = 0L
                continue
            }
            val hasMatchingLine = parsed.optBoolean("hasMatchingLine", false)
            val noNumbers = parsed.optBoolean("noNumbers", false)
            val counterValue = parsed.optInt("counterValue", -1)
            if (!shouldStartManualReserve(hasMatchingLine = hasMatchingLine, noNumbers = noNumbers, counterValue = counterValue)) {
                pendingDigits = null
                pendingSinceMs = 0L
                continue
            }
            val debounceMs = resolveManualReserveDebounceMs(digits, maxLen) ?: continue
            val nowMs = System.currentTimeMillis()
            if (pendingDigits != digits) {
                pendingDigits = digits
                pendingSinceMs = nowMs
            } else if (nowMs - pendingSinceMs >= debounceMs) {
                lastTriggeredManualDigits = digits
                manualResumeStage = VodafoneReserveScript.STAGE_START
                manualReserveNumber = digits
                manualReserveNonce = nowMs
                break
            }
        }
    }

    fun startFillingUserDetails(user: ReserveUserProfile) {
        if (!webViewAlive || !currentPageTrusted) {
            reserveStatusText = "تعذر إدخال البيانات لأن الصفحة غير جاهزة"
            reserveClearToken += 1
            return
        }
        fillDetailsJob?.cancel()
        fillDetailsJob = scope.launch {
            reserveStatusText = "جاري إدخال بيانات ${user.fullName}…"
            val attemptNonce = System.currentTimeMillis()
            val js = VodafoneReserveScript.buildFillUserDetailsJs(
                nationalId = user.nationalId,
                firstName = user.firstName,
                lastName = user.lastName,
                paymentProofOption = user.paymentProofOption.name,
                attemptNonce = attemptNonce,
            )
            var nidDone = false
            var firstDone = false
            var lastDone = false
            var allDone = false
            var nextDone = false
            var paymentDone = false
            var consentDone = false
            var goToPaymentDone = false
            var attempt = 0
            while (attempt < 150 && !goToPaymentDone && webViewAlive && currentPageTrusted) {
                attempt += 1
                var nextFillDelayMs = 150L
                val rawResult = kotlinx.coroutines.suspendCancellableCoroutine<String?> { cont ->
                    runCatching {
                        webView.evaluateJavascript(js) { res ->
                            if (cont.isActive) cont.resumeWith(Result.success(res))
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resumeWith(Result.success(null))
                    }
                }
                if (rawResult != null && rawResult != "null") {
                    val parsed = runCatching {
                        val unquoted = JSONObject("{\"v\":$rawResult}").getString("v")
                        JSONObject(unquoted)
                    }.getOrNull()
                    nidDone = parsed?.optBoolean("nationalIdFilled") == true || nidDone
                    firstDone = parsed?.optBoolean("firstNameFilled") == true || firstDone
                    lastDone = parsed?.optBoolean("lastNameFilled") == true || lastDone
                    allDone = parsed?.optBoolean("allFilled") == true || allDone
                    nextDone = parsed?.optBoolean("nextClicked") == true || nextDone
                    paymentDone = parsed?.optBoolean("paymentSelected") == true || paymentDone
                    consentDone = parsed?.optBoolean("consentChecked") == true || consentDone
                    goToPaymentDone = parsed?.optBoolean("goToPaymentClicked") == true
                    when (parsed?.optString("status").orEmpty()) {
                        "WAITING_FIELDS" -> {
                            reserveStatusText = "جاري إدخال بيانات ${user.fullName}…"
                            nextFillDelayMs = 160L
                        }
                        "FIELDS_FILLED_WAITING_NEXT" -> {
                            reserveStatusText = "تم إدخال بيانات ${user.fullName} • جاري الضغط على «التالي»…"
                            nextFillDelayMs = 120L
                        }
                        "NEXT_CLICKED_WAITING_PAYMENT", "WAITING_PAYMENT_SECTION" -> {
                            reserveStatusText = "تم الضغط على «التالي» • بانتظار «بيانات دعم الدفع»…"
                            nextFillDelayMs = 170L
                        }
                        "VERIFYING_PAYMENT_OPTION" -> {
                            reserveStatusText = "جاري اختيار «${user.paymentProofOption.label}»…"
                            nextFillDelayMs = 110L
                        }
                        "WAITING_CONSENT_CHECKBOX" -> {
                            reserveStatusText = "تم اختيار «${user.paymentProofOption.label}» • جاري تحديد مربع الموافقة…"
                            nextFillDelayMs = 130L
                        }
                        "VERIFYING_CONSENT_CHECKBOX" -> {
                            reserveStatusText = "جاري التحقق من تحديد مربع الموافقة…"
                            nextFillDelayMs = 100L
                        }
                        "WAITING_GO_TO_PAYMENT" -> {
                            reserveStatusText = "تمت الموافقة • جاري الضغط على «الذهاب للدفع»…"
                            nextFillDelayMs = 130L
                        }
                        "DONE" -> {
                            goToPaymentDone = true
                            break
                        }
                    }
                }
                delay(nextFillDelayMs)
            }
            if (goToPaymentDone) {
                checkoutPhase = VodafoneReserveScript.CHECKOUT_PHASE_CART_PROCEED
                reserveStatusText = "تم الضغط على «الذهاب للدفع» • بانتظار زر «المتابعة إلى الدفع»…"
            } else {
                reserveStatusText = when {
                    consentDone -> "تم تحديد مربع الموافقة • اضغط «الذهاب للدفع» للمتابعة"
                    paymentDone -> "تم اختيار «${user.paymentProofOption.label}» • حدّد مربع الموافقة ثم اضغط «الذهاب للدفع»"
                    nextDone -> "تم الضغط على «التالي» • تحقق من اختيار «${user.paymentProofOption.label}»"
                    allDone -> "تم إدخال بيانات ${user.fullName} • اضغط «التالي» للمتابعة"
                    nidDone || firstDone || lastDone -> "تم إدخال جزء من بيانات ${user.fullName} • تحقق من باقي الحقول"
                    else -> "لم يتم العثور على حقول البيانات • تأكد من اختيار «لنفسي» ثم حاول مجدداً"
                }
                reserveClearToken += 1
            }
        }
    }

    // Read-only detector: waits for the user to tap "لنفسي" manually, then resumes automatically.
    LaunchedEffect(showChooseMyselfPrompt, webViewAlive, currentPageTrusted, isLoading) {
        if (!showChooseMyselfPrompt || !webViewAlive || !currentPageTrusted || isLoading) {
            return@LaunchedEffect
        }
        val detectMyselfJs = VodafoneReserveScript.buildDetectMyselfSelectedJs()
        while (showChooseMyselfPrompt && webViewAlive && currentPageTrusted && !isLoading) {
            delay(200L)
            val rawResult = kotlinx.coroutines.suspendCancellableCoroutine<String?> { cont ->
                runCatching {
                    webView.evaluateJavascript(detectMyselfJs) { res ->
                        if (cont.isActive) cont.resumeWith(Result.success(res))
                    }
                }.onFailure {
                    if (cont.isActive) cont.resumeWith(Result.success(null))
                }
            }
            if (rawResult == null || rawResult == "null") continue
            val parsed = runCatching {
                val unquoted = JSONObject("{\"v\":$rawResult}").getString("v")
                JSONObject(unquoted)
            }.getOrNull() ?: continue
            if (parsed.optBoolean("selected", false)) {
                showChooseMyselfPrompt = false
                myselfReadyForFill = true
                val chosen = selectedReserveUser
                if (chosen != null) {
                    reserveStatusText = "تم اختيار «لنفسي» • جاري إدخال بيانات ${chosen.fullName}…"
                    startFillingUserDetails(chosen)
                } else {
                    val users = loadReserveUsers?.invoke() ?: usersStore.loadUsers()
                    when {
                        users.isEmpty() -> {
                            reserveStatusText = "تم اختيار «لنفسي»"
                            showNoUsersBanner = true
                        }
                        users.size == 1 -> {
                            val single = users.first()
                            selectedReserveUser = single
                            reserveStatusText = "تم اختيار «لنفسي» • جاري إدخال بيانات ${single.fullName}…"
                            startFillingUserDetails(single)
                        }
                        else -> {
                            showNoUsersBanner = false
                            pickerUsers = users
                            reserveStatusText = "تم اختيار «لنفسي» • اختر المستخدم لشراء الخط"
                        }
                    }
                }
                break
            }
        }
    }

    // Post-payment checkout runner: clicks "المتابعة إلى الدفع" on cart page, then centers
    // "إتمام عملية الشراء" on the final page without clicking it.
    LaunchedEffect(checkoutPhase, webViewAlive, currentPageTrusted) {
        val initialPhase = checkoutPhase ?: return@LaunchedEffect
        if (!webViewAlive || !currentPageTrusted) return@LaunchedEffect
        var activePhase = initialPhase
        var attempt = 0
        var centeredPasses = 0
        while (attempt < 220 && webViewAlive && currentPageTrusted && checkoutPhase != null) {
            if (isLoading) {
                delay(180L)
                continue
            }
            attempt += 1
            val js = VodafoneReserveScript.buildCheckoutStepJs(activePhase)
            val rawResult = kotlinx.coroutines.suspendCancellableCoroutine<String?> { cont ->
                runCatching {
                    webView.evaluateJavascript(js) { res ->
                        if (cont.isActive) cont.resumeWith(Result.success(res))
                    }
                }.onFailure {
                    if (cont.isActive) cont.resumeWith(Result.success(null))
                }
            }
            var nextDelayMs = 200L
            if (rawResult != null && rawResult != "null") {
                val parsed = runCatching {
                    val unquoted = JSONObject("{\"v\":$rawResult}").getString("v")
                    JSONObject(unquoted)
                }.getOrNull()
                when (parsed?.optString("status").orEmpty()) {
                    "CART_PROCEED_CLICKED" -> {
                        activePhase = VodafoneReserveScript.CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE
                        checkoutPhase = activePhase
                        centeredPasses = 0
                        reserveStatusText = "تم الضغط على «المتابعة إلى الدفع» • جاري تحميل صفحة إتمام الشراء…"
                        nextDelayMs = 450L
                    }
                    "COMPLETE_PURCHASE_VISIBLE" -> {
                        activePhase = VodafoneReserveScript.CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE
                        checkoutPhase = activePhase
                        centeredPasses = 0
                        reserveStatusText = "جاري التمرير إلى زر «إتمام عملية الشراء»…"
                        nextDelayMs = 150L
                    }
                    "WAITING_CART_BUTTON" -> {
                        reserveStatusText = "بانتظار زر «المتابعة إلى الدفع» في عربة التسوق…"
                        nextDelayMs = 200L
                    }
                    "WAITING_COMPLETE_PURCHASE" -> {
                        reserveStatusText = "جاري النزول إلى زر «إتمام عملية الشراء»…"
                        nextDelayMs = 220L
                    }
                    "COMPLETE_PURCHASE_CENTERED" -> {
                        centeredPasses += 1
                        if (centeredPasses >= 2) {
                            checkoutPhase = null
                            reserveStatusText = "اضغط على زر «إتمام عملية الشراء» لإكمال الحجز"
                            break
                        }
                        reserveStatusText = "جاري تثبيت زر «إتمام عملية الشراء» في وسط الشاشة…"
                        nextDelayMs = 450L
                    }
                }
            }
            delay(nextDelayMs)
        }
        if (attempt >= 220 && checkoutPhase != null) {
            val timedOutPhase = checkoutPhase
            checkoutPhase = null
            reserveStatusText = if (timedOutPhase == VodafoneReserveScript.CHECKOUT_PHASE_CART_PROCEED) {
                "اضغط على زر «المتابعة إلى الدفع» أسفل الصفحة للمتابعة"
            } else {
                "انزل لأسفل الصفحة واضغط على زر «إتمام عملية الشراء»"
            }
            reserveClearToken += 1
        }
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
                if (!webViewAlive || !currentPageTrusted || rawResult == null || rawResult == "null") {
                    return@evaluateJavascript
                }
                try {
                    val unquoted = JSONObject("{\"v\":$rawResult}").getString("v")
                    val json = JSONObject(unquoted)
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
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                    .testTag("choose_myself_prompt_card"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface.copy(alpha = 0.98f)),
                border = BorderStroke(1.5.dp, colorScheme.primary),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "اختر «لنفسي» ثم سأستكمل الحجز تلقائياً",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { showChooseMyselfPrompt = false },
                            modifier = Modifier.testTag("dismiss_choose_myself_prompt_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "إغلاق",
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = "اضغط على «لنفسي» في الصفحة بالأسفل وسأُكمل إدخال البيانات والمتابعة للدفع تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("complete_reserve_process_button"),
                    ) {
                        Text(
                            text = "متابعة الآن",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        } else if (showNoUsersBanner) {
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                    .testTag("no_users_saved_banner"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface.copy(alpha = 0.98f)),
                border = BorderStroke(1.2.dp, colorScheme.primary.copy(alpha = 0.65f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "لا يوجد مستخدمون محفوظون بعد",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { showNoUsersBanner = false },
                            modifier = Modifier.testTag("dismiss_no_users_banner_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "إغلاق",
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            showNoUsersBanner = false
                            onOpenUsersSettings()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("live_add_user_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "إضافة مستخدم",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        } else {
            reserveStatusText?.let { statusMsg ->
                Card(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = colorScheme.surface.copy(alpha = 0.96f)),
                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = statusMsg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        pickerUsers?.let { candidates ->
            AlertDialog(
                onDismissRequest = {
                    pickerDismissedForNonce = if (reserveRequestNonce > 0L) reserveRequestNonce else manualReserveNonce
                    pickerUsers = null
                },
                title = { Text("اختر المستخدم لشراء الخط") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        candidates.forEach { user ->
                            Surface(
                                onClick = {
                                    pickerUsers = null
                                    selectedReserveUser = user
                                    if (myselfReadyForFill || (!isReserveRunnerActive && !showChooseMyselfPrompt)) {
                                        startFillingUserDetails(user)
                                    } else {
                                        reserveStatusText = "سيتم إدخال بيانات ${user.fullName} فور اختيار «لنفسي»…"
                                    }
                                },
                                shape = MaterialTheme.shapes.medium,
                                color = colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("reserve_picker_user_${user.id}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.fullName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.onSurface,
                                        )
                                        Text(
                                            text = user.maskedNationalId(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = user.paymentProofOption.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = {
                            pickerDismissedForNonce = if (reserveRequestNonce > 0L) reserveRequestNonce else manualReserveNonce
                            pickerUsers = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("إلغاء")
                    }
                },
                modifier = Modifier.testTag("reserve_user_picker_dialog"),
            )
        }

        if (mainFrameError != null) {
            Card(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "تعذر فتح الصفحة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = mainFrameError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {
                            mainFrameError = null
                            isLoading = true
                            if (webViewAlive) webView.loadUrl(targetUrl) else webViewGeneration += 1
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(imageVector = Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_reload_page))
                    }
                }
            }
        }
    }
}

internal enum class ReserveBackAction {
    EXIT_TO_APP,
    DISMISS_USER_PICKER,
    WEBVIEW_GO_BACK,
}

internal fun resolveReserveBackAction(
    isReserveFlowActive: Boolean,
    isUserPickerOpen: Boolean,
    canWebViewGoBack: Boolean,
): ReserveBackAction = when {
    !isReserveFlowActive -> ReserveBackAction.EXIT_TO_APP
    isUserPickerOpen -> ReserveBackAction.DISMISS_USER_PICKER
    canWebViewGoBack -> ReserveBackAction.WEBVIEW_GO_BACK
    else -> ReserveBackAction.EXIT_TO_APP
}

internal fun normalizeManualReserveDigits(raw: String): String {
    val sb = StringBuilder(raw.length)
    for (ch in raw) {
        when (ch) {
            in '0'..'9' -> sb.append(ch)
            in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
            in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
        }
    }
    return sb.toString()
}

internal fun resolveManualReserveDebounceMs(digits: String, maxLength: Int): Long? {
    if (digits.length < 8) return null
    if (digits.length >= 11 || (maxLength in 8..11 && digits.length >= maxLength)) {
        return 450L
    }
    return 1_200L
}

internal fun isSameManualOrProgrammaticNumber(digits: String, reference: String?): Boolean {
    if (digits.isBlank() || reference.isNullOrBlank()) return false
    if (digits == reference) return true
    if (digits.length >= 8 && reference.length >= digits.length && reference.endsWith(digits)) return true
    if (reference.length >= 8 && digits.length >= reference.length && digits.endsWith(reference)) return true
    return false
}

internal fun shouldStartManualReserve(
    hasMatchingLine: Boolean,
    noNumbers: Boolean,
    counterValue: Int,
): Boolean = hasMatchingLine && !noNumbers && counterValue != 0

internal fun shouldResumeFromSelectedArea(
    hasSelectedNumber: Boolean,
    selectedDigits: String,
): Boolean = hasSelectedNumber && selectedDigits.length >= 10

private fun dispatchRealWebViewTap(
    webView: WebView,
    cssX: Float,
    cssY: Float,
    viewportW: Float,
    viewportH: Float,
) {
    if (cssX < 0f || cssY < 0f || viewportW <= 0f || viewportH <= 0f) return
    val viewW = webView.width.toFloat()
    val viewH = webView.height.toFloat()
    if (viewW <= 0f || viewH <= 0f) return
    val tapX = ((cssX / viewportW) * viewW).coerceIn(1f, (viewW - 1f).coerceAtLeast(1f))
    val tapY = ((cssY / viewportH) * viewH).coerceIn(1f, (viewH - 1f).coerceAtLeast(1f))
    val downTime = SystemClock.uptimeMillis()
    runCatching {
        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, tapX, tapY, 0)
        try {
            webView.dispatchTouchEvent(down)
        } finally {
            down.recycle()
        }
        webView.postDelayed({
            runCatching {
                val upTime = SystemClock.uptimeMillis()
                val up = MotionEvent.obtain(downTime, upTime, MotionEvent.ACTION_UP, tapX, tapY, 0)
                try {
                    webView.dispatchTouchEvent(up)
                } finally {
                    up.recycle()
                }
            }
        }, 45L)
    }
}
