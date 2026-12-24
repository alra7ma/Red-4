package com.example.data

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.data.local.MonitorSnapshotDao
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.SettingsDataStore
import com.example.model.CounterConfig
import com.example.model.MonitorPreferences
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import com.example.util.AlertToneStorageHelper
import com.example.util.BackupSnapshot
import com.example.util.BackupVipSpecPreferences
import com.example.util.LocalBackupHelper
import com.example.util.LocalBackupPayload
import com.example.util.RawPreferenceValue
import com.example.util.ReserveUsersStore
import com.example.vip.VipRunArchiveStore
import com.example.vip.VipSpecPreferencesStore
import com.example.vip.VipVaultStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal data class ResolvedRestoredTone(
    val uri: String,
    val title: String,
    val needsSelection: Boolean,
)

internal suspend fun exportMonitorBackupJson(
    snapshotDao: MonitorSnapshotDao,
    settingsStore: SettingsDataStore,
    supportedKeys: List<String>,
    prefs: MonitorPreferences,
    vipVaultStore: VipVaultStore?,
    vipRunArchiveStore: VipRunArchiveStore?,
    vipSpecPrefsStore: VipSpecPreferencesStore?,
    reserveUsersStore: ReserveUsersStore?,
): String {
    val rawPrefs = settingsStore.rawDataFlow.first()
    val allSnapshots = snapshotDao.getAllSnapshotsAscOnce()
        .filter { it.counterKey == MonitorTarget.KEY_RED || it.counterKey == MonitorTarget.KEY_FLEX }
    val backupSnapshots = allSnapshots.map { snap ->
        BackupSnapshot(
            monitorPreset = snap.monitorPreset,
            counterKey = snap.counterKey,
            timestampMs = snap.timestampMs,
            previousCount = snap.previousCount,
            currentCount = snap.currentCount,
            delta = snap.delta,
            direction = snap.direction,
            rawCounterText = snap.rawCounterText,
            extractionSource = snap.extractionSource,
            errorMessage = snap.errorMessage,
        )
    }

    val counterStats = buildMap {
        supportedKeys.forEach { key ->
            val stats = settingsStore.readCounterStats(rawPrefs, key)
            if (stats.hasAnyData()) put(key, stats)
        }
    }

    val rawMonitorPrefs = buildMap<String, RawPreferenceValue> {
        rawPrefs.asMap().forEach { (key, rawValue) ->
            val wrapped = when (rawValue) {
                is Boolean -> RawPreferenceValue.BoolVal(rawValue)
                is Int -> RawPreferenceValue.IntVal(rawValue)
                is Long -> RawPreferenceValue.LongVal(rawValue)
                is Float -> RawPreferenceValue.FloatVal(rawValue)
                is Double -> RawPreferenceValue.DoubleVal(rawValue)
                is String -> RawPreferenceValue.StringVal(rawValue)
                is Set<*> -> RawPreferenceValue.StringSetVal(
                    rawValue.mapNotNull { it as? String }.toSet(),
                )
                else -> null
            }
            if (wrapped != null) put(key.name, wrapped)
        }
    }

    val embeddedToneData = withContext(Dispatchers.IO) {
        AlertToneStorageHelper.encodeToneForBackup(
            context = settingsStore.appContext,
            alertToneUriString = prefs.alertToneUri,
            fallbackDisplayName = prefs.alertToneTitle,
        )
    }

    val counterConfigs = settingsStore.readCounterConfigs(rawPrefs)
    val embeddedCounterTones = withContext(Dispatchers.IO) {
        buildMap {
            listOf(MonitorTarget.KEY_RED, MonitorTarget.KEY_FLEX).forEach { key ->
                val cfg = counterConfigs[key] ?: return@forEach
                val toneUri = cfg.alertToneUri?.takeIf { it.isNotBlank() } ?: return@forEach
                AlertToneStorageHelper.encodeToneForBackup(
                    context = settingsStore.appContext,
                    alertToneUriString = toneUri,
                    fallbackDisplayName = cfg.alertToneTitle.orEmpty(),
                )?.let { put(key, it) }
            }
        }
    }

    return LocalBackupHelper.serialize(
        prefs = prefs,
        counterConfigs = counterConfigs,
        counterStats = counterStats,
        snapshots = backupSnapshots,
        quietPendingEvents = settingsStore.readQuietPendingEvents(rawPrefs),
        lastMorningSummaryDateKey = settingsStore.getLastMorningSummaryDateKey(rawPrefs),
        vipVaultEntries = vipVaultStore?.getAllOnce(),
        vipArchivedRuns = vipRunArchiveStore?.getAllOnce(),
        vipSpecPreferences = vipSpecPrefsStore?.readOnce()?.let { sp ->
            BackupVipSpecPreferences(
                targetUrl = sp.targetUrl,
                extractionMode = sp.extractionMode,
                liteExtractionMode = sp.liteExtractionMode,
            )
        },
        monitoredCounterKeys = settingsStore.readMonitoredCounterKeys(rawPrefs),
        rawMonitorPreferences = rawMonitorPrefs,
        appPackage = BuildConfig.APPLICATION_ID,
        appVersionName = BuildConfig.VERSION_NAME,
        appVersionCode = BuildConfig.VERSION_CODE,
        alertToneData = embeddedToneData,
        counterAlertToneData = embeddedCounterTones,
        reserveUsers = reserveUsersStore?.loadUsers(),
        reserveUsersPin = reserveUsersStore?.exportPinBackup(),
    )
}

