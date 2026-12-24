package com.example.data.local

import com.example.model.ChangeDirection
import com.example.model.CounterConfig
import com.example.model.FloatingOverlayConfig
import com.example.model.MonitorTarget
import com.example.model.QuietAlertEvent
import com.example.util.IntervalDurationHelper
import org.json.JSONArray
import org.json.JSONObject

internal object SettingsJsonCodec {

    fun decodeFloatingOverlayConfig(raw: String): FloatingOverlayConfig {
        if (raw.isBlank()) return FloatingOverlayConfig.FIXED
        return runCatching {
            val obj = JSONObject(raw)
            FloatingOverlayConfig(
                scalePercent = obj.optInt(
                    "scalePercent",
                    FloatingOverlayConfig.DEFAULT_SCALE_PERCENT,
                ),
                opacityPercent = obj.optInt(
                    "opacityPercent",
                    FloatingOverlayConfig.DEFAULT_OPACITY_PERCENT,
                ),
            ).normalized()
        }.getOrDefault(FloatingOverlayConfig.FIXED)
    }

    fun encodeFloatingOverlayConfig(config: FloatingOverlayConfig): String {
        val normalized = config.normalized()
        return JSONObject().apply {
            put("pinnedCounterKey", normalized.pinnedCounterKey)
            put("showStatusDot", normalized.showStatusDot)
            put("showCounterName", normalized.showCounterName)
            put("showCountValue", normalized.showCountValue)
            put("showDeltaChip", normalized.showDeltaChip)
            put("showVipButton", normalized.showVipButton)
            put("showRefreshButton", normalized.showRefreshButton)
            put("showMonitorToggleButton", normalized.showMonitorToggleButton)
            put("showCloseButton", normalized.showCloseButton)
            put("primaryTapAction", normalized.primaryTapAction.name)
            put("longPressAction", normalized.longPressAction.name)
            put("scalePercent", normalized.scalePercent)
            put("opacityPercent", normalized.opacityPercent)
        }.toString()
    }

    fun decodeCounterConfigs(raw: String): Map<String, CounterConfig> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != MonitorTarget.KEY_RED && key != MonitorTarget.KEY_FLEX) continue
                    val c = obj.optJSONObject(key) ?: continue
                    val intervalOverride = if (c.has("intervalSecondsOverride")) {
                        c.optInt("intervalSecondsOverride").takeIf {
                            it in IntervalDurationHelper.MIN_INTERVAL_SECONDS..IntervalDurationHelper.MAX_INTERVAL_SECONDS
                        }
                    } else null
                    val cooldown = c.optInt("alertCooldownSeconds", 0).coerceAtLeast(0)
                    val accent = if (c.has("accentColorArgb")) c.optLong("accentColorArgb") else null
                    val toneUri = if (c.has("alertToneUri") && !c.isNull("alertToneUri")) {
                        c.optString("alertToneUri")
                    } else null
                    val toneTitle = if (c.has("alertToneTitle") && !c.isNull("alertToneTitle")) {
                        c.optString("alertToneTitle")
                    } else null
                    val autoSmart = c.optBoolean("autoSmartMonitoringEnabled", false)
                    put(
                        key,
                        CounterConfig(
                            intervalSecondsOverride = intervalOverride,
                            alertCooldownSeconds = cooldown,
                            accentColorArgb = accent,
                            alertToneUri = toneUri,
                            alertToneTitle = toneTitle,
                            autoSmartMonitoringEnabled = autoSmart,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodeCounterConfigs(configs: Map<String, CounterConfig>): String {
        val obj = JSONObject()
        configs.forEach { (key, cfg) ->
            if (key != MonitorTarget.KEY_RED && key != MonitorTarget.KEY_FLEX) return@forEach
            obj.put(
                key,
                JSONObject().apply {
                    if (cfg.intervalSecondsOverride != null) {
                        put("intervalSecondsOverride", cfg.intervalSecondsOverride)
                    }
                    put("alertCooldownSeconds", cfg.alertCooldownSeconds)
                    if (cfg.accentColorArgb != null) {
                        put("accentColorArgb", cfg.accentColorArgb)
                    }
                    if (cfg.alertToneUri != null) {
                        put("alertToneUri", cfg.alertToneUri)
                    }
                    if (cfg.alertToneTitle != null) {
                        put("alertToneTitle", cfg.alertToneTitle)
                    }
                    if (cfg.autoSmartMonitoringEnabled) {
                        put("autoSmartMonitoringEnabled", true)
                    }
                },
            )
        }
        return obj.toString()
    }

    fun encodeQuietEvents(events: List<QuietAlertEvent>): String {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("counterKey", e.counterKey)
                    put("counterTitle", e.counterTitle)
                    put("previousCount", e.previousCount)
                    put("newCount", e.newCount)
                    put("delta", e.delta)
                    put("direction", e.direction.name)
                    put("timestampMs", e.timestampMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeQuietEvents(jsonStr: String): List<QuietAlertEvent> {
        if (jsonStr.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        QuietAlertEvent(
                            counterKey = o.optString("counterKey"),
                            counterTitle = o.optString("counterTitle"),
                            previousCount = o.optLong("previousCount"),
                            newCount = o.optLong("newCount"),
                            delta = o.optLong("delta"),
                            direction = runCatching {
                                ChangeDirection.valueOf(o.optString("direction"))
                            }.getOrDefault(ChangeDirection.INCREASED),
                            timestampMs = o.optLong("timestampMs"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
