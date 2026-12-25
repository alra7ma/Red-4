package com.example.vip

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

data class VipRunDeltaSummary(
    val addedCount: Int,
    val removedCount: Int,
    val hasBaseline: Boolean,
    val usedFullUnique: Boolean,
    val addedNumbers: List<String> = emptyList(),
    val removedNumbers: List<String> = emptyList(),
)

data class VipTwoRunComparison(
    val olderRun: VipArchivedRun,
    val newerRun: VipArchivedRun,
    val commonNumbers: List<String>,
    val addedInNewer: List<String>,
    val removedFromOlder: List<String>,
    val usedFullUnique: Boolean,
)

data class VipWeeklyRunGroup(
    val key: String,
    val title: String,
    val runs: List<VipArchivedRun>,
)

data class VipRunQualityBadge(
    val acceptancePercent: Int,
    val label: String,
    val isHighQuality: Boolean,
)

data class VipExtractionHealth(
    val completionFraction: Float,
    val completionPercent: Int,
    val label: String,
    val detail: String,
    val level: HealthLevel,
) {
    enum class HealthLevel { GOOD, ACTIVE, WARN, PAUSED, IDLE }
}

data class VipDiagnosticCheckItem(
    val title: String,
    val statusText: String,
    val isOk: Boolean,
)

data class VipDiagnosticReport(
    val summaryTitle: String,
    val recommendation: String,
    val isHealthy: Boolean,
    val checks: List<VipDiagnosticCheckItem>,
)

data class VipExtractionCheckpoint(
    val sourceUrl: String,
    val numbers: List<String>,
    val batchNumber: Int,
    val scrollIndex: Int,
    val targetCount: Long?,
    val savedAtMs: Long,
)

object VipExtractionEnhancements {

    private val ARABIC_MONTHS = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    val QUICK_RUN_TAGS = listOf("جولة الفجر", "دفعة مميزة", "مرجعية", "بعد قفزة")

    fun computeRunQuality(run: VipArchivedRun): VipRunQualityBadge? {
        if (run.uniqueCount <= 0) return null
        val pct = ((run.acceptedCount.toFloat() / run.uniqueCount.toFloat()) * 100f)
            .toInt()
            .coerceIn(0, 100)
        val (label, high) = when {
            pct >= 65 -> "جودة ممتازة" to true
            pct >= 45 -> "جودة عالية" to true
            pct >= 25 -> "جودة جيدة" to false
            else -> "عادية" to false
        }
        return VipRunQualityBadge(
            acceptancePercent = pct,
            label = label,
            isHighQuality = high,
        )
    }

    private fun runNumberSet(run: VipArchivedRun): Pair<Set<String>, Boolean> {
        return if (run.uniqueNumbers.isNotEmpty()) {
            (run.uniqueNumbers + run.acceptedNumbers).toSet() to true
        } else {
            run.acceptedNumbers.toSet() to false
        }
    }

    fun computeRunDeltaMap(runs: List<VipArchivedRun>): Map<String, VipRunDeltaSummary> {
        if (runs.size < 2) return emptyMap()
        val sortedAsc = runs
            .filter { it.id != VipRunArchiveSerializer.ALL_RUNS_MERGED_ID }
            .sortedBy { it.timestampMs }
        val result = HashMap<String, VipRunDeltaSummary>(sortedAsc.size)
        for (i in 1 until sortedAsc.size) {
            val prev = sortedAsc[i - 1]
            val cur = sortedAsc[i]
            val (prevSet, prevFull) = runNumberSet(prev)
            val (curSet, curFull) = runNumberSet(cur)
            if (prevSet.isEmpty() || curSet.isEmpty()) continue
            val useFull = prevFull && curFull
            val basePrev = if (useFull) prevSet else prev.acceptedNumbers.toSet()
            val baseCur = if (useFull) curSet else cur.acceptedNumbers.toSet()
            val addedList = baseCur.filter { it !in basePrev }.sorted()
            val removedList = basePrev.filter { it !in baseCur }.sorted()
            result[cur.id] = VipRunDeltaSummary(
                addedCount = addedList.size,
                removedCount = removedList.size,
                hasBaseline = true,
                usedFullUnique = useFull,
                addedNumbers = addedList,
                removedNumbers = removedList,
            )
        }
        return result
    }

