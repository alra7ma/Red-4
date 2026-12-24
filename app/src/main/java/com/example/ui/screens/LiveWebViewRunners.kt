package com.example.ui.screens

import android.os.SystemClock
import android.webkit.WebView
import com.example.data.web.VodafoneReserveScript
import com.example.util.ReserveUserProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject

/** Parses a WebView evaluateJavascript string-wrapped JSON payload into a [JSONObject]. */
internal fun parseWebViewJsonObject(rawResult: String?): JSONObject? {
    if (rawResult == null || rawResult == "null") return null
    return runCatching {
        val unquoted = JSONObject("{\"v\":$rawResult}").getString("v")
        JSONObject(unquoted)
    }.getOrNull()
}

/** Evaluates [script] in [this] WebView and parses the JSON result on a cancellable coroutine. */
internal suspend fun WebView.evaluateJsonObject(script: String): JSONObject? {
    val rawResult = suspendCancellableCoroutine<String?> { cont ->
        runCatching {
            evaluateJavascript(script) { res ->
                if (cont.isActive) cont.resumeWith(Result.success(res))
            }
        }.onFailure {
            if (cont.isActive) cont.resumeWith(Result.success(null))
        }
    }
    return parseWebViewJsonObject(rawResult)
}

internal data class ReserveRunSummary(
    val finished: Boolean,
    val myselfConfirmed: Boolean,
    val lineNotFoundAborted: Boolean,
    val whoDropdownOpened: Boolean,
    val planEverClicked: Boolean,
    val lineButtonClicked: Boolean,
    val cardEverClicked: Boolean,
)

/** Shared buyer resolution once "لنفسي" is confirmed (auto-fill single user, prompt picker, or show empty banner). */
internal fun resolveBuyerAfterMyselfSelected(
    alreadySelectedUser: ReserveUserProfile?,
    loadUsers: () -> List<ReserveUserProfile>,
    onAutoFillUser: (ReserveUserProfile, String) -> Unit,
    onSelectSingleUser: (ReserveUserProfile) -> Unit,
    onShowNoUsers: (String) -> Unit,
    onShowPicker: (List<ReserveUserProfile>, String) -> Unit,
) {
    if (alreadySelectedUser != null) {
        onAutoFillUser(alreadySelectedUser, "تم اختيار «لنفسي» • جاري إدخال بيانات ${alreadySelectedUser.fullName}…")
        return
    }
    val users = loadUsers()
    when {
        users.isEmpty() -> onShowNoUsers("تم اختيار «لنفسي»")
        users.size == 1 -> {
            val single = users.first()
            onSelectSingleUser(single)
            onAutoFillUser(single, "تم اختيار «لنفسي» • جاري إدخال بيانات ${single.fullName}…")
        }
        else -> onShowPicker(users, "تم اختيار «لنفسي» • اختر المستخدم لشراء الخط")
    }
}

