package com.example.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CounterProfile
import com.example.ui.icons.AppIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.CountFormatter
import com.example.util.TimeFormatter

@Composable
fun CounterSwitcherBar(
    counters: List<CounterProfile>,
    activeCounterKey: String,
    onSelectCounter: (String) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(counters, key = { it.key }) { counter ->
            val selected = counter.key == activeCounterKey
            val chipAccent = Color(counter.effectiveAccentColorArgb)
            val countText = counter.stats.lastKnownCount?.let {
                " • ${CountFormatter.formatCount(it)}"
            }.orEmpty()
            FilterChip(
                selected = selected,
                onClick = { onSelectCounter(counter.key) },
                leadingIcon = {
                    Icon(
                        imageVector = AppIcons.Filled.SimCard,
                        contentDescription = null,
                        tint = if (selected) chipAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (counter.isMonitoringEnabled) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(SignalEmerald),
                            )
                        }
                        Text(
                            text = "${counter.shortTitle}$countText",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = chipAccent.copy(alpha = 0.16f),
                    selectedLabelColor = chipAccent,
                ),
                modifier = Modifier
                    .animateItem()
                    .testTag("dashboard_counter_chip_${counter.key}"),
            )
        }
    }
}

@Composable
fun CadenceAndStopwatchStrip(
    lastChangedTimestampMs: Long?,
    lastCheckTimestampMs: Long?,
    nowMs: Long,
) {
    val changedLabel = lastChangedTimestampMs?.let {
        TimeFormatter.formatArabicElapsedForChange(it, nowMs)
    } ?: "—"

    val checkLabel = lastCheckTimestampMs?.let {
        TimeFormatter.formatArabicElapsedForCheck(it, nowMs)
    } ?: "—"

    val areMerged = shouldMergeChangeAndCheckCards(
        changedLabel = changedLabel,
        checkLabel = checkLabel,
        hasChangedTimestamp = lastChangedTimestampMs != null,
        hasCheckTimestamp = lastCheckTimestampMs != null,
    )

    if (areMerged) {
        StatTile(
            title = stringResource(R.string.stat_last_check),
            value = checkLabel,
            accent = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stat_last_check_merged_tile"),
        )
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .testTag("cadence_stopwatch_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatTile(
                title = stringResource(R.string.stat_last_change),
                value = changedLabel,
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("quiet_stretch_stopwatch_card"),
            )

            StatTile(
                title = stringResource(R.string.stat_last_check),
                value = checkLabel,
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("stat_last_check_tile"),
            )
        }
    }
}

internal fun shouldMergeChangeAndCheckCards(
    changedLabel: String,
    checkLabel: String,
    hasChangedTimestamp: Boolean,
    hasCheckTimestamp: Boolean,
): Boolean = hasChangedTimestamp && hasCheckTimestamp && changedLabel == checkLabel

@Composable
fun TelemetryStatsGrid(
    lastSuddenIncreaseTimestampMs: Long?,
    lastSuddenIncreaseDelta: Long?,
    decreasedSinceLastSuddenIncrease: Long?,
    nowMs: Long,
) {
    val increaseLabel = lastSuddenIncreaseTimestampMs?.let {
        TimeFormatter.formatArabicElapsedForIncrease(it, nowMs)
    } ?: "—"
    val surgeAmountText = lastSuddenIncreaseDelta?.let { CountFormatter.formatCount(it) } ?: "—"
    val decreasedText = decreasedSinceLastSuddenIncrease?.let { CountFormatter.formatCount(it) } ?: "—"
    val monoLargeStyle = MaterialTheme.typography.titleLarge.copy(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeight = 24.sp,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DashboardMetricCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("last_sudden_increase_stopwatch_card"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Filled.Bolt,
                    contentDescription = null,
                    tint = SignalEmerald,
                    modifier = Modifier.size(14.dp),
                )
                StatLabelText(stringResource(R.string.stat_last_increase))
            }
            Text(
                text = increaseLabel,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeight = 20.sp,
                ),
                color = if (lastSuddenIncreaseTimestampMs != null) {
                    SignalEmerald
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("last_sudden_increase_elapsed_text"),
            )
        }
        DashboardMetricCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("stat_decreased_since_sudden_tile"),
        ) {
            StatLabelText(stringResource(R.string.stat_decreased_since_sudden))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = surgeAmountText,
                        style = monoLargeStyle,
                        color = if (lastSuddenIncreaseDelta != null) {
                            SignalEmerald
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        modifier = Modifier.testTag("stat_last_surge_amount_text"),
                    )
                    Text(
                        text = " / ",
                        style = monoLargeStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = decreasedText,
                        style = monoLargeStyle,
                        color = if (decreasedSinceLastSuddenIncrease != null) {
                            SignalAmber
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        modifier = Modifier.testTag("stat_decreased_since_surge_text"),
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberDashboardStatCardBorder(): BorderStroke {
    val borderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
    return remember(borderColor) { BorderStroke(width = 1.dp, color = borderColor) }
}

@Composable
private fun DashboardMetricCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = rememberDashboardStatCardBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
            content = content,
        )
    }
}

@Composable
private fun StatLabelText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeight = 16.sp,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    DashboardMetricCard(modifier = modifier) {
        StatLabelText(title)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeight = 20.sp,
            ),
            color = accent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
