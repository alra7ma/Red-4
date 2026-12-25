package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.local.MonitorSnapshotDao
import com.example.data.local.SettingsDataStore
import com.example.data.local.isZeroBaselineAnchor
import com.example.model.ChangeDirection
import com.example.model.CounterProfile
import com.example.model.MonitorPreferences
import com.example.model.MonitorTarget
import com.example.model.QuietAlertEvent
import com.example.notifications.NotificationHelper
import com.example.util.AlertToneStorageHelper
import com.example.util.QuietHoursHelper
import com.example.util.RedAutoMonitorSchedule
import com.example.util.RedAutoMonitorScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun resolveRedAutoSchedule(
    snapshotDao: MonitorSnapshotDao,
    counter: CounterProfile,
    nowMs: Long,
): RedAutoMonitorSchedule? {
    if (counter.key != MonitorTarget.KEY_RED || !counter.config.autoSmartMonitoringEnabled) {
        return null
    }
    val snapshots = snapshotDao.getAllByCounterKeyAscOnce(counter.key)
    return RedAutoMonitorScheduler.resolveSchedule(
        nowMs = nowMs,
        snapshots = snapshots,
        fallbackLastSurgeMs = counter.stats.lastSuddenIncreaseTimestampMs,
    )
}

internal suspend fun computeCounterCheckDelayMs(
    snapshotDao: MonitorSnapshotDao,
    counter: CounterProfile,
    globalIntervalSeconds: Int,
    nowMs: Long,
): Long {
    val smartSchedule = resolveRedAutoSchedule(snapshotDao, counter, nowMs)
    return if (smartSchedule != null) {
        RedAutoMonitorScheduler.computeDelayMs(
            nowMs = nowMs,
            lastCheckTimestampMs = counter.stats.lastCheckTimestampMs,
            schedule = smartSchedule,
        )
    } else {
        val intervalMs = counter.effectiveIntervalSeconds(globalIntervalSeconds) * 1000L
        val lastCheck = counter.stats.lastCheckTimestampMs
        if (lastCheck == null) {
            1_000L
        } else {
            val elapsed = (nowMs - lastCheck).coerceAtLeast(0L)
            (intervalMs - elapsed).coerceIn(1_000L, intervalMs)
        }
    }
}

internal suspend fun persistAlertToneFile(
    context: Context,
    uri: String,
    title: String,
    slotKey: String? = null,
): Pair<String, String> {
    val trimmedUri = uri.trim()
    val resolvedTitle = title.trim().ifEmpty { "النغمة الافتراضية" }
    val resolvedUri = if (trimmedUri.isBlank()) {
        withContext(Dispatchers.IO) {
            if (slotKey != null) {
                AlertToneStorageHelper.clearStoredToneFile(context, slotKey = slotKey)
            } else {
                AlertToneStorageHelper.clearStoredToneFile(context)
            }
        }
        ""
    } else if (AlertToneStorageHelper.isStoredInternalToneUri(context, trimmedUri)) {
        trimmedUri
    } else {
        withContext(Dispatchers.IO) {
            runCatching { Uri.parse(trimmedUri) }.getOrNull()?.let { parsed ->
                if (slotKey != null) {
                    AlertToneStorageHelper.copyToneToInternalStorage(
                        context = context,
                        sourceUri = parsed,
                        displayName = resolvedTitle,
                        slotKey = slotKey,
                    )
                } else {
                    AlertToneStorageHelper.copyToneToInternalStorage(
                        context = context,
                        sourceUri = parsed,
                        displayName = resolvedTitle,
                    )
                }
            } ?: trimmedUri
        }
    }
    return resolvedUri to resolvedTitle
}

internal suspend fun hasPrecedingZeroReadingForCounter(
    snapshotDao: MonitorSnapshotDao,
    target: CounterProfile,
): Boolean {
    val latestStats = target.stats
    if (MonitorChainAnalytics.isZeroReadingFailure(latestStats.lastErrorMessage)) return true
    if (latestStats.lastKnownCount != null && latestStats.lastKnownCount < MonitorTarget.MIN_VALID_COUNT) return true
    val recentDesc = snapshotDao.getAllByCounterKeyOnce(target.key)
    for (snap in recentDesc) {
        if (snap.isZeroBaselineAnchor()) continue
        if (snap.direction == ChangeDirection.ERROR ||
            snap.currentCount == null ||
            snap.currentCount < MonitorTarget.MIN_VALID_COUNT
        ) {
            if (MonitorChainAnalytics.isZeroReadingSnapshot(snap)) return true
        } else {
            return false
        }
    }
    return false
}

