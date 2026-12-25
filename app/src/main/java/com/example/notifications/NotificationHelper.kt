package com.example.notifications

import android.Manifest
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.CounterProfile
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.util.CountFormatter
import com.example.util.InternalLaunchGuard.attachInternalToken
import com.example.util.IntervalDurationHelper
import com.example.util.TimeFormatter

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_STATUS_ID = "red_monitor_status"
        private const val CHANNEL_ALERT_PREFIX = "red_counter_alert_"
        private const val CHANNEL_ALARM_PREFIX = "red_counter_alarm_alert_"

        const val STATUS_NOTIFICATION_ID = 1001
        const val STATUS_COUNTER_BASE_ID = 1010
        const val MAX_COUNTER_STATUS_IDS = 2
        private const val ALERT_NOTIFICATION_BASE_ID = 2000

        fun statusNotificationIdFor(counterKey: String): Int = when (counterKey) {
            MonitorTarget.KEY_FLEX -> STATUS_COUNTER_BASE_ID + 1
            else -> STATUS_COUNTER_BASE_ID
        }
    }

    private val manager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun createChannels(alertToneUriString: String = "") {
        createStatusNotificationChannel(context, manager)
        ensureSoundAlertChannel(alertToneUriString)
        ensureAlarmAlertChannel(vibrationEnabled = true)
    }

    private fun resolveToneUri(alertToneUriString: String): Uri =
        resolveAlertToneUri(alertToneUriString)

    private fun ensureSoundAlertChannel(
        alertToneUriString: String,
        vibrationEnabled: Boolean = true,
    ): String = ensureSoundAlertNotificationChannel(
        context = context,
        manager = manager,
        channelPrefix = CHANNEL_ALERT_PREFIX,
        alertToneUriString = alertToneUriString,
        vibrationEnabled = vibrationEnabled,
    )

    private fun ensureAlarmAlertChannel(vibrationEnabled: Boolean = true): String =
        ensureAlarmAlertNotificationChannel(
            context = context,
            manager = manager,
            channelPrefix = CHANNEL_ALARM_PREFIX,
            vibrationEnabled = vibrationEnabled,
        )

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildCounterStatusNotification(
        counter: CounterProfile?,
        globalIntervalSeconds: Int,
        isPausedNoInternet: Boolean = false,
        requestCodeOffset: Int = 0,
    ): Notification {
        val counterKey = counter?.key
        val openRequestCode = if (counterKey != null) {
            stableRequestCode(10, counterKey)
        } else {
            100 + requestCodeOffset
        }
        val checkRequestCode = if (counterKey != null) {
            stableRequestCode(11, counterKey)
        } else {
            11 + requestCodeOffset
        }
        val stopRequestCode = if (counterKey != null) {
            stableRequestCode(12, counterKey)
        } else {
            12 + requestCodeOffset
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            openRequestCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (counterKey != null) {
                    attachInternalToken()
                    putExtra(MainActivity.EXTRA_SELECT_COUNTER_KEY, counterKey)
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val checkNowIntent = PendingIntent.getBroadcast(
            context,
            checkRequestCode,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_CHECK_NOW
                if (counterKey != null) {
                    putExtra(NotificationActionReceiver.EXTRA_COUNTER_KEY, counterKey)
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getBroadcast(
            context,
            stopRequestCode,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_STOP_MONITOR
                if (counterKey != null) {
                    putExtra(NotificationActionReceiver.EXTRA_COUNTER_KEY, counterKey)
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val effectiveInterval = counter?.effectiveIntervalSeconds(globalIntervalSeconds)
            ?: globalIntervalSeconds.coerceAtLeast(1)
        val intervalReadable = TimeFormatter.toArabicDigits(
            IntervalDurationHelper.formatArabic(effectiveInterval)
        )
        val intervalLabel = if (isPausedNoInternet) "متوقف مؤقتاً" else "كل $intervalReadable"

        val countLabel = counter?.stats?.lastKnownCount?.let {
            CountFormatter.formatCount(it)
        } ?: "—"

        val timeText = counter?.stats?.lastCheckTimestampMs?.let {
            TimeFormatter.formatArabicTime12hSec(it)
        } ?: "—"
        val counterTitle = counter?.title ?: context.getString(R.string.app_name)
        val subtitle = if (isPausedNoInternet) {
            "$counterTitle • بانتظار الإنترنت"
        } else {
            "$counterTitle • آخر فحص: $timeText"
        }

        val remoteViews = RemoteViews(context.packageName, R.layout.notification_counter_status).apply {
            setViewVisibility(R.id.notif_status_dot, if (isPausedNoInternet) View.GONE else View.VISIBLE)
            setTextViewText(R.id.notif_count_text, countLabel)
            setTextViewText(R.id.notif_interval_text, intervalLabel)
            setTextViewText(R.id.notif_subtitle_text, subtitle)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_STATUS_ID)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setCustomContentView(remoteViews)
            .setCustomBigContentView(remoteViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setGroup("counter_status_${counterKey ?: "default"}")
            .setSortKey(counterKey ?: "default")
            .setColor(if (isPausedNoInternet) 0xFFFFA000.toInt() else 0xFF00C853.toInt())

        if (!isPausedNoInternet) {
            builder.addAction(0, context.getString(R.string.notif_action_check), checkNowIntent)
        }
        builder.addAction(0, context.getString(R.string.notif_action_stop), stopIntent)
        return builder.build()
    }

    fun updatePerCounterStatusNotifications(
        counters: List<CounterProfile>,
        globalIntervalSeconds: Int,
        isPausedNoInternet: Boolean = false,
    ) {
        if (!hasNotificationPermission()) return
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(STATUS_NOTIFICATION_ID)
        val redCounters = counters.filter { it.key == MonitorTarget.KEY_RED }
        val activeIds = HashSet<Int>(redCounters.size)
        redCounters.forEach { counter ->
            val notifId = statusNotificationIdFor(counter.key)
            activeIds += notifId
            val notif = buildCounterStatusNotification(
                counter = counter,
                globalIntervalSeconds = globalIntervalSeconds,
                isPausedNoInternet = isPausedNoInternet,
            )
            nm.notify(notifId, notif)
        }
        for (index in 0 until MAX_COUNTER_STATUS_IDS) {
            val id = STATUS_COUNTER_BASE_ID + index
            if (id !in activeIds) {
                nm.cancel(id)
            }
        }
    }

    fun cancelCounterStatusNotification(counterKey: String) {
        if (counterKey.isBlank()) return
        NotificationManagerCompat.from(context).cancel(statusNotificationIdFor(counterKey))
    }

    fun cancelServiceStatusNotification() {
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(STATUS_NOTIFICATION_ID)
        for (index in 0 until MAX_COUNTER_STATUS_IDS) {
            nm.cancel(STATUS_COUNTER_BASE_ID + index)
        }
    }

    fun showFlashDropAlert(
        counterKey: String = "default",
        counterTitle: String = "العداد المراقب",
        previousCount: Long,
        newCount: Long,
        vibrationEnabled: Boolean,
        alertToneUriString: String,
        isTest: Boolean = false,
        autoStartVip: Boolean = false,
    ) {
        // Always emit alert sound on the ALARM stream (even under Silent / Vibrate / DND),
        // and directly drive alarm-usage vibration when enabled in Settings.
        // App's own Sleep/Quiet Hours mode already suppresses calls to showFlashDropAlert.
        AlarmAlertSoundPlayer.play(
            context = context,
            alertToneUriString = alertToneUriString,
            vibrationEnabled = vibrationEnabled,
        )

        val resolvedPreset = resolveVipPreset(counterKey)
        val shouldAutoStartVip = !isTest && autoStartVip
        if (!isTest) {
            wakeScreenAndLaunchVipOverLockScreen(
                resolvedPreset = resolvedPreset,
                newCount = newCount,
                autoStartVip = shouldAutoStartVip,
            )
        }

        if (!hasNotificationPermission()) return

        val delta = newCount - previousCount
        val prevFormatted = CountFormatter.formatCount(previousCount)
        val newFormatted = CountFormatter.formatCount(newCount)
        val deltaFormatted = CountFormatter.formatDelta(delta)

        val contentIntent = buildVipOrDashboardPendingIntent(
            requestCode = stableRequestCode(40, counterKey),
            resolvedPreset = resolvedPreset,
            newCount = newCount,
            wakeOverLockScreen = !isTest,
            autoStartVip = shouldAutoStartVip,
        )

        val channelId = ensureAlarmAlertChannel(vibrationEnabled)

        val title = if (isTest) {
            "⚡ اختبار إنذار الزيادة في $counterTitle ($deltaFormatted)"
        } else {
            "⚡ زيادة في $counterTitle ($deltaFormatted)!"
        }
        val shortText = "قفز من $prevFormatted إلى $newFormatted"
        val bigText = "تم رصد زيادة بمقدار $deltaFormatted في $counterTitle (من $prevFormatted إلى $newFormatted). افتح التطبيق لمتابعة الأرقام."

        val notifId = ALERT_NOTIFICATION_BASE_ID + 1000 +
            ((counterKey.hashCode() and 0x3FF)) +
            ((System.currentTimeMillis() % 100).toInt())

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_more)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(0xFFFFA000.toInt())
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .addAction(
                0,
                if (shouldAutoStartVip) "⚡ فرز المميز" else "عرض الأرقام المميزة",
                contentIntent,
            )

        if (!isTest) {
            val fullScreenIntent = buildVipOrDashboardPendingIntent(
                requestCode = stableRequestCode(41, counterKey),
                resolvedPreset = resolvedPreset,
                newCount = newCount,
                wakeOverLockScreen = true,
                autoStartVip = shouldAutoStartVip,
            )
            builder.setFullScreenIntent(fullScreenIntent, true)
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (vibrationEnabled) {
                builder.setVibrate(longArrayOf(0, 400, 120, 400, 120, 500))
            }
            builder.setSound(null)
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    private fun wakeScreenAndLaunchVipOverLockScreen(
        resolvedPreset: MonitorPreset,
        newCount: Long,
        autoStartVip: Boolean,
    ) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val screenOff = pm?.isInteractive == false
        val deviceLocked = km?.isKeyguardLocked == true

        if (screenOff) {
            runCatching {
                @Suppress("DEPRECATION")
                val flags = PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE
                pm.newWakeLock(flags, "RedCounter::SurgeScreenWake").apply {
                    setReferenceCounted(false)
                    acquire(5_000L)
                }
            }
        }

        if (screenOff || deviceLocked || !com.example.RedCounterApp.isAppInForegroundFlow.value) {
            runCatching {
                val launchIntent = buildVipLaunchIntent(
                    resolvedPreset = resolvedPreset,
                    newCount = newCount,
                    wakeOverLockScreen = true,
                    autoStartVip = autoStartVip,
                )
                context.startActivity(launchIntent)
            }
        }
    }

    private fun resolveVipPreset(counterKey: String): MonitorPreset = when (counterKey) {
        MonitorTarget.KEY_FLEX -> MonitorPreset.VODAFONE_FLEX
        else -> MonitorPreset.VODAFONE_RED
    }

    private fun buildVipLaunchIntent(
        resolvedPreset: MonitorPreset,
        newCount: Long,
        wakeOverLockScreen: Boolean = false,
        autoStartVip: Boolean = false,
    ): Intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        attachInternalToken()
        putExtra(MainActivity.EXTRA_OPEN_VIP_PRESET, resolvedPreset.name)
        putExtra(MainActivity.EXTRA_AUTO_START_VIP, autoStartVip)
        putExtra(MainActivity.EXTRA_VIP_TARGET_COUNT, newCount)
        if (wakeOverLockScreen) {
            putExtra(MainActivity.EXTRA_WAKE_OVER_LOCK_SCREEN, true)
        }
    }

    private fun buildVipOrDashboardPendingIntent(
        requestCode: Int,
        resolvedPreset: MonitorPreset,
        newCount: Long,
        wakeOverLockScreen: Boolean = false,
        autoStartVip: Boolean = false,
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        buildVipLaunchIntent(
            resolvedPreset = resolvedPreset,
            newCount = newCount,
            wakeOverLockScreen = wakeOverLockScreen,
            autoStartVip = autoStartVip,
        ),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun showMorningSummaryNotification(
        title: String,
        shortSummary: String,
        detailedSummary: String,
        vibrationEnabled: Boolean,
        alertToneUriString: String,
    ) {
        if (!hasNotificationPermission()) return

        val openAppIntent = PendingIntent.getActivity(
            context,
            80,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = ensureSoundAlertChannel(alertToneUriString, vibrationEnabled)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(shortSummary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailedSummary))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setColor(0xFFE60000.toInt())
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (vibrationEnabled) {
                builder.setVibrate(longArrayOf(0, 250, 150, 300))
            }
            builder.setSound(resolveToneUri(alertToneUriString))
        }

        NotificationManagerCompat.from(context).notify(3800, builder.build())
    }

    private fun stableRequestCode(namespace: Int, key: String): Int =
        ((namespace and 0xFFF) shl 20) or (key.hashCode() and 0xFFFFF)
}
