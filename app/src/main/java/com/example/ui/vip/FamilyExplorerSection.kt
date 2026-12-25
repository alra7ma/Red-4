package com.example.ui.vip

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.example.ui.components.CenteredChartChip
import com.example.ui.icons.AppIcons
import com.example.util.copyPlainTextToClipboard
import com.example.vip.AnalyzedNumber
import com.example.vip.FamilyStepBucket
import com.example.vip.SpecAnalyzer
import kotlinx.coroutines.delay

enum class FamilyStepFilter(
    val label: String,
    val step: Long?,
    val arabicStep: String,
) {
    ALL("الكل", null, ""),
    STEP_1("+1", 1L, "1"),
    STEP_10("+10", 10L, "10"),
    STEP_100("+100", 100L, "100"),
    STEP_1000("+1000", 1000L, "1000"),
}

fun LazyListScope.familyExplorerItems(
    familyBuckets: Map<Long, FamilyStepBucket>,
    familyStepFilter: FamilyStepFilter,
    onSelectFilter: (FamilyStepFilter) -> Unit,
    onCopyNumber: (String) -> Unit,
    analyzedNumbersByNumber: Map<String, AnalyzedNumber> = emptyMap(),
    newlyArrivedNumbers: Set<String> = emptySet(),
    starredNumbers: Set<String> = emptySet(),
    onToggleStar: (AnalyzedNumber) -> Unit = {},
    onReserveNumber: (String) -> Unit = {},
    includeAllNumbers: Boolean = false,
    onToggleIncludeAllNumbers: () -> Unit = {},
    expandedSections: Map<String, Boolean> = emptyMap(),
    onToggleSection: (String) -> Unit = {},
) {
    item(key = "family_filter_row") {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FamilyStepFilter.entries.forEach { filter ->
                    val chipWeight = when (filter) {
                        FamilyStepFilter.ALL -> 0.95f
                        FamilyStepFilter.STEP_1 -> 0.95f
                        FamilyStepFilter.STEP_10 -> 0.98f
                        FamilyStepFilter.STEP_100 -> 1.02f
                        FamilyStepFilter.STEP_1000 -> 1.10f
                    }
                    CenteredChartChip(
                        selected = familyStepFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = filter.label,
                        modifier = Modifier
                            .weight(chipWeight)
                            .testTag("family_filter_${filter.name}"),
                    )
                }
            }
            CenteredChartChip(
                selected = includeAllNumbers,
                onClick = onToggleIncludeAllNumbers,
                label = if (includeAllNumbers) "من كل الأرقام" else "من المقبولة فقط",
                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                selectedContentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("family_scope_toggle"),
            )
        }
    }

    val visibleFilters = if (familyStepFilter == FamilyStepFilter.ALL) {
        listOf(
            FamilyStepFilter.STEP_1,
            FamilyStepFilter.STEP_10,
            FamilyStepFilter.STEP_100,
            FamilyStepFilter.STEP_1000,
        )
    } else {
        listOf(familyStepFilter)
    }

    val isAllFilter = familyStepFilter == FamilyStepFilter.ALL
    var renderedAnySection = false

    visibleFilters.forEach { stepFilter ->
        val step = stepFilter.step ?: return@forEach
        val arabicStep = stepFilter.arabicStep
        val bucket = familyBuckets[step] ?: FamilyStepBucket(step, emptyList(), emptyList())
        val chainsSectionKey = "s${step}_chains"
        val pairsSectionKey = "s${step}_pairs"
        val isChainsExpanded = expandedSections[chainsSectionKey] ?: true
        val isPairsExpanded = expandedSections[pairsSectionKey] ?: true

        val showChains = !isAllFilter || bucket.chains.isNotEmpty()
        val showPairs = !isAllFilter || bucket.pairs.isNotEmpty()

        if (showChains) {
            val needsTopDivider = renderedAnySection
            renderedAnySection = true
            item(key = "fam_s${step}_chains_header") {
                if (needsTopDivider) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    Spacer(modifier = Modifier.height(6.dp))
                }
                FamilySectionHeader(
                    title = if (bucket.chains.isEmpty()) {
                        "سلسلة بفارق $arabicStep"
                    } else {
                        "سلسلة بفارق $arabicStep (${bucket.chains.size})"
                    },
                    collapsible = bucket.chains.isNotEmpty(),
                    expanded = isChainsExpanded,
                    onToggle = { onToggleSection(chainsSectionKey) },
                    testTag = "family_section_toggle_$chainsSectionKey",
                )
            }

            if (bucket.chains.isEmpty()) {
                item(key = "fam_s${step}_chains_empty") {
                    Text(
                        text = "لا يوجد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (isChainsExpanded) {
                itemsIndexed(
                    items = bucket.chains,
                    key = { _, chain -> "chain_${step}_${chain.numbers.firstOrNull().orEmpty()}_${chain.length}" },
                ) { chainIdx, chain ->
                    val groupTag = "family_chain_${step}_${chain.numbers.firstOrNull().orEmpty()}"
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (chainIdx > 0) {
                            FamilyGroupSeparator(testTag = "family_chain_divider_${step}_$chainIdx")
                        }
                        FamilyGroupCard(
                            title = "سلسلة بفارق $arabicStep",
                            numbers = chain.numbers,
                            analyzedNumbersByNumber = analyzedNumbersByNumber,
                            newlyArrivedNumbers = newlyArrivedNumbers,
                            starredNumbers = starredNumbers,
                            cardTagPrefix = groupTag,
                            onToggleStar = onToggleStar,
                            onCopy = onCopyNumber,
                            onReserve = onReserveNumber,
                        )
                    }
                }
            }
        }

        if (showPairs) {
            val needsTopDivider = renderedAnySection
            renderedAnySection = true
            item(key = "fam_s${step}_pairs_header") {
                if (needsTopDivider) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                    Spacer(modifier = Modifier.height(4.dp))
                }
                FamilySectionHeader(
                    title = if (bucket.pairs.isEmpty()) {
                        "زوج بفارق $arabicStep"
                    } else {
                        "زوج بفارق $arabicStep (${bucket.pairs.size})"
                    },
                    collapsible = bucket.pairs.isNotEmpty(),
                    expanded = isPairsExpanded,
                    onToggle = { onToggleSection(pairsSectionKey) },
                    testTag = "family_section_toggle_$pairsSectionKey",
                )
            }

            if (bucket.pairs.isEmpty()) {
                item(key = "fam_s${step}_pairs_empty") {
                    Text(
                        text = "لا يوجد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (isPairsExpanded) {
                itemsIndexed(
                    items = bucket.pairs,
                    key = { _, pair -> "pair_${step}_${pair.numbers.firstOrNull().orEmpty()}_${pair.numbers.lastOrNull().orEmpty()}" },
                ) { pairIdx, pair ->
                    val groupTag = "family_pair_${step}_${pair.numbers.firstOrNull().orEmpty()}"
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (pairIdx > 0) {
                            FamilyGroupSeparator(testTag = "family_pair_divider_${step}_$pairIdx")
                        }
                        FamilyGroupCard(
                            title = "زوج بفارق $arabicStep",
                            numbers = pair.numbers,
                            analyzedNumbersByNumber = analyzedNumbersByNumber,
                            newlyArrivedNumbers = newlyArrivedNumbers,
                            starredNumbers = starredNumbers,
                            cardTagPrefix = groupTag,
                            onToggleStar = onToggleStar,
                            onCopy = onCopyNumber,
                            onReserve = onReserveNumber,
                        )
                    }
                }
            }
        }
    }

    if (isAllFilter && !renderedAnySection) {
        item(key = "fam_all_empty") {
            Text(
                text = "لا توجد سلاسل أو أزواج حالياً.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .testTag("family_all_empty_notice"),
            )
        }
    }
}

