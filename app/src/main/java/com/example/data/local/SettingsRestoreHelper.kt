package com.example.data.local

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.model.AppThemePalette
import com.example.model.CounterConfig
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.util.IntervalDurationHelper
import com.example.util.LocalBackupPayload
import com.example.util.RawPreferenceValue

internal object SettingsKeys {
    val MONITOR_PRESET = stringPreferencesKey("monitor_preset")
    val ACTIVE_COUNTER_KEY = stringPreferencesKey("active_counter_key")
    val INTERVAL_SECONDS = intPreferencesKey("interval_seconds")
    val FLASH_DROP_ALERT_ENABLED = booleanPreferencesKey("flash_drop_alert_enabled")
    val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
    val QUIET_START_MINUTES = intPreferencesKey("quiet_start_minutes")
    val QUIET_END_MINUTES = intPreferencesKey("quiet_end_minutes")
    val MORNING_SUMMARY_ENABLED = booleanPreferencesKey("morning_summary_enabled")
    val QUIET_PENDING_EVENTS_JSON = stringPreferencesKey("quiet_pending_events_json")
    val LAST_MORNING_SUMMARY_DATE = stringPreferencesKey("last_morning_summary_date")
    val FLOATING_OVERLAY_ENABLED = booleanPreferencesKey("floating_overlay_enabled")
    val FLOATING_OVERLAY_CONFIG_JSON = stringPreferencesKey("floating_overlay_config_json")
    val COUNTER_CONFIGS_JSON = stringPreferencesKey("counter_configs_json")
    val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
    val ALERT_TONE_URI = stringPreferencesKey("alert_tone_uri")
    val ALERT_TONE_TITLE = stringPreferencesKey("alert_tone_title")
    val NEEDS_ALERT_TONE_SELECTION = booleanPreferencesKey("needs_alert_tone_selection")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val THEME_PALETTE = stringPreferencesKey("theme_palette")
    val AUTO_VIP_SNAPSHOT_ON_DROP = booleanPreferencesKey("auto_vip_snapshot_on_drop")
    val SHOW_PERSISTENT_NOTIFICATION = booleanPreferencesKey("show_persistent_notification")
    val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
}

