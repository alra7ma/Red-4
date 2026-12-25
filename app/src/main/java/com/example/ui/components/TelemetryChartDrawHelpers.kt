package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.example.model.ChangeDirection
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald

internal fun DrawScope.drawChartGridAndSpines(
    tickLayouts: List<Pair<Long, TextLayoutResult>>,
    xTickFractions: List<Float>,
    midnightTimestamps: List<Long>,
    weekBoundaryTimestamps: List<Long>,
    peakIntervals: List<Pair<Long, Long>>,
    dividerMode: ChartDividerMode,
    showMinorGrid: Boolean,
    visStartMs: Long,
    visSpanMs: Long,
    leftPad: Float,
    topPad: Float,
    bottomPad: Float,
    usableW: Float,
    usableH: Float,
    isDarkSurface: Boolean,
    minorGridColor: Color,
    majorGridColor: Color,
    axisSpineColor: Color,
    midnightColor: Color,
    yForValue: (Double) -> Float,
) {
    if (visSpanMs > 0L && peakIntervals.isNotEmpty()) {
        val peakFillColor = SignalAmber.copy(alpha = if (isDarkSurface) 0.21f else 0.165f)
        val spanF = visSpanMs.toFloat()
        peakIntervals.forEach { (bandStartMs, bandEndMs) ->
            val fStart = ((bandStartMs - visStartMs).toFloat() / spanF).coerceIn(0f, 1f)
            val fEnd = ((bandEndMs - visStartMs).toFloat() / spanF).coerceIn(0f, 1f)
            if (fEnd > fStart) {
                val xStart = leftPad + fStart * usableW
                val w = (fEnd - fStart) * usableW
                drawRect(
                    color = peakFillColor,
                    topLeft = Offset(xStart, topPad),
                    size = Size(w, usableH),
                )
            }
        }
    }

    tickLayouts.forEachIndexed { idx, (tick, layout) ->
        val y = yForValue(tick.toDouble())
        val lineColor = yAxisHorizontalLineColor(idx, isDarkSurface)
        drawLine(
            color = lineColor,
            start = Offset(leftPad, y),
            end = Offset(leftPad + usableW, y),
            strokeWidth = 1.25.dp.toPx(),
        )
        drawLine(
            color = lineColor,
            start = Offset(leftPad - 3.dp.toPx(), y),
            end = Offset(leftPad, y),
            strokeWidth = 1.25.dp.toPx(),
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                x = (leftPad - layout.size.width - 4.5.dp.toPx()).coerceAtLeast(1.dp.toPx()),
                y = (y - layout.size.height / 2f).coerceIn(0f, size.height - bottomPad - layout.size.height),
            ),
        )
        if (showMinorGrid && idx < tickLayouts.lastIndex) {
            val nextTick = tickLayouts[idx + 1].first
            val midY = yForValue((tick + nextTick) / 2.0)
            drawLine(
                color = minorGridColor,
                start = Offset(leftPad, midY),
                end = Offset(leftPad + usableW, midY),
                strokeWidth = 0.75.dp.toPx(),
            )
        }
    }

    xTickFractions.forEach { frac ->
        val x = leftPad + frac * usableW
        if (frac > 0f) {
            drawLine(
                color = majorGridColor,
                start = Offset(x, topPad),
                end = Offset(x, topPad + usableH),
                strokeWidth = 1.0.dp.toPx(),
            )
        }
        drawLine(
            color = axisSpineColor,
            start = Offset(x, topPad + usableH),
            end = Offset(x, topPad + usableH + 5.dp.toPx()),
            strokeWidth = 1.15.dp.toPx(),
        )
    }

    if (visSpanMs > 0L) {
        when (dividerMode) {
            ChartDividerMode.DAYS -> if (midnightTimestamps.size <= 120) {
                val strokePx = 1.5.dp.toPx()
                midnightTimestamps.forEach { midnightMs ->
                    val frac = (midnightMs - visStartMs).toFloat() / visSpanMs.toFloat()
                    if (frac in 0f..1f) {
                        val mx = leftPad + frac * usableW
                        drawLine(
                            color = midnightColor,
                            start = Offset(mx, topPad),
                            end = Offset(mx, topPad + usableH),
                            strokeWidth = strokePx,
                        )
                    }
                }
            }
            ChartDividerMode.WEEKS -> if (weekBoundaryTimestamps.size <= 120) {
                val strokePx = 2.0.dp.toPx()
                val weekColor = GeminiSapphire.copy(alpha = 0.88f)
                weekBoundaryTimestamps.forEach { boundaryMs ->
                    val frac = (boundaryMs - visStartMs).toFloat() / visSpanMs.toFloat()
                    if (frac in 0f..1f) {
                        val wx = leftPad + frac * usableW
                        drawLine(
                            color = weekColor,
                            start = Offset(wx, topPad),
                            end = Offset(wx, topPad + usableH),
                            strokeWidth = strokePx,
                        )
                    }
                }
            }
            ChartDividerMode.OFF -> Unit
        }
    }

    drawLine(
        color = axisSpineColor,
        start = Offset(leftPad, topPad),
        end = Offset(leftPad, topPad + usableH),
        strokeWidth = 1.1.dp.toPx(),
    )
    drawLine(
        color = axisSpineColor,
        start = Offset(leftPad, topPad + usableH),
        end = Offset(leftPad + usableW, topPad + usableH),
        strokeWidth = 1.1.dp.toPx(),
    )
}

