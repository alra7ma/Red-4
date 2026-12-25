package com.example.vip

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal fun parseVipParagraphCountJson(rawJson: String?): Pair<Int, Int>? {
    val clean = rawJson?.trim('"')?.replace("\\\"", "\"")?.replace("\\\\", "\\")
        ?: return null
    return runCatching {
        val obj = JSONObject(clean)
        obj.optInt("paragraphs", 0) to obj.optInt("detected", 0)
    }.getOrNull()
}

internal fun applyVipAnalysisToSession(
    prevSession: VipSourceSession,
    result: VipAnalysisResult,
    savedRun: VipArchivedRun?,
    comparison: SourceComparisonState,
    completionNotice: String?,
    stoppedManually: Boolean,
): VipSourceSession {
    val hasSortedNumbers = result.analyzedNumbers.isNotEmpty()
    val hasAcceptedNumbers = result.acceptedCount > 0
    val savedIsFirstAfterSurge = savedRun?.isFirstAfterIncrease == true
    return prevSession.copy(
        isAnalyzing = false,
        activeTab = if (hasAcceptedNumbers) VipTab.REGISTRY else prevSession.activeTab,
        activeRunId = if (hasAcceptedNumbers) (savedRun?.id ?: prevSession.activeRunId) else prevSession.activeRunId,
        isActiveRunFirstAfterIncrease = if (hasAcceptedNumbers) savedIsFirstAfterSurge else prevSession.isActiveRunFirstAfterIncrease,
        analysisResult = if (hasAcceptedNumbers) result else prevSession.analysisResult,
        newlyArrivedNumbers = if (hasAcceptedNumbers) comparison.newlyArrivedAccepted else prevSession.newlyArrivedNumbers,
        allAddedAfterIncreaseNumbers = if (hasAcceptedNumbers) comparison.allAddedNumbers else prevSession.allAddedAfterIncreaseNumbers,
        previousRunForDiffHasAllUnique = if (hasAcceptedNumbers) comparison.previousRunHasAllUnique else prevSession.previousRunForDiffHasAllUnique,
        baselineRunTimestampMs = if (hasAcceptedNumbers) comparison.baselineRunTimestampMs else prevSession.baselineRunTimestampMs,
        baselineRunTitle = if (hasAcceptedNumbers) comparison.baselineRunTitle else prevSession.baselineRunTitle,
        pageParagraphCount = maxOf(prevSession.pageParagraphCount, result.extraction.sourceParagraphCount),
        pageDetectedNumbersCount = if (hasSortedNumbers) result.analyzedNumbers.size else prevSession.pageDetectedNumbersCount,
        progress = prevSession.progress.copy(
            isRunning = false,
            completionNotice = completionNotice,
            errorText = if (!hasSortedNumbers && !stoppedManually) "لم يتم العثور على أرقام 010xxxxxxxx." else null,
        ),
    )
}

internal fun applyVipAnalysisToUiState(
    state: VipNumbersUiState,
    result: VipAnalysisResult,
    savedRun: VipArchivedRun?,
    comparison: SourceComparisonState,
    completionNotice: String?,
    stoppedManually: Boolean,
): VipNumbersUiState {
    val hasSortedNumbers = result.analyzedNumbers.isNotEmpty()
    val hasAcceptedNumbers = result.acceptedCount > 0
    val savedIsFirstAfterSurge = savedRun?.isFirstAfterIncrease == true
    return state.copy(
        isAnalyzing = false,
        activeTab = if (hasAcceptedNumbers) VipTab.REGISTRY else state.activeTab,
        activeRunId = if (hasAcceptedNumbers) (savedRun?.id ?: state.activeRunId) else state.activeRunId,
        isActiveRunFirstAfterIncrease = if (hasAcceptedNumbers) savedIsFirstAfterSurge else state.isActiveRunFirstAfterIncrease,
        analysisResult = if (hasAcceptedNumbers) result else state.analysisResult,
        newlyArrivedNumbers = if (hasAcceptedNumbers) comparison.newlyArrivedAccepted else state.newlyArrivedNumbers,
        allAddedAfterIncreaseNumbers = if (hasAcceptedNumbers) comparison.allAddedNumbers else state.allAddedAfterIncreaseNumbers,
        previousRunForDiffHasAllUnique = if (hasAcceptedNumbers) comparison.previousRunHasAllUnique else state.previousRunForDiffHasAllUnique,
        baselineRunTimestampMs = if (hasAcceptedNumbers) comparison.baselineRunTimestampMs else state.baselineRunTimestampMs,
        baselineRunTitle = if (hasAcceptedNumbers) comparison.baselineRunTitle else state.baselineRunTitle,
        pageParagraphCount = maxOf(state.pageParagraphCount, result.extraction.sourceParagraphCount),
        pageDetectedNumbersCount = if (hasSortedNumbers) result.analyzedNumbers.size else state.pageDetectedNumbersCount,
        progress = state.progress.copy(
            isRunning = false,
            completionNotice = completionNotice,
            errorText = if (!hasSortedNumbers && !stoppedManually) "لم يتم العثور على أرقام 010xxxxxxxx." else null,
        ),
    )
}

