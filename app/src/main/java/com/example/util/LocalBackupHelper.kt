package com.example.util

import com.example.model.AppThemeMode
import com.example.model.AppThemePalette
import com.example.model.ChangeDirection
import com.example.model.CounterConfig
import com.example.model.CounterStats
import com.example.model.FloatingOverlayConfig
import com.example.model.MonitorPreferences
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.model.QuietAlertEvent
import com.example.vip.ExtractionMode
import com.example.vip.VipArchivedRun
import com.example.vip.VipRunArchiveSerializer
import com.example.vip.VipVaultEntry
import com.example.vip.VipVaultSerializer
import org.json.JSONArray
import org.json.JSONObject

data class BackupSnapshot(
    val monitorPreset: MonitorPreset,
    val counterKey: String,
    val timestampMs: Long,
    val previousCount: Long?,
    val currentCount: Long?,
    val delta: Long,
    val direction: ChangeDirection,
    val rawCounterText: String,
    val extractionSource: String,
    val errorMessage: String? = null,
)

data class BackupVipSpecPreferences(
    val targetUrl: String = MonitorTarget.RED_URL,
    val extractionMode: ExtractionMode = ExtractionMode.BATCH28_UPWARD_SCROLL,
    val liteExtractionMode: Boolean = true,
)

data class BackupSummary(
    val snapshotsCount: Int,
    val statsCountersCount: Int,
    val vipVaultCount: Int,
    val vipArchivedRunsCount: Int,
    val reserveUsersCount: Int = 0,
    val hasReserveUsersPin: Boolean = false,
)

sealed class RawPreferenceValue {
    data class BoolVal(val value: Boolean) : RawPreferenceValue()
    data class IntVal(val value: Int) : RawPreferenceValue()
    data class LongVal(val value: Long) : RawPreferenceValue()
    data class FloatVal(val value: Float) : RawPreferenceValue()
    data class DoubleVal(val value: Double) : RawPreferenceValue()
    data class StringVal(val value: String) : RawPreferenceValue()
    data class StringSetVal(val value: Set<String>) : RawPreferenceValue()
}

enum class BackupImportMode {
    MERGE,
    REPLACE,
}

data class BackupImportSelection(
    val includeSettings: Boolean = true,
    val includeSnapshotsAndStats: Boolean = true,
    val includeVipData: Boolean = true,
    val includeReserveUsers: Boolean = true,
    val mode: BackupImportMode = BackupImportMode.REPLACE,
) {
    val hasAnySelected: Boolean
        get() = includeSettings || includeSnapshotsAndStats || includeVipData || includeReserveUsers
}

