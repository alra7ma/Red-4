package com.example.ui.components

import com.example.R
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.isDeletedArchive
import com.example.data.local.isZeroBaselineAnchor
import com.example.model.ChangeDirection
import com.example.model.MonitorTarget
import com.example.util.CountFormatter

enum class ChartTimeWindow(val label: String) {
    ALL("الكل"),
    ALL_INCLUDING_DELETED("الكل مع المحذوفة"),
    LAST_24H("آخر 24 ساعة"),
    CUSTOM("مخصص"),
    SINCE_LAST_SURGE("آخر زيادة"),
}

internal val PRIMARY_CHART_WINDOWS = listOf(
    ChartTimeWindow.ALL,
    ChartTimeWindow.LAST_24H,
    ChartTimeWindow.SINCE_LAST_SURGE,
)

enum class CustomChartFilterUnit(
    val labelRes: Int,
    val maxValue: Int,
    val presets: List<Int>,
) {
    DAYS(
        labelRes = R.string.chart_custom_unit_days,
        maxValue = 365,
        presets = listOf(1, 2, 3, 5, 7, 10, 15, 20),
    ),
    LARGE_INCREASES(
        labelRes = R.string.chart_custom_unit_large_increases,
        maxValue = 100,
        presets = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10),
    ),
    READINGS(
        labelRes = R.string.chart_custom_unit_readings,
        maxValue = 10_000,
        presets = listOf(5, 10, 20, 50, 100, 150, 250, 500, 750, 1000),
    ),
}

data class CustomChartFilter(
    val unit: CustomChartFilterUnit = CustomChartFilterUnit.LARGE_INCREASES,
    val value: Int = 1,
) {
    fun clamped(): CustomChartFilter = copy(value = value.coerceIn(1, unit.maxValue))

    fun formatValueUnit(): String {
        val safeVal = value.coerceIn(1, unit.maxValue)
        val numStr = CountFormatter.formatCount(safeVal.toLong())
        return when (unit) {
            CustomChartFilterUnit.DAYS -> when (safeVal) {
                1 -> "يوم واحد"
                2 -> "يومان"
                in 3..10 -> "$numStr أيام"
                else -> "$numStr يوماً"
            }
            CustomChartFilterUnit.LARGE_INCREASES -> when (safeVal) {
                1 -> "زيادة واحدة"
                2 -> "زيادتان"
                in 3..10 -> "$numStr زيادات"
                else -> "$numStr زيادة"
            }
            CustomChartFilterUnit.READINGS -> when (safeVal) {
                1 -> "قراءة واحدة"
                2 -> "قراءتان"
                in 3..10 -> "$numStr قراءات"
                else -> "$numStr قراءة"
            }
        }
    }
}

internal data class ChartPoint(
    val timestampMs: Long,
    val count: Long,
    val delta: Long,
    val direction: ChangeDirection,
    val isLiveTail: Boolean = false,
    val isPostZero: Boolean = false,
    val isDeleted: Boolean = false,
    val snapshotId: Long? = null,
)

fun computeTelemetryChartPointsCount(
    points: List<MonitorSnapshotEntity>,
    lastKnownCount: Long? = null,
    lastCheckTimestampMs: Long? = null,
    window: ChartTimeWindow = ChartTimeWindow.ALL,
    customFilter: CustomChartFilter = CustomChartFilter(),
    nowMs: Long = System.currentTimeMillis(),
    minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    excludedSurgeTimestampsMs: Set<Long> = emptySet(),
): Int {
    val validSnapshots = points
        .filter { (it.currentCount ?: 0L) >= MonitorTarget.MIN_VALID_COUNT }
        .sortedBy { it.timestampMs }
    return buildTelemetryChartPoints(
        validSnapshots = validSnapshots,
        lastKnownCount = lastKnownCount,
        lastCheckTimestampMs = lastCheckTimestampMs,
        window = window,
        customFilter = customFilter,
        nowMs = nowMs,
        minAlertDelta = minAlertDelta,
        excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
    ).size
}