internal fun notifyRestoredToneChannels(
    notificationHelper: NotificationHelper,
    resolvedToneUri: String?,
    fallbackToneUri: String,
    counterConfigs: Map<String, CounterConfig>,
) {
    notificationHelper.createChannels(resolvedToneUri ?: fallbackToneUri)
    counterConfigs.values.forEach { cfg ->
        if (!cfg.alertToneUri.isNullOrBlank()) {
            notificationHelper.createChannels(cfg.alertToneUri)
        }
    }
}

internal suspend fun resolveBackupCounterConfigsWithTones(
    context: Context,
    payloads: List<LocalBackupPayload>,
    baseConfigs: Map<String, CounterConfig>,
): Map<String, CounterConfig> {
    val result = baseConfigs.toMutableMap()
    listOf(MonitorTarget.KEY_RED, MonitorTarget.KEY_FLEX).forEach { key ->
        val currentCfg = result[key]
        val incomingUri = currentCfg?.alertToneUri
        val embeddedForCounter = payloads.asReversed().firstNotNullOfOrNull { p ->
            p.counterAlertToneData[key]?.takeIf { it.base64Data.isNotBlank() }
        }
        if (embeddedForCounter != null && incomingUri != "") {
            val restoredUri = withContext(Dispatchers.IO) {
                AlertToneStorageHelper.restoreToneFromBackup(
                    context = context,
                    toneData = embeddedForCounter,
                    slotKey = key,
                )
            }
            if (!restoredUri.isNullOrBlank()) {
                val title = currentCfg?.alertToneTitle
                    ?.takeIf { it.isNotBlank() && it != "النغمة الافتراضية" }
                    ?: embeddedForCounter.fileName.ifBlank { "نغمة مخصصة" }
                result[key] = (currentCfg ?: CounterConfig()).copy(
                    alertToneUri = restoredUri,
                    alertToneTitle = title,
                )
            }
        } else if (incomingUri == "") {
            withContext(Dispatchers.IO) {
                AlertToneStorageHelper.clearStoredToneFile(context, slotKey = key)
            }
        }
    }
    return result
}

internal suspend fun resolveBackupAlertTone(
    context: Context,
    currentPrefs: MonitorPreferences,
    payloads: List<LocalBackupPayload>,
    isMerge: Boolean,
): ResolvedRestoredTone {
    val latest = payloads.last()
    val payloadWithToneData = payloads.asReversed().firstOrNull {
        it.alertToneData != null && it.alertToneData.base64Data.isNotBlank()
    }
    val embeddedTone = payloadWithToneData?.alertToneData
    if (embeddedTone != null) {
        val restoredUri = withContext(Dispatchers.IO) {
            AlertToneStorageHelper.restoreToneFromBackup(context, embeddedTone)
        }
        if (!restoredUri.isNullOrBlank()) {
            val restoredTitle = latest.alertToneTitle
                .takeIf { it.isNotBlank() && it != "النغمة الافتراضية" }
                ?: payloadWithToneData.alertToneTitle
                    .takeIf { it.isNotBlank() && it != "النغمة الافتراضية" }
                ?: embeddedTone.fileName.ifBlank { "نغمة مخصصة" }
            return ResolvedRestoredTone(
                uri = restoredUri,
                title = restoredTitle,
                needsSelection = false,
            )
        }
    }

    val incomingUri = latest.alertToneUri.trim()
    val incomingTitle = latest.alertToneTitle.ifBlank { "النغمة الافتراضية" }
    if (incomingUri.isBlank()) {
        if (!isMerge) {
            withContext(Dispatchers.IO) {
                AlertToneStorageHelper.clearStoredToneFile(context)
            }
            return ResolvedRestoredTone(
                uri = "",
                title = "النغمة الافتراضية",
                needsSelection = false,
            )
        }
        return ResolvedRestoredTone(
            uri = currentPrefs.alertToneUri,
            title = currentPrefs.alertToneTitle,
            needsSelection = false,
        )
    }

    val incomingPlayable = withContext(Dispatchers.IO) {
        AlertToneStorageHelper.canPlayToneUri(context, incomingUri)
    }
    if (incomingPlayable) {
        val localCopy = withContext(Dispatchers.IO) {
            if (AlertToneStorageHelper.isStoredInternalToneUri(context, incomingUri)) {
                incomingUri
            } else {
                AlertToneStorageHelper.copyToneToInternalStorage(
                    context = context,
                    sourceUri = Uri.parse(incomingUri),
                    displayName = incomingTitle,
                ) ?: incomingUri
            }
        }
        return ResolvedRestoredTone(
            uri = localCopy,
            title = incomingTitle,
            needsSelection = false,
        )
    }

    if (currentPrefs.alertToneUri.isNotBlank()) {
        val currentPlayable = withContext(Dispatchers.IO) {
            AlertToneStorageHelper.canPlayToneUri(context, currentPrefs.alertToneUri)
        }
        if (currentPlayable) {
            return ResolvedRestoredTone(
                uri = currentPrefs.alertToneUri,
                title = currentPrefs.alertToneTitle,
                needsSelection = false,
            )
        }
    }

    return ResolvedRestoredTone(
        uri = incomingUri,
        title = incomingTitle,
        needsSelection = true,
    )
}

internal fun BackupSnapshot.toBackupSnapshotEntity(): MonitorSnapshotEntity = MonitorSnapshotEntity(
    monitorPreset = monitorPreset,
    counterKey = counterKey,
    timestampMs = timestampMs,
    previousCount = previousCount,
    currentCount = currentCount,
    delta = delta,
    direction = direction,
    rawCounterText = rawCounterText,
    extractionSource = extractionSource,
    errorMessage = errorMessage,
)
