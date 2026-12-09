package dev.phonetaskmanager

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.phonetaskmanager.bg.Background
import dev.phonetaskmanager.core.AlertSettings
import dev.phonetaskmanager.core.HistPoint
import dev.phonetaskmanager.core.UsageSummary
import dev.phonetaskmanager.data.AlertStore
import dev.phonetaskmanager.data.HistoryStore
import dev.phonetaskmanager.ui.startOfDay
import dev.phonetaskmanager.widget.PulseWidget
import dev.phonetaskmanager.widget.WidgetData
import dev.phonetaskmanager.data.AppEntry
import dev.phonetaskmanager.data.AppExtra
import dev.phonetaskmanager.data.AppSize
import dev.phonetaskmanager.data.AppsRepository
import dev.phonetaskmanager.data.DataUse
import dev.phonetaskmanager.data.DeviceInfoReader
import dev.phonetaskmanager.data.InfoSection
import dev.phonetaskmanager.data.MemoryReader
import dev.phonetaskmanager.data.Monitor
import dev.phonetaskmanager.data.PerfState
import dev.phonetaskmanager.data.SpeedTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Update speed, like Task Manager's View > Update speed. */
enum class UpdateSpeed(val label: String, val ms: Long) {
    High("High (0.5 s)", 500),
    Normal("Normal (1 s)", 1000),
    Low("Low (4 s)", 4000),
    Paused("Paused", 0),
}

enum class HistoryRange(val label: String) { Today("Today"), Week("7 days"), Month("30 days") }

/** Range of the History page (the saved background readings). */
enum class TrendRange(val label: String) { Today("Today"), Week("7 days") }

data class TrendState(
    val loaded: Boolean = false,
    val range: TrendRange = TrendRange.Today,
    val startMs: Long = 0,
    val points: List<HistPoint> = emptyList(),
)

data class AppsState(
    val loading: Boolean = true,
    val apps: List<AppEntry> = emptyList(),
    val sizes: Map<String, AppSize> = emptyMap(),
    val sizesLoading: Boolean = false,
    val today: UsageSummary? = null,
    /** Apps with a foreground service still running according to the last 3 days of the usage log. */
    val services: Map<String, Set<String>> = emptyMap(),
    val dataByUid30d: Map<Int, DataUse> = emptyMap(),
    val lastUsed: Map<String, Long> = emptyMap(),
)

