package com.example.ui.vip

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.example.util.copyPlainTextToClipboard
import com.example.vip.AcceptanceStatus
import com.example.vip.AnalyzedNumber
import com.example.vip.ClassificationGroup
import com.example.vip.PatternId
import com.example.vip.StatRow20
import com.example.vip.VipAnalysisResult
import com.example.vip.VipMetricsCalculator

private data class StatNumberGroup(
    val title: String,
    val numbers: List<String>,
    val tagPrefix: String,
)

private data class SelectedStatNumbers(
    val title: String,
    val numbers: List<AnalyzedNumber>,
    val groups: List<StatNumberGroup> = emptyList(),
)

private data class FamilyStepRowPair(
    val stepLabel: String,
    val chainRow: StatRow20,
    val pairRow: StatRow20,
)

private data class StatsComputedData(
    val groupRows: List<StatRow20>,
    val sourceRows: List<StatRow20>,
    val patternRows: List<StatRow20>,
    val familyPairs: List<FamilyStepRowPair>,
    val numbersByRowIndex: Map<Int, List<AnalyzedNumber>>,
    val groupsByRowIndex: Map<Int, List<StatNumberGroup>>,
    val totalChains: Int,
    val totalPairs: Int,
)

private fun resolveStatDisplayLabel(label: String): String = when (label) {
    "الفريدة" -> "الإجمالي"
    "مزدوج" -> "مرجعي ونمطي معا"
    else -> label
}

