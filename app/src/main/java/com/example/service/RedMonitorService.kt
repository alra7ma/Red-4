package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.IBinder
import com.example.RedCounterApp
import com.example.data.MonitorRepository
import com.example.model.CounterProfile
import com.example.model.MonitorTarget
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RedMonitorService : Service() {

    companion object {
        const val ACTION_START = "com.example.action.START_MONITOR"
        const val ACTION_STOP = "com.example.action.STOP_MONITOR"
        const val ACTION_STOP_COUNTER = "com.example.action.STOP_COUNTER_MONITOR"
        const val ACTION_CHECK_NOW = "com.example.action.CHECK_NOW"
        const val ACTION_SYNC_NOTIFICATION = "com.example.action.SYNC_NOTIFICATION"
        const val EXTRA_COUNTER_KEY = "extra_counter_key"
        private const val EXTRA_USE_FOREGROUND = RedMonitorServiceControls.EXTRA_USE_FOREGROUND
        private const val CYCLE_LOCK_TIMEOUT_MS = RedMonitorServiceControls.CYCLE_LOCK_TIMEOUT_MS

        @Volatile
        private var intentionalStopRequested: Boolean = false

        fun hasActiveNetwork(context: Context): Boolean =
            RedMonitorServiceControls.hasActiveNetwork(context)

        fun start(
            context: Context,
            showPersistentNotification: Boolean = true,
            counterKey: String? = null,
        ): Boolean {
            intentionalStopRequested = false
            return RedMonitorServiceControls.start(context, showPersistentNotification, counterKey)
        }

        fun syncNotificationMode(context: Context, showPersistentNotification: Boolean): Boolean {
            intentionalStopRequested = false
            return RedMonitorServiceControls.syncNotificationMode(context, showPersistentNotification)
        }

        fun stopCounter(
            context: Context,
            counterKey: String,
            showPersistentNotification: Boolean = true,
        ): Boolean = RedMonitorServiceControls.stopCounter(context, counterKey, showPersistentNotification)

        fun stop(context: Context) {
            intentionalStopRequested = true
            cancelWatchdog(context.applicationContext)
            runCatching {
                context.stopService(Intent(context, RedMonitorService::class.java))
            }
        }

        fun triggerImmediateCheck(
            context: Context,
            showPersistentNotification: Boolean = true,
            counterKey: String? = null,
        ): Boolean {
            intentionalStopRequested = false
            return RedMonitorServiceControls.triggerImmediateCheck(context, showPersistentNotification, counterKey)
        }

        fun scheduleWatchdog(context: Context, delayMs: Long) =
            RedMonitorServiceControls.scheduleWatchdog(context, delayMs)

        fun cancelWatchdog(context: Context) =
            RedMonitorServiceControls.cancelWatchdog(context)
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorLoopJob: Job? = null

    @Volatile
    private var keepRunning: Boolean = false

    @Volatile
    private var isPausedForNoInternet: Boolean = false

    @Volatile
    private var latestStartId: Int = 0

    @Volatile
    private var currentForegroundNotifId: Int = 0

    private val networkAvailableFlow = MutableStateFlow(true)

    private lateinit var wakeLocks: RedMonitorWakeLocks
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private lateinit var repository: MonitorRepository
    private lateinit var notificationHelper: NotificationHelper

    override fun onCreate() {
        super.onCreate()
        val app = application as RedCounterApp
        wakeLocks = RedMonitorWakeLocks(this)
        repository = app.container.repository
        notificationHelper = app.container.notificationHelper
        notificationHelper.createChannels()
        networkAvailableFlow.value = hasActiveNetwork(this)
        registerNetworkRecoveryCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        val startedAsForeground = intent?.getBooleanExtra(EXTRA_USE_FOREGROUND, false) == true
        val targetCounterKey = intent?.getStringExtra(EXTRA_COUNTER_KEY)?.takeIf { it.isNotBlank() }
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoring()
                return START_NOT_STICKY
            }
            ACTION_STOP_COUNTER -> {
                serviceScope.launch {
                    if (targetCounterKey != null) {
                        repository.setCounterMonitoringEnabled(targetCounterKey, false)
                    }
                    val (prefs, counters) = repository.prefsAndCountersFlow.first()
                    val monitored = counters.filter { it.isMonitoringEnabled }
                    if (monitored.isEmpty()) {
                        stopMonitoring()
                    } else {
                        syncNotificationsAndForeground(
                            showPersistent = prefs.showPersistentNotification,
                            counters = counters,
                            globalIntervalSeconds = prefs.intervalSeconds,
                            pausedNoInternet = isPausedForNoInternet,
                        )
                        val delayMs = repository.computeNextLoopDelayMs()
                        scheduleWatchdog(applicationContext, delayMs + 45_000L)
                        monitorLoopJob?.cancel()
                        monitorLoopJob = null
                        startMonitoringLoop()
                    }
                }
            }
            ACTION_SYNC_NOTIFICATION -> {
                intentionalStopRequested = false
                keepRunning = true
                val online = hasActiveNetwork(this)
                networkAvailableFlow.value = online
                isPausedForNoInternet = !online
                repository.setPausedNoInternet(!online)
                if (startedAsForeground) {
                    ensureForegroundPlaceholder(isPausedNoInternet = !online, preferredCounterKey = targetCounterKey)
                }
                if (!online) releaseLocks()
                serviceScope.launch {
                    val (prefs, counters) = repository.prefsAndCountersFlow.first()
                    if (counters.none { it.isMonitoringEnabled }) {
                        stopMonitoring()
                        return@launch
                    }
                    syncNotificationsAndForeground(
                        showPersistent = prefs.showPersistentNotification,
                        counters = counters,
                        globalIntervalSeconds = prefs.intervalSeconds,
                        pausedNoInternet = isPausedForNoInternet,
                    )
                    if (monitorLoopJob?.isActive != true) {
                        startMonitoringLoop()
                    }
                }
            }
            ACTION_CHECK_NOW -> {
                intentionalStopRequested = false
                keepRunning = true
                val online = hasActiveNetwork(this)
                networkAvailableFlow.value = online
                if (!online) {
                    if (startedAsForeground) {
                        ensureForegroundPlaceholder(isPausedNoInternet = true, preferredCounterKey = targetCounterKey)
                    }
                    serviceScope.launch { enterOfflinePauseState() }
                    if (monitorLoopJob?.isActive != true) {
                        startMonitoringLoop()
                    }
                    return START_STICKY
                }
                isPausedForNoInternet = false
                repository.setPausedNoInternet(false)
                if (startedAsForeground) {
                    ensureForegroundPlaceholder(isPausedNoInternet = false, preferredCounterKey = targetCounterKey)
                }
                serviceScope.launch {
                    runSingleCycleSafely(
                        respectPerCounterIntervals = false,
                        targetCounterKey = targetCounterKey,
                    )
                    if (!isPausedForNoInternet) {
                        repository.computeNextLoopDelayMs()
                    }
                    val (_, postCounters) = repository.prefsAndCountersFlow.first()
                    if (postCounters.any { it.isMonitoringEnabled }) {
                        if (monitorLoopJob?.isActive != true) {
                            startMonitoringLoop()
                        }
                    } else {
                        stopMonitoring(clearCounterFlags = false)
                    }
                }
            }
            else -> {
                intentionalStopRequested = false
                keepRunning = true
                val online = hasActiveNetwork(this)
                networkAvailableFlow.value = online
                isPausedForNoInternet = !online
                if (startedAsForeground) {
                    ensureForegroundPlaceholder(isPausedNoInternet = !online, preferredCounterKey = targetCounterKey)
                }
                if (!online) releaseLocks()
                serviceScope.launch {
                    if (targetCounterKey != null) {
                        repository.setCounterMonitoringEnabled(targetCounterKey, true)
                    }
                    val nextDelayMs = repository.computeNextLoopDelayMs()
                    scheduleWatchdog(applicationContext, nextDelayMs + 45_000L)
                    if (monitorLoopJob?.isActive == true) {
                        monitorLoopJob?.cancel()
                        monitorLoopJob = null
                    }
                    startMonitoringLoop()
                }
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (keepRunning) {
            scheduleWatchdog(applicationContext, 1_500L)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        val shouldScheduleFallback = keepRunning
        keepRunning = false
        monitorLoopJob?.cancel()
        monitorLoopJob = null
        releaseLocks()
        repository.setServiceRunning(false)
        if (shouldScheduleFallback) {
            scheduleWatchdog(applicationContext, 60_000L)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        notificationHelper.cancelServiceStatusNotification()
        stopSelf(startId)
    }

    private fun registerNetworkRecoveryCallback() {
        runCatching {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    handleConnectivityTransition()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    handleConnectivityTransition()
                }

                override fun onLost(network: Network) {
                    handleConnectivityTransition()
                }
            }
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    private fun handleConnectivityTransition() {
        if (!keepRunning) return
        val online = hasActiveNetwork(this@RedMonitorService)
        networkAvailableFlow.value = online
        serviceScope.launch {
            if (!keepRunning) return@launch
            if (!online) {
                if (!isPausedForNoInternet) {
                    enterOfflinePauseState()
                }
            } else if (isPausedForNoInternet) {
                isPausedForNoInternet = false
                repository.setPausedNoInternet(false)
                monitorLoopJob?.cancel()
                monitorLoopJob = null
                startMonitoringLoop()
            }
        }
    }

    private suspend fun enterOfflinePauseState() {
        isPausedForNoInternet = true
        networkAvailableFlow.value = false
        repository.setPausedNoInternet(true)
        releaseLocks()
        val (prefs, counters) = repository.prefsAndCountersFlow.first()
        syncNotificationsAndForeground(
            showPersistent = prefs.showPersistentNotification,
            counters = counters,
            globalIntervalSeconds = prefs.intervalSeconds,
            pausedNoInternet = true,
        )
    }

    private fun unregisterNetworkRecoveryCallback() {
        runCatching {
            val cb = networkCallback ?: return
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.unregisterNetworkCallback(cb)
            networkCallback = null
        }
    }

    private fun acquireLocks(timeoutMs: Long = CYCLE_LOCK_TIMEOUT_MS) = wakeLocks.acquire(timeoutMs)

    private fun releaseLocks() = wakeLocks.release()

    private fun ensureForegroundPlaceholder(
        isPausedNoInternet: Boolean = false,
        preferredCounterKey: String? = null,
    ) {
        currentForegroundNotifId = ensureRedForegroundPlaceholder(notificationHelper, isPausedNoInternet)
    }

    private fun syncNotificationsAndForeground(
        showPersistent: Boolean,
        counters: List<CounterProfile>,
        globalIntervalSeconds: Int,
        pausedNoInternet: Boolean,
    ) {
        currentForegroundNotifId = syncRedNotificationsAndForeground(
            notificationHelper = notificationHelper,
            keepRunning = keepRunning,
            showPersistent = showPersistent,
            counters = counters,
            globalIntervalSeconds = globalIntervalSeconds,
            pausedNoInternet = pausedNoInternet,
        )
    }

    private fun startMonitoringLoop() {
        if (monitorLoopJob?.isActive == true) return
        repository.setServiceRunning(true)

        monitorLoopJob = serviceScope.launch {
            while (keepRunning) {
                val (_, currentCounters) = repository.prefsAndCountersFlow.first()
                if (currentCounters.none { it.isMonitoringEnabled }) {
                    stopMonitoring(clearCounterFlags = false)
                    break
                }

                if (!hasActiveNetwork(this@RedMonitorService)) {
                    enterOfflinePauseState()
                    networkAvailableFlow.first { it }
                    if (!keepRunning) break
                    isPausedForNoInternet = false
                    repository.setPausedNoInternet(false)
                }

                runSingleCycleSafely(respectPerCounterIntervals = true)

                val (_, postCounters) = repository.prefsAndCountersFlow.first()
                if (postCounters.none { it.isMonitoringEnabled }) {
                    stopMonitoring(clearCounterFlags = false)
                    break
                }

                if (isPausedForNoInternet || !hasActiveNetwork(this@RedMonitorService)) {
                    enterOfflinePauseState()
                    networkAvailableFlow.first { it }
                    continue
                }

                val delayMs = repository.computeNextLoopDelayMs()
                scheduleWatchdog(applicationContext, delayMs + 45_000L)
                delay(delayMs)
            }
        }
    }

    private suspend fun runSingleCycleSafely(
        respectPerCounterIntervals: Boolean = false,
        targetCounterKey: String? = null,
    ) {
        acquireLocks(CYCLE_LOCK_TIMEOUT_MS)
        try {
            if (!hasActiveNetwork(this)) {
                enterOfflinePauseState()
                return
            }

            val (prePrefs, preCounters) = repository.prefsAndCountersFlow.first()
            syncNotificationsAndForeground(
                showPersistent = prePrefs.showPersistentNotification,
                counters = preCounters,
                globalIntervalSeconds = prePrefs.intervalSeconds,
                pausedNoInternet = false,
            )

            repository.performCounterCheck(
                respectPerCounterIntervals = respectPerCounterIntervals,
                targetCounterKey = targetCounterKey,
            )

            if (!hasActiveNetwork(this)) {
                enterOfflinePauseState()
                return
            }

            val (postPrefs, postCounters) = repository.prefsAndCountersFlow.first()
            syncNotificationsAndForeground(
                showPersistent = postPrefs.showPersistentNotification,
                counters = postCounters,
                globalIntervalSeconds = postPrefs.intervalSeconds,
                pausedNoInternet = false,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            if (!hasActiveNetwork(this)) {
                runCatching { enterOfflinePauseState() }
            }
        } finally {
            releaseLocks()
        }
    }

    private fun stopMonitoring(clearCounterFlags: Boolean = true) {
        intentionalStopRequested = true
        keepRunning = false
        isPausedForNoInternet = false
        currentForegroundNotifId = 0
        cancelWatchdog(applicationContext)
        unregisterNetworkRecoveryCallback()
        monitorLoopJob?.cancel()
        monitorLoopJob = null
        releaseLocks()
        serviceScope.launch {
            withContext(NonCancellable) {
                repository.setPausedNoInternet(false)
                if (clearCounterFlags) {
                    val allCounters = repository.getCountersSnapshot()
                    allCounters.filter { it.isMonitoringEnabled }.forEach { counter ->
                        repository.setCounterMonitoringEnabled(counter.key, false)
                    }
                }
                repository.setServiceRunning(false)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            notificationHelper.cancelServiceStatusNotification()
            val id = latestStartId
            if (id > 0) stopSelf(id) else stopSelf()
        }
    }

    override fun onDestroy() {
        val restartNeeded = keepRunning && !intentionalStopRequested
        keepRunning = false
        monitorLoopJob?.cancel()
        unregisterNetworkRecoveryCallback()
        releaseLocks()
        repository.setPausedNoInternet(false)
        repository.setServiceRunning(false)
        notificationHelper.cancelServiceStatusNotification()
        serviceScope.cancel()
        if (restartNeeded) {
            scheduleWatchdog(applicationContext, 1_500L)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
