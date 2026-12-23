package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.ui.icons.AppIcons
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.TimeFormatter
import com.example.vip.AnalyzedNumber

private enum class AddedDiffFilter {
    ALL,
    ACCEPTED,
    REJECTED,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddedAfterSurgeNumbersDialog(
    items: List<AnalyzedNumber>,
    baselineRunTimestampMs: Long?,
    baselineRunTitle: String?,
    previousRunHasAllUnique: Boolean,
    starredNumbers: Set<String>,
    onToggleStar: (AnalyzedNumber) -> Unit,
    onCopy: (String) -> Unit,
    onReserveNumber: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var activeFilter by remember { mutableStateOf(AddedDiffFilter.ALL) }
    val acceptedCount = remember(items) { items.count { it.isAccepted } }
    val rejectedCount = remember(items) { items.size - acceptedCount }
    val displayedItems = remember(items, activeFilter) {
        when (activeFilter) {
            AddedDiffFilter.ALL -> items
            AddedDiffFilter.ACCEPTED -> items.filter { it.isAccepted }
            AddedDiffFilter.REJECTED -> items.filterNot { it.isAccepted }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOff,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
                .heightIn(max = 680.dp)
                .testTag("added_after_surge_dialog"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, VipColors.GeminiSapphire.copy(alpha = 0.35f)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VipColors.GeminiSapphire.copy(alpha = 0.14f),
                        ) {
                            Icon(
                                imageVector = AppIcons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = VipColors.GeminiSapphire,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(20.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "الأرقام الزائدة عن الجولة السابقة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            val subtitle = if (baselineRunTimestampMs != null) {
                                "مقارنة مع: ${baselineRunTitle ?: "الجولة السابقة"} • ${TimeFormatter.formatDateTime12h(baselineRunTimestampMs)}"
                            } else {
                                "لا توجد جولة سابقة محفوظة للمقارنة"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("added_after_surge_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق نافذة الأرقام الزائدة",
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                if (baselineRunTimestampMs != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = activeFilter == AddedDiffFilter.ALL,
                                onClick = { activeFilter = AddedDiffFilter.ALL },
                                label = {
                                    Text(
                                        text = "الكل (${items.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("added_after_surge_filter_all"),
                            )
                            FilterChip(
                                selected = activeFilter == AddedDiffFilter.ACCEPTED,
                                onClick = { activeFilter = AddedDiffFilter.ACCEPTED },
                                label = {
                                    Text(
                                        text = "مقبولة ($acceptedCount)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeFilter == AddedDiffFilter.ACCEPTED) {
                                            SignalEmerald
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("added_after_surge_filter_accepted"),
                            )
                            FilterChip(
                                selected = activeFilter == AddedDiffFilter.REJECTED,
                                onClick = { activeFilter = AddedDiffFilter.REJECTED },
                                label = {
                                    Text(
                                        text = "غير مقبولة ($rejectedCount)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeFilter == AddedDiffFilter.REJECTED) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("added_after_surge_filter_rejected"),
                            )
                        }

                        if (!previousRunHasAllUnique) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = SignalAmber.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "تنبيه: الجولة السابقة محفوظة بالأرقام المقبولة فقط، لذا قد تظهر بعض الأرقام غير المقبولة القديمة ضمن القائمة.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                when {
                    baselineRunTimestampMs == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "لا توجد جولة سابقة محفوظة للمقارنة معها.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    displayedItems.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (items.isEmpty()) {
                                    "لا توجد أرقام زائدة مقارنة بالجولة السابقة."
                                } else {
                                    "لا توجد أرقام في هذا التصنيف."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = displayedItems,
                                key = { "added_diff_${it.number}" },
                            ) { item ->
                                AnalyzedNumberCard(
                                    item = item,
                                    isNewDrop = true,
                                    isStarred = item.number in starredNumbers,
                                    onToggleStar = { onToggleStar(item) },
                                    onCopy = { onCopy(item.number) },
                                    onReserve = { onReserveNumber(item.number) },
                                    cardTagPrefix = "added_diff",
                                    showStatusBadge = true,
                                )
                            }
                            item(key = "added_diff_bottom_spacer") {
                                Spacer(modifier = Modifier.size(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