@Composable
fun StatsTabScreen(
    analysisResult: VipAnalysisResult?,
    newlyArrivedNumbers: Set<String> = emptySet(),
    starredNumbers: Set<String> = emptySet(),
    onToggleStar: (AnalyzedNumber) -> Unit = {},
    onReserveNumber: (String) -> Unit = {},
    onCopiedReport: (String) -> Unit,
) {
    if (analysisResult == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    ) {
                        Icon(
                            imageVector = AppIcons.Filled.Analytics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(14.dp).size(32.dp),
                        )
                    }
                    Text(
                        text = "لا توجد إحصاءات بعد",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "ابدأ الفرز من تبويب الاستخراج لعرض ملخص القبول والأنماط والعائلات.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    val context = LocalContext.current
    var selectedStat by remember(analysisResult) { mutableStateOf<SelectedStatNumbers?>(null) }

    val acceptedSorted = remember(analysisResult.analyzedNumbers) {
        analysisResult.analyzedNumbers
            .filter { it.isAccepted }
            .sortedBy { it.number }
    }
    val totalUnique = analysisResult.analyzedNumbers.size
    val acceptedCount = acceptedSorted.size
    val rejectedCount = (totalUnique - acceptedCount).coerceAtLeast(0)

    val computed = remember(analysisResult, acceptedSorted) {
        val byIdx = analysisResult.statsTable20.associateBy { it.index }
        val groupRows = listOfNotNull(byIdx[8], byIdx[9], byIdx[10])
        val sourceRows = listOfNotNull(byIdx[5], byIdx[6], byIdx[7])
        val patternRows = analysisResult.statsTable20
            .filter { it.index in 11..17 }
            .sortedWith(compareByDescending<StatRow20> { it.count > 0 }.thenBy { it.index })

        val acceptedNums = acceptedSorted.map { it.number }
        val acceptedByNumber = acceptedSorted.associateBy { it.number }
        val buckets = VipMetricsCalculator.computeFamilyStepBuckets(acceptedNums)

        val numbersMap = HashMap<Int, List<AnalyzedNumber>>()
        val groupsMap = HashMap<Int, List<StatNumberGroup>>()
        numbersMap[5] = acceptedSorted.filter { it.acceptanceStatus == AcceptanceStatus.ACCEPTED_REFERENCE_ONLY }
        numbersMap[6] = acceptedSorted.filter { it.acceptanceStatus == AcceptanceStatus.ACCEPTED_PATTERN_ONLY }
        numbersMap[7] = acceptedSorted.filter { it.acceptanceStatus == AcceptanceStatus.ACCEPTED_DUAL }
        numbersMap[8] = acceptedSorted.filter { it.primaryGroup == ClassificationGroup.GROUP_1 }
        numbersMap[9] = acceptedSorted.filter { it.primaryGroup == ClassificationGroup.GROUP_2 }
        numbersMap[10] = acceptedSorted.filter { it.primaryGroup == ClassificationGroup.GROUP_3 }
        numbersMap[11] = acceptedSorted.filter { PatternId.PATTERN_4 in it.matchedPatterns }
        numbersMap[12] = acceptedSorted.filter { PatternId.PATTERN_2 in it.matchedPatterns }
        numbersMap[13] = acceptedSorted.filter { PatternId.PATTERN_3 in it.matchedPatterns }
        numbersMap[14] = acceptedSorted.filter { PatternId.PATTERN_6 in it.matchedPatterns }
        numbersMap[15] = acceptedSorted.filter { PatternId.PATTERN_5 in it.matchedPatterns }
        numbersMap[16] = acceptedSorted.filter { PatternId.PATTERN_1 in it.matchedPatterns }
        numbersMap[17] = acceptedSorted.filter { PatternId.PATTERN_7 in it.matchedPatterns }

        var totalChains = 0
        var totalPairs = 0
        val familyPairs = listOf(1L to "1", 10L to "10", 100L to "100", 1000L to "1000")
            .mapIndexed { pairIdx, (step, stepLabel) ->
                val bucket = buckets[step]
                val baseIdx = 18 + (pairIdx * 2)
                val chainGroups = bucket?.chains.orEmpty().map { chain ->
                    StatNumberGroup(
                        title = "سلسلة بفارق $stepLabel",
                        numbers = chain.numbers,
                        tagPrefix = "stats_chain_${step}_${chain.numbers.firstOrNull().orEmpty()}",
                    )
                }
                val pairGroups = bucket?.pairs.orEmpty().map { pair ->
                    StatNumberGroup(
                        title = "زوج بفارق $stepLabel",
                        numbers = pair.numbers,
                        tagPrefix = "stats_pair_${step}_${pair.numbers.firstOrNull().orEmpty()}",
                    )
                }
                totalChains += chainGroups.size
                totalPairs += pairGroups.size
                numbersMap[baseIdx] = bucket?.chains
                    ?.flatMap { it.numbers }?.distinct()?.mapNotNull { acceptedByNumber[it] }?.sortedBy { it.number }
                    .orEmpty()
                numbersMap[baseIdx + 1] = bucket?.pairs
                    ?.flatMap { it.numbers }?.distinct()?.mapNotNull { acceptedByNumber[it] }?.sortedBy { it.number }
                    .orEmpty()
                groupsMap[baseIdx] = chainGroups
                groupsMap[baseIdx + 1] = pairGroups
                FamilyStepRowPair(
                    stepLabel = stepLabel,
                    chainRow = StatRow20(baseIdx, "سلسلة بفارق $stepLabel", chainGroups.size, "3 أرقام أو أكثر"),
                    pairRow = StatRow20(baseIdx + 1, "زوج بفارق $stepLabel", pairGroups.size, "خارج السلاسل"),
                )
            }

        StatsComputedData(
            groupRows = groupRows,
            sourceRows = sourceRows,
            patternRows = patternRows,
            familyPairs = familyPairs,
            numbersByRowIndex = numbersMap,
            groupsByRowIndex = groupsMap,
            totalChains = totalChains,
            totalPairs = totalPairs,
        )
    }

    val activeDetail = selectedStat
    if (activeDetail != null) {
        BackHandler { selectedStat = null }
        StatsNumbersDetailView(
            detail = activeDetail,
            newlyArrivedNumbers = newlyArrivedNumbers,
            starredNumbers = starredNumbers,
            onBack = { selectedStat = null },
            onToggleStar = onToggleStar,
            onReserveNumber = onReserveNumber,
            onCopyNumber = { number ->
                context.copyPlainTextToClipboard(number)
                onCopiedReport("تم نسخ $number")
            },
        )
        return
    }

    val groupAccent = listOf(SignalEmerald, GeminiSapphire, GeminiViolet)
    val sourceAccent = listOf(GeminiSapphire, GeminiViolet, SignalEmerald)

    val openRow: (StatRow20) -> Unit = { row ->
        val nums = computed.numbersByRowIndex[row.index].orEmpty()
        val grps = computed.groupsByRowIndex[row.index].orEmpty()
        if (nums.isNotEmpty() || grps.isNotEmpty()) {
            selectedStat = SelectedStatNumbers(resolveStatDisplayLabel(row.label), nums, grps)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "stats_hero") {
                StatsSummaryHeroCard(
                    totalUnique = totalUnique,
                    acceptedCount = acceptedCount,
                    rejectedCount = rejectedCount,
                    chainsCount = computed.totalChains,
                    pairsCount = computed.totalPairs,
                )
            }

            item(key = "stats_section_groups") {
                StatsSectionHeader(
                    title = "المجموعات ومصدر القبول",
                    subtitle = "توزيع الأرقام المقبولة ونسبة كل فئة",
                    icon = AppIcons.Filled.Layers,
                    accentColor = SignalEmerald,
                )
            }

            if (computed.groupRows.isNotEmpty()) {
                item(key = "stats_dist_groups") {
                    StatsDistributionCard(
                        title = "توزيع المجموعات",
                        segments = computed.groupRows.mapIndexed { idx, r ->
                            DistributionSegment(
                                label = "م${idx + 1}",
                                count = r.count,
                                color = groupAccent.getOrElse(idx) { SignalEmerald },
                            )
                        },
                    )
                }
            }

            itemsIndexed(computed.groupRows, key = { _, r -> "grp_${r.index}" }) { idx, row ->
                val nums = computed.numbersByRowIndex[row.index].orEmpty()
                StatsMetricRowCard(
                    row = row,
                    displayLabel = resolveStatDisplayLabel(row.label),
                    accentColor = groupAccent.getOrElse(idx) { SignalEmerald },
                    denominator = acceptedCount,
                    isClickable = nums.isNotEmpty(),
                    onClick = { openRow(row) },
                )
            }

            if (computed.sourceRows.isNotEmpty()) {
                item(key = "stats_dist_source") {
                    StatsDistributionCard(
                        title = "توزيع مصدر القبول",
                        segments = listOf(
                            DistributionSegment("مرجعي", computed.sourceRows.getOrNull(0)?.count ?: 0, GeminiSapphire),
                            DistributionSegment("نمطي", computed.sourceRows.getOrNull(1)?.count ?: 0, GeminiViolet),
                            DistributionSegment("معاً", computed.sourceRows.getOrNull(2)?.count ?: 0, SignalEmerald),
                        ),
                    )
                }
            }

            itemsIndexed(computed.sourceRows, key = { _, r -> "src_${r.index}" }) { idx, row ->
                val nums = computed.numbersByRowIndex[row.index].orEmpty()
                StatsMetricRowCard(
                    row = row,
                    displayLabel = resolveStatDisplayLabel(row.label),
                    accentColor = sourceAccent.getOrElse(idx) { SignalEmerald },
                    denominator = acceptedCount,
                    isClickable = nums.isNotEmpty(),
                    onClick = { openRow(row) },
                )
            }

            item(key = "stats_section_patterns") {
                StatsSectionHeader(
                    title = "الأنماط المميزة",
                    subtitle = "الأكثر توفراً تظهر أولاً مع نسبتها من المقبولين",
                    icon = AppIcons.Filled.AutoAwesome,
                    accentColor = GeminiSapphire,
                )
            }

            items(computed.patternRows, key = { "pat_${it.index}" }) { row ->
                val nums = computed.numbersByRowIndex[row.index].orEmpty()
                val patColor = if (row.index % 2 == 0) GeminiSapphire else SignalAmber
                StatsMetricRowCard(
                    row = row,
                    displayLabel = resolveStatDisplayLabel(row.label),
                    accentColor = patColor,
                    denominator = acceptedCount,
                    isClickable = nums.isNotEmpty(),
                    onClick = { openRow(row) },
                )
            }

            item(key = "stats_section_families") {
                StatsSectionHeader(
                    title = "السلاسل والأزواج",
                    subtitle = "مجموعات متسلسلة ومتقاربة حسب الفارق العددي",
                    icon = AppIcons.Filled.Bolt,
                    accentColor = GeminiViolet,
                )
            }

            items(computed.familyPairs, key = { "fam_${it.stepLabel}" }) { pair ->
                val chainClickable = computed.groupsByRowIndex[pair.chainRow.index].orEmpty().isNotEmpty()
                val pairClickable = computed.groupsByRowIndex[pair.pairRow.index].orEmpty().isNotEmpty()
                StatsFamilyStepPairCard(
                    stepLabel = pair.stepLabel,
                    chainRow = pair.chainRow,
                    pairRow = pair.pairRow,
                    chainClickable = chainClickable,
                    pairClickable = pairClickable,
                    onChainClick = { openRow(pair.chainRow) },
                    onPairClick = { openRow(pair.pairRow) },
                )
            }

            item(key = "stats_bottom_spacer") { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun StatsNumbersDetailView(
    detail: SelectedStatNumbers,
    newlyArrivedNumbers: Set<String>,
    starredNumbers: Set<String>,
    onBack: () -> Unit,
    onToggleStar: (AnalyzedNumber) -> Unit,
    onReserveNumber: (String) -> Unit,
    onCopyNumber: (String) -> Unit,
) {
    val analyzedNumbersByNumber = remember(detail.numbers) {
        detail.numbers.associateBy { it.number }
    }
    val hasGroups = detail.groups.isNotEmpty()
    val headerCount = if (hasGroups) detail.groups.size else detail.numbers.size
    val subtitleText = if (hasGroups) "مجموعات متقاربة" else "أرقام مطابقة"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("stats_detail_list_screen"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "stats_detail_header") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("stats_detail_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "رجوع إلى الإحصاءات",
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = detail.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        ) {
                            Text(
                                text = headerCount.toString(),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                        Spacer(modifier = Modifier.size(4.dp))
                    }
                }
            }

            if (hasGroups) {
                itemsIndexed(
                    items = detail.groups,
                    key = { idx, group -> "${group.tagPrefix}_$idx" },
                ) { idx, group ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (idx > 0) {
                            FamilyGroupSeparator(testTag = "stats_group_divider_$idx")
                        }
                        FamilyGroupCard(
                            title = group.title,
                            numbers = group.numbers,
                            analyzedNumbersByNumber = analyzedNumbersByNumber,
                            newlyArrivedNumbers = newlyArrivedNumbers,
                            starredNumbers = starredNumbers,
                            cardTagPrefix = group.tagPrefix,
                            onToggleStar = onToggleStar,
                            onCopy = onCopyNumber,
                            onReserve = onReserveNumber,
                            hideAllActions = true,
                        )
                    }
                }
            } else {
                items(detail.numbers, key = { it.number }) { item ->
                    AnalyzedNumberCard(
                        item = item,
                        isNewDrop = item.number in newlyArrivedNumbers,
                        isStarred = item.number in starredNumbers,
                        onToggleStar = { onToggleStar(item) },
                        onCopy = { onCopyNumber(item.number) },
                        onReserve = { onReserveNumber(item.number) },
                        cardTagPrefix = "stats",
                        hideAllActions = true,
                    )
                }
            }

            item(key = "stats_detail_bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
