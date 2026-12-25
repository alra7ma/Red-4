package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

internal data class FullscreenChartState(
    val points: List<ChartPoint>,
    val bounds: ChartAxisBounds,
    val plotStyle: ChartPlotStyle,
    val hideDots: Boolean,
    val dividerMode: ChartDividerMode = ChartDividerMode.DAYS,
    val surgeHours: BooleanArray = BooleanArray(0),
    val accentColor: Color,
    val minAlertDelta: Long,
    val selectedIndex: Int?,
    val viewport: ChartZoomViewport,
    val onSelectIndex: (Int?) -> Unit,
    val onViewportChange: (ChartZoomViewport) -> Unit,
    val onDeleteSnapshot: ((snapshotId: Long) -> Unit)? = null,
    val onDismiss: () -> Unit,
)

/**
 * Isolated host state read only by [FullscreenChartOverlaySlot] so updates during
 * pan/zoom/tap never trigger recomposition of the underlying app shell or loop with SideEffect.
 */
internal class FullscreenChartHostController {
    var activeState by mutableStateOf<FullscreenChartState?>(null)
}

internal val LocalFullscreenChartHost = staticCompositionLocalOf<FullscreenChartHostController?> { null }

@Composable
internal fun FullscreenChartOverlaySlot(controller: FullscreenChartHostController) {
    val state = controller.activeState ?: return
    FullscreenTelemetryChartSurface(state = state)
}

@Composable
internal fun FullscreenTelemetryChartDialog(
    points: List<ChartPoint>,
    bounds: ChartAxisBounds,
    plotStyle: ChartPlotStyle,
    hideDots: Boolean,
    dividerMode: ChartDividerMode = ChartDividerMode.DAYS,
    surgeHours: BooleanArray = BooleanArray(0),
    accentColor: Color,
    minAlertDelta: Long,
    selectedIndex: Int?,
    viewport: ChartZoomViewport,
    onSelectIndex: (Int?) -> Unit,
    onViewportChange: (ChartZoomViewport) -> Unit,
    onDeleteSnapshot: ((snapshotId: Long) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val hostController = LocalFullscreenChartHost.current

    // Lock screen to sensor landscape while fullscreen chart is open and restore on exit.
    DisposableEffect(context) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val activityWindow = activity?.window
        val activityInsetsController = activityWindow?.let { w ->
            WindowCompat.getInsetsController(w, w.decorView)
        }
        activityInsetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        activityInsetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            activityInsetsController?.show(WindowInsetsCompat.Type.systemBars())
            if (activity != null) {
                val restoreOrientation = if (previousOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                } else {
                    previousOrientation
                }
                activity.requestedOrientation = restoreOrientation
            }
        }
    }

    val state = FullscreenChartState(
        points = points,
        bounds = bounds,
        plotStyle = plotStyle,
        hideDots = hideDots,
        dividerMode = dividerMode,
        surgeHours = surgeHours,
        accentColor = accentColor,
        minAlertDelta = minAlertDelta,
        selectedIndex = selectedIndex,
        viewport = viewport,
        onSelectIndex = onSelectIndex,
        onViewportChange = onViewportChange,
        onDeleteSnapshot = onDeleteSnapshot,
        onDismiss = onDismiss,
    )

    if (hostController != null) {
        SideEffect {
            hostController.activeState = state
        }
        DisposableEffect(hostController) {
            onDispose { hostController.activeState = null }
        }
    } else {
        // Standalone fallback (used when TelemetrySparklineCard is rendered outside RedCounterAppShell).
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
                securePolicy = SecureFlagPolicy.SecureOff,
            ),
        ) {
            val dialogView = LocalView.current
            DisposableEffect(dialogView) {
                val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                dialogWindow?.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                val controller = dialogWindow?.let { w ->
                    WindowCompat.getInsetsController(w, dialogView)
                }
                controller?.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller?.hide(WindowInsetsCompat.Type.systemBars())

                onDispose {
                    controller?.show(WindowInsetsCompat.Type.systemBars())
                }
            }
            FullscreenTelemetryChartSurface(state = state)
        }
    }
}

@Composable
private fun FullscreenTelemetryChartSurface(state: FullscreenChartState) {
    BackHandler(onBack = state.onDismiss)
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .testTag("telemetry_chart_fullscreen_dialog"),
        color = MaterialTheme.colorScheme.surface,
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            val selectedPoint = state.selectedIndex?.takeIf { it in state.points.indices }?.let { state.points[it] }
            if (selectedPoint != null) {
                ChartSelectedPointBar(
                    point = selectedPoint,
                    accentColor = state.accentColor,
                    minAlertDelta = state.minAlertDelta,
                    onDeleteSnapshot = state.onDeleteSnapshot,
                    onClearSelection = { state.onSelectIndex(null) },
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    PrecisionTelemetryCanvas(
                        points = state.points,
                        bounds = state.bounds,
                        plotStyle = state.plotStyle,
                        hideDots = state.hideDots,
                        dividerMode = state.dividerMode,
                        surgeHours = state.surgeHours,
                        accentColor = state.accentColor,
                        minAlertDelta = state.minAlertDelta,
                        selectedIndex = state.selectedIndex,
                        viewport = state.viewport,
                        canvasHeight = null,
                        xTickCount = FULLSCREEN_X_AXIS_COLUMNS,
                        showMinorGrid = false,
                        canvasTestTag = "telemetry_fullscreen_precision_canvas",
                        modifier = Modifier.fillMaxSize(),
                        onSelectIndex = state.onSelectIndex,
                        onViewportChange = state.onViewportChange,
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
