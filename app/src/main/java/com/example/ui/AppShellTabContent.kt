package com.example.ui

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import com.example.model.CounterConfig
import com.example.model.MonitorTarget
import com.example.ui.navigation.AppTab
import com.example.ui.navigation.VipNumbersLaunch
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveWebViewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.vip.VipNumbersOverlay
import com.example.util.SystemSettingsHelper
import com.example.vip.VipNumbersViewModel

@Composable
internal fun AppShellTabContent(
    tab: AppTab,
    context: Context,
    state: MonitorUiState,
    viewModel: MonitorViewModel,
    vipViewModel: VipNumbersViewModel,
    vipTabLaunch: VipNumbersLaunch,
    backupState: AppShellBackupState,
    hasNotificationPermission: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    isBackgroundDataUnrestricted: Boolean,
    isBackgroundDataRestricted: Boolean,
    isBackgroundRestricted: Boolean,
    isUnusedAppRestrictionsDisabled: Boolean,
    isUnusedAppRestrictionsSupported: Boolean,
    hasOverlayPermission: Boolean,
    pendingReserveNumber: String?,
    pendingReserveNonce: Long,
    isReserveSessionActive: Boolean,
    scrollToUsersToken: Long,
    onRequestNotificationPermission: () -> Unit,
    onRequestDisableUnusedAppRestrictions: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onPickAlertTone: () -> Unit,
    onReserveHandled: () -> Unit,
    onExitReserveFlow: () -> Unit,
    onOpenUsersSettings: () -> Unit,
    onCloseVip: () -> Unit,
    onAutoStartVipConsumed: () -> Unit = {},
    onReserveNumber: (String, String) -> Unit,
) {
    when (tab) {
        AppTab.DASHBOARD -> DashboardScreen(
            state = state,
            hasNotificationPermission = hasNotificationPermission,
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
            isBackgroundDataUnrestricted = !isBackgroundDataRestricted,
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) onRequestNotificationPermission()
            },
            onRequestIgnoreBatteryOptimizations = { SystemSettingsHelper.requestBatteryOptimizationExemption(context) },
            onRequestUnrestrictedData = { SystemSettingsHelper.openUnrestrictedDataSettings(context) },
            isBackgroundRestricted = isBackgroundRestricted,
            onRequestBackgroundActivity = { SystemSettingsHelper.openAppDetailsSettings(context) },
            isUnusedAppRestrictionsDisabled = isUnusedAppRestrictionsDisabled,
            isUnusedAppRestrictionsSupported = isUnusedAppRestrictionsSupported,
            onRequestDisableUnusedAppRestrictions = onRequestDisableUnusedAppRestrictions,
            hasOverlayPermission = hasOverlayPermission,
            onRequestOverlayPermission = onRequestOverlayPermission,
            isBackupFolderLinked = backupState.isBackupFolderLinked,
            onRequestBackupFolderAccess = { backupState.openBackupFolderSetup(false) },
            onPickAlertTone = onPickAlertTone,
            onStartMonitoring = { viewModel.startMonitoring() },
            onStopMonitoring = { viewModel.stopMonitoring() },
            onCheckNow = viewModel::checkNow,
            onSelectCounter = viewModel::selectCounter,
            onDeleteUnchangedSnapshots = viewModel::deleteUnchangedSnapshots,
            onDeleteErrorSnapshots = viewModel::deleteErrorSnapshots,
            onDeleteSmallIncreases = viewModel::deleteSmallIncreases,
            onDeleteAllCleanupSnapshots = viewModel::deleteAllCleanupSnapshots,
            onDeleteSnapshot = viewModel::deleteSnapshot,
            onSelectInterval = { counterKey, seconds ->
                val existingCfg = state.counters.firstOrNull { it.key == counterKey }?.config ?: CounterConfig()
                viewModel.updateCounterConfig(
                    counterKey = counterKey,
                    config = existingCfg.copy(
                        intervalSecondsOverride = seconds,
                        alertCooldownSeconds = 0,
                        accentColorArgb = null,
                        autoSmartMonitoringEnabled = false,
                    ),
                )
            },
            onSelectAutoSmart = { counterKey ->
                if (counterKey == MonitorTarget.KEY_RED) {
                    val existingCfg = state.counters.firstOrNull { it.key == counterKey }?.config ?: CounterConfig()
                    viewModel.updateCounterConfig(
                        counterKey = counterKey,
                        config = existingCfg.copy(
                            autoSmartMonitoringEnabled = true,
                        ),
                    )
                }
            },
        )

        AppTab.LIVE_PAGE -> LiveWebViewScreen(
            monitorPreset = state.prefs.monitorPreset,
            targetUrl = state.prefs.effectiveTargetUrl,
            counterSelector = state.prefs.effectiveCssSelector,
            onLiveReadingDetected = viewModel::onLivePageReading,
            pendingReserveNumber = pendingReserveNumber,
            reserveRequestNonce = pendingReserveNonce,
            onReserveHandled = onReserveHandled,
            isReserveFlowActive = isReserveSessionActive,
            onExitReserveFlow = onExitReserveFlow,
            onOpenUsersSettings = onOpenUsersSettings,
        )

        AppTab.VIP -> {
            val redTargetCount = state.counters.firstOrNull { it.key == MonitorTarget.KEY_RED }?.stats?.lastKnownCount?.takeIf { it > 0L }
            val flexTargetCount = state.counters.firstOrNull { it.key == MonitorTarget.KEY_FLEX }?.stats?.lastKnownCount?.takeIf { it > 0L }
            val preferredUrl = if (state.prefs.activeCounterKey == MonitorTarget.KEY_FLEX) MonitorTarget.FLEX_URL else MonitorTarget.RED_URL
            val preferredTitle = if (preferredUrl == MonitorTarget.FLEX_URL) "فودافون فليكس" else "فودافون ريد"
            val matchingLaunch = vipTabLaunch.takeIf { it.url == preferredUrl }
            val preferredTarget = if (preferredUrl == MonitorTarget.FLEX_URL) {
                flexTargetCount ?: matchingLaunch?.targetCount
            } else {
                redTargetCount ?: matchingLaunch?.targetCount
            }
            VipNumbersOverlay(
                initialUrl = preferredUrl,
                counterTitle = preferredTitle,
                autoStartOnOpen = matchingLaunch?.autoStartOnOpen == true,
                launchNonce = matchingLaunch?.launchNonce ?: 0L,
                expectedTargetCount = preferredTarget,
                redTargetCount = redTargetCount,
                flexTargetCount = flexTargetCount,
                isEmbeddedTab = false,
                onClose = onCloseVip,
                onAutoStartConsumed = onAutoStartVipConsumed,
                onReserveNumber = onReserveNumber,
                vipViewModel = vipViewModel,
            )
        }

        AppTab.HISTORY -> HistoryScreen(
            allSnapshots = state.allHistory,
            counters = state.counters,
            activeCounterKey = state.prefs.activeCounterKey,
            activeUnchangedCount = state.unchangedCount,
            activeErrorCount = state.errorCount,
            activeSmallIncreasesCount = state.smallIncreasesCount,
            onClearHistory = viewModel::clearHistoryByCounterKey,
            onDeleteSnapshot = viewModel::deleteSnapshot,
            onDeleteUnchangedSnapshots = viewModel::deleteUnchangedSnapshots,
            onDeleteErrorSnapshots = viewModel::deleteErrorSnapshots,
            onDeleteSmallIncreases = viewModel::deleteSmallIncreases,
            onDeleteAllCleanupSnapshots = viewModel::deleteAllCleanupSnapshots,
        )

        AppTab.SETTINGS -> SettingsScreen(
            prefs = state.prefs,
            counters = state.counters,
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
            isBackgroundDataUnrestricted = isBackgroundDataUnrestricted,
            hasOverlayPermission = hasOverlayPermission,
            formatInterval = viewModel::formatIntervalArabic,
            onFlashDropAlertChange = viewModel::setFlashDropAlertEnabled,
            onAutoVipSnapshotChange = viewModel::setAutoVipSnapshotOnDropEnabled,
            onPersistentNotificationChange = viewModel::setShowPersistentNotification,
            onQuietHoursEnabledChange = viewModel::setQuietHoursEnabled,
            onQuietStartMinutesChange = viewModel::setQuietStartMinutes,
            onQuietEndMinutesChange = viewModel::setQuietEndMinutes,
            onMorningSummaryEnabledChange = viewModel::setMorningSummaryEnabled,
            onTestMorningSummary = viewModel::testMorningSummaryNotification,
            onVibrationChange = viewModel::setVibrationEnabled,
            onSelectAlertTone = viewModel::setAlertTone,
            onSelectCounterAlertTone = viewModel::setCounterAlertTone,
            onThemeModeChange = viewModel::setThemeMode,
            onRequestIgnoreBatteryOptimizations = { SystemSettingsHelper.requestBatteryOptimizationExemption(context) },
            onRequestUnrestrictedData = { SystemSettingsHelper.openUnrestrictedDataSettings(context) },
            onOpenAppSettings = { SystemSettingsHelper.openAppDetailsSettings(context) },
            isUnusedAppRestrictionsDisabled = isUnusedAppRestrictionsDisabled,
            isUnusedAppRestrictionsSupported = isUnusedAppRestrictionsSupported,
            onRequestDisableUnusedAppRestrictions = onRequestDisableUnusedAppRestrictions,
            onFloatingOverlayChange = viewModel::setFloatingOverlayEnabled,
            onFloatingOverlayConfigChange = viewModel::updateFloatingOverlayConfig,
            onRequestOverlayPermission = onRequestOverlayPermission,
            onTestAlert = { viewModel.triggerTestAlert(state.prefs.activeCounterKey) },
            onSelectCounter = viewModel::selectCounter,
            onUpdateCounterConfig = viewModel::updateCounterConfig,
            onReplayOnboarding = viewModel::replayOnboarding,
            onExportLocalBackup = backupState.triggerExportBackup,
            onImportLocalBackup = backupState.launchImportBackup,
            onImportAllBackupsInFolder = backupState.triggerImportAllBackupsFromFolder,
            backupFolderPath = backupState.formatBackupFolderPath(),
            backupFolderStatusText = backupState.backupFolderStatusText,
            isBackupFolderLinked = backupState.isBackupFolderLinked,
            onChangeBackupFolder = { backupState.openBackupFolderSetup(true) },
            totalSnapshotsCount = state.allHistory.size,
            onToggleCounterMonitoring = viewModel::setCounterMonitoringEnabled,
            scrollToUsersToken = scrollToUsersToken,
        )
    }
}
