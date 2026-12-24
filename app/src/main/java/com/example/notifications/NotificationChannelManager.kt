package com.example.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import com.example.R

internal fun resolveAlertToneUri(alertToneUriString: String): Uri {
    val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    if (alertToneUriString.isBlank()) return defaultUri
    val parsed = runCatching { Uri.parse(alertToneUriString) }.getOrNull() ?: return defaultUri
    return if (parsed.scheme.equals("file", ignoreCase = true)) {
        // Private app files cannot be read by system_server for NotificationChannel.setSound.
        // Sudden-increase alerts play the exact private file directly via AlarmAlertSoundPlayer.
        defaultUri
    } else {
        parsed
    }
}

internal fun createStatusNotificationChannel(
    context: Context,
    manager: NotificationManager,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val statusChannel = NotificationChannel(
        NotificationHelper.CHANNEL_STATUS_ID,
        context.getString(R.string.notif_channel_status_name),
        NotificationManager.IMPORTANCE_LOW,
    ).apply {
        description = context.getString(R.string.notif_channel_status_desc)
        setShowBadge(false)
    }
    manager.createNotificationChannels(listOf(statusChannel))
}

internal fun ensureSoundAlertNotificationChannel(
    context: Context,
    manager: NotificationManager,
    channelPrefix: String,
    alertToneUriString: String,
    vibrationEnabled: Boolean = true,
): String {
    val toneKey = alertToneUriString.ifBlank { "default" }.hashCode().toUInt().toString(16)
    val vibKey = if (vibrationEnabled) "v1" else "v0"
    val channelId = "${channelPrefix}${toneKey}_$vibKey"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val activeChannelIds = runCatching {
            manager.activeNotifications.mapNotNull { it.notification.channelId }.toSet()
        }.getOrDefault(emptySet())
        manager.notificationChannels
            .filter {
                it.id.startsWith(channelPrefix) &&
                    it.id != channelId &&
                    it.id !in activeChannelIds
            }
            .forEach { old -> manager.deleteNotificationChannel(old.id) }

        val alarmSound = resolveAlertToneUri(alertToneUriString)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val alertChannel = NotificationChannel(
            channelId,
            context.getString(R.string.notif_channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_alert_desc)
            enableLights(true)
            lightColor = 0xFFE60000.toInt()
            enableVibration(vibrationEnabled)
            if (vibrationEnabled) {
                vibrationPattern = longArrayOf(0, 350, 150, 450, 150, 450)
            }
            setSound(alarmSound, audioAttrs)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(alertChannel)
    }
    return channelId
}

internal fun ensureAlarmAlertNotificationChannel(
    context: Context,
    manager: NotificationManager,
    channelPrefix: String,
    vibrationEnabled: Boolean = true,
): String {
    val vibKey = if (vibrationEnabled) "v1" else "v0"
    val channelId = "$channelPrefix$vibKey"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val activeChannelIds = runCatching {
            manager.activeNotifications.mapNotNull { it.notification.channelId }.toSet()
        }.getOrDefault(emptySet())
        manager.notificationChannels
            .filter {
                it.id.startsWith(channelPrefix) &&
                    it.id != channelId &&
                    it.id !in activeChannelIds
            }
            .forEach { old -> manager.deleteNotificationChannel(old.id) }

        val alarmChannel = NotificationChannel(
            channelId,
            context.getString(R.string.notif_channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_alert_desc)
            enableLights(true)
            lightColor = 0xFFE60000.toInt()
            enableVibration(vibrationEnabled)
            if (vibrationEnabled) {
                vibrationPattern = longArrayOf(0, 350, 150, 450, 150, 450)
            }
            // Sound is played directly via AlarmAlertSoundPlayer on USAGE_ALARM so it plays
            // even during Silent, Vibrate, and DND modes without double playback.
            setSound(null, null)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(alarmChannel)
    }
    return channelId
}