internal fun DrawScope.drawChartCrosshairAndDots(
    coords: List<Offset>,
    points: List<ChartPoint>,
    selectedIndex: Int?,
    hideDots: Boolean,
    minAlertDelta: Long,
    accentColor: Color,
    surfaceColor: Color,
    crosshairColor: Color,
    crosshairDashEffect: PathEffect,
    leftPad: Float,
    topPad: Float,
    usableW: Float,
    usableH: Float,
) {
    if (selectedIndex != null && selectedIndex in coords.indices) {
        val selPt = coords[selectedIndex]
        drawLine(
            color = crosshairColor,
            start = Offset(selPt.x, topPad),
            end = Offset(selPt.x, topPad + usableH),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = crosshairDashEffect,
        )
        drawLine(
            color = crosshairColor,
            start = Offset(leftPad, selPt.y),
            end = Offset(leftPad + usableW, selPt.y),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = crosshairDashEffect,
        )
    }

    if (hideDots) return

    val visibleDotsCount = coords.count { it.x in (leftPad - 8f)..(leftPad + usableW + 8f) }
    val denseMode = visibleDotsCount > 45
    coords.forEachIndexed { idx, pt ->
        if (pt.x < leftPad - 12f || pt.x > leftPad + usableW + 12f) return@forEachIndexed
        val item = points[idx]
        val isSelected = idx == selectedIndex
        val isSuddenSurge = !item.isPostZero && item.delta >= minAlertDelta
        val isImportant = isSelected ||
            idx == 0 ||
            idx == coords.lastIndex ||
            isSuddenSurge ||
            item.direction == ChangeDirection.DECREASED

        if (!denseMode || isImportant) {
            val dotColor = when {
                item.isLiveTail -> accentColor
                isSuddenSurge -> accentColor
                item.direction == ChangeDirection.INCREASED -> SignalEmerald
                item.direction == ChangeDirection.DECREASED -> SignalAmber
                item.direction == ChangeDirection.UNCHANGED -> GeminiSapphire
                else -> accentColor
            }

            if (isSelected || isSuddenSurge) {
                drawCircle(
                    color = dotColor.copy(alpha = if (isSelected) 0.30f else 0.20f),
                    radius = if (isSelected) 10.dp.toPx() else 7.5.dp.toPx(),
                    center = pt,
                )
            }

            val baseRadius = when {
                isSelected -> 5.5.dp.toPx()
                denseMode -> 2.8.dp.toPx()
                else -> 3.8.dp.toPx()
            }
            drawCircle(color = dotColor, radius = baseRadius, center = pt)
            drawCircle(color = surfaceColor, radius = (baseRadius * 0.45f), center = pt)
        }
    }
}

internal fun DrawScope.drawChartSelectionTooltip(
    selPt: Offset,
    layout: TextLayoutResult,
    accentColor: Color,
    tooltipBgColor: Color,
    leftPad: Float,
    topPad: Float,
    usableW: Float,
    usableH: Float,
) {
    if (selPt.x !in leftPad..(leftPad + usableW)) return
    val padH = 7.dp.toPx()
    val padV = 4.dp.toPx()
    val boxW = layout.size.width + padH * 2f
    val boxH = layout.size.height + padV * 2f
    val boxX = (selPt.x - boxW / 2f).coerceIn(
        leftPad + 4.dp.toPx(),
        (leftPad + usableW - boxW - 4.dp.toPx()).coerceAtLeast(leftPad + 4.dp.toPx()),
    )
    val boxY = if (selPt.y - boxH - 12.dp.toPx() >= topPad) {
        selPt.y - boxH - 12.dp.toPx()
    } else {
        (selPt.y + 12.dp.toPx()).coerceAtMost(
            (topPad + usableH - boxH - 2.dp.toPx()).coerceAtLeast(topPad)
        )
    }
    drawRoundRect(
        color = tooltipBgColor.copy(alpha = 0.94f),
        topLeft = Offset(boxX, boxY),
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawRoundRect(
        color = accentColor.copy(alpha = 0.65f),
        topLeft = Offset(boxX, boxY),
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        style = Stroke(width = 1.dp.toPx()),
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(boxX + padH, boxY + padV),
    )
}

internal fun DrawScope.drawChartYSelectionBadge(
    selY: Float,
    layout: TextLayoutResult,
    accentColor: Color,
    leftPad: Float,
    topPad: Float,
    usableH: Float,
) {
    if (selY !in topPad..(topPad + usableH)) return
    val padH = 2.5.dp.toPx()
    val padV = 1.5.dp.toPx()
    val pillW = layout.size.width + padH * 2f
    val pillH = layout.size.height + padV * 2f
    val pillX = (leftPad - pillW - 1.dp.toPx()).coerceAtLeast(0.5.dp.toPx())
    val pillY = (selY - pillH / 2f).coerceIn(
        topPad,
        (topPad + usableH - pillH).coerceAtLeast(topPad),
    )
    drawRoundRect(
        color = accentColor,
        topLeft = Offset(pillX, pillY),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(pillX + padH, pillY + padV),
    )
}
