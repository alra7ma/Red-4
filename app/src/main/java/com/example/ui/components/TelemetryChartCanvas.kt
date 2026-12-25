package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChartYAxisPaletteDark
import com.example.ui.theme.ChartYAxisPaletteLight
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.CountFormatter
import com.example.util.TimeFormatter
import kotlin.math.abs

internal const val DEFAULT_X_AXIS_COLUMNS = 8
internal const val FULLSCREEN_X_AXIS_COLUMNS = 20
internal const val FULLSCREEN_Y_AXIS_ROWS = 9
internal const val FULLSCREEN_Y_AXIS_MAX_ROWS = 15

internal fun computeXTickFractions(tickCount: Int): List<Float> {
    val safeCount = tickCount.coerceAtLeast(2)
    val lastIndex = (safeCount - 1).toFloat()
    return List(safeCount) { index -> index / lastIndex }
}

internal fun yAxisHorizontalLineColor(index: Int, isDark: Boolean): Color {
    val palette = if (isDark) ChartYAxisPaletteDark else ChartYAxisPaletteLight
    val base = palette[index.mod(palette.size)]
    return base.copy(alpha = if (isDark) 0.70f else 0.62f)
}

internal enum class ChartPlotStyle(val labelRes: Int) {
    LINEAR(R.string.chart_style_line),
    SMOOTH(R.string.chart_style_smooth),
}

