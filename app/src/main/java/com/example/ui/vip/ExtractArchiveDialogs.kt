package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiSapphire
import com.example.ui.theme.GeminiViolet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.TimeFormatter
import com.example.util.copyPlainTextToClipboard
import com.example.vip.VipArchivedRun
import com.example.vip.VipDiagnosticReport
import com.example.vip.VipExtractionEnhancements
import com.example.vip.VipTwoRunComparison

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RunNoteAndTagDialog(
    run: VipArchivedRun,
    onDismiss: () -> Unit,
    onSave: (note: String, tag: String) -> Unit,
) {
    var noteInput by remember(run.id) { mutableStateOf(run.note) }
    var tagInput by remember(run.id) { mutableStateOf(run.tag) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ملاحظة ووسم الجولة", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${TimeFormatter.formatArabicDayLabelOrMonth(run.timestampMs)} • ${TimeFormatter.formatTime12h(run.timestampMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    VipExtractionEnhancements.QUICK_RUN_TAGS.forEach { preset ->
                        FilterChip(
                            selected = tagInput == preset,
                            onClick = { tagInput = if (tagInput == preset) "" else preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("vip_run_tag_preset_$preset"),
                        )
                    }
                }
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it.take(24) },
                    label = { Text("وسم مخصص (اختياري)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vip_run_tag_input"),
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it.take(120) },
                    label = { Text("ملاحظة قصيرة (اختياري)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vip_run_note_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(noteInput, tagInput) },
                modifier = Modifier.testTag("vip_run_note_save_button"),
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
internal fun RunsComparisonDialog(
    comparison: VipTwoRunComparison,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var copiedNotice by remember { mutableStateOf(false) }

    val activeList = when (selectedTab) {
        0 -> comparison.addedInNewer
        1 -> comparison.removedFromOlder
        else -> comparison.commonNumbers
    }
    val tabLabels = listOf(
        "الوافدة (${comparison.addedInNewer.size})",
        "المفقودة (${comparison.removedFromOlder.size})",
        "المشتركة (${comparison.commonNumbers.size})",
    )
    val tabColors = listOf(SignalEmerald, SignalAmber, GeminiSapphire)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(AppIcons.AutoMirrored.Filled.CompareArrows, contentDescription = null, tint = GeminiViolet)
                Text("مقارنة الجولتين", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "الأقدم: ${TimeFormatter.formatArabicDayLabelOrMonth(comparison.olderRun.timestampMs)} ${TimeFormatter.formatTime12h(comparison.olderRun.timestampMs)} ← الأحدث: ${TimeFormatter.formatArabicDayLabelOrMonth(comparison.newerRun.timestampMs)} ${TimeFormatter.formatTime12h(comparison.newerRun.timestampMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        val selected = selectedTab == idx
                        Surface(
                            onClick = { selectedTab = idx; copiedNotice = false },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) tabColors[idx].copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.dp, tabColors[idx]) else null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vip_compare_tab_$idx"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) tabColors[idx] else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (activeList.isEmpty()) {
                    Text(
                        text = "لا توجد أرقام ضمن هذه الفئة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(activeList, key = { it }) { num ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = num,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
                if (activeList.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            context.copyPlainTextToClipboard(activeList.joinToString("\n"))
                            copiedNotice = true
                        },
                    ) {
                        Icon(if (copiedNotice) Icons.Filled.Check else AppIcons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(if (copiedNotice) "  تم النسخ" else "  نسخ القائمة (${activeList.size})")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("إغلاق") }
        },
    )
}

@Composable
internal fun ExtractionDiagnosticsDialog(
    report: VipDiagnosticReport,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (report.isHealthy) Icons.Filled.Check else AppIcons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = if (report.isHealthy) SignalEmerald else SignalAmber,
                )
                Text("تشخيص سريع للاستخراج", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (report.isHealthy) SignalEmerald else SignalAmber).copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = report.summaryTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (report.isHealthy) SignalEmerald else SignalAmber,
                        )
                        Text(
                            text = report.recommendation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                report.checks.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = (if (item.isOk) SignalEmerald else SignalAmber).copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = item.statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.isOk) SignalEmerald else SignalAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onRetry()
                },
                modifier = Modifier.testTag("vip_diagnostics_retry_button"),
            ) { Text("إعادة الفرز") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        },
    )
}

@Composable
internal fun DeltaNumbersListDialog(
    title: String,
    numbers: List<String>,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var copiedNotice by remember(numbers) { mutableStateOf(false) }
    val sortedNumbers = remember(numbers) { numbers.sorted() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "$title (${sortedNumbers.size})",
                fontWeight = FontWeight.Bold,
                color = accentColor,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (sortedNumbers.isEmpty()) {
                    Text(
                        text = "لا توجد أرقام ضمن هذه القائمة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .testTag("vip_delta_numbers_list"),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(sortedNumbers, key = { it }) { num ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accentColor.copy(alpha = 0.10f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = num,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            context.copyPlainTextToClipboard(sortedNumbers.joinToString("\n"))
                            copiedNotice = true
                        },
                        modifier = Modifier.testTag("vip_delta_numbers_copy_button"),
                    ) {
                        Icon(
                            imageVector = if (copiedNotice) Icons.Filled.Check else AppIcons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(if (copiedNotice) "  تم النسخ" else "  نسخ القائمة (${sortedNumbers.size})")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("إغلاق") }
        },
    )
}

