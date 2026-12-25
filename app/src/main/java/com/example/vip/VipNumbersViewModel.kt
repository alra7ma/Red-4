package com.example.vip

import android.app.Application
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.MonitorTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

class VipNumbersViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val container = (application as? com.example.RedCounterApp)?.container
    private val vaultStore: VipVaultStore = container?.vipVaultStore ?: VipVaultStore(appContext)
    private val archiveStore: VipRunArchiveStore = container?.vipRunArchiveStore ?: VipRunArchiveStore(appContext)
    private val specPrefsStore: VipSpecPreferencesStore = container?.vipSpecPrefsStore ?: VipSpecPreferencesStore(appContext)
    private val monitorRepository = container?.repository

    private val _uiState = MutableStateFlow(VipNumbersUiState())
    val uiState: StateFlow<VipNumbersUiState> = _uiState.asStateFlow()

    private val sessions = mutableMapOf<String, VipSourceSession>()
    private var allVaultEntries: List<VipVaultEntry> = emptyList()
    private var allArchivedRuns: List<VipArchivedRun> = emptyList()
    private var surgeTimestampsByCounterKey: Map<String, List<Long>> = emptyMap()
    private val autoLoadingSources = mutableSetOf<String>()

    private var activeWebViewRef: WeakReference<WebView>? = null
    private val activeWebView: WebView? get() = activeWebViewRef?.get()
    private var pendingAutoStartAfterPageLoad: Boolean = false
    private var lastAutoStartedLaunchUrl: String? = null
    private var autoStartDelayJob: Job? = null
    private var batch2WatchdogJob: Job? = null
    @Volatile private var watchdogRetryCount: Int = 0
    private var hasPreparedLaunch: Boolean = false
    private var lastHandledLaunchNonce: Long? = null
    private var expectedTargetCount: Long? = null
    @Volatile private var extractionEpoch: Long = 0L
    @Volatile private var activeBridgeEpoch: Long = 0L
    @Volatile private var activeExtractionSource: String = MonitorTarget.RED_URL
    @Volatile private var userStoppedManually: Boolean = false
    @Volatile private var isPausedManually: Boolean = false
    @Volatile private var lastCheckpointSaveMs: Long = 0L
    @Volatile private var activePageTrusted: Boolean = false
    @Volatile private var expectedHost: String? = null

    private fun vaultForSource(sourceUrl: String): List<VipVaultEntry> =
        allVaultEntries.filter { normalizeVipSourceUrl(it.sourceUrl) == normalizeVipSourceUrl(sourceUrl) }

    private fun runsForSource(sourceUrl: String): List<VipArchivedRun> =
        allArchivedRuns.filter { normalizeVipSourceUrl(it.sourceUrl) == normalizeVipSourceUrl(sourceUrl) }

    private fun surgeTimestampsForSource(sourceUrl: String): List<Long> =
        surgeTimestampsByCounterKey[vipCounterKeyForSource(sourceUrl)].orEmpty()

    private fun computeFirstRunIdsAfterIncrease(
        sourceUrl: String,
        sourceRuns: List<VipArchivedRun> = runsForSource(sourceUrl),
    ): Set<String> = VipRunArchiveSerializer.findFirstRunIdsAfterIncrease(sourceRuns, surgeTimestampsForSource(sourceUrl))

    private fun compareForSource(
        sourceUrl: String,
        activeRunId: String?,
        analysisResult: VipAnalysisResult?,
        fallbackNewDrops: Set<String> = emptySet(),
        fallbackAllAdded: Set<String> = emptySet(),
        fallbackBaselineMs: Long? = null,
        fallbackBaselineTitle: String? = null,
        fallbackPrevHasAllUnique: Boolean = true,
    ): SourceComparisonState = computeVipSourceComparison(
        sourceUrl, runsForSource(sourceUrl), activeRunId, analysisResult,
        fallbackNewDrops, fallbackAllAdded, fallbackBaselineMs, fallbackBaselineTitle, fallbackPrevHasAllUnique,
    )

    init {
        viewModelScope.launch {
            val saved = specPrefsStore.readOnce()
            val normalizedSavedUrl = normalizeVipSourceUrl(saved.targetUrl)
            _uiState.update { state ->
                val resolvedUrl = if (hasPreparedLaunch) normalizeVipSourceUrl(state.targetUrl) else normalizedSavedUrl
                val cmp = compareForSource(resolvedUrl, state.activeRunId, state.analysisResult)
                val resolvedRuns = runsForSource(resolvedUrl)
                val firstRunIds = computeFirstRunIdsAfterIncrease(resolvedUrl, resolvedRuns)
                state.copy(
                    targetUrl = resolvedUrl,
                    extractionMode = saved.extractionMode,
                    liteExtractionMode = true,
                    vaultEntries = vaultForSource(resolvedUrl),
                    archivedRuns = resolvedRuns,
                    firstRunIdsAfterIncrease = firstRunIds,
                    isActiveRunFirstAfterIncrease = isVipRunFirstAfterIncrease(state.activeRunId, resolvedRuns, firstRunIds),
                    newlyArrivedNumbers = cmp.newlyArrivedAccepted,
                    allAddedAfterIncreaseNumbers = cmp.allAddedNumbers,
                    previousRunForDiffHasAllUnique = cmp.previousRunHasAllUnique,
                    baselineRunTimestampMs = cmp.baselineRunTimestampMs,
                    baselineRunTitle = cmp.baselineRunTitle,
                )
            }
            autoLoadLatestArchivedRunIfNeeded(normalizeVipSourceUrl(_uiState.value.targetUrl))
            refreshCheckpointBanner(normalizeVipSourceUrl(_uiState.value.targetUrl))
        }
        viewModelScope.launch {
            vaultStore.entriesFlow.collect { entries ->
                allVaultEntries = entries
                _uiState.update { it.copy(vaultEntries = vaultForSource(it.targetUrl)) }
            }
        }
        viewModelScope.launch {
            archiveStore.runsFlow.collect { runs ->
                allArchivedRuns = runs
                _uiState.update { state ->
                    val activeSource = normalizeVipSourceUrl(state.targetUrl)
                    val sourceRuns = runsForSource(activeSource)
                    val firstRunIds = computeFirstRunIdsAfterIncrease(activeSource, sourceRuns)
                    val cmp = compareForSource(
                        activeSource, state.activeRunId, state.analysisResult, state.newlyArrivedNumbers,
                        state.allAddedAfterIncreaseNumbers, state.baselineRunTimestampMs, state.baselineRunTitle,
                        state.previousRunForDiffHasAllUnique,
                    )
                    state.copy(
                        archivedRuns = sourceRuns,
                        firstRunIdsAfterIncrease = firstRunIds,
                        isActiveRunFirstAfterIncrease = isVipRunFirstAfterIncrease(state.activeRunId, sourceRuns, firstRunIds),
                        newlyArrivedNumbers = cmp.newlyArrivedAccepted,
                        allAddedAfterIncreaseNumbers = cmp.allAddedNumbers,
                        previousRunForDiffHasAllUnique = cmp.previousRunHasAllUnique,
                        baselineRunTimestampMs = cmp.baselineRunTimestampMs,
                        baselineRunTitle = cmp.baselineRunTitle,
                    )
                }
            }
        }
        monitorRepository?.let { repo ->
            viewModelScope.launch {
                combine(repo.allSnapshotsFlow, repo.countersFlow) { snapshots, counters ->
                    computeSurgeTimestampsByCounterKey(snapshots, counters)
                }.flowOn(Dispatchers.Default).collect { grouped ->
                    surgeTimestampsByCounterKey = grouped
                    _uiState.update { state ->
                        val firstRunIds = computeFirstRunIdsAfterIncrease(normalizeVipSourceUrl(state.targetUrl), state.archivedRuns)
                        state.copy(
                            firstRunIdsAfterIncrease = firstRunIds,
                            isActiveRunFirstAfterIncrease = isVipRunFirstAfterIncrease(state.activeRunId, state.archivedRuns, firstRunIds),
                        )
                    }
                }
            }
        }
    }

    fun prepareLaunchIfNeeded(launchNonce: Long, initialUrl: String?, autoStartOnOpen: Boolean, targetCount: Long? = null) {
        if (lastHandledLaunchNonce == launchNonce) {
            updateExpectedTargetCount(targetCount)
            return
        }
        val effectiveAutoStart = autoStartOnOpen && launchNonce > 0L
        lastHandledLaunchNonce = launchNonce
        prepareLaunch(initialUrl, effectiveAutoStart, targetCount)
    }

    fun cancelPendingAutoStart() {
        autoStartDelayJob?.cancel()
        autoStartDelayJob = null
        pendingAutoStartAfterPageLoad = false
        lastAutoStartedLaunchUrl = null
    }

    fun prepareLaunch(initialUrl: String?, autoStartOnOpen: Boolean, targetCount: Long? = null) {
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
        val resolvedUrl = normalizeVipSourceUrl(initialUrl?.takeIf { it.startsWith("https://") } ?: previousState.targetUrl.ifBlank { MonitorTarget.RED_URL })
        val isSwitching = resolvedUrl != previousSource
        if (isSwitching) {
            sessions[previousSource] = previousState.toSourceSession(expectedTargetCount, stopRunning = true)
            activeWebView?.post { activeWebView?.evaluateJavascript(VipBatchScrollScript.buildStopJs(), null) }
        }
        activeExtractionSource = resolvedUrl
        val destination = if (isSwitching) sessions[resolvedUrl] ?: VipSourceSession() else previousState.toSourceSession(expectedTargetCount)
        expectedTargetCount = targetCount?.takeIf { it > 0L } ?: destination.expectedTargetCount
        expectedHost = parseExpectedVipHost(resolvedUrl)
        pendingAutoStartAfterPageLoad = autoStartOnOpen
        lastAutoStartedLaunchUrl = if (autoStartOnOpen) resolvedUrl else null
        val cmp = compareForSource(
            resolvedUrl, destination.activeRunId, destination.analysisResult, destination.newlyArrivedNumbers,
            destination.allAddedAfterIncreaseNumbers, destination.baselineRunTimestampMs,
            destination.baselineRunTitle, destination.previousRunForDiffHasAllUnique,
        )
        val resolvedRuns = runsForSource(resolvedUrl)
        val firstRunIds = computeFirstRunIdsAfterIncrease(resolvedUrl, resolvedRuns)
        _uiState.update { state ->
            buildInitialLaunchUiState(
                state, resolvedUrl, autoStartOnOpen, destination, cmp, resolvedRuns,
                firstRunIds, vaultForSource(resolvedUrl), expectedTargetCount,
            )
        }
        autoLoadLatestArchivedRunIfNeeded(resolvedUrl)
        refreshCheckpointBanner(resolvedUrl)
        viewModelScope.launch { specPrefsStore.saveTargetAndMode(resolvedUrl, ExtractionMode.BATCH28_UPWARD_SCROLL) }
    }

    fun updateExpectedTargetCount(targetCount: Long?) {
        val normalized = targetCount?.takeIf { it > 0L }
        if (expectedTargetCount == normalized && _uiState.value.progress.targetCount == normalized) return
        expectedTargetCount = normalized
        _uiState.update { it.copy(progress = it.progress.copy(targetCount = normalized)) }
        if (_uiState.value.progress.isRunning && activePageTrusted) {
            activeWebView?.post { activeWebView?.evaluateJavascript(VipBatchScrollScript.buildUpdateTargetCountJs(normalized), null) }
        }
    }

    fun attachWebView(webView: WebView) { activeWebViewRef = WeakReference(webView) }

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
        if (tab != VipTab.EXTRACT) autoLoadLatestArchivedRunIfNeeded(_uiState.value.targetUrl)
    }

    private fun autoLoadLatestArchivedRunIfNeeded(sourceUrl: String) {
        val normalized = normalizeVipSourceUrl(sourceUrl)
        if (normalized in autoLoadingSources) return
        val isActive = normalizeVipSourceUrl(_uiState.value.targetUrl) == normalized
        val curResult = if (isActive) _uiState.value.analysisResult else sessions[normalized]?.analysisResult
        val curAnalyzing = if (isActive) _uiState.value.isAnalyzing else sessions[normalized]?.isAnalyzing == true
        if (curAnalyzing || (curResult != null && curResult.acceptedCount > 0)) return
        val latestRun = selectLatestArchivedVipRun(runsForSource(normalized)) ?: return
        val curRunId = if (isActive) _uiState.value.activeRunId else sessions[normalized]?.activeRunId
        if (curRunId == latestRun.id && curResult != null && curResult.acceptedCount > 0) return
        autoLoadingSources.add(normalized)
        viewModelScope.launch {
            try {
                val bundle = loadArchivedVipRunBundle(latestRun, archiveStore, ::runsForSource, ::computeFirstRunIdsAfterIncrease)
                val prev = sessions[normalized] ?: VipSourceSession()
                if (!prev.isAnalyzing && (prev.analysisResult == null || prev.analysisResult.acceptedCount == 0)) {
                    sessions[normalized] = applyLoadedArchivedRunToSession(prev, bundle, updateTabAndNotice = false)
                }
                if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalized) {
                    _uiState.update { state ->
                        if (state.isAnalyzing || (state.analysisResult != null && state.analysisResult.acceptedCount > 0)) state
                        else applyLoadedArchivedRunToUiState(state, bundle, updateTabAndNotice = false)
                    }
                }
            } finally {
                autoLoadingSources.remove(normalized)
            }
        }
    }

    fun setLiteExtractionMode(enabled: Boolean) {
        _uiState.update { it.copy(liteExtractionMode = true) }
        viewModelScope.launch { specPrefsStore.saveLiteExtractionMode(true) }
    }

    fun loadArchivedRun(run: VipArchivedRun) {
        val runSource = normalizeVipSourceUrl(run.sourceUrl)
        viewModelScope.launch {
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == runSource) _uiState.update { it.copy(isAnalyzing = true) }
            val bundle = loadArchivedVipRunBundle(run, archiveStore, ::runsForSource, ::computeFirstRunIdsAfterIncrease)
            sessions[runSource] = applyLoadedArchivedRunToSession(sessions[runSource] ?: VipSourceSession(), bundle, updateTabAndNotice = true)
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == runSource) {
                _uiState.update { state -> applyLoadedArchivedRunToUiState(state, bundle, updateTabAndNotice = true) }
            }
        }
    }

    fun deleteArchivedRun(runId: String) {
        if (_uiState.value.activeRunId == runId) {
            _uiState.update {
                it.copy(
                    activeRunId = null, isActiveRunFirstAfterIncrease = false, analysisResult = null,
                    newlyArrivedNumbers = emptySet(), allAddedAfterIncreaseNumbers = emptySet(),
                    baselineRunTimestampMs = null, baselineRunTitle = null,
                )
            }
        }
        viewModelScope.launch { archiveStore.deleteRun(runId) }
    }

    fun clearArchivedRuns() {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch { archiveStore.clearAllForSource(activeSource) }
    }
    fun togglePinRun(runId: String) { viewModelScope.launch { archiveStore.togglePinRun(runId) } }
    fun updateRunNoteAndTag(runId: String, note: String, tag: String) {
        viewModelScope.launch { archiveStore.updateRunNoteAndTag(runId, note, tag) }
    }
    private fun refreshCheckpointBanner(sourceUrl: String) {
        viewModelScope.launch {
            val cp = specPrefsStore.readCheckpoint(sourceUrl)
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizeVipSourceUrl(sourceUrl)) {
                _uiState.update { it.copy(progress = it.progress.copy(hasCheckpoint = cp != null, checkpointDetectedCount = cp?.numbers?.size ?: 0)) }
            }
        }
    }

    fun updatePageLoadPercent(percent: Int) { _uiState.update { it.copy(pageLoadPercent = percent.coerceIn(0, 100)) } }

    fun onWebProgressChanged(percent: Int, currentUrl: String?) {
        val clamped = percent.coerceIn(0, 100); updatePageLoadPercent(clamped)
        if (pendingAutoStartAfterPageLoad && clamped >= 85 && currentUrl != null && currentUrl != "about:blank" && currentUrl.startsWith("https://")) {
            pendingAutoStartAfterPageLoad = false; scheduleDelayedAutoStart()
        }
    }

    private fun scheduleDelayedAutoStart() {
        if (userStoppedManually) return
        autoStartDelayJob?.cancel()
        _uiState.update { it.copy(progress = it.progress.copy(isRunning = true, statusText = "جاري بدء الفرز الصاروخي…", errorText = null)) }
        autoStartDelayJob = viewModelScope.launch { if (!userStoppedManually && activeWebView != null) startBatchScrollExtraction(true, true) }
    }

    fun reloadAndStartExtraction(resetWatchdogRetries: Boolean = true) {
        autoStartDelayJob?.cancel(); batch2WatchdogJob?.cancel()
        if (resetWatchdogRetries) watchdogRetryCount = 0
        extractionEpoch += 1L; activeBridgeEpoch = extractionEpoch
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        activeExtractionSource = activeSource; userStoppedManually = false; activePageTrusted = false
        pendingAutoStartAfterPageLoad = true; lastAutoStartedLaunchUrl = activeSource; expectedHost = parseExpectedVipHost(activeSource)
        activeWebView?.post { activeWebView?.evaluateJavascript(VipBatchScrollScript.buildStopJs(), null) }
        _uiState.update {
            it.copy(activeTab = VipTab.EXTRACT, pageLoadPercent = 0, webReloadToken = it.webReloadToken + 1,
                progress = VipExtractionProgress(isRunning = true, stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT, targetCount = expectedTargetCount, statusText = "جاري التحديث والفرز…"))
        }
    }

    fun onWebPageStarted(url: String? = null) {
        activePageTrusted = if (url != null) isTrustedVipPageUrl(url, expectedHost, _uiState.value.targetUrl) else false
        updatePageLoadPercent(10)
    }

    fun onWebPageError(message: String) {
        autoStartDelayJob?.cancel(); batch2WatchdogJob?.cancel(); activePageTrusted = false; pendingAutoStartAfterPageLoad = false
        _uiState.update { it.copy(progress = it.progress.copy(isRunning = false, errorText = "تعذر تحميل صفحة الأرقام: $message")) }
    }

    fun onWebPageFinished(loadedUrl: String?) {
        val trusted = isTrustedVipPageUrl(loadedUrl, expectedHost, _uiState.value.targetUrl)
        activePageTrusted = trusted; updatePageLoadPercent(100)
        if (!trusted) { pendingAutoStartAfterPageLoad = false; return }
        inspectParagraphCounts()
        if (pendingAutoStartAfterPageLoad) { pendingAutoStartAfterPageLoad = false; scheduleDelayedAutoStart() }
    }

    fun inspectParagraphCounts() {
        if (!activePageTrusted) return
        val wv = activeWebView ?: return
        wv.post {
            if (!activePageTrusted) return@post
            wv.evaluateJavascript(VipBatchScrollScript.buildCountParagraphsJs()) { rawJson ->
                val (paragraphs, detected) = parseVipParagraphCountJson(rawJson) ?: return@evaluateJavascript
                _uiState.update { it.copy(pageParagraphCount = paragraphs, pageDetectedNumbersCount = detected) }
            }
        }
    }

    fun startBatchScrollExtraction(allowEarlyDomStart: Boolean = true, isAutoTrigger: Boolean = false, seedNumbers: List<String> = emptyList()) {
        if (!isAutoTrigger) { autoStartDelayJob?.cancel(); watchdogRetryCount = 0 }
        val wv = activeWebView ?: run {
            _uiState.update { it.copy(progress = it.progress.copy(isRunning = false, errorText = "المحرك غير جاهز بعد، أعد المحاولة بعد لحظة.")) }; return
        }
        if (_uiState.value.pageLoadPercent in 1 until (if (allowEarlyDomStart) 85 else 99)) {
            pendingAutoStartAfterPageLoad = true
            _uiState.update { it.copy(progress = VipExtractionProgress(isRunning = true, stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT, targetCount = expectedTargetCount, statusText = "بانتظار جاهزية الصفحة…")) }
            return
        }
        pendingAutoStartAfterPageLoad = false; userStoppedManually = false; isPausedManually = false
        extractionEpoch += 1L; activeBridgeEpoch = extractionEpoch
        activeExtractionSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        val targetSnapshot = expectedTargetCount
        _uiState.update {
            it.copy(progress = VipExtractionProgress(isRunning = true, isPaused = false, batchNumber = 1, detectedCount = seedNumbers.size,
                stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT, targetCount = targetSnapshot,
                statusText = if (seedNumbers.isNotEmpty()) "استئناف من ${seedNumbers.size} رقم…" else if (targetSnapshot != null) "فرز نحو $targetSnapshot…" else "جاري الفرز…"))
        }
        wv.post { wv.evaluateJavascript(VipBatchScrollScript.buildBatch28ScrollJs(targetSnapshot, liteMode = true, preScrollDelayMs = 0L, seedNumbers = seedNumbers), null) }
        batch2WatchdogJob?.cancel()
        batch2WatchdogJob = viewModelScope.launch {
            delay(12_000L)
            val snap = _uiState.value
            if (snap.progress.isRunning && !snap.progress.isPaused && !snap.isAnalyzing && snap.progress.batchNumber < 2 && !userStoppedManually && watchdogRetryCount < 10) {
                watchdogRetryCount += 1; reloadAndStartExtraction(resetWatchdogRetries = false)
            }
        }
    }

    fun pauseBatchScrollExtraction() {
        val snap = _uiState.value
        if (!snap.progress.isRunning || snap.progress.isPaused) return
        isPausedManually = true; batch2WatchdogJob?.cancel()
        _uiState.update { it.copy(progress = it.progress.copy(isPaused = true, statusText = "تم إيقاف الفحص مؤقتاً")) }
        activeWebView?.post { activeWebView?.evaluateJavascript(VipBatchScrollScript.buildPauseJs(), null) }
        captureCheckpointFromWebView(activeWebView, activeExtractionSource, snap.progress.batchNumber, snap.progress.scrollIndex, expectedTargetCount) { cp ->
            viewModelScope.launch { specPrefsStore.saveCheckpoint(cp); refreshCheckpointBanner(cp.sourceUrl) }
        }
    }

    fun resumeBatchScrollExtraction() {
        if (!_uiState.value.progress.isPaused) return
        isPausedManually = false
        _uiState.update { it.copy(progress = it.progress.copy(isPaused = false, statusText = "جاري استكمال الفرز…")) }
        activeWebView?.post {
            activeWebView?.evaluateJavascript(VipBatchScrollScript.buildResumeJs()) { raw ->
                if (raw?.trim('"') == "idle") resumeFromSavedCheckpoint()
            }
        }
    }

    fun resumeFromSavedCheckpoint() {
        val source = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch {
            val cp = specPrefsStore.readCheckpoint(source) ?: run { startBatchScrollExtraction(); return@launch }
            expectedTargetCount = cp.targetCount ?: expectedTargetCount
            startBatchScrollExtraction(allowEarlyDomStart = true, isAutoTrigger = false, seedNumbers = cp.numbers)
        }
    }

    fun discardSavedCheckpoint() {
        val source = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch {
            specPrefsStore.clearCheckpoint(source)
            _uiState.update { it.copy(progress = it.progress.copy(hasCheckpoint = false, checkpointDetectedCount = 0)) }
        }
    }

    fun runExtractionDiagnostics(onResult: (VipDiagnosticReport) -> Unit) {
        val s = _uiState.value
        runLiveExtractionDiagnostics(appContext, activeWebView, s.pageLoadPercent, maxOf(s.pageDetectedNumbersCount, s.progress.detectedCount), expectedTargetCount, onResult)
    }

    fun stopBatchScrollExtraction() {
        autoStartDelayJob?.cancel(); batch2WatchdogJob?.cancel(); pendingAutoStartAfterPageLoad = false; userStoppedManually = true; isPausedManually = false
        _uiState.update { it.copy(progress = it.progress.copy(isRunning = false, isPaused = false, statusText = "تم إيقاف الاستخراج")) }
        val wv = activeWebView ?: return
        wv.post {
            wv.evaluateJavascript(VipBatchScrollScript.buildStopJs()) { rawResult ->
                if (rawResult?.trim('"') == "stopped_idle") {
                    _uiState.update { s ->
                        s.copy(isAnalyzing = false, progress = s.progress.copy(isRunning = false, isPaused = false,
                            completionNotice = s.progress.completionNotice ?: if (s.analysisResult == null) "تم إيقاف الاستخراج" else null))
                    }
                }
            }
        }
    }

    fun toggleVaultItem(item: AnalyzedNumber, onToggled: (Boolean) -> Unit = {}) {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch { onToggled(vaultStore.toggleNumber(item.number, item.primaryGroup.code, item.primaryRule?.code.orEmpty(), activeSource)) }
    }
    fun updateVaultNote(number: String, note: String) {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch { vaultStore.updateNote(number, note, sourceUrl = activeSource) }
    }
    fun addAllAcceptedToVault(items: List<AnalyzedNumber>, onCompleted: (Int) -> Unit = {}) {
        if (items.isEmpty()) { onCompleted(0); return }
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch { onCompleted(vaultStore.addAll(items = items, sourceUrl = activeSource)) }
    }
    fun removeFromVault(number: String) {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch { vaultStore.removeNumber(number, sourceUrl = activeSource) }
    }
    fun clearVault() {
        val activeSource = normalizeVipSourceUrl(_uiState.value.targetUrl)
        viewModelScope.launch { vaultStore.clearAllForSource(activeSource) }
    }

    private fun runHtmlAnalysis(sourceUrl: String, html: String, completionNotice: String?, stoppedManually: Boolean, detectedCount: Int, targetCount: Long?) {
        val normalizedSource = normalizeVipSourceUrl(sourceUrl)
        viewModelScope.launch {
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizedSource) _uiState.update { it.copy(isAnalyzing = true, analysisTelemetry = VipAnalysisTelemetry()) }
            val (result, savedRun, cmp) = analyzeAndArchiveVipHtml(normalizedSource, html, archiveStore, ::runsForSource, ::surgeTimestampsForSource, stoppedManually, detectedCount, targetCount) { telemetry ->
                if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizedSource) {
                    _uiState.update { s -> if (s.analysisTelemetry.analyzedCount == telemetry.analyzedCount && s.analysisTelemetry.totalCount == telemetry.totalCount) s else s.copy(analysisTelemetry = telemetry) }
                }
            }
            val safeTarget = targetCount?.takeIf { it > 0L }
            val effectiveCount = maxOf(detectedCount, result.analyzedNumbers.size)
            val finalNotice = if (savedRun == null && result.acceptedCount > 0 && !stoppedManually && safeTarget != null && effectiveCount.toLong() < safeTarget) {
                "لم تُحفظ الجولة في الأرشيف لعدم اكتمال الوصول للعداد ($effectiveCount/$safeTarget)"
            } else {
                completionNotice
            }
            sessions[normalizedSource] = applyVipAnalysisToSession(sessions[normalizedSource] ?: VipSourceSession(), result, savedRun, cmp, finalNotice, stoppedManually)
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) == normalizedSource) {
                _uiState.update { s -> applyVipAnalysisToUiState(s, result, savedRun, cmp, finalNotice, stoppedManually) }
            }
            if (result.acceptedCount == 0) autoLoadLatestArchivedRunIfNeeded(normalizedSource)
        }
    }

    inner class WebExtractorJsBridge {
        @JavascriptInterface
        fun onProgress(batch: Int, scrollIndex: Int, stagnant: Int, detectedCount: Int, paragraphCount: Int, message: String) {
            if (!activePageTrusted || userStoppedManually || isPausedManually || activeBridgeEpoch != extractionEpoch || normalizeVipSourceUrl(_uiState.value.targetUrl) != activeExtractionSource) return
            if (batch >= 2) { batch2WatchdogJob?.cancel(); watchdogRetryCount = 0 }
            _uiState.update { s ->
                s.copy(pageParagraphCount = maxOf(s.pageParagraphCount, paragraphCount), pageDetectedNumbersCount = detectedCount,
                    progress = s.progress.copy(isRunning = true, isPaused = false, batchNumber = batch, scrollIndex = scrollIndex, stagnantCount = stagnant,
                        stagnantLimit = VipBatchScrollScript.STAGNANT_SCROLL_LIMIT, detectedCount = detectedCount, targetCount = expectedTargetCount, statusText = message, errorText = null))
            }
            val nowMs = System.currentTimeMillis()
            if (detectedCount > 0 && nowMs - lastCheckpointSaveMs >= 2_500L) {
                lastCheckpointSaveMs = nowMs
                captureCheckpointFromWebView(activeWebView, activeExtractionSource, batch, scrollIndex, expectedTargetCount) { cp ->
                    viewModelScope.launch { specPrefsStore.saveCheckpoint(cp) }
                }
            }
        }
        @JavascriptInterface
        fun onFinished(htmlChunks: String, detectedCount: Int, reason: String) {
            if (!activePageTrusted || activeBridgeEpoch != extractionEpoch) return
            val runSource = activeExtractionSource
            if (normalizeVipSourceUrl(_uiState.value.targetUrl) != runSource) return
            batch2WatchdogJob?.cancel(); isPausedManually = false
            val wasManualStop = userStoppedManually
            _uiState.update { it.copy(progress = it.progress.copy(isRunning = false, isPaused = false, hasCheckpoint = false, checkpointDetectedCount = 0, detectedCount = detectedCount, statusText = reason)) }
            viewModelScope.launch { specPrefsStore.clearCheckpoint(runSource) }
            runHtmlAnalysis(runSource, htmlChunks, reason, wasManualStop, detectedCount, expectedTargetCount)
        }
        @JavascriptInterface
        fun onError(errorMessage: String) {
            if (!activePageTrusted || activeBridgeEpoch != extractionEpoch || normalizeVipSourceUrl(_uiState.value.targetUrl) != activeExtractionSource) return
            batch2WatchdogJob?.cancel(); isPausedManually = false
            _uiState.update { it.copy(progress = it.progress.copy(isRunning = false, isPaused = false, errorText = "تعذر السحب التلقائي: $errorMessage")) }
            refreshCheckpointBanner(activeExtractionSource)
        }
    }
}
