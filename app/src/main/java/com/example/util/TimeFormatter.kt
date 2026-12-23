package com.example.util

import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeFormatter {
    private val arabicAmPmSymbols = DateFormatSymbols(Locale.ENGLISH).apply {
        amPmStrings = arrayOf("ص", "م")
    }

    private val arabicMonths = arrayOf(
        "يناير",
        "فبراير",
        "مارس",
        "أبريل",
        "مايو",
        "يونيو",
        "يوليو",
        "أغسطس",
        "سبتمبر",
        "أكتوبر",
        "نوفمبر",
        "ديسمبر",
    )

    private fun threadLocalFormat(pattern: String) = ThreadLocal.withInitial {
        SimpleDateFormat(pattern, Locale.US).apply {
            dateFormatSymbols = arabicAmPmSymbols
        }
    }

    private val time12hFormat = threadLocalFormat("h:mm:ss a")
    private val shortTime12hFormat = threadLocalFormat("h:mm a")
    private val compactTime12hFormat = threadLocalFormat("h:mma")
    private val shortDateFormat = threadLocalFormat("dd/MM")
    private val dateTime12hFormat = threadLocalFormat("dd/MM h:mm:ss a")
    private val dateShortTime12hFormat = threadLocalFormat("dd/MM h:mm a")
    private val compactAttachedTime12hFormat = threadLocalFormat("h:mm:ssa")

    fun toArabicDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatArabicNumber(value: Long): String = value.toString()

    fun formatTime12h(timestampMs: Long): String =
        toArabicDigits(time12hFormat.get()?.format(Date(timestampMs)).orEmpty())

    fun formatShortTime12h(timestampMs: Long): String =
        toArabicDigits(shortTime12hFormat.get()?.format(Date(timestampMs)).orEmpty())

    fun formatCompactTime12h(timestampMs: Long): String =
        toArabicDigits(compactTime12hFormat.get()?.format(Date(timestampMs)).orEmpty())

    fun formatShortDate(timestampMs: Long): String =
        toArabicDigits(shortDateFormat.get()?.format(Date(timestampMs)).orEmpty())

    fun formatDateTime12h(timestampMs: Long): String =
        toArabicDigits(dateTime12hFormat.get()?.format(Date(timestampMs)).orEmpty())

    fun formatDateShortTime12h(timestampMs: Long): String =
        toArabicDigits(dateShortTime12hFormat.get()?.format(Date(timestampMs)).orEmpty())

    /**
     * Format e.g. "12:43:23ص"
     */
    fun formatArabicTime12hSec(timestampMs: Long): String {
        val raw = compactAttachedTime12hFormat.get()?.format(Date(timestampMs)).orEmpty()
        return toArabicDigits(raw)
    }

    /**
     * Formatted as e.g. "19 ديسمبر"
     */
    fun formatArabicDayMonth(timestampMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val day = formatArabicNumber(cal.get(Calendar.DAY_OF_MONTH).toLong())
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, arabicMonths.lastIndex)
        val month = arabicMonths[monthIdx]
        return "$day $month"
    }

    private fun calendarDayEpoch(timestampMs: Long): Long {
        val local = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                local.get(Calendar.YEAR),
                local.get(Calendar.MONTH),
                local.get(Calendar.DAY_OF_MONTH),
            )
        }
        return utc.timeInMillis / 86_400_000L
    }

    /**
     * Formatted as:
     * - "اليوم" for today
     * - "أمس" for yesterday
     * - "أول أمس" for two days ago
     * - otherwise [formatArabicDayMonth] (e.g. "19 ديسمبر")
     */
    fun formatArabicDayLabelOrMonth(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val daysAgo = calendarDayEpoch(nowMs) - calendarDayEpoch(timestampMs)
        return when (daysAgo) {
            0L -> "اليوم"
            1L -> "أمس"
            2L -> "أول أمس"
            else -> formatArabicDayMonth(timestampMs)
        }
    }

    /**
     * Strictly formatted as e.g. "7 ديسمبر - 10:45:13م"
     */
    fun formatArabicDayMonthTime12hSec(timestampMs: Long): String {
        val date = formatArabicDayMonth(timestampMs)
        val time = formatArabicTime12hSec(timestampMs)
        return "$date - $time"
    }

    /**
     * Compact single-line format e.g. "5/31 - 12:34:56م"
     */
    fun formatArabicNumericMonthDayTime12hSec(timestampMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val month = formatArabicNumber((cal.get(Calendar.MONTH) + 1).toLong())
        val day = formatArabicNumber(cal.get(Calendar.DAY_OF_MONTH).toLong())
        val time = formatArabicTime12hSec(timestampMs)
        return "$month/$day - $time"
    }

    /**
     * Relative time matching:
     * - "الآن" (< 1 min)
     * - "منذ 1 دقيقة" .. "منذ 5 دقائق" .. "منذ 59 دقيقة"
     * - "منذ 1 ساعة" .. "منذ 3 ساعات" .. "منذ 23 ساعة"
     * - "منذ 1 يوم" .. "منذ 30 يوم"
     * - "منذ شهر" .. "منذ 11 شهر"
     * - "منذ سنة" ..
     */
    fun formatArabicRelativeTime(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val diffMs = (nowMs - timestampMs).coerceAtLeast(0L)
        val mins = diffMs / 60_000L
        if (mins < 1L) return "الآن"

        val hours = diffMs / 3_600_000L
        if (hours < 1L) {
            return when {
                mins == 1L -> "منذ 1 دقيقة"
                mins in 2L..10L -> "منذ ${formatArabicNumber(mins)} دقائق"
                else -> "منذ ${formatArabicNumber(mins)} دقيقة"
            }
        }

        val days = diffMs / 86_400_000L
        if (days < 1L) {
            return when {
                hours == 1L -> "منذ 1 ساعة"
                hours in 2L..10L -> "منذ ${formatArabicNumber(hours)} ساعات"
                else -> "منذ ${formatArabicNumber(hours)} ساعة"
            }
        }

        if (days <= 30L) {
            return when {
                days == 1L -> "منذ 1 يوم"
                days in 2L..10L -> "منذ ${formatArabicNumber(days)} أيام"
                else -> "منذ ${formatArabicNumber(days)} يوم"
            }
        }

        if (days < 365L) {
            val months = (days / 30L).coerceIn(1L, 11L)
            return when {
                months == 1L -> "منذ شهر"
                months == 2L -> "منذ شهرين"
                months in 3L..10L -> "منذ ${formatArabicNumber(months)} أشهر"
                else -> "منذ 11 شهر"
            }
        }

        val years = (days / 365L).coerceAtLeast(1L)
        return when {
            years == 1L -> "منذ سنة"
            years == 2L -> "منذ سنتين"
            years in 3L..10L -> "منذ ${formatArabicNumber(years)} سنوات"
            else -> "منذ ${formatArabicNumber(years)} سنة"
        }
    }

    private fun formatArabicSecondsPhrase(seconds: Long): String = when {
        seconds == 1L -> "منذ ثانية"
        seconds == 2L -> "منذ ثانيتين"
        seconds in 3L..10L -> "منذ ${formatArabicNumber(seconds)} ثوانٍ"
        else -> "منذ ${formatArabicNumber(seconds)} ثانية"
    }

    private fun formatArabicMinutesPhrase(minutes: Long): String = when {
        minutes == 1L -> "منذ دقيقة"
        minutes == 2L -> "منذ دقيقتين"
        minutes in 3L..10L -> "منذ ${formatArabicNumber(minutes)} دقائق"
        else -> "منذ ${formatArabicNumber(minutes)} دقيقة"
    }

    private fun formatArabicHoursPhrase(hours: Long): String = when {
        hours == 1L -> "منذ ساعة"
        hours == 2L -> "منذ ساعتين"
        hours in 3L..10L -> "منذ ${formatArabicNumber(hours)} ساعات"
        else -> "منذ ${formatArabicNumber(hours)} ساعة"
    }

    private fun formatArabicDayUnit(days: Long): String = when {
        days == 1L -> "يوم"
        days == 2L -> "يومين"
        days in 3L..10L -> "${formatArabicNumber(days)} أيام"
        else -> "${formatArabicNumber(days)} يوم"
    }

    private fun formatArabicHourUnit(hours: Long): String = when {
        hours == 1L -> "ساعة"
        hours == 2L -> "ساعتين"
        hours in 3L..10L -> "${formatArabicNumber(hours)} ساعات"
        else -> "${formatArabicNumber(hours)} ساعة"
    }

    private fun formatArabicMinuteUnit(minutes: Long): String = when {
        minutes == 1L -> "دقيقة"
        minutes == 2L -> "دقيقتين"
        minutes in 3L..10L -> "${formatArabicNumber(minutes)} دقائق"
        else -> "${formatArabicNumber(minutes)} دقيقة"
    }

    private fun formatArabicSecondUnit(seconds: Long): String = when {
        seconds == 1L -> "ثانية"
        seconds == 2L -> "ثانيتين"
        seconds in 3L..10L -> "${formatArabicNumber(seconds)} ثوانٍ"
        else -> "${formatArabicNumber(seconds)} ثانية"
    }

    /**
     * Elapsed Arabic label for the «آخر زيادة» dashboard card:
     * - < 60s: منذ X ثانية
     * - < 60m: منذ X دقيقة
     * - < 24h: منذ X ساعة
     * - >= 24h: منذ X يوم وY ساعة (or منذ X يوم when remaining hours == 0)
     */
    fun formatArabicElapsedForIncrease(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val totalSeconds = ((nowMs - timestampMs).coerceAtLeast(0L)) / 1000L
        if (totalSeconds < 60L) return formatArabicSecondsPhrase(totalSeconds)

        val totalMinutes = totalSeconds / 60L
        if (totalMinutes < 60L) return formatArabicMinutesPhrase(totalMinutes)

        val totalHours = totalMinutes / 60L
        if (totalHours < 24L) return formatArabicHoursPhrase(totalHours)

        val days = totalHours / 24L
        val remHours = totalHours % 24L
        val dayPart = formatArabicDayUnit(days)
        return if (remHours == 0L) {
            "منذ $dayPart"
        } else {
            "منذ $dayPart و${formatArabicHourUnit(remHours)}"
        }
    }

    /**
     * Elapsed Arabic label for the «آخر زيادة أو نقص» dashboard card:
     * - < 60s: منذ X ثانية
     * - >= 60s: منذ X دقيقة وY ثانية (or منذ X دقيقة when remaining seconds == 0)
     */
    fun formatArabicElapsedForChange(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val totalSeconds = ((nowMs - timestampMs).coerceAtLeast(0L)) / 1000L
        if (totalSeconds < 60L) return formatArabicSecondsPhrase(totalSeconds)
        val totalMinutes = totalSeconds / 60L
        val remSeconds = totalSeconds % 60L
        val minPart = formatArabicMinuteUnit(totalMinutes)
        return if (remSeconds == 0L) {
            "منذ $minPart"
        } else {
            "منذ $minPart و${formatArabicSecondUnit(remSeconds)}"
        }
    }

    /**
     * Elapsed Arabic label for the «آخر فحص» dashboard card:
     * - < 60s: منذ X ثانية
     * - >= 60s: منذ X دقيقة
     */
    fun formatArabicElapsedForCheck(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val totalSeconds = ((nowMs - timestampMs).coerceAtLeast(0L)) / 1000L
        if (totalSeconds < 60L) return formatArabicSecondsPhrase(totalSeconds)
        val totalMinutes = totalSeconds / 60L
        return formatArabicMinutesPhrase(totalMinutes)
    }
}
