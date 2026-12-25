package com.example.data

import com.example.data.local.MonitorSnapshotDao
import com.example.data.local.SettingsDataStore
import com.example.data.local.isZeroBaselineAnchor
import com.example.model.CounterStats
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class MonitorRepositoryCleanupHelper(
    private val snapshotDao: MonitorSnapshotDao,
    private val settingsStore: SettingsDataStore,
    private val stateWriteMutex: Mutex,
    private val recalculateCounterChainAndStatsLocked: suspend (
        counterKey: String,
        currentStats: CounterStats,
        deletedTimestampMs: Long?,
    ) -> Unit,
    private val onStateChanged: () -> Unit,
) {
    private suspend fun deleteKeepingLatest(
        counterKey: String,
        deleteAction: suspend (latestId: Long) -> Int,
    ): Int = stateWriteMutex.withLock {
        val latestId = snapshotDao.getLatestSnapshotIdByCounterKey(counterKey) ?: return@withLock 0
        val rawPrefs = settingsStore.rawDataFlow.first()
        val currentStats = settingsStore.readCounterStats(rawPrefs, counterKey)
        val deletedCount = deleteAction(latestId)
        if (deletedCount > 0) {
            recalculateCounterChainAndStatsLocked(
                counterKey,
                currentStats,
                null,
            )
            onStateChanged()
        }
        deletedCount
    }

    suspend fun clearHistoryByCounterKey(counterKey: String) {
        deleteKeepingLatest(counterKey) { latestId ->
            snapshotDao.archiveAllByCounterKey(counterKey, latestId, System.currentTimeMillis())
            snapshotDao.clearByCounterKey(counterKey, latestId)
        }
    }

    suspend fun deleteUnchangedSnapshotsByCounterKey(counterKey: String): Int =
        deleteKeepingLatest(counterKey) { latestId ->
            snapshotDao.archiveUnchangedByCounterKey(counterKey, latestId, System.currentTimeMillis())
            snapshotDao.deleteUnchangedByCounterKey(counterKey, latestId)
        }

    suspend fun deleteErrorSnapshotsByCounterKey(counterKey: String): Int =
        deleteKeepingLatest(counterKey) { latestId ->
            snapshotDao.archiveErrorsByCounterKey(counterKey, latestId, System.currentTimeMillis())
            snapshotDao.deleteErrorsByCounterKey(counterKey, latestId)
        }

    suspend fun deleteSmallIncreasesByCounterKey(counterKey: String): Int =
        deleteKeepingLatest(counterKey) { latestId ->
            snapshotDao.archiveSmallIncreasesByCounterKey(counterKey, latestId, System.currentTimeMillis())
            snapshotDao.deleteSmallIncreasesByCounterKey(counterKey, latestId)
        }

    suspend fun deleteAllCleanupSnapshotsByCounterKey(counterKey: String): Int = stateWriteMutex.withLock {
        var totalDeleted = 0
        val rawPrefs = settingsStore.rawDataFlow.first()
        var currentStats = settingsStore.readCounterStats(rawPrefs, counterKey)
        var recalculatedOnce = false

        while (true) {
            val latestId = snapshotDao.getLatestSnapshotIdByCounterKey(counterKey) ?: break
            snapshotDao.archiveAllCleanupByCounterKey(counterKey, latestId, System.currentTimeMillis())
            val deletedCount = snapshotDao.deleteAllCleanupByCounterKey(counterKey, latestId)
            if (deletedCount == 0) {
                if (recalculatedOnce) break
                val remaining = snapshotDao.getAllByCounterKeyAscOnce(counterKey)
                val pending = MonitorChainAnalytics.computeActiveCounterMetrics(remaining)
                if (pending.unchangedCount == 0 &&
                    pending.errorCount == 0 &&
                    pending.smallIncreasesCount == 0
                ) {
                    break
                }
                recalculateCounterChainAndStatsLocked(
                    counterKey,
                    currentStats,
                    null,
                )
                currentStats = settingsStore.readCounterStats(settingsStore.rawDataFlow.first(), counterKey)
                recalculatedOnce = true
                continue
            }
            totalDeleted += deletedCount
            recalculateCounterChainAndStatsLocked(
                counterKey,
                currentStats,
                null,
            )
            currentStats = settingsStore.readCounterStats(settingsStore.rawDataFlow.first(), counterKey)
            recalculatedOnce = true
        }

        if (totalDeleted > 0) {
            onStateChanged()
        }
        totalDeleted
    }

    suspend fun deleteSnapshotById(snapshotId: Long): Boolean = stateWriteMutex.withLock {
        if (snapshotId < 0L) return@withLock false
        val target = snapshotDao.getSnapshotById(snapshotId) ?: return@withLock false
        if (target.isZeroBaselineAnchor()) return@withLock false
        val counterKey = target.counterKey
        val latestId = snapshotDao.getLatestSnapshotIdByCounterKey(counterKey)
        if (target.id == latestId) return@withLock false
        val rawPrefs = settingsStore.rawDataFlow.first()
        val currentStats = settingsStore.readCounterStats(rawPrefs, counterKey)

        snapshotDao.archiveSnapshotById(snapshotId, System.currentTimeMillis())
        snapshotDao.deleteSnapshotById(snapshotId)
        settingsStore.removeQuietAlertEvent(counterKey, target.timestampMs)

        recalculateCounterChainAndStatsLocked(
            counterKey,
            currentStats,
            target.timestampMs,
        )
        onStateChanged()
        true
    }
}
