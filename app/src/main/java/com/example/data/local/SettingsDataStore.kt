package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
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
import com.example.util.LocalBackupPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.monitorDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "red_monitor_prefs")

class SettingsDataStore(private val context: Context) {

    internal val appContext: Context
        get() = context.applicationContext

    private val Keys = SettingsKeys

    val rawDataFlow: Flow<Preferences> = context.monitorDataStore.data

    val preferencesFlow: Flow<MonitorPreferences> =
        context.monitorDataStore.data.map { prefs ->
            toMonitorPreferences(prefs)
        }

    private fun isSupportedCounterKey(counterKey: String?): Boolean =
        counterKey == MonitorTarget.KEY_RED || counterKey == MonitorTarget.KEY_FLEX

    private fun coerceCounterKey(counterKey: String?, fallbackPreset: MonitorPreset = MonitorPreset.VODAFONE_RED): String =
        when (counterKey) {
            MonitorTarget.KEY_FLEX -> MonitorTarget.KEY_FLEX
            MonitorTarget.KEY_RED -> MonitorTarget.KEY_RED
            else -> if (fallbackPreset == MonitorPreset.VODAFONE_FLEX) {
                MonitorTarget.KEY_FLEX
            } else {
                MonitorTarget.KEY_RED
            }
        }

    private fun coercePreset(presetName: String?): MonitorPreset =
        when (presetName) {
            MonitorPreset.VODAFONE_FLEX.name -> MonitorPreset.VODAFONE_FLEX
            else -> MonitorPreset.VODAFONE_RED
        }

    private fun monitoringEnabledKey(counterKey: String) =
        booleanPreferencesKey("${counterKey}_monitoring_enabled")

    private fun resolvedActiveCounterKey(prefs: Preferences): String {
        val activePreset = coercePreset(prefs[Keys.MONITOR_PRESET])
        return coerceCounterKey(prefs[Keys.ACTIVE_COUNTER_KEY], activePreset)
    }

    private fun migrateLegacyMonitoringIfNeeded(prefs: MutablePreferences) {
        val legacy = prefs[Keys.MONITORING_ENABLED] ?: return
        val prevActive = resolvedActiveCounterKey(prefs)
        if (prefs[monitoringEnabledKey(prevActive)] == null) {
            prefs[monitoringEnabledKey(prevActive)] = legacy
        }
        prefs.remove(Keys.MONITORING_ENABLED)
    }

    fun isCounterMonitoringEnabled(prefs: Preferences, counterKey: String): Boolean {
        if (!isSupportedCounterKey(counterKey)) return false
        val explicit = prefs[monitoringEnabledKey(counterKey)]
        if (explicit != null) return explicit
        val hasAnyPerCounterFlag = prefs.asMap().keys.any {
            it.name.endsWith("_monitoring_enabled") &&
                isSupportedCounterKey(it.name.removeSuffix("_monitoring_enabled"))
        }
        if (hasAnyPerCounterFlag) return false
        return (prefs[Keys.MONITORING_ENABLED] == true) && (counterKey == resolvedActiveCounterKey(prefs))
    }

    fun readMonitoredCounterKeys(prefs: Preferences): Set<String> {
        val explicit = prefs.asMap().entries.mapNotNullTo(LinkedHashSet()) { (k, v) ->
            if (k.name.endsWith("_monitoring_enabled") && (v as? Boolean == true)) {
                k.name.removeSuffix("_monitoring_enabled").takeIf(::isSupportedCounterKey)
            } else {
                null
            }
        }
        if (explicit.isNotEmpty()) return explicit
        if (prefs.asMap().keys.none {
                it.name.endsWith("_monitoring_enabled") &&
                    isSupportedCounterKey(it.name.removeSuffix("_monitoring_enabled"))
            } &&
            prefs[Keys.MONITORING_ENABLED] == true
        ) {
            return setOf(resolvedActiveCounterKey(prefs))
        }
        return emptySet()
    }

