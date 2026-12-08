package dev.phonetaskmanager.data

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.telephony.TelephonyManager
import dev.phonetaskmanager.core.BatteryMath
import dev.phonetaskmanager.core.ProcParsers

// ---------------------------------------------------------------- Memory

data class MemSnapshot(
    val totalBytes: Long = 0,
    val advertisedBytes: Long? = null,
    val availBytes: Long = 0,
    val thresholdBytes: Long = 0,
    val lowMemory: Boolean = false,
    val cachedBytes: Long? = null,
    val buffersBytes: Long? = null,
    val swapTotalBytes: Long? = null,
    val swapFreeBytes: Long? = null,
    val appPssBytes: Long? = null,
    val appHeapUsedBytes: Long = 0,
    val appHeapMaxBytes: Long = 0,
    val lowRamDevice: Boolean = false,
) {
    val usedBytes: Long get() = (totalBytes - availBytes).coerceAtLeast(0)
    val usedFraction: Double get() = if (totalBytes > 0) usedBytes.toDouble() / totalBytes else 0.0
}

class MemoryReader(context: Context) {
    private val am = requireNotNull(context.getSystemService(ActivityManager::class.java))
    private var lastPss: Long? = null
    private var pssCounter = 0

    fun read(): MemSnapshot {
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val meminfo = readSys("/proc/meminfo")?.let(ProcParsers::parseMemInfo).orEmpty()
        // Debug.getPss() is slow-ish, so refresh it every 5th sample.
        if (pssCounter++ % 5 == 0) lastPss = runCatching { Debug.getPss() * 1024 }.getOrNull()
        val rt = Runtime.getRuntime()
        return MemSnapshot(
            totalBytes = mi.totalMem,
            advertisedBytes = if (Build.VERSION.SDK_INT >= 34) mi.advertisedMem.takeIf { it > 0 } else null,
            availBytes = mi.availMem,
            thresholdBytes = mi.threshold,
            lowMemory = mi.lowMemory,
            cachedBytes = meminfo["Cached"],
            buffersBytes = meminfo["Buffers"],
            swapTotalBytes = meminfo["SwapTotal"],
            swapFreeBytes = meminfo["SwapFree"],
            appPssBytes = lastPss,
            appHeapUsedBytes = rt.totalMemory() - rt.freeMemory(),
            appHeapMaxBytes = rt.maxMemory(),
            lowRamDevice = am.isLowRamDevice,
        )
    }
}

// ---------------------------------------------------------------- Battery

data class BatterySnapshot(
    val levelPercent: Int = -1,
    val status: Int = BatteryManager.BATTERY_STATUS_UNKNOWN,
    val health: Int = BatteryManager.BATTERY_HEALTH_UNKNOWN,
    val plugged: Int = 0,
    val present: Boolean = true,
    val voltageMv: Int? = null,
    val temperatureC: Double? = null,
    val technology: String? = null,
    val currentNowMa: Long? = null,
    val currentAvgMa: Long? = null,
    val chargeCounterUah: Int? = null,
    val energyNwh: Long? = null,
    val estimatedCapacityMah: Long? = null,
    val cycleCount: Int? = null,
    val chargeTimeRemainingMs: Long? = null,
    val powerSaveMode: Boolean = false,
    val thermalStatus: Int? = null,
    val thermalHeadroom: Float? = null,
) {
    val isCharging: Boolean
        get() = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val powerWatts: Double? get() = BatteryMath.powerWatts(voltageMv, currentNowMa)
}

class BatteryReader(private val context: Context) {
    private val bm = requireNotNull(context.getSystemService(BatteryManager::class.java))
    private val pm = requireNotNull(context.getSystemService(PowerManager::class.java))
    private var lastHeadroom: Float? = null
    private var headroomCounter = 0

    private fun intProp(id: Int): Int? =
        runCatching { bm.getIntProperty(id) }.getOrNull()?.takeIf { it != Int.MIN_VALUE }

    fun read(): BatterySnapshot {
        // ACTION_BATTERY_CHANGED is a sticky system broadcast: a null receiver just returns the latest value.
        val i: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else (intProp(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1)
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val charging = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> true
            BatteryManager.BATTERY_STATUS_DISCHARGING, BatteryManager.BATTERY_STATUS_NOT_CHARGING -> false
            else -> null
        }
        val chargeCounter = intProp(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)?.takeIf { it > 0 }
        val energy = runCatching { bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER) }
            .getOrNull()?.takeIf { it != Long.MIN_VALUE && it > 0 }
        val tempTenths = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val voltage = i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 }

        // getThermalHeadroom may return NaN when called too often, so ask every 10th sample and keep the last value.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && headroomCounter++ % 10 == 0) {
            val h = runCatching { pm.getThermalHeadroom(10) }.getOrNull()
            if (h != null && !h.isNaN()) lastHeadroom = h
        }

        return BatterySnapshot(
            levelPercent = pct,
            status = status,
            health = i?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
                ?: BatteryManager.BATTERY_HEALTH_UNKNOWN,
            plugged = i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0,
            present = i?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) ?: true,
            voltageMv = voltage,
            temperatureC = if (tempTenths != Int.MIN_VALUE) tempTenths / 10.0 else null,
            technology = i?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() },
            currentNowMa = BatteryMath.normalizeCurrentMa(intProp(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW), charging),
            currentAvgMa = BatteryMath.normalizeCurrentMa(intProp(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE), charging),
            chargeCounterUah = chargeCounter,
            energyNwh = energy,
            estimatedCapacityMah = BatteryMath.estimatedCapacityMah(chargeCounter, pct),
            cycleCount = if (Build.VERSION.SDK_INT >= 34) {
                i?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 }
            } else {
                null
            },
            chargeTimeRemainingMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { bm.computeChargeTimeRemaining() }.getOrNull()?.takeIf { it > 0 }
            } else {
                null
            },
            powerSaveMode = pm.isPowerSaveMode,
            thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) pm.currentThermalStatus else null,
            thermalHeadroom = lastHeadroom,
        )
    }
}

