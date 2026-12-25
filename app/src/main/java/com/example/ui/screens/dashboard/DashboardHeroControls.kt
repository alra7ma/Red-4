package com.example.ui.screens.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ChangeDirection
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiViolet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalSteady
import com.example.util.CountFormatter
import com.example.util.IntervalDurationHelper

private val StopButtonContainerColor = Color(0xFF2D313D)

/**
 * Isolated draw-phase pulse indicator so the infinite 60 FPS animation never triggers
 * recomposition of [HeroCounterCard] or surrounding dashboard content.
 */
@Composable
private fun LivePulseDot(
    isPulsing: Boolean,
    dotColor: Color,
    isEnlarged: Boolean = false,
) {
    val containerSize = if (isEnlarged) 22.dp else 14.dp
    val ringSize = if (isEnlarged) 20.dp else 10.dp
    val dotSize = if (isEnlarged) 20.dp else 8.dp
    val maxScale = if (isEnlarged) 1.42f else 1.65f
    Box(
        modifier = Modifier
            .size(containerSize)
            .testTag("hero_interval_dot"),
        contentAlignment = Alignment.Center,
    ) {
        if (isPulsing) {
            val transition = rememberInfiniteTransition(label = "radarPulse")
            val pulseScale by transition.animateFloat(
                initialValue = 0.90f,
                targetValue = maxScale,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "pulseScale",
            )
            val pulseAlpha by transition.animateFloat(
                initialValue = 0.60f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "pulseAlpha",
            )
            Box(
                modifier = Modifier
                    .size(ringSize)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = pulseAlpha
                    }
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(dotColor),
        )
    }
}

@Composable
internal fun HeroIntervalPill(
    isMonitoringActive: Boolean,
    isCheckingNow: Boolean,
    isPausedNoInternet: Boolean,
    monitoringIntervalLabel: String,
    availableIntervals: List<Int>,
    selectedIntervalSeconds: Int?,
    onSelectInterval: ((Int) -> Unit)?,
    onSelectAutoSmart: (() -> Unit)? = null,
    isAutoSmartMode: Boolean = false,
    isAutoSmartPeak: Boolean = false,
) {
    val canPickInterval = (onSelectInterval != null && availableIntervals.isNotEmpty()) || onSelectAutoSmart != null
    var showIntervalMenu by remember { mutableStateOf(false) }
    val targetPillColor = when {
        isPausedNoInternet -> SignalAmber.copy(alpha = 0.22f)
        isMonitoringActive && isAutoSmartMode && isAutoSmartPeak -> GeminiViolet.copy(alpha = 0.22f)
        isMonitoringActive -> SignalEmerald.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val pillColor by animateColorAsState(
        targetValue = targetPillColor,
        animationSpec = tween(220),
        label = "heroPillColor",
    )
    val dotColor by animateColorAsState(
        targetValue = when {
            isPausedNoInternet -> SignalAmber
            isMonitoringActive && isAutoSmartMode && isAutoSmartPeak -> GeminiViolet
            isMonitoringActive -> SignalEmerald
            else -> Color.Gray
        },
        animationSpec = tween(220),
        label = "heroDotColor",
    )

    Box {
        Surface(
            onClick = { if (canPickInterval) showIntervalMenu = true },
            enabled = canPickInterval,
            shape = CircleShape,
            color = pillColor,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("hero_interval_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LivePulseDot(
                    isPulsing = isMonitoringActive && !isPausedNoInternet,
                    dotColor = dotColor,
                    isEnlarged = isAutoSmartMode && !isPausedNoInternet && isMonitoringActive,
                )
                Text(
                    text = when {
                        isPausedNoInternet -> stringResource(R.string.status_paused_no_internet)
                        isCheckingNow -> stringResource(R.string.status_scanning_now)
                        isMonitoringActive -> monitoringIntervalLabel
                        else -> stringResource(R.string.status_monitoring_idle)
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (canPickInterval) {
                    Icon(
                        imageVector = AppIcons.Filled.ExpandMore,
                        contentDescription = stringResource(R.string.counter_config_interval),
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (canPickInterval) {
            DropdownMenu(
                expanded = showIntervalMenu,
                onDismissRequest = { showIntervalMenu = false },
                modifier = Modifier.testTag("hero_interval_menu"),
            ) {
                if (onSelectAutoSmart != null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "مراقبة تلقائية ذكية",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isAutoSmartMode) FontWeight.Bold else FontWeight.Medium,
                                color = if (isAutoSmartMode) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        leadingIcon = {
                            if (isAutoSmartMode) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = AppIcons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = GeminiViolet,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                        onClick = {
                            showIntervalMenu = false
                            onSelectAutoSmart()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("hero_interval_option_auto_smart"),
                    )
                }
                availableIntervals.forEach { sec ->
                    val isSelected = !isAutoSmartMode && selectedIntervalSeconds == sec
                    val label = IntervalDurationHelper.formatEveryArabic(sec)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        leadingIcon = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        onClick = {
                            showIntervalMenu = false
                            onSelectInterval?.invoke(sec)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("hero_interval_option_$sec"),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBadgePill(
    text: String,
    icon: ImageVector,
    tint: Color,
    useMonospace: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = tint.copy(alpha = 0.20f),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = if (useMonospace) JetBrainsMonoFamily else MaterialTheme.typography.labelLarge.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = tint,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun HeroDeltaBadge(
    lastDelta: Long,
    lastDirection: ChangeDirection,
    modifier: Modifier = Modifier,
) {
    if (lastDelta != 0L) {
        val isUp = lastDelta > 0L
        HeroBadgePill(
            text = CountFormatter.formatDelta(lastDelta),
            icon = if (isUp) AppIcons.AutoMirrored.Filled.TrendingUp
            else AppIcons.AutoMirrored.Filled.TrendingDown,
            tint = if (isUp) SignalEmerald else SignalAmber,
            useMonospace = true,
            modifier = modifier.testTag("hero_delta_badge"),
        )
    } else if (lastDirection == ChangeDirection.UNCHANGED) {
        HeroBadgePill(
            text = stringResource(R.string.dir_unchanged),
            icon = AppIcons.AutoMirrored.Filled.TrendingFlat,
            tint = SignalSteady,
            useMonospace = false,
            modifier = modifier.testTag("hero_unchanged_badge"),
        )
    }
}

@Composable
internal fun HeroActionRow(
    accentColor: Color,
    isMonitoringActive: Boolean,
    isCheckingNow: Boolean,
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit,
    onCheckNow: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val primaryContainerColor by animateColorAsState(
        targetValue = if (isMonitoringActive) StopButtonContainerColor else accentColor,
        animationSpec = tween(200),
        label = "heroPrimaryBtnColor",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (isMonitoringActive) onStopMonitoring() else onStartMonitoring()
            },
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .testTag("toggle_monitoring_button"),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = primaryContainerColor,
                contentColor = Color.White,
            ),
        ) {
            Icon(
                imageVector = if (isMonitoringActive) AppIcons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isMonitoringActive) {
                    stringResource(R.string.btn_stop_monitoring)
                } else {
                    stringResource(R.string.btn_start_monitoring)
                },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        FilledTonalButton(
            onClick = onCheckNow,
            enabled = !isCheckingNow,
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .testTag("check_now_button"),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            if (isCheckingNow) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.btn_check_now),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
