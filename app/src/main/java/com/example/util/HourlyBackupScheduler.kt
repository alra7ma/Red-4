package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.service.HourlyBackupReceiver
import java.util.Calendar

object HourlyBackupScheduler {

    private const val HOURLY_BACKUP_REQUEST_CODE = 801

    /**
     * Computes the next exact top-of-the-hour timestamp (minute = 0, second = 0, ms = 0)
     * strictly after [nowMs].
     */
    fun computeNextTopOfHourMs(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.HOUR_OF_DAY, 1)
        }
        return cal.timeInMillis
    }

    fun syncHourlyBackupAlarm(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, HourlyBackupReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            HOURLY_BACKUP_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = computeNextTopOfHourMs(nowMs)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }
    }
}
