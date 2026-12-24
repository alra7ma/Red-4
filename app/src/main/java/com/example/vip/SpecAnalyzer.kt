package com.example.vip

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

object SpecAnalyzer {

    private const val MAX_EXTENDED_PARTITIONS_PER_ORDER = 16

    fun analyzeHtml(
        rawHtml: String,
        includeExtendedPartitions: Boolean = false,
    ): VipAnalysisResult {
        val extraction = HtmlParagraphExtractor.extract(rawHtml)
        return analyzeExtraction(
            extraction = extraction,
            includeExtendedPartitions = includeExtendedPartitions,
        )
    }

    suspend fun analyzeHtmlFast(
        rawHtml: String,
        includeExtendedPartitions: Boolean = false,
        onProgress: ((VipAnalysisTelemetry) -> Unit)? = null,
    ): VipAnalysisResult = coroutineScope {
        val startMs = System.currentTimeMillis()
        val extraction = HtmlParagraphExtractor.extract(rawHtml)
        val unique = extraction.uniqueNumbers
        val total = unique.size
        if (total == 0) {
            onProgress?.invoke(VipAnalysisTelemetry(0, 0, 0, 0L))
            return@coroutineScope analyzeExtraction(
                extraction = extraction,
                includeMarkdown = false,
                includeExtendedPartitions = includeExtendedPartitions,
            )
        }
        onProgress?.invoke(VipAnalysisTelemetry(0, total, 0, 0L))

        if (total < 48) {
            val res = analyzeExtraction(
                extraction = extraction,
                includeMarkdown = false,
                includeExtendedPartitions = includeExtendedPartitions,
            )
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val rate = ((total * 1000L) / elapsed).toInt()
            onProgress?.invoke(VipAnalysisTelemetry(total, total, rate, 0L))
            return@coroutineScope res
        }

        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
        val microBatchSize = (total / (workerCount * 4)).coerceIn(32, 160)
        val completed = java.util.concurrent.atomic.AtomicInteger(0)
        val lastProgressMs = java.util.concurrent.atomic.AtomicLong(0L)
        val chunks = unique.chunked(microBatchSize)
        val workerBuckets = List(workerCount) { mutableListOf<List<String>>() }
        chunks.forEachIndexed { idx, chunk ->
            workerBuckets[idx % workerCount].add(chunk)
        }

        val analyzedParts = workerBuckets.map { bucket ->
            async(Dispatchers.Default) {
                val out = ArrayList<AnalyzedNumber>(bucket.sumOf { it.size })
                for (subChunk in bucket) {
                    for (num in subChunk) {
                        val firstIdx = extraction.firstOccurrenceIndexByNumber[num] ?: 0
                        out.add(analyzeSingleString(num, firstIdx, includeExtendedPartitions))
                    }
                    val done = completed.addAndGet(subChunk.size).coerceAtMost(total)
                    if (onProgress != null) {
                        val nowMs = System.currentTimeMillis()
                        val prevMs = lastProgressMs.get()
                        if (done >= total || (nowMs - prevMs >= 32L && lastProgressMs.compareAndSet(prevMs, nowMs))) {
                            val elapsedMs = (nowMs - startMs).coerceAtLeast(1L)
                            val itemsPerSec = ((done * 1000L) / elapsedMs).toInt()
                            val remaining = (total - done).coerceAtLeast(0)
                            val etaMs = if (itemsPerSec > 0) (remaining * 1000L) / itemsPerSec else 0L
                            onProgress(
                                VipAnalysisTelemetry(
                                    analyzedCount = done,
                                    totalCount = total,
                                    itemsPerSecond = itemsPerSec,
                                    estimatedRemainingMs = etaMs,
                                )
                            )
                        }
                    }
                }
                out
            }
        }.awaitAll().flatten()

        // Preserve exact original encounter order by firstOccurrenceIndex
        val baseAnalyzed = analyzedParts.sortedBy { it.firstOccurrenceIndex }
        finalizeAnalysis(extraction, baseAnalyzed, includeMarkdown = false)
    }

    fun analyzeSingleNumber(
        rawInput: String,
        includeExtendedPartitions: Boolean = false,
    ): AnalyzedNumber? {
        val digits = buildString(11) {
            for (ch in rawInput) {
                if (ch in '0'..'9') append(ch)
            }
        }
        if (digits.length != 11 || !digits.startsWith("010")) return null
        return analyzeSingleString(digits, 0, includeExtendedPartitions)
    }