data class LocalBackupPayload(
    val activeCounterKey: String,
    val intervalSeconds: Int,
    val notifyOnIncrease: Boolean,
    val notifyOnDecrease: Boolean,
    val flashDropAlertEnabled: Boolean = true,
    val flashDropMinDelta: Long = 10L,
    val quietHoursEnabled: Boolean,
    val quietStartMinutes: Int,
    val quietEndMinutes: Int,
    val morningSummaryEnabled: Boolean,
    val soundEnabled: Boolean,
    val vibrationEnabled: Boolean,
    val showPersistentNotification: Boolean,
    val themeMode: AppThemeMode,
    val themePalette: AppThemePalette = AppThemePalette.CARBON_DARK,
    val autoVipSnapshotOnDropEnabled: Boolean = true,
    val floatingOverlayConfig: FloatingOverlayConfig = FloatingOverlayConfig(),
    val counterConfigs: Map<String, CounterConfig> = emptyMap(),
    val version: Int = LocalBackupHelper.BACKUP_VERSION,
    val exportedAtMs: Long = 0L,
    val monitorPreset: MonitorPreset = MonitorPreset.VODAFONE_RED,
    val isMonitoringEnabled: Boolean = false,
    val alertToneUri: String = "",
    val alertToneTitle: String = "النغمة الافتراضية",
    val hasCompletedOnboarding: Boolean = true,
    val floatingOverlayEnabled: Boolean = true,
    val quietPendingEvents: List<QuietAlertEvent> = emptyList(),
    val lastMorningSummaryDateKey: String = "",
    val counterStats: Map<String, CounterStats> = emptyMap(),
    val snapshots: List<BackupSnapshot> = emptyList(),
    val vipVaultEntries: List<VipVaultEntry>? = null,
    val vipArchivedRuns: List<VipArchivedRun>? = null,
    val vipSpecPreferences: BackupVipSpecPreferences? = null,
    val monitoredCounterKeys: Set<String> = emptySet(),
    val rawMonitorPreferences: Map<String, RawPreferenceValue> = emptyMap(),
    val alertToneData: BackupAlertToneData? = null,
    val counterAlertToneData: Map<String, BackupAlertToneData> = emptyMap(),
    val reserveUsers: List<ReserveUserProfile>? = null,
    val reserveUsersPin: ReserveUsersPinBackup? = null,
) {
    val isFullBackup: Boolean
        get() = version >= 3

    fun summarize(): BackupSummary = BackupSummary(
        snapshotsCount = snapshots.size,
        statsCountersCount = counterStats.count { (_, s) -> s.hasAnyData() },
        vipVaultCount = vipVaultEntries?.size ?: 0,
        vipArchivedRunsCount = vipArchivedRuns?.size ?: 0,
        reserveUsersCount = reserveUsers?.size ?: 0,
        hasReserveUsersPin = reserveUsersPin != null,
    )
}

object LocalBackupHelper {

    const val BACKUP_VERSION = 6

    private fun isSupportedCounterKey(key: String): Boolean = isBackupSupportedCounterKey(key)

