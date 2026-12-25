package com.example.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.MonitorSnapshotEntity
import com.example.model.ChangeDirection
import com.example.model.CounterProfile
import com.example.model.MonitorPreferences
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.util.CountFormatter
import com.example.util.InternalLaunchGuard.attachInternalToken

internal fun resolveWidgetVipTarget(
    prefs: MonitorPreferences,
    profiles: List<CounterProfile>,
): Pair<MonitorPreset, Long?> {
    val vipPreset = when (prefs.monitorPreset) {
        MonitorPreset.VODAFONE_FLEX -> MonitorPreset.VODAFONE_FLEX
        MonitorPreset.VODAFONE_RED -> MonitorPreset.VODAFONE_RED
    }
    val vipTargetCount = profiles
        .firstOrNull { it.preset == vipPreset }
        ?.stats
        ?.lastKnownCount
        ?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
        ?: prefs.lastKnownCount?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT && prefs.monitorPreset == vipPreset }
    return vipPreset to vipTargetCount
}

internal fun bindWidgetVipButton(
    context: Context,
    views: RemoteViews,
    vipPreset: MonitorPreset,
    vipTargetCount: Long?,
    requestCode: Int,
) {
    views.setViewVisibility(R.id.widget_btn_vip, View.VISIBLE)
    views.setOnClickPendingIntent(
        R.id.widget_btn_vip,
        openVipPendingIntent(context, vipPreset, vipTargetCount, requestCode),
    )
}

internal fun computeWidgetRatePerMinute(points: List<MonitorSnapshotEntity>): Double? {
    val valid = points.filter { it.currentCount != null }.sortedBy { it.timestampMs }
    if (valid.size < 2) return null
    val recent = valid.takeLast(8)
    val first = recent.first()
    val last = recent.last()
    val elapsedMs = last.timestampMs - first.timestampMs
    if (elapsedMs < 5_000L) return null
    val diff = (last.currentCount ?: return null) - (first.currentCount ?: return null)
    val minutes = elapsedMs.toDouble() / 60_000.0
    return if (minutes > 0.0) diff.toDouble() / minutes else null
}

internal fun bindWidgetCommonHeaderAndHero(
    context: Context,
    views: RemoteViews,
    prefs: MonitorPreferences,
    isMonitoringActive: Boolean,
    isChecking: Boolean,
) {
    val presetTitle = when (prefs.monitorPreset) {
        MonitorPreset.VODAFONE_RED -> "عداد أرقام ريد"
        MonitorPreset.VODAFONE_FLEX -> "عداد أرقام فليكس"
    }
    views.setTextViewText(R.id.widget_preset_title, presetTitle)
    val countText = prefs.lastKnownCount?.let { CountFormatter.formatCount(it) } ?: "—"
    views.setTextViewText(R.id.widget_count_value, countText)
    val heroSp = when {
        countText.length >= 13 -> 16f
        countText.length >= 10 -> 19f
        countText.length >= 7 -> 22f
        else -> 26f
    }
    views.setTextViewTextSize(R.id.widget_count_value, TypedValue.COMPLEX_UNIT_SP, heroSp)

    bindWidgetStatusBadge(views, isMonitoringActive, isChecking)

    when {
        prefs.lastErrorMessage != null && prefs.lastDirection == ChangeDirection.ERROR -> {
            views.setTextViewText(R.id.widget_delta_badge, "تعذر")
            views.setInt(R.id.widget_delta_badge, "setBackgroundResource", R.drawable.widget_pill_amber)
            views.setTextColor(R.id.widget_delta_badge, 0xFFFFD54F.toInt())
        }
        prefs.lastDelta > 0 -> {
            views.setTextViewText(R.id.widget_delta_badge, CountFormatter.formatDelta(prefs.lastDelta))
            views.setInt(R.id.widget_delta_badge, "setBackgroundResource", R.drawable.widget_pill_emerald)
            views.setTextColor(R.id.widget_delta_badge, 0xFF00E676.toInt())
        }
        prefs.lastDelta < 0 -> {
            views.setTextViewText(R.id.widget_delta_badge, CountFormatter.formatDelta(prefs.lastDelta))
            views.setInt(R.id.widget_delta_badge, "setBackgroundResource", R.drawable.widget_pill_amber)
            views.setTextColor(R.id.widget_delta_badge, 0xFFFFD54F.toInt())
        }
        prefs.lastKnownCount != null -> {
            views.setTextViewText(R.id.widget_delta_badge, "ثابت")
            views.setInt(R.id.widget_delta_badge, "setBackgroundResource", R.drawable.widget_pill_neutral)
            views.setTextColor(R.id.widget_delta_badge, 0xFFD0D5E2.toInt())
        }
        else -> {
            views.setTextViewText(R.id.widget_delta_badge, "—")
            views.setInt(R.id.widget_delta_badge, "setBackgroundResource", R.drawable.widget_pill_neutral)
            views.setTextColor(R.id.widget_delta_badge, 0xFFD0D5E2.toInt())
        }
    }

    views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
}