    fun groupAcceptedIntoFirstThreeGroups(
        numbers: List<AnalyzedNumber>,
    ): List<RegistryGroupSection> {
        val byRule = HashMap<ClassificationRule, MutableList<AnalyzedNumber>>(16)
        for (item in numbers) {
            val rule = item.primaryRule
            if (item.isAccepted && rule != null) {
                byRule.getOrPut(rule) { mutableListOf() }.add(item)
            }
        }
        val firstThreeGroups = listOf(
            ClassificationGroup.GROUP_1,
            ClassificationGroup.GROUP_2,
            ClassificationGroup.GROUP_3,
        )
        return firstThreeGroups.mapNotNull { group ->
            val nonEmptyBuckets = ClassificationRule.entries
                .asSequence()
                .filter { it.group == group }
                .sortedBy { it.priority }
                .mapNotNull { rule ->
                    val list = byRule[rule]
                    if (list.isNullOrEmpty()) {
                        null
                    } else {
                        list.sortBy { it.number }
                        RegistryRuleBucket(rule = rule, numbers = list)
                    }
                }
                .toList()
            if (nonEmptyBuckets.isEmpty()) {
                null
            } else {
                RegistryGroupSection(group = group, ruleBuckets = nonEmptyBuckets)
            }
        }
    }

    fun analyzeExtraction(
        extraction: HtmlParagraphExtractionResult,
        includeMarkdown: Boolean = true,
        includeExtendedPartitions: Boolean = false,
    ): VipAnalysisResult {
        val baseAnalyzed = extraction.uniqueNumbers.map { num ->
            val firstIdx = extraction.firstOccurrenceIndexByNumber[num] ?: 0
            analyzeSingleString(num, firstIdx, includeExtendedPartitions)
        }
        return finalizeAnalysis(extraction, baseAnalyzed, includeMarkdown = includeMarkdown)
    }

