package com.example.service

import android.app.Notification
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.notifications.NotificationHelper
import kotlin.math.roundToInt

internal fun Context.overlayDp(value: Int): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP,
    value.toFloat(),
    resources.displayMetrics,
).toInt()

internal fun Context.overlayDpF(value: Float): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP,
    value,
    resources.displayMetrics,
).roundToInt()

internal fun buildOverlayForegroundNotification(context: Context): Notification =
    NotificationCompat.Builder(context, NotificationHelper.CHANNEL_STATUS_ID)
        .setSmallIcon(android.R.drawable.ic_popup_sync)
        .setContentTitle(context.getString(R.string.app_name))
        .setContentText("العداد العائم نشط على الشاشة")
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .build()

internal fun saveOverlayEdgePosition(
    context: Context,
    prefsName: String,
    isRightKey: String,
    yFractionKey: String,
    isRight: Boolean,
    yFraction: Float,
) {
    context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(isRightKey, isRight)
        .putFloat(yFractionKey, yFraction)
        .apply()
}

internal fun baseOverlayCountSp(countFormatted: String): Float = when {
    countFormatted.length >= 13 -> 13f
    countFormatted.length >= 10 -> 15f
    else -> 18f
}

internal fun applyFloatingOverlayAppearance(
    context: Context,
    container: LinearLayout,
    bubbleDrawable: GradientDrawable?,
    statusDotView: View?,
    countView: TextView?,
    closeBtnView: TextView?,
    layoutParams: WindowManager.LayoutParams?,
    windowManager: WindowManager?,
    scalePercent: Int,
    opacityPercent: Int,
    countFormatted: String,
) {
    val scale = scalePercent / 100f
    container.alpha = (opacityPercent / 100f).coerceIn(0.4f, 1f)
    container.setPadding(
        context.overlayDpF(12f * scale),
        context.overlayDpF(6f * scale),
        context.overlayDpF(6f * scale),
        context.overlayDpF(6f * scale),
    )
    bubbleDrawable?.apply {
        cornerRadius = context.overlayDpF(22f * scale).toFloat()
        setStroke(context.overlayDpF((1f * scale).coerceAtLeast(1f)), Color.parseColor("#AAE60000"))
    }

    statusDotView?.layoutParams = (statusDotView?.layoutParams as? LinearLayout.LayoutParams
        ?: LinearLayout.LayoutParams(context.overlayDpF(9f * scale), context.overlayDpF(9f * scale))).apply {
        val dotPx = context.overlayDpF((9f * scale).coerceAtLeast(6f))
        width = dotPx
        height = dotPx
        marginEnd = context.overlayDpF(8f * scale)
    }

    countView?.let { cv ->
        cv.text = countFormatted
        cv.setTextSize(TypedValue.COMPLEX_UNIT_SP, baseOverlayCountSp(countFormatted) * scale)
        cv.layoutParams = (cv.layoutParams as? LinearLayout.LayoutParams
            ?: LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )).apply {
            marginEnd = context.overlayDpF(10f * scale)
        }
    }

    closeBtnView?.let { btn ->
        val btnSizePx = context.overlayDpF((48f * scale).coerceIn(40f, 64f))
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, (14f * scale).coerceIn(11f, 18f))
        btn.layoutParams = (btn.layoutParams as? LinearLayout.LayoutParams
            ?: LinearLayout.LayoutParams(btnSizePx, btnSizePx)).apply {
            width = btnSizePx
            height = btnSizePx
        }
    }

    layoutParams?.let { params ->
        runCatching { windowManager?.updateViewLayout(container, params) }
    }
}