@Composable
private fun FamilySectionHeader(
    title: String,
    collapsible: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    if (!collapsible) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        return
    }
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) AppIcons.Filled.ExpandLess else AppIcons.Filled.ExpandMore,
                contentDescription = if (expanded) "طي $title" else "فتح $title",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
internal fun FamilyGroupSeparator(testTag: String? = null) {
    HorizontalDivider(
        thickness = 2.dp,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 12.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    )
}

@Composable
internal fun FamilyGroupCard(
    title: String,
    numbers: List<String>,
    analyzedNumbersByNumber: Map<String, AnalyzedNumber>,
    newlyArrivedNumbers: Set<String>,
    starredNumbers: Set<String>,
    cardTagPrefix: String,
    onToggleStar: (AnalyzedNumber) -> Unit,
    onCopy: (String) -> Unit,
    onReserve: (String) -> Unit,
    hideAllActions: Boolean = false,
) {
    val context = LocalContext.current
    var copiedGroup by remember(title, numbers) { mutableStateOf(false) }
    LaunchedEffect(copiedGroup) {
        if (copiedGroup) {
            delay(1800L)
            copiedGroup = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${cardTagPrefix}_box"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Filled.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = formatGroupCountLabel(numbers.size),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (numbers.isNotEmpty()) {
                                context.copyPlainTextToClipboard(numbers.joinToString("\n"))
                                copiedGroup = true
                            }
                        },
                        modifier = Modifier.testTag("${cardTagPrefix}_copy_group"),
                    ) {
                        Icon(
                            imageVector = if (copiedGroup) Icons.Filled.Check else AppIcons.Filled.ContentCopy,
                            contentDescription = if (copiedGroup) "تم نسخ أرقام المجموعة" else "نسخ أرقام المجموعة",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (numbers.isNotEmpty()) {
                                val shareText = buildString {
                                    appendLine(title)
                                    numbers.forEach { appendLine(it) }
                                }.trimEnd()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "مشاركة أرقام المجموعة"))
                                }
                            }
                        },
                        modifier = Modifier.testTag("${cardTagPrefix}_share_group"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "مشاركة أرقام المجموعة",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            val varyingDigitIndices = remember(numbers) {
                computeVaryingDigitIndices(numbers)
            }
            numbers.forEach { num ->
                val analyzedItem = remember(num, analyzedNumbersByNumber) {
                    analyzedNumbersByNumber[num] ?: SpecAnalyzer.analyzeSingleNumber(rawInput = num)
                }
                if (analyzedItem != null) {
                    AnalyzedNumberCard(
                        item = analyzedItem,
                        isNewDrop = analyzedItem.number in newlyArrivedNumbers,
                        isStarred = analyzedItem.number in starredNumbers,
                        onToggleStar = { onToggleStar(analyzedItem) },
                        onCopy = { onCopy(analyzedItem.number) },
                        onReserve = { onReserve(analyzedItem.number) },
                        cardTagPrefix = cardTagPrefix,
                        highlightedDigitIndices = varyingDigitIndices,
                        hideAllActions = hideAllActions,
                    )
                }
            }
        }
    }

private fun formatGroupCountLabel(count: Int): String = when (count) {
    1 -> "رقم واحد"
    2 -> "رقمان"
    in 3..10 -> "$count أرقام"
    else -> "$count رقم"
}