internal fun shouldArchiveExtractionRun(
    stoppedManually: Boolean,
    hasSortedNumbers: Boolean,
    hasAcceptedNumbers: Boolean,
    detectedCount: Int,
    targetCount: Long?,
): Boolean {
    if (stoppedManually || !hasSortedNumbers || !hasAcceptedNumbers) return false
    val safeTarget = targetCount?.takeIf { it > 0L }
    return safeTarget == null || detectedCount.toLong() >= safeTarget
}

internal suspend fun analyzeAndArchiveVipHtml(
    normalizedSource: String,
    html: String,
    archiveStore: VipRunArchiveStore,
    runsForSource: (String) -> List<VipArchivedRun>,
    surgeTimestampsForSource: (String) -> List<Long>,
    stoppedManually: Boolean = false,
    detectedCount: Int = 0,
    targetCount: Long? = null,
    onTelemetry: (VipAnalysisTelemetry) -> Unit,
): Triple<VipAnalysisResult, VipArchivedRun?, SourceComparisonState> {
    var lastTelemetryEmitMs = 0L
    val result = withContext(Dispatchers.Default) {
        SpecAnalyzer.analyzeHtmlFast(
            rawHtml = html,
            includeExtendedPartitions = isFlexVipSource(normalizedSource),
        ) { telemetry ->
            val nowMs = System.currentTimeMillis()
            val isTerminal = telemetry.analyzedCount >= telemetry.totalCount
            if (!isTerminal && nowMs - lastTelemetryEmitMs < 32L) return@analyzeHtmlFast
            lastTelemetryEmitMs = nowMs
            onTelemetry(telemetry)
        }
    }
    val hasSortedNumbers = result.analyzedNumbers.isNotEmpty()
    val hasAcceptedNumbers = result.acceptedCount > 0
    val effectiveDetectedCount = maxOf(detectedCount, result.analyzedNumbers.size)
    val shouldArchive = shouldArchiveExtractionRun(
        stoppedManually = stoppedManually,
        hasSortedNumbers = hasSortedNumbers,
        hasAcceptedNumbers = hasAcceptedNumbers,
        detectedCount = effectiveDetectedCount,
        targetCount = targetCount,
    )
    val savedRun = if (shouldArchive) {
        val isFirstAfterIncrease = VipRunArchiveSerializer.shouldMarkNewRunAsFirstAfterIncrease(
            existingRunsForSource = runsForSource(normalizedSource),
            surgeTimestampsMs = surgeTimestampsForSource(normalizedSource),
            newRunTimestampMs = result.analyzedAtMs,
        )
        runCatching {
            archiveStore.saveRun(
                result = result,
                sourceTitle = vipSourceDisplayTitle(normalizedSource),
                sourceUrl = normalizedSource,
                isAutoSnapshot = false,
                isFirstAfterIncrease = isFirstAfterIncrease,
            )
        }.getOrNull()
    } else {
        null
    }
    val comparison = if (hasAcceptedNumbers) {
        computeVipSourceComparison(
            sourceUrl = normalizedSource,
            sourceRuns = runsForSource(normalizedSource),
            activeRunId = savedRun?.id,
            analysisResult = result,
        )
    } else {
        SourceComparisonState()
    }
    return Triple(result, savedRun, comparison)
}
