package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.example.model.MonitorTarget

internal object RedMonitorServiceControls {
    private const val WATCHDOG_REQUEST_CODE = 404
    const val EXTRA_USE_FOREGROUND = "extra_use_foreground"
    const val CYCLE_LOCK_TIMEOUT_MS = 2_040_000L

    fun hasActiveNetwork(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        return hasTransport && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun start(
        context: Context,
        showPersistentNotification: Boolean,
        counterKey: String?,
    ): Boolean {
        val useForeground = showPersistentNotification && counterKey != MonitorTarget.KEY_FLEX
        val intent = Intent(context, RedMonitorService::class.java).apply {
            action = RedMonitorService.ACTION_START
            putExtra(EXTRA_USE_FOREGROUND, useForeground)
            if (!counterKey.isNullOrBlank()) {
                putExtra(RedMonitorService.EXTRA_COUNTER_KEY, counterKey)
            }
        }
        return dispatchServiceIntent(context, intent, useForeground)
    }

    fun syncNotificationMode(
        context: Context,
        showPersistentNotification: Boolean,
    ): Boolean {
        val intent = Intent(context, RedMonitorService::class.java).apply {
            action = RedMonitorService.ACTION_SYNC_NOTIFICATION
            putExtra(EXTRA_USE_FOREGROUND, showPersistentNotification)
        }
        return dispatchServiceIntent(context, intent, showPersistentNotification)
    }

    fun stopCounter(
        context: Context,
        counterKey: String,
        showPersistentNotification: Boolean,
    ): Boolean {
        val intent = Intent(context, RedMonitorService::class.java).apply {
            action = RedMonitorService.ACTION_STOP_COUNTER
            putExtra(RedMonitorService.EXTRA_COUNTER_KEY, counterKey)
            putExtra(EXTRA_USE_FOREGROUND, showPersistentNotification)
        }
        return runCatching {
            context.startService(intent)
            true
        }.getOrDefault(false)
    }

    fun triggerImmediateCheck(
        context: Context,
        showPersistentNotification: Boolean,
        counterKey: String?,
    ): Boolean {
        val useForeground = showPersistentNotification && counterKey != MonitorTarget.KEY_FLEX
        val intent = Intent(context, RedMonitorService::class.java).apply {
            action = RedMonitorService.ACTION_CHECK_NOW
            putExtra(EXTRA_USE_FOREGROUND, useForeground)
            if (!counterKey.isNullOrBlank()) {
                putExtra(RedMonitorService.EXTRA_COUNTER_KEY, counterKey)
            }
        }
        return dispatchServiceIntent(context, intent, useForeground)
    }

    private fun dispatchServiceIntent(
        context: Context,
        intent: Intent,
        useForeground: Boolean,
    ): Boolean = runCatching {
        if (useForeground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        true
    }.getOrDefault(false)

    fun scheduleWatchdog(context: Context, delayMs: Long) {
        runCatching {
            val appContext = context.applicationContext
            val restartIntent = Intent(appContext, ServiceWatchdogReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                WATCHDOG_REQUEST_CODE,
                restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val alarmManager =
                appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val triggerAt = SystemClock.elapsedRealtime() + delayMs.coerceAtLeast(1_500L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            } else {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent)
            }
        }
    }

    fun cancelWatchdog(context: Context) {
        runCatching {
            val appContext = context.applicationContext
            val restartIntent = Intent(appContext, ServiceWatchdogReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                WATCHDOG_REQUEST_CODE,
                restartIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
            val alarmManager =
                appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}

internal class RedMonitorWakeLocks(private val context: Context) {
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    fun acquire(timeoutMs: Long = RedMonitorServiceControls.CYCLE_LOCK_TIMEOUT_MS) {
        runCatching {
            if (wakeLock == null) {
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "RedCounter::MonitorWakeLock",
                ).apply { setReferenceCounted(false) }
            }
            wakeLock?.acquire(timeoutMs)
        }
        runCatching {
            if (wifiLock == null) {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "RedCounter::MonitorWifiLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    fun release() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
    }
}
