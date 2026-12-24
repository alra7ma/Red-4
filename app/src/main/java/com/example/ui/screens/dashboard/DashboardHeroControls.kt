package com.example.ui.screens.dashboard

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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalSteady
import com.example.util.CountFormatter
import com.example.util.IntervalDurationHelper

@Composable
internal fun HeroIntervalPill(
    isMonitoringActive: Boolean,
    isCheckingNow: Boolean,
    isPausedNoInternet: Boolean,
    monitoringIntervalLabel: String,
    pulseScale: Float,
    pulseAlpha: Float,
    availableIntervals: List<Int>,
    selectedIntervalSeconds: Int?,
    onSelectInterval: ((Int) -> Unit)?,
) {
    val canPickInterval = onSelectInterval != null && availableIntervals.isNotEmpty()
    var showIntervalMenu by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { if (canPickInterval) showIntervalMenu = true },
            enabled = canPickInterval,
            shape = CircleShape,
            color = when {
                isPausedNoInternet -> SignalAmber.copy(alpha = 0.22f)
                isMonitoringActive -> SignalEmerald.copy(alpha = 0.16f)
                else -> Color.White.copy(alpha = 0.10f)
            },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("hero_interval_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isMonitoringActive && !isPausedNoInternet) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(SignalEmerald.copy(alpha = pulseAlpha)),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isPausedNoInternet -> SignalAmber
                                    isMonitoringActive -> SignalEmerald
                                    else -> Color.Gray
                                }
                            ),
                    )
                }
                Text(
                    text = when {
                        isPausedNoInternet -> stringResource(R.string.status_paused_no_internet)
                        isCheckingNow -> stringResource(R.string.status_scanning_now)
                        isMonitoringActive -> monitoringIntervalLabel
                        else -> stringResource(R.string.status_monitoring_idle)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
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
                availableIntervals.forEach { sec ->
                    val isSelected = selectedIntervalSeconds == sec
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
                            onSelectInterval(sec)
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
internal fun HeroDeltaBadge(
    lastDelta: Long,
    lastDirection: ChangeDirection,
    modifier: Modifier = Modifier,
) {
    if (lastDelta != 0L) {
        val isUp = lastDelta > 0L
        val badgeColor = if (isUp) SignalEmerald else SignalAmber
        Surface(
            shape = MaterialTheme.shapes.small,
            color = badgeColor.copy(alpha = 0.20f),
            modifier = modifier.testTag("hero_delta_badge"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (isUp) AppIcons.AutoMirrored.Filled.TrendingUp
                    else AppIcons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = CountFormatter.formatDelta(lastDelta),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = badgeColor,
                )
            }
        }
    } else if (lastDirection == ChangeDirection.UNCHANGED) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = SignalSteady.copy(alpha = 0.20f),
            modifier = modifier.testTag("hero_unchanged_badge"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = AppIcons.AutoMirrored.Filled.TrendingFlat,
                    contentDescription = null,
                    tint = SignalSteady,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.dir_unchanged),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = SignalSteady,
                )
            }
        }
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
                containerColor = if (isMonitoringActive) Color(0xFF2D313D) else accentColor,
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
