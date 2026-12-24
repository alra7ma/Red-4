package com.example.vip

internal object SpecPartitionMatcher {

    private val PARTITION_COMPARATOR = Comparator<ReferencePartition> { a, b ->
        val count = minOf(a.units.size, b.units.size)
        for (i in 0 until count) {
            val cmp = a.units[i].code.compareTo(b.units[i].code)
            if (cmp != 0) return@Comparator cmp
        }
        a.units.size.compareTo(b.units.size)
    }

    private const val MAX_EXTENDED_PARTITIONS_PER_ORDER = 16

    fun findAllPartitions(
        number: String,
    ): Triple<List<ReferencePartition>, List<ReferencePartition>, List<ReferencePartition>> {
        if (number.length != 11) return Triple(emptyList(), emptyList(), emptyList())

        var p3: ArrayList<ReferencePartition>? = null
        var p4: ArrayList<ReferencePartition>? = null
        var p5: ArrayList<ReferencePartition>? = null
        val path = arrayOfNulls<ReferenceUnit>(5)
        val digitTable = ReferenceRepository.unitsByDigitArray

        fun dfs(pos: Int, depth: Int) {
            val remainingChars = 11 - pos
            if (remainingChars == 0) {
                val units = List(depth) { idx -> path[idx] ?: return }
                when (depth) {
                    3 -> {
                        val list = p3 ?: ArrayList<ReferencePartition>(2).also { p3 = it }
                        list.add(ReferencePartition(3, units))
                    }
                    4 -> {
                        val list = p4 ?: ArrayList<ReferencePartition>(4).also { p4 = it }
                        list.add(ReferencePartition(4, units))
                    }
                    5 -> {
                        val list = p5 ?: ArrayList<ReferencePartition>(8).also { p5 = it }
                        list.add(ReferencePartition(5, units))
                    }
                }
                return
            }
            if (depth == 5) return
            val maxRemainingSlots = 5 - depth
            if (remainingChars > maxRemainingSlots * 6) return

            val digit = number[pos] - '0'
            if (digit !in 0..9) return
            val candidates = digitTable[digit]
            val exactNeededOnLastSlot = (depth == 4)

            for (unit in candidates) {
                val len = unit.code.length
                if (exactNeededOnLastSlot && len != remainingChars) continue
                if (len <= remainingChars && number.regionMatches(pos, unit.code, 0, len)) {
                    path[depth] = unit
                    dfs(pos + len, depth + 1)
                }
            }
        }

        dfs(0, 0)
        val out3 = p3?.also { if (it.size > 1) it.sortWith(PARTITION_COMPARATOR) } ?: emptyList()
        val out4 = p4?.also { if (it.size > 1) it.sortWith(PARTITION_COMPARATOR) } ?: emptyList()
        val out5 = p5?.also { if (it.size > 1) it.sortWith(PARTITION_COMPARATOR) } ?: emptyList()
        return Triple(out3, out4, out5)
    }

    fun findExtendedPartitions(
        number: String,
        targetOrder: Int,
        maxResults: Int = MAX_EXTENDED_PARTITIONS_PER_ORDER,
    ): List<ReferencePartition> {
        if (number.length != 11 || targetOrder != 6 || maxResults <= 0) return emptyList()

        val results = ArrayList<ReferencePartition>(minOf(maxResults, 16))
        val path = arrayOfNulls<ReferenceUnit>(targetOrder)
        val dead = BooleanArray(12 * (targetOrder + 1))
        val digitTable = ReferenceRepository.unitsByDigitArray

        fun dfs(pos: Int, depth: Int): Boolean {
            if (results.size >= maxResults) return true
            val remainingChars = 11 - pos
            val remainingSlots = targetOrder - depth
            if (remainingSlots == 0) {
                if (remainingChars == 0) {
                    val units = List(targetOrder) { idx -> path[idx] ?: return false }
                    results.add(ReferencePartition(targetOrder, units))
                    return true
                }
                return false
            }
            if (remainingChars < remainingSlots || remainingChars > remainingSlots * 6) return false

            val stateIdx = pos * (targetOrder + 1) + depth
            if (dead[stateIdx]) return false

            val digit = number[pos] - '0'
            if (digit !in 0..9) return false
            val candidates = digitTable[digit]
            val exactNeededOnLastSlot = (remainingSlots == 1)

            var foundAny = false
            for (unit in candidates) {
                val len = unit.code.length
                if (exactNeededOnLastSlot && len != remainingChars) continue
                if (len <= remainingChars && number.regionMatches(pos, unit.code, 0, len)) {
                    path[depth] = unit
                    if (dfs(pos + len, depth + 1)) {
                        foundAny = true
                    }
                    if (results.size >= maxResults) return true
                }
            }
            if (!foundAny) {
                dead[stateIdx] = true
            }
            return foundAny
        }

        dfs(0, 0)
        if (results.size > 1) results.sortWith(PARTITION_COMPARATOR)
        return results
    }

