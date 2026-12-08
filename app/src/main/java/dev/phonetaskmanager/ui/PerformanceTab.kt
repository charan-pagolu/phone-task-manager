package dev.phonetaskmanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.BatteryManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.phonetaskmanager.core.CpuMath
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.BatterySnapshot
import dev.phonetaskmanager.data.CpuStatic
import dev.phonetaskmanager.data.DataUse
import dev.phonetaskmanager.data.PerfState

enum class Resource(val title: String) { Cpu("CPU"), Memory("Memory"), Network("Network"), Battery("Battery"), Disk("Storage"), Thermal("Thermal") }

@Composable
fun PerformanceTab(
    perf: PerfState,
    cpuStatic: CpuStatic,
    usageAccess: Boolean,
    monthData: DataUse?,
    onLocationGranted: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(Resource.Cpu) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Resource.entries.toList()) { r ->
                    ResourceTile(r, perf, selected == r) { selected = r }
                }
            }
        }
        item {
            when (selected) {
                Resource.Cpu -> CpuDetail(perf, cpuStatic)
                Resource.Memory -> MemoryDetail(perf)
                Resource.Network -> NetworkDetail(perf, usageAccess, monthData, onLocationGranted)
                Resource.Battery -> BatteryDetail(perf)
                Resource.Disk -> DiskDetail(perf)
                Resource.Thermal -> ThermalDetail(perf)
            }
        }
    }
}

private fun tileValue(r: Resource, p: PerfState): Pair<String, String> = when (r) {
    Resource.Cpu -> Fmt.percent(p.cpuShown) to Fmt.freqKhz(CpuMath.averageSpeedKhz(p.cores))
    Resource.Memory -> "${Fmt.bytes(p.mem.usedBytes)} / ${Fmt.bytes(p.mem.totalBytes)}" to Fmt.percent(p.mem.usedFraction)
    Resource.Network -> "↓ ${Fmt.bits(p.rxPerSec)}" to "↑ ${Fmt.bits(p.txPerSec)}"
    Resource.Battery -> "${p.battery.levelPercent}%" to (Fmt.celsius(p.battery.temperatureC))
    Resource.Disk -> Fmt.percent(p.storage.usedFraction) to "${Fmt.bytes(p.storage.freeBytes, 0)} free"
    Resource.Thermal -> thermalStatusName(p.battery.thermalStatus) to
        (p.thermal.maxByOrNull { it.celsius }?.let { Fmt.celsius(it.celsius) } ?: Fmt.celsius(p.battery.temperatureC))
}

private fun tileColor(r: Resource): Color = when (r) {
    Resource.Cpu -> Accent.Cpu
    Resource.Memory -> Accent.Memory
    Resource.Network -> Accent.Network
    Resource.Battery -> Accent.Battery
    Resource.Disk -> Accent.Storage
    Resource.Thermal -> Accent.Thermal
}

