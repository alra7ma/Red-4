package com.example.data

import com.example.data.local.MonitorSnapshotDao
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.local.SettingsDataStore
import com.example.data.web.CounterFetcher
import com.example.model.ChangeDirection
import com.example.model.CounterProfile
import com.example.model.FetchCounterResult
import com.example.model.MonitorPreferences
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import com.example.vip.SpecAnalyzer
import com.example.vip.VipRunArchiveStore
import com.example.vip.isFlexVipSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class MonitorRepositoryCheckHelper(
    private val snapshotDao: MonitorSnapshotDao,
    private val settingsStore: SettingsDataStore,
    private val counterFetcher: CounterFetcher,
    private val notificationHelper: NotificationHelper,
    private val vipRunArchiveStore: VipRunArchiveStore?,
    private val stateWriteMutex: Mutex,
    private val getPreferences: suspend () -> MonitorPreferences,
    private val getCounters: suspend () -> List<CounterProfile>,
) {
    private data class PendingAppOpenReading(
        val preset: com.example.model.MonitorPreset,
        val counterKey: String,
        val timestampMs: Long,
        val previousCount: Long?,
        val totalCount: Long,
        val delta: Long,
        val direction: ChangeDirection,
        val rawText: String,
        val source: String,
    )

    private val pendingAppOpenReadings = LinkedHashMap<String, PendingAppOpenReading>()

    suspend fun checkSingleCounter(
        target: CounterProfile,
        globalPrefs: MonitorPreferences,
        isAppOpenProbe: Boolean = false,
    ): CheckOutcome {
        val shouldCaptureVipSnapshot = globalPrefs.autoVipSnapshotOnDropEnabled
        val smartSchedule = resolveRedAutoSchedule(snapshotDao, target, System.currentTimeMillis())
        val (fetchResult, capturedParagraphsHtml) = counterFetcher.fetchCounterWithSnapshotOnIncrease(
            url = target.url,
            customSelector = target.cssSelector,
            previousCount = target.stats.lastKnownCount?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT },
            captureOnIncrease = shouldCaptureVipSnapshot,
            scanIntervalSeconds = smartSchedule?.intervalSeconds
                ?: target.effectiveIntervalSeconds(globalPrefs.intervalSeconds),
        )
        return stateWriteMutex.withLock {
            val latestPrefs = getPreferences()
            val freshTarget = getCounters().firstOrNull { it.key == target.key } ?: target
            val probeOnly = isAppOpenProbe && freshTarget.isMonitoringEnabled
            when (fetchResult) {
                is FetchCounterResult.Success -> {
                    val reading = fetchResult.reading
                    val validLastKnown = freshTarget.stats.lastKnownCount
                        ?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
                    val previousReadingWasZero = hasPrecedingZeroReadingForCounter(snapshotDao, freshTarget)
                    val minAlertDelta = freshTarget.effectiveMinAlertDelta

                    if (reading.totalCount < MonitorTarget.MIN_VALID_COUNT) {
                        if (probeOnly) {
                            return@withLock CheckOutcome(
                                direction = ChangeDirection.ERROR,
                                currentCount = validLastKnown,
                                previousCount = validLastKnown,
                                delta = 0L,
                                rawText = reading.rawCounterText,
                                errorMessage = "قراءة غير صالحة (${reading.totalCount}) — تم تجاهلها في فحص فتح التطبيق",
                                counterTitle = freshTarget.title,
                                minAlertDelta = minAlertDelta,
                                wasRecorded = false,
                            )
                        }
                        pendingAppOpenReadings.remove(freshTarget.key)
                        return@withLock recordExtractedReadingLocked(
                            target = freshTarget,
                            prefs = latestPrefs,
                            totalCount = reading.totalCount,
                            rawText = reading.rawCounterText,
                            source = reading.extractionSource,
                            timestampMs = reading.timestampMs,
                            insertSnapshotOnZero = true,
                        )
                    }

                    val pendingReading = pendingAppOpenReadings.remove(freshTarget.key)
                    val isLargeIncreaseFromSaved = validLastKnown != null &&
                        !previousReadingWasZero &&
                        (reading.totalCount - validLastKnown) >= minAlertDelta
                    val isLargeIncreaseFromPending = pendingReading != null &&
                        !previousReadingWasZero &&
                        (reading.totalCount - pendingReading.totalCount) >= minAlertDelta
                    val isLargeIncrease = isLargeIncreaseFromSaved || isLargeIncreaseFromPending

                    if (probeOnly && !isLargeIncrease) {
                        val probeDirection = when {
                            validLastKnown == null -> ChangeDirection.BASELINE
                            reading.totalCount > validLastKnown -> ChangeDirection.INCREASED
                            reading.totalCount < validLastKnown -> ChangeDirection.DECREASED
                            else -> ChangeDirection.UNCHANGED
                        }
                        val probeDelta = if (validLastKnown != null) reading.totalCount - validLastKnown else 0L
                        pendingAppOpenReadings[freshTarget.key] = PendingAppOpenReading(
                            preset = freshTarget.preset,
                            counterKey = freshTarget.key,
                            timestampMs = reading.timestampMs,
                            previousCount = validLastKnown,
                            totalCount = reading.totalCount,
                            delta = probeDelta,
                            direction = probeDirection,
                            rawText = reading.rawCounterText,
                            source = reading.extractionSource,
                        )
                        return@withLock CheckOutcome(
                            direction = probeDirection,
                            currentCount = reading.totalCount,
                            previousCount = validLastKnown,
                            delta = probeDelta,
                            rawText = reading.rawCounterText,
                            counterTitle = freshTarget.title,
                            minAlertDelta = minAlertDelta,
                            wasRecorded = false,
                        )
                    }

                    var baselineCountOverride: Long? = null
                    if (pendingReading != null && isLargeIncrease) {
                        snapshotDao.insertSnapshot(
                            MonitorSnapshotEntity(
                                monitorPreset = pendingReading.preset,
                                counterKey = pendingReading.counterKey,
                                timestampMs = pendingReading.timestampMs,
                                previousCount = pendingReading.previousCount,
                                currentCount = pendingReading.totalCount,
                                delta = pendingReading.delta,
                                direction = pendingReading.direction,
                                rawCounterText = pendingReading.rawText,
                                extractionSource = pendingReading.source,
                            )
                        )
                        baselineCountOverride = pendingReading.totalCount
                    }

                    val outcome = recordExtractedReadingLocked(
                        target = freshTarget,
                        prefs = latestPrefs,
                        totalCount = reading.totalCount,
                        rawText = reading.rawCounterText,
                        source = reading.extractionSource,
                        timestampMs = reading.timestampMs,
                        insertSnapshotOnZero = true,
                        baselineCountOverride = baselineCountOverride,
                    )
                    saveAutoVipSnapshotIfEligible(
                        shouldCaptureVipSnapshot = shouldCaptureVipSnapshot,
                        outcome = outcome,
                        previousReadingWasZero = previousReadingWasZero,
                        capturedParagraphsHtml = capturedParagraphsHtml,
                        freshTarget = freshTarget,
                    )
                    outcome
                }

                is FetchCounterResult.Failure -> {
                    val nowTs = System.currentTimeMillis()
                    val validLastKnown = freshTarget.stats.lastKnownCount?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
                    if (probeOnly) {
                        return@withLock CheckOutcome(
                            direction = ChangeDirection.ERROR,
                            currentCount = validLastKnown,
                            previousCount = validLastKnown,
                            delta = 0L,
                            rawText = "",
                            errorMessage = fetchResult.reason,
                            counterTitle = freshTarget.title,
                            minAlertDelta = freshTarget.effectiveMinAlertDelta,
                            wasRecorded = false,
                        )
                    }
                    settingsStore.recordCheckFailure(freshTarget.key, fetchResult.reason, nowTs)
                    snapshotDao.insertSnapshot(
                        MonitorSnapshotEntity(
                            monitorPreset = freshTarget.preset,
                            counterKey = freshTarget.key,
                            timestampMs = nowTs,
                            previousCount = validLastKnown,
                            currentCount = null,
                            delta = 0L,
                            direction = ChangeDirection.ERROR,
                            rawCounterText = fetchResult.rawSnippet,
                            extractionSource = "WEBVIEW",
                            errorMessage = fetchResult.reason,
                        )
                    )
                    CheckOutcome(
                        direction = ChangeDirection.ERROR,
                        currentCount = validLastKnown,
                        previousCount = validLastKnown,
                        delta = 0L,
                        rawText = "",
                        errorMessage = fetchResult.reason,
                        counterTitle = freshTarget.title,
                        minAlertDelta = freshTarget.effectiveMinAlertDelta,
                    )
                }
            }
        }
    }

    private suspend fun saveAutoVipSnapshotIfEligible(
        shouldCaptureVipSnapshot: Boolean,
        outcome: CheckOutcome,
        previousReadingWasZero: Boolean,
        capturedParagraphsHtml: String?,
        freshTarget: CounterProfile,
    ) {
        val archiveStore = vipRunArchiveStore ?: return
        if (!shouldCaptureVipSnapshot ||
            outcome.direction != ChangeDirection.INCREASED ||
            outcome.delta < MonitorTarget.INCREASE_ALERT_MIN_DELTA.toLong() ||
            previousReadingWasZero ||
            capturedParagraphsHtml.isNullOrBlank()
        ) {
            return
        }
        runCatching {
            val isFlexSource = freshTarget.key == MonitorTarget.KEY_FLEX ||
                isFlexVipSource(freshTarget.url)
            val vipResult = SpecAnalyzer.analyzeHtmlFast(
                rawHtml = capturedParagraphsHtml,
                includeExtendedPartitions = isFlexSource,
            )
            if (vipResult.acceptedCount > 0) {
                archiveStore.saveRun(
                    result = vipResult,
                    sourceTitle = "${freshTarget.title} (لقطة تلقائية)",
                    sourceUrl = freshTarget.url,
                    isAutoSnapshot = true,
                    isFirstAfterIncrease = true,
                )
            }
        }
    }

    suspend fun recordExtractedReadingLocked(
        target: CounterProfile,
        prefs: MonitorPreferences,
        totalCount: Long,
        rawText: String,
        source: String,
        timestampMs: Long,
        insertSnapshotOnZero: Boolean,
        baselineCountOverride: Long? = null,
    ): CheckOutcome {
        val latestStats = target.stats
        val validLastKnown = baselineCountOverride?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
            ?: latestStats.lastKnownCount?.takeIf { it >= MonitorTarget.MIN_VALID_COUNT }
        if (totalCount < MonitorTarget.MIN_VALID_COUNT) {
            val invalidReason = if (totalCount <= 0L) {
                "قراءة غير صالحة (0) — يُرجح خطأ مؤقت في خادم فودافون"
            } else {
                "قراءة غير صالحة ($totalCount) — أقل من ${MonitorTarget.MIN_VALID_COUNT} ولم تُحتسب كقراءة صحيحة"
            }
            settingsStore.recordCheckFailure(target.key, invalidReason, timestampMs)
            if (insertSnapshotOnZero) {
                snapshotDao.insertSnapshot(
                    MonitorSnapshotEntity(
                        monitorPreset = target.preset,
                        counterKey = target.key,
                        timestampMs = timestampMs,
                        previousCount = validLastKnown,
                        currentCount = null,
                        delta = 0L,
                        direction = ChangeDirection.ERROR,
                        rawCounterText = rawText,
                        extractionSource = source,
                        errorMessage = invalidReason,
                    )
                )
            }
            return CheckOutcome(
                direction = ChangeDirection.ERROR,
                currentCount = validLastKnown,
                previousCount = validLastKnown,
                delta = 0L,
                rawText = rawText,
                errorMessage = invalidReason,
                counterTitle = target.title,
                minAlertDelta = target.effectiveMinAlertDelta,
            )
        }

        val previousReadingWasZero = hasPrecedingZeroReadingForCounter(snapshotDao, target)
        val direction = when {
            validLastKnown == null -> ChangeDirection.BASELINE
            totalCount > validLastKnown -> ChangeDirection.INCREASED
            totalCount < validLastKnown -> ChangeDirection.DECREASED
            else -> ChangeDirection.UNCHANGED
        }
        val delta = if (validLastKnown != null) totalCount - validLastKnown else 0L

        settingsStore.recordCheckSuccess(
            counterKey = target.key,
            newCount = totalCount,
            previousCount = validLastKnown,
            delta = delta,
            direction = direction,
            rawText = rawText,
            source = source,
            timestampMs = timestampMs,
            minAlertDelta = target.effectiveMinAlertDelta,
            previousReadingWasZero = previousReadingWasZero,
        )

        snapshotDao.insertSnapshot(
            MonitorSnapshotEntity(
                monitorPreset = target.preset,
                counterKey = target.key,
                timestampMs = timestampMs,
                previousCount = validLastKnown,
                currentCount = totalCount,
                delta = delta,
                direction = direction,
                rawCounterText = rawText,
                extractionSource = source,
            )
        )

        dispatchAlertForCounterIfNeeded(
            settingsStore = settingsStore,
            notificationHelper = notificationHelper,
            target = target,
            prefs = prefs,
            previousCount = validLastKnown,
            newCount = totalCount,
            delta = delta,
            direction = direction,
            timestampMs = timestampMs,
            previousReadingWasZero = previousReadingWasZero,
        )

        return CheckOutcome(
            direction = direction,
            currentCount = totalCount,
            previousCount = validLastKnown,
            delta = delta,
            rawText = rawText,
            counterTitle = target.title,
            minAlertDelta = target.effectiveMinAlertDelta,
        )
    }
}
