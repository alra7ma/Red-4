package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MonitorChainAnalytics
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.isZeroBaselineAnchor
import com.example.model.ChangeDirection
import com.example.model.CounterProfile
import com.example.model.MonitorTarget
import com.example.ui.components.CenteredChartChip
import com.example.ui.components.SnapshotCleanupCard
import com.example.ui.components.SnapshotRowCard
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SignalEmerald
import com.example.util.CountFormatter
import com.example.util.TimeFormatter

private enum class HistoryFilter(val labelRes: Int, val testTag: String, val weight: Float) {
    ALL(R.string.filter_all, "filter_all_chip", 0.72f),
    INCREASE(R.string.filter_increase, "filter_increase_chip", 0.98f),
    DECREASE(R.string.filter_decrease, "filter_decrease_chip", 0.98f),
    UNCHANGED(R.string.filter_unchanged, "filter_unchanged_chip", 0.94f),
    ERROR(R.string.filter_error, "filter_error_chip", 0.94f),
}

@Composable
fun HistoryScreen(
    allSnapshots: List<MonitorSnapshotEntity>,
    counters: List<CounterProfile>,
    activeCounterKey: String,
    activeUnchangedCount: Int = 0,
    activeErrorCount: Int = 0,
    activeSmallIncreasesCount: Int = 0,
    onClearHistory: (counterKey: String, label: String) -> Unit,
    onDeleteSnapshot: (snapshotId: Long) -> Unit,
    onDeleteUnchangedSnapshots: (counterKey: String, label: String) -> Unit = { _, _ -> },
    onDeleteErrorSnapshots: (counterKey: String, label: String) -> Unit = { _, _ -> },
    onDeleteSmallIncreases: (counterKey: String, label: String) -> Unit = { _, _ -> },
    onDeleteAllCleanupSnapshots: ((counterKey: String, label: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var clearConfirmStep by remember { mutableIntStateOf(0) }
    var pendingDeleteSnapshot by remember { mutableStateOf<MonitorSnapshotEntity?>(null) }

    val selectedCounter = counters.firstOrNull { it.key == activeCounterKey }
    val selectedCounterLabel = selectedCounter?.title ?: when (activeCounterKey) {
        MonitorTarget.KEY_FLEX -> "أرقام فليكس"
        else -> "أرقام ريد"
    }
    val headingCounterLabel = selectedCounterLabel.replace("فودافون ", "")
    val minAlertDelta = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong()

    val counterSnapshots = remember(allSnapshots, activeCounterKey) {
        allSnapshots.filter { it.counterKey == activeCounterKey }
    }
    val realSnapshots = remember(counterSnapshots) {
        counterSnapshots.filterNot { it.isZeroBaselineAnchor() }
    }
    val latestRealSnapshotId = remember(realSnapshots) {
        realSnapshots.maxWithOrNull(
            compareBy<MonitorSnapshotEntity> { it.timestampMs }.thenBy { it.id }
        )?.id
    }

    val unchangedCount = activeUnchangedCount
    val errorCount = activeErrorCount
    val smallIncreasesCount = activeSmallIncreasesCount

    val filtered = remember(counterSnapshots, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> counterSnapshots
            HistoryFilter.INCREASE -> counterSnapshots.filter { it.direction == ChangeDirection.INCREASED }
            HistoryFilter.DECREASE -> counterSnapshots.filter { it.direction == ChangeDirection.DECREASED }
            HistoryFilter.UNCHANGED -> counterSnapshots.filter { it.direction == ChangeDirection.UNCHANGED }
            HistoryFilter.ERROR -> counterSnapshots.filter { it.direction == ChangeDirection.ERROR }
        }
    }
    val excludedSurgeTimestampsMs = remember(counterSnapshots) {
        MonitorChainAnalytics.findPostZeroReadingTimestamps(counterSnapshots)
    }
    val groupedDays = remember(filtered, minAlertDelta, excludedSurgeTimestampsMs) {
        groupSnapshotsByDayAndPeriod(
            snapshots = filtered,
            minAlertDelta = minAlertDelta,
            excludedSurgeTimestampsMs = excludedSurgeTimestampsMs,
        )
    }
    val expandedDays = remember(activeCounterKey) {
        mutableStateMapOf<String, Boolean>()
    }
    val expandedPeriods = remember(activeCounterKey) {
        mutableStateMapOf<String, Boolean>()
    }

    if (clearConfirmStep == 1) {
        AlertDialog(
            onDismissRequest = { clearConfirmStep = 0 },
            title = { Text("${stringResource(R.string.history_clear_confirm_title)} (1/2)", fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.history_clear_confirm_body, selectedCounterLabel)) },
            confirmButton = {
                TextButton(
                    onClick = { clearConfirmStep = 2 },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_clear_history_step1_button"),
                ) {
                    Text("متابعة")
                }
            },
            dismissButton = {
                TextButton(onClick = { clearConfirmStep = 0 }) {
                    Text("إلغاء")
                }
            },
        )
    } else if (clearConfirmStep == 2) {
        AlertDialog(
            onDismissRequest = { clearConfirmStep = 0 },
            title = { Text("تأكيد نهائي لمسح السجل (2/2)", fontWeight = FontWeight.Bold) },
            text = { Text("تنبيه أخير: لا يمكن التراجع بعد حذف جميع قراءات $selectedCounterLabel السابقة. هل أنت متأكد؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        clearConfirmStep = 0
                        onClearHistory(activeCounterKey, selectedCounterLabel)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_clear_history_step2_button"),
                ) {
                    Text(stringResource(R.string.btn_clear_history))
                }
            },
            dismissButton = {
                TextButton(onClick = { clearConfirmStep = 0 }) {
                    Text("إلغاء")
                }
            },
        )
    }

    pendingDeleteSnapshot?.let { target ->
        val summaryLabel = if (target.direction == ChangeDirection.ERROR) {
            target.errorMessage ?: "خطأ قراءة"
        } else {
            target.currentCount?.let { CountFormatter.formatCount(it) } ?: "—"
        }
        val timeLabel = TimeFormatter.formatArabicDayMonthTime12hSec(target.timestampMs)
        AlertDialog(
            onDismissRequest = { pendingDeleteSnapshot = null },
            title = { Text(stringResource(R.string.snapshot_delete_confirm_title)) },
            text = { Text(stringResource(R.string.snapshot_delete_confirm_body, summaryLabel, timeLabel)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSnapshot = null
                        onDeleteSnapshot(target.id)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_snapshot_button"),
                ) {
                    Text(stringResource(R.string.btn_delete_forever))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSnapshot = null }) {
                    Text("إلغاء")
                }
            },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Pinned compact header: 5 filter chips synced to Home's active counter (Unchanged right of Errors in RTL)
        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HistoryFilter.entries.forEach { filter ->
                    CenteredChartChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = stringResource(filter.labelRes),
                        modifier = Modifier
                            .weight(filter.weight)
                            .testTag(filter.testTag),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "history_title_and_actions", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "سجل $headingCounterLabel (${CountFormatter.formatCount(filtered.size)})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (realSnapshots.size > 1) {
                        TextButton(
                            onClick = { clearConfirmStep = 1 },
                            modifier = Modifier.testTag("clear_history_button"),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(
                                imageVector = AppIcons.Filled.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(text = stringResource(R.string.btn_clear_history))
                        }
                    }
                }
            }

            item(key = "history_snapshot_cleanup", contentType = "cleanup_card") {
                SnapshotCleanupCard(
                    counterKey = activeCounterKey,
                    counterLabel = selectedCounterLabel,
                    unchangedCount = unchangedCount,
                    errorCount = errorCount,
                    smallIncreasesCount = smallIncreasesCount,
                    onDeleteUnchanged = onDeleteUnchangedSnapshots,
                    onDeleteErrors = onDeleteErrorSnapshots,
                    onDeleteSmallIncreases = onDeleteSmallIncreases,
                    onDeleteAllCleanup = onDeleteAllCleanupSnapshots,
                    testTagPrefix = "history",
                )
            }

            if (filtered.isEmpty()) {
                item(key = "empty_history_notice", contentType = "empty_notice") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (counterSnapshots.isEmpty()) {
                                    stringResource(R.string.empty_history_title)
                                } else {
                                    stringResource(R.string.history_empty_for_filter)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.empty_history_tip),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                groupedDays.forEachIndexed { dayIndex, dayGroup ->
                    val isDayExpanded = expandedDays[dayGroup.dateKey] ?: (dayIndex == 0)
                    item(key = "history_day_${dayGroup.dateKey}", contentType = "day_header") {
                        HistoryCollapsibleDayHeader(
                            title = "${dayGroup.title} (${CountFormatter.formatCount(dayGroup.totalCount.toLong())})",
                            largeIncreaseCount = dayGroup.largeIncreaseCount,
                            expanded = isDayExpanded,
                            onToggle = { expandedDays[dayGroup.dateKey] = !isDayExpanded },
                            testTag = "history_day_toggle_${dayGroup.dateKey}",
                            badgeTestTag = "history_day_surge_badge_${dayGroup.dateKey}",
                        )
                    }
                    if (isDayExpanded) {
                        dayGroup.periods.forEach { bucket ->
                            val isPeriodExpanded = expandedPeriods[bucket.key] ?: true
                            item(key = "history_period_${bucket.key}", contentType = "period_header") {
                                HistoryCollapsiblePeriodHeader(
                                    title = "${bucket.period.label} (${CountFormatter.formatCount(bucket.snapshots.size.toLong())})",
                                    largeIncreaseCount = bucket.largeIncreaseCount,
                                    expanded = isPeriodExpanded,
                                    onToggle = { expandedPeriods[bucket.key] = !isPeriodExpanded },
                                    testTag = "history_period_toggle_${bucket.key}",
                                    badgeTestTag = "history_period_surge_badge_${bucket.key}",
                                )
                            }
                            if (isPeriodExpanded) {
                                items(
                                    items = bucket.snapshots,
                                    key = { it.id },
                                    contentType = { "snapshot_row" },
                                ) { snapshot ->
                                    val isZeroAnchor = snapshot.isZeroBaselineAnchor()
                                    val isLatestReal = snapshot.id == latestRealSnapshotId
                                    SnapshotRowCard(
                                        snapshot = snapshot,
                                        minAlertDelta = minAlertDelta,
                                        onDeleteClick = if (isZeroAnchor || isLatestReal) null else ({ pendingDeleteSnapshot = snapshot }),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryLargeIncreaseBadge(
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
private fun HistoryCollapsibleDayHeader(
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
private fun HistoryCollapsiblePeriodHeader(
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
