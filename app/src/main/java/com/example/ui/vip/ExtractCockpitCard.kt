package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiCosmicDark
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalOledProMode
import com.example.ui.theme.OledPureBlack
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.vip.VipExtractionEnhancements
import com.example.vip.VipNumbersUiState

@Composable
internal fun ExtractCockpitCard(
    uiState: VipNumbersUiState,
    onDiagnose: () -> Unit,
    onReloadAndExtract: () -> Unit,
    onStartOrStop: () -> Unit,
    onTogglePause: () -> Unit,
    onResumeCheckpoint: () -> Unit,
    onDiscardCheckpoint: () -> Unit,
) {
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
            ),
        )
    }
    val cockpitBgBrush = remember(isDarkTheme, isOledMode) {
        Brush.linearGradient(
            colors = listOf(
                VipColors.GeminiSapphire.copy(alpha = 0.18f * cockpitBoost),
                VipColors.GeminiViolet.copy(alpha = 0.14f * cockpitBoost),
                cockpitTailColor,
            ),
        )
    }
    val cockpitBadgeBrush = remember {
        Brush.linearGradient(
            colors = listOf(VipColors.GeminiSapphire, VipColors.GeminiViolet),
        )
    }
    val stopActionBrush = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFFD32F2F), Color(0xFFB71C1C)),
        )
    }
    val health = remember(uiState.progress, uiState.pageDetectedNumbersCount) {
        VipExtractionEnhancements.computeExtractionHealth(
            progress = uiState.progress,
            detectedCount = uiState.pageDetectedNumbersCount,
            targetCount = uiState.progress.targetCount,
        )
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    onClick = onDiagnose,
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("vip_diagnose_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Filled.Tune,
                            contentDescription = "تشخيص سريع",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "تشخيص",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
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
                    Text(
                        text = when {
                            uiState.isAnalyzing && telemetry.totalCount > 0 ->
                                "فرز فائق السرعة (${telemetry.analyzedCount}/${telemetry.totalCount} • ${telemetry.itemsPerSecond} رقم/ث)"
                            uiState.isAnalyzing -> "جاري الفرز والتصنيف…"
                            uiState.progress.isPaused -> "متوقف مؤقتاً — يمكنك الاستئناف في أي وقت"
                            else -> uiState.progress.statusText.ifBlank { "جاري الفرز…" }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.progress.isPaused) SignalAmber else Color.White,
                    )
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
                            color = if (uiState.progress.isPaused) SignalAmber else VipColors.GeminiSapphire,
                            trackColor = Color.White.copy(alpha = 0.12f),
                        )
                    } else if (!uiState.progress.isPaused) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = VipColors.GeminiSapphire,
                            trackColor = Color.White.copy(alpha = 0.12f),
                        )
                    }
                }
            }

            if (!uiState.progress.isRunning && uiState.progress.hasCheckpoint) {
                CheckpointResumeBanner(
                    detectedCount = uiState.progress.checkpointDetectedCount,
                    onResume = onResumeCheckpoint,
                    onDiscard = onDiscardCheckpoint,
                )
            }

            ExtractionHealthStrip(health = health)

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
                    onClick = onReloadAndExtract,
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

            if (uiState.progress.isRunning) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onTogglePause,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("vip_pause_resume_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.progress.isPaused) SignalEmerald else SignalAmber,
                            contentColor = Color(0xFF141824),
                        ),
                    ) {
                        if (uiState.progress.isPaused) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 3.dp, height = 13.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(Color(0xFF141824)),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(width = 3.dp, height = 13.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(Color(0xFF141824)),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.progress.isPaused) "استئناف" else "إيقاف مؤقت",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onStartOrStop,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(stopActionBrush)
                            .testTag("vip_start_batch_scroll_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = AppIcons.Filled.Stop,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "إيقاف",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Button(
                    onClick = onStartOrStop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(cockpitBadgeBrush)
                        .testTag("vip_start_batch_scroll_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = AppIcons.Filled.Bolt,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "بدء الفرز الفوري",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
