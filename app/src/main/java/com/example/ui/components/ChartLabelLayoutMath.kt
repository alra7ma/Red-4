package com.example.ui.components

import java.util.Calendar
import java.util.TimeZone

/**
 * Computes non-overlapping left X positions for stacked X-axis labels aligned to vertical gridlines.
 * Returns `null` at an index only if the total combined label width physically exceeds the available span.
 */
fun computePackedAxisLabelPositions(
    tickXs: List<Float>,
    widths: List<Float>,
    leftBound: Float,
    rightBound: Float,
    minGap: Float,
): List<Float?> {
    val n = tickXs.size
    if (n == 0 || widths.size != n) return emptyList()
    if (n == 1) {
        val w = widths[0]
        return listOf(leftBound.coerceAtMost((rightBound - w).coerceAtLeast(leftBound)))
    }

    val totalRequired = widths.sum() + (n - 1) * minGap
    val availableSpan = (rightBound - leftBound).coerceAtLeast(0f)
    if (totalRequired <= availableSpan + 0.5f) {
        val positions = FloatArray(n)
        positions[0] = leftBound
        positions[n - 1] = (rightBound - widths[n - 1]).coerceAtLeast(leftBound)
        for (i in 1 until n - 1) {
            positions[i] = tickXs[i] - widths[i] * 0.5f
        }
        for (i in 1 until n - 1) {
            positions[i] = maxOf(positions[i], positions[i - 1] + widths[i - 1] + minGap)
        }
        for (i in (n - 2) downTo 1) {
            positions[i] = minOf(positions[i], positions[i + 1] - widths[i] - minGap)
        }
        return positions.map { it }
    }

    // Fallback when extreme font scaling prevents fitting all labels simultaneously
    val result = arrayOfNulls<Float>(n)
    val firstX = leftBound
    val lastX = (rightBound - widths[n - 1]).coerceAtLeast(leftBound)
    result[0] = firstX
    var lastRight = firstX + widths[0]
    val maxAllowedRight = lastX - minGap
    for (i in 1 until n - 1) {
        val candidate = (tickXs[i] - widths[i] * 0.5f).coerceIn(leftBound, rightBound - widths[i])
        if (candidate >= lastRight + minGap && candidate + widths[i] <= maxAllowedRight) {
            result[i] = candidate
            lastRight = candidate + widths[i]
        }
    }
    if (lastX >= lastRight + minGap) {
        result[n - 1] = lastX
    }
    return result.toList()
}

/**
 * Centers each X-axis label directly underneath its corresponding vertical gridline (`tickX`).
 * When all labels cannot fit simultaneously without overlapping, picks an evenly spaced subset
 * so every displayed label remains strictly centered under its own column without shifting.
 */
fun computeCenteredAxisLabelPositions(
    tickXs: List<Float>,
    widths: List<Float>,
    leftBound: Float,
    rightBound: Float,
    minGap: Float,
): List<Float?> {
    val n = tickXs.size
    if (n == 0 || widths.size != n) return emptyList()

    fun centeredLeft(i: Int): Float {
        val raw = tickXs[i] - widths[i] * 0.5f
        val maxLeft = (rightBound - widths[i]).coerceAtLeast(leftBound)
        return raw.coerceIn(leftBound, maxLeft)
    }

    val allCandidate = List(n) { i -> tickXs[i] - widths[i] * 0.5f }
    val allFitStrict = allCandidate.indices.all { i ->
        val left = allCandidate[i]
        val right = left + widths[i]
        val insideBounds = left >= leftBound - 0.5f && right <= rightBound + 0.5f
        val noOverlapPrev = i == 0 || left >= allCandidate[i - 1] + widths[i - 1] + minGap - 0.5f
        insideBounds && noOverlapPrev
    }
    if (allFitStrict) {
        return allCandidate
    }

    for (stride in 1..n) {
        val indices = (0 until n step stride).toMutableList()
        if (indices.last() != n - 1) {
            val lastIdx = n - 1
            val prevIdx = indices.last()
            val prevRight = centeredLeft(prevIdx) + widths[prevIdx]
            val lastLeft = centeredLeft(lastIdx)
            if (lastLeft >= prevRight + minGap) {
                indices.add(lastIdx)
            } else if (indices.size > 1) {
                val prevPrevIdx = indices[indices.size - 2]
                if (lastLeft >= centeredLeft(prevPrevIdx) + widths[prevPrevIdx] + minGap) {
                    indices[indices.lastIndex] = lastIdx
                }
            }
        }
        val result = arrayOfNulls<Float>(n)
        var fits = true
        var prevRight = Float.NEGATIVE_INFINITY
        for (idx in indices) {
            val left = centeredLeft(idx)
            if (idx != indices.first() && left < prevRight + minGap) {
                fits = false
                break
            }
            result[idx] = left
            prevRight = left + widths[idx]
        }
        if (fits) {
            return result.toList()
        }
    }

    return List(n) { i -> if (i == 0) centeredLeft(0) else null }
}

/**
 * Returns every local midnight (00:00:00.000) timestamp strictly within [startMs, endMs].
 */
fun computeMidnightTimestampsInRange(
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
    val midnights = mutableListOf<Long>()
    while (cal.timeInMillis <= endMs && midnights.size <= 366) {
        midnights += cal.timeInMillis
        cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    return midnights
}