    fun serialize(
        prefs: MonitorPreferences,
        counterConfigs: Map<String, CounterConfig> = emptyMap(),
        counterStats: Map<String, CounterStats> = emptyMap(),
        snapshots: List<BackupSnapshot> = emptyList(),
        quietPendingEvents: List<QuietAlertEvent> = emptyList(),
        lastMorningSummaryDateKey: String = "",
        vipVaultEntries: List<VipVaultEntry>? = null,
        vipArchivedRuns: List<VipArchivedRun>? = null,
        vipSpecPreferences: BackupVipSpecPreferences? = null,
        monitoredCounterKeys: Set<String> = emptySet(),
        rawMonitorPreferences: Map<String, RawPreferenceValue> = emptyMap(),
        appPackage: String = "",
        appVersionName: String = "",
        appVersionCode: Int = 0,
        alertToneData: BackupAlertToneData? = null,
        counterAlertToneData: Map<String, BackupAlertToneData> = emptyMap(),
        reserveUsers: List<ReserveUserProfile>? = null,
        reserveUsersPin: ReserveUsersPinBackup? = null,
    ): String {
        val safeActiveKey = if (prefs.activeCounterKey == MonitorTarget.KEY_FLEX) {
            MonitorTarget.KEY_FLEX
        } else {
            MonitorTarget.KEY_RED
        }
        val safePreset = if (safeActiveKey == MonitorTarget.KEY_FLEX) {
            MonitorPreset.VODAFONE_FLEX
        } else {
            MonitorPreset.VODAFONE_RED
        }
        val root = JSONObject().apply {
            put("version", BACKUP_VERSION)
            put("exportedAtMs", System.currentTimeMillis())
            put("monitorPreset", safePreset.name)
            put("activeCounterKey", safeActiveKey)
            put("intervalSeconds", prefs.intervalSeconds)
            put("isMonitoringEnabled", prefs.isMonitoringEnabled)
            put("monitoredCounterKeys", JSONArray().apply {
                monitoredCounterKeys.filter(::isSupportedCounterKey).forEach { put(it) }
            })
            put("notifyOnIncrease", true)
            put("notifyOnDecrease", false)
            put("flashDropAlertEnabled", prefs.flashDropAlertEnabled)
            put("flashDropMinDelta", MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong())
            put("quietHoursEnabled", prefs.quietHoursEnabled)
            put("quietStartMinutes", prefs.quietStartMinutes)
            put("quietEndMinutes", prefs.quietEndMinutes)
            put("morningSummaryEnabled", prefs.morningSummaryEnabled)
            put("lastMorningSummaryDateKey", lastMorningSummaryDateKey)
            put("soundEnabled", true)
            put("vibrationEnabled", prefs.vibrationEnabled)
            put("alertToneUri", prefs.alertToneUri)
            put("alertToneTitle", prefs.alertToneTitle)
            if (alertToneData != null && alertToneData.base64Data.isNotBlank()) {
                put(
                    "alertToneData",
                    JSONObject().apply {
                        put("fileName", alertToneData.fileName)
                        put("mimeType", alertToneData.mimeType)
                        put("base64Data", alertToneData.base64Data)
                    },
                )
            }
            if (counterAlertToneData.isNotEmpty()) {
                val tonesObj = JSONObject()
                counterAlertToneData.forEach { (key, data) ->
                    if (isSupportedCounterKey(key) && data.base64Data.isNotBlank()) {
                        tonesObj.put(
                            key,
                            JSONObject().apply {
                                put("fileName", data.fileName)
                                put("mimeType", data.mimeType)
                                put("base64Data", data.base64Data)
                            },
                        )
                    }
                }
                if (tonesObj.length() > 0) {
                    put("counterAlertToneData", tonesObj)
                }
            }
            put("showPersistentNotification", prefs.showPersistentNotification)
            put("hasCompletedOnboarding", prefs.hasCompletedOnboarding)
            put("themeMode", prefs.themeMode.name)
            put("themePalette", AppThemePalette.CARBON_DARK.name)
            put("autoVipSnapshotOnDropEnabled", prefs.autoVipSnapshotOnDropEnabled)
            put("floatingOverlayEnabled", prefs.floatingOverlayEnabled)
            put("floatingOverlayConfig", JSONObject().apply {
                val fc = prefs.floatingOverlayConfig.normalized()
                put("pinnedCounterKey", fc.pinnedCounterKey)
                put("showStatusDot", fc.showStatusDot)
                put("showCounterName", fc.showCounterName)
                put("showCountValue", fc.showCountValue)
                put("showDeltaChip", fc.showDeltaChip)
                put("showVipButton", fc.showVipButton)
                put("showRefreshButton", fc.showRefreshButton)
                put("showMonitorToggleButton", fc.showMonitorToggleButton)
                put("showCloseButton", fc.showCloseButton)
                put("primaryTapAction", fc.primaryTapAction.name)
                put("longPressAction", fc.longPressAction.name)
                put("scalePercent", fc.scalePercent)
                put("opacityPercent", fc.opacityPercent)
            })

            val quietEventsArr = JSONArray()
            quietPendingEvents.filter { isSupportedCounterKey(it.counterKey) }.forEach { e ->
                quietEventsArr.put(
                    JSONObject().apply {
                        put("counterKey", e.counterKey)
                        put("counterTitle", e.counterTitle)
                        put("previousCount", e.previousCount)
                        put("newCount", e.newCount)
                        put("delta", e.delta)
                        put("direction", e.direction.name)
                        put("timestampMs", e.timestampMs)
                    }
                )
            }
            put("quietPendingEvents", quietEventsArr)

            val configsObj = JSONObject()
            counterConfigs.forEach { (key, cfg) ->
                if (isSupportedCounterKey(key) && cfg.hasAnyCustomValue) {
                    configsObj.put(
                        key,
                        JSONObject().apply {
                            if (cfg.intervalSecondsOverride != null) {
                                put("intervalSecondsOverride", cfg.intervalSecondsOverride)
                            }
                            put("alertCooldownSeconds", cfg.alertCooldownSeconds)
                            if (cfg.accentColorArgb != null) {
                                put("accentColorArgb", cfg.accentColorArgb)
                            }
                            if (cfg.alertToneUri != null) {
                                put("alertToneUri", cfg.alertToneUri)
                            }
                            if (cfg.alertToneTitle != null) {
                                put("alertToneTitle", cfg.alertToneTitle)
                            }
                            if (cfg.autoSmartMonitoringEnabled) {
                                put("autoSmartMonitoringEnabled", true)
                            }
                        },
                    )
                }
            }
            put("counterConfigs", configsObj)

            val statsObj = JSONObject()
            counterStats.forEach { (key, s) ->
                if (!isSupportedCounterKey(key)) return@forEach
                if (s.hasAnyData()) {
                    statsObj.put(
                        key,
                        JSONObject().apply {
                            if (s.lastKnownCount != null) put("lastKnownCount", s.lastKnownCount)
                            if (s.previousCount != null) put("previousCount", s.previousCount)
                            put("lastDelta", s.lastDelta)
                            put("lastDirection", s.lastDirection.name)
                            put("lastRawText", s.lastRawText)
                            put("lastExtractionSource", s.lastExtractionSource)
                            if (s.lastCheckTimestampMs != null) put("lastCheckTimestampMs", s.lastCheckTimestampMs)
                            if (s.lastChangedTimestampMs != null) put("lastChangedTimestampMs", s.lastChangedTimestampMs)
                            if (s.lastSuddenIncreaseTimestampMs != null) put("lastSuddenIncreaseTimestampMs", s.lastSuddenIncreaseTimestampMs)
                            if (s.lastAlertTimestampMs != null) put("lastAlertTimestampMs", s.lastAlertTimestampMs)
                            if (s.lastErrorMessage != null) put("lastErrorMessage", s.lastErrorMessage)
                            put("totalChecksCount", s.totalChecksCount)
                            put("increaseAlertsCount", s.increaseAlertsCount)
                            put("decreaseEventsCount", s.decreaseEventsCount)
                            if (s.minObservedCount != null) put("minObservedCount", s.minObservedCount)
                            if (s.maxObservedCount != null) put("maxObservedCount", s.maxObservedCount)
                        },
                    )
                }
            }
            put("counterStats", statsObj)

            val snapshotsArr = JSONArray()
            snapshots.filter { isSupportedCounterKey(it.counterKey) }.forEach { snap ->
                snapshotsArr.put(
                    JSONObject().apply {
                        put("monitorPreset", snap.monitorPreset.name)
                        put("counterKey", snap.counterKey)
                        put("timestampMs", snap.timestampMs)
                        if (snap.previousCount != null) put("previousCount", snap.previousCount)
                        if (snap.currentCount != null) put("currentCount", snap.currentCount)
                        put("delta", snap.delta)
                        put("direction", snap.direction.name)
                        put("rawCounterText", snap.rawCounterText)
                        put("extractionSource", snap.extractionSource)
                        if (snap.errorMessage != null) put("errorMessage", snap.errorMessage)
                    }
                )
            }
            put("snapshots", snapshotsArr)

            if (vipVaultEntries != null) {
                put("vipVaultEntries", JSONArray(VipVaultSerializer.serialize(vipVaultEntries)))
            }
            if (vipArchivedRuns != null) {
                put("vipArchivedRuns", JSONArray(VipRunArchiveSerializer.encodeList(vipArchivedRuns, maxCount = null)))
            }
            if (vipSpecPreferences != null) {
                put(
                    "vipSpecPreferences",
                    JSONObject().apply {
                        val safeVipUrl = if (vipSpecPreferences.targetUrl == MonitorTarget.FLEX_URL) {
                            MonitorTarget.FLEX_URL
                        } else {
                            MonitorTarget.RED_URL
                        }
                        put("targetUrl", safeVipUrl)
                        put("extractionMode", vipSpecPreferences.extractionMode.name)
                        put("liteExtractionMode", vipSpecPreferences.liteExtractionMode)
                    },
                )
            }

            if (reserveUsers != null) {
                val usersArr = JSONArray()
                reserveUsers.forEach { user ->
                    val cleanId = user.nationalId.filter { it.isDigit() }
                    val cleanFirst = user.firstName.trim()
                    val cleanLast = user.lastName.trim()
                    if (cleanId.isNotEmpty() && (cleanFirst.isNotEmpty() || cleanLast.isNotEmpty())) {
                        usersArr.put(
                            JSONObject()
                                .put("id", user.id)
                                .put("nationalId", cleanId)
                                .put("firstName", cleanFirst)
                                .put("lastName", cleanLast)
                                .put("paymentProofOption", user.paymentProofOption.name),
                        )
                    }
                }
                put("reserveUsers", usersArr)
            }
            if (reserveUsersPin != null &&
                reserveUsersPin.saltBase64.isNotBlank() &&
                reserveUsersPin.hashBase64.isNotBlank()
            ) {
                put(
                    "reserveUsersPin",
                    JSONObject()
                        .put("saltBase64", reserveUsersPin.saltBase64)
                        .put("hashBase64", reserveUsersPin.hashBase64),
                )
            }

            if (rawMonitorPreferences.isNotEmpty()) {
                val rawPrefsObj = JSONObject()
                rawMonitorPreferences.toSortedMap().forEach { (k, v) ->
                    rawPrefsObj.put(k, encodeRawPreferenceValue(v))
                }
                put("rawMonitorPreferences", rawPrefsObj)
            }

            put(
                "exportManifest",
                JSONObject().apply {
                    put("backupVersion", BACKUP_VERSION)
                    if (appPackage.isNotBlank()) put("appPackage", appPackage)
                    if (appVersionName.isNotBlank()) put("appVersionName", appVersionName)
                    if (appVersionCode > 0) put("appVersionCode", appVersionCode)
                    put("includesAllMonitorSnapshots", true)
                    put("includesAllMonitorPreferences", true)
                    put("includesAllVipData", vipVaultEntries != null && vipArchivedRuns != null && vipSpecPreferences != null)
                    put("includesReserveUsers", reserveUsers != null)
                    put("hasReserveUsersPin", reserveUsersPin != null)
                    put("hasEmbeddedAlertTone", alertToneData != null && alertToneData.base64Data.isNotBlank())
                    put(
                        "counts",
                        JSONObject().apply {
                            put("snapshots", snapshotsArr.length())
                            put("counterStats", statsObj.length())
                            put("counterConfigs", configsObj.length())
                            put("quietPendingEvents", quietEventsArr.length())
                            put("monitoredCounterKeys", monitoredCounterKeys.count(::isSupportedCounterKey))
                            put("vipVaultEntries", vipVaultEntries?.size ?: 0)
                            put("vipArchivedRuns", vipArchivedRuns?.size ?: 0)
                            put("reserveUsers", reserveUsers?.size ?: 0)
                            put("rawMonitorPreferences", rawMonitorPreferences.size)
                        },
                    )
                },
            )
        }
        return root.toString(2)
    }

    fun parse(jsonText: String): LocalBackupPayload? = parseLocalBackupPayload(jsonText)

    private fun encodeRawPreferenceValue(value: RawPreferenceValue): JSONObject = JSONObject().apply {
        when (value) {
            is RawPreferenceValue.BoolVal -> {
                put("type", "boolean")
                put("value", value.value)
            }
            is RawPreferenceValue.IntVal -> {
                put("type", "int")
                put("value", value.value)
            }
            is RawPreferenceValue.LongVal -> {
                put("type", "long")
                put("value", value.value)
            }
            is RawPreferenceValue.FloatVal -> {
                put("type", "float")
                put("value", value.value.toDouble())
            }
            is RawPreferenceValue.DoubleVal -> {
                put("type", "double")
                put("value", value.value)
            }
            is RawPreferenceValue.StringVal -> {
                put("type", "string")
                put("value", value.value)
            }
            is RawPreferenceValue.StringSetVal -> {
                put("type", "stringSet")
                put("value", JSONArray().apply { value.value.forEach(::put) })
            }
        }
    }
}
