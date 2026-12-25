package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.MonitorChainAnalytics
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.isZeroBaselineAnchor
import com.example.model.ChangeDirection
import com.example.model.CounterAccentPalette
import com.example.model.MonitorTarget
import com.example.ui.MonitorUiState
import com.example.ui.components.ChartDividerMode
import com.example.ui.components.ChartTimeWindow
import com.example.ui.components.CustomChartFilter
import com.example.ui.components.CustomChartFilterUnit
import com.example.ui.components.DropHeatmapCard
import com.example.ui.components.SnapshotCleanupButtonsRow
import com.example.ui.components.TelemetrySparklineCard
import com.example.ui.screens.dashboard.AlertTonePromptButton
import com.example.ui.screens.dashboard.CadenceAndStopwatchStrip
import com.example.ui.screens.dashboard.CounterSwitcherBar
import com.example.ui.screens.dashboard.HeroCounterCard
import com.example.ui.screens.dashboard.TelemetryStatsGrid
import com.example.ui.screens.dashboard.UnifiedPermissionsStrip
import com.example.util.IntervalDurationHelper
import com.example.util.QuietHoursHelper
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    state: MonitorUiState,
    hasNotificationPermission: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    isBackgroundDataUnrestricted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onRequestUnrestrictedData: () -> Unit,
    isBackgroundRestricted: Boolean = false,
    onRequestBackgroundActivity: () -> Unit = {},
    isUnusedAppRestrictionsDisabled: Boolean = true,
    isUnusedAppRestrictionsSupported: Boolean = false,
    onRequestDisableUnusedAppRestrictions: () -> Unit = {},
    hasOverlayPermission: Boolean = true,
    onRequestOverlayPermission: () -> Unit = {},
    isBackupFolderLinked: Boolean = true,
    onRequestBackupFolderAccess: () -> Unit = {},
    onPickAlertTone: () -> Unit = {},
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit,
    onCheckNow: () -> Unit,
    onSelectCounter: (String) -> Unit,
    onDeleteUnchangedSnapshots: (counterKey: String, label: String) -> Unit,
    onDeleteErrorSnapshots: (counterKey: String, label: String) -> Unit,
    onDeleteSmallIncreases: (counterKey: String, label: String) -> Unit,
    onDeleteAllCleanupSnapshots: ((counterKey: String, label: String) -> Unit)? = null,
    onDeleteSnapshot: ((snapshotId: Long) -> Unit)? = null,
    onSelectInterval: ((counterKey: String, intervalSeconds: Int) -> Unit)? = null,
    onSelectAutoSmart: ((counterKey: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val prefs = state.prefs
    val runtime = state.runtime
    val activeProfile = remember(state.counters, prefs.activeCounterKey) {
        state.counters.firstOrNull { it.key == prefs.activeCounterKey }
    }
    val isActive = activeProfile?.isMonitoringEnabled ?: prefs.isMonitoringEnabled
    val isActiveCheckingNow = runtime.isCounterChecking(prefs.activeCounterKey) ||
        (runtime.checkingCounterKeys.isEmpty() && runtime.isCheckingNow)
    val activeNextCheckTimestampMs = runtime.nextCheckFor(prefs.activeCounterKey)
        ?: if (isActive) runtime.nextCheckTimestampMs else null

    val effectiveLastSuddenIncreaseTimestampMs =
        prefs.lastSuddenIncreaseTimestampMs ?: state.firstValidTimestampMs
    val needSecondTicker = isActive ||
        prefs.lastChangedTimestampMs != null ||
        effectiveLastSuddenIncreaseTimestampMs != null ||
        state.lastCompletedCheckTimestampMs != null
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(
        needSecondTicker,
        activeNextCheckTimestampMs,
        prefs.lastChangedTimestampMs,
        effectiveLastSuddenIncreaseTimestampMs,
        state.lastCompletedCheckTimestampMs,
    ) {
        while (needSecondTicker) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val remainingSeconds = activeNextCheckTimestampMs?.let {
        ((it - nowMs) / 1000L).coerceAtLeast(0L)
    }

    val activeAccentColor = remember(activeProfile?.effectiveAccentColorArgb) {
        Color(activeProfile?.effectiveAccentColorArgb ?: CounterAccentPalette.CRIMSON_ARGB)
    }
    val minAlertDelta = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong()
    var selectedChartWindowName by rememberSaveable { mutableStateOf(ChartTimeWindow.SINCE_LAST_SURGE.name) }
    val selectedChartWindow = remember(selectedChartWindowName) {
        runCatching { ChartTimeWindow.valueOf(selectedChartWindowName) }
            .getOrDefault(ChartTimeWindow.SINCE_LAST_SURGE)
    }
    var customFilterUnitName by rememberSaveable { mutableStateOf(CustomChartFilterUnit.LARGE_INCREASES.name) }
    var customFilterValue by rememberSaveable { mutableIntStateOf(1) }
    val customChartFilter = remember(customFilterUnitName, customFilterValue) {
        val unit = runCatching { CustomChartFilterUnit.valueOf(customFilterUnitName) }
            .getOrDefault(CustomChartFilterUnit.LARGE_INCREASES)
        CustomChartFilter(unit = unit, value = customFilterValue).clamped()
    }
    var hideChartDots by rememberSaveable { mutableStateOf(true) }
    var chartDividerModeName by rememberSaveable { mutableStateOf(ChartDividerMode.DAYS.name) }
    val chartDividerMode = remember(chartDividerModeName) {
        runCatching { ChartDividerMode.valueOf(chartDividerModeName) }.getOrDefault(ChartDividerMode.DAYS)
    }

    val excludedSurgeTimestampsMs = remember(state.history) {
        MonitorChainAnalytics.findPostZeroReadingTimestamps(state.history)
    }
    val activeHeatmapSnapshots = remember(state.history, state.chartPoints, state.firstValidTimestampMs) {
        val firstChartValidId = state.chartPoints
            .asSequence()
            .filter { !it.isZeroBaselineAnchor() && (it.currentCount ?: 0L) >= MonitorTarget.MIN_VALID_COUNT }
            .minWithOrNull(compareBy<MonitorSnapshotEntity> { it.timestampMs }.thenBy { it.id })
            ?.id
        (state.history + state.chartPoints)
            .distinctBy { it.id }
            .filter { snap ->
                !snap.isZeroBaselineAnchor() &&
                    !(snap.id == firstChartValidId &&
                        snap.direction == ChangeDirection.INCREASED &&
                        snap.timestampMs == state.firstValidTimestampMs)
            }
    }
    val isRedActive = prefs.activeCounterKey == MonitorTarget.KEY_RED
    val peakSurgeHours = remember(isRedActive, activeHeatmapSnapshots) {
        if (isRedActive) {
            com.example.util.RedAutoMonitorScheduler.summarizeSurges(activeHeatmapSnapshots).surgeHours
        } else {
            BooleanArray(0)
        }
    }
    val isRedAutoSmart = isRedActive &&
        activeProfile?.config?.autoSmartMonitoringEnabled == true
    val redAutoSchedule = remember(isRedAutoSmart, activeHeatmapSnapshots, nowMs / 30_000L, effectiveLastSuddenIncreaseTimestampMs) {
        if (!isRedAutoSmart) null
        else com.example.util.RedAutoMonitorScheduler.resolveSchedule(
            nowMs = nowMs,
            snapshots = activeHeatmapSnapshots,
            fallbackLastSurgeMs = effectiveLastSuddenIncreaseTimestampMs,
        )
    }
    val activeIntervalSeconds = redAutoSchedule?.intervalSeconds
        ?: activeProfile?.effectiveIntervalSeconds(prefs.intervalSeconds)
        ?: prefs.intervalSeconds
    val monitoringIntervalLabel = remember(activeIntervalSeconds, redAutoSchedule) {
        if (redAutoSchedule != null) {
            IntervalDurationHelper.formatCompactCheckArabic(activeIntervalSeconds)
        } else {
            IntervalDurationHelper.formatEveryArabic(activeIntervalSeconds)
        }
    }

    val activeKey = activeProfile?.key ?: prefs.activeCounterKey
    val activeTitle = activeProfile?.title ?: prefs.activeCounterName
    val availableIntervals = remember(prefs.activeCounterKey) {
        MonitorTarget.availableIntervalsFor(prefs.activeCounterKey)
    }
    val inQuietNow = remember(prefs.quietHoursEnabled, prefs.quietStartMinutes, prefs.quietEndMinutes, nowMs / 60_000L) {
        prefs.quietHoursEnabled && QuietHoursHelper.isWithinQuietHours(
            nowMs = nowMs,
            startMinutes = prefs.quietStartMinutes,
            endMinutes = prefs.quietEndMinutes,
        )
    }
    val morningTimeLabel = remember(prefs.quietHoursEnabled, prefs.morningSummaryEnabled, prefs.quietEndMinutes) {
        if (prefs.quietHoursEnabled && prefs.morningSummaryEnabled) {
            QuietHoursHelper.formatMinutes12h(prefs.quietEndMinutes)
        } else {
            null
        }
    }
    val onSelectIntervalForActive: ((Int) -> Unit)? = remember(onSelectInterval, prefs.activeCounterKey) {
        onSelectInterval?.let { callback ->
            { sec: Int -> callback(prefs.activeCounterKey, sec) }
        }
    }
    val onSelectAutoSmartForActive: (() -> Unit)? = remember(onSelectAutoSmart, prefs.activeCounterKey, isRedActive) {
        if (isRedActive && onSelectAutoSmart != null) {
            { onSelectAutoSmart(prefs.activeCounterKey) }
        } else {
            null
        }
    }
    val onSelectChartWindow = remember { { window: ChartTimeWindow -> selectedChartWindowName = window.name } }
    val onUpdateCustomChartFilter = remember {
        { updated: CustomChartFilter ->
            val clamped = updated.clamped()
            customFilterUnitName = clamped.unit.name
            customFilterValue = clamped.value
        }
    }
    val onToggleHideChartDots = remember { { hide: Boolean -> hideChartDots = hide } }
    val onChangeDividerMode = remember { { mode: ChartDividerMode -> chartDividerModeName = mode.name } }
    val needsUnifiedPermissions = !isIgnoringBatteryOptimizations ||
        isBackgroundRestricted ||
        !isBackgroundDataUnrestricted ||
        (isUnusedAppRestrictionsSupported && !isUnusedAppRestrictionsDisabled) ||
        !hasNotificationPermission ||
        !hasOverlayPermission

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (needsUnifiedPermissions) {
            item(key = "dashboard_unified_permissions", contentType = "permissions_strip") {
                UnifiedPermissionsStrip(
                    isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                    isBackgroundRestricted = isBackgroundRestricted,
                    isBackgroundDataUnrestricted = isBackgroundDataUnrestricted,
                    isUnusedAppRestrictionsDisabled = isUnusedAppRestrictionsDisabled,
                    isUnusedAppRestrictionsSupported = isUnusedAppRestrictionsSupported,
                    hasNotificationPermission = hasNotificationPermission,
                    hasOverlayPermission = hasOverlayPermission,
                    onRequestIgnoreBatteryOptimizations = onRequestIgnoreBatteryOptimizations,
                    onRequestBackgroundActivity = onRequestBackgroundActivity,
                    onRequestUnrestrictedData = onRequestUnrestrictedData,
                    onRequestDisableUnusedAppRestrictions = onRequestDisableUnusedAppRestrictions,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                )
            }
        }

        if (prefs.needsAlertToneSelection) {
            item(key = "dashboard_alert_tone_prompt", contentType = "prompt_button") {
                AlertTonePromptButton(
                    onPickAlertTone = onPickAlertTone,
                )
            }
        }

        if (state.counters.isNotEmpty()) {
            item(key = "dashboard_counter_switcher", contentType = "counter_switcher") {
                CounterSwitcherBar(
                    counters = state.counters,
                    activeCounterKey = prefs.activeCounterKey,
                    onSelectCounter = onSelectCounter,
                )
            }
        }

        item(key = "dashboard_hero_counter", contentType = "hero_card") {
            HeroCounterCard(
                accentColor = activeAccentColor,
                totalCount = prefs.lastKnownCount,
                lastDelta = prefs.lastDelta,
                lastDirection = prefs.lastDirection,
                lastError = prefs.lastErrorMessage,
                isMonitoringActive = isActive,
                monitoringIntervalLabel = monitoringIntervalLabel,
                isCheckingNow = isActiveCheckingNow,
                isPausedNoInternet = runtime.isPausedNoInternet,
                remainingSeconds = remainingSeconds,
                isQuietMutedNow = inQuietNow,
                morningTimeLabel = morningTimeLabel,
                onStartMonitoring = onStartMonitoring,
                onStopMonitoring = onStopMonitoring,
                onCheckNow = onCheckNow,
                availableIntervals = availableIntervals,
                selectedIntervalSeconds = activeIntervalSeconds,
                onSelectInterval = onSelectIntervalForActive,
                onSelectAutoSmart = onSelectAutoSmartForActive,
                isAutoSmartMode = redAutoSchedule != null,
                isAutoSmartPeak = redAutoSchedule?.isPeak == true,
            )
        }

        item(key = "dashboard_stats_grid_group", contentType = "stats_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CadenceAndStopwatchStrip(
                    lastChangedTimestampMs = prefs.lastChangedTimestampMs,
                    lastCheckTimestampMs = state.lastCompletedCheckTimestampMs,
                    nowMs = nowMs,
                )
                TelemetryStatsGrid(
                    lastSuddenIncreaseTimestampMs = effectiveLastSuddenIncreaseTimestampMs,
                    lastSuddenIncreaseDelta = state.lastSuddenIncreaseDelta,
                    decreasedSinceLastSuddenIncrease = state.decreasedSinceLastSuddenIncrease,
                    nowMs = nowMs,
                )
            }
        }

        item(key = "dashboard_telemetry_sparkline", contentType = "chart_card") {
            TelemetrySparklineCard(
                points = state.chartPoints,
                lastKnownCount = prefs.lastKnownCount,
                lastCheckTimestampMs = prefs.lastCheckTimestampMs,
                accentColor = activeAccentColor,
                minAlertDelta = minAlertDelta,
                selectedWindow = selectedChartWindow,
                onSelectWindow = onSelectChartWindow,
                customFilter = customChartFilter,
                onUpdateCustomFilter = onUpdateCustomChartFilter,
                hideDots = hideChartDots,
                onToggleHideDots = onToggleHideChartDots,
                dividerMode = chartDividerMode,
                onChangeDividerMode = onChangeDividerMode,
                peakSurgeHours = peakSurgeHours,
                onDeleteSnapshot = onDeleteSnapshot,
                deletedPoints = state.deletedChartPoints,
                excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
                bottomContent = {
                    SnapshotCleanupButtonsRow(
                        counterKey = activeKey,
                        counterLabel = activeTitle,
                        unchangedCount = state.unchangedCount,
                        errorCount = state.errorCount,
                        smallIncreasesCount = state.smallIncreasesCount,
                        onDeleteUnchanged = onDeleteUnchangedSnapshots,
                        onDeleteErrors = onDeleteErrorSnapshots,
                        onDeleteSmallIncreases = onDeleteSmallIncreases,
                        onDeleteAllCleanup = onDeleteAllCleanupSnapshots,
                    )
                },
            )
        }

        item(key = "dashboard_golden_hours_heatmap", contentType = "heatmap_card") {
            DropHeatmapCard(snapshots = activeHeatmapSnapshots)
        }
    }
}
