package com.example.ui.vip

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.icons.AppIcons
import com.example.ui.theme.SignalAmber
import com.example.util.copyPlainTextToClipboard
import com.example.vip.AcceptanceStatus
import com.example.vip.AnalyzedNumber
import com.example.vip.ClassificationGroup
import com.example.vip.VipAnalysisResult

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

enum class RegistryAcceptedDisplayMode(val label: String) {
    BY_GROUP("مجموعات"),
    LIST("قائمة"),
}

enum class RegistrySearchMode(val label: String) {
    CONTAINS("الرقم يشمل"),
    STARTS_WITH("الرقم يبدأ بـ"),
    ENDS_WITH("الرقم ينتهي بـ"),
}

internal fun isRegistryItemAccepted(item: AnalyzedNumber): Boolean =
    item.isAccepted && item.primaryRule != null

internal fun registryPriorityTier(item: AnalyzedNumber): Int = when {
    item.primaryGroup == ClassificationGroup.GROUP_1 -> 0
    item.acceptanceStatus == AcceptanceStatus.ACCEPTED_DUAL -> 1
    isRegistryItemAccepted(item) -> 2
    else -> 3
}

internal fun sortRegistryNumbers(
    items: List<AnalyzedNumber>,
    sortOrder: RegistrySortOrder,
): List<AnalyzedNumber> = when (sortOrder) {
    RegistrySortOrder.ASCENDING -> items.sortedBy { it.number }
    RegistrySortOrder.ACCEPTED_FIRST -> items.sortedWith(
        compareBy<AnalyzedNumber> { registryPriorityTier(it) }
            .thenBy { it.number },
    )
    RegistrySortOrder.REJECTED_FIRST -> items.sortedWith(
        compareBy<AnalyzedNumber> { isRegistryItemAccepted(it) }
            .thenBy { if (isRegistryItemAccepted(it)) registryPriorityTier(it) else 0 }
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
    compareBy<AnalyzedNumber> { registryPriorityTier(it) }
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

    var activeMode by remember {
        mutableStateOf(
            if (isFirstRunAfterIncrease) {
                RegistryFilterMode.ALL_NEW_NUMBERS
            } else {
                RegistryFilterMode.ALL_ACCEPTED
            },
        )
    }
    var sortOrder by remember { mutableStateOf(RegistrySortOrder.ACCEPTED_FIRST) }
    var acceptedDisplayMode by remember { mutableStateOf(RegistryAcceptedDisplayMode.BY_GROUP) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(RegistrySearchMode.CONTAINS) }

    LaunchedEffect(isFirstRunAfterIncrease) {
        if (isFirstRunAfterIncrease) {
            activeMode = RegistryFilterMode.ALL_NEW_NUMBERS
            sortOrder = RegistrySortOrder.ACCEPTED_FIRST
        } else if (activeMode == RegistryFilterMode.ALL_NEW_NUMBERS || activeMode == RegistryFilterMode.NEW_ACCEPTED) {
            activeMode = RegistryFilterMode.ALL_ACCEPTED
        }
    }

    val allNumbersSorted = remember(analysisResult.analyzedNumbers, sortOrder) {
        sortRegistryNumbers(analysisResult.analyzedNumbers, sortOrder)
    }

    val allAcceptedSorted = remember(analysisResult.analyzedNumbers, acceptedDisplayMode) {
        val base = analysisResult.analyzedNumbers
            .asSequence()
            .filter { isRegistryItemAccepted(it) }
        if (acceptedDisplayMode == RegistryAcceptedDisplayMode.LIST) {
            base.sortedBy { it.number }.toList()
        } else {
            base.sortedWith(REGISTRY_UNIFIED_COMPARATOR).toList()
        }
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

    val isAllOrAllNewMode = activeMode == RegistryFilterMode.ALL_NUMBERS ||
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

            if (isAllOrAllNewMode) {
                item(key = "registry_sort_bar_item") {
                    RegistrySortOrderBar(
                        selectedOrder = sortOrder,
                        onSelectOrder = { sortOrder = it },
                    )
                }
            } else {
                item(key = "registry_accepted_display_bar_item") {
                    RegistryAcceptedDisplayBar(
                        selectedMode = acceptedDisplayMode,
                        onSelectMode = { acceptedDisplayMode = it },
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

            if (!isAllOrAllNewMode && allAcceptedSorted.any { it.number !in starredNumbers }) {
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
                        showStatusBadge = false,
                    )
                }
            }

            item(key = "registry_bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
