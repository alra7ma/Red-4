package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SignalEmerald
import com.example.util.CountFormatter

@Composable
internal fun HistoryLargeIncreaseBadge(
    count: Int,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val badgeAccent = if (isDark) SignalEmerald else Color(0xFF006E2E)
    val badgeBackground = if (isDark) {
        SignalEmerald.copy(alpha = 0.16f)
    } else {
        SignalEmerald.copy(alpha = 0.14f)
    }
    val label = if (count > 1) {
        stringResource(
            R.string.history_large_increase_badge_count,
            CountFormatter.formatCount(count.toLong()),
        )
    } else {
        stringResource(R.string.history_large_increase_badge)
    }
    Surface(
        shape = CircleShape,
        color = badgeBackground,
        border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.48f)),
        modifier = modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = AppIcons.Filled.NotificationsActive,
                contentDescription = null,
                tint = badgeAccent,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeAccent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
internal fun HistoryCollapsibleDayHeader(
    title: String,
    largeIncreaseCount: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    badgeTestTag: String,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (largeIncreaseCount > 0) {
                    HistoryLargeIncreaseBadge(
                        count = largeIncreaseCount,
                        testTag = badgeTestTag,
                    )
                }
            }
            Icon(
                imageVector = if (expanded) AppIcons.Filled.ExpandLess else AppIcons.Filled.ExpandMore,
                contentDescription = if (expanded) "طي اليوم" else "توسيع اليوم",
            )
        }
    }
}

@Composable
internal fun HistoryCollapsiblePeriodHeader(
    title: String,
    largeIncreaseCount: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    badgeTestTag: String,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (largeIncreaseCount > 0) {
                    HistoryLargeIncreaseBadge(
                        count = largeIncreaseCount,
                        testTag = badgeTestTag,
                    )
                }
            }
            IconButton(
                onClick = onToggle,
                modifier = Modifier.testTag(testTag),
            ) {
                Icon(
                    imageVector = if (expanded) AppIcons.Filled.ExpandLess else AppIcons.Filled.ExpandMore,
                    contentDescription = if (expanded) "طي الفترة" else "توسيع الفترة",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
