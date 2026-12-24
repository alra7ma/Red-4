package com.example.vip

import android.net.Uri
import com.example.data.MonitorChainAnalytics
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.isZeroBaselineAnchor
import com.example.model.ChangeDirection
import com.example.model.CounterProfile
import com.example.model.MonitorTarget

data class VipNumbersUiState(
    val targetUrl: String = MonitorTarget.RED_URL,
    val extractionMode: ExtractionMode = ExtractionMode.BATCH28_UPWARD_SCROLL,
    val liteExtractionMode: Boolean = true,
    val activeTab: VipTab = VipTab.EXTRACT,
    val progress: VipExtractionProgress = VipExtractionProgress(),
    val analysisTelemetry: VipAnalysisTelemetry = VipAnalysisTelemetry(),
    val pageLoadPercent: Int = 0,
    val pageParagraphCount: Int = 0,
    val pageDetectedNumbersCount: Int = 0,
    val analysisResult: VipAnalysisResult? = null,
    val newlyArrivedNumbers: Set<String> = emptySet(),
    val baselineRunTimestampMs: Long? = null,
    val baselineRunTitle: String? = null,
    val archivedRuns: List<VipArchivedRun> = emptyList(),
    val firstRunIdsAfterIncrease: Set<String> = emptySet(),
    val activeRunId: String? = null,
    val isActiveRunFirstAfterIncrease: Boolean = false,
    val allAddedAfterIncreaseNumbers: Set<String> = emptySet(),
    val previousRunForDiffHasAllUnique: Boolean = true,
    val isAnalyzing: Boolean = false,
    val vaultEntries: List<VipVaultEntry> = emptyList(),
    val webReloadToken: Int = 0,
)

internal data class SourceComparisonState(
    val newlyArrivedAccepted: Set<String> = emptySet(),
    val allAddedNumbers: Set<String> = emptySet(),
    val baselineRunTimestampMs: Long? = null,
    val baselineRunTitle: String? = null,
    val previousRunHasAllUnique: Boolean = true,
)

internal data class VipSourceSession(
    val activeTab: VipTab = VipTab.EXTRACT,
    val progress: VipExtractionProgress = VipExtractionProgress(),
    val analysisTelemetry: VipAnalysisTelemetry = VipAnalysisTelemetry(),
    val pageLoadPercent: Int = 0,
    val pageParagraphCount: Int = 0,
    val pageDetectedNumbersCount: Int = 0,
    val analysisResult: VipAnalysisResult? = null,
    val newlyArrivedNumbers: Set<String> = emptySet(),
    val allAddedAfterIncreaseNumbers: Set<String> = emptySet(),
    val previousRunForDiffHasAllUnique: Boolean = true,
    val baselineRunTimestampMs: Long? = null,
    val baselineRunTitle: String? = null,
    val activeRunId: String? = null,
    val isActiveRunFirstAfterIncrease: Boolean = false,
    val isAnalyzing: Boolean = false,
    val expectedTargetCount: Long? = null,
)

internal fun VipNumbersUiState.toSourceSession(
    expectedTargetCount: Long?,
    stopRunning: Boolean = false,
): VipSourceSession = VipSourceSession(
    activeTab = activeTab,
    progress = if (stopRunning && progress.isRunning) progress.copy(isRunning = false) else progress,
    analysisTelemetry = analysisTelemetry,
    pageLoadPercent = pageLoadPercent,
    pageParagraphCount = pageParagraphCount,
    pageDetectedNumbersCount = pageDetectedNumbersCount,
    analysisResult = analysisResult,
    newlyArrivedNumbers = newlyArrivedNumbers,
    allAddedAfterIncreaseNumbers = allAddedAfterIncreaseNumbers,
    previousRunForDiffHasAllUnique = previousRunForDiffHasAllUnique,
    baselineRunTimestampMs = baselineRunTimestampMs,
    baselineRunTitle = baselineRunTitle,
    activeRunId = activeRunId,
    isActiveRunFirstAfterIncrease = isActiveRunFirstAfterIncrease,
    isAnalyzing = isAnalyzing,
    expectedTargetCount = expectedTargetCount,
)

internal fun vipCounterKeyForSource(sourceUrl: String): String {
    val normalized = normalizeVipSourceUrl(sourceUrl)
    return if (normalized == normalizeVipSourceUrl(MonitorTarget.FLEX_URL)) {
        MonitorTarget.KEY_FLEX
    } else {
        MonitorTarget.KEY_RED
    }
}

internal fun selectLatestArchivedVipRun(sourceRuns: List<VipArchivedRun>): VipArchivedRun? =
    sourceRuns
        .asSequence()
        .filter { it.id != VipRunArchiveSerializer.ALL_RUNS_MERGED_ID && it.acceptedCount > 0 }
        .maxByOrNull { it.timestampMs }

