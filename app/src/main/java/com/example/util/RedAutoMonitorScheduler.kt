package com.example.util

import com.example.data.MonitorChainAnalytics
import com.example.data.local.MonitorSnapshotEntity
import com.example.model.ChangeDirection
import com.example.model.MonitorTarget
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

data class RedAutoMonitorSchedule(
    val intervalSeconds: Int,
    val isPeak: Boolean,
    val phaseNumber: Int,
    val phaseLabel: String,
    val nextBoundaryDelayMs: Long?,
) {
    val intervalMs: Long
        get() = intervalSeconds.coerceAtLeast(1) * 1000L
}

object RedAutoMonitorScheduler {
    const val PHASE_1_END_MS = 15L * 60L * 1000L
    const val PHASE_2_END_MS = 22L * 60L * 60L * 1000L
    const val PHASE_3_END_MS = 46L * 60L * 60L * 1000L

    const val INTERVAL_PHASE_1_SEC = 30
    const val INTERVAL_PHASE_2_OFF_PEAK_SEC = 3600
    const val INTERVAL_PHASE_2_PEAK_SEC = 1800
    const val INTERVAL_PHASE_3_OFF_PEAK_SEC = 900
    const val INTERVAL_PHASE_3_PEAK_SEC = 180
    const val INTERVAL_PHASE_4_OFF_PEAK_SEC = 600
    const val INTERVAL_PHASE_4_PEAK_SEC = 120

    data class SurgeHistorySummary(
        val surgeHours: BooleanArray,
        val lastSurgeTimestampMs: Long?,
    )

    fun summarizeSurges(
        snapshots: List<MonitorSnapshotEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        minDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    ): SurgeHistorySummary {
        val surgeHours = BooleanArray(24)
        var lastSurgeMs: Long? = null
        val postZeroTimestamps = MonitorChainAnalytics.findPostZeroReadingTimestamps(snapshots)

        for (snap in snapshots) {
            if (snap.timestampMs !in postZeroTimestamps &&
                snap.direction == ChangeDirection.INCREASED &&
                snap.delta >= minDelta &&
                (snap.currentCount ?: 0L) >= MonitorTarget.MIN_VALID_COUNT &&
                snap.previousCount != null &&
                snap.previousCount >= MonitorTarget.MIN_VALID_COUNT
            ) {
                val hour = Instant.ofEpochMilli(snap.timestampMs)
                    .atZone(zoneId)
                    .hour
                    .coerceIn(0, 23)
                surgeHours[hour] = true
                if (lastSurgeMs == null || snap.timestampMs > lastSurgeMs) {
                    lastSurgeMs = snap.timestampMs
                }
            }
        }
        return SurgeHistorySummary(
            surgeHours = surgeHours,
            lastSurgeTimestampMs = lastSurgeMs,
        )
    }

    /**
     * A time of day is considered "peak" if it falls within [h:00 - 30m, h:59:59 + 30m)
     * for any hour `h` that has at least one qualifying large increase.
     * Connected surge hours naturally merge into one continuous peak block.
     */
    fun isInPeakWindow(
        nowMs: Long,
        surgeHours: BooleanArray,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        if (surgeHours.size < 24) return false
        val zdt = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val hour = zdt.hour.coerceIn(0, 23)
        val minute = zdt.minute.coerceIn(0, 59)
        if (surgeHours[hour]) return true
        if (minute >= 30 && surgeHours[(hour + 1) % 24]) return true
        if (minute < 30 && surgeHours[(hour + 23) % 24]) return true
        return false
    }

    /**
     * Computes milliseconds from `nowMs` until the next peak window starts,
     * or null if currently in peak or no surge hours exist.
     */
    fun delayUntilNextPeakStartMs(
        nowMs: Long,
        surgeHours: BooleanArray,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        if (surgeHours.size < 24 || surgeHours.none { it }) return null
        if (isInPeakWindow(nowMs, surgeHours, zoneId)) return null

        val nowZdt: ZonedDateTime = Instant.ofEpochMilli(nowMs).atZone(zoneId)
        var bestDelay: Long? = null
        for (h in 0..23) {
            if (!surgeHours[h]) continue
            // Skip continuation hours whose preceding hour is also a surge hour
            val prevHour = (h + 23) % 24
            if (surgeHours[prevHour]) continue

            var candidate = nowZdt
                .withHour(prevHour)
                .withMinute(30)
                .withSecond(0)
                .withNano(0)
            var candidateMs = candidate.toInstant().toEpochMilli()
            if (candidateMs <= nowMs) {
                candidate = candidate.plusDays(1)
                candidateMs = candidate.toInstant().toEpochMilli()
            }
            val delay = candidateMs - nowMs
            if (delay > 0L && (bestDelay == null || delay < bestDelay)) {
                bestDelay = delay
            }
        }
        return bestDelay
    }

