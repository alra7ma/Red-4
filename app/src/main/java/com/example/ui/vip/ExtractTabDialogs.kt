package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.example.ui.icons.AppIcons
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.TimeFormatter
import com.example.vip.VipArchivedRun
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
            text = { Text("سيتم مسح جميع جولات الفرز المحفوظة في أرشيف $activeSourceTitle. هل تريد المتابعة؟") },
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
            text = { Text("تنبيه أخير: لا يمكن التراجع بعد حذف أرشيف جولات الفرز لـ $activeSourceTitle نهائياً. هل أنت متأكد؟") },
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExtractArchiveRunCard(
    run: VipArchivedRun,
    isCurrent: Boolean,
    isFirstAfterIncrease: Boolean,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val hasGroup1 = run.group1Count > 0
    val group1Start = VipColors.GeminiSapphire.copy(alpha = 0.16f)
    val group1End = VipColors.GeminiViolet.copy(alpha = 0.18f)
    val group1GradientBrush = remember(group1Start, group1End) {
        Brush.horizontalGradient(
            colors = listOf(group1Start, group1End),
        )
    }
    val cardTitleColor = MaterialTheme.colorScheme.onSurface
    val cardMetaColor = MaterialTheme.colorScheme.onSurfaceVariant
    val autoBadgeBg = SignalAmber.copy(alpha = 0.16f)
    val autoBadgeFg = SignalAmber
    val firstAfterIncreaseBadgeBg = VipColors.GeminiSapphire.copy(alpha = 0.16f)
    val firstAfterIncreaseBadgeFg = VipColors.GeminiSapphire
    val currentBadgeBg = SignalEmerald.copy(alpha = 0.16f)
    val currentBadgeFg = SignalEmerald
    val deleteTint = MaterialTheme.colorScheme.error
    Card(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vip_archive_card_${run.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (hasGroup1) Color.Transparent else MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(
            width = if (isCurrent) 2.dp else 1.dp,
            color = when {
                isCurrent -> MaterialTheme.colorScheme.primary
                hasGroup1 -> VipColors.GeminiSapphire.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (hasGroup1) Modifier.background(brush = group1GradientBrush) else Modifier,
                )
                .padding(12.dp),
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
                        color = cardTitleColor,
                    )
                    if (isFirstAfterIncrease) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = firstAfterIncreaseBadgeBg,
                            modifier = Modifier.testTag("vip_archive_first_after_increase_${run.id}"),
                        ) {
                            Text(
                                text = "أول فرز بعد الزيادة",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = firstAfterIncreaseBadgeFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (run.isAutoSnapshot) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = autoBadgeBg,
                        ) {
                            Text(
                                text = "تلقائي عند القفزة",
                                style = MaterialTheme.typography.labelSmall,
                                color = autoBadgeFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (isCurrent) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = currentBadgeBg,
                        ) {
                            Text(
                                text = "معروض الآن",
                                style = MaterialTheme.typography.labelSmall,
                                color = currentBadgeFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("vip_archive_delete_${run.id}"),
                ) {
                    Icon(
                        imageVector = AppIcons.Filled.DeleteOutline,
                        contentDescription = "حذف الجولة",
                        tint = deleteTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = "الفريد: ${run.uniqueCount} • المقبول: ${run.acceptedCount}",
                style = MaterialTheme.typography.labelSmall,
                color = cardMetaColor,
            )
            if (hasGroup1) {
                Text(
                    text = "هذه الجولة تحتوي على ${run.group1Count} رقم من المجموعة 1",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
