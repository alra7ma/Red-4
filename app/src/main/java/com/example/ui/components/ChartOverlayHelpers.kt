package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ChangeDirection
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.CountFormatter
import com.example.util.TimeFormatter
import java.time.Instant
import java.time.ZoneId
import java.util.Calendar
import java.util.TimeZone

const val WEEK_DIVIDER_MIN_SPAN_MS = 7L * 24L * 3600_000L
const val MAX_PEAK_SHADING_SPAN_MS = 96L * 3600_000L

enum class ChartDividerMode {
    OFF,
    DAYS,
    WEEKS;

    fun next(visibleSpanMs: Long): ChartDividerMode = when {
        visibleSpanMs >= WEEK_DIVIDER_MIN_SPAN_MS -> when (this) {
            OFF -> DAYS
            DAYS -> WEEKS
            WEEKS -> OFF
        }
        else -> when (this) {
            OFF -> DAYS
            DAYS, WEEKS -> OFF
        }
    }

    fun effectiveFor(visibleSpanMs: Long): ChartDividerMode =
        if (this == WEEKS && visibleSpanMs < WEEK_DIVIDER_MIN_SPAN_MS) DAYS else this
}

/**
 * Returns every local Saturday 00:00:00.000 timestamp (boundary between Friday and Saturday)
 * strictly within [startMs, endMs].
 */
fun computeWeekBoundaryTimestampsInRange(
    startMs: Long,
    endMs: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
): List<Long> {
    if (endMs <= startMs) return emptyList()
    val cal = Calendar.getInstance(timeZone)
    cal.timeInMillis = startMs
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    if (cal.timeInMillis < startMs) {
        cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY) {
        cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    val boundaries = mutableListOf<Long>()
    while (cal.timeInMillis <= endMs && boundaries.size <= 260) {
        boundaries += cal.timeInMillis
        cal.add(Calendar.DAY_OF_MONTH, 7)
    }
    return boundaries
}

/**
 * Computes merged peak-hour intervals [bandStartMs, bandEndMs] intersecting [startMs, endMs],
 * matching [com.example.util.RedAutoMonitorScheduler.isInPeakWindow]: [h:00 - 30m, h:59:59 + 30m).
 */
fun computePeakIntervalsInRange(
    startMs: Long,
    endMs: Long,
    surgeHours: BooleanArray,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<Pair<Long, Long>> {
    if (endMs <= startMs || surgeHours.size < 24 || surgeHours.none { it }) return emptyList()
    if (endMs - startMs > MAX_PEAK_SHADING_SPAN_MS) return emptyList()

    val startDate = Instant.ofEpochMilli(startMs).atZone(zoneId).toLocalDate().minusDays(1)
    val endDate = Instant.ofEpochMilli(endMs).atZone(zoneId).toLocalDate().plusDays(1)
    val raw = ArrayList<Pair<Long, Long>>()
    var date = startDate
    while (!date.isAfter(endDate)) {
        val dayStart = date.atStartOfDay(zoneId)
        for (h in 0..23) {
            if (!surgeHours[h]) continue
            val bandStart = dayStart.plusMinutes(h * 60L - 30L).toInstant().toEpochMilli()
            val bandEnd = dayStart.plusMinutes(h * 60L + 90L).toInstant().toEpochMilli()
            val clippedStart = bandStart.coerceAtLeast(startMs)
            val clippedEnd = bandEnd.coerceAtMost(endMs)
            if (clippedEnd > clippedStart) {
                raw += clippedStart to clippedEnd
            }
        }
        date = date.plusDays(1)
    }
    if (raw.isEmpty()) return emptyList()
    raw.sortBy { it.first }
    val merged = ArrayList<Pair<Long, Long>>(raw.size)
    var curStart = raw[0].first
    var curEnd = raw[0].second
    for (i in 1 until raw.size) {
        val (s, e) = raw[i]
        if (s <= curEnd) {
            if (e > curEnd) curEnd = e
        } else {
            merged += curStart to curEnd
            curStart = s
            curEnd = e
        }
    }
    merged += curStart to curEnd
    return merged
}

@Composable
internal fun ChartSelectedPointBar(
    point: ChartPoint,
    accentColor: Color,
    minAlertDelta: Long,
    onDeleteSnapshot: ((snapshotId: Long) -> Unit)?,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showConfirmDelete by remember(point.snapshotId, point.timestampMs) { mutableStateOf(false) }
    val deletableId = point.snapshotId
    val canDelete = deletableId != null && onDeleteSnapshot != null

    val isSuddenSurge = !point.isPostZero && point.delta >= minAlertDelta
    val deltaColor = when {
        isSuddenSurge -> accentColor
        point.direction == ChangeDirection.INCREASED -> SignalEmerald
        point.direction == ChangeDirection.DECREASED -> SignalAmber
        else -> GeminiSapphire
    }
    val deltaText = if (point.delta != 0L) CountFormatter.formatDelta(point.delta) else "±0"
    val timeLabel = remember(point.timestampMs) {
        "${TimeFormatter.formatShortDate(point.timestampMs)} • ${TimeFormatter.formatArabicTime12hSec(point.timestampMs)}"
    }

    if (showConfirmDelete && deletableId != null && onDeleteSnapshot != null) {
        val summaryLabel = "${CountFormatter.formatCount(point.count)} ($deltaText)"
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            title = { Text(stringResource(R.string.snapshot_delete_confirm_title)) },
            text = { Text(stringResource(R.string.snapshot_delete_confirm_body, summaryLabel, timeLabel)) },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDelete = false
                        onDeleteSnapshot(deletableId)
                        onClearSelection()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("chart_confirm_delete_reading_button"),
                ) {
                    Text(stringResource(R.string.btn_delete_forever))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) {
                    Text(stringResource(R.string.chart_custom_cancel))
                }
            },
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chart_selected_point_bar"),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.40f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = CountFormatter.formatCount(point.count),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = deltaColor,
                    maxLines = 1,
                )
                if (point.isDeleted) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = stringResource(R.string.chart_deleted_point_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = { showConfirmDelete = true },
                    modifier = Modifier.testTag("chart_delete_selected_reading_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.chart_delete_reading_cd),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PeakLegendSwatch(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 12.dp, height = 8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color.copy(alpha = 0.28f))
                .border(0.75.dp, color.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
