package com.example

import com.example.util.RedAutoMonitorScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class RedAutoMonitorSchedulerTest {

    private val zone = ZoneId.of("UTC")

    private fun at(day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun peakWindow_padsHalfHourBeforeAndAfterSingleAndMergedSurgeHours() {
        val hours = BooleanArray(24)
        hours[14] = true // 2 PM => [13:30, 15:30)
        hours[18] = true // 6 PM
        hours[19] = true // 7 PM => merged [17:30, 20:30)
        hours[0] = true  // 12 AM (midnight wrap) => [23:30, 01:30)

        // Single hour 14 => [13:30, 15:30)
        assertFalse(RedAutoMonitorScheduler.isInPeakWindow(at(24, 13, 29), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(24, 13, 30), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(24, 14, 45), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(24, 15, 29), hours, zone))
        assertFalse(RedAutoMonitorScheduler.isInPeakWindow(at(24, 15, 30), hours, zone))

        // Adjacent hours 18 & 19 => [17:30, 20:30)
        assertFalse(RedAutoMonitorScheduler.isInPeakWindow(at(24, 17, 29), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(24, 17, 30), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(24, 18, 10), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(24, 19, 50), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(24, 20, 29), hours, zone))
        assertFalse(RedAutoMonitorScheduler.isInPeakWindow(at(24, 20, 30), hours, zone))

        // Midnight wrap 0 => [23:30, 01:30)
        assertFalse(RedAutoMonitorScheduler.isInPeakWindow(at(24, 23, 29), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(24, 23, 30), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(25, 0, 15), hours, zone))
        assertTrue(RedAutoMonitorScheduler.isInPeakWindow(at(25, 1, 29), hours, zone))
        assertFalse(RedAutoMonitorScheduler.isInPeakWindow(at(25, 1, 30), hours, zone))
    }

    @Test
    fun resolveSchedule_transitionsThroughAllFourPhasesForPeakAndOffPeak() {
        val hours = BooleanArray(24)
        hours[14] = true // peak [13:30, 15:30)

        // Phase 1: 0..15m => 30s always
        val surgeAt = at(20, 10, 0)
        val p1 = RedAutoMonitorScheduler.resolveScheduleFromSummary(at(20, 10, 10), surgeAt, hours, zone)
        assertEquals(30, p1.intervalSeconds)
        assertEquals(1, p1.phaseNumber)

        // Phase 2: 15m..22h => 60m off-peak / 30m peak
        val p2Off = RedAutoMonitorScheduler.resolveScheduleFromSummary(at(20, 12, 0), surgeAt, hours, zone)
        assertEquals(3600, p2Off.intervalSeconds)
        assertFalse(p2Off.isPeak)
        val p2Peak = RedAutoMonitorScheduler.resolveScheduleFromSummary(at(20, 14, 0), surgeAt, hours, zone)
        assertEquals(1800, p2Peak.intervalSeconds)
        assertTrue(p2Peak.isPeak)

        // Phase 3: 22h..46h => 15m off-peak / 3m peak
        val p3Off = RedAutoMonitorScheduler.resolveScheduleFromSummary(at(21, 10, 0), surgeAt, hours, zone)
        assertEquals(900, p3Off.intervalSeconds)
        val p3Peak = RedAutoMonitorScheduler.resolveScheduleFromSummary(at(21, 14, 0), surgeAt, hours, zone)
        assertEquals(180, p3Peak.intervalSeconds)

        // Phase 4: >46h => 10m off-peak / 2m peak
        val p4Off = RedAutoMonitorScheduler.resolveScheduleFromSummary(at(22, 10, 0), surgeAt, hours, zone)
        assertEquals(600, p4Off.intervalSeconds)
        val p4Peak = RedAutoMonitorScheduler.resolveScheduleFromSummary(at(22, 14, 0), surgeAt, hours, zone)
        assertEquals(120, p4Peak.intervalSeconds)
    }

    @Test
    fun computeDelayMs_capsOffPeakSleepAtUpcomingPeakWindowStart() {
        val hours = BooleanArray(24)
        hours[14] = true // peak starts at 13:30
        val surgeAt = at(20, 10, 0)
        val now = at(20, 13, 20) // 10 min before peak starts
        val schedule = RedAutoMonitorScheduler.resolveScheduleFromSummary(now, surgeAt, hours, zone)
        val delayMs = RedAutoMonitorScheduler.computeDelayMs(now, lastCheckTimestampMs = now, schedule = schedule)
        assertEquals(10L * 60L * 1000L, delayMs)
    }
}