@Composable
private fun ResourceTile(r: Resource, p: PerfState, selected: Boolean, onClick: () -> Unit) {
    val color = tileColor(r)
    Card(
        modifier = Modifier
            .width(150.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = if (selected) BorderStroke(1.dp, color) else null,
    ) {
        Column(Modifier.padding(10.dp)) {
            val (hist, max, second) = when (r) {
                Resource.Cpu -> Triple(p.cpuHist, 1f, null)
                Resource.Memory -> Triple(p.memHist, 1f, null)
                Resource.Network -> Triple(p.rxHist, netScale(p), p.txHist)
                Resource.Battery -> Triple(p.batteryHist, 100f, null)
                Resource.Disk -> Triple(listOf(p.storage.usedFraction.toFloat()), 1f, null)
                Resource.Thermal -> Triple(p.batteryTempHist, 60f, null)
            }
            AreaChart(
                values = hist,
                max = max,
                color = color,
                second = second,
                secondColor = Accent.NetworkUp,
                gridLines = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val (a, b) = tileValue(r, p)
            Text(a, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(b, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

private fun netScale(p: PerfState): Float {
    val peak = (p.rxHist + p.txHist).maxOrNull() ?: 0f
    return maxOf(peak * 1.15f, 64 * 1024f)
}

@Composable
private fun DetailHeader(title: String, subtitle: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(12.dp))
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GraphCaption(left: String, right: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
    ) {
        Text(left, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(right, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------- CPU

@Composable
private fun CpuDetail(p: PerfState, cpu: CpuStatic) {
    val online = p.cores.count { it.online }
    val clusters = CpuMath.clusters(p.cores)
    SectionCard(null) {
        DetailHeader("CPU", cpu.socName)
        GraphCaption(
            if (p.cpuIsEstimate) "Estimated load over 60 seconds (from clock speeds)" else "% Utilization over 60 seconds",
            "100%",
        )
        AreaChart(
            p.cpuHist,
            1f,
            Accent.Cpu,
            Modifier
                .fillMaxWidth()
                .height(170.dp),
        )
        Spacer(Modifier.height(10.dp))
        StatGrid(
            listOf(
                (if (p.cpuIsEstimate) "Load (estimated)" else "Utilization") to Fmt.percent(p.cpuShown),
                "Speed (average)" to Fmt.freqKhz(CpuMath.averageSpeedKhz(p.cores)),
                "Max speed" to Fmt.freqKhz(p.cores.mapNotNull { it.maxKhz }.maxOrNull()),
                "Cores online" to "$online of ${p.cores.size}",
                "This app" to Fmt.percent(p.appCpu, 1),
                "Governor" to (p.governor ?: "—"),
                "Up time" to Fmt.uptime(p.uptimeMs),
                "Clusters" to clusters.joinToString(" + ") { "${it.cores.size}× ${Fmt.freqKhz(it.maxKhz)}" }.ifEmpty { "—" },
            ),
        )
        if (p.cpuIsEstimate) {
            NoteText(
                "Android 8 and newer stop apps from reading total CPU use or other apps' CPU use. " +
                    "This graph estimates load from how fast each core is clocked right now, which tracks real load well " +
                    "but is not an exact percentage.",
            )
        }
    }
    SectionCard("Logical processors") {
        p.cores.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { c ->
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    ) {
                        val name = cpu.coreNames.getOrNull(p.cores.indexOf(c))
                        Text(
                            "CPU ${c.index}" + (name?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AreaChart(
                            p.coreHist.getOrNull(p.cores.indexOf(c)).orEmpty(),
                            1f,
                            Accent.Cpu,
                            Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            gridLines = false,
                        )
                        Text(
                            if (c.online) "${Fmt.freqKhz(c.curKhz)} / ${Fmt.freqKhz(c.maxKhz)}" else "Offline (parked)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------- Memory

@Composable
private fun MemoryDetail(p: PerfState) {
    val m = p.mem
    SectionCard(null) {
        DetailHeader("Memory", "${Fmt.bytes(m.advertisedBytes ?: m.totalBytes, 0)} RAM")
        GraphCaption("Memory in use over 60 seconds", Fmt.bytes(m.totalBytes))
        AreaChart(
            p.memHist,
            1f,
            Accent.Memory,
            Modifier
                .fillMaxWidth()
                .height(170.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text("Memory composition", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        SegmentBar(
            listOf(m.usedBytes.toFloat() to Accent.Memory),
            m.totalBytes.toFloat(),
        )
        Spacer(Modifier.height(10.dp))
        val swapUsed = if (m.swapTotalBytes != null && m.swapFreeBytes != null) m.swapTotalBytes - m.swapFreeBytes else null
        StatGrid(
            buildList {
                add("In use" to "${Fmt.bytes(m.usedBytes)} (${Fmt.percent(m.usedFraction)})")
                add("Available" to Fmt.bytes(m.availBytes))
                add("Usable total" to Fmt.bytes(m.totalBytes))
                m.cachedBytes?.let { add("Cached" to Fmt.bytes(it)) }
                if (swapUsed != null && (m.swapTotalBytes ?: 0) > 0) {
                    add("Swap (zRAM) used" to "${Fmt.bytes(swapUsed)} of ${Fmt.bytes(m.swapTotalBytes ?: 0)}")
                }
                add("Low-memory line" to Fmt.bytes(m.thresholdBytes))
                add("Status" to if (m.lowMemory) "Low memory: Android is closing apps" else "OK")
                add("This app" to (m.appPssBytes?.let { Fmt.bytes(it) } ?: "—"))
            },
        )
        NoteText(
            "Android does not let apps see how much memory each other app uses, so there is no per-app memory list. " +
                "Usable total is a little less than the advertised RAM because the system reserves some.",
        )
    }
}

// ---------------------------------------------------------------- Network

@Composable
private fun NetworkDetail(p: PerfState, usageAccess: Boolean, monthData: DataUse?, onLocationGranted: () -> Unit) {
    val n = p.net
    val context = LocalContext.current
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asked = true
        onLocationGranted()
    }
    val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    SectionCard(null) {
        DetailHeader(n.transport, n.wifi?.ssid ?: n.carrier)
        GraphCaption("Throughput over 60 seconds  (orange: download, red: upload)", Fmt.bits(netScale(p).toDouble()))
        AreaChart(
            p.rxHist,
            netScale(p),
            Accent.Network,
            Modifier
                .fillMaxWidth()
                .height(170.dp),
            second = p.txHist,
            secondColor = Accent.NetworkUp,
        )
        Spacer(Modifier.height(10.dp))
        StatGrid(
            listOf(
                "Download" to "${Fmt.bits(p.rxPerSec)}\n${Fmt.rate(p.rxPerSec)}",
                "Upload" to "${Fmt.bits(p.txPerSec)}\n${Fmt.rate(p.txPerSec)}",
                "Internet" to if (!n.connected) "Offline" else if (n.validated) "Working" else "No internet",
                "Metered" to if (n.metered) "Yes" else "No",
                "Link estimate ↓" to (n.downKbps?.let { Fmt.bits(it * 1000 / 8.0) } ?: "—"),
                "Link estimate ↑" to (n.upKbps?.let { Fmt.bits(it * 1000 / 8.0) } ?: "—"),
            ),
        )
    }
    n.wifi?.let { w ->
        SectionCard("Wi-Fi") {
            InfoRow("Network name", w.ssid ?: "Hidden by Android")
            if (w.ssid == null && !hasLocation) {
                Text(
                    "Android only shows the Wi-Fi name to apps with location access. It's optional.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = {
                    launcher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    )
                }) { Text("Show Wi-Fi name") }
            } else if (w.ssid == null && hasLocation) {
                Text(
                    if (asked) "Turn on Location in quick settings too; Android also needs it on to reveal the name." else
                        "Location is allowed; if the name is still hidden, turn on Location in quick settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            InfoRow("Signal", w.rssiDbm?.let { "$it dBm" + (w.signalLevel?.let { l -> "  (${l}/4 bars)" } ?: "") } ?: "—")
            InfoRow("Link speed", w.linkSpeedMbps?.let { "$it Mbps" } ?: "—")
            if (w.txLinkMbps != null || w.rxLinkMbps != null) {
                InfoRow("Send / receive link", "${w.txLinkMbps ?: "—"} / ${w.rxLinkMbps ?: "—"} Mbps")
            }
            InfoRow("Frequency", w.frequencyMhz?.let { "$it MHz (${band(it)})" } ?: "—")
            w.standard?.let { InfoRow("Standard", it) }
        }
    }
    SectionCard("Connection details") {
        InfoRow("Type", n.transport + if (n.vpn) " + VPN" else "")
        n.interfaceName?.let { InfoRow("Interface", it) }
        n.addresses.forEach { InfoRow("IP address", it) }
        if (n.dns.isNotEmpty()) InfoRow("DNS servers", n.dns.joinToString("\n"))
        n.privateDns?.let { InfoRow("Private DNS", it) }
        n.carrier?.let { InfoRow("Mobile network", it + if (n.roaming) " (roaming)" else "") }
        n.simCarrier?.let { if (it != n.carrier) InfoRow("SIM", it) }
    }
    SectionCard("Data since the phone started") {
        InfoRow("Received (all)", Fmt.bytes(n.totalRx))
        InfoRow("Sent (all)", Fmt.bytes(n.totalTx))
        InfoRow("Received (mobile)", Fmt.bytes(n.mobileRx))
        InfoRow("Sent (mobile)", Fmt.bytes(n.mobileTx))
    }
    if (usageAccess) {
        SectionCard("Data used this month") {
            if (monthData == null) {
                Text("Not available on this phone.", style = MaterialTheme.typography.bodyMedium)
            } else {
                InfoRow("Wi-Fi", Fmt.bytes(monthData.wifiBytes))
                InfoRow("Mobile data", Fmt.bytes(monthData.mobileBytes))
                NoteText("Per-app data use is on the Processes and App history tabs.")
            }
        }
    } else {
        UsageAccessBanner("Monthly data use and per-app data use")
    }
}

private fun band(mhz: Int): String = when (mhz) {
    in 2400..2500 -> "2.4 GHz"
    in 4900..5900 -> "5 GHz"
    in 5925..7125 -> "6 GHz"
    in 57000..71000 -> "60 GHz"
    else -> "${mhz / 1000.0} GHz"
}

// ---------------------------------------------------------------- Battery

fun batteryStatusName(b: BatterySnapshot): String {
    val src = when (b.plugged) {
        BatteryManager.BATTERY_PLUGGED_AC -> " (charger)"
        BatteryManager.BATTERY_PLUGGED_USB -> " (USB)"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> " (wireless)"
        8 -> " (dock)"
        else -> ""
    }
    return when (b.status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging$src"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "On battery"
        BatteryManager.BATTERY_STATUS_FULL -> "Full$src"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Plugged in, not charging$src"
        else -> "Unknown"
    }
}

fun batteryHealthName(h: Int): String = when (h) {
    BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
    BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
    BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
    else -> "Unknown"
}

fun thermalStatusName(s: Int?): String = when (s) {
    null -> "—"
    0 -> "Normal"
    1 -> "Light"
    2 -> "Moderate"
    3 -> "Severe"
    4 -> "Critical"
    5 -> "Emergency"
    6 -> "Shutdown"
    else -> "Unknown"
}

@Composable
private fun BatteryDetail(p: PerfState) {
    val b = p.battery
    SectionCard(null) {
        DetailHeader("Battery", batteryStatusName(b))
        GraphCaption("Charge level over 60 seconds", "100%")
        AreaChart(
            p.batteryHist,
            100f,
            Accent.Battery,
            Modifier
                .fillMaxWidth()
                .height(120.dp),
        )
        Spacer(Modifier.height(10.dp))
        StatGrid(
            listOf(
                "Level" to if (b.levelPercent >= 0) "${b.levelPercent}%" else "—",
                "Health" to batteryHealthName(b.health),
                "Temperature" to Fmt.celsius(b.temperatureC),
                "Voltage" to (b.voltageMv?.let { "${Fmt.number(it / 1000.0)} V" } ?: "—"),
                "Current now" to Fmt.milliamps(b.currentNowMa),
                "Power" to Fmt.watts(b.powerWatts),
                "Charge left" to (b.chargeCounterUah?.let { "${it / 1000} mAh" } ?: "—"),
                "Full capacity (est.)" to (b.estimatedCapacityMah?.let { "$it mAh" } ?: "—"),
                "Charge cycles" to (b.cycleCount?.toString() ?: "Android 14+ only"),
                "Time to full" to (b.chargeTimeRemainingMs?.let { Fmt.duration(it) } ?: "—"),
                "Technology" to (b.technology ?: "—"),
                "Battery saver" to if (b.powerSaveMode) "On" else "Off",
            ),
        )
    }
    SectionCard("Current (mA, + charging / − draining)") {
        val peak = (p.currentHist.maxOfOrNull { kotlin.math.abs(it) } ?: 0f).coerceAtLeast(100f) * 1.15f
        AreaChart(
            p.currentHist.map { it + peak },
            peak * 2,
            Accent.Battery,
            Modifier
                .fillMaxWidth()
                .height(110.dp),
        )
        GraphCaption("Middle line is 0 mA", "±${peak.toInt()} mA")
        b.currentAvgMa?.let { InfoRow("Average current", Fmt.milliamps(it)) }
        b.energyNwh?.let { InfoRow("Energy left", "${Fmt.number(it / 1e9, 2)} Wh") }
        NoteText(
            "Health is the coarse status Android reports (Good, Overheating, ...). Full capacity is estimated from the charge " +
                "counter and is rough; compare it with your phone's rated capacity. Some phones report current with the wrong " +
                "scale or sign, so read it as a trend.",
        )
    }
    SectionCard("Battery temperature") {
        AreaChart(
            p.batteryTempHist,
            60f,
            Accent.Thermal,
            Modifier
                .fillMaxWidth()
                .height(90.dp),
        )
        GraphCaption("Over 60 seconds", "60 °C")
    }
}

// ---------------------------------------------------------------- Disk

@Composable
private fun DiskDetail(p: PerfState) {
    val s = p.storage
    SectionCard(null) {
        DetailHeader("Storage", "Internal")
        Spacer(Modifier.height(8.dp))
        SegmentBar(listOf(s.usedBytes.toFloat() to Accent.Storage), s.totalBytes.toFloat(), height = 22.dp)
        Spacer(Modifier.height(10.dp))
        StatGrid(
            listOf(
                "Capacity" to Fmt.bytes(s.totalBytes, 0),
                "Used" to "${Fmt.bytes(s.usedBytes)} (${Fmt.percent(s.usedFraction)})",
                "Free" to Fmt.bytes(s.freeBytes),
                "Volumes" to s.volumes.size.toString(),
            ),
        )
        NoteText(
            "Android hides live disk activity from apps, so there's no read/write graph. The Storage tab has per-app sizes " +
                "and a speed test.",
        )
    }
}

// ---------------------------------------------------------------- Thermal

@Composable
private fun ThermalDetail(p: PerfState) {
    val b = p.battery
    SectionCard(null) {
        DetailHeader("Thermal", thermalStatusName(b.thermalStatus))
        StatGrid(
            listOf(
                "Throttling status" to thermalStatusName(b.thermalStatus),
                "Headroom" to (b.thermalHeadroom?.let { Fmt.percent(it.toDouble()) + " of limit" } ?: "—"),
                "Battery" to Fmt.celsius(b.temperatureC),
                "Hottest sensor" to (p.thermal.maxByOrNull { it.celsius }?.let { "${Fmt.celsius(it.celsius)} (${it.name})" } ?: "—"),
            ),
        )
        NoteText(
            "Throttling status comes from Android (Android 10+). Headroom (Android 11+) is how close the phone is to slowing " +
                "itself down: 100% means it will start throttling.",
        )
    }
    SectionCard("Temperature sensors") {
        if (p.thermal.isEmpty()) {
            Text(
                "This phone doesn't let apps read its CPU and skin temperature sensors (most phones since Android 10 block them).",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            p.thermal.forEach { InfoRow(it.name, Fmt.celsius(it.celsius)) }
        }
    }
}