    fun resolveSchedule(
        nowMs: Long,
        snapshots: List<MonitorSnapshotEntity>,
        fallbackLastSurgeMs: Long? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): RedAutoMonitorSchedule {
        val summary = summarizeSurges(snapshots, zoneId)
        val lastSurgeMs = summary.lastSurgeTimestampMs ?: fallbackLastSurgeMs
        return resolveScheduleFromSummary(
            nowMs = nowMs,
            lastSurgeMs = lastSurgeMs,
            surgeHours = summary.surgeHours,
            zoneId = zoneId,
        )
    }

    fun resolveScheduleFromSummary(
        nowMs: Long,
        lastSurgeMs: Long?,
        surgeHours: BooleanArray,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): RedAutoMonitorSchedule {
        val isPeak = isInPeakWindow(nowMs, surgeHours, zoneId)
        val peakDelayMs = if (!isPeak) delayUntilNextPeakStartMs(nowMs, surgeHours, zoneId) else null

        if (lastSurgeMs == null) {
            val interval = if (isPeak) INTERVAL_PHASE_4_PEAK_SEC else INTERVAL_PHASE_4_OFF_PEAK_SEC
            return RedAutoMonitorSchedule(
                intervalSeconds = interval,
                isPeak = isPeak,
                phaseNumber = 4,
                phaseLabel = if (isPeak) "ذروة" else "انتظار",
                nextBoundaryDelayMs = peakDelayMs,
            )
        }

        val elapsedMs = (nowMs - lastSurgeMs).coerceAtLeast(0L)
        return when {
            elapsedMs < PHASE_1_END_MS -> {
                RedAutoMonitorSchedule(
                    intervalSeconds = INTERVAL_PHASE_1_SEC,
                    isPeak = isPeak,
                    phaseNumber = 1,
                    phaseLabel = "فحص مكثّف",
                    nextBoundaryDelayMs = (PHASE_1_END_MS - elapsedMs).coerceAtLeast(1_000L),
                )
            }
            elapsedMs < PHASE_2_END_MS -> {
                val interval = if (isPeak) INTERVAL_PHASE_2_PEAK_SEC else INTERVAL_PHASE_2_OFF_PEAK_SEC
                val phaseDelay = (PHASE_2_END_MS - elapsedMs).coerceAtLeast(1_000L)
                val nextBoundary = if (peakDelayMs != null) minOf(phaseDelay, peakDelayMs) else phaseDelay
                RedAutoMonitorSchedule(
                    intervalSeconds = interval,
                    isPeak = isPeak,
                    phaseNumber = 2,
                    phaseLabel = if (isPeak) "ذروة" else "عادي",
                    nextBoundaryDelayMs = nextBoundary,
                )
            }
            elapsedMs < PHASE_3_END_MS -> {
                val interval = if (isPeak) INTERVAL_PHASE_3_PEAK_SEC else INTERVAL_PHASE_3_OFF_PEAK_SEC
                val phaseDelay = (PHASE_3_END_MS - elapsedMs).coerceAtLeast(1_000L)
                val nextBoundary = if (peakDelayMs != null) minOf(phaseDelay, peakDelayMs) else phaseDelay
                RedAutoMonitorSchedule(
                    intervalSeconds = interval,
                    isPeak = isPeak,
                    phaseNumber = 3,
                    phaseLabel = if (isPeak) "ذروة" else "عادي",
                    nextBoundaryDelayMs = nextBoundary,
                )
            }
            else -> {
                val interval = if (isPeak) INTERVAL_PHASE_4_PEAK_SEC else INTERVAL_PHASE_4_OFF_PEAK_SEC
                RedAutoMonitorSchedule(
                    intervalSeconds = interval,
                    isPeak = isPeak,
                    phaseNumber = 4,
                    phaseLabel = if (isPeak) "ذروة" else "ترقّب",
                    nextBoundaryDelayMs = peakDelayMs,
                )
            }
        }
    }

    fun computeDelayMs(
        nowMs: Long,
        lastCheckTimestampMs: Long?,
        schedule: RedAutoMonitorSchedule,
    ): Long {
        if (lastCheckTimestampMs == null) return 1_000L
        val elapsedSinceCheck = (nowMs - lastCheckTimestampMs).coerceAtLeast(0L)
        val rawDelay = (schedule.intervalMs - elapsedSinceCheck).coerceIn(1_000L, schedule.intervalMs)
        val boundary = schedule.nextBoundaryDelayMs
        return if (boundary != null && boundary in 1_000L until rawDelay) {
            boundary
        } else {
            rawDelay
        }
    }
}
