package com.example.ui

import android.content.Context
import com.example.data.MonitorRepository
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import com.example.service.FloatingCounterOverlayService
import com.example.service.RedMonitorService
import com.example.util.BackupImportMode
import com.example.util.BackupImportSelection
import com.example.util.BackupSummary
import com.example.util.LocalBackupPayload
import com.example.util.QuietHoursHelper
import com.example.util.ReserveUsersStore
import kotlinx.coroutines.flow.first

data class PendingBackupPreview(
    val payload: LocalBackupPayload,
    val summary: BackupSummary,
    val hasExistingData: Boolean,
)

data class PendingBatchBackupItem(
    val fileName: String,
    val payload: LocalBackupPayload,
    val summary: BackupSummary,
)

data class PendingBatchBackupPreview(
    val items: List<PendingBatchBackupItem>,
    val invalidFileNames: List<String>,
    val uniqueSnapshotsCount: Int,
    val uniqueVipVaultCount: Int,
    val uniqueVipRunsCount: Int,
    val uniqueReserveUsersCount: Int = 0,
    val hasReserveUsersPin: Boolean = false,
    val hasExistingData: Boolean,
)

internal sealed interface ParsedBatchImportOutcome {
    data object NoValidFiles : ParsedBatchImportOutcome
    data class Single(val preview: PendingBackupPreview) : ParsedBatchImportOutcome
    data class Batch(val preview: PendingBatchBackupPreview) : ParsedBatchImportOutcome
}

internal suspend fun parseBatchBackupImportFiles(
    repository: MonitorRepository,
    files: List<Pair<String, String>>,
): ParsedBatchImportOutcome {
    val validItems = ArrayList<PendingBatchBackupItem>()
    val invalidNames = ArrayList<String>()
    files.forEachIndexed { index, (fileName, jsonText) ->
        val cleanName = fileName.ifBlank { "ملف ${index + 1}" }
        val payload = repository.parseBackupPreview(jsonText)
        if (payload == null) {
            invalidNames += cleanName
        } else {
            validItems += PendingBatchBackupItem(
                fileName = cleanName,
                payload = payload,
                summary = payload.summarize(),
            )
        }
    }
    if (validItems.isEmpty()) return ParsedBatchImportOutcome.NoValidFiles
    val hasExisting = repository.hasExistingUserData()
    if (validItems.size == 1 && invalidNames.isEmpty()) {
        val single = validItems.first()
        return ParsedBatchImportOutcome.Single(
            PendingBackupPreview(
                payload = single.payload,
                summary = single.summary,
                hasExistingData = hasExisting,
            ),
        )
    }
    val sortedItems = validItems.sortedBy { item ->
        item.payload.exportedAtMs.takeIf { it > 0L }
            ?: item.payload.snapshots.maxOfOrNull { it.timestampMs }
            ?: 0L
    }
    val uniqueSnapshotKeys = HashSet<String>()
    val uniqueVipNumbers = HashSet<String>()
    val uniqueRunIds = HashSet<String>()
    sortedItems.forEach { item ->
        val p = item.payload
        p.snapshots.forEach { s ->
            uniqueSnapshotKeys += "${s.counterKey}|${s.timestampMs}|${s.currentCount}|${s.direction.name}"
        }
        p.vipVaultEntries?.forEach { v -> uniqueVipNumbers += v.number }
        p.vipArchivedRuns?.forEach { r -> uniqueRunIds += r.id }
    }
    val combinedReserveUsers = ReserveUsersStore.combineBatchUsers(
        sortedItems.map { it.payload.reserveUsers.orEmpty() },
    )
    val hasReserveUsersPin = sortedItems.any { it.payload.reserveUsersPin != null }
    return ParsedBatchImportOutcome.Batch(
        PendingBatchBackupPreview(
            items = sortedItems,
            invalidFileNames = invalidNames,
            uniqueSnapshotsCount = uniqueSnapshotKeys.size,
            uniqueVipVaultCount = uniqueVipNumbers.size,
            uniqueVipRunsCount = uniqueRunIds.size,
            uniqueReserveUsersCount = combinedReserveUsers.size,
            hasReserveUsersPin = hasReserveUsersPin,
            hasExistingData = hasExisting,
        ),
    )
}

internal suspend fun mergeBatchBackupFilesDirectly(
    repository: MonitorRepository,
    files: List<Pair<String, String>>,
    replaceExisting: Boolean,
): Triple<Int, Int, Int> {
    val validPayloads = ArrayList<LocalBackupPayload>()
    var invalidCount = 0
    files.forEach { (_, jsonText) ->
        val payload = repository.parseBackupPreview(jsonText)
        if (payload == null) {
            invalidCount++
        } else {
            validPayloads += payload
        }
    }
    if (validPayloads.isEmpty()) return Triple(0, invalidCount, 0)
    val sortedPayloads = validPayloads.sortedBy { payload ->
        payload.exportedAtMs.takeIf { it > 0L }
            ?: payload.snapshots.maxOfOrNull { it.timestampMs }
            ?: 0L
    }
    val uniqueSnapshotKeys = HashSet<String>()
    sortedPayloads.forEach { p ->
        p.snapshots.forEach { s ->
            uniqueSnapshotKeys += "${s.counterKey}|${s.timestampMs}|${s.currentCount}|${s.direction.name}"
        }
    }
    repository.importMultipleBackupPayloads(
        payloads = sortedPayloads,
        selection = BackupImportSelection(
            includeSettings = true,
            includeSnapshotsAndStats = true,
            includeVipData = true,
            includeReserveUsers = true,
            mode = if (replaceExisting) BackupImportMode.REPLACE else BackupImportMode.MERGE,
        ),
    )
    return Triple(sortedPayloads.size, invalidCount, uniqueSnapshotKeys.size)
}

internal suspend fun syncServicesAfterBackupImport(
    context: Context,
    repository: MonitorRepository,
    notificationHelper: NotificationHelper,
) {
    val prefs = repository.preferencesFlow.first()
    QuietHoursHelper.syncMorningAlarm(
        context = context,
        enabled = prefs.quietHoursEnabled && prefs.morningSummaryEnabled,
        targetMinutes = prefs.quietEndMinutes,
    )
    if (prefs.floatingOverlayEnabled && FloatingCounterOverlayService.canDrawOverlays(context)) {
        FloatingCounterOverlayService.startIfPermitted(context)
    } else if (!prefs.floatingOverlayEnabled) {
        FloatingCounterOverlayService.stop(context)
    }
    if (prefs.anyMonitoringEnabled) {
        val hasRedMonitored = repository.getCountersSnapshot().any {
            it.isMonitoringEnabled && it.key == MonitorTarget.KEY_RED
        }
        val usePersistent = prefs.showPersistentNotification && hasRedMonitored
        if (!repository.runtimeState.value.isServiceRunning) {
            RedMonitorService.start(context, usePersistent)
        } else {
            RedMonitorService.syncNotificationMode(context, usePersistent)
        }
    } else if (repository.runtimeState.value.isServiceRunning) {
        repository.setServiceRunning(false)
        RedMonitorService.cancelWatchdog(context)
        RedMonitorService.stop(context)
        notificationHelper.cancelServiceStatusNotification()
    }
}
