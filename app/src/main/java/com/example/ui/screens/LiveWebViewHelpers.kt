package com.example.ui.screens

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.webkit.WebView
import android.widget.FrameLayout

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
        return 180L
    }
    return 550L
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

internal fun dispatchRealWebViewTap(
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
        }, 20L)
    }
}

/** Counts valid non-drag single-finger taps while waiting at the "لنفسي" step without blocking touches. */
internal class MyselfStepTapTracker(
    private val touchSlopPx: Float = 24f,
    private val maxTapDurationMs: Long = 600L,
    val requiredTaps: Int = REQUIRED_TAPS,
) {
    private var downX = 0f
    private var downY = 0f
    private var downTimeMs = 0L
    private var trackingTap = false
    var tapCount: Int = 0
        private set

    fun reset() {
        trackingTap = false
        tapCount = 0
    }

    /** Returns true when this event completes the required number of screen taps. */
    fun onTouchEvent(actionMasked: Int, x: Float, y: Float, eventTimeMs: Long): Boolean {
        when (actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                downTimeMs = eventTimeMs
                trackingTap = true
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                trackingTap = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (trackingTap) {
                    val dx = x - downX
                    val dy = y - downY
                    if (dx * dx + dy * dy > touchSlopPx * touchSlopPx) {
                        trackingTap = false
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (trackingTap) {
                    trackingTap = false
                    val dx = x - downX
                    val dy = y - downY
                    val elapsed = eventTimeMs - downTimeMs
                    if (dx * dx + dy * dy <= touchSlopPx * touchSlopPx && elapsed in 0L..maxTapDurationMs) {
                        tapCount += 1
                        return tapCount >= requiredTaps
                    }
                }
            }
        }
        return false
    }

    companion object {
        const val REQUIRED_TAPS = 2
    }
}

/** FrameLayout wrapper that observes user taps passively while always forwarding events untouched to WebView. */
internal class TapObservingFrameLayout(context: Context) : FrameLayout(context) {
    var onUserTouchEvent: ((MotionEvent) -> Unit)? = null

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        onUserTouchEvent?.invoke(ev)
        return super.dispatchTouchEvent(ev)
    }
}