    private fun finalizeAnalysis(
        extraction: HtmlParagraphExtractionResult,
        baseAnalyzed: List<AnalyzedNumber>,
        includeMarkdown: Boolean = true,
    ): VipAnalysisResult {
        // Section 8: Group 4 applies strictly to ACCEPTED unique numbers (Groups 1–3 combined)
        val acceptedUniqueNumbers = ArrayList<String>(baseAnalyzed.size)
        for (item in baseAnalyzed) {
            if (item.isAccepted) acceptedUniqueNumbers.add(item.number)
        }

        val (chains, pairs, step10) = computeGroup4Relations(acceptedUniqueNumbers)

        val group4TagMap = HashMap<String, LinkedHashSet<String>>()
        for (c in chains) {
            val tag = "سلسلة +1 (${c.length})"
            for (n in c.numbers) {
                group4TagMap.getOrPut(n) { LinkedHashSet(2) }.add(tag)
            }
        }
        for (p in pairs) {
            group4TagMap.getOrPut(p.first) { LinkedHashSet(2) }.add("زوج +1")
            group4TagMap.getOrPut(p.second) { LinkedHashSet(2) }.add("زوج +1")
        }
        for (s in step10) {
            val tag = "مجموعة +10 (${s.length})"
            for (n in s.numbers) {
                group4TagMap.getOrPut(n) { LinkedHashSet(2) }.add(tag)
            }
        }

        val analyzedNumbers = if (group4TagMap.isEmpty()) {
            baseAnalyzed
        } else {
            baseAnalyzed.map { item ->
                val tags = group4TagMap[item.number]
                if (tags == null) item else item.copy(group4Tags = tags.toList())
            }
        }

        // Single-pass aggregate counters for stats table + result fields
        var acceptedCount = 0
        var refOnlyCount = 0
        var dualCount = 0
        var patOnlyCount = 0
        var g1Count = 0
        var g2Count = 0
        var g3Count = 0
        var p1Count = 0
        var p2Count = 0
        var p3Count = 0
        var p4Count = 0
        var p5Count = 0
        var p6Count = 0
        var p7Count = 0

        for (item in analyzedNumbers) {
            when (item.acceptanceStatus) {
                AcceptanceStatus.ACCEPTED_REFERENCE_ONLY -> {
                    acceptedCount++
                    refOnlyCount++
                }
                AcceptanceStatus.ACCEPTED_DUAL -> {
                    acceptedCount++
                    dualCount++
                }
                AcceptanceStatus.ACCEPTED_PATTERN_ONLY -> {
                    acceptedCount++
                    patOnlyCount++
                }
                AcceptanceStatus.REJECTED -> Unit
            }
            if (item.isAccepted) {
                when (item.primaryGroup) {
                    ClassificationGroup.GROUP_1 -> g1Count++
                    ClassificationGroup.GROUP_2 -> g2Count++
                    ClassificationGroup.GROUP_3 -> g3Count++
                    else -> Unit
                }
                for (pat in item.matchedPatterns) {
                    when (pat) {
                        PatternId.PATTERN_1 -> p1Count++
                        PatternId.PATTERN_2 -> p2Count++
                        PatternId.PATTERN_3 -> p3Count++
                        PatternId.PATTERN_4 -> p4Count++
                        PatternId.PATTERN_5 -> p5Count++
                        PatternId.PATTERN_6 -> p6Count++
                        PatternId.PATTERN_7 -> p7Count++
                    }
                }
            }
        }
        val rejectedCount = analyzedNumbers.size - acceptedCount

        val statsTable20 = listOf(
            StatRow20(1, "الظهورات الخام", extraction.rawOccurrences.size, "من وسوم <p>"),
            StatRow20(2, "الفريدة", analyzedNumbers.size, "دون تكرار"),
            StatRow20(3, "المقبولون", acceptedCount, "مطابق للمواصفة"),
            StatRow20(4, "المستبعدون", rejectedCount, "خارج المواصفة"),
            StatRow20(5, "مرجعي فقط", refOnlyCount),
            StatRow20(6, "نمطي فقط", patOnlyCount),
            StatRow20(7, "مزدوج", dualCount),
            StatRow20(8, "المقبولون بحسب المجموعة 1", g1Count),
            StatRow20(9, "المقبولون بحسب المجموعة 2", g2Count),
            StatRow20(10, "المقبولون بحسب المجموعة 3", g3Count),
            StatRow20(11, "المقبولون بحسب النمط 010AABBCCDD", p4Count),
            StatRow20(12, "المقبولون بحسب النمط 010ABCDABCD", p2Count),
            StatRow20(13, "المقبولون بحسب النمط 010ABABCDCD", p3Count),
            StatRow20(14, "المقبولون بحسب النمط 010ABCBA010", p6Count),
            StatRow20(15, "المقبولون بحسب النمط 010ABCDDCBA", p5Count),
            StatRow20(16, "المقبولون بحسب النمط 010000ABCDE", p1Count),
            StatRow20(17, "المقبولون بحسب النمط نهاية تصاعدية", p7Count),
            StatRow20(18, "سلسلة بفارق 1", chains.size, "طول ≥ 3"),
            StatRow20(19, "زوج بفارق 1", pairs.size, "يشمل داخل السلاسل"),
            StatRow20(20, "مجموعة بفارق 10", step10.size, "طول ≥ 2"),
        )

        val finalSummaryLine =
            "الفريدة: ${analyzedNumbers.size} • المقبولون: $acceptedCount " +
                "(مزدوج $dualCount | مرجعي $refOnlyCount | نمطي $patOnlyCount) • " +
                "المستبعدون: $rejectedCount • المجموعة 4: ${chains.size} سلسلة، ${pairs.size} زوج، ${step10.size} بفارق 10"

        val prelim = VipAnalysisResult(
            extraction = extraction,
            analyzedNumbers = analyzedNumbers,
            consecutiveChains = chains,
            consecutivePairs = pairs,
            step10Sequences = step10,
            statsTable20 = statsTable20,
            finalSummaryLine = finalSummaryLine,
            markdownReport = "",
            referenceOnlyCount = refOnlyCount,
            dualCount = dualCount,
            patternOnlyCount = patOnlyCount,
            acceptedCount = acceptedCount,
            rejectedCount = rejectedCount,
        )
        return if (includeMarkdown) {
            prelim.copy(markdownReport = SpecReportFormatter.formatMarkdown(prelim))
        } else {
            prelim
        }
    }

