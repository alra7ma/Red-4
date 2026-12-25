package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MonitorSnapshotEntity
import com.example.model.MonitorTarget
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SignalEmeraldDark
import com.example.ui.theme.VodafoneCrimson


@Composable
fun TelemetrySparklineCard(
    points: List<MonitorSnapshotEntity>,
    lastKnownCount: Long? = null,
    lastCheckTimestampMs: Long? = null,
    accentColor: Color = VodafoneCrimson,
    minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    selectedWindow: ChartTimeWindow? = null,
    onSelectWindow: ((ChartTimeWindow) -> Unit)? = null,
    customFilter: CustomChartFilter? = null,
    onUpdateCustomFilter: ((CustomChartFilter) -> Unit)? = null,
    hideDots: Boolean? = null,
    onToggleHideDots: ((Boolean) -> Unit)? = null,
    dividerMode: ChartDividerMode? = null,
    onChangeDividerMode: ((ChartDividerMode) -> Unit)? = null,
    peakSurgeHours: BooleanArray = BooleanArray(0),
    onDeleteSnapshot: ((snapshotId: Long) -> Unit)? = null,
    deletedPoints: List<MonitorSnapshotEntity> = emptyList(),
    excludedSurgeTimestampsMs: Set<Long> = emptySet(),
    bottomContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var internalSelectedWindow by remember { mutableStateOf(ChartTimeWindow.SINCE_LAST_SURGE) }
    val activeWindow = selectedWindow ?: internalSelectedWindow
    var internalCustomFilter by remember { mutableStateOf(CustomChartFilter()) }
    val activeCustomFilter = (customFilter ?: internalCustomFilter).clamped()
    var internalHideDots by remember { mutableStateOf(true) }
    val activeHideDots = hideDots ?: internalHideDots
    var internalDividerMode by remember { mutableStateOf(ChartDividerMode.DAYS) }
    val activeDividerMode = dividerMode ?: internalDividerMode
    var showCustomFilterDialog by remember { mutableStateOf(false) }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var zoomViewport by remember { mutableStateOf(ChartZoomViewport()) }
    var isChartExpanded by rememberSaveable { mutableStateOf(false) }

    val validSnapshots = remember(points) {
        points
            .filter { (it.currentCount ?: 0L) >= MonitorTarget.MIN_VALID_COUNT }
            .sortedBy { it.timestampMs }
    }

    val validDeletedSnapshots = remember(deletedPoints) {
        deletedPoints
            .filter { (it.currentCount ?: 0L) >= MonitorTarget.MIN_VALID_COUNT }
            .sortedBy { it.timestampMs }
    }
    val effectiveSnapshots = remember(validSnapshots, validDeletedSnapshots, activeWindow) {
        if (activeWindow == ChartTimeWindow.ALL_INCLUDING_DELETED && validDeletedSnapshots.isNotEmpty()) {
            (validSnapshots + validDeletedSnapshots).sortedWith(
                compareBy<MonitorSnapshotEntity> { it.timestampMs }.thenBy { it.id },
            )
        } else {
            validSnapshots
        }
    }

    val chartPoints = remember(
        effectiveSnapshots, activeWindow, activeCustomFilter,
        lastKnownCount, lastCheckTimestampMs, minAlertDelta, excludedSurgeTimestampsMs,
    ) {
        buildTelemetryChartPoints(
            validSnapshots = effectiveSnapshots, lastKnownCount = lastKnownCount,
            lastCheckTimestampMs = lastCheckTimestampMs, window = activeWindow,
            customFilter = activeCustomFilter, minAlertDelta = minAlertDelta,
            excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
        )
    }

    if (showCustomFilterDialog) {
        CustomChartFilterDialog(
            initialFilter = activeCustomFilter,
            validSnapshots = validSnapshots,
            lastKnownCount = lastKnownCount,
            lastCheckTimestampMs = lastCheckTimestampMs,
            minAlertDelta = minAlertDelta,
            excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
            accentColor = accentColor,
            deletedSnapshotsCount = validDeletedSnapshots.size,
            isAllIncludingDeletedActive = activeWindow == ChartTimeWindow.ALL_INCLUDING_DELETED,
            onSelectAllIncludingDeleted = {
                if (onSelectWindow != null) onSelectWindow(ChartTimeWindow.ALL_INCLUDING_DELETED)
                else internalSelectedWindow = ChartTimeWindow.ALL_INCLUDING_DELETED
                selectedIndex = null
                zoomViewport = zoomViewport.reset()
                showCustomFilterDialog = false
            },
            onDismiss = { showCustomFilterDialog = false },
            onApply = { updatedFilter ->
                val clean = updatedFilter.clamped()
                if (onUpdateCustomFilter != null) onUpdateCustomFilter(clean) else internalCustomFilter = clean
                if (onSelectWindow != null) onSelectWindow(ChartTimeWindow.CUSTOM) else internalSelectedWindow = ChartTimeWindow.CUSTOM
                selectedIndex = null
                zoomViewport = zoomViewport.reset()
                showCustomFilterDialog = false
            },
        )
    }

    val safeSelectedIndex = selectedIndex?.takeIf { it in chartPoints.indices }
    val fullSpanMs = if (chartPoints.size >= 2) (chartPoints.last().timestampMs - chartPoints.first().timestampMs).coerceAtLeast(0L) else 0L
    val currentVisSpanMs = (fullSpanMs * zoomViewport.visibleSpanFraction).toLong().coerceAtLeast(0L)
    val effectiveDividerMode = activeDividerMode.effectiveFor(currentVisSpanMs)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("telemetry_chart_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = GeminiSapphire.copy(alpha = 0.50f),
        ),
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.AutoMirrored.Filled.ShowChart,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.trend_chart_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (chartPoints.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = "${chartPoints.size} قراءة",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (validSnapshots.size >= 2) {
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val isIncludingDeletedActive = activeWindow == ChartTimeWindow.ALL_INCLUDING_DELETED
                    val isCustomActive = activeWindow == ChartTimeWindow.CUSTOM || isIncludingDeletedActive
                    val surfaceColor = MaterialTheme.colorScheme.surface
                    val isDarkSurface = remember(surfaceColor) {
                        (surfaceColor.red * 0.299f + surfaceColor.green * 0.587f + surfaceColor.blue * 0.114f) < 0.5f
                    }
                    val dayDividerContainerColor = if (isDarkSurface) {
                        SignalEmerald.copy(alpha = 0.20f)
                    } else {
                        SignalEmeraldContainer
                    }
                    val dayDividerContentColor = if (isDarkSurface) {
                        SignalEmerald
                    } else {
                        SignalEmeraldDark
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PRIMARY_CHART_WINDOWS.forEach { window ->
                            val chipWeight = when (window) {
                                ChartTimeWindow.ALL -> 0.62f
                                ChartTimeWindow.LAST_24H -> 1.28f
                                ChartTimeWindow.SINCE_LAST_SURGE -> 1.05f
                                ChartTimeWindow.CUSTOM, ChartTimeWindow.ALL_INCLUDING_DELETED -> 1.0f
                            }
                            CenteredChartChip(
                                selected = activeWindow == window,
                                onClick = {
                                    if (onSelectWindow != null) {
                                        onSelectWindow(window)
                                    } else {
                                        internalSelectedWindow = window
                                    }
                                    selectedIndex = null
                                    zoomViewport = zoomViewport.reset()
                                },
                                label = window.label,
                                modifier = Modifier
                                    .weight(chipWeight)
                                    .testTag("chart_window_${window.name.lowercase()}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val customLabel = when {
                            isIncludingDeletedActive -> stringResource(R.string.chart_custom_chip_with_deleted)
                            isCustomActive -> "${ChartTimeWindow.CUSTOM.label} (${activeCustomFilter.formatValueUnit()})"
                            else -> ChartTimeWindow.CUSTOM.label
                        }
                        CenteredChartChip(
                            selected = isCustomActive,
                            onClick = { showCustomFilterDialog = true },
                            label = customLabel,
                            modifier = Modifier
                                .weight(if (isCustomActive) 1.32f else 0.78f)
                                .testTag("chart_window_custom"),
                        )
                        CenteredChartChip(
                            selected = activeHideDots,
                            onClick = {
                                val next = !activeHideDots
                                if (onToggleHideDots != null) {
                                    onToggleHideDots(next)
                                } else {
                                    internalHideDots = next
                                }
                            },
                            label = stringResource(R.string.chart_hide_dots),
                            selectedContainerColor = accentColor.copy(alpha = 0.14f),
                            selectedContentColor = accentColor,
                            modifier = Modifier
                                .weight(if (isCustomActive) 0.80f else 1.04f)
                                .testTag("chart_toggle_hide_dots"),
                        )
                        CenteredChartChip(
                            selected = effectiveDividerMode != ChartDividerMode.OFF,
                            onClick = {
                                val next = activeDividerMode.next(currentVisSpanMs)
                                if (onChangeDividerMode != null) onChangeDividerMode(next) else internalDividerMode = next
                            },
                            label = stringResource(if (effectiveDividerMode == ChartDividerMode.WEEKS) R.string.chart_week_dividers else R.string.chart_day_dividers),
                            selectedContainerColor = if (effectiveDividerMode == ChartDividerMode.WEEKS) GeminiSapphire.copy(alpha = if (isDarkSurface) 0.24f else 0.16f) else dayDividerContainerColor,
                            selectedContentColor = if (effectiveDividerMode == ChartDividerMode.WEEKS) GeminiSapphire else dayDividerContentColor,
                            modifier = Modifier.weight(if (isCustomActive) 0.82f else 1.12f).testTag("chart_toggle_day_dividers"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (chartPoints.size < 2) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "يلزم قراءتان على الأقل لعرض المخطط.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val minTimeMs = chartPoints.first().timestampMs
                val maxTimeMs = chartPoints.last().timestampMs
                val timeSpanMs = (maxTimeMs - minTimeMs).coerceAtLeast(0L)

                val (visibleScaleValues, _) = remember(
                    chartPoints,
                    zoomViewport,
                    minTimeMs,
                    timeSpanMs,
                ) {
                    computeVisibleSeriesSlice(
                        points = chartPoints.map { it.timestampMs to it.count },
                        minTimeMs = minTimeMs,
                        timeSpanMs = timeSpanMs,
                        viewport = zoomViewport,
                        isStepped = false,
                    )
                }
                val visibleMin = visibleScaleValues.minOrNull() ?: 0L
                val visibleMax = visibleScaleValues.maxOrNull() ?: 0L
                val bounds = remember(visibleMin, visibleMax) {
                    computeNiceAxisBounds(
                        minVal = visibleMin,
                        maxVal = visibleMax,
                        targetSteps = 4,
                    )
                }

                val fullscreenBounds = remember(visibleMin, visibleMax) {
                    computeNiceAxisBounds(
                        minVal = visibleMin,
                        maxVal = visibleMax,
                        exactTickCount = FULLSCREEN_Y_AXIS_ROWS,
                        maxTickCount = FULLSCREEN_Y_AXIS_MAX_ROWS,
                    )
                }

                val animatedCanvasHeight by animateDpAsState(
                    targetValue = 228.dp,
                    label = "telemetryChartHeight",
                )

                fun computeZoomFocalFraction(): Float =
                    safeSelectedIndex?.let { idx ->
                        val u = if (timeSpanMs > 0L) {
                            (chartPoints[idx].timestampMs - minTimeMs).toFloat() / timeSpanMs.toFloat()
                        } else {
                            idx.toFloat() / (chartPoints.size - 1).coerceAtLeast(1)
                        }
                        ((u - zoomViewport.startFraction) / zoomViewport.visibleSpanFraction).coerceIn(0f, 1f)
                    } ?: 0.5f

                val handleZoomIn: () -> Unit = {
                    zoomViewport = zoomViewport.zoomedBy(1.5f, focalScreenFraction = computeZoomFocalFraction())
                }
                val handleZoomOut: () -> Unit = {
                    zoomViewport = zoomViewport.zoomedBy(1f / 1.5f, focalScreenFraction = computeZoomFocalFraction())
                }
                val handleZoomInStep: () -> Unit = {
                    zoomViewport = zoomViewport.zoomedBy(1.05f, focalScreenFraction = computeZoomFocalFraction())
                }
                val handleZoomOutStep: () -> Unit = {
                    zoomViewport = zoomViewport.zoomedBy(1f / 1.05f, focalScreenFraction = computeZoomFocalFraction())
                }
                val handleResetZoom: () -> Unit = { zoomViewport = zoomViewport.reset() }
                val handlePanProgress: (Float) -> Unit = { progress ->
                    zoomViewport = zoomViewport.withPanProgress(progress)
                }

                if (isChartExpanded) {
                    FullscreenTelemetryChartDialog(
                        points = chartPoints, bounds = fullscreenBounds, plotStyle = ChartPlotStyle.LINEAR,
                        hideDots = activeHideDots, dividerMode = effectiveDividerMode, surgeHours = peakSurgeHours,
                        accentColor = accentColor, minAlertDelta = minAlertDelta, selectedIndex = safeSelectedIndex,
                        viewport = zoomViewport, onSelectIndex = { selectedIndex = it },
                        onViewportChange = { zoomViewport = it }, onDeleteSnapshot = onDeleteSnapshot,
                        onDismiss = { isChartExpanded = false },
                    )
                }

                val visSpanMs = (timeSpanMs * zoomViewport.visibleSpanFraction).toLong().coerceAtLeast(0L)
                val adaptiveXTickCount = remember(visSpanMs) { computeAdaptiveXAxisColumnCount(visSpanMs) }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    PrecisionTelemetryCanvas(
                        points = chartPoints, bounds = bounds, plotStyle = ChartPlotStyle.LINEAR,
                        hideDots = activeHideDots, dividerMode = effectiveDividerMode, surgeHours = peakSurgeHours,
                        accentColor = accentColor, minAlertDelta = minAlertDelta, selectedIndex = safeSelectedIndex,
                        viewport = zoomViewport, canvasHeight = animatedCanvasHeight, xTickCount = adaptiveXTickCount,
                        modifier = Modifier.padding(horizontal = 2.dp),
                        onSelectIndex = { selectedIndex = it }, onViewportChange = { zoomViewport = it },
                    )
                }

                if (safeSelectedIndex != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ChartSelectedPointBar(
                        point = chartPoints[safeSelectedIndex], accentColor = accentColor,
                        minAlertDelta = minAlertDelta, onDeleteSnapshot = onDeleteSnapshot,
                        onClearSelection = { selectedIndex = null },
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(color = SignalEmerald, label = "زيادة")
                    LegendDot(color = SignalAmber, label = "تناقص")
                    LegendDot(color = accentColor, label = stringResource(R.string.chart_sudden_increase))
                    LegendDot(color = GeminiSapphire, label = "ثابت")
                    if (peakSurgeHours.any { it } && currentVisSpanMs <= MAX_PEAK_SHADING_SPAN_MS) {
                        PeakLegendSwatch(color = SignalAmber, label = stringResource(R.string.chart_peak_hours))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                    ChartZoomControlBar(
                        viewport = zoomViewport,
                        isExpanded = isChartExpanded,
                        accentColor = accentColor,
                        tagPrefix = "telemetry_chart",
                        onZoomIn = handleZoomIn,
                        onZoomOut = handleZoomOut,
                        onZoomInStep = handleZoomInStep,
                        onZoomOutStep = handleZoomOutStep,
                        onResetZoom = handleResetZoom,
                        onPanProgressChange = handlePanProgress,
                        onToggleExpanded = { isChartExpanded = !isChartExpanded },
                    )
                }
            }

            if (bottomContent != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                    bottomContent()
                }
            }
        }
    }
}
