package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.web.VodafoneReserveScript
import com.example.data.web.WebViewThemeScript
import com.example.model.MonitorPreset
import com.example.util.ReserveUserProfile
import com.example.util.ReserveUsersStore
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
    val colorScheme = MaterialTheme.colorScheme
    val themeSpec = rememberLiveWebViewThemeSpec()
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
    var myselfScreenTapCount by remember { mutableIntStateOf(0) }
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

    val touchSlopPx = remember(context) { ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(16f) }
    val myselfTapTracker = remember(touchSlopPx) { MyselfStepTapTracker(touchSlopPx = touchSlopPx) }

    val containerLayout = remember(context) {
        TapObservingFrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }

    val webView = remember(context, webViewGeneration) {
        createConfiguredLiveWebView(context, currentThemeSpec.backgroundArgb)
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

    val isReserveBackInterceptActive = isReserveFlowActive || (reserveRequestNonce > 0L && !pendingReserveNumber.isNullOrBlank())
    fun clearReserveUiState() {
        fillDetailsJob?.cancel(); fillDetailsJob = null; checkoutPhase = null
        manualReserveNumber = null; manualReserveNonce = 0L; selectedReserveUser = null
        myselfReadyForFill = false; pendingAutoFillUser = null; showChooseMyselfPrompt = false
        myselfTapTracker.reset(); myselfScreenTapCount = 0
    }
    BackHandler(enabled = isReserveBackInterceptActive && webViewAlive) {
        when (resolveReserveBackAction(isReserveBackInterceptActive, pickerUsers != null, runCatching { webView.canGoBack() }.getOrDefault(false))) {
            ReserveBackAction.DISMISS_USER_PICKER -> {
                pickerDismissedForNonce = if (reserveRequestNonce > 0L) reserveRequestNonce else manualReserveNonce
                pickerUsers = null
            }
            ReserveBackAction.WEBVIEW_GO_BACK -> { clearReserveUiState(); reserveStatusText = null; runCatching { webView.goBack() } }
            ReserveBackAction.EXIT_TO_APP -> { clearReserveUiState(); onExitReserveFlow() }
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

        executeLiveReserveRequest(
            webView = webView,
            isExternal = isExternal,
            isManual = isManual,
            activeNonce = activeNonce,
            numberToReserve = numberToReserve,
            startingStage = startingStage,
            callbacks = ReserveEffectCallbacks(
                loadUsers = { loadReserveUsers?.invoke() ?: usersStore.loadUsers() },
                isWebViewAlive = { webViewAlive },
                isPageTrusted = { currentPageTrusted },
                getSelectedUser = { selectedReserveUser },
                isPickerOpen = { pickerUsers != null },
                getPickerDismissedForNonce = { pickerDismissedForNonce },
                onSelectSingleUser = { selectedReserveUser = it },
                onShowPicker = { pickerUsers = it },
                onStatusChange = { reserveStatusText = it },
                onMyselfReady = { myselfReadyForFill = true },
                onHideMyselfPrompt = { showChooseMyselfPrompt = false },
                onShowMyselfPrompt = { showChooseMyselfPrompt = true },
                onAutoFillUser = { pendingAutoFillUser = it },
                onShowNoUsers = { showNoUsersBanner = true },
                onHideNoUsers = { showNoUsersBanner = false },
                onSetRunnerActive = { isReserveRunnerActive = it },
                onResetStateForRun = {
                    showChooseMyselfPrompt = false
                    showNoUsersBanner = false
                    selectedReserveUser = null
                    myselfReadyForFill = false
                    pendingAutoFillUser = null
                },
                onReserveAttemptFinished = { ext, nonce, lineNotFoundNoClick, statusMsg, showMyself, incClear ->
                    if (ext) {
                        lastHandledReserveNonce = nonce
                    } else {
                        lastHandledManualReserveNonce = nonce
                        manualReserveNumber = null
                        manualResumeStage = VodafoneReserveScript.STAGE_START
                    }
                    if (lineNotFoundNoClick) {
                        if (!ext) {
                            lastTriggeredManualDigits = null
                        } else {
                            lastProgrammaticReserveDigits = null
                        }
                    }
                    if (statusMsg != null || showMyself) {
                        if (showMyself) showChooseMyselfPrompt = true
                        reserveStatusText = statusMsg
                    }
                    if (incClear) {
                        reserveClearToken += 1
                    }
                },
                onExternalHandled = onReserveHandled,
            ),
        )
    }

    LaunchedEffect(
        webViewAlive, currentPageTrusted, isLoading, isReserveRunnerActive,
        hasPendingExternalReserve, hasPendingManualReserve, showChooseMyselfPrompt,
        checkoutPhase != null, pickerUsers != null, fillDetailsJob != null,
    ) {
        if (!webViewAlive || !currentPageTrusted || isLoading || isReserveRunnerActive ||
            hasPendingExternalReserve || hasPendingManualReserve || showChooseMyselfPrompt ||
            checkoutPhase != null || pickerUsers != null || fillDetailsJob != null
        ) return@LaunchedEffect
        runManualReserveDetectorLoop(
            webView = webView,
            isWebViewAlive = { webViewAlive },
            isPageTrusted = { currentPageTrusted },
            isLoading = { isLoading },
            getLastTriggeredManualDigits = { lastTriggeredManualDigits },
            getLastTriggeredSelectedDigits = { lastTriggeredSelectedDigits },
            getLastProgrammaticDigits = { lastProgrammaticReserveDigits },
            onClearSelectedDigits = { lastTriggeredSelectedDigits = null },
            onClearManualAndProgrammaticDigits = { lastTriggeredManualDigits = null; lastProgrammaticReserveDigits = null },
            onTriggerReserve = { digits, resumeStage, nonce ->
                if (resumeStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED) lastTriggeredSelectedDigits = digits
                lastTriggeredManualDigits = digits; manualResumeStage = resumeStage
                manualReserveNumber = digits; manualReserveNonce = nonce
            },
        )
    }

    fun startFillingUserDetails(user: ReserveUserProfile) {
        if (!webViewAlive || !currentPageTrusted) {
            reserveStatusText = "تعذر إدخال البيانات لأن الصفحة غير جاهزة"; reserveClearToken += 1; return
        }
        fillDetailsJob?.cancel()
        fillDetailsJob = scope.launch {
            runFillUserDetailsLoop(
                webView = webView, user = user,
                isWebViewAlive = { webViewAlive }, isPageTrusted = { currentPageTrusted },
                onStatusChange = { reserveStatusText = it },
                onGoToPaymentClicked = {
                    checkoutPhase = VodafoneReserveScript.CHECKOUT_PHASE_CART_PROCEED
                    reserveStatusText = "تم الضغط على «الذهاب للدفع» • بانتظار زر «المتابعة إلى الدفع»…"
                },
                onIncompleteFinished = { message -> reserveStatusText = message; reserveClearToken += 1 },
            )
        }
    }

    fun completeAfterMyselfStep() {
        showChooseMyselfPrompt = false
        myselfTapTracker.reset()
        myselfScreenTapCount = 0
        myselfReadyForFill = true
        resolveBuyerAfterMyselfSelected(
            alreadySelectedUser = selectedReserveUser,
            loadUsers = { loadReserveUsers?.invoke() ?: usersStore.loadUsers() },
            onAutoFillUser = { user, msg -> reserveStatusText = msg; startFillingUserDetails(user) },
            onSelectSingleUser = { selectedReserveUser = it },
            onShowNoUsers = { msg -> reserveStatusText = msg; showNoUsersBanner = true },
            onShowPicker = { users, msg -> showNoUsersBanner = false; pickerUsers = users; reserveStatusText = msg },
        )
    }

    val currentCompleteAfterMyselfStep by rememberUpdatedState(::completeAfterMyselfStep)
    val isWaitingMyselfTap by rememberUpdatedState(showChooseMyselfPrompt && webViewAlive && currentPageTrusted && !isLoading)

    DisposableEffect(containerLayout, showChooseMyselfPrompt) {
        if (showChooseMyselfPrompt) {
            myselfTapTracker.reset()
            myselfScreenTapCount = 0
            containerLayout.onUserTouchEvent = { ev ->
                if (isWaitingMyselfTap) {
                    val completed = myselfTapTracker.onTouchEvent(
                        actionMasked = ev.actionMasked,
                        x = ev.x,
                        y = ev.y,
                        eventTimeMs = ev.eventTime,
                    )
                    myselfScreenTapCount = myselfTapTracker.tapCount
                    if (completed) {
                        containerLayout.onUserTouchEvent = null
                        scope.launch {
                            delay(200L)
                            if (showChooseMyselfPrompt && webViewAlive && currentPageTrusted) {
                                currentCompleteAfterMyselfStep()
                            }
                        }
                    }
                }
            }
        } else {
            containerLayout.onUserTouchEvent = null
            myselfTapTracker.reset()
            myselfScreenTapCount = 0
        }
        onDispose {
            containerLayout.onUserTouchEvent = null
        }
    }

    LaunchedEffect(checkoutPhase, webViewAlive, currentPageTrusted) {
        val initialPhase = checkoutPhase ?: return@LaunchedEffect
        if (!webViewAlive || !currentPageTrusted) return@LaunchedEffect
        runCheckoutPhaseLoop(
            webView = webView, initialPhase = initialPhase,
            isWebViewAlive = { webViewAlive }, isPageTrusted = { currentPageTrusted }, isLoading = { isLoading },
            getCheckoutPhase = { checkoutPhase }, onPhaseChange = { checkoutPhase = it },
            onStatusChange = { reserveStatusText = it },
            onTimeout = { message -> reserveStatusText = message; reserveClearToken += 1 },
        )
    }

    LaunchedEffect(pendingAutoFillUser) {
        val user = pendingAutoFillUser ?: return@LaunchedEffect
        pendingAutoFillUser = null; startFillingUserDetails(user)
    }

    LaunchedEffect(reserveClearToken) {
        if (reserveClearToken > 0) { delay(3_500L); reserveStatusText = null }
    }

    fun runInspectAndHighlight(activeSelector: String, forceSyncReading: Boolean = false, highlightElement: Boolean = true) =
        inspectAndHighlightLiveCounter(
            webView = webView, activeSelector = activeSelector, forceSyncReading = forceSyncReading, highlightElement = highlightElement,
            isWebViewAlive = { webViewAlive }, isPageTrusted = { currentPageTrusted },
            getDetectedCount = { detectedCount }, getLastSyncedCount = { lastSyncedCount }, getLastSyncAtMs = { lastSyncAtMs },
            onSelectorDetected = { detectedSelector = it }, onCountDetected = { detectedCount = it },
            onSynced = { count, now -> lastSyncedCount = count; lastSyncAtMs = now },
            onLiveReadingDetected = onLiveReadingDetected,
        )

    DisposableEffect(webView, targetUrl) {
        webViewAlive = true; currentPageTrusted = false
        containerLayout.removeAllViews(); containerLayout.addView(webView)
        val cleanup = attachLiveWebViewClients(
            webView = webView, containerLayout = containerLayout, targetUrl = targetUrl, pageHost = expectedHost, scope = scope,
            getThemeSpec = { currentThemeSpec },
            isWebViewAlive = { webViewAlive }, onSetWebViewAlive = { webViewAlive = it },
            isPageTrusted = { currentPageTrusted }, onSetPageTrusted = { currentPageTrusted = it },
            isLoading = { isLoading }, onSetLoading = { isLoading = it },
            onSetProgress = { loadProgress = it }, onSetMainFrameError = { mainFrameError = it },
            getDetectedCount = { detectedCount }, getSelectorToWatch = { counterSelector.ifBlank { detectedSelector } },
            onCancelFillDetailsJob = { fillDetailsJob?.cancel(); fillDetailsJob = null },
            onRenderProcessGoneWhileAlive = {
                if (webViewGeneration < 3) webViewGeneration += 1
                else mainFrameError = "توقف محرك الصفحة، يرجى إعادة المحاولة."
            },
            onInspectAndHighlight = { sel, forceSync, highlight -> runInspectAndHighlight(sel, forceSync, highlight) },
        )
        onDispose(cleanup)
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

        LiveWebViewOverlays(
            isLoading = isLoading,
            loadProgress = loadProgress,
            showChooseMyselfPrompt = showChooseMyselfPrompt,
            myselfScreenTapCount = myselfScreenTapCount,
            showNoUsersBanner = showNoUsersBanner,
            reserveStatusText = reserveStatusText,
            pickerUsers = pickerUsers,
            mainFrameError = mainFrameError,
            onDismissMyselfPrompt = {
                showChooseMyselfPrompt = false
                myselfTapTracker.reset()
                myselfScreenTapCount = 0
            },
            onContinueMyselfPrompt = {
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
            onDismissNoUsers = { showNoUsersBanner = false },
            onAddUser = {
                showNoUsersBanner = false
                onOpenUsersSettings()
            },
            onSelectUser = { user ->
                pickerUsers = null
                selectedReserveUser = user
                if (myselfReadyForFill || (!isReserveRunnerActive && !showChooseMyselfPrompt)) {
                    startFillingUserDetails(user)
                } else {
                    reserveStatusText = "سيتم إدخال بيانات ${user.fullName} فور اختيار «لنفسي»…"
                }
            },
            onDismissPicker = {
                pickerDismissedForNonce = if (reserveRequestNonce > 0L) reserveRequestNonce else manualReserveNonce
                pickerUsers = null
            },
            onReloadError = {
                mainFrameError = null
                isLoading = true
                if (webViewAlive) webView.loadUrl(targetUrl) else webViewGeneration += 1
            },
        )
    }
}
