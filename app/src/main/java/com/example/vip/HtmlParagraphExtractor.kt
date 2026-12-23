package com.example.vip

object HtmlParagraphExtractor {

    private val COMMENT_REGEX = Regex("<!--[\\s\\S]*?-->")
    private val STRIP_BLOCK_REGEX = Regex(
        pattern = "<(script|style|noscript|template)\\b[^>]*>[\\s\\S]*?</\\1>",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val BR_REGEX = Regex("(?i)<br\\s*/?>")
    private val INNER_TAG_REGEX = Regex("<[^>]+>")
    private val DECIMAL_ENTITY_REGEX = Regex("&#(\\d+);")
    private val HEX_ENTITY_REGEX = Regex("(?i)&#x([0-9a-f]+);")
    private val INVISIBLE_CHARS_REGEX = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF\\u00AD]")
    private val COLLAPSE_SPACE_REGEX = Regex("\\s+")
    private val CANDIDATE_NUMBER_REGEX = Regex("(?<!\\d)010(?:[-.\\s]*\\d){8}(?!\\d)")

    fun extract(rawHtml: String): HtmlParagraphExtractionResult {
        if (rawHtml.isBlank()) {
            return HtmlParagraphExtractionResult(
                rawOccurrences = emptyList(),
                uniqueNumbers = emptyList(),
                firstOccurrenceIndexByNumber = emptyMap(),
                sourceParagraphCount = 0,
                matchedParagraphRecords = emptyList(),
            )
        }

        var sanitizedHtml = rawHtml
        if (sanitizedHtml.contains("<!--")) {
            sanitizedHtml = sanitizedHtml.replace(COMMENT_REGEX, " ")
        }
        if (sanitizedHtml.contains('<')) {
            val lower = sanitizedHtml.lowercase()
            if (lower.contains("<script") || lower.contains("<style") ||
                lower.contains("<noscript") || lower.contains("<template")
            ) {
                sanitizedHtml = sanitizedHtml.replace(STRIP_BLOCK_REGEX, " ")
            }
        }

        val estCapacity = (sanitizedHtml.length / 20).coerceIn(16, 4096)
        val rawOccurrences = ArrayList<NumberOccurrence>(estCapacity)
        val uniqueSet = LinkedHashSet<String>(estCapacity)
        val firstIndexMap = LinkedHashMap<String, Int>(estCapacity)
        val matchedRecords = ArrayList<MatchedParagraphRecord>(minOf(estCapacity, 400))

        var paragraphCount = 0
        var searchPos = 0
        val htmlLen = sanitizedHtml.length
        while (searchPos < htmlLen) {
            val openIdx = findOpenPTag(sanitizedHtml, searchPos)
            if (openIdx < 0) break
            val contentStart = sanitizedHtml.indexOf('>', openIdx + 2)
            if (contentStart < 0) break
            val closeIdx = findClosePTag(sanitizedHtml, contentStart + 1)
            if (closeIdx < 0) break
            searchPos = closeIdx + 4

            paragraphCount++
            val innerStart = contentStart + 1
            val innerLen = closeIdx - innerStart
            if (innerLen < 11) continue

            // Ultra-fast zero-regex path for compact <p>010xxxxxxxx</p> emitted by VipBatchScrollScript
            if (innerLen == 11 && isExact010Digits(sanitizedHtml, innerStart)) {
                val num = sanitizedHtml.substring(innerStart, closeIdx)
                val occurrenceIdx = rawOccurrences.size
                rawOccurrences += NumberOccurrence(
                    rawFormatted = num,
                    number = num,
                    paragraphIndex = paragraphCount,
                    occurrenceIndex = occurrenceIdx,
                )
                if (uniqueSet.add(num)) {
                    firstIndexMap[num] = occurrenceIdx
                }
                if (matchedRecords.size < 400) {
                    matchedRecords += MatchedParagraphRecord(
                        paragraphIndex = paragraphCount,
                        cleanText = num,
                        extractedNumbers = listOf(num),
                    )
                }
                continue
            }

            val innerRaw = sanitizedHtml.substring(innerStart, closeIdx)
            if (!innerRaw.contains("010") && !innerRaw.contains("01")) continue

            val cleanText = cleanParagraphInnerHtml(innerRaw)
            if (cleanText.length < 11 || !cleanText.contains("010")) continue

            val numbersInParagraph = ArrayList<String>(2)
            CANDIDATE_NUMBER_REGEX.findAll(cleanText).forEach { numMatch ->
                val rawFormatted = numMatch.value.trim()
                val digitsOnly = if (rawFormatted.length == 11 && isExact010Digits(rawFormatted, 0)) {
                    rawFormatted
                } else {
                    buildString(11) {
                        for (ch in rawFormatted) {
                            if (ch in '0'..'9') append(ch)
                        }
                    }
                }
                if (digitsOnly.length == 11 && digitsOnly.startsWith("010")) {
                    val occurrenceIdx = rawOccurrences.size
                    rawOccurrences += NumberOccurrence(
                        rawFormatted = rawFormatted,
                        number = digitsOnly,
                        paragraphIndex = paragraphCount,
                        occurrenceIndex = occurrenceIdx,
                    )
                    if (uniqueSet.add(digitsOnly)) {
                        firstIndexMap[digitsOnly] = occurrenceIdx
                    }
                    numbersInParagraph += digitsOnly
                }
            }

            if (numbersInParagraph.isNotEmpty() && matchedRecords.size < 400) {
                matchedRecords += MatchedParagraphRecord(
                    paragraphIndex = paragraphCount,
                    cleanText = cleanText,
                    extractedNumbers = numbersInParagraph,
                )
            }
        }

        return HtmlParagraphExtractionResult(
            rawOccurrences = rawOccurrences,
            uniqueNumbers = uniqueSet.toList(),
            firstOccurrenceIndexByNumber = firstIndexMap,
            sourceParagraphCount = paragraphCount,
            matchedParagraphRecords = matchedRecords,
        )
    }

