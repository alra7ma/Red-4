package com.example.data.web

import android.content.Context

/**
 * Named automated strategies used to select "لنفسي" (Myself) on the Vodafone eShop summary page.
 * Once a strategy confirms selection in the live DOM, [MyselfSelectionStrategyStore] pins it so
 * future reservations try the proven method first and display a clear confirmation report.
 */
enum class MyselfSelectionStrategy(
    val wireId: String,
    val arabicLabel: String,
) {
    NATIVE_SELECT(
        wireId = "NATIVE_SELECT",
        arabicLabel = "تعديل قائمة <select> الأصلية مباشرة",
    ),
    POPUP_CLEAN_CLICK(
        wireId = "POPUP_CLEAN_CLICK",
        arabicLabel = "نقر مباشر نظيف على خيار «لنفسي»",
    ),
    POPUP_POINTER_MOUSE(
        wireId = "POPUP_POINTER_MOUSE",
        arabicLabel = "محاكاة pointerdown / mousedown / click",
    ),
    REACT_PROPS_DIRECT(
        wireId = "REACT_PROPS_DIRECT",
        arabicLabel = "استدعاء معالج React الداخلي مباشرة",
    ),
    RADIO_DIRECT(
        wireId = "RADIO_DIRECT",
        arabicLabel = "تحديد زر الراديو/التسمية مباشرة",
    ),
    REAL_OS_TAP(
        wireId = "REAL_OS_TAP",
        arabicLabel = "لمسة نظام أصلية (isTrusted MotionEvent)",
    ),
    KEYBOARD_COMBOBOX(
        wireId = "KEYBOARD_COMBOBOX",
        arabicLabel = "اختيار عبر لوحة المفاتيح (ArrowDown + Enter)",
    );

    companion object {
        fun fromWireId(id: String?): MyselfSelectionStrategy? {
            if (id.isNullOrBlank()) return null
            val normalized = id.trim().uppercase()
            return entries.firstOrNull { it.wireId == normalized }
        }
    }
}

data class MyselfStrategySnapshot(
    val pinnedStrategy: MyselfSelectionStrategy? = null,
    val winCount: Int = 0,
    val lastConfirmedAtMs: Long = 0L,
    val lastAttemptReport: String = "",
)

class MyselfSelectionStrategyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSnapshot(): MyselfStrategySnapshot {
        val strategy = MyselfSelectionStrategy.fromWireId(prefs.getString(KEY_PINNED_STRATEGY, null))
        return MyselfStrategySnapshot(
            pinnedStrategy = strategy,
            winCount = prefs.getInt(KEY_WIN_COUNT, 0),
            lastConfirmedAtMs = prefs.getLong(KEY_LAST_CONFIRMED_MS, 0L),
            lastAttemptReport = prefs.getString(KEY_LAST_ATTEMPT_REPORT, "").orEmpty(),
        )
    }

    fun getPinnedStrategy(): MyselfSelectionStrategy? =
        MyselfSelectionStrategy.fromWireId(prefs.getString(KEY_PINNED_STRATEGY, null))

    fun recordWin(
        strategy: MyselfSelectionStrategy,
        detail: String = "",
        triedSummary: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ): MyselfStrategySnapshot {
        val prev = MyselfSelectionStrategy.fromWireId(prefs.getString(KEY_PINNED_STRATEGY, null))
        val newWins = if (prev == strategy) prefs.getInt(KEY_WIN_COUNT, 0) + 1 else 1
        val report = buildString {
            append("نجحت طريقة: ")
            append(strategy.arabicLabel)
            if (detail.isNotBlank()) {
                append(" (")
                append(detail)
                append(")")
            }
            if (triedSummary.isNotBlank()) {
                append(" • المحاولات: ")
                append(triedSummary)
            }
        }
        prefs.edit()
            .putString(KEY_PINNED_STRATEGY, strategy.wireId)
            .putInt(KEY_WIN_COUNT, newWins)
            .putLong(KEY_LAST_CONFIRMED_MS, nowMs)
            .putString(KEY_LAST_ATTEMPT_REPORT, report)
            .apply()
        return MyselfStrategySnapshot(
            pinnedStrategy = strategy,
            winCount = newWins,
            lastConfirmedAtMs = nowMs,
            lastAttemptReport = report,
        )
    }

    fun recordFallback(triedSummary: String) {
        val report = if (triedSummary.isBlank()) {
            "لم يتم تأكيد «لنفسي» تلقائياً"
        } else {
            "فشلت المحاولات التلقائية: $triedSummary"
        }
        prefs.edit()
            .putString(KEY_LAST_ATTEMPT_REPORT, report)
            .apply()
    }

    companion object {
        internal const val PREFS_NAME = "red3_myself_strategy"
        private const val KEY_PINNED_STRATEGY = "pinned_strategy"
        private const val KEY_WIN_COUNT = "win_count"
        private const val KEY_LAST_CONFIRMED_MS = "last_confirmed_ms"
        private const val KEY_LAST_ATTEMPT_REPORT = "last_attempt_report"
    }
}
