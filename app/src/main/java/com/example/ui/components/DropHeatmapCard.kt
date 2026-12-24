package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.data.local.MonitorSnapshotEntity
import com.example.model.ChangeDirection
import com.example.model.MonitorTarget
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.CountFormatter
import com.example.util.DropCadenceAnalyzer
import com.example.util.TimeFormatter
import java.time.ZoneId

@Composable
fun DropHeatmapCard(
    snapshots: List<MonitorSnapshotEntity>,
    modifier: Modifier = Modifier,
) {
    var selectedPeriod by remember { mutableStateOf(HeatmapPeriodFilter.ALL) }
    var selectedMetric by remember { mutableStateOf(HeatmapColorMetric.TOTAL_ADDED) }
    val filteredSnapshots = remember(snapshots, selectedPeriod) {
        val days = selectedPeriod.days ?: return@remember snapshots
        val cutoffMs = System.currentTimeMillis() - (days * 86_400_000L)
        snapshots.filter { it.timestampMs >= cutoffMs }
    }
    val summary = remember(filteredSnapshots) { DropHeatmapCalculator.compute(filteredSnapshots) }
    val cadence = remember(filteredSnapshots) { DropCadenceAnalyzer.analyze(filteredSnapshots) }
    val peak = remember(summary, selectedMetric) {
        val active = summary.buckets.filter { it.jumpCount > 0 }
        when (selectedMetric) {
            HeatmapColorMetric.TOTAL_ADDED ->
                active.maxWithOrNull(compareBy<HourDropBucket> { it.totalDelta }.thenBy { it.jumpCount })
            HeatmapColorMetric.JUMP_COUNT ->
                active.maxWithOrNull(compareBy<HourDropBucket> { it.jumpCount }.thenBy { it.totalDelta })
        }
    }
    val peakWeekday = remember(summary.weekdayBuckets, selectedMetric) {
        val active = summary.weekdayBuckets.filter { it.jumpCount > 0 }
        when (selectedMetric) {
            HeatmapColorMetric.TOTAL_ADDED ->
                active.maxWithOrNull(compareBy<WeekdayDropBucket> { it.totalDelta }.thenBy { it.jumpCount })
            HeatmapColorMetric.JUMP_COUNT ->
                active.maxWithOrNull(compareBy<WeekdayDropBucket> { it.jumpCount }.thenBy { it.totalDelta })
        }
    }
    val maxWeekdayDelta = remember(summary.weekdayBuckets) {
        summary.weekdayBuckets.maxOfOrNull { it.totalDelta } ?: 0L
    }
    val maxWeekdayJumps = remember(summary.weekdayBuckets) {
        summary.weekdayBuckets.maxOfOrNull { it.jumpCount } ?: 0
    }
    var selectedBucketHour by remember { mutableStateOf<Int?>(null) }
    var showAllHoursDialog by remember { mutableStateOf(false) }

    val allEvents = remember(summary) {
        summary.buckets
            .flatMap { it.events }
            .sortedByDescending { it.timestampMs }
    }

    selectedBucketHour?.let { hourIdx ->
        val bucket = summary.buckets.getOrNull(hourIdx)
        if (bucket != null) {
            HourBreakdownDialog(
                bucket = bucket,
                isPeak = peak?.hour == bucket.hour,
                onDismiss = { selectedBucketHour = null },
            )
        }
    }

    if (showAllHoursDialog) {
        DropEventsBreakdownDialog(
            title = "كل الزيادات الكبيرة",
            subtitle = "24 ساعة • 00:00 – 23:59",
            events = allEvents,
            totalAdded = summary.totalAdded,
            isPeakStyle = summary.totalJumps > 0,
            strongestPrefix = "أكبر زيادة كبيرة في جميع الساعات",
            listTitle = "سجل كل الزيادات الكبيرة (${CountFormatter.formatCount(allEvents.size)})",
            emptyMessage = "لم يتم رصد أي زيادة كبيرة بعد.",
            dialogTestTag = "all_hours_breakdown_dialog",
            onDismiss = { showAllHoursDialog = false },
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("drop_heatmap_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (peak != null) SignalAmber.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = AppIcons.Filled.Schedule,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "خريطة الساعات الذهبية (24 ساعة)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (summary.totalJumps > 0) {
                                "${CountFormatter.formatCount(summary.totalJumps)} زيادة كبيرة • +${CountFormatter.formatCount(summary.totalAdded)} رقم (اضغط لأي ساعة للتفاصيل)"
                            } else {
                                "تتجمع تلقائياً عند رصد أي زيادة كبيرة • اضغط أي ساعة للتفاصيل"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (peak != null) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = SignalAmber.copy(alpha = 0.16f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = SignalAmber,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "الذروة ${peak.label12h}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SignalAmber,
                            )
                        }
                    }
                }
            }

            // Period filter chips: 15d, 30d, 60d, 90d, 120d, All
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("heatmap_period_filter_row"),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HeatmapPeriodFilter.entries.forEach { period ->
                    val selected = selectedPeriod == period
                    Surface(
                        onClick = { selectedPeriod = period },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = if (selected) 1.2.dp else 0.7.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("heatmap_period_${period.name}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Color metric toggle: total added vs jump count
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("heatmap_metric_toggle_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HeatmapColorMetric.entries.forEach { metric ->
                    val selected = selectedMetric == metric
                    Surface(
                        onClick = { selectedMetric = metric },
                        shape = RoundedCornerShape(9.dp),
                        color = if (selected) {
                            SignalAmber.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                        },
                        border = BorderStroke(
                            width = if (selected) 1.2.dp else 0.7.dp,
                            color = if (selected) {
                                SignalAmber
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("heatmap_metric_${metric.name}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = metric.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 4 rows x 6 hours interactive heatmap grid (LTR hour progression 00..23)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (rowIndex in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (colIndex in 0 until 6) {
                                val hourIndex = rowIndex * 6 + colIndex
                                val bucket = summary.buckets[hourIndex]
                                val intensity = when (selectedMetric) {
                                    HeatmapColorMetric.TOTAL_ADDED -> {
                                        if (summary.maxTotalDelta > 0L && bucket.totalDelta > 0L) {
                                            (bucket.totalDelta.toFloat() / summary.maxTotalDelta.toFloat()).coerceIn(0.18f, 1f)
                                        } else {
                                            0f
                                        }
                                    }
                                    HeatmapColorMetric.JUMP_COUNT -> {
                                        if (summary.maxJumpCount > 0 && bucket.jumpCount > 0) {
                                            (bucket.jumpCount.toFloat() / summary.maxJumpCount.toFloat()).coerceIn(0.18f, 1f)
                                        } else {
                                            0f
                                        }
                                    }
                                }
                                val isPeak = peak != null && peak.hour == bucket.hour
                                val cellBg = when {
                                    isPeak -> SignalAmber.copy(alpha = 0.28f)
                                    intensity > 0f -> SignalEmerald.copy(alpha = 0.12f + intensity * 0.42f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                                val cellBorder = when {
                                    isPeak -> SignalAmber
                                    intensity > 0f -> SignalEmerald.copy(alpha = 0.55f)
                                    else -> Color.Transparent
                                }
                                val cellValueText = when {
                                    bucket.jumpCount <= 0 -> "—"
                                    selectedMetric == HeatmapColorMetric.TOTAL_ADDED -> "+${bucket.totalDelta}"
                                    else -> "${bucket.jumpCount}×"
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(cellBg)
                                        .border(
                                            width = if (isPeak) 1.4.dp else 0.7.dp,
                                            color = cellBorder,
                                            shape = RoundedCornerShape(8.dp),
                                        )
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = "تفاصيل الساعة ${bucket.label12h}",
                                        ) {
                                            selectedBucketHour = hourIndex
                                        }
                                        .testTag("heatmap_hour_$hourIndex"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = bucket.label24h,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = if (isPeak || intensity > 0f) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (isPeak) SignalAmber
                                            else MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = cellValueText,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                            ),
                                            color = if (bucket.jumpCount > 0) {
                                                if (isPeak) SignalAmber else SignalEmerald
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            },
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = { showAllHoursDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("drop_heatmap_view_all_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SignalAmber.copy(alpha = 0.14f),
                    contentColor = SignalAmber,
                ),
                border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.45f)),
            ) {
                Icon(
                    imageVector = AppIcons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                val buttonText = if (summary.totalJumps > 0) {
                    "كل الزيادات الكبيرة (${CountFormatter.formatCount(summary.totalJumps)})"
                } else {
                    "كل الزيادات الكبيرة"
                }
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (peak != null) {
                Text(
                    text = "أقوى ساعة للزيادة الكبيرة: ${peak.label12h} (${peak.jumpCount} مرات بإجمالي +${CountFormatter.formatCount(peak.totalDelta)} رقم)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Spacer(modifier = Modifier.height(0.dp))
            }

            // 7-day-of-week comparison strip
            if (summary.weekdayBuckets.isNotEmpty()) {
                DropHeatmapWeekdayStrip(
                    weekdayBuckets = summary.weekdayBuckets,
                    peakWeekday = peakWeekday,
                    selectedMetric = selectedMetric,
                    maxWeekdayDelta = maxWeekdayDelta,
                    maxWeekdayJumps = maxWeekdayJumps,
                )
            }

            if (cadence.hasPrediction && cadence.predictedNextDropMs != null && cadence.medianGapMs != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val windowText = if (cadence.windowStartMs != null && cadence.windowEndMs != null) {
                        "${TimeFormatter.formatTime12h(cadence.windowStartMs)} – ${TimeFormatter.formatTime12h(cadence.windowEndMs)}"
                    } else {
                        TimeFormatter.formatTime12h(cadence.predictedNextDropMs)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "الزيادة الكبيرة المتوقعة: $windowText",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = GeminiSapphire,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = GeminiSapphire.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "${cadence.confidenceLabel} (${cadence.confidenceScore}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = GeminiSapphire,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = "متوسط الفاصل الزمني: ${DropCadenceAnalyzer.formatDurationCompact(cadence.medianGapMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

