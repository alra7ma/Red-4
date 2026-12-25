package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import com.example.ui.icons.AppIcons
import com.example.ui.theme.GeminiViolet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.TimeFormatter
import com.example.vip.VipArchivedRun
import com.example.vip.VipExtractionEnhancements
import com.example.vip.VipRunDeltaSummary
import com.example.vip.vipSourceDisplayTitle

@Composable
internal fun ExtractArchiveConfirmDialogs(
    pendingDeleteRun: VipArchivedRun?,
    firstRunIdsAfterIncrease: Set<String>,
    deleteRunConfirmStep: Int,
    clearArchiveConfirmStep: Int,
    targetUrl: String,
    onDismissDeleteRun: () -> Unit,
    onAdvanceDeleteRunStep: () -> Unit,
    onConfirmDeleteRun: (String) -> Unit,
    onDismissClearArchive: () -> Unit,
    onAdvanceClearArchiveStep: () -> Unit,
    onConfirmClearArchive: () -> Unit,
) {
    pendingDeleteRun?.let { targetRun ->
        val isFirstAfterIncrease = targetRun.isFirstAfterIncrease ||
            targetRun.id in firstRunIdsAfterIncrease
        if (isFirstAfterIncrease && deleteRunConfirmStep == 1) {
            AlertDialog(
                onDismissRequest = onDismissDeleteRun,
                title = { Text("حذف أول جولة بعد الزيادة (1/2)", fontWeight = FontWeight.Bold) },
                text = { Text("هذه أول جولة فرز بعد الزيادة، وحذفها سيؤثر على مقارنة الأرقام الجديدة. هل تريد المتابعة؟") },
                confirmButton = {
                    Button(
                        onClick = onAdvanceDeleteRunStep,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("vip_archive_delete_step1_confirm"),
                    ) {
                        Text("متابعة")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissDeleteRun) {
                        Text("إلغاء")
                    }
                },
            )
        } else {
            val isSecondStepForFirstRun = isFirstAfterIncrease && deleteRunConfirmStep >= 2
            AlertDialog(
                onDismissRequest = onDismissDeleteRun,
                title = {
                    Text(
                        text = if (isSecondStepForFirstRun) {
                            "تأكيد نهائي للحذف (2/2)"
                        } else {
                            "حذف الجولة نهائياً"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Text(
                        text = if (isSecondStepForFirstRun) {
                            "تنبيه أخير: لا يمكن التراجع عن حذف أول جولة بعد الزيادة. هل أنت متأكد؟"
                        } else {
                            "هل تريد الحذف نهائياً؟"
                        },
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirmDeleteRun(targetRun.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("vip_archive_delete_final_confirm"),
                    ) {
                        Text("حذف نهائي")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissDeleteRun) {
                        Text("إلغاء")
                    }
                },
            )
        }
    }

    if (clearArchiveConfirmStep == 1) {
        val activeSourceTitle = vipSourceDisplayTitle(targetUrl)
        AlertDialog(
            onDismissRequest = onDismissClearArchive,
            title = { Text("مسح أرشيف $activeSourceTitle (1/2)", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم مسح جميع الجولات غير المثبّتة من أرشيف $activeSourceTitle (تبقى الجولات المثبّتة محفوظة). هل تريد المتابعة؟") },
            confirmButton = {
                Button(
                    onClick = onAdvanceClearArchiveStep,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("vip_clear_archive_step1_confirm"),
                ) {
                    Text("متابعة")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearArchive) {
                    Text("إلغاء")
                }
            },
        )
    } else if (clearArchiveConfirmStep == 2) {
        val activeSourceTitle = vipSourceDisplayTitle(targetUrl)
        AlertDialog(
            onDismissRequest = onDismissClearArchive,
            title = { Text("تأكيد نهائي لمسح الأرشيف (2/2)", fontWeight = FontWeight.Bold) },
            text = { Text("تنبيه أخير: لا يمكن التراجع بعد حذف الجولات غير المثبّتة لـ $activeSourceTitle نهائياً. ستبقى الجولات المثبّتة محمية. هل أنت متأكد؟") },
            confirmButton = {
                Button(
                    onClick = onConfirmClearArchive,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("vip_clear_archive_step2_confirm"),
                ) {
                    Text("مسح الكل")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearArchive) {
                    Text("إلغاء")
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExtractArchiveTotalsCard(
    mergedRun: VipArchivedRun,
    isMergedCurrent: Boolean,
    sparklineValues: List<Int> = emptyList(),
    onClick: () -> Unit,
) {
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
    val totalsGradientBrush = remember(primaryContainer, secondaryContainer) {
        Brush.horizontalGradient(
            colors = listOf(primaryContainer, secondaryContainer),
        )
    }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vip_archive_totals_card"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(
            width = if (isMergedCurrent) 2.dp else 1.dp,
            color = if (isMergedCurrent) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(brush = totalsGradientBrush)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "مجموع كل الجولات",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (isMergedCurrent) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SignalEmerald.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "معروض الآن",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalEmerald,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "الفريد: ${mergedRun.uniqueCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "المقبول: ${mergedRun.acceptedCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (sparklineValues.size >= 2) {
                AcceptedTrendSparkline(
                    values = sparklineValues,
                    lineColor = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun ExtractArchiveRunCard(
    run: VipArchivedRun,
    isCurrent: Boolean,
    isFirstAfterIncrease: Boolean,
    deltaSummary: VipRunDeltaSummary? = null,
    isSelectedForCompare: Boolean = false,
    onOpen: () -> Unit,
    onLongPressCompare: () -> Unit = {},
    onTogglePin: () -> Unit = {},
    onEditNoteAndTag: () -> Unit = {},
    onClickAdded: (List<String>) -> Unit = {},
    onClickRemoved: (List<String>) -> Unit = {},
    onRequestDelete: () -> Unit,
) {
    val hasGroup1 = run.group1Count > 0
    val quality = remember(run.uniqueCount, run.acceptedCount) {
        VipExtractionEnhancements.computeRunQuality(run)
    }
    val group1GradientBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(VipColors.GeminiSapphire.copy(alpha = 0.16f), VipColors.GeminiViolet.copy(alpha = 0.18f)),
        )
    }
    val cardBorderColor = when {
        isSelectedForCompare -> GeminiViolet
        isCurrent -> MaterialTheme.colorScheme.primary
        run.isPinned -> SignalAmber.copy(alpha = 0.72f)
        hasGroup1 -> VipColors.GeminiSapphire.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongPressCompare,
            )
            .testTag("vip_archive_card_${run.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (hasGroup1) Color.Transparent else MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(
            width = if (isCurrent || isSelectedForCompare || run.isPinned) 2.dp else 1.dp,
            color = cardBorderColor,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (hasGroup1) Modifier.background(brush = group1GradientBrush) else Modifier)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "${TimeFormatter.formatArabicDayLabelOrMonth(run.timestampMs)} • ${TimeFormatter.formatTime12h(run.timestampMs)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (run.isPinned) {
                        Surface(shape = RoundedCornerShape(6.dp), color = SignalAmber.copy(alpha = 0.18f)) {
                            Text(
                                text = "مثبّتة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SignalAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isSelectedForCompare) {
                        Surface(shape = RoundedCornerShape(6.dp), color = GeminiViolet.copy(alpha = 0.18f)) {
                            Text(
                                text = "محدّدة للمقارنة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = GeminiViolet,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (quality != null && quality.isHighQuality) {
                        Surface(shape = RoundedCornerShape(6.dp), color = SignalEmerald.copy(alpha = 0.14f)) {
                            Text(
                                text = "${quality.label} • ${quality.acceptancePercent}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = SignalEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isFirstAfterIncrease) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = VipColors.GeminiSapphire.copy(alpha = 0.16f),
                            modifier = Modifier.testTag("vip_archive_first_after_increase_${run.id}"),
                        ) {
                            Text(
                                text = "أول فرز بعد الزيادة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = VipColors.GeminiSapphire,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (run.isAutoSnapshot) {
                        Surface(shape = RoundedCornerShape(6.dp), color = SignalAmber.copy(alpha = 0.16f)) {
                            Text(
                                text = "تلقائي عند القفزة",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isCurrent) {
                        Surface(shape = RoundedCornerShape(6.dp), color = SignalEmerald.copy(alpha = 0.16f)) {
                            Text(
                                text = "معروض الآن",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (run.tag.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(
                                text = run.tag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            Text(
                text = "الفريد: ${run.uniqueCount} • المقبول: ${run.acceptedCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (deltaSummary != null && deltaSummary.hasBaseline && (deltaSummary.addedCount > 0 || deltaSummary.removedCount > 0)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (deltaSummary.addedCount > 0) {
                        Surface(
                            onClick = { onClickAdded(deltaSummary.addedNumbers) },
                            shape = RoundedCornerShape(6.dp),
                            color = SignalEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("vip_archive_delta_added_${run.id}"),
                        ) {
                            Text(
                                text = "+${deltaSummary.addedCount} جديدة",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = SignalEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                            )
                        }
                    }
                    if (deltaSummary.removedCount > 0) {
                        Surface(
                            onClick = { onClickRemoved(deltaSummary.removedNumbers) },
                            shape = RoundedCornerShape(6.dp),
                            color = SignalAmber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("vip_archive_delta_removed_${run.id}"),
                        ) {
                            Text(
                                text = "-${deltaSummary.removedCount} اختفت",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = SignalAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                            )
                        }
                    }
                }
            }
            if (run.note.isNotBlank()) {
                Text(
                    text = run.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                )
            }
            if (hasGroup1) {
                Text(
                    text = "هذه الجولة تحتوي على ${run.group1Count} رقم من المجموعة 1",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onTogglePin, modifier = Modifier.testTag("vip_archive_pin_${run.id}")) {
                    Icon(
                        imageVector = if (run.isPinned) Icons.Filled.Star else AppIcons.Filled.StarBorder,
                        contentDescription = if (run.isPinned) "إلغاء تثبيت الجولة" else "تثبيت الجولة",
                        tint = if (run.isPinned) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onEditNoteAndTag, modifier = Modifier.testTag("vip_archive_note_${run.id}")) {
                    Icon(
                        imageVector = AppIcons.Filled.Flag,
                        contentDescription = "ملاحظة ووسم الجولة",
                        tint = if (run.note.isNotBlank() || run.tag.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onLongPressCompare, modifier = Modifier.testTag("vip_archive_compare_${run.id}")) {
                    Icon(
                        imageVector = if (isSelectedForCompare) Icons.Filled.Check else AppIcons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = "مقارنة مع جولة أخرى",
                        tint = if (isSelectedForCompare) GeminiViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (!run.isPinned) {
                    IconButton(onClick = onRequestDelete, modifier = Modifier.testTag("vip_archive_delete_${run.id}")) {
                        Icon(
                            imageVector = AppIcons.Filled.DeleteOutline,
                            contentDescription = "حذف الجولة",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
