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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
import com.example.vip.VIP_NUMBER_FONT_SCALE_DEFAULT
import com.example.vip.normalizeVipNumberFontScale

/**
 * Shared scale multiplier (0.85f..1.30f) for all VIP phone number anatomy rows
 * across Registry, Stats, Families, and Vault tabs.
 */
val LocalVipNumberFontScale = compositionLocalOf { VIP_NUMBER_FONT_SCALE_DEFAULT }

internal fun computeVaryingDigitIndices(numbers: List<String>): Set<Int> {
    if (numbers.size < 2) return emptySet()
    val targetLen = numbers.first().length
    if (targetLen == 0 || numbers.any { it.length != targetLen }) return emptySet()
    return buildSet {
        for (idx in 0 until targetLen) {
            val firstChar = numbers[0][idx]
            if (numbers.any { it[idx] != firstChar }) {
                add(idx)
            }
        }
    }
}

enum class AnatomyTone {
    PREFIX,
    GOLD,
    VIOLET,
    EMERALD,
    CYAN,
    NEUTRAL,
}

data class AnatomySegment(
    val text: String,
    val label: String,
    val tone: AnatomyTone,
)

object VisualAnatomyBuilder {

    fun buildSegments(item: AnalyzedNumber): List<AnatomySegment> {
        val part = item.bestPartition
        if (part != null) {
            return part.units.map { unit ->
                val (label, tone) = when (unit.category) {
                    ReferenceUnitCategory.SPECIAL -> "بادئة" to AnatomyTone.PREFIX
                    ReferenceUnitCategory.SEXTUPLE -> "سداسي" to AnatomyTone.GOLD
                    ReferenceUnitCategory.QUINT -> "خماسي" to AnatomyTone.GOLD
                    ReferenceUnitCategory.QUAD -> "رباعي" to AnatomyTone.VIOLET
                    ReferenceUnitCategory.TRIPLE -> "ثلاثي" to AnatomyTone.EMERALD
                    ReferenceUnitCategory.DOUBLE -> "ثنائي" to AnatomyTone.CYAN
                    ReferenceUnitCategory.SINGLE -> "آحاد" to AnatomyTone.NEUTRAL
                }
                AnatomySegment(text = unit.code, label = label, tone = tone)
            }
        }

        val s = item.number
        val pat = item.matchedPatterns.firstOrNull()
        if (s.length == 11 && pat != null) {
            return when (pat) {
                PatternId.PATTERN_4 -> listOf(
                    AnatomySegment(s.substring(0, 3), "بادئة", AnatomyTone.PREFIX),
                    AnatomySegment(s.substring(3, 5), "AA", AnatomyTone.GOLD),
                    AnatomySegment(s.substring(5, 7), "BB", AnatomyTone.EMERALD),
                    AnatomySegment(s.substring(7, 9), "CC", AnatomyTone.VIOLET),
                    AnatomySegment(s.substring(9, 11), "DD", AnatomyTone.CYAN),
                )
                PatternId.PATTERN_3 -> listOf(
                    AnatomySegment(s.substring(0, 3), "بادئة", AnatomyTone.PREFIX),
                    AnatomySegment(s.substring(3, 5), "AB", AnatomyTone.GOLD),
                    AnatomySegment(s.substring(5, 7), "AB", AnatomyTone.GOLD),
                    AnatomySegment(s.substring(7, 9), "CD", AnatomyTone.EMERALD),
                    AnatomySegment(s.substring(9, 11), "CD", AnatomyTone.EMERALD),
                )
                PatternId.PATTERN_2 -> listOf(
                    AnatomySegment(s.substring(0, 3), "بادئة", AnatomyTone.PREFIX),
                    AnatomySegment(s.substring(3, 7), "ABCD", AnatomyTone.GOLD),
                    AnatomySegment(s.substring(7, 11), "ABCD", AnatomyTone.GOLD),
                )
                PatternId.PATTERN_5 -> listOf(
                    AnatomySegment(s.substring(0, 3), "بادئة", AnatomyTone.PREFIX),
                    AnatomySegment(s.substring(3, 7), "مرآة ↗", AnatomyTone.VIOLET),
                    AnatomySegment(s.substring(7, 11), "↙ مرآة", AnatomyTone.CYAN),
                )
                PatternId.PATTERN_6 -> listOf(
                    AnatomySegment(s.substring(0, 3), "بادئة", AnatomyTone.PREFIX),
                    AnatomySegment(s.substring(3, 8), "تناظر", AnatomyTone.GOLD),
                    AnatomySegment(s.substring(8, 11), "ختام", AnatomyTone.PREFIX),
                )
                PatternId.PATTERN_1 -> listOf(
                    AnatomySegment(s.substring(0, 6), "ستي", AnatomyTone.GOLD),
                    AnatomySegment(s.substring(6, 11), "متغير", AnatomyTone.NEUTRAL),
                )
                PatternId.PATTERN_7 -> {
                    val has5Asc = s[6].code + 1 == s[7].code &&
                        s[7].code + 1 == s[8].code &&
                        s[8].code + 1 == s[9].code &&
                        s[9].code + 1 == s[10].code
                    if (has5Asc) {
                        listOf(
                            AnatomySegment(s.substring(0, 3), "بادئة", AnatomyTone.PREFIX),
                            AnatomySegment(s.substring(3, 6), "وسط", AnatomyTone.NEUTRAL),
                            AnatomySegment(s.substring(6, 11), "تصاعدي", AnatomyTone.EMERALD),
                        )
                    } else {
                        listOf(
                            AnatomySegment(s.substring(0, 3), "بادئة", AnatomyTone.PREFIX),
                            AnatomySegment(s.substring(3, 7), "وسط", AnatomyTone.NEUTRAL),
                            AnatomySegment(s.substring(7, 11), "تصاعدي", AnatomyTone.EMERALD),
                        )
                    }
                }
            }
        }

        return if (s.length == 11) {
            listOf(AnatomySegment(s.substring(0, 3), "بادئة", AnatomyTone.PREFIX)) +
                segmentTailDigits(s.substring(3, 11))
        } else {
            listOf(AnatomySegment(s, "رقم", AnatomyTone.NEUTRAL))
        }
    }

