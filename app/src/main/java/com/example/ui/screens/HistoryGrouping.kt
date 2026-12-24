package com.example.ui.screens

import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.isZeroBaselineAnchor
import com.example.model.ChangeDirection
import com.example.model.MonitorTarget
import com.example.util.TimeFormatter
import java.util.Calendar
import java.util.Locale

enum class HistoryDayPeriod(val key: String, val label: String) {
    EVENING("evening", "المساء (6م – 12ص)"),
    AFTERNOON("afternoon", "الظهيرة والعصر (12م – 6م)"),
    MORNING("morning", "الصباح (6ص – 12م)"),
    NIGHT("night", "بعد منتصف الليل (12ص – 6ص)");

    companion object {
        fun fromHourOfDay(hour24: Int): HistoryDayPeriod = when (hour24) {
            in 18..23 -> EVENING
            in 12..17 -> AFTERNOON
            in 6..11 -> MORNING
            else -> NIGHT
        }
    }
}

data class HistoryPeriodBucket(
    val key: String,
    val period: HistoryDayPeriod,
    val snapshots: List<MonitorSnapshotEntity>,
    val largeIncreaseCount: Int = 0,
) {
    val hasLargeIncrease: Boolean
        get() = largeIncreaseCount > 0
}

data class HistoryDayGroup(
    val dateKey: String,
    val title: String,
    val totalCount: Int,
    val periods: List<HistoryPeriodBucket>,
    val largeIncreaseCount: Int = 0,
) {
    val hasLargeIncrease: Boolean
        get() = largeIncreaseCount > 0
}

fun formatHistoryDateKey(timestampMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    val day = cal.get(Calendar.DAY_OF_MONTH)
    return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
}

/**
 * Groups counter snapshots into newest-first day sections, and within each day into
 * newest-first time-of-day collapsible buckets matching the VIP registry hierarchy.
 */
fun groupSnapshotsByDayAndPeriod(
    snapshots: List<MonitorSnapshotEntity>,
    nowMs: Long = System.currentTimeMillis(),
    minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    excludedSurgeTimestampsMs: Set<Long> = emptySet(),
): List<HistoryDayGroup> {
    if (snapshots.isEmpty()) return emptyList()

    val sorted = snapshots.sortedWith(
        compareByDescending<MonitorSnapshotEntity> { it.timestampMs }
            .thenByDescending { it.id },
    )

    val cal = Calendar.getInstance()
    val dayMap = LinkedHashMap<String, MutableList<MonitorSnapshotEntity>>()
    for (snap in sorted) {
        val dateKey = formatHistoryDateKey(snap.timestampMs)
        dayMap.getOrPut(dateKey) { ArrayList() }.add(snap)
    }

    return dayMap.entries.map { (dateKey, daySnapshots) ->
        val title = TimeFormatter.formatArabicDayLabelOrMonth(daySnapshots.first().timestampMs, nowMs)
        val periodMap = LinkedHashMap<HistoryDayPeriod, MutableList<MonitorSnapshotEntity>>()
        for (snap in daySnapshots) {
            cal.timeInMillis = snap.timestampMs
            val period = HistoryDayPeriod.fromHourOfDay(cal.get(Calendar.HOUR_OF_DAY))
            periodMap.getOrPut(period) { ArrayList() }.add(snap)
        }
        val periodBuckets = HistoryDayPeriod.entries.mapNotNull { period ->
            val items = periodMap[period] ?: return@mapNotNull null
            val surgeCount = items.count { snap ->
                !snap.isZeroBaselineAnchor() &&
                    snap.direction == ChangeDirection.INCREASED &&
                    snap.delta >= minAlertDelta &&
                    snap.timestampMs !in excludedSurgeTimestampsMs
            }
            HistoryPeriodBucket(
                key = "${dateKey}_${period.key}",
                period = period,
                snapshots = items,
                largeIncreaseCount = surgeCount,
            )
        }
        HistoryDayGroup(
            dateKey = dateKey,
            title = title,
            totalCount = daySnapshots.size,
            periods = periodBuckets,
            largeIncreaseCount = periodBuckets.sumOf { it.largeIncreaseCount },
        )
    }
}