    internal fun analyzeSingleString(
        number: String,
        firstOccurrenceIndex: Int,
        includeExtendedPartitions: Boolean = false,
    ): AnalyzedNumber {
        // Section 6: ALWAYS execute BOTH checks completely on every unique number
        val (p3, p4, p5) = findAllPartitions(number)
        val p6 = if (includeExtendedPartitions) findExtendedPartitions(number, targetOrder = 6) else emptyList()
        val patterns = matchPatterns(number)

        val hasPartition = p3.isNotEmpty() ||
            p4.isNotEmpty() ||
            p5.isNotEmpty() ||
            (includeExtendedPartitions && p6.isNotEmpty())
        val hasPatterns = patterns.isNotEmpty()

        val acceptanceStatus = when {
            hasPartition && hasPatterns -> AcceptanceStatus.ACCEPTED_DUAL
            hasPartition -> AcceptanceStatus.ACCEPTED_REFERENCE_ONLY
            hasPatterns -> AcceptanceStatus.ACCEPTED_PATTERN_ONLY
            else -> AcceptanceStatus.REJECTED
        }

        if (acceptanceStatus == AcceptanceStatus.REJECTED) {
            return AnalyzedNumber(
                number = number,
                firstOccurrenceIndex = firstOccurrenceIndex,
                p3Partitions = p3,
                p4Partitions = p4,
                p5Partitions = p5,
                matchedPatterns = patterns,
                allMatchedRules = emptyList(),
                primaryRule = null,
                acceptanceStatus = AcceptanceStatus.REJECTED,
                p6Partitions = p6,
            )
        }

        val matchedRules = ArrayList<ClassificationRule>(6)
        val hasPattern1 = PatternId.PATTERN_1 in patterns
        val hasPattern2 = PatternId.PATTERN_2 in patterns
        val hasPattern3 = PatternId.PATTERN_3 in patterns
        val hasPattern4 = PatternId.PATTERN_4 in patterns
        val hasPattern5 = PatternId.PATTERN_5 in patterns
        val hasPattern6 = PatternId.PATTERN_6 in patterns
        val hasPattern7 = PatternId.PATTERN_7 in patterns

        var p5HasQuint = false
        var p5HasAdjTriple = false
        var p5HasLastQuad = false
        var p5HasQuad = false
        var p5HasNonAdjTriple = false

        for (part in p5) {
            val units = part.units
            if (units.last().category == ReferenceUnitCategory.QUAD) {
                p5HasLastQuad = true
            }
            var firstTripleIdx = -1
            for (i in units.indices) {
                val cat = units[i].category
                when (cat) {
                    ReferenceUnitCategory.QUINT -> p5HasQuint = true
                    ReferenceUnitCategory.QUAD -> p5HasQuad = true
                    ReferenceUnitCategory.TRIPLE -> {
                        if (i > 0 && units[i - 1].category == ReferenceUnitCategory.TRIPLE) {
                            p5HasAdjTriple = true
                        }
                        if (firstTripleIdx == -1) {
                            firstTripleIdx = i
                        } else if (i - firstTripleIdx >= 2) {
                            p5HasNonAdjTriple = true
                        }
                    }
                    else -> Unit
                }
            }
        }

        // Group 1 (1.1 .. 1.6)
        if (p3.isNotEmpty()) matchedRules += ClassificationRule.RULE_1_1
        if (p4.isNotEmpty()) matchedRules += ClassificationRule.RULE_1_2
        if (hasPattern4) matchedRules += ClassificationRule.RULE_1_3
        if (p5HasQuint) matchedRules += ClassificationRule.RULE_1_4
        if (p5HasAdjTriple) matchedRules += ClassificationRule.RULE_1_5
        if (p5HasLastQuad) matchedRules += ClassificationRule.RULE_1_6

        // Group 2 (2.1 .. 2.5)
        if (p5HasQuad) matchedRules += ClassificationRule.RULE_2_1
        if (p5HasNonAdjTriple) matchedRules += ClassificationRule.RULE_2_2
        if (p5.isNotEmpty()) matchedRules += ClassificationRule.RULE_2_3
        if (hasPattern7) matchedRules += ClassificationRule.RULE_2_4
        if (hasPattern1) matchedRules += ClassificationRule.RULE_2_5

        // Group 3 (3.1 .. 3.4)
        if (hasPattern3) matchedRules += ClassificationRule.RULE_3_1
        if (hasPattern2) matchedRules += ClassificationRule.RULE_3_2
        if (hasPattern6) matchedRules += ClassificationRule.RULE_3_3
        if (hasPattern5) matchedRules += ClassificationRule.RULE_3_4

        // Extended partitions for Vodafone Flex only (P6)
        if (includeExtendedPartitions && p6.isNotEmpty()) {
            matchedRules += ClassificationRule.RULE_2_6
        }

        val primaryRule = matchedRules.firstOrNull()

        return AnalyzedNumber(
            number = number,
            firstOccurrenceIndex = firstOccurrenceIndex,
            p3Partitions = p3,
            p4Partitions = p4,
            p5Partitions = p5,
            matchedPatterns = patterns,
            allMatchedRules = matchedRules,
            primaryRule = primaryRule,
            acceptanceStatus = acceptanceStatus,
            p6Partitions = p6,
        )
    }

    internal fun findAllPartitions(
        number: String,
    ): Triple<List<ReferencePartition>, List<ReferencePartition>, List<ReferencePartition>> =
        SpecPartitionMatcher.findAllPartitions(number)

    internal fun findExtendedPartitions(
        number: String,
        targetOrder: Int,
        maxResults: Int = MAX_EXTENDED_PARTITIONS_PER_ORDER,
    ): List<ReferencePartition> =
        SpecPartitionMatcher.findExtendedPartitions(number, targetOrder, maxResults)

    internal fun matchPatterns(s: String): List<PatternId> =
        SpecPartitionMatcher.matchPatterns(s)

    internal fun computeGroup4Relations(
        acceptedUniqueNumbers: List<String>,
    ): Triple<List<Group4ConsecutiveChain>, List<Group4Pair>, List<Group4Step10Sequence>> =
        SpecPartitionMatcher.computeGroup4Relations(acceptedUniqueNumbers)
}