// ---------------------------------------------------------------- Network

data class WifiDetails(
    val ssid: String?,
    val rssiDbm: Int?,
    val signalLevel: Int?,
    val linkSpeedMbps: Int?,
    val txLinkMbps: Int?,
    val rxLinkMbps: Int?,
    val frequencyMhz: Int?,
    val standard: String?,
)

data class NetSnapshot(
    val totalRx: Long = -1,
    val totalTx: Long = -1,
    val mobileRx: Long = -1,
    val mobileTx: Long = -1,
    val connected: Boolean = false,
    val transport: String = "None",
    val validated: Boolean = false,
    val metered: Boolean = false,
    val vpn: Boolean = false,
    val downKbps: Int? = null,
    val upKbps: Int? = null,
    val interfaceName: String? = null,
    val addresses: List<String> = emptyList(),
    val dns: List<String> = emptyList(),
    val privateDns: String? = null,
    val wifi: WifiDetails? = null,
    val carrier: String? = null,
    val simCarrier: String? = null,
    val roaming: Boolean = false,
)

class NetworkReader(private val context: Context) {
    private val cm = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
    private val wm = context.applicationContext.getSystemService(WifiManager::class.java)
    private val tm = context.getSystemService(TelephonyManager::class.java)

    @SuppressLint("MissingPermission")
    fun read(includeDetails: Boolean): NetSnapshot {
        val base = NetSnapshot(
            totalRx = TrafficStats.getTotalRxBytes(),
            totalTx = TrafficStats.getTotalTxBytes(),
            mobileRx = TrafficStats.getMobileRxBytes(),
            mobileTx = TrafficStats.getMobileTxBytes(),
        )
        if (!includeDetails) return base
        val network = runCatching { cm.activeNetwork }.getOrNull()
        val caps = network?.let { runCatching { cm.getNetworkCapabilities(it) }.getOrNull() }
        val lp = network?.let { runCatching { cm.getLinkProperties(it) }.getOrNull() }
        val transport = when {
            caps == null -> "None"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth tethering"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }
        val wifi = if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) readWifi() else null
        return base.copy(
            connected = caps != null,
            transport = transport,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            metered = caps != null && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            vpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true,
            downKbps = caps?.linkDownstreamBandwidthKbps?.takeIf { it > 0 },
            upKbps = caps?.linkUpstreamBandwidthKbps?.takeIf { it > 0 },
            interfaceName = lp?.interfaceName,
            addresses = lp?.linkAddresses?.map { "${it.address.hostAddress}/${it.prefixLength}" }.orEmpty(),
            dns = lp?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty(),
            privateDns = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lp?.let { if (it.isPrivateDnsActive) (it.privateDnsServerName ?: "Automatic") else "Off" }
            } else {
                null
            },
            wifi = wifi,
            carrier = runCatching { tm?.networkOperatorName }.getOrNull()?.takeIf { it.isNotBlank() },
            simCarrier = runCatching { tm?.simOperatorName }.getOrNull()?.takeIf { it.isNotBlank() },
            roaming = runCatching { tm?.isNetworkRoaming }.getOrNull() == true,
        )
    }

    @Suppress("DEPRECATION")
    private fun readWifi(): WifiDetails? {
        val w = wm ?: return null
        val info = runCatching { w.connectionInfo }.getOrNull() ?: return null
        val rawSsid = info.ssid
        // Without location access Android returns "<unknown ssid>".
        val ssid = rawSsid?.removePrefix("\"")?.removeSuffix("\"")
            ?.takeIf { it.isNotBlank() && it != WifiManager.UNKNOWN_SSID && it != "<unknown ssid>" }
        val rssi = info.rssi.takeIf { it in -127..0 }
        val level = rssi?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val max = w.maxSignalLevel
                // Scale to 0..4 bars.
                if (max > 0) w.calculateSignalLevel(it) * 4 / max else null
            } else {
                WifiManager.calculateSignalLevel(it, 5)
            }
        }
        val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            when (info.wifiStandard) {
                4 -> "Wi-Fi 4 (802.11n)"
                5 -> "Wi-Fi 5 (802.11ac)"
                6 -> "Wi-Fi 6 (802.11ax)"
                7 -> "WiGig (802.11ad)"
                8 -> "Wi-Fi 7 (802.11be)"
                1 -> "Legacy (802.11a/b/g)"
                else -> null
            }
        } else {
            null
        }
        return WifiDetails(
            ssid = ssid,
            rssiDbm = rssi,
            signalLevel = level,
            linkSpeedMbps = info.linkSpeed.takeIf { it > 0 },
            txLinkMbps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.txLinkSpeedMbps.takeIf { it > 0 } else null,
            rxLinkMbps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info.rxLinkSpeedMbps.takeIf { it > 0 } else null,
            frequencyMhz = info.frequency.takeIf { it > 0 },
            standard = standard,
        )
    }
}
