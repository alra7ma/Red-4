package com.example.vip

import android.app.Application
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.isZeroBaselineAnchor
import com.example.model.ChangeDirection
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import com.example.util.QuietHoursHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.lang.ref.WeakReference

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

private data class SourceComparisonState(
    val newlyArrivedAccepted: Set<String> = emptySet(),
    val allAddedNumbers: Set<String> = emptySet(),
    val baselineRunTimestampMs: Long? = null,
    val baselineRunTitle: String? = null,
    val previousRunHasAllUnique: Boolean = true,
)

private data class VipSourceSession(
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

class VipNumbersViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val vaultStore: VipVaultStore =
        (application as? com.example.RedCounterApp)?.container?.vipVaultStore
            ?: VipVaultStore(appContext)
    private val archiveStore: VipRunArchiveStore =
        (application as? com.example.RedCounterApp)?.container?.vipRunArchiveStore
            ?: VipRunArchiveStore(appContext)
    private val specPrefsStore: VipSpecPreferencesStore =
        (application as? com.example.RedCounterApp)?.container?.vipSpecPrefsStore
            ?: VipSpecPreferencesStore(appContext)
    private val monitorRepository = (application as? com.example.RedCounterApp)?.container?.repository

    private val _uiState = MutableStateFlow(VipNumbersUiState())
    val uiState: StateFlow<VipNumbersUiState> = _uiState.asStateFlow()

    private val sessions = mutableMapOf<String, VipSourceSession>()
    private var allVaultEntries: List<VipVaultEntry> = emptyList()
    private var allArchivedRuns: List<VipArchivedRun> = emptyList()
    private var surgeTimestampsByCounterKey: Map<String, List<Long>> = emptyMap()
    private val autoLoadingSources = mutableSetOf<String>()

    private var activeWebViewRef: WeakReference<WebView>? = null
    private val activeWebView: WebView?
        get() = activeWebViewRef?.get()
    private var pendingAutoStartAfterPageLoad: Boolean = false
    private var lastAutoStartedLaunchUrl: String? = null
    private var autoStartDelayJob: Job? = null
    private var batch2WatchdogJob: Job? = null
    @Volatile
    private var watchdogRetryCount: Int = 0

    private var hasPreparedLaunch: Boolean = false
    private var lastHandledLaunchNonce: Long? = null
    private var expectedTargetCount: Long? = null
    @Volatile
    private var extractionEpoch: Long = 0L
    @Volatile
    private var activeBridgeEpoch: Long = 0L
    @Volatile
    private var activeExtractionSource: String = MonitorTarget.RED_URL
    @Volatile
    private var userStoppedManually: Boolean = false
    @Volatile
    private var activePageTrusted: Boolean = false
    @Volatile
    private var expectedHost: String? = null

    private fun vaultForSource(sourceUrl: String): List<VipVaultEntry> {
        val normalized = normalizeVipSourceUrl(sourceUrl)
        return allVaultEntries.filter { normalizeVipSourceUrl(it.sourceUrl) == normalized }
    }

    private fun runsForSource(sourceUrl: String): List<VipArchivedRun> {
        val normalized = normalizeVipSourceUrl(sourceUrl)
        return allArchivedRuns.filter { normalizeVipSourceUrl(it.sourceUrl) == normalized }
    }

    private fun counterKeyForSource(sourceUrl: String): String {
        val normalized = normalizeVipSourceUrl(sourceUrl)
        return if (normalized == normalizeVipSourceUrl(MonitorTarget.FLEX_URL)) {
            MonitorTarget.KEY_FLEX
        } else {
            MonitorTarget.KEY_RED
        }
    }

    private fun surgeTimestampsForSource(sourceUrl: String): List<Long> =
        surgeTimestampsByCounterKey[counterKeyForSource(sourceUrl)].orEmpty()

    private fun computeFirstRunIdsAfterIncrease(
        sourceUrl: String,
        sourceRuns: List<VipArchivedRun> = runsForSource(sourceUrl),
    ): Set<String> = VipRunArchiveSerializer.findFirstRunIdsAfterIncrease(
        runs = sourceRuns,
        surgeTimestampsMs = surgeTimestampsForSource(sourceUrl),
    )

    private fun snapshotSession(state: VipNumbersUiState, stopRunning: Boolean = false): VipSourceSession =
        VipSourceSession(
            activeTab = state.activeTab,
            progress = if (stopRunning && state.progress.isRunning) {
                state.progress.copy(isRunning = false)
            } else {
                state.progress
            },
            analysisTelemetry = state.analysisTelemetry,
            pageLoadPercent = state.pageLoadPercent,
            pageParagraphCount = state.pageParagraphCount,
            pageDetectedNumbersCount = state.pageDetectedNumbersCount,
            analysisResult = state.analysisResult,
            newlyArrivedNumbers = state.newlyArrivedNumbers,
            allAddedAfterIncreaseNumbers = state.allAddedAfterIncreaseNumbers,
            previousRunForDiffHasAllUnique = state.previousRunForDiffHasAllUnique,
            baselineRunTimestampMs = state.baselineRunTimestampMs,
            baselineRunTitle = state.baselineRunTitle,
            activeRunId = state.activeRunId,
            isActiveRunFirstAfterIncrease = state.isActiveRunFirstAfterIncrease,
            isAnalyzing = state.isAnalyzing,
            expectedTargetCount = expectedTargetCount,
        )

    private fun isRunFirstAfterIncrease(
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

    private fun computeSourceComparison(
        sourceUrl: String,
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
        val sourceRuns = runsForSource(sourceUrl)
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

    init {
        viewModelScope.launch {
            val saved = specPrefsStore.readOnce()
            val normalizedSavedUrl = normalizeVipSourceUrl(saved.targetUrl)
            _uiState.update { state ->
                val resolvedUrl = if (hasPreparedLaunch) {
                    normalizeVipSourceUrl(state.targetUrl)
                } else {
                    normalizedSavedUrl
                }
                val comparison = computeSourceComparison(
                    sourceUrl = resolvedUrl,
                    activeRunId = state.activeRunId,
                    analysisResult = state.analysisResult,
                )
                val resolvedRuns = runsForSource(resolvedUrl)
                val firstRunIds = computeFirstRunIdsAfterIncrease(resolvedUrl, resolvedRuns)
                state.copy(
                    targetUrl = resolvedUrl,
                    extractionMode = saved.extractionMode,
                    liteExtractionMode = true,
                    vaultEntries = vaultForSource(resolvedUrl),
                    archivedRuns = resolvedRuns,
                    firstRunIdsAfterIncrease = firstRunIds,
                    isActiveRunFirstAfterIncrease = isRunFirstAfterIncrease(state.activeRunId, resolvedRuns, firstRunIds),
                    newlyArrivedNumbers = comparison.newlyArrivedAccepted,
                    allAddedAfterIncreaseNumbers = comparison.allAddedNumbers,
                    previousRunForDiffHasAllUnique = comparison.previousRunHasAllUnique,
                    baselineRunTimestampMs = comparison.baselineRunTimestampMs,
                    baselineRunTitle = comparison.baselineRunTitle,
                )
            }
            val activeSourceAfterUpdate = normalizeVipSourceUrl(_uiState.value.targetUrl)
            autoLoadLatestArchivedRunIfNeeded(activeSourceAfterUpdate)
        }
        viewModelScope.launch {
            vaultStore.entriesFlow.collect { entries ->
                allVaultEntries = entries
                _uiState.update { state ->
                    state.copy(vaultEntries = vaultForSource(state.targetUrl))
                }
            }
        }
        viewModelScope.launch {
            archiveStore.runsFlow.collect { runs ->
                allArchivedRuns = runs
                _uiState.update { state ->
                    val activeSource = normalizeVipSourceUrl(state.targetUrl)
                    val sourceRuns = runsForSource(activeSource)
                    val firstRunIds = computeFirstRunIdsAfterIncrease(activeSource, sourceRuns)
                    val comparison = computeSourceComparison(
                        sourceUrl = activeSource,
                        activeRunId = state.activeRunId,
                        analysisResult = state.analysisResult,
                        fallbackNewDrops = state.newlyArrivedNumbers,
                        fallbackAllAdded = state.allAddedAfterIncreaseNumbers,
                        fallbackBaselineMs = state.baselineRunTimestampMs,
                        fallbackBaselineTitle = state.baselineRunTitle,
                        fallbackPrevHasAllUnique = state.previousRunForDiffHasAllUnique,
                    )
                    state.copy(
                        archivedRuns = sourceRuns,
                        firstRunIdsAfterIncrease = firstRunIds,
                        isActiveRunFirstAfterIncrease = isRunFirstAfterIncrease(state.activeRunId, sourceRuns, firstRunIds),
                        newlyArrivedNumbers = comparison.newlyArrivedAccepted,
                        allAddedAfterIncreaseNumbers = comparison.allAddedNumbers,
                        previousRunForDiffHasAllUnique = comparison.previousRunHasAllUnique,
                        baselineRunTimestampMs = comparison.baselineRunTimestampMs,
                        baselineRunTitle = comparison.baselineRunTitle,
                    )
                }
            }
        }
        monitorRepository?.let { repo ->
            viewModelScope.launch {
                combine(repo.allSnapshotsFlow, repo.countersFlow) { snapshots, counters ->
                    val map = HashMap<String, MutableSet<Long>>()
                    val postZeroByCounter = snapshots
                        .groupBy { it.counterKey }
                        .mapValues { (_, list) ->
                            com.example.data.MonitorChainAnalytics.findPostZeroReadingTimestamps(list)
                        }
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
                            ?.let { ts ->
                                map.getOrPut(counter.key) { LinkedHashSet() }.add(ts)
                            }
                    }
                    map.mapValues { (_, set) -> set.sorted() }
                }.collect { groupedSurges ->
                    surgeTimestampsByCounterKey = groupedSurges
                    _uiState.update { state ->
                        val activeSource = normalizeVipSourceUrl(state.targetUrl)
                        val firstRunIds = computeFirstRunIdsAfterIncrease(
                            sourceUrl = activeSource,
                            sourceRuns = state.archivedRuns,
                        )
                        state.copy(
                            firstRunIdsAfterIncrease = firstRunIds,
                            isActiveRunFirstAfterIncrease = isRunFirstAfterIncrease(
                                state.activeRunId,
                                state.archivedRuns,
                                firstRunIds,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun prepareLaunchIfNeeded(
        launchNonce: Long,
        initialUrl: String?,
        autoStartOnOpen: Boolean,
        targetCount: Long? = null,
    ) {
        if (lastHandledLaunchNonce == launchNonce) {
            updateExpectedTargetCount(targetCount)
            return
        }
        lastHandledLaunchNonce = launchNonce
        prepareLaunch(
            initialUrl = initialUrl,
            autoStartOnOpen = autoStartOnOpen,
            targetCount = targetCount,
        )
    }

    fun prepareLaunch(
        initialUrl: String?,
        autoStartOnOpen: Boolean,
        targetCount: Long? = null,
    ) {
        autoStartDelayJob?.cancel()
        batch2WatchdogJob?.cancel()
        watchdogRetryCount = 0
        extractionEpoch += 1L
        activeBridgeEpoch = extractionEpoch
        hasPreparedLaunch = true
        userStoppedManually = false
        activePageTrusted = false
        val previousState = _uiState.value
        val previousSource = normalizeVipSourceUrl(previousState.targetUrl)
        val resolvedUrl = normalizeVipSourceUrl(
            initialUrl?.takeIf { it.startsWith("https://") }
                ?: previousState.targetUrl.ifBlank { MonitorTarget.RED_URL }
        )
        val isSwitchingSource = resolvedUrl != previousSource
        if (isSwitchingSource) {
            sessions[previousSource] = snapshotSession(previousState, stopRunning = true)
            activeWebView?.post {
                activeWebView?.evaluateJavascript(VipBatchScrollScript.buildStopJs(), null)
            }
        }
        activeExtractionSource = resolvedUrl
        val destinationSession = if (isSwitchingSource) {
            sessions[resolvedUrl] ?: VipSourceSession()
        } else {
            snapshotSession(previousState)
        }
        expectedTargetCount = targetCount?.takeIf { it > 0L } ?: destinationSession.expectedTargetCount
        expectedHost = runCatching { Uri.parse(resolvedUrl).host?.lowercase() }.getOrNull()
        pendingAutoStartAfterPageLoad = autoStartOnOpen
        lastAutoStartedLaunchUrl = if (autoStartOnOpen) resolvedUrl else null

        val comparison = computeSourceComparison(
            sourceUrl = resolvedUrl,
            activeRunId = destinationSession.activeRunId,
            analysisResult = destinationSession.analysisResult,
            fallbackNewDrops = destinationSession.newlyArrivedNumbers,
            fallbackAllAdded = destinationSession.allAddedAfterIncreaseNumbers,
            fallbackBaselineMs = destinationSession.baselineRunTimestampMs,
            fallbackBaselineTitle = destinationSession.baselineRunTitle,
            fallbackPrevHasAllUnique = destinationSession.previousRunForDiffHasAllUnique,
        )
        val resolvedRuns = runsForSource(resolvedUrl)
        val firstRunIds = computeFirstRunIdsAfterIncrease(resolvedUrl, resolvedRuns)

        _uiState.update { state ->
            state.copy(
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
                    isRunFirstAfterIncrease(destinationSession.activeRunId, resolvedRuns, firstRunIds),
                isAnalyzing = destinationSession.isAnalyzing,
                archivedRuns = resolvedRuns,
                firstRunIdsAfterIncrease = firstRunIds,
                vaultEntries = vaultForSource(resolvedUrl),
                progress = if (autoStartOnOpen) {
                    VipExtractionProgress(
                        isRunning = true,
                        stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT,
                        targetCount = expectedTargetCount,
                        statusText = "جاري البدء تلقائيًا…",
                    )
                } else {
                    destinationSession.progress.copy(
                        targetCount = expectedTargetCount,
                        errorText = null,
                    )
                },
                webReloadToken = state.webReloadToken + 1,
            )
        }
        autoLoadLatestArchivedRunIfNeeded(resolvedUrl)
        viewModelScope.launch {
            specPrefsStore.saveTargetAndMode(
                targetUrl = resolvedUrl,
                extractionMode = ExtractionMode.BATCH28_UPWARD_SCROLL,
            )
        }
    }

    fun updateExpectedTargetCount(targetCount: Long?) {
        val normalized = targetCount?.takeIf { it > 0L }
        if (expectedTargetCount == normalized && _uiState.value.progress.targetCount == normalized) {
            return
        }
        expectedTargetCount = normalized
        _uiState.update { state ->
            state.copy(progress = state.progress.copy(targetCount = normalized))
        }
        if (_uiState.value.progress.isRunning && activePageTrusted) {
            activeWebView?.post {
                activeWebView?.evaluateJavascript(
                    VipBatchScrollScript.buildUpdateTargetCountJs(normalized),
                    null,
                )
            }
        }
    }

    fun attachWebView(webView: WebView) {
        activeWebViewRef = WeakReference(webView)
    }

    fun detachWebView(webView: WebView) {
        if (activeWebViewRef?.get() === webView) {
            activePageTrusted = false
            activeWebViewRef?.clear()
            activeWebViewRef = null
        }
    }

    override fun onCleared() {
        autoStartDelayJob?.cancel()
        batch2WatchdogJob?.cancel()
        activePageTrusted = false
        activeWebViewRef?.clear()
        activeWebViewRef = null
        super.onCleared()
    }

    fun setActiveTab(tab: VipTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab != VipTab.EXTRACT) {
            autoLoadLatestArchivedRunIfNeeded(_uiState.value.targetUrl)
        }
    }

    private fun selectLatestArchivedRun(sourceRuns: List<VipArchivedRun>): VipArchivedRun? =
        sourceRuns
            .asSequence()
            .filter { it.id != VipRunArchiveSerializer.ALL_RUNS_MERGED_ID && it.acceptedCount > 0 }
            .maxByOrNull { it.timestampMs }

    private fun autoLoadLatestArchivedRunIfNeeded(sourceUrl: String) {
        val normalizedSource = normalizeVipSourceUrl(sourceUrl)
        if (normalizedSource in autoLoadingSources) return
        val isActive = normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizedSource
        val currentResult = if (isActive) {
            _uiState.value.analysisResult
        } else {
            sessions[normalizedSource]?.analysisResult
        }
        val currentAnalyzing = if (isActive) {
            _uiState.value.isAnalyzing
        } else {
            sessions[normalizedSource]?.isAnalyzing == true
        }
        if (currentAnalyzing) return
        if (currentResult != null && currentResult.acceptedCount > 0) return

        val latestRun = selectLatestArchivedRun(runsForSource(normalizedSource)) ?: return
        val currentRunId = if (isActive) _uiState.value.activeRunId else sessions[normalizedSource]?.activeRunId
        if (currentRunId == latestRun.id && currentResult != null && currentResult.acceptedCount > 0) return

        autoLoadingSources.add(normalizedSource)
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    archiveStore.loadArchivedResult(latestRun)
                }
                val comparison = computeSourceComparison(
                    sourceUrl = normalizedSource,
                    activeRunId = latestRun.id,
                    analysisResult = result,
                )
                val sourceRuns = runsForSource(normalizedSource)
                val firstRunIds = computeFirstRunIdsAfterIncrease(normalizedSource, sourceRuns)
                val isFirstAfterSurge = latestRun.isFirstAfterIncrease ||
                    isRunFirstAfterIncrease(latestRun.id, sourceRuns, firstRunIds)

                val prevSession = sessions[normalizedSource] ?: VipSourceSession()
                val canUpdateSession = !prevSession.isAnalyzing &&
                    (prevSession.analysisResult == null || prevSession.analysisResult.acceptedCount == 0)
                if (canUpdateSession) {
                    sessions[normalizedSource] = prevSession.copy(
                        activeRunId = latestRun.id,
                        isActiveRunFirstAfterIncrease = isFirstAfterSurge,
                        analysisResult = result,
                        newlyArrivedNumbers = comparison.newlyArrivedAccepted,
                        allAddedAfterIncreaseNumbers = comparison.allAddedNumbers,
                        previousRunForDiffHasAllUnique = comparison.previousRunHasAllUnique,
                        baselineRunTimestampMs = comparison.baselineRunTimestampMs,
                        baselineRunTitle = comparison.baselineRunTitle,
                    )
                }

                if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizedSource) {
                    _uiState.update { state ->
                        if (state.isAnalyzing || (state.analysisResult != null && state.analysisResult.acceptedCount > 0)) {
                            state
                        } else {
                            state.copy(
                                activeRunId = latestRun.id,
                                isActiveRunFirstAfterIncrease = isFirstAfterSurge,
                                analysisResult = result,
                                newlyArrivedNumbers = comparison.newlyArrivedAccepted,
                                allAddedAfterIncreaseNumbers = comparison.allAddedNumbers,
                                previousRunForDiffHasAllUnique = comparison.previousRunHasAllUnique,
                                baselineRunTimestampMs = comparison.baselineRunTimestampMs,
                                baselineRunTitle = comparison.baselineRunTitle,
                            )
                        }
                    }
                }
            } finally {
                autoLoadingSources.remove(normalizedSource)
            }
        }
    }

    fun setLiteExtractionMode(enabled: Boolean) {
        _uiState.update { it.copy(liteExtractionMode = true) }
        viewModelScope.launch {
            specPrefsStore.saveLiteExtractionMode(true)
        }
    }

    fun loadArchivedRun(run: VipArchivedRun) {
        val runSource = normalizeVipSourceUrl(run.sourceUrl)
        val isMergedAllRuns = run.id == VipRunArchiveSerializer.ALL_RUNS_MERGED_ID
        viewModelScope.launch {
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == runSource) {
                _uiState.update { it.copy(isAnalyzing = true) }
            }
            val result = withContext(Dispatchers.Default) {
                archiveStore.loadArchivedResult(run)
            }
            val comparison = if (isMergedAllRuns) {
                SourceComparisonState()
            } else {
                computeSourceComparison(
                    sourceUrl = runSource,
                    activeRunId = run.id,
                    analysisResult = result,
                )
            }
            val sourceRuns = runsForSource(runSource)
            val firstRunIds = computeFirstRunIdsAfterIncrease(runSource, sourceRuns)
            val isFirstAfterSurge = !isMergedAllRuns &&
                (run.isFirstAfterIncrease || isRunFirstAfterIncrease(run.id, sourceRuns, firstRunIds))
            val notice = if (isMergedAllRuns) {
                "تم عرض مجموع كل الجولات (${result.acceptedCount} رقم مقبول بدون تكرار)"
            } else {
                "تم استعادة جولة الأرشيف (${run.acceptedCount} رقم مقبول)"
            }
            val prevSession = sessions[runSource] ?: VipSourceSession()
            val updatedSession = prevSession.copy(
                activeTab = VipTab.REGISTRY,
                activeRunId = run.id,
                isActiveRunFirstAfterIncrease = isFirstAfterSurge,
                analysisResult = result,
                newlyArrivedNumbers = comparison.newlyArrivedAccepted,
                allAddedAfterIncreaseNumbers = comparison.allAddedNumbers,
                previousRunForDiffHasAllUnique = comparison.previousRunHasAllUnique,
                baselineRunTimestampMs = comparison.baselineRunTimestampMs,
                baselineRunTitle = comparison.baselineRunTitle,
                isAnalyzing = false,
                progress = prevSession.progress.copy(
                    completionNotice = notice,
                    errorText = null,
                ),
            )
            sessions[runSource] = updatedSession
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == runSource) {
                _uiState.update { state ->
                    state.copy(
                        isAnalyzing = false,
                        activeTab = VipTab.REGISTRY,
                        activeRunId = run.id,
                        isActiveRunFirstAfterIncrease = isFirstAfterSurge,
                        analysisResult = result,
                        newlyArrivedNumbers = comparison.newlyArrivedAccepted,
                        allAddedAfterIncreaseNumbers = comparison.allAddedNumbers,
                        previousRunForDiffHasAllUnique = comparison.previousRunHasAllUnique,
                        baselineRunTimestampMs = comparison.baselineRunTimestampMs,
                        baselineRunTitle = comparison.baselineRunTitle,
                        progress = state.progress.copy(
                            completionNotice = notice,
                            errorText = null,
                        ),
                    )
                }
            }
        }
    }

    fun deleteArchivedRun(runId: String) {
        if (_uiState.value.activeRunId == runId) {
            _uiState.update {
                it.copy(
                    activeRunId = null,
                    isActiveRunFirstAfterIncrease = false,
                    analysisResult = null,
                    newlyArrivedNumbers = emptySet(),
                    allAddedAfterIncreaseNumbers = emptySet(),
                    baselineRunTimestampMs = null,
                    baselineRunTitle = null,
                )
            }
        }
        viewModelScope.launch {
            archiveStore.deleteRun(runId)
        }
    }

    fun clearArchivedRuns() {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch {
            archiveStore.clearAllForSource(activeSource)
        }
    }

    fun updatePageLoadPercent(percent: Int) {
        _uiState.update { it.copy(pageLoadPercent = percent.coerceIn(0, 100)) }
    }

    fun onWebProgressChanged(percent: Int, currentUrl: String?) {
        val clamped = percent.coerceIn(0, 100)
        updatePageLoadPercent(clamped)
        if (pendingAutoStartAfterPageLoad &&
            clamped >= 85 &&
            currentUrl != null &&
            currentUrl != "about:blank" &&
            currentUrl.startsWith("https://")
        ) {
            pendingAutoStartAfterPageLoad = false
            scheduleDelayedAutoStart()
        }
    }

    private fun scheduleDelayedAutoStart() {
        if (userStoppedManually) return
        autoStartDelayJob?.cancel()
        _uiState.update { state ->
            state.copy(
                progress = state.progress.copy(
                    isRunning = true,
                    statusText = "جاري بدء الفرز الصاروخي…",
                    errorText = null,
                )
            )
        }
        autoStartDelayJob = viewModelScope.launch {
            delay(150L)
            if (!userStoppedManually && activeWebView != null) {
                startBatchScrollExtraction(allowEarlyDomStart = true, isAutoTrigger = true)
            }
        }
    }

    private fun isTrustedVipPageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (parsed.scheme?.equals("https", ignoreCase = true) != true) return false
        val host = parsed.host?.lowercase() ?: return false
        val configuredHost = expectedHost ?: runCatching {
            Uri.parse(_uiState.value.targetUrl).host?.lowercase()
        }.getOrNull()
        return configuredHost != null && host == configuredHost
    }

    fun reloadAndStartExtraction(resetWatchdogRetries: Boolean = true) {
        autoStartDelayJob?.cancel()
        batch2WatchdogJob?.cancel()
        if (resetWatchdogRetries) {
            watchdogRetryCount = 0
        }
        extractionEpoch += 1L
        activeBridgeEpoch = extractionEpoch
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        activeExtractionSource = activeSource
        userStoppedManually = false
        activePageTrusted = false
        pendingAutoStartAfterPageLoad = true
        lastAutoStartedLaunchUrl = activeSource
        expectedHost = runCatching { Uri.parse(activeSource).host?.lowercase() }.getOrNull()
        activeWebView?.post {
            activeWebView?.evaluateJavascript(VipBatchScrollScript.buildStopJs(), null)
        }
        _uiState.update {
            it.copy(
                activeTab = VipTab.EXTRACT,
                pageLoadPercent = 0,
                progress = VipExtractionProgress(
                    isRunning = true,
                    stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT,
                    targetCount = expectedTargetCount,
                    statusText = "جاري التحديث والفرز…",
                ),
                webReloadToken = it.webReloadToken + 1,
            )
        }
    }

    fun onWebPageStarted(url: String? = null) {
        activePageTrusted = if (url != null) isTrustedVipPageUrl(url) else false
        updatePageLoadPercent(10)
    }

    fun onWebPageError(message: String) {
        autoStartDelayJob?.cancel()
        batch2WatchdogJob?.cancel()
        activePageTrusted = false
        pendingAutoStartAfterPageLoad = false
        _uiState.update { state ->
            state.copy(
                progress = state.progress.copy(
                    isRunning = false,
                    errorText = "تعذر تحميل صفحة الأرقام: $message",
                ),
            )
        }
    }

    fun onWebPageFinished(loadedUrl: String?) {
        val trusted = isTrustedVipPageUrl(loadedUrl)
        activePageTrusted = trusted
        updatePageLoadPercent(100)
        if (!trusted) {
            pendingAutoStartAfterPageLoad = false
            return
        }
        inspectParagraphCounts()
        if (pendingAutoStartAfterPageLoad) {
            pendingAutoStartAfterPageLoad = false
            scheduleDelayedAutoStart()
        }
    }

    fun inspectParagraphCounts() {
        if (!activePageTrusted) return
        val wv = activeWebView ?: return
        wv.post {
            if (!activePageTrusted) return@post
            wv.evaluateJavascript(VipBatchScrollScript.buildCountParagraphsJs()) { rawJson ->
                val clean = rawJson?.trim('"')?.replace("\\\"", "\"")?.replace("\\\\", "\\")
                    ?: return@evaluateJavascript
                runCatching {
                    val obj = JSONObject(clean)
                    val paragraphs = obj.optInt("paragraphs", 0)
                    val detected = obj.optInt("detected", 0)
                    _uiState.update {
                        it.copy(
                            pageParagraphCount = paragraphs,
                            pageDetectedNumbersCount = detected,
                        )
                    }
                }
            }
        }
    }

    fun startBatchScrollExtraction(
        allowEarlyDomStart: Boolean = true,
        isAutoTrigger: Boolean = false,
    ) {
        if (!isAutoTrigger) {
            autoStartDelayJob?.cancel()
            watchdogRetryCount = 0
        }
        val wv = activeWebView
        if (wv == null) {
            _uiState.update {
                it.copy(
                    progress = it.progress.copy(
                        isRunning = false,
                        errorText = "المحرك غير جاهز بعد، أعد المحاولة بعد لحظة.",
                    )
                )
            }
            return
        }
        val minReadyPercent = if (allowEarlyDomStart) 85 else 99
        if (_uiState.value.pageLoadPercent in 1 until minReadyPercent) {
            pendingAutoStartAfterPageLoad = true
            _uiState.update {
                it.copy(
                    progress = VipExtractionProgress(
                        isRunning = true,
                        stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT,
                        targetCount = expectedTargetCount,
                        statusText = "بانتظار جاهزية الصفحة…",
                    )
                )
            }
            return
        }
        pendingAutoStartAfterPageLoad = false
        userStoppedManually = false
        extractionEpoch += 1L
        activeBridgeEpoch = extractionEpoch
        activeExtractionSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        val targetSnapshot = expectedTargetCount
        _uiState.update {
            it.copy(
                progress = VipExtractionProgress(
                    isRunning = true,
                    batchNumber = 1,
                    scrollIndex = 0,
                    stagnantCount = 0,
                    stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT,
                    detectedCount = 0,
                    targetCount = targetSnapshot,
                    statusText = if (targetSnapshot != null) {
                        "فرز نحو $targetSnapshot…"
                    } else {
                        "جاري الفرز…"
                    },
                )
            )
        }
        wv.post {
            wv.evaluateJavascript(
                VipBatchScrollScript.buildBatch28ScrollJs(
                    targetCount = targetSnapshot,
                    liteMode = true,
                    preScrollDelayMs = 0L,
                ),
                null,
            )
        }
        batch2WatchdogJob?.cancel()
        batch2WatchdogJob = viewModelScope.launch {
            delay(6_000L)
            val snap = _uiState.value
            if (snap.progress.isRunning &&
                !snap.isAnalyzing &&
                snap.progress.batchNumber < 2 &&
                !userStoppedManually &&
                watchdogRetryCount < 10
            ) {
                watchdogRetryCount += 1
                reloadAndStartExtraction(resetWatchdogRetries = false)
            }
        }
    }

    fun stopBatchScrollExtraction() {
        autoStartDelayJob?.cancel()
        batch2WatchdogJob?.cancel()
        pendingAutoStartAfterPageLoad = false
        userStoppedManually = true
        _uiState.update {
            it.copy(
                progress = it.progress.copy(
                    isRunning = false,
                    statusText = "تم إيقاف الاستخراج",
                )
            )
        }
        val wv = activeWebView ?: return
        wv.post {
            wv.evaluateJavascript(VipBatchScrollScript.buildStopJs()) { rawResult ->
                val result = rawResult?.trim('"')
                if (result == "stopped_idle") {
                    _uiState.update { state ->
                        state.copy(
                            isAnalyzing = false,
                            progress = state.progress.copy(
                                isRunning = false,
                                completionNotice = if (state.analysisResult == null) {
                                    "تم إيقاف الاستخراج"
                                } else {
                                    state.progress.completionNotice
                                },
                            ),
                        )
                    }
                }
            }
        }
    }

    fun toggleVaultItem(item: AnalyzedNumber, onToggled: (Boolean) -> Unit = {}) {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch {
            val added = vaultStore.toggleNumber(
                number = item.number,
                groupCode = item.primaryGroup.code,
                ruleCode = item.primaryRule?.code.orEmpty(),
                sourceUrl = activeSource,
            )
            onToggled(added)
        }
    }

    fun updateVaultNote(number: String, note: String) {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch {
            vaultStore.updateNote(number, note, sourceUrl = activeSource)
        }
    }

    fun addAllAcceptedToVault(
        items: List<AnalyzedNumber>,
        onCompleted: (Int) -> Unit = {},
    ) {
        if (items.isEmpty()) {
            onCompleted(0)
            return
        }
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch {
            val addedCount = vaultStore.addAll(
                items = items,
                sourceUrl = activeSource,
            )
            onCompleted(addedCount)
        }
    }

    fun removeFromVault(number: String) {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch {
            vaultStore.removeNumber(number, sourceUrl = activeSource)
        }
    }

    fun clearVault() {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch {
            vaultStore.clearAllForSource(activeSource)
        }
    }

    private fun runHtmlAnalysis(
        sourceUrl: String,
        html: String,
        completionNotice: String?,
        stoppedManually: Boolean,
    ) {
        val normalizedSource = normalizeVipSourceUrl(sourceUrl)
        viewModelScope.launch {
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizedSource) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = true,
                        analysisTelemetry = VipAnalysisTelemetry(),
                    )
                }
            }
            var lastTelemetryEmitMs = 0L
            val result = withContext(Dispatchers.Default) {
                SpecAnalyzer.analyzeHtmlFast(
                    rawHtml = html,
                    includeExtendedPartitions = isFlexVipSource(normalizedSource),
                ) { telemetry ->
                    val nowMs = System.currentTimeMillis()
                    val isTerminal = telemetry.analyzedCount >= telemetry.totalCount
                    if (!isTerminal && nowMs - lastTelemetryEmitMs < 75L) return@analyzeHtmlFast
                    lastTelemetryEmitMs = nowMs
                    if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizedSource) {
                        _uiState.update { state ->
                            if (state.analysisTelemetry.analyzedCount == telemetry.analyzedCount &&
                                state.analysisTelemetry.totalCount == telemetry.totalCount
                            ) state else state.copy(analysisTelemetry = telemetry)
                        }
                    }
                }
            }
            val hasSortedNumbers = result.analyzedNumbers.isNotEmpty()
            val hasAcceptedNumbers = result.acceptedCount > 0

            val savedRun = if (hasSortedNumbers && hasAcceptedNumbers) {
                val sourceTitle = vipSourceDisplayTitle(normalizedSource)
                val isFirstAfterIncrease = VipRunArchiveSerializer.shouldMarkNewRunAsFirstAfterIncrease(
                    existingRunsForSource = runsForSource(normalizedSource),
                    surgeTimestampsMs = surgeTimestampsForSource(normalizedSource),
                    newRunTimestampMs = result.analyzedAtMs,
                )
                runCatching {
                    archiveStore.saveRun(
                        result = result,
                        sourceTitle = sourceTitle,
                        sourceUrl = normalizedSource,
                        isAutoSnapshot = false,
                        isFirstAfterIncrease = isFirstAfterIncrease,
                    )
                }.getOrNull()
            } else null

            val comparison = if (hasAcceptedNumbers) {
                computeSourceComparison(
                    sourceUrl = normalizedSource,
                    activeRunId = savedRun?.id,
                    analysisResult = result,
                )
            } else {
                SourceComparisonState()
            }
            val savedIsFirstAfterSurge = savedRun?.isFirstAfterIncrease == true

            if (hasAcceptedNumbers && comparison.newlyArrivedAccepted.isNotEmpty()) {
                val newGroup1Numbers = result.analyzedNumbers
                    .asSequence()
                    .filter {
                        it.isAccepted &&
                            it.primaryGroup == ClassificationGroup.GROUP_1 &&
                            it.number in comparison.newlyArrivedAccepted
                    }
                    .map { it.number }
                    .distinct()
                    .toList()
                if (newGroup1Numbers.isNotEmpty()) {
                    runCatching {
                        val prefs = monitorRepository?.preferencesFlow?.first()
                        val alertsEnabled = prefs?.alertOnGroup1NewNumbers ?: true
                        val inQuiet = prefs?.let {
                            it.quietHoursEnabled && QuietHoursHelper.isWithinQuietHours(
                                nowMs = System.currentTimeMillis(),
                                startMinutes = it.quietStartMinutes,
                                endMinutes = it.quietEndMinutes,
                            )
                        } ?: false
                        if (alertsEnabled && !inQuiet) {
                            val preset = if (normalizedSource == MonitorTarget.FLEX_URL) {
                                MonitorPreset.VODAFONE_FLEX
                            } else {
                                MonitorPreset.VODAFONE_RED
                            }
                            NotificationHelper(appContext).showGroup1VipAlert(
                                sourceTitle = vipSourceDisplayTitle(normalizedSource),
                                resolvedPreset = preset,
                                newGroup1Numbers = newGroup1Numbers,
                                vibrationEnabled = prefs?.vibrationEnabled ?: true,
                                alertToneUriString = prefs?.alertToneUri.orEmpty(),
                            )
                        }
                    }
                }
            }

            val prevSession = sessions[normalizedSource] ?: VipSourceSession()
            val shouldReplaceSessionResult = hasAcceptedNumbers
            val updatedSession = prevSession.copy(
                isAnalyzing = false,
                activeTab = if (shouldReplaceSessionResult) VipTab.REGISTRY else prevSession.activeTab,
                activeRunId = if (shouldReplaceSessionResult) (savedRun?.id ?: prevSession.activeRunId) else prevSession.activeRunId,
                isActiveRunFirstAfterIncrease = if (shouldReplaceSessionResult) {
                    savedIsFirstAfterSurge
                } else {
                    prevSession.isActiveRunFirstAfterIncrease
                },
                analysisResult = if (shouldReplaceSessionResult) {
                    result
                } else {
                    prevSession.analysisResult
                },
                newlyArrivedNumbers = if (shouldReplaceSessionResult) comparison.newlyArrivedAccepted else prevSession.newlyArrivedNumbers,
                allAddedAfterIncreaseNumbers = if (shouldReplaceSessionResult) comparison.allAddedNumbers else prevSession.allAddedAfterIncreaseNumbers,
                previousRunForDiffHasAllUnique = if (shouldReplaceSessionResult) comparison.previousRunHasAllUnique else prevSession.previousRunForDiffHasAllUnique,
                baselineRunTimestampMs = if (shouldReplaceSessionResult) comparison.baselineRunTimestampMs else prevSession.baselineRunTimestampMs,
                baselineRunTitle = if (shouldReplaceSessionResult) comparison.baselineRunTitle else prevSession.baselineRunTitle,
                pageParagraphCount = maxOf(prevSession.pageParagraphCount, result.extraction.sourceParagraphCount),
                pageDetectedNumbersCount = if (hasSortedNumbers) {
                    result.analyzedNumbers.size
                } else {
                    prevSession.pageDetectedNumbersCount
                },
                progress = prevSession.progress.copy(
                    isRunning = false,
                    completionNotice = completionNotice,
                    errorText = if (!hasSortedNumbers && !stoppedManually) {
                        "لم يتم العثور على أرقام 010xxxxxxxx."
                    } else null,
                ),
            )
            sessions[normalizedSource] = updatedSession

            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizedSource) {
                _uiState.update { state ->
                    val shouldReplaceStateResult = hasAcceptedNumbers
                    state.copy(
                        isAnalyzing = false,
                        activeTab = if (shouldReplaceStateResult) VipTab.REGISTRY else state.activeTab,
                        activeRunId = if (shouldReplaceStateResult) (savedRun?.id ?: state.activeRunId) else state.activeRunId,
                        isActiveRunFirstAfterIncrease = if (shouldReplaceStateResult) {
                            savedIsFirstAfterSurge
                        } else {
                            state.isActiveRunFirstAfterIncrease
                        },
                        analysisResult = if (shouldReplaceStateResult) {
                            result
                        } else {
                            state.analysisResult
                        },
                        newlyArrivedNumbers = if (shouldReplaceStateResult) comparison.newlyArrivedAccepted else state.newlyArrivedNumbers,
                        allAddedAfterIncreaseNumbers = if (shouldReplaceStateResult) comparison.allAddedNumbers else state.allAddedAfterIncreaseNumbers,
                        previousRunForDiffHasAllUnique = if (shouldReplaceStateResult) comparison.previousRunHasAllUnique else state.previousRunForDiffHasAllUnique,
                        baselineRunTimestampMs = if (shouldReplaceStateResult) comparison.baselineRunTimestampMs else state.baselineRunTimestampMs,
                        baselineRunTitle = if (shouldReplaceStateResult) comparison.baselineRunTitle else state.baselineRunTitle,
                        pageParagraphCount = maxOf(state.pageParagraphCount, result.extraction.sourceParagraphCount),
                        pageDetectedNumbersCount = if (hasSortedNumbers) {
                            result.analyzedNumbers.size
                        } else {
                            state.pageDetectedNumbersCount
                        },
                        progress = state.progress.copy(
                            isRunning = false,
                            completionNotice = completionNotice,
                            errorText = if (!hasSortedNumbers && !stoppedManually) {
                                "لم يتم العثور على أرقام 010xxxxxxxx."
                            } else null,
                        ),
                    )
                }
            }
            if (!hasAcceptedNumbers) {
                autoLoadLatestArchivedRunIfNeeded(normalizedSource)
            }
        }
    }

    inner class WebExtractorJsBridge {
        @JavascriptInterface
        fun onProgress(
            batch: Int,
            scrollIndex: Int,
            stagnant: Int,
            detectedCount: Int,
            paragraphCount: Int,
            message: String,
        ) {
            if (!activePageTrusted || userStoppedManually || activeBridgeEpoch != extractionEpoch) return
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) != activeExtractionSource) return
            if (batch >= 2) {
                batch2WatchdogJob?.cancel()
                watchdogRetryCount = 0
            }
            _uiState.update { state ->
                state.copy(
                    pageParagraphCount = maxOf(state.pageParagraphCount, paragraphCount),
                    pageDetectedNumbersCount = detectedCount,
                    progress = state.progress.copy(
                        isRunning = true,
                        batchNumber = batch,
                        scrollIndex = scrollIndex,
                        stagnantCount = stagnant,
                        stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT,
                        detectedCount = detectedCount,
                        targetCount = expectedTargetCount,
                        statusText = message,
                        errorText = null,
                    ),
                )
            }
        }

        @JavascriptInterface
        fun onFinished(htmlChunks: String, detectedCount: Int, reason: String) {
            if (!activePageTrusted || activeBridgeEpoch != extractionEpoch) return
            val runSource = activeExtractionSource
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) != runSource) return
            batch2WatchdogJob?.cancel()
            val wasManualStop = userStoppedManually
            _uiState.update { state ->
                state.copy(
                    progress = state.progress.copy(
                        isRunning = false,
                        detectedCount = detectedCount,
                        statusText = reason,
                    )
                )
            }
            runHtmlAnalysis(
                sourceUrl = runSource,
                html = htmlChunks,
                completionNotice = reason,
                stoppedManually = wasManualStop,
            )
        }

        @JavascriptInterface
        fun onError(errorMessage: String) {
            if (!activePageTrusted || activeBridgeEpoch != extractionEpoch) return
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) != activeExtractionSource) return
            batch2WatchdogJob?.cancel()
            _uiState.update { state ->
                state.copy(
                    progress = state.progress.copy(
                        isRunning = false,
                        errorText = "تعذر السحب التلقائي: $errorMessage",
                    )
                )
            }
        }
    }
}
