package com.example

import com.example.data.MonitorRepository
import com.example.data.local.MonitorSnapshotEntity
import com.example.model.ChangeDirection
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.ui.components.ChartTimeWindow
import com.example.ui.components.CustomChartFilter
import com.example.ui.components.CustomChartFilterUnit
import com.example.ui.components.computeAdaptiveXAxisColumnCount
import com.example.ui.components.computeCenteredAxisLabelPositions
import com.example.ui.components.computePackedAxisLabelPositions
import com.example.data.web.VodafoneReserveScript
import com.example.ui.components.computeTelemetryChartPointsCount
import com.example.ui.screens.HistoryDayPeriod
import com.example.ui.screens.groupSnapshotsByDayAndPeriod
import com.example.ui.screens.isSameManualOrProgrammaticNumber
import com.example.ui.screens.normalizeManualReserveDigits
import com.example.ui.screens.resolveManualReserveDebounceMs
import com.example.ui.screens.shouldResumeFromSelectedArea
import com.example.ui.screens.shouldStartManualReserve
import com.example.util.HourlyBackupScheduler
import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun chartPointsCount_matchesValidSnapshotsAndOptionalLiveTail() {
    val baseTime = 1_700_000_000_000L
    val snapshots = listOf(
      MonitorSnapshotEntity(
        id = 1L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = baseTime,
        previousCount = null,
        currentCount = 100L,
        delta = 0L,
        direction = ChangeDirection.BASELINE,
        rawCounterText = "100",
        extractionSource = "DOM",
      ),
      MonitorSnapshotEntity(
        id = 2L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = baseTime + 10_000L,
        previousCount = 100L,
        currentCount = null,
        delta = 0L,
        direction = ChangeDirection.ERROR,
        rawCounterText = "",
        extractionSource = "WEBVIEW",
      ),
      MonitorSnapshotEntity(
        id = 3L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = baseTime + 20_000L,
        previousCount = 100L,
        currentCount = 115L,
        delta = 15L,
        direction = ChangeDirection.INCREASED,
        rawCounterText = "115",
        extractionSource = "DOM",
      ),
    )

    assertEquals(
      2,
      computeTelemetryChartPointsCount(
        points = snapshots,
        lastKnownCount = 115L,
        lastCheckTimestampMs = baseTime + 21_000L,
        window = ChartTimeWindow.ALL,
      )
    )
    assertEquals(
      3,
      computeTelemetryChartPointsCount(
        points = snapshots,
        lastKnownCount = 115L,
        lastCheckTimestampMs = baseTime + 30_000L,
        window = ChartTimeWindow.ALL,
      )
    )
  }

  @Test
  fun chartPointsCount_excludesZeroSnapshotsAndZeroLiveTail() {
    val baseTime = 1_700_000_000_000L
    val snapshots = listOf(
      MonitorSnapshotEntity(
        id = 1L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = baseTime,
        previousCount = null,
        currentCount = 0L,
        delta = 0L,
        direction = ChangeDirection.BASELINE,
        rawCounterText = "0",
        extractionSource = "DOM",
      ),
      MonitorSnapshotEntity(
        id = 2L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = baseTime + 10_000L,
        previousCount = null,
        currentCount = 140L,
        delta = 0L,
        direction = ChangeDirection.BASELINE,
        rawCounterText = "140",
        extractionSource = "DOM",
      ),
    )

    assertEquals(
      1,
      computeTelemetryChartPointsCount(
        points = snapshots,
        lastKnownCount = 0L,
        lastCheckTimestampMs = baseTime + 20_000L,
        window = ChartTimeWindow.ALL,
      )
    )
  }

  @Test
  fun chartPointsCount_supportsCustomDaysHoursAndReadings() {
    val nowMs = 1_700_000_000_000L
    val hourMs = 3_600_000L
    val dayMs = 24L * hourMs
    val snapshots = listOf(
      MonitorSnapshotEntity(
        id = 1L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = nowMs - 5L * dayMs,
        previousCount = null,
        currentCount = 100L,
        delta = 0L,
        direction = ChangeDirection.BASELINE,
        rawCounterText = "100",
        extractionSource = "DOM",
      ),
      MonitorSnapshotEntity(
        id = 2L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = nowMs - 2L * dayMs,
        previousCount = 100L,
        currentCount = 120L,
        delta = 20L,
        direction = ChangeDirection.INCREASED,
        rawCounterText = "120",
        extractionSource = "DOM",
      ),
      MonitorSnapshotEntity(
        id = 3L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = nowMs - 5L * hourMs,
        previousCount = 120L,
        currentCount = 135L,
        delta = 15L,
        direction = ChangeDirection.INCREASED,
        rawCounterText = "135",
        extractionSource = "DOM",
      ),
      MonitorSnapshotEntity(
        id = 4L,
        monitorPreset = MonitorPreset.VODAFONE_RED,
        counterKey = "VODAFONE_RED",
        timestampMs = nowMs - 1L * hourMs,
        previousCount = 135L,
        currentCount = 150L,
        delta = 15L,
        direction = ChangeDirection.INCREASED,
        rawCounterText = "150",
        extractionSource = "DOM",
      ),
    )

    // Custom 3 days includes snapshot 2,3,4 + anchor 1 = 4
    assertEquals(
      4,
      computeTelemetryChartPointsCount(
        points = snapshots,
        window = ChartTimeWindow.CUSTOM,
        customFilter = CustomChartFilter(CustomChartFilterUnit.DAYS, 3),
        nowMs = nowMs,
      )
    )
    // Custom 1 large increase starts at snapshot 4 (1 point)
    assertEquals(
      1,
      computeTelemetryChartPointsCount(
        points = snapshots,
        window = ChartTimeWindow.CUSTOM,
        customFilter = CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 1),
        nowMs = nowMs,
      )
    )
    // Custom 2 large increases starts at snapshot 3 (2 points: 3, 4)
    assertEquals(
      2,
      computeTelemetryChartPointsCount(
        points = snapshots,
        window = ChartTimeWindow.CUSTOM,
        customFilter = CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 2),
        nowMs = nowMs,
      )
    )
    // Custom 3 large increases starts at snapshot 2 (3 points: 2, 3, 4)
    assertEquals(
      3,
      computeTelemetryChartPointsCount(
        points = snapshots,
        window = ChartTimeWindow.CUSTOM,
        customFilter = CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 3),
        nowMs = nowMs,
      )
    )
    // Requesting more large increases than available returns all snapshots (4)
    assertEquals(
      4,
      computeTelemetryChartPointsCount(
        points = snapshots,
        window = ChartTimeWindow.CUSTOM,
        customFilter = CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 4),
        nowMs = nowMs,
      )
    )
    // Custom 3 readings with live tail keeps total readings = 3
    assertEquals(
      3,
      computeTelemetryChartPointsCount(
        points = snapshots,
        lastKnownCount = 155L,
        lastCheckTimestampMs = nowMs,
        window = ChartTimeWindow.CUSTOM,
        customFilter = CustomChartFilter(CustomChartFilterUnit.READINGS, 3),
        nowMs = nowMs,
      )
    )
    // Verify exact preset choices requested for custom filter
    assertEquals(listOf(1, 2, 3, 5, 7, 10, 15, 20), CustomChartFilterUnit.DAYS.presets)
    assertEquals((1..10).toList(), CustomChartFilterUnit.LARGE_INCREASES.presets)
    assertEquals(
      listOf(5, 10, 20, 50, 100, 150, 250, 500, 750, 1000),
      CustomChartFilterUnit.READINGS.presets,
    )
    assertEquals("يوم واحد", CustomChartFilter(CustomChartFilterUnit.DAYS, 1).formatValueUnit())
    assertEquals("زيادة واحدة", CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 1).formatValueUnit())
    assertEquals("زيادتان", CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 2).formatValueUnit())
    assertEquals("3 زيادات", CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 3).formatValueUnit())
    assertEquals(100, CustomChartFilterUnit.LARGE_INCREASES.maxValue)
    assertEquals(25, CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 25).clamped().value)
    assertEquals("25 زيادة", CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 25).formatValueUnit())
    assertEquals(100, CustomChartFilter(CustomChartFilterUnit.LARGE_INCREASES, 150).clamped().value)
  }

  @Test
  fun packedAxisLabelPositions_keepsAllSixLabelsNonOverlapping() {
    val left = 40f
    val usable = 220f
    val tickXs = listOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f).map { left + it * usable }
    val widths = List(6) { 32f }
    val positions = computePackedAxisLabelPositions(
      tickXs = tickXs,
      widths = widths,
      leftBound = left,
      rightBound = left + usable + 6f,
      minGap = 2f,
    )

    assertEquals(6, positions.size)
    assertTrue(positions.all { it != null })
    for (i in 0 until 5) {
      val cur = positions[i]!!
      val next = positions[i + 1]!!
      assertTrue("Label $i overlaps next", cur + widths[i] + 2f <= next + 0.01f)
    }
  }

  @Test
  fun packedAxisLabelPositions_keepsAllEightLabelsNonOverlapping() {
    val left = 40f
    val usable = 230f
    val tickXs = List(8) { it / 7f }.map { left + it * usable }
    val widths = List(8) { 24f }
    val positions = computePackedAxisLabelPositions(
      tickXs = tickXs,
      widths = widths,
      leftBound = left,
      rightBound = left + usable + 6f,
      minGap = 2f,
    )

    assertEquals(8, positions.size)
    assertTrue(positions.all { it != null })
    for (i in 0 until 7) {
      val cur = positions[i]!!
      val next = positions[i + 1]!!
      assertTrue("Label $i overlaps next", cur + widths[i] + 2f <= next + 0.01f)
    }
  }

  @Test
  fun adaptiveXAxisColumnCount_rangesFromSixToTwelve() {
    val hourMs = 3_600_000L
    assertEquals(6, computeAdaptiveXAxisColumnCount(2L * hourMs))
    assertEquals(6, computeAdaptiveXAxisColumnCount(6L * hourMs))
    assertEquals(7, computeAdaptiveXAxisColumnCount(10L * hourMs))
    assertEquals(8, computeAdaptiveXAxisColumnCount(24L * hourMs))
    assertEquals(9, computeAdaptiveXAxisColumnCount(36L * hourMs))
    assertEquals(10, computeAdaptiveXAxisColumnCount(72L * hourMs))
    assertEquals(11, computeAdaptiveXAxisColumnCount(120L * hourMs))
    assertEquals(12, computeAdaptiveXAxisColumnCount(240L * hourMs))
  }

  @Test
  fun centeredAxisLabelPositions_centersDirectlyUnderColumns() {
    val tickXs = List(6) { 50f + it * 50f }
    val widths = List(6) { 28f }
    val positions = computeCenteredAxisLabelPositions(
      tickXs = tickXs,
      widths = widths,
      leftBound = 30f,
      rightBound = 320f,
      minGap = 2.5f,
    )
    assertEquals(6, positions.size)
    assertTrue(positions.all { it != null })
    for (i in tickXs.indices) {
      val center = positions[i]!! + widths[i] * 0.5f
      assertEquals("Column $i center mismatch", tickXs[i], center, 0.01f)
    }

    // Tight 12-column case: only non-overlapping subset shown, every shown label strictly centered
    val tightTicks = List(12) { 40f + it * 24f }
    val tightWidths = List(12) { 26f }
    val tightPositions = computeCenteredAxisLabelPositions(
      tickXs = tightTicks,
      widths = tightWidths,
      leftBound = 25f,
      rightBound = 320f,
      minGap = 2.5f,
    )
    val shownIndices = tightPositions.indices.filter { tightPositions[it] != null }
    assertTrue(shownIndices.size >= 4)
    for (i in shownIndices) {
      val center = tightPositions[i]!! + tightWidths[i] * 0.5f
      assertEquals("Tight column $i center mismatch", tightTicks[i], center, 0.01f)
    }
    for (j in 0 until shownIndices.lastIndex) {
      val cur = shownIndices[j]
      val next = shownIndices[j + 1]
      assertTrue(tightPositions[cur]!! + tightWidths[cur] + 2.5f <= tightPositions[next]!! + 0.01f)
    }
  }

  @Test
  fun chartTimeWindows_containAllLast24hCustomAndSinceLastSurge() {
    assertEquals(
      listOf(
        ChartTimeWindow.ALL,
        ChartTimeWindow.ALL_INCLUDING_DELETED,
        ChartTimeWindow.LAST_24H,
        ChartTimeWindow.CUSTOM,
        ChartTimeWindow.SINCE_LAST_SURGE,
      ),
      ChartTimeWindow.entries,
    )
  }

  @Test
  fun sinceLastSurge_ignoresSmallIncreasesAndStartsAtLastSuddenSurgeReading() {
    val base = 1_700_000_000_000L
    fun snap(id: Long, prev: Long?, count: Long, delta: Long, dir: ChangeDirection) = MonitorSnapshotEntity(
      id = id,
      monitorPreset = MonitorPreset.VODAFONE_RED,
      counterKey = MonitorTarget.KEY_RED,
      timestampMs = base + id * 60_000L,
      previousCount = prev,
      currentCount = count,
      delta = delta,
      direction = dir,
      rawCounterText = count.toString(),
      extractionSource = "JS",
    )

    val snapshots = listOf(
      snap(1L, null, 100L, 0L, ChangeDirection.BASELINE),
      snap(2L, 100L, 90L, -10L, ChangeDirection.DECREASED),
      snap(3L, 90L, 115L, 25L, ChangeDirection.INCREASED),   // earlier sudden surge
      snap(4L, 115L, 108L, -7L, ChangeDirection.DECREASED),  // pre-surge reading (excluded!)
      snap(5L, 108L, 128L, 20L, ChangeDirection.INCREASED),  // last sudden surge (>= 10)
      snap(6L, 128L, 124L, -4L, ChangeDirection.DECREASED),
      snap(7L, 124L, 129L, 5L, ChangeDirection.INCREASED),   // small increase (must be ignored!)
      snap(8L, 129L, 120L, -9L, ChangeDirection.DECREASED),
    )

    // Expect snapshots 5, 6, 7, 8 (4 points — first reading is the high post-surge value)
    assertEquals(
      4,
      computeTelemetryChartPointsCount(
        points = snapshots,
        window = ChartTimeWindow.SINCE_LAST_SURGE,
        minAlertDelta = 10L,
      ),
    )

    val onlySmallIncreases = listOf(
      snap(1L, null, 100L, 0L, ChangeDirection.BASELINE),
      snap(2L, 100L, 104L, 4L, ChangeDirection.INCREASED),
      snap(3L, 104L, 109L, 5L, ChangeDirection.INCREASED),
      snap(4L, 109L, 105L, -4L, ChangeDirection.DECREASED),
    )
    assertEquals(
      4,
      computeTelemetryChartPointsCount(
        points = onlySmallIncreases,
        window = ChartTimeWindow.SINCE_LAST_SURGE,
        minAlertDelta = 10L,
      ),
    )
  }

  @Test
  fun computeActiveCounterMetrics_tracksDecreasesSinceLastSuddenIncrease() {
    val base = 1_700_000_000_000L
    fun snap(id: Long, prev: Long?, count: Long?, delta: Long, dir: ChangeDirection) = MonitorSnapshotEntity(
      id = id,
      monitorPreset = MonitorPreset.VODAFONE_RED,
      counterKey = MonitorTarget.KEY_RED,
      timestampMs = base + id * 1000L,
      previousCount = prev,
      currentCount = count,
      delta = delta,
      direction = dir,
      rawCounterText = count?.toString().orEmpty(),
      extractionSource = "JS",
    )

    val metrics = MonitorRepository.computeActiveCounterMetrics(
      snapshotsAsc = listOf(
        snap(1L, null, 100L, 0L, ChangeDirection.BASELINE),
        snap(2L, 100L, 92L, -8L, ChangeDirection.DECREASED),
        snap(3L, 92L, 120L, 28L, ChangeDirection.INCREASED),
        snap(4L, 120L, 117L, -3L, ChangeDirection.DECREASED),
        snap(5L, 117L, 117L, 0L, ChangeDirection.UNCHANGED),
        snap(6L, 117L, 122L, 5L, ChangeDirection.INCREASED),
        snap(7L, 122L, 116L, -6L, ChangeDirection.DECREASED),
        snap(8L, 116L, null, 0L, ChangeDirection.ERROR),
      ),
      suddenThreshold = 10L,
    )

    assertEquals(9L, metrics.decreasedSinceLastSuddenIncrease)
    assertEquals(28L, metrics.lastSuddenIncreaseDelta)
    assertEquals(1, metrics.unchangedCount)
    assertEquals(0, metrics.errorCount)
    assertEquals(1, metrics.smallIncreasesCount)
  }

  @Test
  fun timeFormatter_formatsDashboardElapsedLabelsCorrectly() {
    val now = 1_700_000_000_000L
    val expectedSamples = listOf(
      "منذ 43 ثانية" to (now - 43_000L),
      "منذ 5 دقائق" to (now - 5L * 60_000L),
      "منذ 3د و 56ث" to (now - (3L * 60_000L + 56_000L)),
      "منذ 4 ساعات" to (now - 4L * 3_600_000L),
      "منذ 5س و 34د" to (now - (5L * 3_600_000L + 34L * 60_000L)),
      "منذ 1 يوم" to (now - 24L * 3_600_000L),
      "منذ 3ي و 12س" to (now - 84L * 3_600_000L),
      "منذ 1 دقيقة" to (now - 60_000L),
      "منذ 25 ثانية" to (now - 25_000L),
      "منذ 12 دقيقة" to (now - 12L * 60_000L),
      "منذ 2س و 5د" to (now - 125L * 60_000L),
    )
    for ((expected, ts) in expectedSamples) {
      assertEquals(expected, com.example.util.TimeFormatter.formatArabicElapsedForIncrease(ts, now))
      assertEquals(expected, com.example.util.TimeFormatter.formatArabicElapsedForChange(ts, now))
      assertEquals(expected, com.example.util.TimeFormatter.formatArabicElapsedForCheck(ts, now))
    }

    assertEquals(
      "3س و 45د و 6ث",
      com.example.util.IntervalDurationHelper.formatCountdownArabic(3L * 3600L + 45L * 60L + 6L),
    )
    assertEquals(
      "3د و 34ث",
      com.example.util.IntervalDurationHelper.formatCountdownArabic(3L * 60L + 34L),
    )
    assertEquals(
      "4د و 30ث",
      com.example.util.IntervalDurationHelper.formatCountdownArabic(4L * 60L + 30L),
    )
    assertEquals(
      "5د",
      com.example.util.IntervalDurationHelper.formatCountdownArabic(5L * 60L),
    )
    assertEquals(
      "2س",
      com.example.util.IntervalDurationHelper.formatCountdownArabic(2L * 3600L),
    )
    assertEquals(
      "43ث",
      com.example.util.IntervalDurationHelper.formatCountdownArabic(43L),
    )

    assertTrue(
      com.example.ui.screens.dashboard.shouldMergeChangeAndCheckCards(
        changedLabel = "منذ 25 ثانية",
        checkLabel = "منذ 25 ثانية",
        hasChangedTimestamp = true,
        hasCheckTimestamp = true,
      ),
    )
    assertFalse(
      com.example.ui.screens.dashboard.shouldMergeChangeAndCheckCards(
        changedLabel = "منذ 25 ثانية",
        checkLabel = "منذ 10 ثوانٍ",
        hasChangedTimestamp = true,
        hasCheckTimestamp = true,
      ),
    )
    assertFalse(
      com.example.ui.screens.dashboard.shouldMergeChangeAndCheckCards(
        changedLabel = "—",
        checkLabel = "—",
        hasChangedTimestamp = false,
        hasCheckTimestamp = false,
      ),
    )
  }

  @Test
  fun hourlyBackupScheduler_computesNextExactTopOfHour() {
    val midHour = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 23, 14, 37, 22)
      set(Calendar.MILLISECOND, 500)
    }.timeInMillis
    val expectedFromMid = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 23, 15, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    assertEquals(expectedFromMid, HourlyBackupScheduler.computeNextTopOfHourMs(midHour))

    val exactTop = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 23, 23, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val expectedNextDay = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 24, 0, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    assertEquals(expectedNextDay, HourlyBackupScheduler.computeNextTopOfHourMs(exactTop))
  }

  @Test
  fun historyGrouping_groupsByDayAndPeriodNewestFirst() {
    fun at(day: Int, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, day, hour, minute, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    fun snap(id: Long, ts: Long, dir: ChangeDirection = ChangeDirection.DECREASED) = MonitorSnapshotEntity(
      id = id,
      monitorPreset = MonitorPreset.VODAFONE_RED,
      counterKey = MonitorTarget.KEY_RED,
      timestampMs = ts,
      previousCount = 100L,
      currentCount = if (dir == ChangeDirection.ERROR) null else 99L,
      delta = if (dir == ChangeDirection.ERROR) 0L else -1L,
      direction = dir,
      rawCounterText = "99",
      extractionSource = "JS",
    )

    val now = at(23, 21, 0)
    val groups = groupSnapshotsByDayAndPeriod(
      snapshots = listOf(
        snap(1L, at(22, 9, 15), ChangeDirection.UNCHANGED),
        snap(2L, at(23, 8, 30), ChangeDirection.ERROR),
        snap(3L, at(23, 19, 10)),
        snap(4L, at(23, 20, 45)),
      ),
      nowMs = now,
    )

    assertEquals(2, groups.size)
    assertEquals("اليوم", groups[0].title)
    assertEquals(3, groups[0].totalCount)
    assertEquals(listOf(HistoryDayPeriod.EVENING, HistoryDayPeriod.MORNING), groups[0].periods.map { it.period })
    assertEquals(listOf(4L, 3L), groups[0].periods[0].snapshots.map { it.id })
    assertEquals("أمس", groups[1].title)
    assertEquals(1, groups[1].totalCount)
    assertEquals(0, groups[1].largeIncreaseCount)
  }

  @Test
  fun historyGrouping_countsLargeIncreasesAndExcludesPostZeroSurges() {
    fun at(day: Int, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, day, hour, minute, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    fun snap(id: Long, ts: Long, dir: ChangeDirection, delta: Long, current: Long = 200L) = MonitorSnapshotEntity(
      id = id,
      monitorPreset = MonitorPreset.VODAFONE_RED,
      counterKey = MonitorTarget.KEY_RED,
      timestampMs = ts,
      previousCount = current - delta,
      currentCount = if (dir == ChangeDirection.ERROR) null else current,
      delta = delta,
      direction = dir,
      rawCounterText = current.toString(),
      extractionSource = "JS",
    )

    val excludedTs = at(23, 8, 30)
    val now = at(23, 21, 0)
    val groups = groupSnapshotsByDayAndPeriod(
      snapshots = listOf(
        snap(1L, at(22, 10, 0), ChangeDirection.INCREASED, delta = 9L), // small increase
        snap(2L, excludedTs, ChangeDirection.INCREASED, delta = 40L), // excluded post-zero
        snap(3L, at(23, 19, 10), ChangeDirection.INCREASED, delta = 15L), // valid surge
        snap(4L, at(23, 20, 45), ChangeDirection.INCREASED, delta = 120L), // valid surge
      ),
      nowMs = now,
      minAlertDelta = 10L,
      excludedSurgeTimestampsMs = setOf(excludedTs),
    )

    assertEquals(2, groups.size)
    assertEquals(2, groups[0].largeIncreaseCount)
    assertTrue(groups[0].hasLargeIncrease)
    assertEquals(2, groups[0].periods[0].largeIncreaseCount) // EVENING
    assertEquals(0, groups[0].periods[1].largeIncreaseCount) // MORNING (excluded)
    assertFalse(groups[0].periods[1].hasLargeIncrease)
    assertEquals(0, groups[1].largeIncreaseCount) // yesterday (small increase only)
    assertFalse(groups[1].hasLargeIncrease)
  }

  @Test
  fun manualReserveHelpers_normalizeAndDebounceCorrectly() {
    assertEquals("01039991788", normalizeManualReserveDigits("٠١٠٣٩٩٩١٧٨٨"))
    assertEquals("01039991788", normalizeManualReserveDigits("010-3999-1788"))
    assertNull(resolveManualReserveDebounceMs("0103999", 11))
    assertEquals(550L, resolveManualReserveDebounceMs("39991788", 11))
    assertEquals(180L, resolveManualReserveDebounceMs("01039991788", 11))
    assertEquals(180L, resolveManualReserveDebounceMs("39991788", 8))
    assertTrue(isSameManualOrProgrammaticNumber("39991788", "01039991788"))
    assertFalse(isSameManualOrProgrammaticNumber("39991799", "01039991788"))
    val js = VodafoneReserveScript.buildDetectSearchInputPhoneJs()
    assertTrue(js.contains("toAsciiDigits"))
    assertTrue(js.contains("vf-lines-pool"))
    assertTrue(js.contains("hasMatchingLine"))
    assertTrue(js.contains("noNumbers"))
    assertTrue(js.contains("counterValue"))
    assertTrue(js.contains("لا توجد ارقام"))

    assertFalse(shouldStartManualReserve(hasMatchingLine = false, noNumbers = false, counterValue = 1))
    assertFalse(shouldStartManualReserve(hasMatchingLine = true, noNumbers = true, counterValue = 1))
    assertFalse(shouldStartManualReserve(hasMatchingLine = true, noNumbers = false, counterValue = 0))
    assertTrue(shouldStartManualReserve(hasMatchingLine = true, noNumbers = false, counterValue = 1))
    assertTrue(shouldStartManualReserve(hasMatchingLine = true, noNumbers = false, counterValue = -1))

    assertTrue(js.contains("الارقام المختاره"))
    assertTrue(js.contains("hasSelectedNumber"))
    assertTrue(js.contains("selectedNumberDigits"))
    assertFalse(shouldResumeFromSelectedArea(hasSelectedNumber = false, selectedDigits = "01039992334"))
    assertFalse(shouldResumeFromSelectedArea(hasSelectedNumber = true, selectedDigits = "0103999"))
    assertTrue(shouldResumeFromSelectedArea(hasSelectedNumber = true, selectedDigits = "01039992334"))
  }

  @Test
  fun ensureWebViewCacheDirs_createsNestedDirsAndRecoversFromBlockingFile() {
    val root = kotlin.io.path.createTempDirectory("webview_cache_test").toFile()
    try {
      val blockingFile = java.io.File(root, "WebView/Default/HTTP Cache/Code Cache/js")
      blockingFile.parentFile?.mkdirs()
      blockingFile.writeText("corrupt")

      val ready = com.example.data.web.ensureWebViewCacheDirs(root)
      assertTrue(ready)
      assertTrue(java.io.File(root, "WebView/Default/HTTP Cache/Code Cache/js").isDirectory)
      assertTrue(java.io.File(root, "WebView/Default/HTTP Cache/Code Cache/wasm").isDirectory)
      assertTrue(java.io.File(root, "WebView/Default/HTTP Cache/Cache_Data").isDirectory)
    } finally {
      root.deleteRecursively()
    }
  }

  @Test
  fun vipBatchScrollScript_usesSafeAdaptiveSettleWindowAndRescansMutatedNodes() {
    val js = com.example.vip.VipBatchScrollScript.buildBatch28ScrollJs(targetCount = 1000L, liteMode = true)
    assertTrue(js.contains("var rollingLatencyMs = 120;"))
    assertTrue(js.contains("Math.max(300, Math.min(1400,"))
    assertTrue(js.contains("? 1800"))
    assertTrue(js.contains("characterData: true"))
    assertTrue(js.contains("isElementDisplayed"))
    assertTrue(js.contains("p.__vipScannedText === raw"))
    assertTrue(js.contains("async function __scrollOverNumbersUpward()"))
  }
}