internal fun buildTelemetryChartPoints(
    validSnapshots: List<MonitorSnapshotEntity>,
    lastKnownCount: Long?,
    lastCheckTimestampMs: Long?,
    window: ChartTimeWindow,
    customFilter: CustomChartFilter,
    nowMs: Long = System.currentTimeMillis(),
    minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    excludedSurgeTimestampsMs: Set<Long> = emptySet(),
): List<ChartPoint> {
    val validKnownCount = lastKnownCount?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
    val rawWindowed = filterSnapshotsByWindow(
        sorted = validSnapshots,
        window = window,
        customFilter = customFilter,
        nowMs = nowMs,
        minAlertDelta = minAlertDelta,
        excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
    )
    val lastSnapshot = rawWindowed.lastOrNull()
    val hasLiveTail = lastSnapshot != null &&
        validKnownCount != null &&
        lastCheckTimestampMs != null &&
        lastCheckTimestampMs > lastSnapshot.timestampMs + 2_000L

    val safeCustomValue = customFilter.value.coerceIn(1, customFilter.unit.maxValue)
    val effectiveSnapshots = if (
        window == ChartTimeWindow.CUSTOM &&
        customFilter.unit == CustomChartFilterUnit.READINGS &&
        hasLiveTail &&
        safeCustomValue >= 2 &&
        rawWindowed.size >= safeCustomValue
    ) {
        rawWindowed.drop(1)
    } else {
        rawWindowed
    }

    val base = effectiveSnapshots.mapNotNull {
        val count = it.currentCount?.takeIf { c -> c >= MonitorTarget.MIN_VALID_COUNT } ?: return@mapNotNull null
        val deleted = it.isDeletedArchive()
        ChartPoint(
            timestampMs = it.timestampMs,
            count = count,
            delta = it.delta,
            direction = it.direction,
            isPostZero = it.timestampMs in excludedSurgeTimestampsMs,
            isDeleted = deleted,
            snapshotId = it.id.takeIf { id -> id > 0L && !it.isZeroBaselineAnchor() && !deleted },
        )
    }
    val baseLast = base.lastOrNull()
    return if (
        baseLast != null &&
        validKnownCount != null &&
        lastCheckTimestampMs != null &&
        lastCheckTimestampMs > baseLast.timestampMs + 2_000L
    ) {
        base + ChartPoint(
            timestampMs = lastCheckTimestampMs,
            count = validKnownCount,
            delta = validKnownCount - baseLast.count,
            direction = when {
                validKnownCount > baseLast.count -> ChangeDirection.INCREASED
                validKnownCount < baseLast.count -> ChangeDirection.DECREASED
                else -> ChangeDirection.UNCHANGED
            },
            isLiveTail = true,
        )
    } else {
        base
    }
}

internal fun findSuddenSurgeIndices(
    sorted: List<MonitorSnapshotEntity>,
    minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    excludedSurgeTimestampsMs: Set<Long> = emptySet(),
): List<Int> {
    val safeThreshold = minAlertDelta.coerceAtLeast(1L)
    return sorted.indices.filter { idx ->
        val snap = sorted[idx]
        !snap.isZeroBaselineAnchor() &&
            snap.timestampMs !in excludedSurgeTimestampsMs &&
            (snap.currentCount ?: 0L) >= MonitorTarget.MIN_VALID_COUNT &&
            snap.direction == ChangeDirection.INCREASED &&
            snap.previousCount != null &&
            snap.previousCount >= MonitorTarget.MIN_VALID_COUNT &&
            snap.delta >= safeThreshold
    }
}

internal fun findLastSuddenSurgeIndex(
    sorted: List<MonitorSnapshotEntity>,
    minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    excludedSurgeTimestampsMs: Set<Long> = emptySet(),
): Int = findSuddenSurgeIndices(
    sorted = sorted,
    minAlertDelta = minAlertDelta,
    excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
).lastOrNull() ?: -1

private fun filterSnapshotsByWindow(
    sorted: List<MonitorSnapshotEntity>,
    window: ChartTimeWindow,
    customFilter: CustomChartFilter = CustomChartFilter(),
    nowMs: Long = System.currentTimeMillis(),
    minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    excludedSurgeTimestampsMs: Set<Long> = emptySet(),
): List<MonitorSnapshotEntity> {
    if (sorted.isEmpty()) return emptyList()
    return when (window) {
        ChartTimeWindow.ALL, ChartTimeWindow.ALL_INCLUDING_DELETED -> sorted
        ChartTimeWindow.LAST_24H -> filterSinceWithAnchor(sorted, nowMs - 24L * 3600_000L)
        ChartTimeWindow.SINCE_LAST_SURGE -> {
            val lastSurgeIdx = findLastSuddenSurgeIndex(
                sorted = sorted,
                minAlertDelta = minAlertDelta,
                excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
            )
            if (lastSurgeIdx == -1) {
                sorted
            } else {
                sorted.subList(lastSurgeIdx, sorted.size)
            }
        }
        ChartTimeWindow.CUSTOM -> {
            val safeVal = customFilter.value.coerceIn(1, customFilter.unit.maxValue)
            when (customFilter.unit) {
                CustomChartFilterUnit.DAYS ->
                    filterSinceWithAnchor(sorted, nowMs - safeVal.toLong() * 24L * 3600_000L)
                CustomChartFilterUnit.LARGE_INCREASES -> {
                    val surgeIndices = findSuddenSurgeIndices(
                        sorted = sorted,
                        minAlertDelta = minAlertDelta,
                        excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
                    )
                    if (surgeIndices.size < safeVal) {
                        sorted
                    } else {
                        val targetIdx = surgeIndices[surgeIndices.size - safeVal]
                        sorted.subList(targetIdx, sorted.size)
                    }
                }
                CustomChartFilterUnit.READINGS ->
                    sorted.takeLast(safeVal)
            }
        }
    }
}

private fun filterSinceWithAnchor(
    sorted: List<MonitorSnapshotEntity>,
    cutoffMs: Long,
): List<MonitorSnapshotEntity> {
    val firstInsideIdx = sorted.indexOfFirst { it.timestampMs >= cutoffMs }
    if (firstInsideIdx == -1) {
        return emptyList()
    }
    val startIdx = (firstInsideIdx - 1).coerceAtLeast(0)
    return sorted.subList(startIdx, sorted.size)
}
