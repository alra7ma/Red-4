package com.example.data

import com.example.data.local.MonitorSnapshotDao
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.SettingsDataStore
import com.example.model.CounterConfig
import com.example.model.CounterProfile
import com.example.model.CounterStats
import com.example.model.MonitorPreferences
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import com.example.util.BackupImportMode
import com.example.util.BackupImportSelection
import com.example.util.BackupSnapshot
import com.example.util.BackupSummary
import com.example.util.LocalBackupPayload
import com.example.util.ReserveUsersStore
import com.example.vip.VipRunArchiveStore
import com.example.vip.VipSpecPreferences
import com.example.vip.VipSpecPreferencesStore
import com.example.vip.VipVaultStore
import kotlinx.coroutines.flow.first

internal class MonitorBackupHelper(
    private val snapshotDao: MonitorSnapshotDao,
    private val settingsStore: SettingsDataStore,
    private val notificationHelper: NotificationHelper,
    private val vipRunArchiveStore: VipRunArchiveStore?,
    private val vipVaultStore: VipVaultStore?,
    private val vipSpecPrefsStore: VipSpecPreferencesStore?,
    private val reserveUsersStore: ReserveUsersStore? = null,
    private val getPreferences: suspend () -> MonitorPreferences,
    private val getCounters: suspend () -> List<CounterProfile>,
    private val recalculateCounterChainAndStatsLocked: suspend (
        counterKey: String,
        currentStats: CounterStats,
        deletedTimestampMs: Long?,
    ) -> Unit,
    private val onStateChanged: () -> Unit,
) {
    private val supportedKeys = listOf(MonitorTarget.KEY_RED, MonitorTarget.KEY_FLEX)

    suspend fun hasExistingUserData(): Boolean {
        val rawPrefs = settingsStore.rawDataFlow.first()
        if (snapshotDao.getAllSnapshotsAscOnce().isNotEmpty()) return true
        if (vipVaultStore?.getAllOnce().orEmpty().isNotEmpty()) return true
        if (vipRunArchiveStore?.getAllOnce().orEmpty().isNotEmpty()) return true
        if (reserveUsersStore?.hasAnyData() == true) return true
        return supportedKeys.any { key ->
            settingsStore.readCounterStats(rawPrefs, key).hasAnyData()
        }
    }

    suspend fun exportLocalBackupJson(): String = exportMonitorBackupJson(
        snapshotDao = snapshotDao,
        settingsStore = settingsStore,
        supportedKeys = supportedKeys,
        prefs = getPreferences(),
        vipVaultStore = vipVaultStore,
        vipRunArchiveStore = vipRunArchiveStore,
        vipSpecPrefsStore = vipSpecPrefsStore,
        reserveUsersStore = reserveUsersStore,
    )

    private suspend fun resolveRestoredCounterConfigsWithTones(
        payloads: List<LocalBackupPayload>,
        baseConfigs: Map<String, CounterConfig>,
    ): Map<String, CounterConfig> = resolveBackupCounterConfigsWithTones(
        context = settingsStore.appContext,
        payloads = payloads,
        baseConfigs = baseConfigs,
    )

    private suspend fun resolveRestoredAlertTone(
        payloads: List<LocalBackupPayload>,
        isMerge: Boolean,
    ): ResolvedRestoredTone = resolveBackupAlertTone(
        context = settingsStore.appContext,
        currentPrefs = getPreferences(),
        payloads = payloads,
        isMerge = isMerge,
    )

    suspend fun importLocalBackupPayloadLocked(
        payload: LocalBackupPayload,
        selection: BackupImportSelection,
    ): BackupSummary {
        val isMerge = selection.mode == BackupImportMode.MERGE
        val supportedSnapshots = payload.snapshots.filter {
            it.counterKey == MonitorTarget.KEY_RED || it.counterKey == MonitorTarget.KEY_FLEX
        }

        val resolvedTone = if (selection.includeSettings && payload.isFullBackup) {
            resolveRestoredAlertTone(listOf(payload), isMerge = isMerge)
        } else {
            null
        }
        val effectivePayload = if (selection.includeSettings && payload.isFullBackup) {
            payload.copy(
                counterConfigs = resolveRestoredCounterConfigsWithTones(
                    payloads = listOf(payload),
                    baseConfigs = payload.counterConfigs,
                ),
            )
        } else {
            payload
        }

        var alreadyAppliedSettingsAndStats = false
        if (selection.includeSnapshotsAndStats && payload.isFullBackup) {
            if (!isMerge) {
                snapshotDao.replaceAllSnapshots(supportedSnapshots.map(::toSnapshotEntity))
                val invalidCounterKeys = supportedSnapshots
                    .filter { it.direction == com.example.model.ChangeDirection.ERROR || it.currentCount == null || it.currentCount < MonitorTarget.MIN_VALID_COUNT }
                    .mapTo(LinkedHashSet()) { it.counterKey }
                if (invalidCounterKeys.isNotEmpty()) {
                    settingsStore.applyRestoredSettings(
                        payload = effectivePayload,
                        restoreSettings = selection.includeSettings,
                        restoreStats = true,
                        mergeMode = false,
                        overrideAlertToneUri = resolvedTone?.uri,
                        overrideAlertToneTitle = resolvedTone?.title,
                    )
                    val rawAfter = settingsStore.rawDataFlow.first()
                    invalidCounterKeys.forEach { key ->
                        recalculateCounterChainAndStatsLocked(
                            key,
                            settingsStore.readCounterStats(rawAfter, key),
                            null,
                        )
                    }
                    alreadyAppliedSettingsAndStats = true
                }
            } else {
                val existingKeys = snapshotDao.getAllSnapshotsAscOnce().mapTo(HashSet()) { snap ->
                    "${snap.counterKey}|${snap.timestampMs}|${snap.currentCount}|${snap.direction.name}"
                }
                val touchedCounterKeys = LinkedHashSet<String>()
                for (snap in supportedSnapshots) {
                    val dedupeKey = "${snap.counterKey}|${snap.timestampMs}|${snap.currentCount}|${snap.direction.name}"
                    if (existingKeys.add(dedupeKey)) {
                        snapshotDao.insertSnapshot(toSnapshotEntity(snap))
                        touchedCounterKeys += snap.counterKey
                    }
                }
                settingsStore.applyRestoredSettings(
                    payload = effectivePayload,
                    restoreSettings = selection.includeSettings,
                    restoreStats = true,
                    mergeMode = true,
                    overrideAlertToneUri = resolvedTone?.uri,
                    overrideAlertToneTitle = resolvedTone?.title,
                )
                val rawAfter = settingsStore.rawDataFlow.first()
                touchedCounterKeys.forEach { key ->
                    recalculateCounterChainAndStatsLocked(
                        key,
                        settingsStore.readCounterStats(rawAfter, key),
                        null,
                    )
                }
                alreadyAppliedSettingsAndStats = true
            }
        }

        if (!alreadyAppliedSettingsAndStats) {
            settingsStore.applyRestoredSettings(
                payload = effectivePayload,
                restoreSettings = selection.includeSettings,
                restoreStats = selection.includeSnapshotsAndStats,
                mergeMode = isMerge,
                overrideAlertToneUri = resolvedTone?.uri,
                overrideAlertToneTitle = resolvedTone?.title,
            )
        }

        if (selection.includeSettings && !payload.isFullBackup) {
            val target = getCounters().firstOrNull { it.key == payload.activeCounterKey }
            if (target != null) {
                settingsStore.setActiveCounter(
                    preset = target.preset,
                    counterKey = target.key,
                )
            }
        }

        if (selection.includeVipData) {
            payload.vipVaultEntries?.let { entries ->
                vipVaultStore?.let { store ->
                    if (isMerge) {
                        store.replaceAll(
                            (store.getAllOnce() + entries)
                                .distinctBy { com.example.vip.normalizeVipSourceUrl(it.sourceUrl) to it.number }
                                .sortedByDescending { it.savedAtMs }
                        )
                    } else {
                        store.replaceAll(entries)
                    }
                }
            }
            payload.vipArchivedRuns?.let { runs ->
                vipRunArchiveStore?.let { store ->
                    if (isMerge) {
                        store.replaceAll(
                            (store.getAllOnce() + runs)
                                .distinctBy { it.id }
                                .sortedByDescending { it.timestampMs }
                        )
                    } else {
                        store.replaceAll(runs)
                    }
                }
            }
            payload.vipSpecPreferences?.let { sp ->
                vipSpecPrefsStore?.replaceAll(
                    VipSpecPreferences(
                        targetUrl = sp.targetUrl,
                        extractionMode = sp.extractionMode,
                        liteExtractionMode = sp.liteExtractionMode,
                    )
                )
            }
        }

        if (selection.includeReserveUsers) {
            reserveUsersStore?.let { store ->
                payload.reserveUsers?.let { incomingUsers ->
                    if (isMerge) {
                        store.saveUsers(ReserveUsersStore.mergeUsers(store.loadUsers(), incomingUsers))
                    } else {
                        store.saveUsers(incomingUsers)
                    }
                }
                payload.reserveUsersPin?.let { incomingPin ->
                    if (!isMerge || !store.hasPin()) {
                        store.restorePinBackup(incomingPin)
                    }
                }
            }
        }

        if (resolvedTone != null) {
            settingsStore.setNeedsAlertToneSelection(resolvedTone.needsSelection)
        }
        if (selection.includeSettings) {
            notifyRestoredToneChannels(
                notificationHelper = notificationHelper,
                resolvedToneUri = resolvedTone?.uri,
                fallbackToneUri = effectivePayload.alertToneUri,
                counterConfigs = effectivePayload.counterConfigs,
            )
        }
        onStateChanged()
        return payload.summarize()
    }

    suspend fun importMultipleBackupPayloadsLocked(
        payloads: List<LocalBackupPayload>,
        selection: BackupImportSelection,
    ): BackupSummary {
        if (payloads.isEmpty()) return BackupSummary(0, 0, 0, 0)
        val sorted = payloads.sortedBy { p ->
            p.exportedAtMs.takeIf { it > 0L }
                ?: p.snapshots.maxOfOrNull { it.timestampMs }
                ?: 0L
        }
        val latest = sorted.last()
        val isMerge = selection.mode == BackupImportMode.MERGE

        val batchUniqueSnapshots = ArrayList<BackupSnapshot>()
        val batchSnapshotKeys = HashSet<String>()
        sorted.forEach { p ->
            p.snapshots
                .filter { it.counterKey == MonitorTarget.KEY_RED || it.counterKey == MonitorTarget.KEY_FLEX }
                .forEach { snap ->
                    val dedupeKey = "${snap.counterKey}|${snap.timestampMs}|${snap.currentCount}|${snap.direction.name}"
                    if (batchSnapshotKeys.add(dedupeKey)) batchUniqueSnapshots += snap
                }
        }
        batchUniqueSnapshots.sortBy { it.timestampMs }

        val mergedCounterConfigs = LinkedHashMap<String, CounterConfig>()
        sorted.forEach { p -> p.counterConfigs.forEach { (k, cfg) -> mergedCounterConfigs[k] = cfg } }
        val resolvedBatchConfigs = if (selection.includeSettings && sorted.any { it.isFullBackup }) {
            resolveRestoredCounterConfigsWithTones(sorted, mergedCounterConfigs)
        } else {
            mergedCounterConfigs
        }
        val latestWithMergedConfigs = latest.copy(counterConfigs = resolvedBatchConfigs)

        val resolvedTone = if (selection.includeSettings && sorted.any { it.isFullBackup }) {
            resolveRestoredAlertTone(sorted, isMerge = isMerge)
        } else {
            null
        }

        val anyFullBackup = sorted.any { it.isFullBackup }
        if (selection.includeSnapshotsAndStats && anyFullBackup) {
            val touchedCounterKeys = LinkedHashSet<String>()
            if (!isMerge) {
                val entities = batchUniqueSnapshots.map { snap ->
                    touchedCounterKeys += snap.counterKey
                    toSnapshotEntity(snap)
                }
                snapshotDao.replaceAllSnapshots(entities)
                settingsStore.applyRestoredSettings(
                    payload = latestWithMergedConfigs,
                    restoreSettings = selection.includeSettings,
                    restoreStats = true,
                    mergeMode = false,
                    overrideAlertToneUri = resolvedTone?.uri,
                    overrideAlertToneTitle = resolvedTone?.title,
                )
            } else {
                val existingKeys = snapshotDao.getAllSnapshotsAscOnce().mapTo(HashSet()) { snap ->
                    "${snap.counterKey}|${snap.timestampMs}|${snap.currentCount}|${snap.direction.name}"
                }
                val toInsert = ArrayList<MonitorSnapshotEntity>()
                for (snap in batchUniqueSnapshots) {
                    val dedupeKey = "${snap.counterKey}|${snap.timestampMs}|${snap.currentCount}|${snap.direction.name}"
                    if (existingKeys.add(dedupeKey)) {
                        toInsert += toSnapshotEntity(snap)
                        touchedCounterKeys += snap.counterKey
                    }
                }
                if (toInsert.isNotEmpty()) {
                    toInsert.chunked(500).forEach { snapshotDao.insertSnapshots(it) }
                }
                sorted.forEach { p ->
                    settingsStore.applyRestoredSettings(
                        payload = p,
                        restoreSettings = false,
                        restoreStats = true,
                        mergeMode = true,
                    )
                }
                if (selection.includeSettings) {
                    settingsStore.applyRestoredSettings(
                        payload = latestWithMergedConfigs,
                        restoreSettings = true,
                        restoreStats = false,
                        mergeMode = true,
                        overrideAlertToneUri = resolvedTone?.uri,
                        overrideAlertToneTitle = resolvedTone?.title,
                    )
                }
            }

            val rawAfter = settingsStore.rawDataFlow.first()
            touchedCounterKeys.forEach { key ->
                recalculateCounterChainAndStatsLocked(
                    key,
                    settingsStore.readCounterStats(rawAfter, key),
                    null,
                )
            }
        } else {
            if (isMerge && selection.includeSnapshotsAndStats) {
                sorted.forEach { p ->
                    settingsStore.applyRestoredSettings(
                        payload = p,
                        restoreSettings = false,
                        restoreStats = true,
                        mergeMode = true,
                    )
                }
            }
            if (selection.includeSettings || (!isMerge && selection.includeSnapshotsAndStats)) {
                settingsStore.applyRestoredSettings(
                    payload = latestWithMergedConfigs,
                    restoreSettings = selection.includeSettings,
                    restoreStats = selection.includeSnapshotsAndStats && !isMerge,
                    mergeMode = isMerge,
                    overrideAlertToneUri = resolvedTone?.uri,
                    overrideAlertToneTitle = resolvedTone?.title,
                )
            }
        }

        if (selection.includeSettings && !latest.isFullBackup) {
            val target = getCounters().firstOrNull { it.key == latest.activeCounterKey }
            if (target != null) {
                settingsStore.setActiveCounter(
                    preset = target.preset,
                    counterKey = target.key,
                )
            }
        }

        val combinedVault = sorted
            .flatMap { it.vipVaultEntries.orEmpty() }
            .distinctBy { com.example.vip.normalizeVipSourceUrl(it.sourceUrl) to it.number }
            .sortedByDescending { it.savedAtMs }
        val combinedRuns = sorted
            .flatMap { it.vipArchivedRuns.orEmpty() }
            .distinctBy { it.id }
            .sortedByDescending { it.timestampMs }

        if (selection.includeVipData) {
            vipVaultStore?.let { store ->
                if (combinedVault.isNotEmpty() || (!isMerge && sorted.any { it.vipVaultEntries != null })) {
                    if (isMerge) {
                        store.replaceAll(
                            (store.getAllOnce() + combinedVault)
                                .distinctBy { com.example.vip.normalizeVipSourceUrl(it.sourceUrl) to it.number }
                                .sortedByDescending { it.savedAtMs }
                        )
                    } else {
                        store.replaceAll(combinedVault)
                    }
                }
            }
            vipRunArchiveStore?.let { store ->
                if (combinedRuns.isNotEmpty() || (!isMerge && sorted.any { it.vipArchivedRuns != null })) {
                    if (isMerge) {
                        store.replaceAll(
                            (store.getAllOnce() + combinedRuns)
                                .distinctBy { it.id }
                                .sortedByDescending { it.timestampMs }
                        )
                    } else {
                        store.replaceAll(combinedRuns)
                    }
                }
            }
            sorted.asReversed().firstNotNullOfOrNull { it.vipSpecPreferences }?.let { sp ->
                vipSpecPrefsStore?.replaceAll(
                    VipSpecPreferences(
                        targetUrl = sp.targetUrl,
                        extractionMode = sp.extractionMode,
                        liteExtractionMode = sp.liteExtractionMode,
                    )
                )
            }
        }

        val combinedReserveUsers = ReserveUsersStore.combineBatchUsers(
            sorted.map { it.reserveUsers.orEmpty() },
        )
        val latestReserveUsersPin = sorted.asReversed().firstNotNullOfOrNull { it.reserveUsersPin }
        if (selection.includeReserveUsers) {
            reserveUsersStore?.let { store ->
                if (combinedReserveUsers.isNotEmpty() || (!isMerge && sorted.any { it.reserveUsers != null })) {
                    if (isMerge) {
                        store.saveUsers(ReserveUsersStore.mergeUsers(store.loadUsers(), combinedReserveUsers))
                    } else {
                        store.saveUsers(combinedReserveUsers)
                    }
                }
                latestReserveUsersPin?.let { incomingPin ->
                    if (!isMerge || !store.hasPin()) {
                        store.restorePinBackup(incomingPin)
                    }
                }
            }
        }

        if (resolvedTone != null) {
            settingsStore.setNeedsAlertToneSelection(resolvedTone.needsSelection)
        }
        if (selection.includeSettings) {
            notifyRestoredToneChannels(
                notificationHelper = notificationHelper,
                resolvedToneUri = resolvedTone?.uri,
                fallbackToneUri = latest.alertToneUri,
                counterConfigs = resolvedBatchConfigs,
            )
        }
        onStateChanged()

        val allStatsKeys = sorted.flatMapTo(LinkedHashSet()) { p ->
            p.counterStats.entries
                .filter { (_, s) -> s.hasAnyData() }
                .map { it.key }
        }
        return BackupSummary(
            snapshotsCount = batchUniqueSnapshots.size,
            statsCountersCount = allStatsKeys.size,
            vipVaultCount = combinedVault.size,
            vipArchivedRunsCount = combinedRuns.size,
            reserveUsersCount = combinedReserveUsers.size,
            hasReserveUsersPin = latestReserveUsersPin != null,
        )
    }

    private fun toSnapshotEntity(snap: BackupSnapshot) = snap.toBackupSnapshotEntity()
}