    fun matchPatterns(s: String): List<PatternId> {
        if (s.length != 11 || s[0] != '0' || s[1] != '1' || s[2] != '0') return emptyList()
        var matched: ArrayList<PatternId>? = null

        // Pattern 1: 010000ABCDE
        if (s[3] == '0' && s[4] == '0' && s[5] == '0') {
            (matched ?: ArrayList<PatternId>(2).also { matched = it }).add(PatternId.PATTERN_1)
        }

        // Pattern 2: 010ABCDABCD
        if (s[3] == s[7] && s[4] == s[8] && s[5] == s[9] && s[6] == s[10]) {
            (matched ?: ArrayList<PatternId>(2).also { matched = it }).add(PatternId.PATTERN_2)
        }

        // Pattern 3: 010ABABCDCD
        if (s[3] == s[5] && s[4] == s[6] && s[7] == s[9] && s[8] == s[10]) {
            (matched ?: ArrayList<PatternId>(2).also { matched = it }).add(PatternId.PATTERN_3)
        }

        // Pattern 4: 010AABBCCDD
        if (s[3] == s[4] && s[5] == s[6] && s[7] == s[8] && s[9] == s[10]) {
            (matched ?: ArrayList<PatternId>(2).also { matched = it }).add(PatternId.PATTERN_4)
        }

        // Pattern 5: 010ABCDDCBA
        if (s[3] == s[10] && s[4] == s[9] && s[5] == s[8] && s[6] == s[7]) {
            (matched ?: ArrayList<PatternId>(2).also { matched = it }).add(PatternId.PATTERN_5)
        }

        // Pattern 6: 010ABCBA010
        if (s[8] == '0' && s[9] == '1' && s[10] == '0' && s[3] == s[7] && s[4] == s[6]) {
            (matched ?: ArrayList<PatternId>(2).also { matched = it }).add(PatternId.PATTERN_6)
        }

        // Pattern 7: Ascending tail — last 4 digits in 0123..6789 (which covers last 5 in 01234..56789)
        if (s[7].code + 1 == s[8].code &&
            s[8].code + 1 == s[9].code &&
            s[9].code + 1 == s[10].code
        ) {
            (matched ?: ArrayList<PatternId>(2).also { matched = it }).add(PatternId.PATTERN_7)
        }

        return matched ?: emptyList()
    }

    fun computeGroup4Relations(
        acceptedUniqueNumbers: List<String>,
    ): Triple<List<Group4ConsecutiveChain>, List<Group4Pair>, List<Group4Step10Sequence>> {
        if (acceptedUniqueNumbers.size < 2) {
            return Triple(emptyList(), emptyList(), emptyList())
        }

        val sorted = acceptedUniqueNumbers
            .map { it to it.toLong() }
            .sortedBy { it.second }

        val chains = mutableListOf<Group4ConsecutiveChain>()
        val pairs = mutableListOf<Group4Pair>()

        for (i in 0 until sorted.size - 1) {
            if (sorted[i + 1].second - sorted[i].second == 1L) {
                pairs += Group4Pair(first = sorted[i].first, second = sorted[i + 1].first)
            }
        }

        var runStart = 0
        for (i in 1..sorted.size) {
            val continues = i < sorted.size && (sorted[i].second - sorted[i - 1].second == 1L)
            if (!continues) {
                val runLen = i - runStart
                if (runLen >= 3) {
                    chains += Group4ConsecutiveChain(
                        numbers = sorted.subList(runStart, i).map { it.first },
                    )
                }
                runStart = i
            }
        }

        val valueToStr = HashMap<Long, String>(sorted.size * 2)
        for ((str, value) in sorted) {
            valueToStr[value] = str
        }
        val step10List = mutableListOf<Group4Step10Sequence>()
        val visitedStep10 = HashSet<Long>(sorted.size)
        for ((numStr, value) in sorted) {
            if (value in visitedStep10) continue
            if (valueToStr.containsKey(value - 10L)) continue
            if (!valueToStr.containsKey(value + 10L)) continue

            val seq = mutableListOf(numStr)
            visitedStep10.add(value)
            var nextVal = value + 10L
            while (valueToStr.containsKey(nextVal)) {
                seq += valueToStr.getValue(nextVal)
                visitedStep10.add(nextVal)
                nextVal += 10L
            }
            if (seq.size >= 2) {
                step10List += Group4Step10Sequence(seq)
            }
        }

        return Triple(chains, pairs, step10List)
    }
}
