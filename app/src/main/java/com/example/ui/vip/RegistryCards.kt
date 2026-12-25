package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalOledProMode
import com.example.ui.theme.SignalEmerald
import com.example.vip.AcceptanceStatus
import com.example.vip.AnalyzedNumber
import com.example.vip.ClassificationGroup

@Composable
internal fun EmptyRegistryNotice() {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "لا توجد أرقام مطابقة.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnalyzedNumberCard(
    item: AnalyzedNumber,
    isNewDrop: Boolean,
    isStarred: Boolean,
    onToggleStar: () -> Unit,
    onCopy: () -> Unit,
    onReserve: (() -> Unit)? = null,
    showReserveButton: Boolean = onReserve != null,
    cardTagPrefix: String = "registry",
    showStatusBadge: Boolean = false,
    highlightedDigitIndices: Set<Int> = emptySet(),
    hideAllActions: Boolean = false,
) {
    val palette = VipColors.statusPalette(item.acceptanceStatus)
    val isOled = LocalOledProMode.current
    val isGroup1 = item.primaryGroup == ClassificationGroup.GROUP_1
    val isDual = item.acceptanceStatus == AcceptanceStatus.ACCEPTED_DUAL
    val isRejected = item.acceptanceStatus == AcceptanceStatus.REJECTED
    val borderAccent = if (isRejected) palette.content else SignalEmerald
    val cardBorder = when {
        isRejected -> BorderStroke(1.3.dp, borderAccent.copy(alpha = 0.72f))
        isNewDrop -> BorderStroke(1.3.dp, SignalEmerald.copy(alpha = 0.85f))
        isOled && isGroup1 -> BorderStroke(1.3.dp, SignalEmerald.copy(alpha = 0.78f))
        else -> BorderStroke(1.2.dp, SignalEmerald.copy(alpha = 0.62f))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${cardTagPrefix}_card_${item.number}"),
        shape = MaterialTheme.shapes.medium,
        border = cardBorder,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(borderAccent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 5.dp, end = 2.dp, top = 5.dp, bottom = 5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (hideAllActions) {
                    VisualNumberAnatomyRow(
                        item = item,
                        compact = true,
                        highlightedDigitIndices = highlightedDigitIndices,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VisualNumberAnatomyRow(
                            item = item,
                            compact = true,
                            highlightedDigitIndices = highlightedDigitIndices,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            if (showReserveButton && onReserve != null) {
                                ReserveNumberChipButton(
                                    number = item.number,
                                    onClick = onReserve,
                                    tag = "${cardTagPrefix}_reserve_${item.number}",
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClick = onToggleStar)
                                    .testTag("${cardTagPrefix}_star_${item.number}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isStarred) Icons.Filled.Star else AppIcons.Filled.StarBorder,
                                    contentDescription = if (isStarred) "إزالة من الخزنة ${item.number}" else "حفظ في الخزنة ${item.number}",
                                    tint = if (isStarred) VipColors.starGold() else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClick = onCopy)
                                    .testTag("${cardTagPrefix}_copy_${item.number}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.Filled.ContentCopy,
                                    contentDescription = "نسخ ${item.number}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    if (isGroup1 || isDual || isNewDrop) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 4.dp),
                        ) {
                            if (isGroup1) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = VipColors.GeminiSapphire.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "المجموعة 1",
                                        color = VipColors.GeminiSapphire,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            if (isDual) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SignalEmerald.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "مرجعي ونمطي معاً",
                                        color = SignalEmerald,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            if (isNewDrop) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = SignalEmerald.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "جديد الآن",
                                        color = SignalEmerald,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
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
internal fun ReserveNumberChipButton(
    number: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "حجز $number" }
            .padding(horizontal = 1.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        ) {
            Text(
                text = "حجز",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
internal fun RegistryAcceptedDisplayBar(
    selectedMode: RegistryAcceptedDisplayMode,
    onSelectMode: (RegistryAcceptedDisplayMode) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registry_accepted_display_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RegistryAcceptedDisplayMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val (selBg, selFg, selBorder) = when (mode) {
                    RegistryAcceptedDisplayMode.BY_GROUP -> Triple(
                        SignalEmerald.copy(alpha = 0.16f),
                        SignalEmerald,
                        SignalEmerald,
                    )
                    RegistryAcceptedDisplayMode.LIST -> Triple(
                        VipColors.GeminiSapphire.copy(alpha = 0.16f),
                        VipColors.GeminiSapphire,
                        VipColors.GeminiSapphire,
                    )
                }
                Surface(
                    onClick = { onSelectMode(mode) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) selBg else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                    border = if (selected) {
                        BorderStroke(1.25.dp, selBorder)
                    } else {
                        BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("registry_accepted_display_${mode.name}"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (selected) selFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