internal fun bindWidgetStatusBadge(
    views: RemoteViews,
    isMonitoringActive: Boolean,
    isChecking: Boolean,
) {
    when {
        isChecking -> {
            views.setTextViewText(R.id.widget_status_badge, "يفحص…")
            views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_pill_amber)
            views.setTextColor(R.id.widget_status_badge, 0xFFFFD54F.toInt())
        }
        isMonitoringActive -> {
            views.setTextViewText(R.id.widget_status_badge, "نشط")
            views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_pill_emerald)
            views.setTextColor(R.id.widget_status_badge, 0xFF00E676.toInt())
        }
        else -> {
            views.setTextViewText(R.id.widget_status_badge, "متوقف")
            views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_pill_neutral)
            views.setTextColor(R.id.widget_status_badge, 0xFFD0D5E2.toInt())
        }
    }
}

internal fun bindWidgetTabStyle(views: RemoteViews, viewId: Int, selected: Boolean) {
    views.setInt(
        viewId,
        "setBackgroundResource",
        if (selected) R.drawable.widget_btn_crimson else R.drawable.widget_btn_tonal,
    )
    views.setTextColor(
        viewId,
        if (selected) 0xFFFFFFFF.toInt() else 0xFFD0D5E2.toInt(),
    )
}

internal fun openAppPendingIntent(context: Context): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
        context,
        90,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

internal fun openVipPendingIntent(
    context: Context,
    preset: MonitorPreset,
    targetCount: Long?,
    requestCode: Int,
): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        attachInternalToken()
        putExtra(MainActivity.EXTRA_OPEN_VIP_PRESET, preset.name)
        putExtra(MainActivity.EXTRA_AUTO_START_VIP, false)
        if (targetCount != null && targetCount > 0L) {
            putExtra(MainActivity.EXTRA_VIP_TARGET_COUNT, targetCount)
        }
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

internal fun widgetActionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
    val intent = Intent(context, WidgetActionReceiver::class.java).apply {
        this.action = action
    }
    return PendingIntent.getBroadcast(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

internal fun selectPresetPendingIntent(
    context: Context,
    preset: MonitorPreset,
    requestCode: Int,
): PendingIntent {
    val intent = Intent(context, WidgetActionReceiver::class.java).apply {
        action = WidgetActionReceiver.ACTION_SELECT_PRESET
        putExtra(WidgetActionReceiver.EXTRA_PRESET, preset.name)
    }
    return PendingIntent.getBroadcast(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

internal fun selectCounterKeyPendingIntent(
    context: Context,
    counterKey: String,
    requestCode: Int,
): PendingIntent {
    val intent = Intent(context, WidgetActionReceiver::class.java).apply {
        action = WidgetActionReceiver.ACTION_SELECT_COUNTER_KEY
        putExtra(WidgetActionReceiver.EXTRA_COUNTER_KEY, counterKey)
    }
    return PendingIntent.getBroadcast(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
