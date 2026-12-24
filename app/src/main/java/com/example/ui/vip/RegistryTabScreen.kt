package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.util.TimeFormatter
import com.example.util.copyPlainTextToClipboard
import com.example.vip.AnalyzedNumber
import com.example.vip.VipAnalysisResult

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

enum class RegistryFilterMode {
    ALL_NUMBERS,
    ALL_NEW_NUMBERS,
    ALL_ACCEPTED,
    NEW_ACCEPTED,
}

enum class RegistrySortOrder(val label: String) {
    ASCENDING("تصاعدي"),
    ACCEPTED_FIRST("المقبول أولاً"),
    REJECTED_FIRST("المرفوض أولاً"),
}

enum class RegistrySearchMode(val label: String) {
    CONTAINS("الرقم يشمل"),
    STARTS_WITH("الرقم يبدأ بـ"),
    ENDS_WITH("الرقم ينتهي بـ"),
}

internal fun isRegistryItemAccepted(item: AnalyzedNumber): Boolean =
    item.isAccepted && item.primaryRule != null

internal fun sortRegistryNumbers(
    items: List<AnalyzedNumber>,
    sortOrder: RegistrySortOrder,
): List<AnalyzedNumber> = when (sortOrder) {
    RegistrySortOrder.ASCENDING -> items.sortedBy { it.number }
    RegistrySortOrder.ACCEPTED_FIRST -> items.sortedWith(
        compareByDescending<AnalyzedNumber> { isRegistryItemAccepted(it) }
            .thenBy { it.number },
    )
    RegistrySortOrder.REJECTED_FIRST -> items.sortedWith(
        compareBy<AnalyzedNumber> { isRegistryItemAccepted(it) }
            .thenBy { it.number },
    )
}

internal fun normalizeRegistrySearchDigits(raw: String): String {
    if (raw.isEmpty()) return ""
    val sb = StringBuilder(raw.length.coerceAtMost(11))
    for (ch in raw) {
        val normalized = when (ch) {
            in '0'..'9' -> ch
            in '٠'..'٩' -> ('0' + (ch - '٠'))
            in '۰'..'۹' -> ('0' + (ch - '۰'))
            else -> continue
        }
        sb.append(normalized)
        if (sb.length >= 11) break
    }
    return sb.toString()
}

internal fun matchesRegistrySearch(
    phoneNumber: String,
    query: String,
    mode: RegistrySearchMode,
): Boolean {
    val cleanQuery = normalizeRegistrySearchDigits(query)
    if (cleanQuery.isEmpty()) return true
    return when (mode) {
        RegistrySearchMode.CONTAINS -> phoneNumber.contains(cleanQuery)
        RegistrySearchMode.STARTS_WITH -> phoneNumber.startsWith(cleanQuery)
        RegistrySearchMode.ENDS_WITH -> phoneNumber.endsWith(cleanQuery)
    }
}

private val REGISTRY_UNIFIED_COMPARATOR =
    compareByDescending<AnalyzedNumber> { isRegistryItemAccepted(it) }
        .thenBy { if (isRegistryItemAccepted(it)) it.primaryGroup.ordinal else Int.MAX_VALUE }
        .thenBy { it.number }