@Composable
internal fun PrecisionTelemetryCanvas(
    points: List<ChartPoint>,
    bounds: ChartAxisBounds,
    plotStyle: ChartPlotStyle,
    hideDots: Boolean,
    dividerMode: ChartDividerMode = ChartDividerMode.DAYS,
    surgeHours: BooleanArray = BooleanArray(0),
    accentColor: Color,
    minAlertDelta: Long,
    selectedIndex: Int?,
    viewport: ChartZoomViewport,
    canvasHeight: Dp? = 228.dp,
    xTickCount: Int = DEFAULT_X_AXIS_COLUMNS,
    showMinorGrid: Boolean = true,
    canvasTestTag: String = "telemetry_precision_canvas",
    modifier: Modifier = Modifier,
    onSelectIndex: (Int?) -> Unit,
    onViewportChange: (ChartZoomViewport) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val axisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkSurface = remember(surfaceColor) {
        (surfaceColor.red * 0.299f + surfaceColor.green * 0.587f + surfaceColor.blue * 0.114f) < 0.5f
    }
    val axisSpineColor = MaterialTheme.colorScheme.outline.copy(alpha = if (isDarkSurface) 0.65f else 0.72f)
    val majorGridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDarkSurface) 0.36f else 0.28f)
    val minorGridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.52f)
    val tooltipBgColor = MaterialTheme.colorScheme.surfaceVariant
    val tooltipTextColor = MaterialTheme.colorScheme.onSurface

    val axisTextStyle = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontSize = 8.sp,
        fontWeight = FontWeight.SemiBold,
        color = axisLabelColor,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val xLabelFontSize = if (xTickCount >= 16) 6.sp else 7.2.sp
    val xDateTextStyle = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontSize = xLabelFontSize,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
    )
    val xTimeTextStyle = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontSize = if (xTickCount >= 16) 6.sp else 6.8.sp,
        fontWeight = FontWeight.SemiBold,
        color = axisLabelColor.copy(alpha = 0.96f),
    )
    val yPillTextStyle = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontSize = 7.8.sp,
        fontWeight = FontWeight.Bold,
        color = onPrimaryColor,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val tooltipTextStyle = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = tooltipTextColor,
    )

    val tickLayouts = remember(bounds, axisTextStyle) {
        bounds.ticks.map { tick ->
            tick to textMeasurer.measure(CountFormatter.formatCount(tick), axisTextStyle)
        }
    }
    val maxLabelWidthPx = remember(tickLayouts) {
        tickLayouts.maxOfOrNull { it.second.size.width } ?: 32
    }

    val minTimeMs = points.first().timestampMs
    val maxTimeMs = points.last().timestampMs
    val timeSpanMs = (maxTimeMs - minTimeMs).coerceAtLeast(0L)
    val visStartMs = minTimeMs + (timeSpanMs * viewport.startFraction).toLong()
    val visEndMs = minTimeMs + (timeSpanMs * viewport.endFraction).toLong()
    val visSpanMs = (visEndMs - visStartMs).coerceAtLeast(0L)

    val midnightColor = SignalEmerald.copy(alpha = 0.85f)
    val effectiveDividerMode = dividerMode.effectiveFor(visSpanMs)
    val midnightTimestamps = remember(visStartMs, visEndMs, effectiveDividerMode) {
        if (effectiveDividerMode == ChartDividerMode.DAYS) computeMidnightTimestampsInRange(visStartMs, visEndMs) else emptyList()
    }
    val weekBoundaryTimestamps = remember(visStartMs, visEndMs, effectiveDividerMode) {
        if (effectiveDividerMode == ChartDividerMode.WEEKS) computeWeekBoundaryTimestampsInRange(visStartMs, visEndMs) else emptyList()
    }
    val peakIntervals = remember(visStartMs, visEndMs, surgeHours) {
        computePeakIntervalsInRange(visStartMs, visEndMs, surgeHours)
    }

    val xTickFractions = remember(xTickCount) {
        computeXTickFractions(xTickCount)
    }
    val xAxisLayouts = remember(visStartMs, visSpanMs, xTickFractions, xDateTextStyle, xTimeTextStyle) {
        xTickFractions.map { frac ->
            val ts = visStartMs + (visSpanMs * frac).toLong()
            Triple(
                frac,
                textMeasurer.measure(TimeFormatter.formatShortDate(ts), xDateTextStyle),
                textMeasurer.measure(TimeFormatter.formatCompactTime12h(ts), xTimeTextStyle),
            )
        }
    }

    val selectedPoint = selectedIndex?.takeIf { it in points.indices }?.let { points[it] }
    val selectedYBadgeLayout = remember(selectedPoint, yPillTextStyle) {
        selectedPoint?.let { textMeasurer.measure(CountFormatter.formatCount(it.count), yPillTextStyle) }
    }
    val selectedTooltipLayout = remember(selectedPoint, visSpanMs, timeSpanMs, tooltipTextStyle) {
        selectedPoint?.let { pt ->
            val deltaStr = if (pt.delta != 0L) " (${CountFormatter.formatDelta(pt.delta)})" else ""
            val tStr = formatAdaptiveAxisTime(pt.timestampMs, visSpanMs.coerceAtMost(45L * 60_000L), timeSpanMs)
            textMeasurer.measure("${CountFormatter.formatCount(pt.count)}$deltaStr • $tStr", tooltipTextStyle)
        }
    }

    val maxXLabelWidthPx = remember(xAxisLayouts) {
        xAxisLayouts.maxOfOrNull { maxOf(it.second.size.width, it.third.size.width) } ?: 24
    }

    val crosshairDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }
    val fillPath = remember { Path() }
    val segPath = remember { Path() }
    val areaGradientColors = remember(accentColor) {
        listOf(accentColor.copy(alpha = 0.24f), accentColor.copy(alpha = 0.02f))
    }

    var cachedCoords by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var cachedPlotBounds by remember { mutableStateOf(0f to 1f) }
    val currentViewport by rememberUpdatedState(viewport)
    val currentOnViewportChange by rememberUpdatedState(onViewportChange)
    val currentOnSelectIndex by rememberUpdatedState(onSelectIndex)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)

    fun selectNearest(touchX: Float, toggleIfSame: Boolean = false) {
        if (cachedCoords.isEmpty()) return
        val (plotLeft, plotRight) = cachedPlotBounds
        var bestIdx = -1
        var bestDist = Float.MAX_VALUE
        cachedCoords.forEachIndexed { idx, offset ->
            if (offset.x in (plotLeft - 24f)..(plotRight + 24f)) {
                val d = abs(offset.x - touchX)
                if (d < bestDist) {
                    bestDist = d
                    bestIdx = idx
                }
            }
        }
        if (bestIdx >= 0) {
            if (toggleIfSame && bestIdx == currentSelectedIndex) {
                currentOnSelectIndex(null)
            } else {
                currentOnSelectIndex(bestIdx)
            }
        }
    }

    val sizeModifier = if (canvasHeight != null) {
        modifier
            .fillMaxWidth()
            .height(canvasHeight)
    } else {
        modifier.fillMaxSize()
    }

    Canvas(
        modifier = sizeModifier
            .testTag(canvasTestTag)
            .pointerInput(points, maxLabelWidthPx, maxXLabelWidthPx) {
                val leftPad = maxLabelWidthPx + 6.5.dp.toPx()
                val rightPad = 4.dp.toPx()
                detectChartZoomAndInspectGestures(
                    leftPadPx = { leftPad },
                    rightPadPx = { rightPad },
                    isZoomed = { currentViewport.isZoomed },
                    onTap = { touchX -> selectNearest(touchX, toggleIfSame = true) },
                    onDoubleTap = { focalFrac ->
                        currentOnViewportChange(currentViewport.toggleDoubleTap(focalFrac))
                    },
                    onPinchZoomAndPan = { zoomChange, panDx, focalFrac, plotW ->
                        val next = currentViewport
                            .zoomedBy(zoomChange, focalScreenFraction = focalFrac)
                            .pannedByScreenDelta(panDx, plotW)
                        currentOnViewportChange(next)
                    },
                    onHorizontalDrag = { touchX, deltaX, plotW ->
                        if (currentViewport.isZoomed) {
                            currentOnViewportChange(currentViewport.pannedByScreenDelta(deltaX, plotW))
                        } else {
                            selectNearest(touchX, toggleIfSame = false)
                        }
                    },
                )
            },
    ) {
        val leftPad = maxLabelWidthPx + 6.5.dp.toPx()
        val rightPad = 4.dp.toPx()
        val topPad = 14.dp.toPx()
        val bottomPad = 38.dp.toPx()

        val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        cachedPlotBounds = leftPad to (leftPad + usableW)
        val range = (bounds.maxTick.toDouble() - bounds.minTick.toDouble()).coerceAtLeast(1.0)

        fun yForValue(v: Double): Float {
            val norm = ((v - bounds.minTick.toDouble()) / range).toFloat()
            return topPad + (1f - norm) * usableH
        }

        drawChartGridAndSpines(
            tickLayouts = tickLayouts,
            xTickFractions = xTickFractions,
            midnightTimestamps = midnightTimestamps,
            weekBoundaryTimestamps = weekBoundaryTimestamps,
            peakIntervals = peakIntervals,
            dividerMode = effectiveDividerMode,
            showMinorGrid = showMinorGrid,
            visStartMs = visStartMs,
            visSpanMs = visSpanMs,
            leftPad = leftPad,
            topPad = topPad,
            bottomPad = bottomPad,
            usableW = usableW,
            usableH = usableH,
            isDarkSurface = isDarkSurface,
            minorGridColor = minorGridColor,
            majorGridColor = majorGridColor,
            axisSpineColor = axisSpineColor,
            midnightColor = midnightColor,
            yForValue = ::yForValue,
        )

        // 2. Time-proportional coordinates mapped to zoomed viewport
        val visStart = viewport.startFraction
        val visSpan = viewport.visibleSpanFraction.coerceAtLeast(1f / ChartZoomViewport.MAX_ZOOM)
        val coords = points.mapIndexed { idx, pt ->
            val u = if (timeSpanMs > 0L) {
                (pt.timestampMs - minTimeMs).toFloat() / timeSpanMs.toFloat()
            } else {
                idx.toFloat() / (points.size - 1).coerceAtLeast(1)
            }
            val zoomedNormX = (u - visStart) / visSpan
            Offset(
                x = leftPad + zoomedNormX * usableW,
                y = yForValue(pt.count.toDouble()),
            )
        }
        cachedCoords = coords

        clipRect(
            left = leftPad,
            top = topPad - 4.dp.toPx(),
            right = leftPad + usableW,
            bottom = topPad + usableH,
        ) {
            fillPath.reset()
            coords.forEachIndexed { idx, pt ->
                if (idx == 0) {
                    fillPath.moveTo(pt.x, pt.y)
                } else {
                    val prev = coords[idx - 1]
                    when (plotStyle) {
                        ChartPlotStyle.LINEAR -> fillPath.lineTo(pt.x, pt.y)
                        ChartPlotStyle.SMOOTH -> {
                            val midX = (prev.x + pt.x) * 0.5f
                            fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                        }
                    }
                }
            }
            fillPath.lineTo(coords.last().x, topPad + usableH)
            fillPath.lineTo(coords.first().x, topPad + usableH)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = areaGradientColors,
                    startY = topPad,
                    endY = topPad + usableH,
                ),
            )

            val strokeWidth = 2.6.dp.toPx()
            val lineStroke = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            for (i in 0 until coords.lastIndex) {
                val a = coords[i]
                val b = coords[i + 1]
                if (b.x < leftPad - 4f || a.x > leftPad + usableW + 4f) continue
                val nextPt = points[i + 1]
                val segColor = when {
                    nextPt.count > points[i].count && !nextPt.isPostZero && nextPt.delta >= minAlertDelta -> accentColor
                    nextPt.count > points[i].count -> SignalEmerald
                    nextPt.count < points[i].count -> SignalAmber
                    else -> GeminiSapphire
                }
                segPath.reset()
                segPath.moveTo(a.x, a.y)
                when (plotStyle) {
                    ChartPlotStyle.LINEAR -> segPath.lineTo(b.x, b.y)
                    ChartPlotStyle.SMOOTH -> {
                        val midX = (a.x + b.x) * 0.5f
                        segPath.cubicTo(midX, a.y, midX, b.y, b.x, b.y)
                    }
                }
                drawPath(
                    path = segPath,
                    color = segColor,
                    style = lineStroke,
                )
            }

            drawChartCrosshairAndDots(
                coords = coords,
                points = points,
                selectedIndex = selectedIndex,
                hideDots = hideDots,
                minAlertDelta = minAlertDelta,
                accentColor = accentColor,
                surfaceColor = surfaceColor,
                crosshairColor = crosshairColor,
                crosshairDashEffect = crosshairDashEffect,
                leftPad = leftPad,
                topPad = topPad,
                usableW = usableW,
                usableH = usableH,
            )

            if (selectedIndex != null && selectedIndex in coords.indices && selectedTooltipLayout != null) {
                drawChartSelectionTooltip(
                    selPt = coords[selectedIndex],
                    layout = selectedTooltipLayout,
                    accentColor = accentColor,
                    tooltipBgColor = tooltipBgColor,
                    leftPad = leftPad,
                    topPad = topPad,
                    usableW = usableW,
                    usableH = usableH,
                )
            }
        }

        if (selectedIndex != null && selectedIndex in coords.indices && selectedYBadgeLayout != null) {
            drawChartYSelectionBadge(
                selY = coords[selectedIndex].y,
                layout = selectedYBadgeLayout,
                accentColor = accentColor,
                leftPad = leftPad,
                topPad = topPad,
                usableH = usableH,
            )
        }

        // 8. X-axis stacked Date (top) + Time (bottom), centered directly under each vertical column
        val dateY = topPad + usableH + 6.dp.toPx()
        val lineGapPx = 1.5.dp.toPx()
        val minLabelGap = 2.5.dp.toPx()
        val pairWidths = xAxisLayouts.map { (_, dateLayout, timeLayout) ->
            maxOf(dateLayout.size.width, timeLayout.size.width).toFloat()
        }
        val tickXs = xAxisLayouts.map { (frac, _, _) -> leftPad + frac * usableW }
        val centeredPositions = computeCenteredAxisLabelPositions(
            tickXs = tickXs,
            widths = pairWidths,
            leftBound = (leftPad - maxXLabelWidthPx * 0.5f).coerceAtLeast(2.dp.toPx()),
            rightBound = (size.width - 2.dp.toPx()).coerceAtLeast(leftPad),
            minGap = minLabelGap,
        )
        xAxisLayouts.forEachIndexed { idx, (_, dateLayout, timeLayout) ->
            val pairX = centeredPositions[idx] ?: return@forEachIndexed
            val pairWidth = pairWidths[idx]
            val dateX = pairX + (pairWidth - dateLayout.size.width) / 2f
            val timeX = pairX + (pairWidth - timeLayout.size.width) / 2f
            val timeY = dateY + dateLayout.size.height + lineGapPx
            drawText(textLayoutResult = dateLayout, topLeft = Offset(dateX, dateY))
            drawText(textLayoutResult = timeLayout, topLeft = Offset(timeX, timeY))
        }
    }
}

@Composable
internal fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