data class HistoryState(
    val loading: Boolean = false,
    val range: HistoryRange = HistoryRange.Today,
    val foregroundMs: Map<String, Long> = emptyMap(),
    val opens: Map<String, Int> = emptyMap(),
    val unlocks: Int? = null,
    val dataByUid: Map<Int, DataUse> = emptyMap(),
    val deviceData: DataUse? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    val monitor = Monitor(app)
    val repo = AppsRepository(app)
    private val deviceReader = DeviceInfoReader(app)

    val speed = MutableStateFlow(UpdateSpeed.Normal)

    /** Samples only while the screen is visible (WhileSubscribed) and not paused. */
    val perf: StateFlow<PerfState> = speed
        .flatMapLatest { s -> if (s == UpdateSpeed.Paused) emptyFlow() else monitor.samples(s.ms) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), monitor.state)

    val usageAccess = MutableStateFlow(repo.hasUsageAccess())
    val apps = MutableStateFlow(AppsState())
    val history = MutableStateFlow(HistoryState())
    val details = MutableStateFlow<List<InfoSection>>(emptyList())
    val features = MutableStateFlow<List<String>>(emptyList())
    val speedTest = MutableStateFlow<SpeedTestResult?>(null)
    val speedTestRunning = MutableStateFlow(false)
    val monthData = MutableStateFlow<DataUse?>(null)

    /** Saved readings for the History page, and today's for the Overview card. */
    val trend = MutableStateFlow(TrendState())
    val today = MutableStateFlow(TrendState())
    val alerts = MutableStateFlow(AlertStore.settings(app))

    private var appsJob: Job? = null
    private var historyJob: Job? = null
    private var lastRecordMs = 0L
    private var lastWidgetMs = 0L

    init {
        Background.ensureScheduled(app)
        loadApps()
        loadHistory(HistoryRange.Today)
        loadDetails()
        loadTrend(TrendRange.Today)
    }

    fun loadTrend(range: TrendRange = trend.value.range) {
        trend.update { it.copy(range = range) }
        viewModelScope.launch(Dispatchers.IO) {
            val start = if (range == TrendRange.Today) startOfDay() else startOfDay(6)
            val pts = HistoryStore.read(getApplication(), start)
            trend.value = TrendState(loaded = true, range = range, startMs = start, points = pts)
            val todayStart = startOfDay()
            today.value = TrendState(loaded = true, range = TrendRange.Today, startMs = todayStart, points = pts.filter { it.t >= todayStart })
        }
    }

    /**
     * Called with each live sample while the app is on screen: saves a History reading every few minutes
     * and keeps the home screen widget fresh every 15 seconds.
     */
    fun onSample(p: PerfState) {
        if (!p.ready) return
        val now = System.currentTimeMillis()
        val app = getApplication<Application>()
        if (now - lastRecordMs >= HistoryStore.MIN_GAP_MS) {
            lastRecordMs = now
            viewModelScope.launch(Dispatchers.IO) {
                if (HistoryStore.record(app, Background.pointFrom(now, p.battery, p.mem.usedFraction.toFloat()))) {
                    loadTrend()
                }
            }
        }
        if (now - lastWidgetMs >= WIDGET_LIVE_MS) {
            lastWidgetMs = now
            viewModelScope.launch(Dispatchers.IO) {
                if (PulseWidget.hasWidgets(app)) {
                    PulseWidget.update(
                        app,
                        WidgetData(
                            batteryPct = p.battery.levelPercent,
                            charging = p.battery.isCharging,
                            tempC = p.battery.temperatureC,
                            memFraction = p.mem.usedFraction,
                            memUsedBytes = p.mem.usedBytes,
                            storageFraction = p.storage.usedFraction,
                            storageFreeBytes = p.storage.freeBytes,
                            updatedMs = now,
                        ),
                    )
                }
            }
        }
    }

    fun setAlerts(s: AlertSettings) {
        alerts.value = s
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            AlertStore.save(app, s)
            Background.checkNow(app)
        }
    }

    /** Called when the app comes back to the screen, e.g. after granting Usage Access in Settings. */
    fun onResume() {
        loadTrend()
        val had = usageAccess.value
        val has = repo.hasUsageAccess()
        usageAccess.value = has
        if (has != had) {
            loadApps()
            loadHistory(history.value.range)
        } else if (has) {
            refreshUsage()
        }
    }

    fun loadApps() {
        appsJob?.cancel()
        appsJob = viewModelScope.launch {
            apps.update { it.copy(loading = true) }
            val list = withContext(Dispatchers.IO) { repo.loadInstalled() }
            apps.update { it.copy(loading = false, apps = list) }
            if (!usageAccess.value) return@launch
            refreshUsage()
            apps.update { it.copy(sizesLoading = true) }
            // Sizes take a moment per app, so publish them in batches as they arrive.
            val sizes = HashMap<String, AppSize>()
            withContext(Dispatchers.IO) {
                list.chunked(25).forEach { chunk ->
                    if (!isActive) return@withContext
                    chunk.forEach { a -> repo.size(a.pkg)?.let { sizes[a.pkg] = it } }
                    val snapshot = HashMap(sizes)
                    apps.update { it.copy(sizes = snapshot) }
                }
            }
            apps.update { it.copy(sizesLoading = false) }
        }
    }

    private fun refreshUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val today = repo.usageSummary(startOfToday(), now)
            val recent = repo.usageSummary(now - 3 * DAY, now)
            val data = repo.dataUseByUid(now - 30 * DAY, now)
            val lastUsed = repo.aggregateLastUsed(now - 30 * DAY, now)
            monthData.value = repo.deviceDataUse(startOfMonth(), now)
            apps.update {
                it.copy(today = today, services = recent.runningServices, dataByUid30d = data, lastUsed = lastUsed)
            }
        }
    }

    fun loadHistory(range: HistoryRange) {
        historyJob?.cancel()
        history.update { it.copy(range = range, loading = true) }
        if (!usageAccess.value) {
            history.update { HistoryState(range = range) }
            return
        }
        historyJob = viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val start = when (range) {
                HistoryRange.Today -> startOfToday()
                HistoryRange.Week -> now - 7 * DAY
                HistoryRange.Month -> now - 30 * DAY
            }
            val state = if (range == HistoryRange.Today) {
                val s = repo.usageSummary(start, now)
                HistoryState(range = range, foregroundMs = s.foregroundMs, opens = s.opens, unlocks = s.unlocks)
            } else {
                HistoryState(range = range, foregroundMs = repo.aggregateForeground(start, now))
            }
            history.value = state.copy(
                loading = false,
                dataByUid = repo.dataUseByUid(start, now),
                deviceData = repo.deviceDataUse(start, now),
            )
        }
    }

    fun loadDetails() {
        viewModelScope.launch(Dispatchers.IO) {
            val mem = monitor.state.mem.takeIf { it.totalBytes > 0 } ?: MemoryReader(getApplication<Application>()).read()
            details.value = deviceReader.read(monitor.cpu.static, monitor.cpu.coreCount, mem)
            features.value = deviceReader.allFeatures()
        }
    }

    fun runSpeedTest() {
        if (speedTestRunning.value) return
        speedTestRunning.value = true
        viewModelScope.launch(Dispatchers.IO) {
            speedTest.value = runCatching { monitor.speedTest() }.getOrNull()
            speedTestRunning.value = false
        }
    }

    suspend fun extra(pkg: String): AppExtra? = withContext(Dispatchers.IO) { repo.extra(pkg) }

    companion object {
        const val DAY = 24L * 60 * 60 * 1000
        /** How often the widget is redrawn from the live numbers while the app is open. */
        const val WIDGET_LIVE_MS = 15_000L

        fun startOfToday(): Long = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun startOfMonth(): Long = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
