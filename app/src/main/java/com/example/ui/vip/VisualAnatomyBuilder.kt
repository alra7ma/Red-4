package com.example.ui.vip

import com.example.vip.AnalyzedNumber
import com.example.vip.PatternId
import com.example.vip.ReferenceUnitCategory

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
