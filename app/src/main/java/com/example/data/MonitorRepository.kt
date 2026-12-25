package com.example.data

import com.example.data.local.MonitorSnapshotDao
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.toMonitorSnapshotEntity
import com.example.data.web.CounterFetcher
import com.example.model.AppThemeMode
import com.example.model.AppThemePalette
import com.example.model.ChangeDirection
import com.example.model.CounterConfig
import com.example.model.CounterProfile
import com.example.model.CounterStats
import com.example.model.FloatingOverlayConfig
import com.example.model.LiveMonitorRuntimeState
import com.example.model.MonitorPreferences
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import com.example.util.BackupImportSelection
import com.example.util.BackupSummary
import com.example.util.LocalBackupHelper
import com.example.util.LocalBackupPayload
import com.example.util.ReserveUsersStore
import com.example.vip.VipRunArchiveStore
import com.example.vip.VipSpecPreferencesStore
import com.example.vip.VipVaultStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CheckOutcome(
    val direction: ChangeDirection,
    val currentCount: Long?,
    val previousCount: Long?,
    val delta: Long,
    val rawText: String,
    val errorMessage: String? = null,
    val counterTitle: String = "",
    val minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
    val wasRecorded: Boolean = true,
)

data class ActiveCounterSnapshotMetrics(
    val decreasedSinceLastSuddenIncrease: Long? = null,
    val lastSuddenIncreaseDelta: Long? = null,
    val unchangedCount: Int = 0,
    val errorCount: Int = 0,
    val smallIncreasesCount: Int = 0,
    val firstValidTimestampMs: Long? = null,
    val lastCompletedCheckTimestampMs: Long? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorRepository(
    private val snapshotDao: MonitorSnapshotDao,
    private val settingsStore: SettingsDataStore,
    private val counterFetcher: CounterFetcher,
    private val notificationHelper: NotificationHelper,
    private val vipRunArchiveStore: VipRunArchiveStore? = null,
    private val vipVaultStore: VipVaultStore? = null,
    private val vipSpecPrefsStore: VipSpecPreferencesStore? = null,
    private val reserveUsersStore: ReserveUsersStore? = null,
    private val onStateChanged: () -> Unit = {},
) {
    private val fetchMutex = Mutex()
    private val stateWriteMutex = Mutex()

    private val _runtimeState = MutableStateFlow(LiveMonitorRuntimeState())
    val runtimeState: StateFlow<LiveMonitorRuntimeState> = _runtimeState.asStateFlow()

    private val profilesHelper by lazy {
        MonitorProfilesHelper(settingsStore = settingsStore)
    }

    private val checkHelper by lazy {
        MonitorRepositoryCheckHelper(
            snapshotDao = snapshotDao,
            settingsStore = settingsStore,
            counterFetcher = counterFetcher,
            notificationHelper = notificationHelper,
            vipRunArchiveStore = vipRunArchiveStore,
            stateWriteMutex = stateWriteMutex,
            getPreferences = { preferencesFlow.first() },
            getCounters = { countersFlow.first() },
        )
    }

    private val cleanupHelper by lazy {
        MonitorRepositoryCleanupHelper(
            snapshotDao = snapshotDao,
            settingsStore = settingsStore,
            stateWriteMutex = stateWriteMutex,
            recalculateCounterChainAndStatsLocked = ::recalculateCounterChainAndStatsLocked,
            onStateChanged = onStateChanged,
        )
    }

    private val backupHelper by lazy {
        MonitorBackupHelper(
            snapshotDao = snapshotDao,
            settingsStore = settingsStore,
            notificationHelper = notificationHelper,
            vipRunArchiveStore = vipRunArchiveStore,
            vipVaultStore = vipVaultStore,
            vipSpecPrefsStore = vipSpecPrefsStore,
            reserveUsersStore = reserveUsersStore,
            getPreferences = { preferencesFlow.first() },
            getCounters = { countersFlow.first() },
            recalculateCounterChainAndStatsLocked = ::recalculateCounterChainAndStatsLocked,
            onStateChanged = onStateChanged,
        )
    }

    val prefsAndCountersFlow: Flow<Pair<MonitorPreferences, List<CounterProfile>>> =
        settingsStore.rawDataFlow.map { rawPrefs ->
            resolvePrefsWithActiveCounter(
                base = settingsStore.toMonitorPreferences(rawPrefs),
                profiles = profilesHelper.buildCounterProfiles(rawPrefs),
            )
        }.distinctUntilChanged()

    val countersFlow: Flow<List<CounterProfile>> = prefsAndCountersFlow
        .map { it.second }
        .distinctUntilChanged()

    val preferencesFlow: Flow<MonitorPreferences> = prefsAndCountersFlow
        .map { it.first }
        .distinctUntilChanged()

    val snapshotsFlow: Flow<List<MonitorSnapshotEntity>> = preferencesFlow
        .map { it.activeCounterKey }
        .distinctUntilChanged()
        .flatMapLatest { key ->
            snapshotDao.observeRecentByCounterKey(key).map { list ->
                MonitorChainAnalytics.injectZeroBaselineAnchorForCounter(
                    snapshots = list,
                    counterKey = key,
                    ascending = false,
                    projectFirstAsIncrease = false,
                )
            }
        }

    val allSnapshotsFlow: Flow<List<MonitorSnapshotEntity>> = combine(
        snapshotDao.observeAllSnapshots(),
        countersFlow.map { list -> list.map { it.key } }.distinctUntilChanged(),
    ) { snapshots, counterKeys ->
        val keys = counterKeys.ifEmpty { listOf(MonitorTarget.KEY_RED, MonitorTarget.KEY_FLEX) }
        MonitorChainAnalytics.injectZeroBaselineAnchorsDesc(
            allSnapshots = snapshots,
            counterKeys = keys,
            projectFirstAsIncrease = false,
        )
    }

    val chartSeriesFlow: Flow<List<MonitorSnapshotEntity>> = preferencesFlow
        .map { it.activeCounterKey }
        .distinctUntilChanged()
        .flatMapLatest { key ->
            snapshotDao.observeChartSeriesByCounterKey(key).map { list ->
                MonitorChainAnalytics.injectZeroBaselineAnchorForCounter(
                    snapshots = list.asReversed(),
                    counterKey = key,
                    ascending = true,
                    projectFirstAsIncrease = true,
                )
            }
        }

    val deletedChartPointsFlow: Flow<List<MonitorSnapshotEntity>> = preferencesFlow
        .map { it.activeCounterKey }
        .distinctUntilChanged()
        .flatMapLatest { key ->
            snapshotDao.observeDeletedChartSeriesByCounterKey(key).map { list ->
                list.asReversed().map { it.toMonitorSnapshotEntity() }
            }
        }

    val activeCounterMetricsFlow: Flow<ActiveCounterSnapshotMetrics> = preferencesFlow
        .map { it.activeCounterKey }
        .distinctUntilChanged()
        .flatMapLatest { key ->
            snapshotDao.observeAllByCounterKeyAsc(key).map { list ->
                computeActiveCounterMetrics(list)
            }
        }
        .distinctUntilChanged()

    fun setServiceRunning(running: Boolean, nextCheckTimestampMs: Long? = null) {
        _runtimeState.update {
            it.copy(
                isServiceRunning = running,
                nextCheckTimestampMs = if (running) (nextCheckTimestampMs ?: it.nextCheckTimestampMs) else null,
                isPausedNoInternet = if (running) it.isPausedNoInternet else false,
                checkingCounterKeys = if (running) it.checkingCounterKeys else emptySet(),
                nextCheckTimestampByCounter = if (running) it.nextCheckTimestampByCounter else emptyMap(),
                runningCounterKeys = if (running) it.runningCounterKeys else emptySet(),
            )
        }
        onStateChanged()
    }

    fun setPausedNoInternet(paused: Boolean) {
        _runtimeState.update {
            it.copy(
                isPausedNoInternet = paused,
                isCheckingNow = if (paused) false else it.isCheckingNow,
                checkingCounterKeys = if (paused) emptySet() else it.checkingCounterKeys,
                nextCheckTimestampMs = if (paused) null else it.nextCheckTimestampMs,
                nextCheckTimestampByCounter = if (paused) emptyMap() else it.nextCheckTimestampByCounter,
            )
        }
        onStateChanged()
    }

    suspend fun getRecentSnapshotsForWidget(counterKey: String): List<MonitorSnapshotEntity> =
        snapshotDao.getRecentByCounterKeyOnce(counterKey)

    suspend fun getCountersSnapshot(): List<CounterProfile> = countersFlow.first()

    suspend fun computeNextLoopDelayMs(): Long {
        val prefs = preferencesFlow.first()
        val monitored = countersFlow.first().filter { it.isMonitoringEnabled }
        if (monitored.isEmpty()) {
            _runtimeState.update {
                it.copy(
                    runningCounterKeys = emptySet(),
                    nextCheckTimestampByCounter = emptyMap(),
                    nextCheckTimestampMs = null,
                )
            }
            return prefs.intervalSeconds.coerceAtLeast(1) * 1000L
        }
        val now = System.currentTimeMillis()
        val nextMap = LinkedHashMap<String, Long>(monitored.size)
        var minDelayMs = Long.MAX_VALUE
        monitored.forEach { counter ->
            val delayForCounter = computeCounterCheckDelayMs(snapshotDao, counter, prefs.intervalSeconds, now)
            nextMap[counter.key] = now + delayForCounter
            if (delayForCounter < minDelayMs) minDelayMs = delayForCounter
        }
        val resolvedMinDelay = if (minDelayMs == Long.MAX_VALUE) {
            prefs.intervalSeconds.coerceAtLeast(1) * 1000L
        } else {
            minDelayMs.coerceAtLeast(1_000L)
        }
        _runtimeState.update {
            it.copy(
                runningCounterKeys = monitored.mapTo(LinkedHashSet()) { c -> c.key },
                nextCheckTimestampByCounter = nextMap,
                nextCheckTimestampMs = nextMap[prefs.activeCounterKey] ?: (now + resolvedMinDelay),
            )
        }
        return resolvedMinDelay
    }

    suspend fun performCounterCheck(
        forceSingleActiveOnly: Boolean = false,
        respectPerCounterIntervals: Boolean = false,
        targetCounterKey: String? = null,
        isAppOpenProbe: Boolean = false,
    ): CheckOutcome =
        fetchMutex.withLock {
            val prefs = preferencesFlow.first()
            val allCounters = countersFlow.first()
            val activeCounter = allCounters.firstOrNull { it.key == prefs.activeCounterKey }
                ?: allCounters.first()

            val targetsToCheck = resolveTargetsToCheck(
                snapshotDao = snapshotDao,
                allCounters = allCounters,
                activeCounter = activeCounter,
                prefs = prefs,
                forceSingleActiveOnly = forceSingleActiveOnly,
                respectPerCounterIntervals = respectPerCounterIntervals,
                targetCounterKey = targetCounterKey,
            )

            if (targetsToCheck.isEmpty()) {
                return@withLock CheckOutcome(
                    direction = activeCounter.stats.lastDirection,
                    currentCount = activeCounter.stats.lastKnownCount,
                    previousCount = activeCounter.stats.previousCount,
                    delta = activeCounter.stats.lastDelta,
                    rawText = activeCounter.stats.lastRawText,
                    counterTitle = activeCounter.title,
                    minAlertDelta = activeCounter.effectiveMinAlertDelta,
                )
            }

            _runtimeState.update { it.copy(isCheckingNow = true) }
            var anyRecorded = false
            try {
                var activeOutcome: CheckOutcome? = null
                var lastOutcome: CheckOutcome? = null
                for (target in targetsToCheck) {
                    _runtimeState.update { it.copy(checkingCounterKeys = it.checkingCounterKeys + target.key) }
                    try {
                        val outcome = checkHelper.checkSingleCounter(
                            target = target,
                            globalPrefs = prefs,
                            isAppOpenProbe = isAppOpenProbe,
                        )
                        lastOutcome = outcome
                        if (target.key == activeCounter.key) activeOutcome = outcome
                        if (outcome.wasRecorded) {
                            anyRecorded = true
                            onStateChanged()
                        }
                    } finally {
                        _runtimeState.update { it.copy(checkingCounterKeys = it.checkingCounterKeys - target.key) }
                    }
                }
                activeOutcome ?: lastOutcome!!
            } finally {
                _runtimeState.update { it.copy(isCheckingNow = false, checkingCounterKeys = emptySet()) }
                if (anyRecorded) {
                    onStateChanged()
                }
            }
        }

    suspend fun recordLivePageReading(totalCount: Long, rawText: String, source: String) =
        stateWriteMutex.withLock {
            val prefs = preferencesFlow.first()
            val active = countersFlow.first().firstOrNull { it.key == prefs.activeCounterKey }
                ?: return@withLock
            checkHelper.recordExtractedReadingLocked(
                target = active,
                prefs = prefs,
                totalCount = totalCount,
                rawText = rawText,
                source = source,
                timestampMs = System.currentTimeMillis(),
                insertSnapshotOnZero = false,
            )
            onStateChanged()
        }

    suspend fun dispatchMorningSummaryIfDue(force: Boolean = false) =
        MonitorMorningSummaryHelper.dispatchMorningSummaryIfDue(
            force = force,
            settingsStore = settingsStore,
            snapshotDao = snapshotDao,
            notificationHelper = notificationHelper,
            getCounters = { countersFlow.first() },
        )

    suspend fun triggerTestIncreaseAlert(counterKey: String? = null) {
        val prefs = preferencesFlow.first()
        val target = countersFlow.first().firstOrNull { it.key == (counterKey ?: prefs.activeCounterKey) }
        val base = target?.stats?.lastKnownCount ?: prefs.lastKnownCount ?: 120L
        val testDelta = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong()
        notificationHelper.showFlashDropAlert(
            counterKey = target?.key ?: prefs.activeCounterKey,
            counterTitle = target?.title ?: prefs.activeCounterName,
            previousCount = base,
            newCount = base + testDelta,
            vibrationEnabled = prefs.vibrationEnabled,
            alertToneUriString = target?.config?.effectiveAlertToneUri(prefs.alertToneUri) ?: prefs.alertToneUri,
            isTest = true,
        )
    }

    suspend fun selectCounter(counterKey: String) {
        val target = countersFlow.first().firstOrNull { it.key == counterKey } ?: return
        settingsStore.setActiveCounter(preset = target.preset, counterKey = target.key)
        onStateChanged()
    }

    suspend fun setCounterConfig(counterKey: String, config: CounterConfig) {
        settingsStore.setCounterConfig(counterKey, config)
        onStateChanged()
    }

    suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
        settingsStore.setFloatingOverlayEnabled(enabled)
        onStateChanged()
    }

    suspend fun setFloatingOverlayConfig(config: FloatingOverlayConfig) {
        settingsStore.setFloatingOverlayConfig(config)
        onStateChanged()
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) =
        settingsStore.setHasCompletedOnboarding(completed)

    fun parseBackupPreview(jsonText: String): LocalBackupPayload? = LocalBackupHelper.parse(jsonText)
    suspend fun hasExistingUserData(): Boolean = backupHelper.hasExistingUserData()
    suspend fun exportLocalBackupJson(): String = backupHelper.exportLocalBackupJson()

    suspend fun importLocalBackupJsonDetailed(jsonText: String): BackupSummary? {
        val payload = parseBackupPreview(jsonText) ?: return null
        return importLocalBackupPayload(payload, BackupImportSelection())
    }

    suspend fun importLocalBackupPayload(payload: LocalBackupPayload, selection: BackupImportSelection): BackupSummary =
        stateWriteMutex.withLock { backupHelper.importLocalBackupPayloadLocked(payload, selection) }

    suspend fun importMultipleBackupPayloads(
        payloads: List<LocalBackupPayload>,
        selection: BackupImportSelection,
    ): BackupSummary = stateWriteMutex.withLock {
        backupHelper.importMultipleBackupPayloadsLocked(payloads, selection)
    }

    suspend fun setCounterMonitoringEnabled(counterKey: String, enabled: Boolean) {
        settingsStore.setCounterMonitoringEnabled(counterKey, enabled)
        val prefs = preferencesFlow.first()
        val counter = if (enabled) countersFlow.first().firstOrNull { it.key == counterKey } else null
        val computedNextMs = if (enabled && counter != null) {
            val now = System.currentTimeMillis()
            now + computeCounterCheckDelayMs(snapshotDao, counter, prefs.intervalSeconds, now)
        } else {
            null
        }
        _runtimeState.update { state ->
            state.copy(
                runningCounterKeys = if (enabled) state.runningCounterKeys + counterKey else state.runningCounterKeys - counterKey,
                nextCheckTimestampByCounter = if (enabled && computedNextMs != null) {
                    state.nextCheckTimestampByCounter + (counterKey to computedNextMs)
                } else if (!enabled) {
                    state.nextCheckTimestampByCounter - counterKey
                } else {
                    state.nextCheckTimestampByCounter
                },
                nextCheckTimestampMs = when {
                    enabled && counterKey == prefs.activeCounterKey -> computedNextMs ?: state.nextCheckTimestampMs
                    !enabled && counterKey == prefs.activeCounterKey -> null
                    else -> state.nextCheckTimestampMs
                },
            )
        }
        onStateChanged()
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) =
        setCounterMonitoringEnabled(preferencesFlow.first().activeCounterKey, enabled)

    suspend fun setMonitorPreset(preset: MonitorPreset) = selectCounter(
        when (preset) {
            MonitorPreset.VODAFONE_RED -> MonitorTarget.KEY_RED
            MonitorPreset.VODAFONE_FLEX -> MonitorTarget.KEY_FLEX
        }
    )

    suspend fun setFlashDropAlertEnabled(enabled: Boolean) = settingsStore.setFlashDropAlertEnabled(enabled)
    suspend fun setQuietHoursEnabled(enabled: Boolean) = settingsStore.setQuietHoursEnabled(enabled)
    suspend fun setQuietStartMinutes(minutes: Int) = settingsStore.setQuietStartMinutes(minutes)
    suspend fun setQuietEndMinutes(minutes: Int) = settingsStore.setQuietEndMinutes(minutes)
    suspend fun setMorningSummaryEnabled(enabled: Boolean) = settingsStore.setMorningSummaryEnabled(enabled)
    suspend fun setVibrationEnabled(enabled: Boolean) = settingsStore.setVibrationEnabled(enabled)
    suspend fun setThemeMode(mode: AppThemeMode) = settingsStore.setThemeMode(mode)
    suspend fun setThemePalette(palette: AppThemePalette) = settingsStore.setThemePalette(palette)
    suspend fun setAutoVipSnapshotOnDropEnabled(enabled: Boolean) = settingsStore.setAutoVipSnapshotOnDropEnabled(enabled)

    suspend fun setAlertTone(uri: String, title: String) {
        val (resolvedUri, resolvedTitle) = persistAlertToneFile(settingsStore.appContext, uri, title)
        settingsStore.setAlertTone(resolvedUri, resolvedTitle)
        notificationHelper.createChannels(resolvedUri)
    }

    suspend fun setCounterAlertTone(counterKey: String, uri: String, title: String) {
        val (resolvedUri, resolvedTitle) = persistAlertToneFile(settingsStore.appContext, uri, title, slotKey = counterKey)
        settingsStore.setCounterAlertTone(counterKey, resolvedUri, resolvedTitle)
        notificationHelper.createChannels(resolvedUri)
        onStateChanged()
    }

    suspend fun setShowPersistentNotification(enabled: Boolean) {
        settingsStore.setShowPersistentNotification(enabled)
        onStateChanged()
    }

    suspend fun clearHistoryByCounterKey(counterKey: String) = cleanupHelper.clearHistoryByCounterKey(counterKey)
    suspend fun deleteUnchangedSnapshotsByCounterKey(counterKey: String): Int = cleanupHelper.deleteUnchangedSnapshotsByCounterKey(counterKey)
    suspend fun deleteErrorSnapshotsByCounterKey(counterKey: String): Int = cleanupHelper.deleteErrorSnapshotsByCounterKey(counterKey)
    suspend fun deleteSmallIncreasesByCounterKey(counterKey: String): Int = cleanupHelper.deleteSmallIncreasesByCounterKey(counterKey)
    suspend fun deleteAllCleanupSnapshotsByCounterKey(counterKey: String): Int = cleanupHelper.deleteAllCleanupSnapshotsByCounterKey(counterKey)
    suspend fun deleteSnapshotById(snapshotId: Long): Boolean = cleanupHelper.deleteSnapshotById(snapshotId)

    private suspend fun recalculateCounterChainAndStatsLocked(counterKey: String, currentStats: CounterStats, deletedTimestampMs: Long?) =
        MonitorChainAnalytics.recalculateCounterChainAndStats(snapshotDao, settingsStore, counterKey, currentStats, deletedTimestampMs)

    companion object {
        fun computeActiveCounterMetrics(snapshotsAsc: List<MonitorSnapshotEntity>, suddenThreshold: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong()): ActiveCounterSnapshotMetrics =
            MonitorChainAnalytics.computeActiveCounterMetrics(snapshotsAsc, suddenThreshold)

        fun isAlertAllowedByCooldown(lastAlertTimestampMs: Long?, nowMs: Long, cooldownSeconds: Int): Boolean =
            MonitorChainAnalytics.isAlertAllowedByCooldown(lastAlertTimestampMs, nowMs, cooldownSeconds)

        fun shouldTriggerFlashDrop(
            prefs: MonitorPreferences, previousCount: Long?, direction: ChangeDirection, delta: Long,
            previousReadingWasZero: Boolean = false, minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
        ): Boolean = MonitorChainAnalytics.shouldTriggerFlashDrop(prefs, previousCount, direction, delta, previousReadingWasZero, minAlertDelta)

        fun isZeroReadingFailure(errorMessage: String?): Boolean = MonitorChainAnalytics.isZeroReadingFailure(errorMessage)
    }
}
