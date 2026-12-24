package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalOledProMode
import com.example.vip.AnalyzedNumber
import com.example.vip.PatternId
import com.example.vip.ReferenceUnitCategory

private const val COMPACT_MIN_FONT_SP = 11f
private const val COMPACT_MAX_FONT_SP = 26f
private const val COMPACT_FONT_STEP_SP = 0.5f

@Composable
private fun anatomyColors(tone: AnatomyTone): Pair<Color, Color> {
    val isDark = LocalIsDarkTheme.current
    val isOled = LocalOledProMode.current
    val bgAlpha = if (isOled) 0.20f else if (isDark) 0.18f else 0.12f

    return when (tone) {
        AnatomyTone.PREFIX -> {
            val fg = if (isDark) VipColors.AnatomyPrefixDark else VipColors.AnatomyPrefixLight
            fg to fg.copy(alpha = bgAlpha)
        }
        AnatomyTone.GOLD -> {
            val fg = if (isDark) VipColors.AnatomyGoldDark else VipColors.AnatomyGoldLight
            fg to fg.copy(alpha = bgAlpha)
        }
        AnatomyTone.VIOLET -> {
            val fg = if (isDark) VipColors.AnatomyVioletDark else VipColors.AnatomyVioletLight
            fg to fg.copy(alpha = bgAlpha)
        }
        AnatomyTone.EMERALD -> {
            val fg = if (isDark) VipColors.AnatomyEmeraldDark else VipColors.AnatomyEmeraldLight
            fg to fg.copy(alpha = bgAlpha)
        }
        AnatomyTone.CYAN -> {
            val fg = if (isDark) VipColors.AnatomyCyanDark else VipColors.AnatomyCyanLight
            fg to fg.copy(alpha = bgAlpha)
        }
        AnatomyTone.NEUTRAL -> {
            val fg = MaterialTheme.colorScheme.onSurfaceVariant
            fg to MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isOled) 0.65f else 0.55f)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualNumberAnatomyRow(
    item: AnalyzedNumber,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    highlightedDigitIndices: Set<Int> = emptySet(),
) {
    val segments = remember(item) { VisualAnatomyBuilder.buildSegments(item) }
    val segmentRanges = remember(segments, item.number) {
        var cursor = 0
        segments.map { seg ->
            val start = cursor
            val end = start + seg.text.length
            cursor = end
            start to end
        }
    }
    val localHighlightedBySeg = remember(segments, segmentRanges, highlightedDigitIndices) {
        segments.indices.map { idx ->
            if (highlightedDigitIndices.isEmpty()) {
                emptySet()
            } else {
                val (start, end) = segmentRanges[idx]
                highlightedDigitIndices
                    .asSequence()
                    .filter { it in start until end }
                    .map { it - start }
                    .toSet()
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        if (compact) {
            val chipHorizontalPadding = 2.dp
            val chipVerticalPadding = 2.dp
            val chipSpacing = 1.5.dp
            val cornerRadius = 5.5.dp
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val baseTextStyle = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            )

            var availableWidthPx by remember { mutableIntStateOf(0) }
            val fittedFontSp = remember(
                segments,
                localHighlightedBySeg,
                availableWidthPx,
                density.density,
                density.fontScale,
            ) {
                val availablePx = availableWidthPx.toFloat()
                if (availablePx <= 0f) {
                    15f
                } else {
                    val spacingPx = with(density) { chipSpacing.toPx() } *
                        (segments.size - 1).coerceAtLeast(0)
                    val padPerChipPx = with(density) { (chipHorizontalPadding * 2).toPx() }
                    val borderPxSum = segments.indices.sumOf { idx ->
                        val isHighlighted = localHighlightedBySeg[idx].isNotEmpty()
                        val strokeDp = if (isHighlighted) 1.35.dp else 0.75.dp
                        with(density) { (strokeDp * 2).toPx() }.toDouble()
                    }.toFloat()
                    val safetyPx = with(density) { (2.dp + (0.5.dp * segments.size)).toPx() }
                    val maxDigitsWidthPx = (availablePx - spacingPx - padPerChipPx * segments.size - borderPxSum - safetyPx)
                        .coerceAtLeast(0f)

                    if (maxDigitsWidthPx <= 0f) {
                        COMPACT_MIN_FONT_SP
                    } else {
                        // Measure exact glyph width at a reference size (JetBrains Mono scales linearly)
                        val refSizeSp = 20f
                        val refStyle = baseTextStyle.copy(
                            fontSize = refSizeSp.sp,
                            lineHeight = (refSizeSp * 1.15f).sp,
                        )
                        val refDigitsWidthPx = segments.sumOf { seg ->
                            textMeasurer.measure(
                                text = seg.text,
                                style = refStyle,
                                maxLines = 1,
                                softWrap = false,
                                constraints = Constraints(),
                            ).size.width
                        }.toFloat()

                        if (refDigitsWidthPx <= 0f) {
                            15f
                        } else {
                            val idealSp = (refSizeSp * (maxDigitsWidthPx / refDigitsWidthPx))
                                .coerceIn(COMPACT_MIN_FONT_SP, COMPACT_MAX_FONT_SP)
                            val stepped = kotlin.math.floor(idealSp / COMPACT_FONT_STEP_SP) * COMPACT_FONT_STEP_SP

                            // Confirm final measured width never exceeds maxDigitsWidthPx
                            var candidate = stepped.coerceAtLeast(COMPACT_MIN_FONT_SP)
                            while (candidate > COMPACT_MIN_FONT_SP) {
                                val candidateStyle = baseTextStyle.copy(
                                    fontSize = candidate.sp,
                                    lineHeight = (candidate * 1.15f).sp,
                                )
                                val measuredTotal = segments.sumOf { seg ->
                                    textMeasurer.measure(
                                        text = seg.text,
                                        style = candidateStyle,
                                        maxLines = 1,
                                        softWrap = false,
                                        constraints = Constraints(),
                                    ).size.width
                                }.toFloat()
                                if (measuredTotal <= maxDigitsWidthPx) break
                                candidate = (candidate - COMPACT_FONT_STEP_SP).coerceAtLeast(COMPACT_MIN_FONT_SP)
                            }
                            candidate
                        }
                    }
                }
            }
            val fontSize = fittedFontSp.sp
            val lineHeight = (fittedFontSp * 1.12f).sp

            Box(
                modifier = modifier.onSizeChanged { size ->
                    if (size.width > 0 && size.width != availableWidthPx) {
                        availableWidthPx = size.width
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(chipSpacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    segments.forEachIndexed { idx, seg ->
                        val localHighlighted = localHighlightedBySeg[idx]
                        AnatomySegmentChip(
                            seg = seg,
                            horizontalPadding = chipHorizontalPadding,
                            verticalPadding = chipVerticalPadding,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            letterSpacing = 0.sp,
                            cornerRadius = cornerRadius,
                            localHighlightedIndices = localHighlighted,
                            chipTestTag = if (localHighlighted.isNotEmpty()) {
                                "anatomy_step_chip_${item.number}_$idx"
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        } else {
            val fontSize = 15.sp
            val lineHeight = 18.sp
            FlowRow(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                segments.forEachIndexed { idx, seg ->
                    val localHighlighted = localHighlightedBySeg[idx]
                    AnatomySegmentChip(
                        seg = seg,
                        horizontalPadding = 6.dp,
                        verticalPadding = 3.dp,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        letterSpacing = 0.6.sp,
                        cornerRadius = 7.dp,
                        localHighlightedIndices = localHighlighted,
                        chipTestTag = if (localHighlighted.isNotEmpty()) {
                            "anatomy_step_chip_${item.number}_$idx"
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AnatomySegmentChip(
    seg: AnatomySegment,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    letterSpacing: TextUnit,
    cornerRadius: Dp = 7.dp,
    localHighlightedIndices: Set<Int> = emptySet(),
    chipTestTag: String? = null,
) {
    val isDark = LocalIsDarkTheme.current
    val isOled = LocalOledProMode.current
    val isStepHighlighted = localHighlightedIndices.isNotEmpty()
    val (baseFg, baseBg) = anatomyColors(seg.tone)
    val accent = if (isDark) VipColors.AnatomyStepAccentDark else VipColors.AnatomyStepAccentLight
    val chipShape = RoundedCornerShape(cornerRadius)
    val borderStroke = if (isStepHighlighted) {
        BorderStroke(1.35.dp, accent.copy(alpha = if (isDark) 0.90f else 0.85f))
    } else {
        BorderStroke(0.75.dp, baseFg.copy(alpha = 0.35f))
    }
    val containerColor = if (isStepHighlighted) Color.Transparent else baseBg
    val topGradAlpha = when {
        isOled -> 0.30f
        isDark -> 0.26f
        else -> 0.20f
    }
    val bottomGradAlpha = when {
        isOled -> 0.14f
        isDark -> 0.12f
        else -> 0.09f
    }

    val chipModifier = Modifier
        .then(
            if (chipTestTag != null) {
                Modifier.testTag(chipTestTag)
            } else {
                Modifier
            },
        )
        .then(
            if (isStepHighlighted) {
                Modifier
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = topGradAlpha),
                                accent.copy(alpha = bottomGradAlpha),
                            ),
                        ),
                        shape = chipShape,
                    )
                    .drawBehind {
                        // Delicate bottom architectural bar aligned flush inside the chip edge
                        // so the text baseline stays identical to neighboring chips.
                        val barHeight = 2.dp.toPx()
                        val insetX = 3.5.dp.toPx().coerceAtMost(size.width * 0.2f)
                        val barWidth = (size.width - insetX * 2f).coerceAtLeast(2f)
                        drawRoundRect(
                            color = accent.copy(alpha = if (isDark) 0.95f else 0.90f),
                            topLeft = Offset(x = insetX, y = size.height - barHeight - 0.8.dp.toPx()),
                            size = Size(width = barWidth, height = barHeight),
                            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
                        )
                    }
            } else {
                Modifier
            },
        )

    val textStyle: TextStyle = MaterialTheme.typography.titleMedium.copy(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = if (isStepHighlighted) FontWeight.Black else FontWeight.ExtraBold,
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    Surface(
        shape = chipShape,
        color = containerColor,
        border = borderStroke,
        modifier = chipModifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        ) {
            if (isStepHighlighted && localHighlightedIndices.size < seg.text.length) {
                val annotated = remember(seg.text, localHighlightedIndices, accent, isDark) {
                    val softSibling = accent.copy(alpha = if (isDark) 0.72f else 0.68f)
                    buildAnnotatedString {
                        seg.text.forEachIndexed { charIdx, ch ->
                            val isVarying = charIdx in localHighlightedIndices
                            pushStyle(
                                SpanStyle(
                                    color = if (isVarying) accent else softSibling,
                                    fontWeight = if (isVarying) FontWeight.Black else FontWeight.SemiBold,
                                ),
                            )
                            append(ch)
                            pop()
                        }
                    }
                }
                Text(
                    text = annotated,
                    style = textStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            } else {
                Text(
                    text = seg.text,
                    style = textStyle,
                    color = if (isStepHighlighted) accent else baseFg,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
