package dev.phonetaskmanager.data

import android.content.Context
import android.os.SystemClock
import dev.phonetaskmanager.core.CoreFreq
import dev.phonetaskmanager.core.CpuMath
import dev.phonetaskmanager.core.History
import dev.phonetaskmanager.core.Rates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** Everything the Performance tab shows, plus 60 samples of history for each graph. */
data class PerfState(
    val ready: Boolean = false,
    val timeMs: Long = 0,
    val uptimeMs: Long = 0,
    val cores: List<CoreFreq> = emptyList(),
    /** Real utilization from /proc/stat, null when Android hides it (nearly always on Android 8+). */
    val cpuUsage: Double? = null,
    /** Estimate from clock speeds, used when [cpuUsage] is null. */
    val cpuEstimate: Double? = null,
    val appCpu: Double = 0.0,
    val governor: String? = null,
    val mem: MemSnapshot = MemSnapshot(),
    val battery: BatterySnapshot = BatterySnapshot(),
    val net: NetSnapshot = NetSnapshot(),
    val rxPerSec: Double = 0.0,
    val txPerSec: Double = 0.0,
    val storage: StorageSnapshot = StorageSnapshot(),
    val thermal: List<ThermalZone> = emptyList(),
    val cpuHist: List<Float> = emptyList(),
    val coreHist: List<List<Float>> = emptyList(),
    val memHist: List<Float> = emptyList(),
    val rxHist: List<Float> = emptyList(),
    val txHist: List<Float> = emptyList(),
    val batteryHist: List<Float> = emptyList(),
    val batteryTempHist: List<Float> = emptyList(),
    val currentHist: List<Float> = emptyList(),
) {
    /** What the CPU graph shows: real use when available, otherwise the estimate. */
    val cpuShown: Double? get() = cpuUsage ?: cpuEstimate
    val cpuIsEstimate: Boolean get() = cpuUsage == null
}

/** Samples the system on a timer. Keeps its history between subscriptions so graphs survive tab switches. */
class Monitor(context: Context) {
    private val app = context.applicationContext
    val cpu = CpuReader()
    private val memory = MemoryReader(app)
    private val battery = BatteryReader(app)
    private val network = NetworkReader(app)
    private val storageReader = StorageReader(app)

    @Volatile
    var state: PerfState = PerfState()
        private set

    private var prevRx = -1L
    private var prevTx = -1L
    private var prevMs = 0L
    private var tick = 0L

    /**
     * Samples on a fixed beat: the wait after each sample is shortened by however long reading took,
     * so samples land exactly [intervalMs] apart and the charts scroll at an even speed.
     */
    fun samples(intervalMs: Long): Flow<PerfState> = flow {
        var next = SystemClock.elapsedRealtime()
        while (true) {
            val s = sample()
            // Stamp the moment the new values go out, which is when the charts start sliding them in.
            state = s.copy(timeMs = SystemClock.elapsedRealtime())
            emit(state)
            next += intervalMs
            val now = SystemClock.elapsedRealtime()
            if (next < now) next = now
            delay(next - now)
        }
    }.flowOn(Dispatchers.IO)

    private fun sample(): PerfState {
        val now = SystemClock.elapsedRealtime()
        val s = state
        val cores = cpu.readCores()
        val usage = cpu.procStatUsage()
        val estimate = CpuMath.overallEstimate(cores)
        // Link details and storage change slowly: read them every few ticks.
        val net = network.read(includeDetails = tick % 3 == 0L)
        val netMerged = if (tick % 3 == 0L) net else s.net.copy(
            totalRx = net.totalRx, totalTx = net.totalTx, mobileRx = net.mobileRx, mobileTx = net.mobileTx,
        )
        val rx = if (prevMs > 0) Rates.perSecond(prevRx, prevMs, net.totalRx, now) else 0.0
        val tx = if (prevMs > 0) Rates.perSecond(prevTx, prevMs, net.totalTx, now) else 0.0
        prevRx = net.totalRx
        prevTx = net.totalTx
        prevMs = now
        val mem = memory.read()
        val bat = battery.read()
        val storage = if (tick % 15 == 0L) runCatching { storageReader.read() }.getOrDefault(s.storage) else s.storage
        val thermal = if (tick % 5 == 0L) cpu.thermalZones() else s.thermal
        tick++

        val coreHist = cores.mapIndexed { i, c ->
            val prev = s.coreHist.getOrNull(i).orEmpty()
            History.push(prev, (CpuMath.coreLoadEstimate(c) ?: 0.0).toFloat())
        }
        val shown = usage ?: estimate ?: 0.0
        return PerfState(
            ready = true,
            timeMs = now,
            uptimeMs = now,
            cores = cores,
            cpuUsage = usage,
            cpuEstimate = estimate,
            appCpu = cpu.appCpuShare(),
            governor = if (tick % 10 == 1L || s.governor == null) cpu.governor() else s.governor,
            mem = mem,
            battery = bat,
            net = netMerged,
            rxPerSec = rx,
            txPerSec = tx,
            storage = storage,
            thermal = thermal,
            cpuHist = History.push(s.cpuHist, shown.toFloat()),
            coreHist = coreHist,
            memHist = History.push(s.memHist, mem.usedFraction.toFloat()),
            rxHist = History.push(s.rxHist, rx.toFloat()),
            txHist = History.push(s.txHist, tx.toFloat()),
            batteryHist = History.push(s.batteryHist, bat.levelPercent.coerceAtLeast(0).toFloat()),
            batteryTempHist = History.push(s.batteryTempHist, (bat.temperatureC ?: 0.0).toFloat()),
            currentHist = History.push(s.currentHist, (bat.currentNowMa ?: 0L).toFloat()),
        )
    }

    fun speedTest(): SpeedTestResult = storageReader.speedTest()
}
