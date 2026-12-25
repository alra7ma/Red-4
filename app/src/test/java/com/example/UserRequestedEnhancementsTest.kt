package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.MonitorRepository
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.local.isDeletedArchive
import com.example.data.local.isZeroBaselineAnchor
import com.example.data.web.CounterFetcher
import com.example.model.ChangeDirection
import com.example.model.CounterReading
import com.example.model.FetchCounterResult
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import com.example.ui.components.ChartDividerMode
import com.example.ui.components.MAX_PEAK_SHADING_SPAN_MS
import com.example.ui.components.WEEK_DIVIDER_MIN_SPAN_MS
import com.example.ui.components.computePeakIntervalsInRange
import com.example.ui.components.computeWeekBoundaryTimestampsInRange
import com.example.ui.navigation.VipNumbersLaunch
import com.example.util.IntervalDurationHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UserRequestedEnhancementsTest {

    @Test
    fun `vip launch defaults autoStartOnOpen to false`() {
        val launch = VipNumbersLaunch(
            url = MonitorTarget.RED_URL,
            title = "فودافون ريد",
        )
        assertFalse(launch.autoStartOnOpen)
    }

    @Test
    fun `chart divider mode cycles 3 states at 7 days or more and 2 states below`() {
        val sevenDays = WEEK_DIVIDER_MIN_SPAN_MS
        val sixDays = WEEK_DIVIDER_MIN_SPAN_MS - 1_000L

        assertEquals(ChartDividerMode.DAYS, ChartDividerMode.OFF.next(sevenDays))
        assertEquals(ChartDividerMode.WEEKS, ChartDividerMode.DAYS.next(sevenDays))
        assertEquals(ChartDividerMode.OFF, ChartDividerMode.WEEKS.next(sevenDays))

        assertEquals(ChartDividerMode.DAYS, ChartDividerMode.OFF.next(sixDays))
        assertEquals(ChartDividerMode.OFF, ChartDividerMode.DAYS.next(sixDays))
        assertEquals(ChartDividerMode.OFF, ChartDividerMode.WEEKS.next(sixDays))
        assertEquals(ChartDividerMode.DAYS, ChartDividerMode.WEEKS.effectiveFor(sixDays))
        assertEquals(ChartDividerMode.WEEKS, ChartDividerMode.WEEKS.effectiveFor(sevenDays))
    }

    @Test
    fun `week boundaries fall strictly on Saturday midnight between Friday and Saturday`() {
        val utc = TimeZone.getTimeZone("UTC")
        // 2026-12-16 (Wed) 12:00 to 2026-12-27 (Sun) 12:00 => Saturdays are Dec 19 and Dec 26
        val startMs = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.DECEMBER, 16, 12, 0, 0)
        }.timeInMillis
        val endMs = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.DECEMBER, 27, 12, 0, 0)
        }.timeInMillis

        val expectedSat19 = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.DECEMBER, 19, 0, 0, 0)
        }.timeInMillis
        val expectedSat26 = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.DECEMBER, 26, 0, 0, 0)
        }.timeInMillis

        val result = computeWeekBoundaryTimestampsInRange(startMs, endMs, utc)
        assertEquals(listOf(expectedSat19, expectedSat26), result)
    }

    @Test
    fun `peak intervals merge adjacent surge hours and handle midnight wraparound`() {
        val zone = ZoneOffset.UTC
        val surgeHours = BooleanArray(24)
        surgeHours[0] = true  // 23:30 prev day -> 01:30
        surgeHours[10] = true // 09:30 -> 11:30
        surgeHours[11] = true // 10:30 -> 12:30 (merges with 10 -> 09:30..12:30)

        val dayStart = LocalDateTime.of(2026, 12, 20, 0, 0).toInstant(zone).toEpochMilli()
        val dayEnd = LocalDateTime.of(2026, 12, 21, 0, 0).toInstant(zone).toEpochMilli()
        val bands = computePeakIntervalsInRange(dayStart, dayEnd, surgeHours, zone)

        assertEquals(3, bands.size)
        // [00:00, 01:30]
        assertEquals(dayStart, bands[0].first)
        assertEquals(LocalDateTime.of(2026, 12, 20, 1, 30).toInstant(zone).toEpochMilli(), bands[0].second)
        // [09:30, 12:30]
        assertEquals(LocalDateTime.of(2026, 12, 20, 9, 30).toInstant(zone).toEpochMilli(), bands[1].first)
        assertEquals(LocalDateTime.of(2026, 12, 20, 12, 30).toInstant(zone).toEpochMilli(), bands[1].second)
        // [23:30, 24:00] from next day's hour 0
        assertEquals(LocalDateTime.of(2026, 12, 20, 23, 30).toInstant(zone).toEpochMilli(), bands[2].first)
        assertEquals(dayEnd, bands[2].second)
    }

    @Test
    fun `app-open probe ignores non-surge when monitoring enabled and flushes pending before immediate surge`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val settings = SettingsDataStore(context)
        settings.resetStats(MonitorPreset.VODAFONE_RED)
        settings.setCounterMonitoringEnabled(MonitorTarget.KEY_RED, true)
        val minAlert = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong()

        val readings = ArrayDeque(
            listOf(
                // 1. Baseline (normal check)
                FetchCounterResult.Success(CounterReading(500L, "500", "TEST", "#c", "https://example.com", 1_000L)),
                // 2. App-open probe (decrease to 490 — NOT a surge, must NOT be saved)
                FetchCounterResult.Success(CounterReading(490L, "490", "TEST", "#c", "https://example.com", 2_000L)),
                // 3. Normal check immediately after (no surge: 492) -> pending 490 discarded, delta vs 500 = -8
                FetchCounterResult.Success(CounterReading(492L, "492", "TEST", "#c", "https://example.com", 3_000L)),
                // 4. App-open probe (480 — NOT a surge, held pending)
                FetchCounterResult.Success(CounterReading(480L, "480", "TEST", "#c", "https://example.com", 4_000L)),
                // 5. Normal check jumps to 480 + minAlert -> pending 480 MUST be flushed first, then surge recorded!
                FetchCounterResult.Success(CounterReading(480L + minAlert, "${480L + minAlert}", "TEST", "#c", "https://example.com", 5_000L)),
            )
        )
        val fakeFetcher = object : CounterFetcher {
            override suspend fun fetchCounter(url: String, customSelector: String): FetchCounterResult =
                readings.removeFirst()
        }
        val repo = MonitorRepository(
            snapshotDao = db.monitorSnapshotDao(),
            settingsStore = settings,
            counterFetcher = fakeFetcher,
            notificationHelper = NotificationHelper(context),
        )

        val baseline = repo.performCounterCheck()
        assertTrue(baseline.wasRecorded)
        assertEquals(1_000L, repo.preferencesFlow.first().lastCheckTimestampMs)

        val probe1 = repo.performCounterCheck(forceSingleActiveOnly = true, isAppOpenProbe = true)
        assertFalse(probe1.wasRecorded)
        assertEquals(1_000L, repo.preferencesFlow.first().lastCheckTimestampMs)
        assertEquals(1, repo.snapshotsFlow.first().count { !it.isZeroBaselineAnchor() })

        val normalAfterNonSurge = repo.performCounterCheck()
        assertTrue(normalAfterNonSurge.wasRecorded)
        assertEquals(500L, normalAfterNonSurge.previousCount)
        assertEquals(492L, normalAfterNonSurge.currentCount)
        assertEquals(2, repo.snapshotsFlow.first().count { !it.isZeroBaselineAnchor() })

        val probe2 = repo.performCounterCheck(forceSingleActiveOnly = true, isAppOpenProbe = true)
        assertFalse(probe2.wasRecorded)
        assertEquals(3_000L, repo.preferencesFlow.first().lastCheckTimestampMs)
        assertEquals(2, repo.snapshotsFlow.first().count { !it.isZeroBaselineAnchor() })

        val surgeCheck = repo.performCounterCheck()
        assertTrue(surgeCheck.wasRecorded)
        assertEquals(ChangeDirection.INCREASED, surgeCheck.direction)
        assertEquals(480L, surgeCheck.previousCount)
        assertEquals(minAlert, surgeCheck.delta)
        val savedReal = repo.snapshotsFlow.first().filter { !it.isZeroBaselineAnchor() }.sortedBy { it.timestampMs }
        assertEquals(listOf(500L, 492L, 480L, 480L + minAlert), savedReal.map { it.currentCount })

        db.close()
    }

    @Test
    fun `app-open probe records normally when surge detected or when monitoring disabled`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val settings = SettingsDataStore(context)
        settings.resetStats(MonitorPreset.VODAFONE_RED)
        settings.setCounterMonitoringEnabled(MonitorTarget.KEY_RED, false)
        val minAlert = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong()

        val readings = ArrayDeque(
            listOf(
                // Monitoring disabled -> app-open probe saves baseline
                FetchCounterResult.Success(CounterReading(300L, "300", "TEST", "#c", "https://example.com", 10_000L)),
                // Monitoring enabled, app-open probe hits large increase -> saves immediately
                FetchCounterResult.Success(CounterReading(300L + minAlert, "${300L + minAlert}", "TEST", "#c", "https://example.com", 20_000L)),
            )
        )
        val fakeFetcher = object : CounterFetcher {
            override suspend fun fetchCounter(url: String, customSelector: String): FetchCounterResult =
                readings.removeFirst()
        }
        val repo = MonitorRepository(
            snapshotDao = db.monitorSnapshotDao(),
            settingsStore = settings,
            counterFetcher = fakeFetcher,
            notificationHelper = NotificationHelper(context),
        )

        val disabledProbe = repo.performCounterCheck(forceSingleActiveOnly = true, isAppOpenProbe = true)
        assertTrue(disabledProbe.wasRecorded)
        assertEquals(300L, disabledProbe.currentCount)

        settings.setCounterMonitoringEnabled(MonitorTarget.KEY_RED, true)
        val surgeProbe = repo.performCounterCheck(forceSingleActiveOnly = true, isAppOpenProbe = true)
        assertTrue(surgeProbe.wasRecorded)
        assertEquals(ChangeDirection.INCREASED, surgeProbe.direction)
        assertEquals(300L + minAlert, surgeProbe.currentCount)
        assertEquals(20_000L, repo.preferencesFlow.first().lastCheckTimestampMs)

        db.close()
    }

    @Test
    fun `peak shading is disabled when visible span exceeds 96 hours and enabled at exactly 96 hours`() {
        val zone = ZoneOffset.UTC
        val surgeHours = BooleanArray(24) { h -> h == 12 }
        val startMs = LocalDateTime.of(2026, 12, 20, 0, 0).toInstant(zone).toEpochMilli()

        assertEquals(96L * 3600_000L, MAX_PEAK_SHADING_SPAN_MS)
        val atLimit = computePeakIntervalsInRange(startMs, startMs + MAX_PEAK_SHADING_SPAN_MS, surgeHours, zone)
        assertTrue(atLimit.isNotEmpty())

        val overLimit = computePeakIntervalsInRange(startMs, startMs + MAX_PEAK_SHADING_SPAN_MS + 1L, surgeHours, zone)
        assertTrue(overLimit.isEmpty())
    }

    @Test
    fun `formatCompactCheckArabic produces compact interval labels`() {
        assertEquals("فحص كل 30ث", IntervalDurationHelper.formatCompactCheckArabic(30))
        assertEquals("فحص كل 3د", IntervalDurationHelper.formatCompactCheckArabic(180))
        assertEquals("فحص كل 10د", IntervalDurationHelper.formatCompactCheckArabic(600))
        assertEquals("فحص كل 1س", IntervalDurationHelper.formatCompactCheckArabic(3600))
        assertEquals("فحص كل 1ي", IntervalDurationHelper.formatCompactCheckArabic(86400))
    }

    @Test
    fun `deleting a snapshot archives it into deleted_snapshots for all-including-deleted chart mode`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val settings = SettingsDataStore(context)
        settings.resetStats(MonitorPreset.VODAFONE_RED)
        settings.setCounterMonitoringEnabled(MonitorTarget.KEY_RED, false)

        val readings = ArrayDeque(
            listOf(
                FetchCounterResult.Success(CounterReading(200L, "200", "TEST", "#c", "https://example.com", 10_000L)),
                FetchCounterResult.Success(CounterReading(220L, "220", "TEST", "#c", "https://example.com", 20_000L)),
            )
        )
        val fakeFetcher = object : CounterFetcher {
            override suspend fun fetchCounter(url: String, customSelector: String): FetchCounterResult =
                readings.removeFirst()
        }
        val repo = MonitorRepository(
            snapshotDao = db.monitorSnapshotDao(),
            settingsStore = settings,
            counterFetcher = fakeFetcher,
            notificationHelper = NotificationHelper(context),
        )

        repo.performCounterCheck()
        repo.performCounterCheck()
        val firstSnapshot = repo.snapshotsFlow.first().first { it.currentCount == 200L }

        assertTrue(repo.deleteSnapshotById(firstSnapshot.id))
        val activeAfter = repo.snapshotsFlow.first().filter { !it.isZeroBaselineAnchor() }
        assertEquals(listOf(220L), activeAfter.map { it.currentCount })

        val deletedAfter = repo.deletedChartPointsFlow.first()
        assertEquals(1, deletedAfter.size)
        assertEquals(200L, deletedAfter[0].currentCount)
        assertTrue(deletedAfter[0].isDeletedArchive())

        db.close()
    }

    @Test
    fun `myself step tap tracker requires two valid taps and ignores drags or long presses`() {
        val tracker = com.example.ui.screens.MyselfStepTapTracker(touchSlopPx = 24f, maxTapDurationMs = 600L)
        assertEquals(0, tracker.tapCount)

        // Drag is ignored
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_DOWN, 100f, 100f, 0L))
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_MOVE, 160f, 100f, 50L))
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_UP, 160f, 100f, 100L))
        assertEquals(0, tracker.tapCount)

        // Long press is ignored
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_DOWN, 100f, 100f, 200L))
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_UP, 105f, 102f, 1_000L))
        assertEquals(0, tracker.tapCount)

        // Multi-touch pointer down cancels tap
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_DOWN, 100f, 100f, 1_100L))
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_POINTER_DOWN, 200f, 200f, 1_150L))
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_UP, 100f, 100f, 1_200L))
        assertEquals(0, tracker.tapCount)

        // First valid tap increments to 1 without completing
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_DOWN, 100f, 100f, 1_300L))
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_UP, 104f, 103f, 1_420L))
        assertEquals(1, tracker.tapCount)

        // Second valid tap completes
        assertFalse(tracker.onTouchEvent(android.view.MotionEvent.ACTION_DOWN, 250f, 300f, 2_200L))
        assertTrue(tracker.onTouchEvent(android.view.MotionEvent.ACTION_UP, 252f, 301f, 2_310L))
        assertEquals(2, tracker.tapCount)

        tracker.reset()
        assertEquals(0, tracker.tapCount)
    }

    @Test
    fun `chart series DAO queries return more than 300 readings in ascending order`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.monitorSnapshotDao()

        val activeEntities = (1..360).map { i ->
            com.example.data.local.MonitorSnapshotEntity(
                monitorPreset = MonitorPreset.VODAFONE_RED,
                counterKey = MonitorTarget.KEY_RED,
                timestampMs = i * 60_000L,
                previousCount = if (i == 1) null else (100L + i - 1),
                currentCount = 100L + i,
                delta = if (i == 1) 0L else 1L,
                direction = if (i == 1) ChangeDirection.BASELINE else ChangeDirection.INCREASED,
                rawCounterText = "${100 + i}",
                extractionSource = "TEST",
            )
        }
        dao.insertSnapshots(activeEntities)

        val chartSeries = dao.observeChartSeriesByCounterKey(MonitorTarget.KEY_RED).first()
        assertEquals(360, chartSeries.size)
        assertEquals(101L, chartSeries.first().currentCount)
        assertEquals(460L, chartSeries.last().currentCount)

        // Archive 320 rows into deleted_snapshots and verify no 300-row cap there either
        (1..320).forEach { i ->
            val id = chartSeries[i - 1].id
            dao.archiveSnapshotById(id, 999_999_999L)
        }
        val deletedSeries = dao.observeDeletedChartSeriesByCounterKey(MonitorTarget.KEY_RED).first()
        assertEquals(320, deletedSeries.size)
        assertEquals(101L, deletedSeries.first().currentCount)
        assertEquals(420L, deletedSeries.last().currentCount)

        db.close()
    }

    @Test
    fun `vip view model never auto-starts when launch nonce is zero`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.vip.VipNumbersViewModel(app)
        vm.prepareLaunchIfNeeded(
            launchNonce = 0L,
            initialUrl = MonitorTarget.RED_URL,
            autoStartOnOpen = true,
            targetCount = 150L,
        )
        assertFalse(vm.uiState.value.progress.isRunning)
    }
}
