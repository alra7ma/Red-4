package com.example.ui.vip

import com.example.ui.icons.AppIcons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GeminiCosmicDark
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalOledProMode
import com.example.ui.theme.OledPureBlack
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.TimeFormatter
import com.example.vip.VipArchivedRun
import com.example.vip.VipNumbersUiState
import com.example.vip.VipNumbersViewModel
import com.example.vip.VipRunArchiveSerializer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtractTabScreen(
    uiState: VipNumbersUiState,
    viewModel: VipNumbersViewModel,
) {
    var pendingDeleteRun by remember { mutableStateOf<VipArchivedRun?>(null) }
    var deleteRunConfirmStep by remember { mutableIntStateOf(0) }
    var clearArchiveConfirmStep by remember { mutableIntStateOf(0) }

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

    val isDarkTheme = LocalIsDarkTheme.current
    val isOledMode = LocalOledProMode.current
    val cockpitContainerColor = when {
        isOledMode -> OledPureBlack
        isDarkTheme -> GeminiCosmicDark
        else -> Color(0xFF161E31)
    }
    val cockpitTailColor = when {
        isOledMode -> OledPureBlack.copy(alpha = 0.96f)
        isDarkTheme -> GeminiCosmicDark.copy(alpha = 0.94f)
        else -> Color(0xFF1E2942).copy(alpha = 0.96f)
    }
    val cockpitBoost = when {
        isOledMode -> 0.85f
        isDarkTheme -> 1f
        else -> 0.78f
    }

    val cockpitBorderBrush = remember(isDarkTheme, isOledMode) {
        Brush.linearGradient(
            colors = listOf(
                VipColors.GeminiSapphire.copy(alpha = if (isOledMode) 0.72f else if (isDarkTheme) 0.65f else 0.50f),
                VipColors.GeminiViolet.copy(alpha = if (isOledMode) 0.60f else if (isDarkTheme) 0.55f else 0.42f),
            )
        )
    }
    val cockpitBgBrush = remember(isDarkTheme, isOledMode) {
        Brush.linearGradient(
            colors = listOf(
                VipColors.GeminiSapphire.copy(alpha = 0.18f * cockpitBoost),
                VipColors.GeminiViolet.copy(alpha = 0.14f * cockpitBoost),
                cockpitTailColor,
            )
        )
    }
    val cockpitBadgeBrush = remember {
        Brush.linearGradient(
            colors = listOf(VipColors.GeminiSapphire, VipColors.GeminiViolet)
        )
    }
    val stopActionBrush = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFFD32F2F), Color(0xFFB71C1C))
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "extract_cockpit") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = cockpitContainerColor),
                    border = BorderStroke(1.dp, cockpitBorderBrush),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cockpitBgBrush)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(cockpitBadgeBrush),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = "فرز الأرقام المميزة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }

                        if (uiState.pageLoadPercent in 1..99 && !uiState.progress.isRunning) {
                            LinearProgressIndicator(
                                progress = { uiState.pageLoadPercent / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = VipColors.GeminiSapphire,
                                trackColor = Color.White.copy(alpha = 0.12f),
                            )
                        }

                        if (uiState.progress.isRunning || uiState.isAnalyzing) {
                            val telemetry = uiState.analysisTelemetry
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (uiState.isAnalyzing) {
                                            if (telemetry.totalCount > 0) {
                                                "فرز فائق السرعة (${telemetry.analyzedCount}/${telemetry.totalCount} • ${telemetry.itemsPerSecond} رقم/ث)"
                                            } else {
                                                "جاري الفرز والتصنيف…"
                                            }
                                        } else {
                                            uiState.progress.statusText.ifBlank { "جاري الفرز…" }
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                val activeTarget = uiState.progress.targetCount?.takeIf { it > 0L }
                                if (uiState.isAnalyzing && telemetry.totalCount > 0) {
                                    LinearProgressIndicator(
                                        progress = { telemetry.fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("vip_parallel_telemetry_progress"),
                                        color = SignalEmerald,
                                        trackColor = Color.White.copy(alpha = 0.12f),
                                    )
                                } else if (!uiState.isAnalyzing && activeTarget != null && uiState.progress.detectedCount > 0) {
                                    LinearProgressIndicator(
                                        progress = {
                                            (uiState.progress.detectedCount.toFloat() / activeTarget.toFloat())
                                                .coerceIn(0f, 1f)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = VipColors.GeminiSapphire,
                                        trackColor = Color.White.copy(alpha = 0.12f),
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = VipColors.GeminiSapphire,
                                        trackColor = Color.White.copy(alpha = 0.12f),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val detectedLabel = uiState.progress.targetCount?.takeIf { it > 0L }?.let { target ->
                                "${uiState.pageDetectedNumbersCount}/$target"
                            } ?: uiState.pageDetectedNumbersCount.toString()
                            CockpitMetricTile(
                                label = "المرصود",
                                value = detectedLabel,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                            Surface(
                                onClick = viewModel::reloadAndStartExtraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 64.dp)
                                    .testTag("vip_reload_and_extract_button"),
                                shape = MaterialTheme.shapes.medium,
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "إعادة الفرز",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (uiState.progress.isRunning) {
                                    viewModel.stopBatchScrollExtraction()
                                } else {
                                    viewModel.startBatchScrollExtraction()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(
                                    if (uiState.progress.isRunning) stopActionBrush else cockpitBadgeBrush
                                )
                                .testTag("vip_start_batch_scroll_button"),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = if (uiState.progress.isRunning) AppIcons.Filled.Stop else AppIcons.Filled.Bolt,
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.progress.isRunning) {
                                    "إيقاف الاستخراج"
                                } else {
                                    "بدء الفرز الفوري"
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (uiState.archivedRuns.isNotEmpty()) {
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
                            onClick = { viewModel.loadArchivedRun(mergedRun) },
                        )
                    }
                }

                items(uiState.archivedRuns, key = { it.id }) { run ->
                    ExtractArchiveRunCard(
                        run = run,
                        isCurrent = uiState.activeRunId == run.id,
                        isFirstAfterIncrease = run.isFirstAfterIncrease || run.id in uiState.firstRunIdsAfterIncrease,
                        onOpen = { viewModel.loadArchivedRun(run) },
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

@Composable
private fun CockpitMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFB8C0D4),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
