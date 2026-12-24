package com.example.service

import android.app.Notification
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build
import com.example.model.CounterProfile
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper

internal fun Service.startForegroundDataSyncCompat(notifId: Int, notification: Notification) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(
            notifId,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
    } else {
        startForeground(notifId, notification)
    }
}

internal fun Service.ensureRedForegroundPlaceholder(
    notificationHelper: NotificationHelper,
    isPausedNoInternet: Boolean,
): Int {
    val targetId = NotificationHelper.statusNotificationIdFor(MonitorTarget.KEY_RED)
    val notification = notificationHelper.buildCounterStatusNotification(
        counter = null,
        globalIntervalSeconds = 60,
        isPausedNoInternet = isPausedNoInternet,
    )
    startForegroundDataSyncCompat(targetId, notification)
    return targetId
}

internal fun Service.syncRedNotificationsAndForeground(
    notificationHelper: NotificationHelper,
    keepRunning: Boolean,
    showPersistent: Boolean,
    counters: List<CounterProfile>,
    globalIntervalSeconds: Int,
    pausedNoInternet: Boolean,
): Int {
    val monitored = counters.filter { it.isMonitoringEnabled }
    if (monitored.isEmpty()) {
        stopForeground(Service.STOP_FOREGROUND_REMOVE)
        notificationHelper.cancelServiceStatusNotification()
        return 0
    }
    val redMonitored = monitored.filter { it.key == MonitorTarget.KEY_RED }
    return if (showPersistent && keepRunning && redMonitored.isNotEmpty()) {
        val preferredFg = redMonitored.first()
        val fgId = NotificationHelper.statusNotificationIdFor(MonitorTarget.KEY_RED)
        val fgNotif = notificationHelper.buildCounterStatusNotification(
            counter = preferredFg,
            globalIntervalSeconds = globalIntervalSeconds,
            isPausedNoInternet = pausedNoInternet,
        )
        startForegroundDataSyncCompat(fgId, fgNotif)
        notificationHelper.updatePerCounterStatusNotifications(
            counters = redMonitored,
            globalIntervalSeconds = globalIntervalSeconds,
            isPausedNoInternet = pausedNoInternet,
        )
        fgId
    } else {
        stopForeground(Service.STOP_FOREGROUND_REMOVE)
        notificationHelper.cancelServiceStatusNotification()
        0
    }
}