internal suspend fun runReserveNumberLoop(
    webView: WebView,
    numberToReserve: String,
    activeNonce: Long,
    isManual: Boolean,
    startingStage: String,
    isWebViewAlive: () -> Boolean,
    isPageTrusted: () -> Boolean,
    getSelectedUser: () -> ReserveUserProfile?,
    onCardClickedForBuyerPrompt: () -> Unit,
    onStatusChange: (String?) -> Unit,
    onMyselfConfirmed: () -> Unit,
    onWaitingUserMyself: () -> Unit,
): ReserveRunSummary {
    var finished = false
    var myselfConfirmed = false
    var lineNotFoundAborted = false
    var notFoundConsecutive = 0
    var cardEverClicked = startingStage == VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED
    var lineButtonClicked = false
    var planEverClicked = false
    var whoDropdownOpened = false
    var lastRealTapAtMs = 0L
    var resumeStage = startingStage
    var attempt = 0

    while (attempt < 150 && !finished && isWebViewAlive() && isPageTrusted()) {
        attempt += 1
        val js = VodafoneReserveScript.buildReserveNumberJs(
            phoneNumber = numberToReserve,
            attemptNonce = activeNonce,
            postCardClickDelayMs = 100L,
            resumeStage = resumeStage,
        )
        val parsed = webView.evaluateJsonObject(js)
        var nextDelayMs = 90L
        if (parsed != null) {
            val status = parsed.optString("status")
            val remainingMs = parsed.optLong("remainingMs", 0L)
            if (parsed.optBoolean("cardClicked")) {
                cardEverClicked = true
                onCardClickedForBuyerPrompt()
            }
            if (parsed.optBoolean("buttonClicked")) {
                lineButtonClicked = true
                if (resumeStage == VodafoneReserveScript.STAGE_START) {
                    resumeStage = VodafoneReserveScript.STAGE_AFTER_LINE_CHOSEN
                }
            }
            if (parsed.optBoolean("planClicked")) {
                planEverClicked = true
                resumeStage = VodafoneReserveScript.STAGE_AFTER_PLAN_CHOSEN
            }
            // Dispatch genuine OS-level isTrusted MotionEvent tap if JS requests it
            if (parsed.optBoolean("needsRealTap") && isWebViewAlive()) {
                val nowMs = SystemClock.uptimeMillis()
                if (nowMs - lastRealTapAtMs >= 60L) {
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
                    onStatusChange(null)
                    val maxNotFound = if (isManual) 3 else 10
                    if (!cardEverClicked && notFoundConsecutive >= maxNotFound) {
                        lineNotFoundAborted = true
                        break
                    }
                    nextDelayMs = 120L
                }
                "INPUT_FILLED_WAITING_CARD" -> {
                    notFoundConsecutive = 0
                    onStatusChange(null)
                    nextDelayMs = 90L
                }
                "CARD_CLICKED_WAITING_DELAY" -> {
                    notFoundConsecutive = 0
                    val chosen = getSelectedUser()
                    onStatusChange(
                        chosen?.let {
                            "تم اختيار الخط $numberToReserve لـ ${it.fullName}…"
                        } ?: "تم اختيار الخط $numberToReserve • جاري المتابعة…",
                    )
                    nextDelayMs = remainingMs.coerceIn(20L, 120L) + 15L
                }
                "WAITING_BOTTOM_BUTTON" -> {
                    onStatusChange("جاري الضغط على «إختر هذا الخط»…")
                    nextDelayMs = 80L
                }
                "LINE_CHOSEN_WAITING_PLAN", "WAITING_PLAN_BUTTON" -> {
                    onStatusChange("تم اختيار الخط • جاري اختيار الباقة…")
                    nextDelayMs = 90L
                }
                "PLAN_CLICKED_WAITING_SUMMARY", "WAITING_BUYING_FOR_WHO" -> {
                    onStatusChange("تم اختيار الباقة • بانتظار ظهور خيار «لنفسي»…")
                    nextDelayMs = 90L
                }
                "MYSELF_SELECTED", "DONE" -> {
                    finished = true
                    myselfConfirmed = true
                    onMyselfConfirmed()
                    break
                }
                "WAITING_USER_MYSELF" -> {
                    finished = true
                    whoDropdownOpened = true
                    onWaitingUserMyself()
                    break
                }
            }
        }
        delay(nextDelayMs)
    }

    return ReserveRunSummary(
        finished = finished,
        myselfConfirmed = myselfConfirmed,
        lineNotFoundAborted = lineNotFoundAborted,
        whoDropdownOpened = whoDropdownOpened,
        planEverClicked = planEverClicked,
        lineButtonClicked = lineButtonClicked,
        cardEverClicked = cardEverClicked,
    )
}

internal suspend fun runManualReserveDetectorLoop(
    webView: WebView,
    isWebViewAlive: () -> Boolean,
    isPageTrusted: () -> Boolean,
    isLoading: () -> Boolean,
    getLastTriggeredManualDigits: () -> String?,
    getLastTriggeredSelectedDigits: () -> String?,
    getLastProgrammaticDigits: () -> String?,
    onClearSelectedDigits: () -> Unit,
    onClearManualAndProgrammaticDigits: () -> Unit,
    onTriggerReserve: (digits: String, resumeStage: String, nonce: Long) -> Unit,
) {
    val detectJs = VodafoneReserveScript.buildDetectSearchInputPhoneJs()
    var pendingDigits: String? = null
    var pendingSinceMs = 0L
    var pendingSelectedDigits: String? = null
    var pendingSelectedSinceMs = 0L

    while (isWebViewAlive() && isPageTrusted() && !isLoading()) {
        delay(120L)
        val parsed = webView.evaluateJsonObject(detectJs)
        if (parsed == null) {
            pendingDigits = null
            pendingSinceMs = 0L
            pendingSelectedDigits = null
            pendingSelectedSinceMs = 0L
            continue
        }
        val hasSelectedNumber = parsed.optBoolean("hasSelectedNumber", false)
        val selectedDigits = normalizeManualReserveDigits(parsed.optString("selectedNumberDigits"))
        if (shouldResumeFromSelectedArea(hasSelectedNumber, selectedDigits)) {
            pendingDigits = null
            pendingSinceMs = 0L
            if (isSameManualOrProgrammaticNumber(selectedDigits, getLastTriggeredSelectedDigits()) ||
                isSameManualOrProgrammaticNumber(selectedDigits, getLastProgrammaticDigits())
            ) {
                pendingSelectedDigits = null
                pendingSelectedSinceMs = 0L
                continue
            }
            val nowMs = System.currentTimeMillis()
            if (pendingSelectedDigits != selectedDigits) {
                pendingSelectedDigits = selectedDigits
                pendingSelectedSinceMs = nowMs
            } else if (nowMs - pendingSelectedSinceMs >= 100L) {
                onTriggerReserve(selectedDigits, VodafoneReserveScript.STAGE_AFTER_CARD_CLICKED, nowMs)
                break
            }
            continue
        } else {
            pendingSelectedDigits = null
            pendingSelectedSinceMs = 0L
            if (!hasSelectedNumber) {
                onClearSelectedDigits()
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
                onClearManualAndProgrammaticDigits()
            }
            continue
        }
        if (isSameManualOrProgrammaticNumber(digits, getLastTriggeredManualDigits()) ||
            isSameManualOrProgrammaticNumber(digits, getLastProgrammaticDigits())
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
            onTriggerReserve(digits, VodafoneReserveScript.STAGE_START, nowMs)
            break
        }
    }
}