@Composable
fun RegistryTabScreen(
    analysisResult: VipAnalysisResult?,
    newlyArrivedNumbers: Set<String> = emptySet(),
    baselineRunTimestampMs: Long? = null,
    baselineRunTitle: String? = null,
    isFirstRunAfterIncrease: Boolean = false,
    allAddedAfterIncreaseNumbers: Set<String> = emptySet(),
    previousRunHasAllUnique: Boolean = true,
    starredNumbers: Set<String> = emptySet(),
    onToggleStar: (AnalyzedNumber) -> Unit = {},
    onAddAllToVault: (List<AnalyzedNumber>) -> Unit = {},
    onReserveNumber: (String) -> Unit = {},
    onCopied: (String) -> Unit = {},
) {
    if (analysisResult == null || analysisResult.analyzedNumbers.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = AppIcons.AutoMirrored.Filled.ListAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = "لا توجد أرقام محللة بعد",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "ابدأ الفرز من تبويب الاستخراج أولاً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    val context = LocalContext.current

    var activeMode by remember { mutableStateOf(RegistryFilterMode.ALL_ACCEPTED) }
    var sortOrder by remember { mutableStateOf(RegistrySortOrder.ACCEPTED_FIRST) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(RegistrySearchMode.CONTAINS) }

    LaunchedEffect(isFirstRunAfterIncrease) {
        if (!isFirstRunAfterIncrease &&
            (activeMode == RegistryFilterMode.ALL_NEW_NUMBERS || activeMode == RegistryFilterMode.NEW_ACCEPTED)
        ) {
            activeMode = RegistryFilterMode.ALL_ACCEPTED
        }
    }

    val allNumbersSorted = remember(analysisResult.analyzedNumbers, sortOrder) {
        sortRegistryNumbers(analysisResult.analyzedNumbers, sortOrder)
    }

    val allAcceptedSorted = remember(analysisResult.analyzedNumbers) {
        analysisResult.analyzedNumbers
            .asSequence()
            .filter { isRegistryItemAccepted(it) }
            .sortedWith(REGISTRY_UNIFIED_COMPARATOR)
            .toList()
    }

    val allNewNumbersSorted = remember(analysisResult.analyzedNumbers, allAddedAfterIncreaseNumbers, sortOrder) {
        if (allAddedAfterIncreaseNumbers.isEmpty()) {
            emptyList()
        } else {
            sortRegistryNumbers(
                items = analysisResult.analyzedNumbers.filter { it.number in allAddedAfterIncreaseNumbers },
                sortOrder = sortOrder,
            )
        }
    }

    val newAcceptedSorted = remember(allAcceptedSorted, newlyArrivedNumbers) {
        if (newlyArrivedNumbers.isEmpty()) {
            emptyList()
        } else {
            allAcceptedSorted.filter { it.number in newlyArrivedNumbers }
        }
    }

    val baseDisplayed = when (activeMode) {
        RegistryFilterMode.ALL_NUMBERS -> allNumbersSorted
        RegistryFilterMode.ALL_NEW_NUMBERS -> allNewNumbersSorted
        RegistryFilterMode.ALL_ACCEPTED -> allAcceptedSorted
        RegistryFilterMode.NEW_ACCEPTED -> newAcceptedSorted
    }

    val displayedItems = remember(baseDisplayed, searchQuery, searchMode) {
        if (searchQuery.isBlank()) {
            baseDisplayed
        } else {
            baseDisplayed.filter { matchesRegistrySearch(it.number, searchQuery, searchMode) }
        }
    }

    val showStatusBadge = activeMode == RegistryFilterMode.ALL_NUMBERS ||
        activeMode == RegistryFilterMode.ALL_NEW_NUMBERS

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "registry_unified_filter_box") {
                RegistryUnifiedFilterBox(
                    isFirstRunAfterIncrease = isFirstRunAfterIncrease,
                    activeMode = activeMode,
                    allNumbersCount = allNumbersSorted.size,
                    allNewNumbersCount = allNewNumbersSorted.size,
                    allAcceptedCount = allAcceptedSorted.size,
                    newAcceptedCount = newAcceptedSorted.size,
                    onSelectMode = { activeMode = it },
                )
            }

            item(key = "registry_search_bar_item") {
                RegistryVodafoneSearchBar(
                    query = searchQuery,
                    displayedCount = displayedItems.size,
                    searchMode = searchMode,
                    onQueryChange = { searchQuery = normalizeRegistrySearchDigits(it) },
                    onClear = { searchQuery = "" },
                    onModeChange = { searchMode = it },
                )
            }

            if (showStatusBadge) {
                item(key = "registry_sort_bar_item") {
                    RegistrySortOrderBar(
                        selectedOrder = sortOrder,
                        onSelectOrder = { sortOrder = it },
                    )
                }
            }

            if (isFirstRunAfterIncrease &&
                activeMode == RegistryFilterMode.ALL_NEW_NUMBERS &&
                !previousRunHasAllUnique
            ) {
                item(key = "registry_legacy_archive_warning") {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = SignalAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("registry_legacy_archive_warning"),
                    ) {
                        Text(
                            text = "تنبيه: الجولة السابقة محفوظة بالأرقام المقبولة فقط، لذا قد تظهر بعض الأرقام المرفوضة القديمة ضمن القائمة.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            if (allAcceptedSorted.any { it.number !in starredNumbers }) {
                item(key = "registry_add_all_to_vault") {
                    FilledTonalButton(
                        onClick = { onAddAllToVault(allAcceptedSorted) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("registry_add_all_to_vault_button"),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = AppIcons.Filled.Bookmarks,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "وضع جميع الأرقام المقبولة في الخزنة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (isFirstRunAfterIncrease && newlyArrivedNumbers.isNotEmpty()) {
                val isNewMode = activeMode == RegistryFilterMode.NEW_ACCEPTED
                item(key = "registry_new_drop_banner") {
                    Surface(
                        onClick = {
                            activeMode = if (isNewMode) {
                                RegistryFilterMode.ALL_ACCEPTED
                            } else {
                                RegistryFilterMode.NEW_ACCEPTED
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isNewMode) {
                            SignalEmerald.copy(alpha = 0.22f)
                        } else {
                            SignalEmerald.copy(alpha = 0.14f)
                        },
                        border = BorderStroke(
                            width = if (isNewMode) 1.6.dp else 1.dp,
                            color = SignalEmerald.copy(alpha = if (isNewMode) 0.85f else 0.55f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("registry_new_drop_radar_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = AppIcons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = SignalEmerald,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(
                                        text = "رادار الوافدات: +${newlyArrivedNumbers.size} رقم جديد الآن",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = SignalEmerald,
                                    )
                                    val sinceText = baselineRunTimestampMs?.let {
                                        "${baselineRunTitle ?: "الجولة السابقة"} • ${TimeFormatter.formatDateTime12h(it)}"
                                    } ?: (baselineRunTitle ?: "مقارنة مع آخر جولة محفوظة")
                                    Text(
                                        text = sinceText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = if (isNewMode) "عرض المقبولة" else "عرض الجديدة",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SignalEmerald,
                            )
                        }
                    }
                }
            }

            if (displayedItems.isEmpty()) {
                item(key = "registry_empty_state") {
                    when {
                        searchQuery.isNotBlank() -> {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("registry_search_empty"),
                            ) {
                                Text(
                                    text = "لا توجد أرقام تطابق البحث «$searchQuery».",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }

                        activeMode == RegistryFilterMode.NEW_ACCEPTED -> {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("registry_new_only_empty"),
                            ) {
                                Text(
                                    text = "لا توجد أرقام جديدة مقبولة في هذه الجولة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }

                        activeMode == RegistryFilterMode.ALL_NEW_NUMBERS -> {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("registry_all_new_empty"),
                            ) {
                                Text(
                                    text = "لا توجد أرقام جديدة في هذه الجولة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }

                        else -> EmptyRegistryNotice()
                    }
                }
            } else {
                items(
                    items = displayedItems,
                    key = { "num_${it.number}" },
                ) { item ->
                    val isNewDrop = when (activeMode) {
                        RegistryFilterMode.ALL_NEW_NUMBERS,
                        RegistryFilterMode.NEW_ACCEPTED,
                        -> true

                        RegistryFilterMode.ALL_NUMBERS ->
                            item.number in newlyArrivedNumbers ||
                                (isFirstRunAfterIncrease && item.number in allAddedAfterIncreaseNumbers)

                        RegistryFilterMode.ALL_ACCEPTED ->
                            item.number in newlyArrivedNumbers
                    }
                    AnalyzedNumberCard(
                        item = item,
                        isNewDrop = isNewDrop,
                        isStarred = item.number in starredNumbers,
                        onToggleStar = { onToggleStar(item) },
                        onCopy = {
                            context.copyPlainTextToClipboard(item.number)
                            onCopied("تم نسخ ${item.number}")
                        },
                        onReserve = { onReserveNumber(item.number) },
                        showStatusBadge = showStatusBadge,
                    )
                }
            }

            item(key = "registry_bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun RegistryUnifiedFilterBox(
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
private fun RegistrySortOrderBar(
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
private fun RegistryVodafoneSearchBar(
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