    fun toMonitorPreferences(prefs: Preferences): MonitorPreferences {
        val storedPreset = coercePreset(prefs[Keys.MONITOR_PRESET])
        val activeKey = coerceCounterKey(prefs[Keys.ACTIVE_COUNTER_KEY], storedPreset)
        val activePreset = if (activeKey == MonitorTarget.KEY_FLEX) {
            MonitorPreset.VODAFONE_FLEX
        } else {
            MonitorPreset.VODAFONE_RED
        }
        val stats = readCounterStats(prefs, activeKey)
        val defaultName = when (activePreset) {
            MonitorPreset.VODAFONE_RED -> "أرقام فودافون ريد"
            MonitorPreset.VODAFONE_FLEX -> "أرقام فودافون فليكس"
        }
        val activeMonitoring = isCounterMonitoringEnabled(prefs, activeKey)
        val anyMonitoring = readMonitoredCounterKeys(prefs).isNotEmpty()

        return MonitorPreferences(
            monitorPreset = activePreset,
            activeCounterKey = activeKey,
            activeCounterName = defaultName,
            intervalSeconds = prefs[Keys.INTERVAL_SECONDS] ?: 60,
            notifyOnIncrease = true,
            notifyOnDecrease = false,
            flashDropAlertEnabled = prefs[Keys.FLASH_DROP_ALERT_ENABLED] ?: true,
            flashDropMinDelta = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
            quietStartMinutes = prefs[Keys.QUIET_START_MINUTES] ?: (23 * 60),
            quietEndMinutes = prefs[Keys.QUIET_END_MINUTES] ?: (8 * 60),
            morningSummaryEnabled = prefs[Keys.MORNING_SUMMARY_ENABLED] ?: true,
            floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: true,
            floatingOverlayConfig = readFloatingOverlayConfig(prefs),
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            soundEnabled = true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            alertToneUri = prefs[Keys.ALERT_TONE_URI] ?: "",
            alertToneTitle = prefs[Keys.ALERT_TONE_TITLE] ?: "النغمة الافتراضية",
            needsAlertToneSelection = prefs[Keys.NEEDS_ALERT_TONE_SELECTION]
                ?: (prefs[Keys.ALERT_TONE_URI].isNullOrBlank() && !(prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false)),
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.SYSTEM,
            themePalette = AppThemePalette.CARBON_DARK,
            autoVipSnapshotOnDropEnabled = prefs[Keys.AUTO_VIP_SNAPSHOT_ON_DROP] ?: true,
            showPersistentNotification = prefs[Keys.SHOW_PERSISTENT_NOTIFICATION] ?: true,
            isMonitoringEnabled = activeMonitoring,
            lastKnownCount = stats.lastKnownCount,
            previousCount = stats.previousCount,
            lastDelta = stats.lastDelta,
            lastDirection = stats.lastDirection,
            lastRawText = stats.lastRawText,
            lastExtractionSource = stats.lastExtractionSource,
            lastCheckTimestampMs = stats.lastCheckTimestampMs,
            lastChangedTimestampMs = stats.lastChangedTimestampMs,
            lastSuddenIncreaseTimestampMs = stats.lastSuddenIncreaseTimestampMs,
            lastErrorMessage = stats.lastErrorMessage,
            totalChecksCount = stats.totalChecksCount,
            increaseAlertsCount = stats.increaseAlertsCount,
            decreaseEventsCount = stats.decreaseEventsCount,
            minObservedCount = stats.minObservedCount,
            maxObservedCount = stats.maxObservedCount,
            anyMonitoringEnabled = anyMonitoring,
        )
    }

    fun readCounterStats(prefs: Preferences, counterKey: String): CounterStats =
        SettingsStatsHelper.readCounterStats(prefs, counterKey)