    private fun segmentTailDigits(tail: String): List<AnatomySegment> {
        val result = mutableListOf<AnatomySegment>()
        var i = 0
        while (i < tail.length) {
            var runEnd = i + 1
            while (runEnd < tail.length && tail[runEnd] == tail[i]) {
                runEnd++
            }
            val runLen = runEnd - i
            if (runLen >= 2) {
                val (label, tone) = when {
                    runLen >= 5 -> "خماسي" to AnatomyTone.GOLD
                    runLen == 4 -> "رباعي" to AnatomyTone.VIOLET
                    runLen == 3 -> "ثلاثي" to AnatomyTone.EMERALD
                    else -> "ثنائي" to AnatomyTone.CYAN
                }
                result.add(AnatomySegment(tail.substring(i, runEnd), label, tone))
                i = runEnd
            } else {
                var nonRunEnd = i + 1
                while (nonRunEnd < tail.length) {
                    val nextSame = nonRunEnd + 1 < tail.length && tail[nonRunEnd] == tail[nonRunEnd + 1]
                    if (nextSame) break
                    nonRunEnd++
                }
                val chunk = tail.substring(i, nonRunEnd)
                var j = 0
                while (j < chunk.length) {
                    val take = if (chunk.length - j >= 2) 2 else 1
                    result.add(
                        AnatomySegment(
                            text = chunk.substring(j, j + take),
                            label = if (take == 1) "آحاد" else "ثنائي",
                            tone = AnatomyTone.NEUTRAL,
                        ),
                    )
                    j += take
                }
                i = nonRunEnd
            }
        }
        return result
    }
}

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
    fontScaleOverride: Float? = null,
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
    val scale = normalizeVipNumberFontScale(fontScaleOverride ?: LocalVipNumberFontScale.current)
    val baseFontSize = if (compact) 13f else 15f
    val fontSize: TextUnit = (baseFontSize * scale).sp
    val chipHorizontalPadding = ((if (compact) 3f else 6f) * (0.85f + 0.15f * scale)).dp
    val chipVerticalPadding = ((if (compact) 2.5f else 3f) * (0.85f + 0.15f * scale)).dp
    val chipSpacing = ((if (compact) 1.5f else 3f) * (0.85f + 0.15f * scale)).dp
    val letterSpacing: TextUnit = if (compact) 0.sp else 0.6.sp
    val cornerRadius = (if (compact) 6.dp else 7.dp)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        if (compact) {
            Row(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(chipSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                segments.forEachIndexed { idx, seg ->
                    val (start, end) = segmentRanges[idx]
                    val localHighlighted = if (highlightedDigitIndices.isEmpty()) {
                        emptySet()
                    } else {
                        highlightedDigitIndices
                            .asSequence()
                            .filter { it in start until end }
                            .map { it - start }
                            .toSet()
                    }
                    AnatomySegmentChip(
                        seg = seg,
                        horizontalPadding = chipHorizontalPadding,
                        verticalPadding = chipVerticalPadding,
                        fontSize = fontSize,
                        letterSpacing = letterSpacing,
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
        } else {
            FlowRow(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(chipSpacing),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                segments.forEachIndexed { idx, seg ->
                    val (start, end) = segmentRanges[idx]
                    val localHighlighted = if (highlightedDigitIndices.isEmpty()) {
                        emptySet()
                    } else {
                        highlightedDigitIndices
                            .asSequence()
                            .filter { it in start until end }
                            .map { it - start }
                            .toSet()
                    }
                    AnatomySegmentChip(
                        seg = seg,
                        horizontalPadding = chipHorizontalPadding,
                        verticalPadding = chipVerticalPadding,
                        fontSize = fontSize,
                        letterSpacing = letterSpacing,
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
    }
}

@Composable
private fun AnatomySegmentChip(
    seg: AnatomySegment,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    verticalPadding: androidx.compose.ui.unit.Dp,
    fontSize: TextUnit,
    letterSpacing: TextUnit,
    cornerRadius: androidx.compose.ui.unit.Dp = 7.dp,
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
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = fontSize,
                        letterSpacing = letterSpacing,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            } else {
                Text(
                    text = seg.text,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = if (isStepHighlighted) FontWeight.Black else FontWeight.ExtraBold,
                        fontSize = fontSize,
                        letterSpacing = letterSpacing,
                    ),
                    color = if (isStepHighlighted) accent else baseFg,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
