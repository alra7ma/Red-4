package com.example.ui.vip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.vip.VipArchivedRun
import com.example.vip.VipDiagnosticReport
import com.example.vip.VipExtractionEnhancements
import com.example.vip.VipNumbersUiState
import com.example.vip.VipNumbersViewModel
import com.example.vip.VipRunArchiveSerializer
import com.example.vip.VipTwoRunComparison

@Composable
fun ExtractTabScreen(
    uiState: VipNumbersUiState,
    viewModel: VipNumbersViewModel,
) {
    var pendingDeleteRun by remember { mutableStateOf<VipArchivedRun?>(null) }
    var deleteRunConfirmStep by remember { mutableIntStateOf(0) }
    var clearArchiveConfirmStep by remember { mutableIntStateOf(0) }

    var noteTargetRun by remember { mutableStateOf<VipArchivedRun?>(null) }
    var compareAnchorRunId by remember { mutableStateOf<String?>(null) }
    var activeComparison by remember { mutableStateOf<VipTwoRunComparison?>(null) }
    var diagnosticReport by remember { mutableStateOf<VipDiagnosticReport?>(null) }
    var activeDeltaDialog by remember { mutableStateOf<Triple<String, List<String>, Color>?>(null) }
    var toggledWeekKeys by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }

    val pinnedRuns = remember(uiState.archivedRuns) {
        uiState.archivedRuns.filter { it.isPinned }.sortedByDescending { it.timestampMs }
    }
    val unpinnedRuns = remember(uiState.archivedRuns) {
        uiState.archivedRuns.filterNot { it.isPinned }
    }
    val weeklyGroups = remember(unpinnedRuns) {
        VipExtractionEnhancements.groupRunsByWeek(unpinnedRuns)
    }
    val deltaMap = remember(uiState.archivedRuns) {
        VipExtractionEnhancements.computeRunDeltaMap(uiState.archivedRuns)
    }
    val sparklineValues = remember(uiState.archivedRuns) {
        VipExtractionEnhancements.buildAcceptedSparklineValues(uiState.archivedRuns)
    }

    val handleCompareTrigger: (VipArchivedRun) -> Unit = { clicked ->
        val anchorId = compareAnchorRunId
        if (anchorId == null) {
            compareAnchorRunId = clicked.id
        } else if (anchorId == clicked.id) {
            compareAnchorRunId = null
        } else {
            val anchorRun = uiState.archivedRuns.find { it.id == anchorId }
            compareAnchorRunId = null
            if (anchorRun != null) {
                activeComparison = VipExtractionEnhancements.compareTwoRuns(anchorRun, clicked)
            }
        }
    }

    ExtractArchiveConfirmDialogs(
        pendingDeleteRun = pendingDeleteRun,
        firstRunIdsAfterIncrease = uiState.firstRunIdsAfterIncrease,
        deleteRunConfirmStep = deleteRunConfirmStep,
        clearArchiveConfirmStep = clearArchiveConfirmStep,
        targetUrl = uiState.targetUrl,
        onDismissDeleteRun = {
            pendingDeleteRun = null
            deleteRunConfirmStep = 0
        },
        onAdvanceDeleteRunStep = { deleteRunConfirmStep = 2 },
        onConfirmDeleteRun = { runId ->
            viewModel.deleteArchivedRun(runId)
            pendingDeleteRun = null
            deleteRunConfirmStep = 0
        },
        onDismissClearArchive = { clearArchiveConfirmStep = 0 },
        onAdvanceClearArchiveStep = { clearArchiveConfirmStep = 2 },
        onConfirmClearArchive = {
            viewModel.clearArchivedRuns()
            clearArchiveConfirmStep = 0
        },
    )

    noteTargetRun?.let { target ->
        RunNoteAndTagDialog(
            run = target,
            onDismiss = { noteTargetRun = null },
            onSave = { note, tag ->
                viewModel.updateRunNoteAndTag(target.id, note, tag)
                noteTargetRun = null
            },
        )
    }

    activeComparison?.let { comparison ->
        RunsComparisonDialog(
            comparison = comparison,
            onDismiss = { activeComparison = null },
        )
    }

    diagnosticReport?.let { report ->
        ExtractionDiagnosticsDialog(
            report = report,
            onRetry = viewModel::reloadAndStartExtraction,
            onDismiss = { diagnosticReport = null },
        )
    }

    activeDeltaDialog?.let { (title, numbers, accent) ->
        DeltaNumbersListDialog(
            title = title,
            numbers = numbers,
            accentColor = accent,
            onDismiss = { activeDeltaDialog = null },
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "extract_cockpit") {
                ExtractCockpitCard(
                    uiState = uiState,
                    onDiagnose = {
                        viewModel.runExtractionDiagnostics { report -> diagnosticReport = report }
                    },
                    onReloadAndExtract = viewModel::reloadAndStartExtraction,
                    onStartOrStop = {
                        if (uiState.progress.isRunning) {
                            viewModel.stopBatchScrollExtraction()
                        } else {
                            viewModel.startBatchScrollExtraction()
                        }
                    },
                    onTogglePause = {
                        if (uiState.progress.isPaused) {
                            viewModel.resumeBatchScrollExtraction()
                        } else {
                            viewModel.pauseBatchScrollExtraction()
                        }
                    },
                    onResumeCheckpoint = viewModel::resumeFromSavedCheckpoint,
                    onDiscardCheckpoint = viewModel::discardSavedCheckpoint,
                )
            }

            if (uiState.archivedRuns.isNotEmpty()) {
                item(key = "extract_archive_totals") {
                    val mergedSummary = remember(uiState.archivedRuns, uiState.targetUrl) {
                        VipRunArchiveSerializer.buildMergedRunSummary(
                            runs = uiState.archivedRuns,
                            sourceUrl = uiState.targetUrl,
                        )
                    }
                    if (mergedSummary != null) {
                        val mergedRun = mergedSummary.mergedRun
                        ExtractArchiveTotalsCard(
                            mergedRun = mergedRun,
                            isMergedCurrent = uiState.activeRunId == VipRunArchiveSerializer.ALL_RUNS_MERGED_ID,
                            sparklineValues = sparklineValues,
                            onClick = { viewModel.loadArchivedRun(mergedRun) },
                        )
                    }
                }

                item(key = "extract_archive_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "أرشيف جولات الفرز (${uiState.archivedRuns.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        TextButton(
                            onClick = { clearArchiveConfirmStep = 1 },
                            modifier = Modifier.testTag("vip_clear_archive_button"),
                        ) {
                            Text("مسح الأرشيف")
                        }
                    }
                }

                if (compareAnchorRunId != null) {
                    item(key = "extract_compare_mode_bar") {
                        CompareModeBanner(onCancel = { compareAnchorRunId = null })
                    }
                }

                if (pinnedRuns.isNotEmpty()) {
                    item(key = "extract_pinned_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vip_pinned_runs_header"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = SignalAmber,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "جولات مثبّتة (${pinnedRuns.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = SignalAmber,
                            )
                        }
                    }

                    items(pinnedRuns, key = { "pin_${it.id}" }) { run ->
                        ExtractArchiveRunCard(
                            run = run,
                            isCurrent = uiState.activeRunId == run.id,
                            isFirstAfterIncrease = run.isFirstAfterIncrease || run.id in uiState.firstRunIdsAfterIncrease,
                            deltaSummary = deltaMap[run.id],
                            isSelectedForCompare = compareAnchorRunId == run.id,
                            onOpen = {
                                if (compareAnchorRunId != null) {
                                    handleCompareTrigger(run)
                                } else {
                                    viewModel.loadArchivedRun(run)
                                }
                            },
                            onLongPressCompare = { handleCompareTrigger(run) },
                            onTogglePin = { viewModel.togglePinRun(run.id) },
                            onEditNoteAndTag = { noteTargetRun = run },
                            onClickAdded = { nums -> activeDeltaDialog = Triple("الأرقام الجديدة", nums, SignalEmerald) },
                            onClickRemoved = { nums -> activeDeltaDialog = Triple("الأرقام المختفية", nums, SignalAmber) },
                            onRequestDelete = {
                                pendingDeleteRun = run
                                deleteRunConfirmStep = 1
                            },
                        )
                    }
                }

                weeklyGroups.forEachIndexed { groupIdx, group ->
                    val isExpanded = toggledWeekKeys[group.key] ?: (groupIdx == 0)
                    item(key = "header_${group.key}") {
                        WeeklyArchiveSectionHeader(
                            title = group.title,
                            runCount = group.runs.size,
                            expanded = isExpanded,
                            onToggle = {
                                toggledWeekKeys = toggledWeekKeys + (group.key to !isExpanded)
                            },
                            testTag = "vip_week_header_${group.key}",
                        )
                    }
                    if (isExpanded) {
                        items(group.runs, key = { it.id }) { run ->
                            ExtractArchiveRunCard(
                                run = run,
                                isCurrent = uiState.activeRunId == run.id,
                                isFirstAfterIncrease = run.isFirstAfterIncrease || run.id in uiState.firstRunIdsAfterIncrease,
                                deltaSummary = deltaMap[run.id],
                                isSelectedForCompare = compareAnchorRunId == run.id,
                                onOpen = {
                                    if (compareAnchorRunId != null) {
                                        handleCompareTrigger(run)
                                    } else {
                                        viewModel.loadArchivedRun(run)
                                    }
                                },
                                onLongPressCompare = { handleCompareTrigger(run) },
                                onTogglePin = { viewModel.togglePinRun(run.id) },
                                onEditNoteAndTag = { noteTargetRun = run },
                                onClickAdded = { nums -> activeDeltaDialog = Triple("الأرقام الجديدة", nums, SignalEmerald) },
                                onClickRemoved = { nums -> activeDeltaDialog = Triple("الأرقام المختفية", nums, SignalAmber) },
                                onRequestDelete = {
                                    pendingDeleteRun = run
                                    deleteRunConfirmStep = 1
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