internal fun applyRestoredSettingsToPreferences(
    prefs: MutablePreferences,
    payload: LocalBackupPayload,
    restoreSettings: Boolean,
    restoreStats: Boolean,
    mergeMode: Boolean,
    overrideAlertToneUri: String?,
    overrideAlertToneTitle: String?,
    isSupportedCounterKey: (String?) -> Boolean,
    coerceCounterKey: (String?, MonitorPreset) -> String,
    monitoringEnabledKey: (String) -> Preferences.Key<Boolean>,
    readCounterConfigs: (Preferences) -> Map<String, CounterConfig>,
) {
    if (restoreSettings) {
        prefs[SettingsKeys.INTERVAL_SECONDS] = payload.intervalSeconds.coerceIn(
            IntervalDurationHelper.MIN_INTERVAL_SECONDS,
            IntervalDurationHelper.MAX_INTERVAL_SECONDS,
        )
        prefs[SettingsKeys.FLASH_DROP_ALERT_ENABLED] = payload.flashDropAlertEnabled
        prefs[SettingsKeys.QUIET_HOURS_ENABLED] = payload.quietHoursEnabled
        prefs[SettingsKeys.QUIET_START_MINUTES] = payload.quietStartMinutes.coerceIn(0, 23 * 60 + 59)
        prefs[SettingsKeys.QUIET_END_MINUTES] = payload.quietEndMinutes.coerceIn(0, 23 * 60 + 59)
        prefs[SettingsKeys.MORNING_SUMMARY_ENABLED] = payload.morningSummaryEnabled
        prefs[SettingsKeys.VIBRATION_ENABLED] = payload.vibrationEnabled
        prefs[SettingsKeys.SHOW_PERSISTENT_NOTIFICATION] = payload.showPersistentNotification
        prefs[SettingsKeys.THEME_MODE] = payload.themeMode.name
        prefs[SettingsKeys.THEME_PALETTE] = AppThemePalette.CARBON_DARK.name
        prefs[SettingsKeys.AUTO_VIP_SNAPSHOT_ON_DROP] = payload.autoVipSnapshotOnDropEnabled
        prefs[SettingsKeys.FLOATING_OVERLAY_CONFIG_JSON] =
            SettingsJsonCodec.encodeFloatingOverlayConfig(payload.floatingOverlayConfig)

        val supportedConfigs = payload.counterConfigs.filterKeys(isSupportedCounterKey)
        if (payload.isFullBackup) {
            val safeKey = coerceCounterKey(payload.activeCounterKey, payload.monitorPreset)
            val safePreset = if (safeKey == MonitorTarget.KEY_FLEX) {
                MonitorPreset.VODAFONE_FLEX
            } else {
                MonitorPreset.VODAFONE_RED
            }
            prefs[SettingsKeys.MONITOR_PRESET] = safePreset.name
            prefs[SettingsKeys.ACTIVE_COUNTER_KEY] = safeKey
            prefs.remove(SettingsKeys.MONITORING_ENABLED)
            if (!mergeMode) {
                prefs.asMap().keys.toList()
                    .filter { it.name.endsWith("_monitoring_enabled") }
                    .forEach { prefs.remove(it) }
            }
            val supportedMonitored = payload.monitoredCounterKeys.filter(isSupportedCounterKey)
            if (supportedMonitored.isNotEmpty()) {
                supportedMonitored.forEach { key ->
                    prefs[monitoringEnabledKey(key)] = true
                }
            } else if (payload.isMonitoringEnabled) {
                prefs[monitoringEnabledKey(safeKey)] = true
            }
            prefs[SettingsKeys.ALERT_TONE_URI] = overrideAlertToneUri ?: payload.alertToneUri
            prefs[SettingsKeys.ALERT_TONE_TITLE] = (overrideAlertToneTitle ?: payload.alertToneTitle)
                .ifBlank { "النغمة الافتراضية" }
            prefs[SettingsKeys.HAS_COMPLETED_ONBOARDING] = payload.hasCompletedOnboarding
            prefs[SettingsKeys.FLOATING_OVERLAY_ENABLED] = payload.floatingOverlayEnabled

            if (mergeMode) {
                if (supportedConfigs.isNotEmpty()) {
                    val mergedConfigs = readCounterConfigs(prefs).toMutableMap()
                    supportedConfigs.forEach { (k, cfg) ->
                        mergedConfigs.putIfAbsent(k, cfg)
                    }
                    prefs[SettingsKeys.COUNTER_CONFIGS_JSON] =
                        SettingsJsonCodec.encodeCounterConfigs(mergedConfigs)
                }
            } else {
                if (supportedConfigs.isEmpty()) {
                    prefs.remove(SettingsKeys.COUNTER_CONFIGS_JSON)
                } else {
                    prefs[SettingsKeys.COUNTER_CONFIGS_JSON] =
                        SettingsJsonCodec.encodeCounterConfigs(supportedConfigs)
                }
            }
        } else {
            if (supportedConfigs.isNotEmpty()) {
                val mergedConfigs = readCounterConfigs(prefs).toMutableMap()
                mergedConfigs.putAll(supportedConfigs)
                prefs[SettingsKeys.COUNTER_CONFIGS_JSON] =
                    SettingsJsonCodec.encodeCounterConfigs(mergedConfigs)
            }
        }
    }

    if (restoreStats && payload.isFullBackup) {
        val supportedQuiet = payload.quietPendingEvents.filter { isSupportedCounterKey(it.counterKey) }
        val supportedStats = payload.counterStats.filterKeys(isSupportedCounterKey)
        if (mergeMode) {
            val existingQuiet = SettingsJsonCodec.decodeQuietEvents(
                prefs[SettingsKeys.QUIET_PENDING_EVENTS_JSON].orEmpty(),
            ).filter { isSupportedCounterKey(it.counterKey) }
            val mergedQuiet = (existingQuiet + supportedQuiet)
                .distinctBy { "${it.counterKey}|${it.timestampMs}" }
                .sortedBy { it.timestampMs }
                .takeLast(40)
            if (mergedQuiet.isEmpty()) {
                prefs.remove(SettingsKeys.QUIET_PENDING_EVENTS_JSON)
            } else {
                prefs[SettingsKeys.QUIET_PENDING_EVENTS_JSON] =
                    SettingsJsonCodec.encodeQuietEvents(mergedQuiet)
            }
            if (prefs[SettingsKeys.LAST_MORNING_SUMMARY_DATE].isNullOrBlank() &&
                payload.lastMorningSummaryDateKey.isNotBlank()
            ) {
                prefs[SettingsKeys.LAST_MORNING_SUMMARY_DATE] = payload.lastMorningSummaryDateKey
            }
            supportedStats.forEach { (counterKey, incomingStats) ->
                val existing = SettingsStatsHelper.readCounterStats(prefs, counterKey)
                if (!existing.hasAnyData()) {
                    SettingsStatsHelper.writeCounterStats(prefs, counterKey, incomingStats)
                }
            }
        } else {
            if (supportedQuiet.isEmpty()) {
                prefs.remove(SettingsKeys.QUIET_PENDING_EVENTS_JSON)
            } else {
                prefs[SettingsKeys.QUIET_PENDING_EVENTS_JSON] =
                    SettingsJsonCodec.encodeQuietEvents(supportedQuiet)
            }
            if (payload.lastMorningSummaryDateKey.isBlank()) {
                prefs.remove(SettingsKeys.LAST_MORNING_SUMMARY_DATE)
            } else {
                prefs[SettingsKeys.LAST_MORNING_SUMMARY_DATE] = payload.lastMorningSummaryDateKey
            }

            SettingsStatsHelper.clearAllCounterStats(prefs)
            supportedStats.forEach { (counterKey, stats) ->
                SettingsStatsHelper.writeCounterStats(prefs, counterKey, stats)
            }
        }
    }

    if (restoreSettings && restoreStats && !mergeMode && payload.isFullBackup && payload.rawMonitorPreferences.isNotEmpty()) {
        val managedKeyNames = prefs.asMap().keys.map { it.name }.toSet()
        payload.rawMonitorPreferences.forEach { (name, value) ->
            if (name in managedKeyNames ||
                name == SettingsKeys.MONITORING_ENABLED.name ||
                name == SettingsKeys.ALERT_TONE_URI.name ||
                name == SettingsKeys.ALERT_TONE_TITLE.name ||
                name == SettingsKeys.NEEDS_ALERT_TONE_SELECTION.name ||
                name.endsWith("_monitoring_enabled") ||
                SettingsStatsHelper.isCounterStatKeyName(name)
            ) {
                return@forEach
            }
            when (value) {
                is RawPreferenceValue.BoolVal -> prefs[booleanPreferencesKey(name)] = value.value
                is RawPreferenceValue.IntVal -> prefs[intPreferencesKey(name)] = value.value
                is RawPreferenceValue.LongVal -> prefs[longPreferencesKey(name)] = value.value
                is RawPreferenceValue.FloatVal -> prefs[floatPreferencesKey(name)] = value.value
                is RawPreferenceValue.DoubleVal -> prefs[doublePreferencesKey(name)] = value.value
                is RawPreferenceValue.StringVal -> prefs[stringPreferencesKey(name)] = value.value
                is RawPreferenceValue.StringSetVal -> prefs[stringSetPreferencesKey(name)] = value.value
            }
        }
    }
}
