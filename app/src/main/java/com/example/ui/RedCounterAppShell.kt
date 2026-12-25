package com.example.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.CounterAccentPalette
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.service.FloatingCounterOverlayService
import com.example.ui.components.BatchBackupImportDialog
import com.example.ui.components.FullscreenChartHostController
import com.example.ui.components.FullscreenChartOverlaySlot
import com.example.ui.components.LocalFullscreenChartHost
import com.example.ui.components.OnboardingDialog
import com.example.ui.components.SelectiveBackupImportDialog
import com.example.ui.navigation.AppTab
import com.example.ui.navigation.VipNumbersLaunch
import com.example.util.PermissionReturnWatcher
import com.example.util.StartupPermissionFlow
import com.example.util.StartupPermissionStep
import com.example.util.SystemSettingsHelper
import com.example.util.copyPlainTextToClipboard
import com.example.vip.VipNumbersViewModel
import com.example.vip.isFlexVipSource
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun RedCounterMonitorRoot(
    viewModel: MonitorViewModel = viewModel(),
    pendingVipLaunch: MutableStateFlow<VipNumbersLaunch?>? = null,
    onClearPendingVipLaunch: () -> Unit = {},
    pendingRequestedTab: MutableStateFlow<AppTab?>? = null,
    onClearPendingRequestedTab: () -> Unit = {},
    pendingSelectedCounterKey: MutableStateFlow<String?>? = null,
    onClearPendingSelectedCounterKey: () -> Unit = {},
    pendingExportBackup: MutableStateFlow<Boolean>? = null,
    onClearPendingExportBackup: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val vipViewModel: VipNumbersViewModel = viewModel()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var tabBeforeVip by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var pendingOverlayEnableAfterGrant by remember { mutableStateOf(false) }
    var pendingReserveNumber by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingReserveNonce by rememberSaveable { mutableLongStateOf(0L) }
    var isReserveSessionActive by rememberSaveable { mutableStateOf(false) }
    var scrollToUsersToken by remember { mutableLongStateOf(0L) }
    var vipTabLaunch by remember {
        mutableStateOf(
            VipNumbersLaunch(
                url = MonitorTarget.RED_URL,
                title = "فودافون ريد",
                preset = MonitorPreset.VODAFONE_RED,
                autoStartOnOpen = false,
                launchNonce = 0L,
            )
        )
    }

    val activeCounter = state.counters.firstOrNull { it.key == state.prefs.activeCounterKey }
    val activeAccent = Color(activeCounter?.effectiveAccentColorArgb ?: CounterAccentPalette.CRIMSON_ARGB)

    fun handleReserveNumber(number: String, sourceUrl: String) {
        val cleanNumber = number.filter { it.isDigit() }
        if (cleanNumber.isBlank()) return
        context.copyPlainTextToClipboard(cleanNumber)
        val targetCounterKey = if (isFlexVipSource(sourceUrl)) MonitorTarget.KEY_FLEX else MonitorTarget.KEY_RED
        if (state.prefs.activeCounterKey != targetCounterKey) viewModel.selectCounter(targetCounterKey)
        pendingReserveNumber = cleanNumber
        pendingReserveNonce += 1L
        isReserveSessionActive = true
        currentTab = AppTab.LIVE_PAGE
    }

    if (pendingVipLaunch != null) {
        val incomingVip by pendingVipLaunch.collectAsStateWithLifecycle()
        LaunchedEffect(incomingVip) {
            incomingVip?.let { req ->
                val targetKey = if (req.url == MonitorTarget.FLEX_URL) MonitorTarget.KEY_FLEX else MonitorTarget.KEY_RED
                if (state.prefs.activeCounterKey != targetKey) viewModel.selectCounter(targetKey)
                vipTabLaunch = if (req.autoStartOnOpen && !state.prefs.autoVipSnapshotOnDropEnabled) {
                    req.copy(autoStartOnOpen = false)
                } else {
                    req
                }
                if (currentTab != AppTab.VIP) tabBeforeVip = currentTab
                currentTab = AppTab.VIP
                onClearPendingVipLaunch()
            }
        }
    }

    if (pendingRequestedTab != null) {
        val requestedTab by pendingRequestedTab.collectAsStateWithLifecycle()
        LaunchedEffect(requestedTab) {
            requestedTab?.let { tab ->
                currentTab = tab
                onClearPendingRequestedTab()
            }
        }
    }

    if (pendingSelectedCounterKey != null) {
        val selectedCounterKey by pendingSelectedCounterKey.collectAsStateWithLifecycle()
        LaunchedEffect(selectedCounterKey) {
            selectedCounterKey?.takeIf { it.isNotBlank() }?.let { key ->
                viewModel.selectCounter(key)
                currentTab = AppTab.DASHBOARD
                onClearPendingSelectedCounterKey()
            }
        }
    }

    var hasNotificationPermission by remember { mutableStateOf(SystemSettingsHelper.hasNotificationPermission(context)) }
    var isIgnoringBatteryOptimizations by remember { mutableStateOf(SystemSettingsHelper.isIgnoringBatteryOptimizations(context)) }
    var isBackgroundDataUnrestricted by remember { mutableStateOf(SystemSettingsHelper.isBackgroundDataUnrestricted(context)) }
    var isBackgroundDataRestricted by remember { mutableStateOf(SystemSettingsHelper.isBackgroundDataRestricted(context)) }
    var isBackgroundRestricted by remember { mutableStateOf(SystemSettingsHelper.isBackgroundRestricted(context)) }
    var hasOverlayPermission by remember { mutableStateOf(FloatingCounterOverlayService.canDrawOverlays(context)) }
    var isUnusedAppRestrictionsDisabled by remember { mutableStateOf(true) }
    var isUnusedAppRestrictionsSupported by remember { mutableStateOf(false) }
    var unusedRestrictionsChecked by remember { mutableStateOf(false) }
    var showUnusedAppRestrictionsDialog by remember { mutableStateOf(false) }
    var promptedStartupSteps by rememberSaveable { mutableStateOf(setOf<String>()) }
    var waitingForSystemPromptReturn by rememberSaveable { mutableStateOf(false) }
    var waitingForNotificationPrompt by remember { mutableStateOf(false) }
    var autoPromptResumeTick by remember { mutableLongStateOf(0L) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.checkOnAppOpen()
                Lifecycle.Event.ON_RESUME -> {
                    PermissionReturnWatcher.cancel()
                    isIgnoringBatteryOptimizations = SystemSettingsHelper.isIgnoringBatteryOptimizations(context)
                    isBackgroundDataUnrestricted = SystemSettingsHelper.isBackgroundDataUnrestricted(context)
                    isBackgroundDataRestricted = SystemSettingsHelper.isBackgroundDataRestricted(context)
                    val wasBgRestricted = isBackgroundRestricted
                    val nowBgRestricted = SystemSettingsHelper.isBackgroundRestricted(context)
                    isBackgroundRestricted = nowBgRestricted
                    if (wasBgRestricted && !nowBgRestricted) currentTab = AppTab.DASHBOARD
                    val wasOverlayGranted = hasOverlayPermission
                    val nowOverlayGranted = FloatingCounterOverlayService.canDrawOverlays(context)
                    hasOverlayPermission = nowOverlayGranted
                    if (!wasOverlayGranted && nowOverlayGranted) {
                        viewModel.setFloatingOverlayEnabled(true)
                        currentTab = AppTab.DASHBOARD
                    }
                    hasNotificationPermission = SystemSettingsHelper.hasNotificationPermission(context)
                    val wasUnusedDisabled = isUnusedAppRestrictionsDisabled
                    SystemSettingsHelper.checkUnusedAppRestrictionsDisabled(context) { disabled, supported ->
                        isUnusedAppRestrictionsDisabled = disabled
                        isUnusedAppRestrictionsSupported = supported
                        unusedRestrictionsChecked = true
                        if (!wasUnusedDisabled && disabled) currentTab = AppTab.DASHBOARD
                    }
                    waitingForSystemPromptReturn = false
                    autoPromptResumeTick += 1L
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            PermissionReturnWatcher.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
        waitingForNotificationPrompt = false
    }

    val alertTonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val previousUriString = state.prefs.alertToneUri
            if (previousUriString.isNotBlank() && previousUriString != uri.toString()) {
                runCatching {
                    val prevUri = Uri.parse(previousUriString)
                    if (prevUri.scheme == "content") {
                        context.contentResolver.releasePersistableUriPermission(
                            prevUri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
            }
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val displayName = SystemSettingsHelper.readUriDisplayName(context, uri)
                ?: uri.lastPathSegment
                ?: "ملف صوتي مخصص"
            viewModel.setAlertTone(uri.toString(), displayName)
        }
    }

    val backupState = rememberAppShellBackupCoordinator(
        context = context,
        viewModel = viewModel,
        pendingExportBackup = pendingExportBackup,
        onClearPendingExportBackup = onClearPendingExportBackup,
    )

    fun requestOverlayPermission(): Boolean {
        pendingOverlayEnableAfterGrant = true
        val launched = SystemSettingsHelper.launchOverlayPermissionSettings(context) { intent ->
            if (context !is android.app.Activity) intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
        if (launched) {
            PermissionReturnWatcher.watchOverlayPermission(context) {
                if (pendingOverlayEnableAfterGrant) {
                    viewModel.setFloatingOverlayEnabled(true)
                    pendingOverlayEnableAfterGrant = false
                }
                hasOverlayPermission = true
                currentTab = AppTab.DASHBOARD
            }
        } else {
            pendingOverlayEnableAfterGrant = false
        }
        return launched
    }

    LaunchedEffect(Unit) {
        SystemSettingsHelper.checkUnusedAppRestrictionsDisabled(context) { disabled, supported ->
            isUnusedAppRestrictionsDisabled = disabled
            isUnusedAppRestrictionsSupported = supported
            unusedRestrictionsChecked = true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            waitingForNotificationPrompt = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(
        backupState.initialAutoRestoreCompleted,
        backupState.checkedDirectBackupAccess,
        backupState.freshInstallImportCheckCompleted,
        backupState.showBackupFolderSetupDialog,
        backupState.pendingFolderPickerForImport,
        backupState.pendingImportAllAfterFolderPick,
        backupState.isImportingAllBackups,
        state.prefs.hasCompletedOnboarding,
        state.pendingBackupPreview,
        state.pendingBatchBackupPreview,
        unusedRestrictionsChecked,
        waitingForNotificationPrompt,
        waitingForSystemPromptReturn,
        showUnusedAppRestrictionsDialog,
        isIgnoringBatteryOptimizations,
        hasOverlayPermission,
        isUnusedAppRestrictionsSupported,
        isUnusedAppRestrictionsDisabled,
        autoPromptResumeTick,
        promptedStartupSteps,
    ) {
        if (!backupState.initialAutoRestoreCompleted ||
            !backupState.checkedDirectBackupAccess ||
            !backupState.freshInstallImportCheckCompleted ||
            backupState.showBackupFolderSetupDialog ||
            backupState.pendingFolderPickerForImport ||
            backupState.pendingImportAllAfterFolderPick ||
            backupState.isImportingAllBackups ||
            !state.prefs.hasCompletedOnboarding ||
            state.pendingBackupPreview != null ||
            state.pendingBatchBackupPreview != null ||
            !unusedRestrictionsChecked ||
            waitingForNotificationPrompt ||
            waitingForSystemPromptReturn ||
            showUnusedAppRestrictionsDialog
        ) {
            return@LaunchedEffect
        }
        val alreadyPrompted = promptedStartupSteps.mapNotNull { raw ->
            runCatching { StartupPermissionStep.valueOf(raw) }.getOrNull()
        }.toSet()
        val nextStep = StartupPermissionFlow.nextStep(
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
            hasOverlayPermission = hasOverlayPermission,
            isUnusedAppRestrictionsSupported = isUnusedAppRestrictionsSupported,
            isUnusedAppRestrictionsDisabled = isUnusedAppRestrictionsDisabled,
            alreadyPrompted = alreadyPrompted,
        ) ?: return@LaunchedEffect

        promptedStartupSteps = promptedStartupSteps + nextStep.name
        when (nextStep) {
            StartupPermissionStep.BATTERY -> {
                if (SystemSettingsHelper.requestBatteryOptimizationExemption(context)) {
                    waitingForSystemPromptReturn = true
                }
            }
            StartupPermissionStep.OVERLAY -> {
                if (requestOverlayPermission()) waitingForSystemPromptReturn = true
            }
            StartupPermissionStep.UNUSED_RESTRICTIONS -> showUnusedAppRestrictionsDialog = true
        }
    }

    LaunchedEffect(state.prefs.anyMonitoringEnabled) {
        viewModel.ensureServiceRunningIfEnabled()
    }

    if (StartupPermissionFlow.shouldShowOnboardingDialog(
            initialAutoRestoreCompleted = backupState.initialAutoRestoreCompleted,
            checkedDirectBackupAccess = backupState.checkedDirectBackupAccess,
            freshInstallImportCheckCompleted = backupState.freshInstallImportCheckCompleted,
            showBackupFolderSetupDialog = backupState.showBackupFolderSetupDialog,
            pendingFolderPickerForImport = backupState.pendingFolderPickerForImport,
            pendingImportAllAfterFolderPick = backupState.pendingImportAllAfterFolderPick,
            isImportingAllBackups = backupState.isImportingAllBackups,
            hasPendingBackupPreview = state.pendingBackupPreview != null || state.pendingBatchBackupPreview != null,
            hasCompletedOnboarding = state.prefs.hasCompletedOnboarding,
        )
    ) {
        OnboardingDialog(
            onFinish = viewModel::completeOnboarding,
            onImportBackupClick = backupState.launchImportBackup,
        )
    }

    val isVipStandaloneActive = currentTab == AppTab.VIP
    val hideMainChrome = currentTab == AppTab.LIVE_PAGE || isVipStandaloneActive
    val selectTab: (AppTab) -> Unit = { tab ->
        if (tab == AppTab.VIP) {
            if (currentTab != AppTab.VIP) tabBeforeVip = currentTab
            vipTabLaunch = vipTabLaunch.copy(autoStartOnOpen = false, launchNonce = 0L)
            vipViewModel.cancelPendingAutoStart()
        }
        isReserveSessionActive = false
        currentTab = tab
    }
    val fullscreenChartController = remember { FullscreenChartHostController() }

    BackHandler(enabled = currentTab != AppTab.DASHBOARD && !isVipStandaloneActive) {
        isReserveSessionActive = false
        currentTab = AppTab.DASHBOARD
    }

    CompositionLocalProvider(LocalFullscreenChartHost provides fullscreenChartController) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = if (isVipStandaloneActive) WindowInsets(0.dp) else WindowInsets.safeDrawing,
                topBar = {
                    if (!hideMainChrome) {
                        AppShellTopBar(
                            monitorPreset = state.prefs.monitorPreset,
                            isLive = activeCounter?.isMonitoringEnabled ?: state.prefs.isMonitoringEnabled,
                            isPausedNoInternet = state.runtime.isPausedNoInternet,
                            activeAccent = activeAccent,
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && !hideMainChrome) {
                        AppShellBottomBar(currentTab = currentTab, onSelectTab = selectTab)
                    }
                },
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (useRail && !hideMainChrome) {
                        AppShellNavigationRail(currentTab = currentTab, onSelectTab = selectTab)
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        val contentWidthModifier = if (hideMainChrome) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.fillMaxSize().widthIn(max = 760.dp)
                        }
                        Crossfade(
                            targetState = currentTab,
                            animationSpec = tween(durationMillis = 140),
                            label = "tab_crossfade",
                            modifier = contentWidthModifier,
                        ) { tab ->
                            AppShellTabContent(
                                tab = tab,
                                context = context,
                                state = state,
                                viewModel = viewModel,
                                vipViewModel = vipViewModel,
                                vipTabLaunch = vipTabLaunch,
                                backupState = backupState,
                                hasNotificationPermission = hasNotificationPermission,
                                isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                                isBackgroundDataUnrestricted = isBackgroundDataUnrestricted,
                                isBackgroundDataRestricted = isBackgroundDataRestricted,
                                isBackgroundRestricted = isBackgroundRestricted,
                                isUnusedAppRestrictionsDisabled = isUnusedAppRestrictionsDisabled,
                                isUnusedAppRestrictionsSupported = isUnusedAppRestrictionsSupported,
                                hasOverlayPermission = hasOverlayPermission,
                                pendingReserveNumber = pendingReserveNumber,
                                pendingReserveNonce = pendingReserveNonce,
                                isReserveSessionActive = isReserveSessionActive,
                                scrollToUsersToken = scrollToUsersToken,
                                onRequestNotificationPermission = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                onRequestDisableUnusedAppRestrictions = { showUnusedAppRestrictionsDialog = true },
                                onRequestOverlayPermission = ::requestOverlayPermission,
                                onPickAlertTone = { runCatching { alertTonePickerLauncher.launch(arrayOf("audio/*")) } },
                                onReserveHandled = { pendingReserveNumber = null },
                                onExitReserveFlow = {
                                    isReserveSessionActive = false
                                    currentTab = AppTab.DASHBOARD
                                },
                                onOpenUsersSettings = {
                                    isReserveSessionActive = false
                                    scrollToUsersToken += 1L
                                    currentTab = AppTab.SETTINGS
                                },
                                onCloseVip = {
                                    vipTabLaunch = vipTabLaunch.copy(autoStartOnOpen = false, launchNonce = 0L)
                                    vipViewModel.cancelPendingAutoStart()
                                    currentTab = tabBeforeVip
                                },
                                onAutoStartVipConsumed = {
                                    vipTabLaunch = vipTabLaunch.copy(autoStartOnOpen = false)
                                },
                                onReserveNumber = ::handleReserveNumber,
                            )
                        }
                    }
                }
            }

            state.pendingBackupPreview?.let { preview ->
                SelectiveBackupImportDialog(preview = preview, onConfirm = viewModel::confirmBackupImport, onDismiss = viewModel::dismissBackupImport)
            }
            state.pendingBatchBackupPreview?.let { batchPreview ->
                BatchBackupImportDialog(preview = batchPreview, onConfirm = viewModel::confirmBatchBackupImport, onDismiss = viewModel::dismissBatchBackupImport)
            }
            if (backupState.showBackupFolderSetupDialog) {
                BackupFolderSetupDialog(
                    isImportFlow = backupState.triggerImportAllOnBackupDialogConfirm,
                    onConfirm = backupState.confirmBackupFolderSetup,
                    onDismiss = backupState.dismissBackupFolderSetup,
                )
            }
            if (showUnusedAppRestrictionsDialog) {
                UnusedAppRestrictionsDialog(
                    onConfirm = {
                        showUnusedAppRestrictionsDialog = false
                        if (SystemSettingsHelper.openUnusedAppRestrictionsSettings(context)) waitingForSystemPromptReturn = true
                    },
                    onDismiss = { showUnusedAppRestrictionsDialog = false },
                )
            }
            FullscreenChartOverlaySlot(fullscreenChartController)
        }
    }
}
