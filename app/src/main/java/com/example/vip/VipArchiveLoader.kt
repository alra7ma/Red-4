package com.example.vip

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class LoadedArchivedRunBundle(
    val normalizedSource: String,
    val runId: String,
    val result: VipAnalysisResult,
    val comparison: SourceComparisonState,
    val isFirstAfterSurge: Boolean,
    val notice: String,
)

internal suspend fun loadArchivedVipRunBundle(
    run: VipArchivedRun,
    archiveStore: VipRunArchiveStore,
    runsForSource: (String) -> List<VipArchivedRun>,
    computeFirstRunIdsAfterIncrease: (String, List<VipArchivedRun>) -> Set<String>,
): LoadedArchivedRunBundle {
    val runSource = normalizeVipSourceUrl(run.sourceUrl)
    val isMergedAllRuns = run.id == VipRunArchiveSerializer.ALL_RUNS_MERGED_ID
    val result = withContext(Dispatchers.Default) { archiveStore.loadArchivedResult(run) }
    val sourceRuns = runsForSource(runSource)
    val comparison = if (isMergedAllRuns) {
        SourceComparisonState()
    } else {
        computeVipSourceComparison(
            sourceUrl = runSource,
            sourceRuns = sourceRuns,
            activeRunId = run.id,
            analysisResult = result,
        )
    }
    val firstRunIds = computeFirstRunIdsAfterIncrease(runSource, sourceRuns)
    val isFirstAfterSurge = !isMergedAllRuns &&
        (run.isFirstAfterIncrease || isVipRunFirstAfterIncrease(run.id, sourceRuns, firstRunIds))
    val notice = if (isMergedAllRuns) {
        "تم عرض مجموع كل الجولات (${result.acceptedCount} رقم مقبول بدون تكرار)"
    } else {
        "تم استعادة جولة الأرشيف (${run.acceptedCount} رقم مقبول)"
    }
    return LoadedArchivedRunBundle(
        normalizedSource = runSource,
        runId = run.id,
        result = result,
        comparison = comparison,
        isFirstAfterSurge = isFirstAfterSurge,
        notice = notice,
    )
}

internal fun applyLoadedArchivedRunToSession(
    prevSession: VipSourceSession,
    bundle: LoadedArchivedRunBundle,
    updateTabAndNotice: Boolean,
): VipSourceSession = prevSession.copy(
    activeTab = if (updateTabAndNotice) VipTab.REGISTRY else prevSession.activeTab,
    activeRunId = bundle.runId,
    isActiveRunFirstAfterIncrease = bundle.isFirstAfterSurge,
    analysisResult = bundle.result,
    newlyArrivedNumbers = bundle.comparison.newlyArrivedAccepted,
    allAddedAfterIncreaseNumbers = bundle.comparison.allAddedNumbers,
    previousRunForDiffHasAllUnique = bundle.comparison.previousRunHasAllUnique,
    baselineRunTimestampMs = bundle.comparison.baselineRunTimestampMs,
    baselineRunTitle = bundle.comparison.baselineRunTitle,
    isAnalyzing = if (updateTabAndNotice) false else prevSession.isAnalyzing,
    progress = if (updateTabAndNotice) {
        prevSession.progress.copy(completionNotice = bundle.notice, errorText = null)
    } else {
        prevSession.progress
    },
)

internal fun applyLoadedArchivedRunToUiState(
    state: VipNumbersUiState,
    bundle: LoadedArchivedRunBundle,
    updateTabAndNotice: Boolean,
): VipNumbersUiState = state.copy(
    isAnalyzing = if (updateTabAndNotice) false else state.isAnalyzing,
    activeTab = if (updateTabAndNotice) VipTab.REGISTRY else state.activeTab,
    activeRunId = bundle.runId,
    isActiveRunFirstAfterIncrease = bundle.isFirstAfterSurge,
    analysisResult = bundle.result,
    newlyArrivedNumbers = bundle.comparison.newlyArrivedAccepted,
    allAddedAfterIncreaseNumbers = bundle.comparison.allAddedNumbers,
    previousRunForDiffHasAllUnique = bundle.comparison.previousRunHasAllUnique,
    baselineRunTimestampMs = bundle.comparison.baselineRunTimestampMs,
    baselineRunTitle = bundle.comparison.baselineRunTitle,
    progress = if (updateTabAndNotice) {
        state.progress.copy(completionNotice = bundle.notice, errorText = null)
    } else {
        state.progress
    },
)

internal fun buildInitialLaunchUiState(
    state: VipNumbersUiState,
    resolvedUrl: String,
    autoStartOnOpen: Boolean,
    destinationSession: VipSourceSession,
    comparison: SourceComparisonState,
    resolvedRuns: List<VipArchivedRun>,
    firstRunIds: Set<String>,
    vaultEntries: List<VipVaultEntry>,
    expectedTargetCount: Long?,
): VipNumbersUiState = state.copy(
    targetUrl = resolvedUrl,
    activeTab = if (autoStartOnOpen) VipTab.EXTRACT else destinationSession.activeTab,
    pageLoadPercent = 0,
    pageParagraphCount = destinationSession.pageParagraphCount,
    pageDetectedNumbersCount = destinationSession.pageDetectedNumbersCount,
    analysisTelemetry = destinationSession.analysisTelemetry,
    analysisResult = destinationSession.analysisResult,
    newlyArrivedNumbers = comparison.newlyArrivedAccepted,
    allAddedAfterIncreaseNumbers = comparison.allAddedNumbers,
    previousRunForDiffHasAllUnique = comparison.previousRunHasAllUnique,
    baselineRunTimestampMs = comparison.baselineRunTimestampMs,
    baselineRunTitle = comparison.baselineRunTitle,
    activeRunId = destinationSession.activeRunId,
    isActiveRunFirstAfterIncrease = destinationSession.isActiveRunFirstAfterIncrease ||
        isVipRunFirstAfterIncrease(destinationSession.activeRunId, resolvedRuns, firstRunIds),
    isAnalyzing = destinationSession.isAnalyzing,
    archivedRuns = resolvedRuns,
    firstRunIdsAfterIncrease = firstRunIds,
    vaultEntries = vaultEntries,
    progress = if (autoStartOnOpen) {
        VipExtractionProgress(
            isRunning = true,
            stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT,
            targetCount = expectedTargetCount,
            statusText = "جاري البدء تلقائيًا…",
        )
    } else {
        destinationSession.progress.copy(targetCount = expectedTargetCount, errorText = null)
    },
    webReloadToken = state.webReloadToken + 1,
)

internal fun parseExpectedVipHost(url: String): String? =
    runCatching { Uri.parse(url).host?.lowercase() }.getOrNull()