internal suspend fun runFillUserDetailsLoop(
    webView: WebView,
    user: ReserveUserProfile,
    isWebViewAlive: () -> Boolean,
    isPageTrusted: () -> Boolean,
    onStatusChange: (String?) -> Unit,
    onGoToPaymentClicked: () -> Unit,
    onIncompleteFinished: (String) -> Unit,
) {
    onStatusChange("جاري إدخال بيانات ${user.fullName}…")
    val attemptNonce = System.currentTimeMillis()
    val js = VodafoneReserveScript.buildFillUserDetailsJs(
        nationalId = user.nationalId,
        firstName = user.firstName,
        lastName = user.lastName,
        paymentProofOption = user.paymentProofOption.name,
        attemptNonce = attemptNonce,
        preNextClickDelayMs = 80L,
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
    while (attempt < 150 && !goToPaymentDone && isWebViewAlive() && isPageTrusted()) {
        attempt += 1
        var nextFillDelayMs = 80L
        val parsed = webView.evaluateJsonObject(js)
        if (parsed != null) {
            nidDone = parsed.optBoolean("nationalIdFilled") || nidDone
            firstDone = parsed.optBoolean("firstNameFilled") || firstDone
            lastDone = parsed.optBoolean("lastNameFilled") || lastDone
            allDone = parsed.optBoolean("allFilled") || allDone
            nextDone = parsed.optBoolean("nextClicked") || nextDone
            paymentDone = parsed.optBoolean("paymentSelected") || paymentDone
            consentDone = parsed.optBoolean("consentChecked") || consentDone
            goToPaymentDone = parsed.optBoolean("goToPaymentClicked")
            when (parsed.optString("status")) {
                "WAITING_FIELDS" -> {
                    onStatusChange("جاري إدخال بيانات ${user.fullName}…")
                    nextFillDelayMs = 90L
                }
                "FIELDS_FILLED_WAITING_NEXT" -> {
                    onStatusChange("تم إدخال بيانات ${user.fullName} • جاري الضغط على «التالي»…")
                    nextFillDelayMs = 70L
                }
                "NEXT_CLICKED_WAITING_PAYMENT", "WAITING_PAYMENT_SECTION" -> {
                    onStatusChange("تم الضغط على «التالي» • بانتظار «بيانات دعم الدفع»…")
                    nextFillDelayMs = 90L
                }
                "VERIFYING_PAYMENT_OPTION" -> {
                    onStatusChange("جاري اختيار «${user.paymentProofOption.label}»…")
                    nextFillDelayMs = 60L
                }
                "WAITING_CONSENT_CHECKBOX" -> {
                    onStatusChange("تم اختيار «${user.paymentProofOption.label}» • جاري تحديد مربع الموافقة…")
                    nextFillDelayMs = 75L
                }
                "VERIFYING_CONSENT_CHECKBOX" -> {
                    onStatusChange("جاري التحقق من تحديد مربع الموافقة…")
                    nextFillDelayMs = 60L
                }
                "WAITING_GO_TO_PAYMENT" -> {
                    onStatusChange("تمت الموافقة • جاري الضغط على «الذهاب للدفع»…")
                    nextFillDelayMs = 75L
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
        onGoToPaymentClicked()
    } else {
        val message = when {
            consentDone -> "تم تحديد مربع الموافقة • اضغط «الذهاب للدفع» للمتابعة"
            paymentDone -> "تم اختيار «${user.paymentProofOption.label}» • حدّد مربع الموافقة ثم اضغط «الذهاب للدفع»"
            nextDone -> "تم الضغط على «التالي» • تحقق من اختيار «${user.paymentProofOption.label}»"
            allDone -> "تم إدخال بيانات ${user.fullName} • اضغط «التالي» للمتابعة"
            nidDone || firstDone || lastDone -> "تم إدخال جزء من بيانات ${user.fullName} • تحقق من باقي الحقول"
            else -> "لم يتم العثور على حقول البيانات • تأكد من اختيار «لنفسي» ثم حاول مجدداً"
        }
        onIncompleteFinished(message)
    }
}

/** Read-only detector loop: waits for the user to tap "لنفسي" manually, then invokes [onMyselfSelected]. */
internal suspend fun runMyselfSelectedDetectorLoop(
    webView: WebView,
    isPromptShowing: () -> Boolean,
    isWebViewAlive: () -> Boolean,
    isPageTrusted: () -> Boolean,
    isLoading: () -> Boolean,
    onMyselfSelected: () -> Unit,
) {
    val detectMyselfJs = VodafoneReserveScript.buildDetectMyselfSelectedJs()
    while (isPromptShowing() && isWebViewAlive() && isPageTrusted() && !isLoading()) {
        delay(100L)
        val parsed = webView.evaluateJsonObject(detectMyselfJs) ?: continue
        if (parsed.optBoolean("selected", false)) {
            onMyselfSelected()
            break
        }
    }
}

/** Post-payment checkout runner: clicks "المتابعة إلى الدفع" then centers "إتمام عملية الشراء" without clicking. */
internal suspend fun runCheckoutPhaseLoop(
    webView: WebView,
    initialPhase: String,
    isWebViewAlive: () -> Boolean,
    isPageTrusted: () -> Boolean,
    isLoading: () -> Boolean,
    getCheckoutPhase: () -> String?,
    onPhaseChange: (String?) -> Unit,
    onStatusChange: (String?) -> Unit,
    onTimeout: (String) -> Unit,
) {
    var activePhase = initialPhase
    var attempt = 0
    var centeredPasses = 0
    while (attempt < 220 && isWebViewAlive() && isPageTrusted() && getCheckoutPhase() != null) {
        if (isLoading()) {
            delay(100L)
            continue
        }
        attempt += 1
        val js = VodafoneReserveScript.buildCheckoutStepJs(activePhase)
        val parsed = webView.evaluateJsonObject(js)
        var nextDelayMs = 100L
        if (parsed != null) {
            when (parsed.optString("status")) {
                "CART_PROCEED_CLICKED" -> {
                    activePhase = VodafoneReserveScript.CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE
                    onPhaseChange(activePhase)
                    centeredPasses = 0
                    onStatusChange("تم الضغط على «المتابعة إلى الدفع» • جاري تحميل صفحة إتمام الشراء…")
                    nextDelayMs = 200L
                }
                "COMPLETE_PURCHASE_VISIBLE" -> {
                    activePhase = VodafoneReserveScript.CHECKOUT_PHASE_CENTER_COMPLETE_PURCHASE
                    onPhaseChange(activePhase)
                    centeredPasses = 0
                    onStatusChange("جاري التمرير إلى زر «إتمام عملية الشراء»…")
                    nextDelayMs = 80L
                }
                "WAITING_CART_BUTTON" -> {
                    onStatusChange("بانتظار زر «المتابعة إلى الدفع» في عربة التسوق…")
                    nextDelayMs = 100L
                }
                "WAITING_COMPLETE_PURCHASE" -> {
                    onStatusChange("جاري النزول إلى زر «إتمام عملية الشراء»…")
                    nextDelayMs = 110L
                }
                "COMPLETE_PURCHASE_CENTERED" -> {
                    centeredPasses += 1
                    if (centeredPasses >= 2) {
                        onPhaseChange(null)
                        onStatusChange("اضغط على زر «إتمام عملية الشراء» لإكمال الحجز")
                        break
                    }
                    onStatusChange("جاري تثبيت زر «إتمام عملية الشراء» في وسط الشاشة…")
                    nextDelayMs = 180L
                }
            }
        }
        delay(nextDelayMs)
    }
    val remainingPhase = getCheckoutPhase()
    if (attempt >= 220 && remainingPhase != null) {
        onPhaseChange(null)
        val timeoutMessage = if (remainingPhase == VodafoneReserveScript.CHECKOUT_PHASE_CART_PROCEED) {
            "اضغط على زر «المتابعة إلى الدفع» أسفل الصفحة للمتابعة"
        } else {
            "انزل لأسفل الصفحة واضغط على زر «إتمام عملية الشراء»"
        }
        onTimeout(timeoutMessage)
    }
}
