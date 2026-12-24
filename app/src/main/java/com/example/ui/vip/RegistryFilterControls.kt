package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalEmerald

@Composable
internal fun RegistryUnifiedFilterBox(
    isFirstRunAfterIncrease: Boolean,
    activeMode: RegistryFilterMode,
    allNumbersCount: Int,
    allNewNumbersCount: Int,
    allAcceptedCount: Int,
    newAcceptedCount: Int,
    onSelectMode: (RegistryFilterMode) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registry_first_run_scope_row"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isFirstRunAfterIncrease) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterSegmentButton(
                        label = "كل الأرقام",
                        count = allNumbersCount,
                        selected = activeMode == RegistryFilterMode.ALL_NUMBERS,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedBorderColor = MaterialTheme.colorScheme.secondary,
                        tag = "registry_filter_all_numbers",
                        onClick = { onSelectMode(RegistryFilterMode.ALL_NUMBERS) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterSegmentButton(
                        label = "كل الأرقام الجديدة",
                        count = allNewNumbersCount,
                        selected = activeMode == RegistryFilterMode.ALL_NEW_NUMBERS,
                        selectedContainerColor = VipColors.GeminiSapphire.copy(alpha = 0.18f),
                        selectedContentColor = VipColors.GeminiSapphire,
                        selectedBorderColor = VipColors.GeminiSapphire,
                        tag = "registry_filter_all_new_numbers",
                        onClick = { onSelectMode(RegistryFilterMode.ALL_NEW_NUMBERS) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterSegmentButton(
                        label = "كل الأرقام المقبولة",
                        count = allAcceptedCount,
                        selected = activeMode == RegistryFilterMode.ALL_ACCEPTED,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedBorderColor = MaterialTheme.colorScheme.primary,
                        tag = "registry_filter_all_accepted",
                        onClick = { onSelectMode(RegistryFilterMode.ALL_ACCEPTED) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterSegmentButton(
                        label = "الأرقام الجديدة المقبولة",
                        count = newAcceptedCount,
                        selected = activeMode == RegistryFilterMode.NEW_ACCEPTED,
                        selectedContainerColor = SignalEmerald.copy(alpha = 0.18f),
                        selectedContentColor = SignalEmerald,
                        selectedBorderColor = SignalEmerald,
                        tag = "registry_filter_new_only",
                        onClick = { onSelectMode(RegistryFilterMode.NEW_ACCEPTED) },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterSegmentButton(
                        label = "كل الأرقام",
                        count = allNumbersCount,
                        selected = activeMode == RegistryFilterMode.ALL_NUMBERS,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedBorderColor = MaterialTheme.colorScheme.secondary,
                        tag = "registry_filter_all_numbers",
                        onClick = { onSelectMode(RegistryFilterMode.ALL_NUMBERS) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterSegmentButton(
                        label = "الأرقام المقبولة فقط",
                        count = allAcceptedCount,
                        selected = activeMode == RegistryFilterMode.ALL_ACCEPTED,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedBorderColor = MaterialTheme.colorScheme.primary,
                        tag = "registry_filter_all_accepted",
                        onClick = { onSelectMode(RegistryFilterMode.ALL_ACCEPTED) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSegmentButton(
    label: String,
    count: Int,
    selected: Boolean,
    selectedContainerColor: Color,
    selectedContentColor: Color,
    selectedBorderColor: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) selectedContainerColor else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        border = if (selected) {
            BorderStroke(1.3.dp, selectedBorderColor)
        } else {
            BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        },
        modifier = modifier
            .heightIn(min = 50.dp)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                color = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) {
                    selectedContentColor.copy(alpha = 0.9f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                },
            )
        }
    }
}

@Composable
internal fun RegistrySortOrderBar(
    selectedOrder: RegistrySortOrder,
    onSelectOrder: (RegistrySortOrder) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registry_sort_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RegistrySortOrder.entries.forEach { order ->
                val selected = order == selectedOrder
                val (selBg, selFg, selBorder) = when (order) {
                    RegistrySortOrder.ASCENDING -> Triple(
                        VipColors.GeminiSapphire.copy(alpha = 0.16f),
                        VipColors.GeminiSapphire,
                        VipColors.GeminiSapphire,
                    )
                    RegistrySortOrder.ACCEPTED_FIRST -> Triple(
                        SignalEmerald.copy(alpha = 0.16f),
                        SignalEmerald,
                        SignalEmerald,
                    )
                    RegistrySortOrder.REJECTED_FIRST -> Triple(
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.error,
                        MaterialTheme.colorScheme.error,
                    )
                }
                Surface(
                    onClick = { onSelectOrder(order) },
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
                        .testTag("registry_sort_${order.name}"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = order.label,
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

@Composable
internal fun RegistryVodafoneSearchBar(
    query: String,
    displayedCount: Int,
    searchMode: RegistrySearchMode,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onModeChange: (RegistrySearchMode) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("registry_search_bar"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Right side (RTL start): numeric input + live count pill + left-shifted clear button
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .padding(start = 12.dp, end = 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = "اكتب رقم",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Search,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("registry_search_input"),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .padding(end = if (query.isNotEmpty()) 0.dp else 8.dp)
                            .semantics {
                                contentDescription = "إجمالي الأرقام المعروضة: $displayedCount"
                            }
                            .testTag("registry_displayed_count_badge"),
                    ) {
                        Text(
                            text = "$displayedCount",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                    if (query.isNotEmpty()) {
                        // Keep full 48dp IconButton touch target while shifting the X glyph
                        // visually closer to the vertical divider on the left (RTL end).
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier.testTag("registry_search_clear"),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "مسح البحث",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Thin vertical divider separating input and mode dropdown
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                )

                // Left side (RTL end): mode dropdown matching Vodafone's UI
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topEnd = 0.dp, bottomEnd = 0.dp, topStart = 12.dp, bottomStart = 12.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { menuExpanded = true }
                            .padding(horizontal = 12.dp)
                            .testTag("registry_search_mode_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = searchMode.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = if (menuExpanded) AppIcons.Filled.ExpandLess else AppIcons.Filled.ExpandMore,
                            contentDescription = "تغيير طريقة البحث",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.testTag("registry_search_mode_menu"),
                    ) {
                        RegistrySearchMode.entries.forEach { mode ->
                            val selected = mode == searchMode
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                                onClick = {
                                    onModeChange(mode)
                                    menuExpanded = false
                                },
                                modifier = Modifier.testTag("registry_search_mode_${mode.name}"),
                            )
                        }
                    }
                }
            }
        }
    }
}