internal fun isVipRunFirstAfterIncrease(
    activeRunId: String?,
    sourceRuns: List<VipArchivedRun>,
    firstRunIds: Set<String>,
): Boolean {
    if (activeRunId == null || activeRunId == VipRunArchiveSerializer.ALL_RUNS_MERGED_ID) {
        return false
    }
    if (activeRunId in firstRunIds) return true
    return sourceRuns.any { it.id == activeRunId && it.isFirstAfterIncrease }
}

internal fun computeVipSourceComparison(
    sourceUrl: String,
    sourceRuns: List<VipArchivedRun>,
    activeRunId: String?,
    analysisResult: VipAnalysisResult?,
    fallbackNewDrops: Set<String> = emptySet(),
    fallbackAllAdded: Set<String> = emptySet(),
    fallbackBaselineMs: Long? = null,
    fallbackBaselineTitle: String? = null,
    fallbackPrevHasAllUnique: Boolean = true,
): SourceComparisonState {
    if (activeRunId == VipRunArchiveSerializer.ALL_RUNS_MERGED_ID) {
        return SourceComparisonState()
    }
    val baseline = VipRunArchiveSerializer.findPreviousRunBefore(
        runs = sourceRuns,
        currentRunId = activeRunId,
        currentTimestampMs = analysisResult?.analyzedAtMs,
        sourceUrl = sourceUrl,
    )
    val currentAll = analysisResult
        ?.analyzedNumbers
        ?.asSequence()
        ?.map { it.number }
        ?.toSet()
        .orEmpty()
    val currentAccepted = analysisResult
        ?.analyzedNumbers
        ?.asSequence()
        ?.filter { it.isAccepted }
        ?.map { it.number }
        ?.toSet()
        .orEmpty()
    val newDrops = if (currentAccepted.isNotEmpty() && baseline != null) {
        VipRunArchiveSerializer.computeNewDropSet(
            currentAccepted = currentAccepted,
            previousAccepted = baseline.acceptedNumbers.toSet(),
        )
    } else if (baseline == null) {
        emptySet()
    } else {
        fallbackNewDrops
    }
    val allDiff = if (currentAll.isNotEmpty() && baseline != null) {
        VipRunArchiveSerializer.computeAllAddedSincePreviousRun(
            currentAllNumbers = currentAll,
            previousRun = baseline,
        )
    } else if (baseline == null) {
        VipRunArchiveSerializer.AllAddedNumbersDiff(
            addedNumbers = emptySet(),
            previousRunHasAllUnique = true,
        )
    } else {
        VipRunArchiveSerializer.AllAddedNumbersDiff(
            addedNumbers = fallbackAllAdded,
            previousRunHasAllUnique = fallbackPrevHasAllUnique,
        )
    }
    return SourceComparisonState(
        newlyArrivedAccepted = newDrops,
        allAddedNumbers = allDiff.addedNumbers,
        baselineRunTimestampMs = baseline?.timestampMs ?: fallbackBaselineMs,
        baselineRunTitle = baseline?.sourceTitle ?: fallbackBaselineTitle,
        previousRunHasAllUnique = allDiff.previousRunHasAllUnique,
    )
}

internal fun computeSurgeTimestampsByCounterKey(
    snapshots: List<MonitorSnapshotEntity>,
    counters: List<CounterProfile>,
): Map<String, List<Long>> {
    val map = HashMap<String, MutableSet<Long>>()
    val postZeroByCounter = snapshots
        .groupBy { it.counterKey }
        .mapValues { (_, list) -> MonitorChainAnalytics.findPostZeroReadingTimestamps(list) }
    for (snap in snapshots) {
        if (snap.isZeroBaselineAnchor()) continue
        val excluded = postZeroByCounter[snap.counterKey].orEmpty()
        if (snap.timestampMs in excluded) continue
        if (snap.direction == ChangeDirection.INCREASED &&
            snap.delta >= MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong() &&
            (snap.currentCount ?: 0L) >= MonitorTarget.MIN_VALID_COUNT &&
            snap.previousCount != null &&
            snap.previousCount >= MonitorTarget.MIN_VALID_COUNT
        ) {
            map.getOrPut(snap.counterKey) { LinkedHashSet() }.add(snap.timestampMs)
        }
    }
    for (counter in counters) {
        val excluded = postZeroByCounter[counter.key].orEmpty()
        counter.stats.lastSuddenIncreaseTimestampMs
            ?.takeIf { it !in excluded }
            ?.let { ts -> map.getOrPut(counter.key) { LinkedHashSet() }.add(ts) }
    }
    return map.mapValues { (_, set) -> set.sorted() }
}

internal fun isTrustedVipPageUrl(
    url: String?,
    expectedHost: String?,
    fallbackTargetUrl: String,
): Boolean {
    if (url.isNullOrBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    if (parsed.scheme?.equals("https", ignoreCase = true) != true) return false
    val host = parsed.host?.lowercase() ?: return false
    val configuredHost = expectedHost ?: runCatching {
        Uri.parse(fallbackTargetUrl).host?.lowercase()
    }.getOrNull()
    return configuredHost != null && host == configuredHost
}