    suspend fun setActiveCounter(
        preset: MonitorPreset,
        counterKey: String,
    ) {
        val safeKey = coerceCounterKey(counterKey, preset)
        val safePreset = if (safeKey == MonitorTarget.KEY_FLEX) {
            MonitorPreset.VODAFONE_FLEX
        } else {
            MonitorPreset.VODAFONE_RED
        }
        context.monitorDataStore.edit { prefs ->
            migrateLegacyMonitoringIfNeeded(prefs)
            prefs[Keys.MONITOR_PRESET] = safePreset.name
            prefs[Keys.ACTIVE_COUNTER_KEY] = safeKey
        }
    }

    suspend fun updateIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(
            com.example.util.IntervalDurationHelper.MIN_INTERVAL_SECONDS,
            com.example.util.IntervalDurationHelper.MAX_INTERVAL_SECONDS,
        )
        context.monitorDataStore.edit { it[Keys.INTERVAL_SECONDS] = clamped }
    }

    suspend fun setFlashDropAlertEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.FLASH_DROP_ALERT_ENABLED] = enabled }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.QUIET_HOURS_ENABLED] = enabled }
    }

    suspend fun setQuietStartMinutes(minutes: Int) {
        context.monitorDataStore.edit {
            it[Keys.QUIET_START_MINUTES] = minutes.coerceIn(0, 23 * 60 + 59)
        }
    }

    suspend fun setQuietEndMinutes(minutes: Int) {
        context.monitorDataStore.edit {
            it[Keys.QUIET_END_MINUTES] = minutes.coerceIn(0, 23 * 60 + 59)
        }
    }

    suspend fun setMorningSummaryEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.MORNING_SUMMARY_ENABLED] = enabled }
    }

    suspend fun appendQuietAlertEvent(event: QuietAlertEvent) {
        context.monitorDataStore.edit { prefs ->
            val current = parseQuietEvents(prefs[Keys.QUIET_PENDING_EVENTS_JSON].orEmpty())
                .takeLast(39)
                .toMutableList()
            current.add(event)
            prefs[Keys.QUIET_PENDING_EVENTS_JSON] = serializeQuietEvents(current)
        }
    }

    suspend fun consumeQuietAlertEvents(): List<QuietAlertEvent> {
        var result: List<QuietAlertEvent> = emptyList()
        context.monitorDataStore.edit { prefs ->
            result = parseQuietEvents(prefs[Keys.QUIET_PENDING_EVENTS_JSON].orEmpty())
            prefs.remove(Keys.QUIET_PENDING_EVENTS_JSON)
        }
        return result
    }

    suspend fun removeQuietAlertEvent(counterKey: String, timestampMs: Long) {
        context.monitorDataStore.edit { prefs ->
            val current = parseQuietEvents(prefs[Keys.QUIET_PENDING_EVENTS_JSON].orEmpty())
            if (current.isEmpty()) return@edit
            val filtered = current.filterNot {
                it.counterKey == counterKey && it.timestampMs == timestampMs
            }
            if (filtered.size != current.size) {
                if (filtered.isEmpty()) {
                    prefs.remove(Keys.QUIET_PENDING_EVENTS_JSON)
                } else {
                    prefs[Keys.QUIET_PENDING_EVENTS_JSON] = serializeQuietEvents(filtered)
                }
            }
        }
    }

    fun readQuietPendingEvents(prefs: Preferences): List<QuietAlertEvent> =
        parseQuietEvents(prefs[Keys.QUIET_PENDING_EVENTS_JSON].orEmpty())

    fun getLastMorningSummaryDateKey(prefs: Preferences): String =
        prefs[Keys.LAST_MORNING_SUMMARY_DATE].orEmpty()

    suspend fun setLastMorningSummaryDateKey(dateKey: String) {
        context.monitorDataStore.edit { it[Keys.LAST_MORNING_SUMMARY_DATE] = dateKey }
    }

    suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.FLOATING_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setFloatingOverlayConfig(config: FloatingOverlayConfig) {
        context.monitorDataStore.edit {
            it[Keys.FLOATING_OVERLAY_CONFIG_JSON] = serializeFloatingOverlayConfig(config)
        }
    }

    private fun readFloatingOverlayConfig(prefs: Preferences): FloatingOverlayConfig =
        SettingsJsonCodec.decodeFloatingOverlayConfig(prefs[Keys.FLOATING_OVERLAY_CONFIG_JSON].orEmpty())

    private fun serializeFloatingOverlayConfig(config: FloatingOverlayConfig): String =
        SettingsJsonCodec.encodeFloatingOverlayConfig(config)

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        context.monitorDataStore.edit { prefs ->
            if (completed && prefs[Keys.NEEDS_ALERT_TONE_SELECTION] == null && prefs[Keys.ALERT_TONE_URI].isNullOrBlank()) {
                prefs[Keys.NEEDS_ALERT_TONE_SELECTION] = true
            }
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    suspend fun setNeedsAlertToneSelection(needed: Boolean) {
        context.monitorDataStore.edit { prefs ->
            prefs[Keys.NEEDS_ALERT_TONE_SELECTION] = needed
        }
    }

    fun readCounterConfigs(prefs: Preferences): Map<String, CounterConfig> =
        SettingsJsonCodec.decodeCounterConfigs(prefs[Keys.COUNTER_CONFIGS_JSON].orEmpty())

    suspend fun setCounterConfig(counterKey: String, config: CounterConfig) {
        context.monitorDataStore.edit { prefs ->
            val map = readCounterConfigs(prefs).toMutableMap()
            if (config.isDefault) {
                map.remove(counterKey)
            } else {
                map[counterKey] = config
            }
            prefs[Keys.COUNTER_CONFIGS_JSON] = serializeCounterConfigs(map)
        }
    }

    private fun serializeCounterConfigs(configs: Map<String, CounterConfig>): String =
        SettingsJsonCodec.encodeCounterConfigs(configs)

    suspend fun applyRestoredSettings(
        payload: LocalBackupPayload,
        restoreSettings: Boolean = true,
        restoreStats: Boolean = true,
        mergeMode: Boolean = false,
        overrideAlertToneUri: String? = null,
        overrideAlertToneTitle: String? = null,
    ) {
        context.monitorDataStore.edit { prefs ->
            applyRestoredSettingsToPreferences(
                prefs = prefs,
                payload = payload,
                restoreSettings = restoreSettings,
                restoreStats = restoreStats,
                mergeMode = mergeMode,
                overrideAlertToneUri = overrideAlertToneUri,
                overrideAlertToneTitle = overrideAlertToneTitle,
                isSupportedCounterKey = ::isSupportedCounterKey,
                coerceCounterKey = ::coerceCounterKey,
                monitoringEnabledKey = ::monitoringEnabledKey,
                readCounterConfigs = ::readCounterConfigs,
            )
        }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setAlertTone(uri: String, title: String) {
        context.monitorDataStore.edit { prefs ->
            prefs[Keys.ALERT_TONE_URI] = uri.trim()
            prefs[Keys.ALERT_TONE_TITLE] = title.trim().ifEmpty { "النغمة الافتراضية" }
            prefs[Keys.NEEDS_ALERT_TONE_SELECTION] = false
        }
    }

    suspend fun setCounterAlertTone(counterKey: String, uri: String, title: String) {
        if (!isSupportedCounterKey(counterKey)) return
        val cleanUri = uri.trim()
        val cleanTitle = if (cleanUri.isBlank()) {
            "النغمة الافتراضية"
        } else {
            title.trim().ifEmpty { "نغمة مخصصة" }
        }
        context.monitorDataStore.edit { prefs ->
            val updated = readCounterConfigs(prefs).toMutableMap()
            val current = updated[counterKey] ?: CounterConfig()
            updated[counterKey] = current.copy(
                alertToneUri = cleanUri,
                alertToneTitle = cleanTitle,
            )
            prefs[Keys.COUNTER_CONFIGS_JSON] = serializeCounterConfigs(updated)
            prefs[Keys.NEEDS_ALERT_TONE_SELECTION] = false
        }
    }

    suspend fun setMonitorPreset(preset: MonitorPreset) {
        context.monitorDataStore.edit { prefs ->
            migrateLegacyMonitoringIfNeeded(prefs)
            prefs[Keys.MONITOR_PRESET] = preset.name
            prefs[Keys.ACTIVE_COUNTER_KEY] = preset.name
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.monitorDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun setThemePalette(palette: AppThemePalette) {
        context.monitorDataStore.edit { it[Keys.THEME_PALETTE] = AppThemePalette.CARBON_DARK.name }
    }

    suspend fun setAutoVipSnapshotOnDropEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.AUTO_VIP_SNAPSHOT_ON_DROP] = enabled }
    }

    suspend fun setShowPersistentNotification(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.SHOW_PERSISTENT_NOTIFICATION] = enabled }
    }

    suspend fun setCounterMonitoringEnabled(counterKey: String, enabled: Boolean) {
        context.monitorDataStore.edit { prefs ->
            migrateLegacyMonitoringIfNeeded(prefs)
            prefs[monitoringEnabledKey(counterKey)] = enabled
        }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { prefs ->
            val activeKey = resolvedActiveCounterKey(prefs)
            prefs.remove(Keys.MONITORING_ENABLED)
            prefs[monitoringEnabledKey(activeKey)] = enabled
        }
    }

    suspend fun recordLastAlertTimestampMs(counterKey: String, timestampMs: Long) {
        context.monitorDataStore.edit { prefs ->
            SettingsStatsHelper.recordLastAlertTimestampMs(prefs, counterKey, timestampMs)
        }
    }

    suspend fun recordCheckSuccess(
        counterKey: String,
        newCount: Long,
        previousCount: Long?,
        delta: Long,
        direction: ChangeDirection,
        rawText: String,
        source: String,
        timestampMs: Long,
        minAlertDelta: Long = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
        previousReadingWasZero: Boolean = false,
    ) {
        if (newCount < MonitorTarget.MIN_VALID_COUNT) return
        context.monitorDataStore.edit { prefs ->
            SettingsStatsHelper.recordCheckSuccess(
                prefs = prefs,
                counterKey = counterKey,
                newCount = newCount,
                previousCount = previousCount,
                delta = delta,
                direction = direction,
                rawText = rawText,
                source = source,
                timestampMs = timestampMs,
                minAlertDelta = minAlertDelta,
                previousReadingWasZero = previousReadingWasZero,
            )
        }
    }

    suspend fun recordCheckFailure(
        counterKey: String,
        errorMessage: String,
        timestampMs: Long,
    ) {
        context.monitorDataStore.edit { prefs ->
            SettingsStatsHelper.recordCheckFailure(prefs, counterKey, errorMessage, timestampMs)
        }
    }

    suspend fun resetStats(preset: MonitorPreset) = resetStats(preset.name)

    suspend fun resetStats(counterKey: String) {
        context.monitorDataStore.edit { prefs ->
            clearCounterStats(prefs, counterKey)
        }
    }

    suspend fun replaceCounterStats(counterKey: String, stats: CounterStats) {
        context.monitorDataStore.edit { prefs ->
            clearCounterStats(prefs, counterKey)
            writeCounterStats(prefs, counterKey, stats)
        }
    }

    private fun writeCounterStats(
        prefs: MutablePreferences,
        counterKey: String,
        stats: CounterStats,
    ) = SettingsStatsHelper.writeCounterStats(prefs, counterKey, stats)

    private fun clearCounterStats(prefs: MutablePreferences, counterKey: String) =
        SettingsStatsHelper.clearCounterStats(prefs, counterKey)

    private fun serializeQuietEvents(events: List<QuietAlertEvent>): String =
        SettingsJsonCodec.encodeQuietEvents(events)

    private fun parseQuietEvents(jsonStr: String): List<QuietAlertEvent> =
        SettingsJsonCodec.decodeQuietEvents(jsonStr)
}