    fun compareTwoRuns(runA: VipArchivedRun, runB: VipArchivedRun): VipTwoRunComparison {
        val (older, newer) = if (runA.timestampMs <= runB.timestampMs) runA to runB else runB to runA
        val (olderAll, olderFull) = runNumberSet(older)
        val (newerAll, newerFull) = runNumberSet(newer)
        val useFull = olderFull && newerFull
        val oldSet = if (useFull) olderAll else older.acceptedNumbers.toSet()
        val newSet = if (useFull) newerAll else newer.acceptedNumbers.toSet()
        return VipTwoRunComparison(
            olderRun = older,
            newerRun = newer,
            commonNumbers = newSet.filter { it in oldSet }.sorted(),
            addedInNewer = newSet.filter { it !in oldSet }.sorted(),
            removedFromOlder = oldSet.filter { it !in newSet }.sorted(),
            usedFullUnique = useFull,
        )
    }

    /**
     * Groups unpinned archived runs into Saturday–Friday weeks formatted like "من 15-21 ديسمبر".
     */
    fun groupRunsByWeek(
        runs: List<VipArchivedRun>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<VipWeeklyRunGroup> {
        if (runs.isEmpty()) return emptyList()
        val grouped = LinkedHashMap<Long, MutableList<VipArchivedRun>>()
        val cal = Calendar.getInstance(timeZone)
        for (run in runs.sortedByDescending { it.timestampMs }) {
            cal.timeInMillis = run.timestampMs
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val offsetToSaturday = (dow - Calendar.SATURDAY + 7) % 7
            cal.add(Calendar.DAY_OF_MONTH, -offsetToSaturday)
            val weekStartMs = cal.timeInMillis
            grouped.getOrPut(weekStartMs) { mutableListOf() }.add(run)
        }
        return grouped.entries.map { (weekStartMs, weekRuns) ->
            val title = formatWeekRangeTitle(weekStartMs, timeZone)
            VipWeeklyRunGroup(
                key = "week_$weekStartMs",
                title = title,
                runs = weekRuns,
            )
        }
    }

    fun formatWeekRangeTitle(
        weekStartMs: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val startCal = Calendar.getInstance(timeZone).apply { timeInMillis = weekStartMs }
        val endCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = weekStartMs
            add(Calendar.DAY_OF_MONTH, 6)
        }
        val startDay = startCal.get(Calendar.DAY_OF_MONTH)
        val endDay = endCal.get(Calendar.DAY_OF_MONTH)
        val startMonth = ARABIC_MONTHS.getOrElse(startCal.get(Calendar.MONTH)) { "" }
        val endMonth = ARABIC_MONTHS.getOrElse(endCal.get(Calendar.MONTH)) { "" }
        return if (startCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH)) {
            "من $startDay-$endDay $endMonth"
        } else {
            "من $startDay $startMonth-$endDay $endMonth"
        }
    }

    fun buildAcceptedSparklineValues(runs: List<VipArchivedRun>, maxPoints: Int = 14): List<Int> {
        return runs
            .filter { it.id != VipRunArchiveSerializer.ALL_RUNS_MERGED_ID }
            .sortedBy { it.timestampMs }
            .takeLast(maxPoints)
            .map { it.acceptedCount }
    }

    fun computeExtractionHealth(
        progress: VipExtractionProgress,
        detectedCount: Int,
        targetCount: Long?,
    ): VipExtractionHealth {
        val safeTarget = targetCount?.takeIf { it > 0L }
        val activeDetected = maxOf(detectedCount, progress.detectedCount)
        if (progress.isPaused) {
            val pct = safeTarget?.let { ((activeDetected * 100f) / it).toInt().coerceIn(0, 100) } ?: 0
            return VipExtractionHealth(
                completionFraction = pct / 100f,
                completionPercent = pct,
                label = "متوقف مؤقتاً",
                detail = if (safeTarget != null) "تم رصد $activeDetected من $safeTarget — جاهز للاستئناف"
                else "تم رصد $activeDetected رقم — جاهز للاستئناف",
                level = VipExtractionHealth.HealthLevel.PAUSED,
            )
        }
        if (safeTarget == null) {
            return VipExtractionHealth(
                completionFraction = if (activeDetected > 0) 1f else 0f,
                completionPercent = if (activeDetected > 0) 100 else 0,
                label = if (progress.isRunning) "قيد السحب" else if (activeDetected > 0) "مرصود" else "جاهز",
                detail = if (activeDetected > 0) "تم رصد $activeDetected رقم بدون هدف محدد"
                else "لا يوجد هدف عداد محدد حالياً",
                level = if (progress.isRunning) VipExtractionHealth.HealthLevel.ACTIVE else VipExtractionHealth.HealthLevel.IDLE,
            )
        }
        val fraction = (activeDetected.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
        val pct = (fraction * 100f).toInt().coerceIn(0, 100)
        val level = when {
            pct >= 95 -> VipExtractionHealth.HealthLevel.GOOD
            progress.isRunning && progress.stagnantCount >= 4 -> VipExtractionHealth.HealthLevel.WARN
            progress.isRunning -> VipExtractionHealth.HealthLevel.ACTIVE
            pct >= 75 -> VipExtractionHealth.HealthLevel.GOOD
            activeDetected > 0 -> VipExtractionHealth.HealthLevel.WARN
            else -> VipExtractionHealth.HealthLevel.IDLE
        }
        val label = when {
            pct >= 95 -> "ممتاز ($pct%)"
            progress.isRunning && progress.stagnantCount >= 4 -> "بطيء ($pct%)"
            progress.isRunning -> "نشط ($pct%)"
            pct >= 75 -> "جيد ($pct%)"
            activeDetected > 0 -> "غير مكتمل ($pct%)"
            else -> "جاهز"
        }
        val missing = (safeTarget - activeDetected).coerceAtLeast(0L)
        val detail = if (missing == 0L) "اكتمل السحب بالكامل ($activeDetected/$safeTarget)"
        else "متبقي $missing رقم للوصول إلى $safeTarget"
        return VipExtractionHealth(
            completionFraction = fraction,
            completionPercent = pct,
            label = label,
            detail = detail,
            level = level,
        )
    }

    fun isNetworkOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun buildDiagnosticProbeJs(): String = """
        (function() {
            var ps = document.querySelectorAll('p');
            var re = /(?:^|[^\d])(010(?:[-.\s\u00A0]*\d){8})(?=[^\d]|$)/g;
            var seen = Object.create(null);
            var detected = 0;
            for (var i = 0; i < ps.length; i++) {
                var raw = (ps[i].textContent || '').replace(/[\u200B-\u200F\u202A-\u202E\u2066-\u2069\uFEFF\u00AD]/g, '');
                re.lastIndex = 0;
                var m;
                while ((m = re.exec(raw)) !== null) {
                    var num = m[1].replace(/[-.\s\u00A0]/g, '');
                    if (num.length === 11 && !seen[num]) { seen[num] = true; detected++; }
                }
            }
            var bodyLen = (document.body && document.body.innerText) ? document.body.innerText.length : 0;
            var hasLoader = !!document.querySelector('[role="progressbar"], .spinner, .loading, .loader, [aria-busy="true"]');
            var inFlight = Number(window.__vipInFlightRequests || 0);
            return JSON.stringify({
                readyState: document.readyState || 'unknown',
                paragraphs: ps.length,
                detected: detected,
                bodyLen: bodyLen,
                hasLoader: hasLoader,
                inFlight: inFlight
            });
        })();
    """.trimIndent()

    fun buildDiagnosticReport(
        rawJson: String?,
        isOnline: Boolean,
        pageLoadPercent: Int,
        fallbackDetected: Int,
        targetCount: Long?,
    ): VipDiagnosticReport {
        val clean = rawJson?.trim('"')?.replace("\\\"", "\"")?.replace("\\\\", "\\")
        val obj = clean?.let { runCatching { JSONObject(it) }.getOrNull() }
        val readyState = obj?.optString("readyState", "unknown").orEmpty()
        val paragraphs = obj?.optInt("paragraphs", 0) ?: 0
        val detected = maxOf(obj?.optInt("detected", 0) ?: 0, fallbackDetected)
        val bodyLen = obj?.optInt("bodyLen", 0) ?: 0
        val hasLoader = obj?.optBoolean("hasLoader", false) ?: false
        val inFlight = obj?.optInt("inFlight", 0) ?: 0

        val pageLoaded = pageLoadPercent >= 90 || readyState == "complete"
        val structureOk = paragraphs > 0 && (detected > 0 || bodyLen > 100)
        val countOk = targetCount == null || targetCount <= 0L || detected >= (targetCount * 0.90).toInt()
        val networkOk = isOnline && !hasLoader && inFlight == 0

        val checks = listOf(
            VipDiagnosticCheckItem(
                title = "اتصال الشبكة",
                statusText = when {
                    !isOnline -> "غير متصل بالإنترنت"
                    hasLoader || inFlight > 0 -> "تحميل بطيء أو طلبات جارية"
                    else -> "متصل ومستقر"
                },
                isOk = networkOk,
            ),
            VipDiagnosticCheckItem(
                title = "تحميل الصفحة",
                statusText = if (pageLoaded) "مكتمل ($pageLoadPercent%)" else "لم يكتمل بعد ($pageLoadPercent%)",
                isOk = pageLoaded,
            ),
            VipDiagnosticCheckItem(
                title = "بنية عرض الأرقام",
                statusText = when {
                    detected > 0 -> "سليمة (رُصد $detected رقم)"
                    paragraphs == 0 -> "لم تظهر عناصر الأرقام بعد"
                    else -> "قد يكون عرض الصفحة قد تغيّر"
                },
                isOk = structureOk && detected > 0,
            ),
            VipDiagnosticCheckItem(
                title = "تطابق العداد",
                statusText = if (targetCount != null && targetCount > 0L) {
                    if (countOk) "متقارب ($detected من $targetCount)"
                    else "فرق واضح ($detected من $targetCount)"
                } else {
                    "لا يوجد هدف محدد للمقارنة"
                },
                isOk = countOk,
            ),
        )

        val (summary, recommendation, healthy) = when {
            !isOnline -> Triple(
                "المشكلة من انقطاع الإنترنت",
                "تحقّق من الاتصال ثم اضغط إعادة المحاولة لاستكمال السحب.",
                false,
            )
            !pageLoaded -> Triple(
                "الصفحة ما زالت قيد التحميل",
                "انتظر بضع ثوانٍ أو أعد تحميل الصفحة إذا تأخرت.",
                false,
            )
            hasLoader || inFlight > 0 -> Triple(
                "تأخر استجابة الصفحة بسبب بطء الشبكة",
                "الصفحة ما زالت تجلب بيانات من الموقع؛ امنحها وقتاً أو أعد المحاولة.",
                false,
            )
            detected == 0 && paragraphs == 0 -> Triple(
                "لم تظهر قائمة الأرقام في الصفحة",
                "قد يكون هناك تغيّر مؤقت في بنية العرض أو تحتاج الصفحة لإعادة تحميل.",
                false,
            )
            detected == 0 && bodyLen > 100 -> Triple(
                "احتمال تغيّر تنسيق عرض الأرقام",
                "المحتوى ظاهر لكن لم يتم التعرّف على أرقام 010؛ أعد التحميل للتأكد.",
                false,
            )
            targetCount != null && targetCount > 0L && !countOk -> Triple(
                "العدد المرصود أقل من العدد المستهدف",
                "تم رصد $detected من $targetCount؛ قد تحتاج الصفحة لمزيد من التمرير أو إعادة فرز.",
                false,
            )
            else -> Triple(
                "حالة الاستخراج سليمة تماماً",
                "الشبكة والصفحة وبنية العرض تعمل بشكل طبيعي.",
                true,
            )
        }
        return VipDiagnosticReport(summary, recommendation, healthy, checks)
    }
}
