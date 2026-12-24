package com.example.ui.components

import com.example.data.local.MonitorSnapshotEntity
import com.example.model.ChangeDirection
import com.example.model.MonitorTarget
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

enum class HeatmapPeriodFilter(val label: String, val days: Long?) {
    DAYS_15("15 يوم", 15L),
    DAYS_30("30 يوم", 30L),
    DAYS_60("60 يوم", 60L),
    DAYS_90("90 يوم", 90L),
    DAYS_120("120 يوم", 120L),
    ALL("الكل", null),
}

enum class HeatmapColorMetric(val label: String) {
    TOTAL_ADDED("إجمالي الأرقام"),
    JUMP_COUNT("عدد المرات"),
}

data class WeekdayDropBucket(
    val dayOfWeek: DayOfWeek,
    val label: String,
    val jumpCount: Int,
    val totalDelta: Long,
)

data class HourDropBucket(
    val hour: Int,
    val jumpCount: Int,
    val totalDelta: Long,
    val events: List<MonitorSnapshotEntity> = emptyList(),
) {
    val label12h: String
        get() = formatHour12h(hour)

    val nextHourLabel12h: String
        get() = formatHour12h((hour + 1) % 24)

    val label24h: String
        get() = String.format(Locale.US, "%02d", hour)

    companion object {
        fun formatHour12h(h: Int): String = when {
            h == 0 -> "12ص"
            h < 12 -> "${h}ص"
            h == 12 -> "12م"
            else -> "${h - 12}م"
        }
    }
}

data class DropHeatmapSummary(
    val buckets: List<HourDropBucket>,
    val peakHourBucket: HourDropBucket?,
    val maxTotalDelta: Long,
    val totalJumps: Int,
    val totalAdded: Long,
    val maxJumpCount: Int = 0,
    val weekdayBuckets: List<WeekdayDropBucket> = emptyList(),
)

object DropHeatmapCalculator {
    const val MIN_SUDDEN_INCREASE_DELTA = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong()

    private val ARABIC_WEEK_ORDER = listOf(
        DayOfWeek.SATURDAY to "السبت",
        DayOfWeek.SUNDAY to "الأحد",
        DayOfWeek.MONDAY to "الإثنين",
        DayOfWeek.TUESDAY to "الثلاثاء",
        DayOfWeek.WEDNESDAY to "الأربعاء",
        DayOfWeek.THURSDAY to "الخميس",
        DayOfWeek.FRIDAY to "الجمعة",
    )

    fun compute(
        snapshots: List<MonitorSnapshotEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        minDelta: Long = MIN_SUDDEN_INCREASE_DELTA,
    ): DropHeatmapSummary {
        val counts = IntArray(24)
        val deltas = LongArray(24)
        val hourEvents = Array(24) { mutableListOf<MonitorSnapshotEntity>() }
        val dayCounts = IntArray(7)
        val dayDeltas = LongArray(7)
        var totalJumps = 0
        var totalAdded = 0L
        val postZeroTimestamps = com.example.data.MonitorChainAnalytics.findPostZeroReadingTimestamps(snapshots)

        snapshots.forEach { snap ->
            if (snap.timestampMs !in postZeroTimestamps &&
                snap.direction == ChangeDirection.INCREASED &&
                snap.delta >= minDelta &&
                (snap.currentCount ?: 0L) >= MonitorTarget.MIN_VALID_COUNT &&
                snap.previousCount != null &&
                snap.previousCount >= MonitorTarget.MIN_VALID_COUNT
            ) {
                val zdt = Instant.ofEpochMilli(snap.timestampMs).atZone(zoneId)
                val hour = zdt.hour.coerceIn(0, 23)
                counts[hour] += 1
                deltas[hour] += snap.delta
                hourEvents[hour].add(snap)
                val weekIdx = ARABIC_WEEK_ORDER.indexOfFirst { it.first == zdt.dayOfWeek }
                if (weekIdx in 0..6) {
                    dayCounts[weekIdx] += 1
                    dayDeltas[weekIdx] += snap.delta
                }
                totalJumps += 1
                totalAdded += snap.delta
            }
        }

        val buckets = (0..23).map { hour ->
            HourDropBucket(
                hour = hour,
                jumpCount = counts[hour],
                totalDelta = deltas[hour],
                events = hourEvents[hour].sortedByDescending { it.timestampMs },
            )
        }

        val weekdayBuckets = ARABIC_WEEK_ORDER.mapIndexed { idx, (dow, label) ->
            WeekdayDropBucket(
                dayOfWeek = dow,
                label = label,
                jumpCount = dayCounts[idx],
                totalDelta = dayDeltas[idx],
            )
        }

        val peak = buckets
            .filter { it.jumpCount > 0 }
            .maxWithOrNull(compareBy<HourDropBucket> { it.totalDelta }.thenBy { it.jumpCount })

        val maxDelta = buckets.maxOfOrNull { it.totalDelta } ?: 0L
        val maxJumps = buckets.maxOfOrNull { it.jumpCount } ?: 0

        return DropHeatmapSummary(
            buckets = buckets,
            peakHourBucket = peak,
            maxTotalDelta = maxDelta,
            totalJumps = totalJumps,
            totalAdded = totalAdded,
            maxJumpCount = maxJumps,
            weekdayBuckets = weekdayBuckets,
        )
    }
}
