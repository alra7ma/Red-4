package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.MonitorTarget
import com.example.vip.VipArchivedRun
import com.example.vip.VipExtractionCheckpoint
import com.example.vip.VipExtractionEnhancements
import com.example.vip.VipExtractionHealth
import com.example.vip.VipExtractionProgress
import com.example.vip.VipRunArchiveSerializer
import com.example.vip.VipRunArchiveStore
import com.example.vip.VipSpecPreferencesStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExtractTabEnhancementsTest {

    private fun makeRun(
        id: String,
        timestampMs: Long,
        acceptedNumbers: List<String>,
        uniqueNumbers: List<String> = acceptedNumbers,
        isPinned: Boolean = false,
        note: String = "",
        tag: String = "",
        sourceUrl: String = MonitorTarget.RED_URL,
    ): VipArchivedRun = VipArchivedRun(
        id = id,
        timestampMs = timestampMs,
        sourceTitle = "فودافون ريد",
        sourceUrl = sourceUrl,
        rawOccurrencesCount = uniqueNumbers.size,
        uniqueCount = uniqueNumbers.size,
        acceptedCount = acceptedNumbers.size,
        group1Count = 0,
        group2Count = 0,
        group3Count = 0,
        topGroup1Numbers = emptyList(),
        acceptedNumbers = acceptedNumbers,
        uniqueNumbers = uniqueNumbers,
        isPinned = isPinned,
        note = note,
        tag = tag,
    )

    @Test
    fun `groupRunsByWeek formats Saturday to Friday ranges and month boundaries`() {
        val tz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 20, 12, 0, 0) // Sunday inside 19-25 Dec
            set(Calendar.MILLISECOND, 0)
        }
        val dec20 = cal.timeInMillis
        cal.set(2026, Calendar.DECEMBER, 25, 18, 0, 0) // Friday same week
        val dec25 = cal.timeInMillis
        cal.set(2026, Calendar.DECEMBER, 28, 10, 0, 0) // Monday in cross-month week 26 Dec-1 Jan
        val dec28 = cal.timeInMillis

        val groups = VipExtractionEnhancements.groupRunsByWeek(
            runs = listOf(
                makeRun("r1", dec20, listOf("01011111111")),
                makeRun("r2", dec25, listOf("01022222222")),
                makeRun("r3", dec28, listOf("01033333333")),
            ),
            timeZone = tz,
        )

        assertEquals(2, groups.size)
        assertEquals("من 26 ديسمبر-1 يناير", groups[0].title)
        assertEquals(1, groups[0].runs.size)
        assertEquals("من 19-25 ديسمبر", groups[1].title)
        assertEquals(2, groups[1].runs.size)
    }

    @Test
    fun `computeRunDeltaMap and compareTwoRuns detect added removed and common accurately`() {
        val older = makeRun("old", 1_000L, listOf("01011111111", "01022222222"))
        val newer = makeRun("new", 2_000L, listOf("01022222222", "01033333333", "01044444444"))

        val deltaMap = VipExtractionEnhancements.computeRunDeltaMap(listOf(newer, older))
        val delta = deltaMap["new"]
        assertNotNull(delta)
        assertEquals(2, delta?.addedCount)
        assertEquals(1, delta?.removedCount)
        assertEquals(listOf("01033333333", "01044444444"), delta?.addedNumbers)
        assertEquals(listOf("01011111111"), delta?.removedNumbers)
        assertNull(deltaMap["old"])

        val cmp = VipExtractionEnhancements.compareTwoRuns(newer, older)
        assertEquals("old", cmp.olderRun.id)
        assertEquals("new", cmp.newerRun.id)
        assertEquals(listOf("01022222222"), cmp.commonNumbers)
        assertEquals(listOf("01033333333", "01044444444"), cmp.addedInNewer)
        assertEquals(listOf("01011111111"), cmp.removedFromOlder)
    }

    @Test
    fun `computeRunQuality and buildAcceptedSparklineValues work properly`() {
        val high = makeRun(
            id = "h",
            timestampMs = 3_000L,
            acceptedNumbers = listOf("0101", "0102", "0103"),
            uniqueNumbers = listOf("0101", "0102", "0103", "0104"),
        )
        val low = makeRun(
            id = "l",
            timestampMs = 1_000L,
            acceptedNumbers = listOf("0101"),
            uniqueNumbers = listOf("0101", "0102", "0103", "0104", "0105"),
        )
        val mid = makeRun(
            id = "m",
            timestampMs = 2_000L,
            acceptedNumbers = listOf("0101", "0102"),
            uniqueNumbers = listOf("0101", "0102", "0103", "0104"),
        )

        val highBadge = VipExtractionEnhancements.computeRunQuality(high)
        val lowBadge = VipExtractionEnhancements.computeRunQuality(low)
        assertEquals(75, highBadge?.acceptancePercent)
        assertTrue(highBadge?.isHighQuality == true)
        assertEquals(20, lowBadge?.acceptancePercent)
        assertFalse(lowBadge?.isHighQuality == true)

        val sparkline = VipExtractionEnhancements.buildAcceptedSparklineValues(listOf(high, low, mid))
        assertEquals(listOf(1, 2, 3), sparkline)
    }

    @Test
    fun `computeExtractionHealth reflects paused active good and warn states`() {
        val paused = VipExtractionEnhancements.computeExtractionHealth(
            progress = VipExtractionProgress(isRunning = true, isPaused = true, detectedCount = 20, targetCount = 100),
            detectedCount = 20,
            targetCount = 100,
        )
        assertEquals(VipExtractionHealth.HealthLevel.PAUSED, paused.level)

        val good = VipExtractionEnhancements.computeExtractionHealth(
            progress = VipExtractionProgress(isRunning = false, detectedCount = 98, targetCount = 100),
            detectedCount = 98,
            targetCount = 100,
        )
        assertEquals(VipExtractionHealth.HealthLevel.GOOD, good.level)
        assertEquals(98, good.completionPercent)

        val warn = VipExtractionEnhancements.computeExtractionHealth(
            progress = VipExtractionProgress(isRunning = true, stagnantCount = 5, detectedCount = 30, targetCount = 100),
            detectedCount = 30,
            targetCount = 100,
        )
        assertEquals(VipExtractionHealth.HealthLevel.WARN, warn.level)
    }

    @Test
    fun `buildDiagnosticReport distinguishes offline dom change and healthy states`() {
        val offline = VipExtractionEnhancements.buildDiagnosticReport(
            rawJson = """{"readyState":"complete","paragraphs":10,"detected":0,"bodyLen":200,"hasLoader":false,"inFlight":0}""",
            isOnline = false,
            pageLoadPercent = 100,
            fallbackDetected = 0,
            targetCount = 50,
        )
        assertFalse(offline.isHealthy)
        assertTrue(offline.summaryTitle.contains("الإنترنت"))

        val healthy = VipExtractionEnhancements.buildDiagnosticReport(
            rawJson = """{"readyState":"complete","paragraphs":40,"detected":48,"bodyLen":500,"hasLoader":false,"inFlight":0}""",
            isOnline = true,
            pageLoadPercent = 100,
            fallbackDetected = 48,
            targetCount = 50,
        )
        assertTrue(healthy.isHealthy)
    }

    @Test
    fun `archive serializer and store preserve pin note tag and protect pinned runs`() = runTest {
        val pinnedOld = makeRun(
            id = "pinned_old",
            timestampMs = 1L,
            acceptedNumbers = listOf("01099999999"),
            isPinned = true,
            note = "أفضل جولة",
            tag = "مرجعية",
        )
        val extraRuns = (1..VipRunArchiveSerializer.MAX_ARCHIVED_RUNS + 5).map { idx ->
            makeRun(
                id = "r_$idx",
                timestampMs = (idx + 10).toLong(),
                acceptedNumbers = listOf("0100000000$idx".take(11)),
            )
        }
        val encoded = VipRunArchiveSerializer.encodeList(listOf(pinnedOld) + extraRuns)
        val decoded = VipRunArchiveSerializer.decodeList(encoded)
        val decodedPinned = decoded.find { it.id == "pinned_old" }
        assertNotNull(decodedPinned)
        assertTrue(decodedPinned?.isPinned == true)
        assertEquals("أفضل جولة", decodedPinned?.note)
        assertEquals("مرجعية", decodedPinned?.tag)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = VipRunArchiveStore(context)
        store.clearAll()
        val now = System.currentTimeMillis()
        store.replaceAll(
            listOf(
                makeRun("keep_me", now - 2_000, listOf("01011112222")),
                makeRun("drop_me", now - 1_000, listOf("01033334444")),
            ),
        )
        store.togglePinRun("keep_me")
        store.updateRunNoteAndTag("keep_me", "ملاحظة اختبار", "جولة الفجر")
        store.clearAllForSource(MonitorTarget.RED_URL)
        val afterClear = store.runsFlow.first()
        assertEquals(1, afterClear.size)
        assertEquals("keep_me", afterClear.first().id)
        assertTrue(afterClear.first().isPinned)
        assertEquals("ملاحظة اختبار", afterClear.first().note)
        assertEquals("جولة الفجر", afterClear.first().tag)
        store.clearAll()
    }

    @Test
    fun `checkpoint save read and clear round trips per source url`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = VipSpecPreferencesStore(context)
        val cp = VipExtractionCheckpoint(
            sourceUrl = MonitorTarget.RED_URL,
            numbers = listOf("01012345678", "01087654321"),
            batchNumber = 3,
            scrollIndex = 5,
            targetCount = 120L,
            savedAtMs = 123_456L,
        )
        prefs.saveCheckpoint(cp)
        val read = prefs.readCheckpoint(MonitorTarget.RED_URL)
        assertNotNull(read)
        assertEquals(listOf("01012345678", "01087654321"), read?.numbers)
        assertEquals(3, read?.batchNumber)
        assertEquals(120L, read?.targetCount)

        prefs.clearCheckpoint(MonitorTarget.RED_URL)
        assertNull(prefs.readCheckpoint(MonitorTarget.RED_URL))
    }

    @Test
    fun `shouldArchiveExtractionRun blocks stopped and incomplete runs below target`() {
        assertFalse(
            com.example.vip.shouldArchiveExtractionRun(
                stoppedManually = true,
                hasSortedNumbers = true,
                hasAcceptedNumbers = true,
                detectedCount = 100,
                targetCount = 100L,
            ),
        )
        assertFalse(
            com.example.vip.shouldArchiveExtractionRun(
                stoppedManually = false,
                hasSortedNumbers = true,
                hasAcceptedNumbers = true,
                detectedCount = 99,
                targetCount = 100L,
            ),
        )
        assertTrue(
            com.example.vip.shouldArchiveExtractionRun(
                stoppedManually = false,
                hasSortedNumbers = true,
                hasAcceptedNumbers = true,
                detectedCount = 100,
                targetCount = 100L,
            ),
        )
        assertTrue(
            com.example.vip.shouldArchiveExtractionRun(
                stoppedManually = false,
                hasSortedNumbers = true,
                hasAcceptedNumbers = true,
                detectedCount = 12,
                targetCount = null,
            ),
        )
    }

    @Test
    fun `registryPriorityTier orders Group1 then Dual then accepted then rejected`() {
        val base = com.example.vip.SpecAnalyzer.analyzeHtml(
            rawHtml = """
                <p>01099999999</p>
                <p>01011111111</p>
                <p>01022222222</p>
                <p>01033333333</p>
            """.trimIndent(),
        )
        val nums = base.analyzedNumbers
        assertTrue(nums.size >= 4)

        val rejected = nums[0].copy(
            number = "01010000001",
            primaryRule = null,
            acceptanceStatus = com.example.vip.AcceptanceStatus.REJECTED,
        )
        val refOnly = nums[1].copy(
            number = "01010000002",
            primaryRule = com.example.vip.ClassificationRule.RULE_2_1,
            acceptanceStatus = com.example.vip.AcceptanceStatus.ACCEPTED_REFERENCE_ONLY,
        )
        val dual = nums[2].copy(
            number = "01090000003",
            primaryRule = com.example.vip.ClassificationRule.RULE_2_1,
            acceptanceStatus = com.example.vip.AcceptanceStatus.ACCEPTED_DUAL,
        )
        val group1 = nums[3].copy(
            number = "01099999994",
            primaryRule = com.example.vip.ClassificationRule.RULE_1_1,
            acceptanceStatus = com.example.vip.AcceptanceStatus.ACCEPTED_PATTERN_ONLY,
        )

        val ordered = com.example.ui.vip.sortRegistryNumbers(
            listOf(rejected, refOnly, dual, group1),
            com.example.ui.vip.RegistrySortOrder.ACCEPTED_FIRST,
        ).map { it.number }

        assertEquals(
            listOf("01099999994", "01090000003", "01010000002", "01010000001"),
            ordered,
        )
    }
}
