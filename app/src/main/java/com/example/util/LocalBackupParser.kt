package com.example.util

import com.example.model.AppThemeMode
import com.example.model.AppThemePalette
import com.example.model.ChangeDirection
import com.example.model.CounterConfig
import com.example.model.CounterStats
import com.example.model.FloatingOverlayConfig
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.model.QuietAlertEvent
import com.example.vip.ExtractionMode
import com.example.vip.VipRunArchiveSerializer
import com.example.vip.VipVaultSerializer
import org.json.JSONArray
import org.json.JSONObject

internal fun parseLocalBackupPayload(jsonText: String): LocalBackupPayload? {
    if (jsonText.isBlank()) return null
    return runCatching {
        val root = JSONObject(jsonText)
        val hasRecognizedStructure = root.has("version") ||
            root.has("activeCounterKey") ||
            root.has("intervalSeconds") ||
            root.has("snapshots") ||
            root.has("counterStats") ||
            root.has("reserveUsers")
        if (!hasRecognizedStructure) return null

        val version = root.optInt("version", 1).coerceAtLeast(1)

        val configsMap = mutableMapOf<String, CounterConfig>()
        val configsObj = root.optJSONObject("counterConfigs")
        if (configsObj != null) {
            val keys = configsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (!isBackupSupportedCounterKey(key)) continue
                val c = configsObj.optJSONObject(key) ?: continue
                val intervalOverride = if (c.has("intervalSecondsOverride") && !c.isNull("intervalSecondsOverride")) {
                    c.optInt("intervalSecondsOverride").takeIf {
                        it in IntervalDurationHelper.MIN_INTERVAL_SECONDS..IntervalDurationHelper.MAX_INTERVAL_SECONDS
                    }
                } else null
                val cooldown = c.optInt("alertCooldownSeconds", 0).coerceAtLeast(0)
                val accent = if (c.has("accentColorArgb") && !c.isNull("accentColorArgb")) {
                    c.optLong("accentColorArgb")
                } else null
                val toneUri = if (c.has("alertToneUri") && !c.isNull("alertToneUri")) {
                    c.optString("alertToneUri")
                } else null
                val toneTitle = if (c.has("alertToneTitle") && !c.isNull("alertToneTitle")) {
                    c.optString("alertToneTitle")
                } else null
                val autoSmart = c.optBoolean("autoSmartMonitoringEnabled", false)
                configsMap[key] = CounterConfig(
                    intervalSecondsOverride = intervalOverride,
                    alertCooldownSeconds = cooldown,
                    accentColorArgb = accent,
                    alertToneUri = toneUri,
                    alertToneTitle = toneTitle,
                    autoSmartMonitoringEnabled = autoSmart,
                )
            }
        }

        val statsMap = mutableMapOf<String, CounterStats>()
        val statsObj = root.optJSONObject("counterStats")
        if (statsObj != null) {
            val keys = statsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (!isBackupSupportedCounterKey(key)) continue
                val s = statsObj.optJSONObject(key) ?: continue
                statsMap[key] = CounterStats(
                    lastKnownCount = optBackupNullableLong(s, "lastKnownCount")?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT },
                    previousCount = optBackupNullableLong(s, "previousCount")?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT },
                    lastDelta = s.optLong("lastDelta", 0L),
                    lastDirection = runCatching {
                        ChangeDirection.valueOf(s.optString("lastDirection", ChangeDirection.UNCHANGED.name))
                    }.getOrDefault(ChangeDirection.UNCHANGED),
                    lastRawText = s.optString("lastRawText", ""),
                    lastExtractionSource = s.optString("lastExtractionSource", ""),
                    lastCheckTimestampMs = optBackupNullableLong(s, "lastCheckTimestampMs"),
                    lastChangedTimestampMs = optBackupNullableLong(s, "lastChangedTimestampMs"),
                    lastSuddenIncreaseTimestampMs = optBackupNullableLong(s, "lastSuddenIncreaseTimestampMs"),
                    lastAlertTimestampMs = optBackupNullableLong(s, "lastAlertTimestampMs"),
                    lastErrorMessage = if (s.has("lastErrorMessage") && !s.isNull("lastErrorMessage")) {
                        s.optString("lastErrorMessage").takeIf { it.isNotEmpty() }
                    } else null,
                    totalChecksCount = s.optInt("totalChecksCount", 0).coerceAtLeast(0),
                    increaseAlertsCount = s.optInt("increaseAlertsCount", 0).coerceAtLeast(0),
                    decreaseEventsCount = s.optInt("decreaseEventsCount", 0).coerceAtLeast(0),
                    minObservedCount = optBackupNullableLong(s, "minObservedCount")?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT },
                    maxObservedCount = optBackupNullableLong(s, "maxObservedCount")?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT },
                )
            }
        }

        val snapshotsArr = root.optJSONArray("snapshots") ?: JSONArray()
        val snapshots = buildList {
            for (i in 0 until snapshotsArr.length()) {
                val o = snapshotsArr.optJSONObject(i) ?: continue
                val key = o.optString("counterKey").trim()
                if (!isBackupSupportedCounterKey(key)) continue
                val preset = if (key == MonitorTarget.KEY_FLEX) {
                    MonitorPreset.VODAFONE_FLEX
                } else {
                    MonitorPreset.VODAFONE_RED
                }
                val direction = runCatching {
                    ChangeDirection.valueOf(o.optString("direction", ChangeDirection.UNCHANGED.name))
                }.getOrDefault(ChangeDirection.UNCHANGED)
                val rawCurrentCount = optBackupNullableLong(o, "currentCount")
                val rawPrevCount = optBackupNullableLong(o, "previousCount")?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
                val isInvalidLowCurrent = rawCurrentCount != null && rawCurrentCount < MonitorTarget.MIN_VALID_COUNT
                val normalizedCurrent = rawCurrentCount?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
                val normalizedDirection = when {
                    isInvalidLowCurrent -> ChangeDirection.ERROR
                    rawPrevCount == null && normalizedCurrent != null && direction != ChangeDirection.ERROR -> ChangeDirection.BASELINE
                    else -> direction
                }
                val normalizedDelta = if (isInvalidLowCurrent || rawPrevCount == null) 0L else o.optLong("delta", 0L)
                val rawErr = if (o.has("errorMessage") && !o.isNull("errorMessage")) {
                    o.optString("errorMessage").takeIf { it.isNotEmpty() }
                } else null
                add(
                    BackupSnapshot(
                        monitorPreset = preset,
                        counterKey = key,
                        timestampMs = o.optLong("timestampMs", 0L),
                        previousCount = rawPrevCount,
                        currentCount = normalizedCurrent,
                        delta = normalizedDelta,
                        direction = normalizedDirection,
                        rawCounterText = o.optString("rawCounterText", ""),
                        extractionSource = o.optString("extractionSource", ""),
                        errorMessage = if (isInvalidLowCurrent) {
                            rawErr ?: if (rawCurrentCount <= 0L) {
                                "قراءة غير صالحة (0)"
                            } else {
                                "قراءة غير صالحة ($rawCurrentCount) — أقل من ${MonitorTarget.MIN_VALID_COUNT}"
                            }
                        } else {
                            rawErr
                        },
                    )
                )
            }
        }.sortedBy { it.timestampMs }

        val quietEventsArr = root.optJSONArray("quietPendingEvents")
        val quietPendingEvents = if (quietEventsArr != null) {
            buildList {
                for (i in 0 until quietEventsArr.length()) {
                    val o = quietEventsArr.optJSONObject(i) ?: continue
                    val key = o.optString("counterKey").trim()
                    if (!isBackupSupportedCounterKey(key)) continue
                    add(
                        QuietAlertEvent(
                            counterKey = key,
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
        } else {
            emptyList()
        }

        val vipVaultEntries = if (root.has("vipVaultEntries") && !root.isNull("vipVaultEntries")) {
            val arr = root.optJSONArray("vipVaultEntries")
            if (arr != null) VipVaultSerializer.parse(arr.toString()) else emptyList()
        } else null

        val vipArchivedRuns = if (root.has("vipArchivedRuns") && !root.isNull("vipArchivedRuns")) {
            val arr = root.optJSONArray("vipArchivedRuns")
            if (arr != null) VipRunArchiveSerializer.decodeList(arr.toString()) else emptyList()
        } else null

        val vipSpecPreferences = root.optJSONObject("vipSpecPreferences")?.let { sp ->
            val rawVipUrl = sp.optString("targetUrl", MonitorTarget.RED_URL)
            BackupVipSpecPreferences(
                targetUrl = if (rawVipUrl == MonitorTarget.FLEX_URL) MonitorTarget.FLEX_URL else MonitorTarget.RED_URL,
                extractionMode = runCatching {
                    ExtractionMode.valueOf(sp.optString("extractionMode", ExtractionMode.BATCH28_UPWARD_SCROLL.name))
                }.getOrDefault(ExtractionMode.BATCH28_UPWARD_SCROLL),
                liteExtractionMode = sp.optBoolean("liteExtractionMode", true),
            )
        }

        val reserveUsers = if (root.has("reserveUsers") && !root.isNull("reserveUsers")) {
            val arr = root.optJSONArray("reserveUsers")
            if (arr != null) {
                buildList<ReserveUserProfile> {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val nationalId = obj.optString("nationalId").filter { it.isDigit() }
                        val firstName = obj.optString("firstName").trim()
                        val lastName = obj.optString("lastName").trim()
                        if (nationalId.isNotEmpty() && (firstName.isNotEmpty() || lastName.isNotEmpty())) {
                            add(
                                ReserveUserProfile(
                                    id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                    nationalId = nationalId,
                                    firstName = firstName,
                                    lastName = lastName,
                                    paymentProofOption = PaymentProofOption.fromStored(
                                        obj.optString("paymentProofOption"),
                                    ),
                                ),
                            )
                        }
                    }
                }
            } else {
                emptyList()
            }
        } else {
            null
        }

        val reserveUsersPin = root.optJSONObject("reserveUsersPin")?.let { obj ->
            val salt = obj.optString("saltBase64", "").trim()
            val hash = obj.optString("hashBase64", "").trim()
            if (salt.isNotEmpty() && hash.isNotEmpty()) {
                ReserveUsersPinBackup(saltBase64 = salt, hashBase64 = hash)
            } else {
                null
            }
        }

        val theme = runCatching {
            AppThemeMode.valueOf(root.optString("themeMode", AppThemeMode.SYSTEM.name))
        }.getOrDefault(AppThemeMode.SYSTEM)
        val palette = AppThemePalette.CARBON_DARK

        val rawActiveKey = root.optString("activeCounterKey", MonitorTarget.KEY_RED)
        val activeKey = if (rawActiveKey == MonitorTarget.KEY_FLEX ||
            root.optString("monitorPreset") == MonitorPreset.VODAFONE_FLEX.name
        ) {
            MonitorTarget.KEY_FLEX
        } else {
            MonitorTarget.KEY_RED
        }
        val resolvedPreset = if (activeKey == MonitorTarget.KEY_FLEX) {
            MonitorPreset.VODAFONE_FLEX
        } else {
            MonitorPreset.VODAFONE_RED
        }

        val floatingObj = root.optJSONObject("floatingOverlayConfig")
        val floatingCfg = if (floatingObj != null) {
            FloatingOverlayConfig(
                scalePercent = floatingObj.optInt(
                    "scalePercent",
                    FloatingOverlayConfig.DEFAULT_SCALE_PERCENT,
                ),
                opacityPercent = floatingObj.optInt(
                    "opacityPercent",
                    FloatingOverlayConfig.DEFAULT_OPACITY_PERCENT,
                ),
            ).normalized()
        } else {
            FloatingOverlayConfig.FIXED
        }

        val monitoredArr = root.optJSONArray("monitoredCounterKeys")
        val monitoredCounterKeys = if (monitoredArr != null) {
            buildSet {
                for (i in 0 until monitoredArr.length()) {
                    val k = monitoredArr.optString(i).trim()
                    if (isBackupSupportedCounterKey(k)) add(k)
                }
            }
        } else {
            emptySet()
        }

        val rawMonitorPrefsMap = mutableMapOf<String, RawPreferenceValue>()
        val rawPrefsObj = root.optJSONObject("rawMonitorPreferences")
        if (rawPrefsObj != null) {
            val keys = rawPrefsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val entry = rawPrefsObj.optJSONObject(key) ?: continue
                decodeRawPreferenceValue(entry)?.let { rawMonitorPrefsMap[key] = it }
            }
        }

        LocalBackupPayload(
            activeCounterKey = activeKey,
            intervalSeconds = root.optInt("intervalSeconds", 60).coerceIn(
                IntervalDurationHelper.MIN_INTERVAL_SECONDS,
                IntervalDurationHelper.MAX_INTERVAL_SECONDS,
            ),
            notifyOnIncrease = true,
            notifyOnDecrease = false,
            flashDropAlertEnabled = root.optBoolean("flashDropAlertEnabled", true),
            flashDropMinDelta = MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong(),
            quietHoursEnabled = root.optBoolean("quietHoursEnabled", false),
            quietStartMinutes = root.optInt("quietStartMinutes", 23 * 60).coerceIn(0, 23 * 60 + 59),
            quietEndMinutes = root.optInt("quietEndMinutes", 8 * 60).coerceIn(0, 23 * 60 + 59),
            morningSummaryEnabled = root.optBoolean("morningSummaryEnabled", true),
            soundEnabled = true,
            vibrationEnabled = root.optBoolean("vibrationEnabled", true),
            showPersistentNotification = root.optBoolean("showPersistentNotification", true),
            themeMode = theme,
            themePalette = palette,
            autoVipSnapshotOnDropEnabled = root.optBoolean("autoVipSnapshotOnDropEnabled", true),
            floatingOverlayConfig = floatingCfg,
            counterConfigs = configsMap,
            version = version,
            exportedAtMs = root.optLong("exportedAtMs", 0L),
            monitorPreset = resolvedPreset,
            isMonitoringEnabled = root.optBoolean("isMonitoringEnabled", false),
            alertToneUri = root.optString("alertToneUri", ""),
            alertToneTitle = root.optString("alertToneTitle", "النغمة الافتراضية")
                .ifBlank { "النغمة الافتراضية" },
            hasCompletedOnboarding = root.optBoolean("hasCompletedOnboarding", true),
            floatingOverlayEnabled = root.optBoolean("floatingOverlayEnabled", true),
            quietPendingEvents = quietPendingEvents,
            lastMorningSummaryDateKey = root.optString("lastMorningSummaryDateKey", ""),
            counterStats = statsMap,
            snapshots = snapshots,
            vipVaultEntries = vipVaultEntries,
            vipArchivedRuns = vipArchivedRuns,
            vipSpecPreferences = vipSpecPreferences,
            monitoredCounterKeys = monitoredCounterKeys,
            rawMonitorPreferences = rawMonitorPrefsMap,
            alertToneData = root.optJSONObject("alertToneData")?.let { obj ->
                val b64 = obj.optString("base64Data", "")
                if (b64.isBlank()) null
                else BackupAlertToneData(
                    fileName = obj.optString("fileName", "alert_tone.mp3"),
                    mimeType = obj.optString("mimeType", "audio/mpeg"),
                    base64Data = b64,
                )
            },
            counterAlertToneData = buildMap {
                val tonesObj = root.optJSONObject("counterAlertToneData")
                if (tonesObj != null) {
                    val keys = tonesObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (!isBackupSupportedCounterKey(key)) continue
                        val obj = tonesObj.optJSONObject(key) ?: continue
                        val b64 = obj.optString("base64Data", "")
                        if (b64.isNotBlank()) {
                            put(
                                key,
                                BackupAlertToneData(
                                    fileName = obj.optString("fileName", "alert_tone.mp3"),
                                    mimeType = obj.optString("mimeType", "audio/mpeg"),
                                    base64Data = b64,
                                ),
                            )
                        }
                    }
                }
            },
            reserveUsers = reserveUsers,
            reserveUsersPin = reserveUsersPin,
        )
    }.getOrNull()
}

internal fun isBackupSupportedCounterKey(key: String): Boolean =
    key == MonitorTarget.KEY_RED || key == MonitorTarget.KEY_FLEX

private fun decodeRawPreferenceValue(obj: JSONObject): RawPreferenceValue? {
    if (!obj.has("value") || obj.isNull("value")) return null
    return when (obj.optString("type")) {
        "boolean" -> RawPreferenceValue.BoolVal(obj.optBoolean("value"))
        "int" -> RawPreferenceValue.IntVal(obj.optInt("value"))
        "long" -> RawPreferenceValue.LongVal(obj.optLong("value"))
        "float" -> RawPreferenceValue.FloatVal(obj.optDouble("value").toFloat())
        "double" -> RawPreferenceValue.DoubleVal(obj.optDouble("value"))
        "string" -> RawPreferenceValue.StringVal(obj.optString("value"))
        "stringSet" -> {
            val arr = obj.optJSONArray("value") ?: return null
            RawPreferenceValue.StringSetVal(
                buildSet {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                },
            )
        }
        else -> null
    }
}

private fun optBackupNullableLong(obj: JSONObject, key: String): Long? {
    if (!obj.has(key) || obj.isNull(key)) return null
    return obj.optLong(key)
}