internal suspend fun dispatchAlertForCounterIfNeeded(
    settingsStore: SettingsDataStore,
    notificationHelper: NotificationHelper,
    target: CounterProfile,
    prefs: MonitorPreferences,
    previousCount: Long?,
    newCount: Long,
    delta: Long,
    direction: ChangeDirection,
    timestampMs: Long,
    previousReadingWasZero: Boolean = false,
) {
    if (previousCount == null || previousCount < MonitorTarget.MIN_VALID_COUNT) return
    val isSuddenIncrease = MonitorChainAnalytics.shouldTriggerFlashDrop(
        prefs = prefs,
        previousCount = previousCount,
        direction = direction,
        delta = delta,
        previousReadingWasZero = previousReadingWasZero,
        minAlertDelta = target.effectiveMinAlertDelta,
    )
    if (!isSuddenIncrease) return

    val cooldownAllowed = MonitorChainAnalytics.isAlertAllowedByCooldown(
        lastAlertTimestampMs = target.stats.lastAlertTimestampMs,
        nowMs = timestampMs,
        cooldownSeconds = target.effectiveCooldownSeconds,
    )
    if (!cooldownAllowed) return

    val inQuietHours = prefs.quietHoursEnabled &&
        QuietHoursHelper.isWithinQuietHours(
            nowMs = timestampMs,
            startMinutes = prefs.quietStartMinutes,
            endMinutes = prefs.quietEndMinutes,
        )

    if (inQuietHours) {
        settingsStore.appendQuietAlertEvent(
            QuietAlertEvent(
                counterKey = target.key,
                counterTitle = target.title,
                previousCount = previousCount,
                newCount = newCount,
                delta = delta,
                direction = direction,
                timestampMs = timestampMs,
            )
        )
        settingsStore.recordLastAlertTimestampMs(target.key, timestampMs)
        return
    }

    val effectiveToneUri = target.config.effectiveAlertToneUri(prefs.alertToneUri)
    notificationHelper.showFlashDropAlert(
        counterKey = target.key,
        counterTitle = target.title,
        previousCount = previousCount,
        newCount = newCount,
        vibrationEnabled = prefs.vibrationEnabled,
        alertToneUriString = effectiveToneUri,
        autoStartVip = prefs.autoVipSnapshotOnDropEnabled,
    )
    settingsStore.recordLastAlertTimestampMs(target.key, timestampMs)
}

internal fun resolvePrefsWithActiveCounter(
    base: MonitorPreferences,
    profiles: List<CounterProfile>,
): Pair<MonitorPreferences, List<CounterProfile>> {
    val active = profiles.firstOrNull { it.key == base.activeCounterKey }
        ?: profiles.firstOrNull { it.preset == base.monitorPreset }
        ?: profiles.first()
    val stats = active.stats
    val resolvedPrefs = base.copy(
        monitorPreset = active.preset,
        activeCounterKey = active.key,
        activeCounterName = active.title,
        isMonitoringEnabled = active.isMonitoringEnabled,
        anyMonitoringEnabled = profiles.any { it.isMonitoringEnabled },
        lastKnownCount = stats.lastKnownCount,
        previousCount = stats.previousCount,
        lastDelta = stats.lastDelta,
        lastDirection = stats.lastDirection,
        lastRawText = stats.lastRawText,
        lastExtractionSource = stats.lastExtractionSource,
        lastCheckTimestampMs = stats.lastCheckTimestampMs,
        lastChangedTimestampMs = stats.lastChangedTimestampMs,
        lastSuddenIncreaseTimestampMs = stats.lastSuddenIncreaseTimestampMs,
        lastErrorMessage = stats.lastErrorMessage,
        totalChecksCount = stats.totalChecksCount,
        increaseAlertsCount = stats.increaseAlertsCount,
        decreaseEventsCount = stats.decreaseEventsCount,
        minObservedCount = stats.minObservedCount,
        maxObservedCount = stats.maxObservedCount,
    )
    return resolvedPrefs to profiles
}

internal suspend fun resolveTargetsToCheck(
    snapshotDao: MonitorSnapshotDao,
    allCounters: List<CounterProfile>,
    activeCounter: CounterProfile,
    prefs: MonitorPreferences,
    forceSingleActiveOnly: Boolean,
    respectPerCounterIntervals: Boolean,
    targetCounterKey: String?,
): List<CounterProfile> = when {
    !targetCounterKey.isNullOrBlank() -> {
        listOfNotNull(allCounters.firstOrNull { it.key == targetCounterKey } ?: activeCounter)
    }
    forceSingleActiveOnly || !respectPerCounterIntervals -> listOf(activeCounter)
    else -> {
        val nowMs = System.currentTimeMillis()
        allCounters.filter { it.isMonitoringEnabled }.filter { counter ->
            val smartSchedule = resolveRedAutoSchedule(snapshotDao, counter, nowMs)
            val intervalMs = smartSchedule?.intervalMs
                ?: (counter.effectiveIntervalSeconds(prefs.intervalSeconds) * 1000L)
            val lastCheck = counter.stats.lastCheckTimestampMs
            lastCheck == null || (nowMs - lastCheck) >= (intervalMs - 500L)
        }
    }
}
