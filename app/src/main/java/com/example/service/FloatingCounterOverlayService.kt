package com.example.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.RedCounterApp
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import com.example.util.CountFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class FloatingCounterOverlayService : Service() {

    companion object {
        private const val OVERLAY_NOTIFICATION_ID = 1002
        private const val PREFS_OVERLAY_POS = "floating_overlay_pos"
        private const val KEY_POS_IS_RIGHT = "is_right"
        private const val KEY_POS_Y_FRACTION = "y_fraction"
        private const val EDGE_MARGIN_DP = 8
        private const val SNAP_DURATION_MS = 220L

        fun canDrawOverlays(context: Context): Boolean =
            Settings.canDrawOverlays(context)

        fun startIfPermitted(context: Context) {
            if (!canDrawOverlays(context)) return
            val intent = Intent(context, FloatingCounterOverlayService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, FloatingCounterOverlayService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeLongPressRunnable: Runnable? = null
    private var snapAnimator: ValueAnimator? = null
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var statusDotView: View? = null
    private var countView: TextView? = null
    private var closeBtnView: TextView? = null
    private var bubbleDrawable: GradientDrawable? = null
    private var lastAppliedScalePercent: Int = -1
    private var lastAppliedOpacityPercent: Int = -1
    private var lastFormattedCount: String = "—"

    private fun ensureForegroundOverlayNotification() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val app = application as? RedCounterApp
        app?.container?.notificationHelper?.createChannels()
        val notif = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_STATUS_ID)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("العداد العائم نشط على الشاشة")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                OVERLAY_NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(OVERLAY_NOTIFICATION_ID, notif)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureForegroundOverlayNotification()
        if (!canDrawOverlays(this)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        attachBubbleView()
        observeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForegroundOverlayNotification()
        if (!canDrawOverlays(this)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (rootView == null) {
            attachBubbleView()
            observeState()
        }
        return START_STICKY
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubbleView() {
        val densityBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(22).toFloat()
            setColor(Color.parseColor("#EE14161D"))
            setStroke(dp(1), Color.parseColor("#AAE60000"))
        }
        bubbleDrawable = densityBg

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = densityBg
            setPadding(dp(12), dp(6), dp(6), dp(6))
            elevation = dp(8).toFloat()
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val dotBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#8A909E"))
        }
        val dot = View(this).apply {
            background = dotBg
        }
        container.addView(
            dot,
            LinearLayout.LayoutParams(dp(9), dp(9)).apply {
                marginEnd = dp(8)
            },
        )
        statusDotView = dot

        val valueTv = TextView(this).apply {
            text = "—"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            maxLines = 1
        }
        container.addView(
            valueTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dp(10)
            },
        )
        countView = valueTv

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#FF8A80"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2A2024"))
            }
            contentDescription = "إغلاق العداد العائم"
            setOnClickListener { dismissOverlayFromBubble() }
        }
        container.addView(closeBtn, LinearLayout.LayoutParams(dp(48), dp(48)))
        closeBtnView = closeBtn

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val posPrefs = getSharedPreferences(PREFS_OVERLAY_POS, Context.MODE_PRIVATE)
        val savedIsRight = posPrefs.getBoolean(KEY_POS_IS_RIGHT, false)
        val savedYFraction = posPrefs.getFloat(KEY_POS_Y_FRACTION, -1f)
        val dmInit = resources.displayMetrics
        val marginPx = dp(EDGE_MARGIN_DP)
        val estWidth = dp(120)
        val estHeight = dp(56)
        val initMaxX = (dmInit.widthPixels - estWidth - marginPx).coerceAtLeast(marginPx)
        val initMaxY = (dmInit.heightPixels - estHeight).coerceAtLeast(0)
        val initX = if (savedIsRight) initMaxX else marginPx
        val initY = if (savedYFraction in 0f..1f) {
            (savedYFraction * initMaxY).roundToInt().coerceIn(0, initMaxY)
        } else {
            dp(120).coerceIn(0, initMaxY)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initX
            y = initY
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong()
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        var longPressTriggered = false
        val longPressRunnable = Runnable {
            if (!moved) {
                longPressTriggered = true
                container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                openMainApp()
            }
        }
        activeLongPressRunnable = longPressRunnable

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    snapAnimator = null
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    longPressTriggered = false
                    mainHandler.removeCallbacks(longPressRunnable)
                    mainHandler.postDelayed(longPressRunnable, longPressTimeoutMs)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        moved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (!longPressTriggered) {
                        val dm = resources.displayMetrics
                        val maxX = (dm.widthPixels - container.width.coerceAtLeast(dp(64))).coerceAtLeast(0)
                        val maxY = (dm.heightPixels - container.height.coerceAtLeast(dp(48))).coerceAtLeast(0)
                        params.x = (initialX + dx).coerceIn(0, maxX)
                        params.y = (initialY + dy).coerceIn(0, maxY)
                        runCatching { windowManager?.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (moved) {
                        snapToNearestEdgeAndSave(container, params)
                    } else if (!longPressTriggered) {
                        triggerQuickCheck()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (moved) {
                        snapToNearestEdgeAndSave(container, params)
                    }
                    true
                }
                else -> false
            }
        }

        rootView = container
        layoutParams = params
        runCatching { windowManager?.addView(container, params) }
            .onSuccess {
                container.post {
                    val view = rootView ?: return@post
                    val lp = layoutParams ?: return@post
                    val dm = resources.displayMetrics
                    val margin = dp(EDGE_MARGIN_DP)
                    val maxX = (dm.widthPixels - view.width.coerceAtLeast(dp(64)) - margin).coerceAtLeast(margin)
                    val maxY = (dm.heightPixels - view.height.coerceAtLeast(dp(48))).coerceAtLeast(0)
                    lp.x = if (savedIsRight) maxX else margin
                    lp.y = if (savedYFraction in 0f..1f) {
                        (savedYFraction * maxY).roundToInt().coerceIn(0, maxY)
                    } else {
                        lp.y.coerceIn(0, maxY)
                    }
                    runCatching { windowManager?.updateViewLayout(view, lp) }
                }
            }
            .onFailure { stopSelf() }
    }

    private fun snapToNearestEdgeAndSave(
        container: View,
        params: WindowManager.LayoutParams,
    ) {
        val dm = resources.displayMetrics
        val bubbleWidth = container.width.coerceAtLeast(dp(64))
        val bubbleHeight = container.height.coerceAtLeast(dp(48))
        val margin = dp(EDGE_MARGIN_DP)
        val minX = margin
        val maxX = (dm.widthPixels - bubbleWidth - margin).coerceAtLeast(minX)
        val maxY = (dm.heightPixels - bubbleHeight).coerceAtLeast(0)
        val isRight = (params.x + bubbleWidth / 2) >= (dm.widthPixels / 2)
        val targetX = if (isRight) maxX else minX
        val clampedY = params.y.coerceIn(0, maxY)
        params.y = clampedY
        val yFraction = if (maxY > 0) (clampedY.toFloat() / maxY.toFloat()).coerceIn(0f, 1f) else 0f

        getSharedPreferences(PREFS_OVERLAY_POS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_POS_IS_RIGHT, isRight)
            .putFloat(KEY_POS_Y_FRACTION, yFraction)
            .apply()

        snapAnimator?.cancel()
        val startX = params.x
        if (startX == targetX) {
            runCatching { windowManager?.updateViewLayout(container, params) }
            return
        }
        snapAnimator = ValueAnimator.ofInt(startX, targetX).apply {
            duration = SNAP_DURATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val v = rootView ?: return@addUpdateListener
                val lp = layoutParams ?: return@addUpdateListener
                lp.x = anim.animatedValue as Int
                runCatching { windowManager?.updateViewLayout(v, lp) }
            }
            start()
        }
    }

    private fun observeState() {
        val app = application as? RedCounterApp ?: return
        val repo = app.container.repository
        scope.launch {
            combine(
                repo.preferencesFlow,
                repo.runtimeState,
                repo.countersFlow,
            ) { prefs, runtime, counters ->
                Triple(prefs, runtime, counters)
            }.collect { (prefs, runtime, counters) ->
                if (!prefs.floatingOverlayEnabled) {
                    stopSelf()
                    return@collect
                }
                val redCounter = counters.firstOrNull { it.key == MonitorTarget.KEY_RED }
                val resolvedCount = redCounter?.stats?.lastKnownCount
                    ?: if (prefs.activeCounterKey == MonitorTarget.KEY_RED) prefs.lastKnownCount else null
                val isRunning = redCounter?.isMonitoringEnabled
                    ?: (prefs.activeCounterKey == MonitorTarget.KEY_RED && prefs.isMonitoringEnabled)
                val isCheckingNow = runtime.isCounterChecking(MonitorTarget.KEY_RED)

                val overlayCfg = prefs.floatingOverlayConfig.normalized()
                val countFormatted = resolvedCount?.let { CountFormatter.formatCount(it) } ?: "—"
                val styleChanged = overlayCfg.scalePercent != lastAppliedScalePercent ||
                    overlayCfg.opacityPercent != lastAppliedOpacityPercent
                if (styleChanged) {
                    applyOverlayAppearance(
                        scalePercent = overlayCfg.scalePercent,
                        opacityPercent = overlayCfg.opacityPercent,
                        countFormatted = countFormatted,
                    )
                } else if (countFormatted != lastFormattedCount) {
                    lastFormattedCount = countFormatted
                    val scale = overlayCfg.scalePercent / 100f
                    countView?.let { cv ->
                        cv.text = countFormatted
                        cv.setTextSize(
                            TypedValue.COMPLEX_UNIT_SP,
                            baseCountSp(countFormatted) * scale,
                        )
                    }
                }

                val dotDrawable = statusDotView?.background as? GradientDrawable
                dotDrawable?.setColor(
                    when {
                        isCheckingNow -> Color.parseColor("#FFB300")
                        isRunning -> Color.parseColor("#00E676")
                        else -> Color.parseColor("#8A909E")
                    }
                )
            }
        }
    }

    private fun baseCountSp(countFormatted: String): Float = when {
        countFormatted.length >= 13 -> 13f
        countFormatted.length >= 10 -> 15f
        else -> 18f
    }

    private fun dpF(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    ).roundToInt()

    private fun applyOverlayAppearance(
        scalePercent: Int,
        opacityPercent: Int,
        countFormatted: String,
    ) {
        lastAppliedScalePercent = scalePercent
        lastAppliedOpacityPercent = opacityPercent
        lastFormattedCount = countFormatted
        val scale = scalePercent / 100f
        val container = rootView ?: return

        container.alpha = (opacityPercent / 100f).coerceIn(0.4f, 1f)
        container.setPadding(
            dpF(12f * scale),
            dpF(6f * scale),
            dpF(6f * scale),
            dpF(6f * scale),
        )
        bubbleDrawable?.apply {
            cornerRadius = dpF(22f * scale).toFloat()
            setStroke(dpF((1f * scale).coerceAtLeast(1f)), Color.parseColor("#AAE60000"))
        }

        statusDotView?.layoutParams = (statusDotView?.layoutParams as? LinearLayout.LayoutParams
            ?: LinearLayout.LayoutParams(dpF(9f * scale), dpF(9f * scale))).apply {
            val dotPx = dpF((9f * scale).coerceAtLeast(6f))
            width = dotPx
            height = dotPx
            marginEnd = dpF(8f * scale)
        }

        countView?.let { cv ->
            cv.text = countFormatted
            cv.setTextSize(TypedValue.COMPLEX_UNIT_SP, baseCountSp(countFormatted) * scale)
            cv.layoutParams = (cv.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )).apply {
                marginEnd = dpF(10f * scale)
            }
        }

        closeBtnView?.let { btn ->
            val btnSizePx = dpF((48f * scale).coerceIn(40f, 64f))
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

    private fun openMainApp() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { startActivity(openIntent) }
    }

    private fun triggerQuickCheck() {
        val app = application as? RedCounterApp ?: return
        val repo = app.container.repository
        scope.launch {
            val prefs = repo.preferencesFlow.first()
            if (repo.runtimeState.value.isServiceRunning) {
                RedMonitorService.triggerImmediateCheck(
                    applicationContext,
                    prefs.showPersistentNotification,
                    counterKey = MonitorTarget.KEY_RED,
                )
            } else {
                repo.performCounterCheck(targetCounterKey = MonitorTarget.KEY_RED)
            }
        }
    }

    private fun dismissOverlayFromBubble() {
        val app = application as? RedCounterApp
        scope.launch {
            app?.container?.repository?.setFloatingOverlayEnabled(false)
            stopSelf()
        }
    }

    override fun onDestroy() {
        snapAnimator?.cancel()
        snapAnimator = null
        activeLongPressRunnable?.let { mainHandler.removeCallbacks(it) }
        activeLongPressRunnable = null
        scope.cancel()
        rootView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
