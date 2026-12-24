package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.data.local.MonitorSnapshotEntity
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.CountFormatter
import com.example.util.TimeFormatter
import kotlin.math.roundToLong

@Composable
internal fun DropHeatmapWeekdayStrip(
    weekdayBuckets: List<WeekdayDropBucket>,
    peakWeekday: WeekdayDropBucket?,
    selectedMetric: HeatmapColorMetric,
    maxWeekdayDelta: Long,
    maxWeekdayJumps: Int,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("heatmap_weekday_comparison"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "مقارنة أيام الأسبوع",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (peakWeekday != null) {
                Text(
                    text = "الأقوى: ${peakWeekday.label} (${peakWeekday.jumpCount}× • +${CountFormatter.formatCount(peakWeekday.totalDelta)})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SignalAmber,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            weekdayBuckets.forEach { dayBucket ->
                val isPeakDay = peakWeekday != null && peakWeekday.dayOfWeek == dayBucket.dayOfWeek
                val intensity = when (selectedMetric) {
                    HeatmapColorMetric.TOTAL_ADDED -> {
                        if (maxWeekdayDelta > 0L && dayBucket.totalDelta > 0L) {
                            (dayBucket.totalDelta.toFloat() / maxWeekdayDelta.toFloat()).coerceIn(0.18f, 1f)
                        } else {
                            0f
                        }
                    }
                    HeatmapColorMetric.JUMP_COUNT -> {
                        if (maxWeekdayJumps > 0 && dayBucket.jumpCount > 0) {
                            (dayBucket.jumpCount.toFloat() / maxWeekdayJumps.toFloat()).coerceIn(0.18f, 1f)
                        } else {
                            0f
                        }
                    }
                }
                val dayBg = when {
                    isPeakDay -> SignalAmber.copy(alpha = 0.26f)
                    intensity > 0f -> SignalEmerald.copy(alpha = 0.12f + intensity * 0.40f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                }
                val dayBorder = when {
                    isPeakDay -> SignalAmber
                    intensity > 0f -> SignalEmerald.copy(alpha = 0.50f)
                    else -> Color.Transparent
                }
                val dayValue = when {
                    dayBucket.jumpCount <= 0 -> "—"
                    selectedMetric == HeatmapColorMetric.TOTAL_ADDED -> "+${dayBucket.totalDelta}"
                    else -> "${dayBucket.jumpCount}×"
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(dayBg)
                        .border(
                            width = if (isPeakDay) 1.3.dp else 0.7.dp,
                            color = dayBorder,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                        .testTag("heatmap_weekday_${dayBucket.dayOfWeek.name}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = dayBucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isPeakDay) FontWeight.Bold else FontWeight.Medium,
                        color = if (isPeakDay) SignalAmber else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = dayValue,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                        ),
                        color = if (dayBucket.jumpCount > 0) {
                            if (isPeakDay) SignalAmber else SignalEmerald
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
internal fun HourBreakdownDialog(
    bucket: HourDropBucket,
    isPeak: Boolean,
    onDismiss: () -> Unit,
) {
    DropEventsBreakdownDialog(
        title = "الساعة ${bucket.label12h} – ${bucket.nextHourLabel12h}",
        subtitle = "${bucket.label24h}:00 – ${bucket.label24h}:59",
        events = bucket.events,
        totalAdded = bucket.totalDelta,
        isPeakStyle = isPeak,
        strongestPrefix = "أكبر زيادة كبيرة في الساعة",
        listTitle = "سجل أحداث هذه الساعة (${CountFormatter.formatCount(bucket.events.size)})",
        emptyMessage = "لم يتم رصد أي زيادة كبيرة في هذه الساعة بعد.",
        dialogTestTag = "hour_breakdown_dialog_${bucket.hour}",
        onDismiss = onDismiss,
    )
}

@Composable
internal fun DropEventsBreakdownDialog(
    title: String,
    subtitle: String,
    events: List<MonitorSnapshotEntity>,
    totalAdded: Long,
    isPeakStyle: Boolean,
    strongestPrefix: String,
    listTitle: String,
    emptyMessage: String,
    dialogTestTag: String,
    onDismiss: () -> Unit,
) {
    val minDelta = events.minOfOrNull { it.delta } ?: 0L
    val maxDelta = events.maxOfOrNull { it.delta } ?: 0L
    val avgDelta = if (events.isNotEmpty()) {
        (totalAdded.toDouble() / events.size.toDouble()).roundToLong()
    } else {
        0L
    }
    val topEvent = events.maxByOrNull { it.delta }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOff),
        modifier = Modifier.testTag(dialogTestTag),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isPeakStyle) AppIcons.Filled.LocalFireDepartment else AppIcons.Filled.Schedule,
                    contentDescription = null,
                    tint = if (isPeakStyle) SignalAmber else SignalEmerald,
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (events.isEmpty()) {
                    Text(
                        text = emptyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HourMetricChip(
                            label = "مرات الزيادة الكبيرة",
                            value = CountFormatter.formatCount(events.size),
                            accent = SignalEmerald,
                            modifier = Modifier.weight(1f),
                        )
                        HourMetricChip(
                            label = "إجمالي المضاف",
                            value = "+${CountFormatter.formatCount(totalAdded)}",
                            accent = SignalAmber,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HourMetricChip(
                            label = "الأدنى / الأقصى",
                            value = "+${CountFormatter.formatCount(minDelta)} / +${CountFormatter.formatCount(maxDelta)}",
                            accent = GeminiSapphire,
                            modifier = Modifier.weight(1f),
                        )
                        HourMetricChip(
                            label = "متوسط الزيادة الكبيرة",
                            value = "+${CountFormatter.formatCount(avgDelta)}",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    topEvent?.let { peakEvt ->
                        Text(
                            text = "$strongestPrefix: +${CountFormatter.formatCount(peakEvt.delta)} عند ${TimeFormatter.formatArabicTime12hSec(peakEvt.timestampMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SignalAmber,
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    Text(
                        text = listTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    events.forEach { snap ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = TimeFormatter.formatArabicDayMonthTime12hSec(snap.timestampMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val rangeStr = if (snap.previousCount != null && snap.currentCount != null) {
                                        "${CountFormatter.formatCount(snap.previousCount)} ← ${CountFormatter.formatCount(snap.currentCount)}"
                                    } else {
                                        snap.currentCount?.let { CountFormatter.formatCount(it) } ?: "—"
                                    }
                                    Text(
                                        text = rangeStr,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "+${CountFormatter.formatCount(snap.delta)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                    color = SignalEmerald,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        },
    )
}

@Composable
private fun HourMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = accent.copy(alpha = 0.12f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
                maxLines = 1,
            )
        }
    }
}