    private fun isExact010Digits(text: String, start: Int): Boolean {
        if (start + 11 > text.length) return false
        if (text[start] != '0' || text[start + 1] != '1' || text[start + 2] != '0') return false
        for (i in 3 until 11) {
            val ch = text[start + i]
            if (ch < '0' || ch > '9') return false
        }
        return true
    }

    private fun findOpenPTag(html: String, fromIndex: Int): Int {
        var idx = fromIndex
        val len = html.length
        while (idx + 2 < len) {
            val lt = html.indexOf('<', idx)
            if (lt < 0 || lt + 2 >= len) return -1
            val c1 = html[lt + 1]
            if (c1 == 'p' || c1 == 'P') {
                val c2 = html[lt + 2]
                if (c2 == '>' || c2 == ' ' || c2 == '\n' || c2 == '\r' || c2 == '\t' || c2 == '/') {
                    return lt
                }
            }
            idx = lt + 1
        }
        return -1
    }

    private fun findClosePTag(html: String, fromIndex: Int): Int {
        var idx = fromIndex
        val len = html.length
        while (idx + 3 < len) {
            val lt = html.indexOf("</", idx)
            if (lt < 0 || lt + 3 >= len) return -1
            val c2 = html[lt + 2]
            if ((c2 == 'p' || c2 == 'P') && html[lt + 3] == '>') {
                return lt
            }
            idx = lt + 2
        }
        return -1
    }

    internal fun cleanParagraphInnerHtml(innerHtml: String): String {
        val withoutTags = if (innerHtml.contains('<')) {
            innerHtml
                .replace(BR_REGEX, " ")
                .replace(INNER_TAG_REGEX, "")
        } else {
            innerHtml
        }
        val decoded = if (withoutTags.contains('&')) {
            decodeHtmlEntities(withoutTags)
        } else {
            withoutTags
        }
        val noInvisible = if (INVISIBLE_CHARS_REGEX.containsMatchIn(decoded)) {
            decoded.replace(INVISIBLE_CHARS_REGEX, "")
        } else {
            decoded
        }
        val trimmed = noInvisible.trim()
        return if (trimmed.contains("  ") || trimmed.contains('\n') || trimmed.contains('\t')) {
            trimmed.replace(COLLAPSE_SPACE_REGEX, " ")
        } else {
            trimmed
        }
    }

    internal fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        var result = input
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&#160;", " ")
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#39;", "'")
            .replace("&apos;", "'", ignoreCase = true)
            .replace("&lrm;", "", ignoreCase = true)
            .replace("&rlm;", "", ignoreCase = true)

        if (result.contains("&#")) {
            result = DECIMAL_ENTITY_REGEX.replace(result) { match ->
                val code = match.groupValues[1].toIntOrNull()
                if (code != null && code in 1..0x10FFFF) {
                    if (code == 160) " " else String(Character.toChars(code))
                } else {
                    match.value
                }
            }
            if (result.contains("&#")) {
                result = HEX_ENTITY_REGEX.replace(result) { match ->
                    val code = match.groupValues[1].toIntOrNull(16)
                    if (code != null && code in 1..0x10FFFF) {
                        if (code == 160) " " else String(Character.toChars(code))
                    } else {
                        match.value
                    }
                }
            }
        }
        return result
    }
}
