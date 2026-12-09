package dev.phonetaskmanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.phonetaskmanager.TrendRange
import dev.phonetaskmanager.TrendState
import dev.phonetaskmanager.UpdateSpeed
import dev.phonetaskmanager.core.CpuMath
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.BatterySnapshot
import dev.phonetaskmanager.data.CpuStatic
import dev.phonetaskmanager.data.DataUse
import dev.phonetaskmanager.data.PerfState
import java.util.Locale
import kotlin.math.abs

enum class Resource(val title: String) { Cpu("CPU"), Memory("Memory"), Network("Network"), Battery("Battery"), Storage("Storage"), Thermal("Thermal"), History("History") }

private fun Resource.tone(): Tone = when (this) {
    Resource.Cpu -> Accent.Cpu
    Resource.Memory -> Accent.Memory
    Resource.Network -> Accent.Network
    Resource.Battery -> Accent.Battery
    Resource.Storage -> Accent.Storage
    Resource.Thermal -> Accent.Thermal
    Resource.History -> Accent.Battery
}

private fun Resource.icon(charging: Boolean): ImageVector = when (this) {
    Resource.Cpu -> Icons.Rounded.Speed
    Resource.Memory -> Icons.Rounded.Memory
    Resource.Network -> Icons.Rounded.Wifi
    Resource.Battery -> if (charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd
    Resource.Storage -> Icons.Rounded.SdStorage
    Resource.Thermal -> Icons.Rounded.DeviceThermostat
    Resource.History -> Icons.Rounded.History
}

fun deviceName(): String {
    val maker = Build.MANUFACTURER.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    val model = Build.MODEL
    return if (model.startsWith(maker, ignoreCase = true)) model else "$maker $model"
}

fun speedShort(s: UpdateSpeed): String = when (s) {
    UpdateSpeed.Paused -> "Paused"
    else -> "Live · ${if (s.ms % 1000 == 0L) (s.ms / 1000).toString() else (s.ms / 1000.0).toString()}s"
}

@Composable
fun OverviewScreen(
    perf: PerfState,
    cpuStatic: CpuStatic,
    usageAccess: Boolean,
    monthData: DataUse?,
    speed: UpdateSpeed,
    today: TrendState,
    trend: TrendState,
    contentPadding: PaddingValues,
    onSpeed: () -> Unit,
    onInfo: () -> Unit,
    onAlerts: () -> Unit,
    onTrendRange: (TrendRange) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf<Resource?>(null) }
    BackHandler(enabled = open != null) { open = null }
    AnimatedContent(
        targetState = open,
        transitionSpec = {
            if (targetState != null) {
                (fadeIn(tween(260)) + scaleIn(tween(320), initialScale = 0.94f)) togetherWith fadeOut(tween(160))
            } else {
                fadeIn(tween(240)) togetherWith (fadeOut(tween(160)) + scaleOut(tween(200), targetScale = 0.96f))
            }
        },
        label = "overview",
    ) { r ->
        if (r == null) {
            OverviewHome(perf, speed, today, contentPadding, onSpeed, onInfo, onAlerts) { open = it }
        } else {
            ResourcePage(r, perf, cpuStatic, usageAccess, monthData, trend, onTrendRange, contentPadding) { open = null }
        }
    }
}

// ---------------------------------------------------------------- Home

@Composable
private fun OverviewHome(
    p: PerfState,
    speed: UpdateSpeed,
    today: TrendState,
    contentPadding: PaddingValues,
    onSpeed: () -> Unit,
    onInfo: () -> Unit,
    onAlerts: () -> Unit,
    onOpen: (Resource) -> Unit,
) {
    val state = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = contentPadding) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Overline(deviceName())
                    Spacer(Modifier.height(2.dp))
                    Text("Overview", style = Type.Title, color = P.text)
                }
                LivePill(speed, onSpeed)
                Spacer(Modifier.width(8.dp))
                RoundIconButton(Icons.Rounded.NotificationsActive, "Battery alerts", onAlerts)
                Spacer(Modifier.width(8.dp))
                RoundIconButton(Icons.Rounded.Info, "What this app can see", onInfo)
            }
        }
        item { HeroPanel(p, Modifier.padding(horizontal = 16.dp).enter(0)) { onOpen(it) } }
        item { Spacer(Modifier.height(12.dp)) }
        val cards = Resource.entries.filter { it != Resource.History }
        cards.chunked(2).forEachIndexed { rowIndex, pair ->
            item(key = "row$rowIndex") {
                Row(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEachIndexed { i, r ->
                        ResourceCard(r, p, Modifier.weight(1f).enter(1 + rowIndex * 2 + i)) { onOpen(r) }
                    }
                }
            }
        }
        item(key = "today") {
            HistoryCard(today, Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp).enter(7)) { onOpen(Resource.History) }
        }
        item(key = "widget") { WidgetCard(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp).enter(8)) }
        item {
            Text(
                "Tap any card for live graphs and details. Drag on a graph to read past values.",
                style = Type.BodySmall,
                color = P.textMuted,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun LivePill(speed: UpdateSpeed, onClick: () -> Unit) {
    val p = P
    val live = speed != UpdateSpeed.Paused
    Row(
        Modifier
            .tap(onClick = onClick)
            .height(42.dp)
            .clip(CircleShape)
            .background(p.surfaceHigh)
            .border(1.dp, p.hairline, CircleShape)
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiveDot(if (live) Accent.Good else Accent.Warn, live = live)
        Spacer(Modifier.width(6.dp))
        Text(speedShort(speed), style = Type.BodySmall.copy(fontFeatureSettings = "tnum"), color = p.text)
    }
}

@Composable
private fun HeroPanel(p: PerfState, modifier: Modifier, onOpen: (Resource) -> Unit) {
    val pal = P
    Panel(modifier, tone = Accent.Cpu, padding = 20.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            HeroRing(
                "CPU",
                if (p.cpuIsEstimate) "est. load" else "utilization",
                (p.cpuShown ?: 0.0).toFloat(),
                Accent.Cpu,
                Fmt.freqKhz(CpuMath.averageSpeedKhz(p.cores)),
            ) { onOpen(Resource.Cpu) }
            HeroRing(
                "Memory",
                "in use",
                p.mem.usedFraction.toFloat(),
                Accent.Memory,
                "${Fmt.bytes(p.mem.usedBytes)} / ${Fmt.bytes(p.mem.totalBytes, 0)}",
            ) { onOpen(Resource.Memory) }
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(pal.hairline),
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().tap { onOpen(Resource.Network) }, verticalAlignment = Alignment.CenterVertically) {
            NetRate(Icons.Rounded.ArrowDownward, "Download", p.rxPerSec, Accent.Network, Modifier.weight(1f))
            NetRate(Icons.Rounded.ArrowUpward, "Upload", p.txPerSec, Accent.Upload, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeroRing(title: String, caption: String, fraction: Float, tone: Tone, sub: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.tap(onClick = onClick)) {
        RingGauge(fraction, tone, size = 136.dp, stroke = 11.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedValue(fraction.toDouble() * 100, { v -> String.format(Locale.US, "%.0f", v) to "%" }, Type.Big)
                Text(caption, style = Type.BodySmall, color = P.textMuted)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = Type.Heading, color = P.text)
        Text(sub, style = Type.BodySmall.copy(fontFeatureSettings = "tnum"), color = P.textSecondary, maxLines = 1)
    }
}

@Composable
private fun NetRate(icon: ImageVector, label: String, bytesPerSec: Double, tone: Tone, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, tone, 34.dp, 18.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Overline(label)
            val (v, u) = splitUnit(Fmt.bits(bytesPerSec))
            ValueText(v, u, Type.ValueSmall)
        }
    }
}

private fun netScale(p: PerfState): Float {
    val peak = (p.rxHist + p.txHist).maxOrNull() ?: 0f
    return maxOf(peak * 1.15f, 64 * 1024f)
}

private data class CardInfo(val value: String, val unit: String?, val sub: String)

private fun cardInfo(r: Resource, p: PerfState): CardInfo = when (r) {
    Resource.Cpu -> {
        val (v, u) = splitUnit(Fmt.percent(p.cpuShown).replace("%", " %"))
        CardInfo(v, u, Fmt.freqKhz(CpuMath.averageSpeedKhz(p.cores)) + if (p.cpuIsEstimate) " · est." else "")
    }
    Resource.Memory -> CardInfo(Fmt.percent(p.mem.usedFraction).removeSuffix("%"), "%", "${Fmt.bytes(p.mem.availBytes)} free")
    Resource.Network -> {
        val (v, u) = splitUnit(Fmt.bits(p.rxPerSec))
        CardInfo(v, u, "↑ ${Fmt.bits(p.txPerSec)} · ${p.net.transport}")
    }
    Resource.Battery -> CardInfo(
        if (p.battery.levelPercent >= 0) p.battery.levelPercent.toString() else "—",
        "%",
        batteryStatusShort(p.battery) + (p.battery.temperatureC?.let { " · ${String.format(Locale.US, "%.0f°", it)}" } ?: ""),
    )
    Resource.Storage -> CardInfo(Fmt.percent(p.storage.usedFraction).removeSuffix("%"), "%", "${Fmt.bytes(p.storage.freeBytes, 0)} free")
    Resource.Thermal -> {
        val hottest = p.thermal.maxByOrNull { it.celsius }?.celsius ?: p.battery.temperatureC
        CardInfo(hottest?.let { String.format(Locale.US, "%.1f", it) } ?: "—", "°C", thermalStatusName(p.battery.thermalStatus))
    }
    Resource.History -> CardInfo("", null, "")
}

@Composable
private fun ResourceCard(r: Resource, p: PerfState, modifier: Modifier, onClick: () -> Unit) {
    val tone = r.tone()
    val info = cardInfo(r, p)
    Panel(modifier, tone = tone, padding = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(r.icon(p.battery.isCharging), tone, 30.dp, 17.dp)
            Spacer(Modifier.width(8.dp))
            Text(r.title, style = Type.BodySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = P.textSecondary)
        }
        Spacer(Modifier.height(12.dp))
        ValueText(info.value, info.unit, Type.Big)
        Text(info.sub, style = Type.BodySmall, color = P.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(10.dp))
        val chartMod = Modifier
            .fillMaxWidth()
            .height(38.dp)
        when (r) {
            Resource.Cpu -> Sparkline(p.cpuHist, 1f, tone, chartMod)
            Resource.Memory -> Sparkline(p.memHist, 1f, tone, chartMod)
            Resource.Network -> Sparkline(p.rxHist, netScale(p), tone, chartMod, p.txHist, Accent.Upload)
            Resource.Battery -> Sparkline(p.batteryHist, 100f, tone, chartMod)
            Resource.Thermal -> Sparkline(p.batteryTempHist, 60f, tone, chartMod)
            Resource.Storage -> Box(chartMod, contentAlignment = Alignment.BottomCenter) {
                Meter(p.storage.usedFraction.toFloat(), tone, height = 10.dp)
            }
            Resource.History -> Box(chartMod)
        }
    }
}

// ---------------------------------------------------------------- Detail page

@Composable
private fun ResourcePage(
    r: Resource,
    p: PerfState,
    cpu: CpuStatic,
    usageAccess: Boolean,
    monthData: DataUse?,
    trend: TrendState,
    onTrendRange: (TrendRange) -> Unit,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val tone = r.tone()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Spacer(Modifier.width(12.dp))
                IconBadge(r.icon(p.battery.isCharging), tone, 40.dp, 22.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = Type.Heading.copy(fontSize = Type.Title.fontSize * 0.75f), color = P.text)
                    val sub = when (r) {
                        Resource.Cpu -> cpu.socName
                        Resource.Memory -> "${Fmt.bytes(p.mem.advertisedBytes ?: p.mem.totalBytes, 0)} RAM"
                        Resource.Network -> listOfNotNull(p.net.transport, p.net.wifi?.ssid ?: p.net.carrier).joinToString(" · ")
                        Resource.Battery -> batteryStatusName(p.battery)
                        Resource.Storage -> "Internal · ${Fmt.bytes(p.storage.totalBytes, 0)}"
                        Resource.Thermal -> thermalStatusName(p.battery.thermalStatus)
                        Resource.History -> "Saved even when the app is closed"
                    }
                    Text(sub, style = Type.BodySmall, color = P.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (r) {
                    Resource.Cpu -> CpuPage(p, cpu)
                    Resource.Memory -> MemoryPage(p)
                    Resource.Network -> NetworkPage(p, usageAccess, monthData)
                    Resource.Battery -> BatteryPage(p)
                    Resource.Storage -> StoragePage(p)
                    Resource.Thermal -> ThermalPage(p)
                    Resource.History -> HistoryPage(trend, onTrendRange)
                }
            }
        }
    }
}

/** Big live chart card: current value up top, chart below. */
@Composable
private fun ChartPanel(
    label: String,
    value: String,
    unit: String?,
    tone: Tone,
    values: List<Float>,
    max: Float,
    scrubLabel: (Float) -> String,
    modifier: Modifier = Modifier,
    second: List<Float>? = null,
    secondTone: Tone? = null,
    legend: (@Composable () -> Unit)? = null,
    height: Dp = 190.dp,
    min: Float = 0f,
    zeroLine: Float? = null,
    caption: String = "Last 60 readings",
) {
    Panel(modifier.enter(0), tone = tone, padding = 0.dp) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
            Overline(label)
            Spacer(Modifier.height(4.dp))
            ValueText(value, unit, Type.Hero)
            if (legend != null) {
                Spacer(Modifier.height(6.dp))
                legend()
            }
        }
        Spacer(Modifier.height(10.dp))
        LiveChart(
            values = values,
            max = max,
            tone = tone,
            min = min,
            second = second,
            secondTone = secondTone,
            grid = true,
            zeroLine = zeroLine,
            scrubLabel = scrubLabel,
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
        )
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(caption, style = Type.BodySmall, color = P.textMuted, modifier = Modifier.weight(1f))
            Text("now", style = Type.BodySmall, color = P.textMuted)
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = Type.BodySmall.copy(fontFeatureSettings = "tnum"), color = P.textSecondary)
    }
}

// CPU -----------------------------------------------------------

@Composable
private fun CpuPage(p: PerfState, cpu: CpuStatic) {
    val online = p.cores.count { it.online }
    val clusters = CpuMath.clusters(p.cores)
    ChartPanel(
        if (p.cpuIsEstimate) "Load · estimated from clock speeds" else "Utilization",
        Fmt.percent(p.cpuShown).removeSuffix("%"),
        "%",
        Accent.Cpu,
        p.cpuHist,
        1f,
        { Fmt.percent(it.toDouble()) },
    )
    TileGrid(
        listOf(
            TileData("Average speed", Fmt.freqKhz(CpuMath.averageSpeedKhz(p.cores)), tone = Accent.Cpu),
            TileData("Top speed", Fmt.freqKhz(p.cores.mapNotNull { it.maxKhz }.maxOrNull())),
            TileData("Cores online", "$online / ${p.cores.size}"),
            TileData("This app", Fmt.percent(p.appCpu, 1)),
            TileData("Governor", p.governor ?: "—"),
            TileData("Up time", Fmt.uptime(p.uptimeMs)),
        ),
    )
    if (clusters.isNotEmpty()) {
        Panel {
            Overline("Clusters")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                clusters.forEachIndexed { i, c ->
                    Chip("${c.cores.size}× ${Fmt.freqKhz(c.maxKhz)}", tone = Accent.series[i % Accent.series.size])
                }
            }
        }
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Overline("Cores", Modifier.weight(1f))
            Text("now / max", style = Type.BodySmall, color = P.textMuted)
        }
        Spacer(Modifier.height(12.dp))
        val cols = if (p.cores.size > 8) 4 else 2
        p.cores.chunked(cols).forEach { row ->
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    val idx = p.cores.indexOf(c)
                    CoreTile(c.index, cpu.coreNames.getOrNull(idx), c.curKhz, c.maxKhz, c.online, CpuMath.coreLoadEstimate(c), p.coreHist.getOrNull(idx).orEmpty(), Modifier.weight(1f))
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    if (p.cpuIsEstimate) {
        Callout(
            "Android 8 and newer stop apps from reading total CPU use or other apps' CPU use. The load is estimated from how fast " +
                "each core is clocked, which tracks real load well but isn't an exact percentage.",
        )
    }
}

@Composable
private fun CoreTile(index: Int, name: String?, cur: Long?, max: Long?, online: Boolean, load: Double?, hist: List<Float>, modifier: Modifier) {
    val pal = P
    val heat = (load ?: 0.0).toFloat().coerceIn(0f, 1f)
    Column(
        modifier
            .clip(TileShape)
            .background(pal.surfaceHigh)
            .background(Accent.Cpu.start.copy(alpha = if (online) 0.05f + heat * 0.22f else 0f))
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("CPU $index", style = Type.Label, color = pal.textSecondary, modifier = Modifier.weight(1f), maxLines = 1)
            if (name != null) Text(name, style = Type.Label, color = pal.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(6.dp))
        if (online) {
            Sparkline(hist, 1f, Accent.Cpu, Modifier.fillMaxWidth().height(26.dp))
            Spacer(Modifier.height(4.dp))
            Text(Fmt.freqKhz(cur), style = Type.ValueSmall.copy(fontSize = Type.BodySmall.fontSize), color = pal.text, maxLines = 1)
            Text("of ${Fmt.freqKhz(max)}", style = Type.BodySmall.copy(fontSize = Type.Label.fontSize), color = pal.textMuted, maxLines = 1)
        } else {
            Spacer(Modifier.height(26.dp))
            Text("Parked", style = Type.BodySmall, color = pal.textMuted)
        }
    }
}

// Memory --------------------------------------------------------

@Composable
private fun MemoryPage(p: PerfState) {
    val m = p.mem
    ChartPanel(
        "In use",
        Fmt.percent(m.usedFraction).removeSuffix("%"),
        "%",
        Accent.Memory,
        p.memHist,
        1f,
        { "${Fmt.percent(it.toDouble())} · ${Fmt.bytes((it * m.totalBytes).toLong())}" },
        legend = { LegendDot(Accent.Memory.end, "${Fmt.bytes(m.usedBytes)} of ${Fmt.bytes(m.totalBytes)}") },
    )
    Panel {
        Overline("Composition")
        Spacer(Modifier.height(12.dp))
        val cached = (m.cachedBytes ?: 0L).coerceAtMost(m.availBytes)
        val free = (m.availBytes - cached).coerceAtLeast(0)
        StackedBar(
            listOf(m.usedBytes.toFloat() to Accent.Memory.start, cached.toFloat() to Accent.Memory.end.copy(alpha = 0.45f), free.toFloat() to P.track),
            m.totalBytes.toFloat(),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(Accent.Memory.start, "Used ${Fmt.bytes(m.usedBytes)}")
            if (cached > 0) LegendDot(Accent.Memory.end.copy(alpha = 0.6f), "Cached ${Fmt.bytes(cached)}")
            LegendDot(P.textMuted, "Free ${Fmt.bytes(free)}")
        }
    }
    val swapUsed = if (m.swapTotalBytes != null && m.swapFreeBytes != null) m.swapTotalBytes - m.swapFreeBytes else null
    TileGrid(
        buildList {
            add(TileData("Available", Fmt.bytes(m.availBytes), tone = Accent.Memory))
            add(TileData("Usable total", Fmt.bytes(m.totalBytes)))
            if (swapUsed != null && (m.swapTotalBytes ?: 0) > 0) add(TileData("Swap (zRAM)", Fmt.bytes(swapUsed), sub = "of ${Fmt.bytes(m.swapTotalBytes ?: 0)}"))
            add(TileData("Low-memory line", Fmt.bytes(m.thresholdBytes)))
            add(TileData("Status", if (m.lowMemory) "Low" else "Healthy", tone = if (m.lowMemory) Tone(Accent.Hot, Accent.Hot) else Tone(Accent.Good, Accent.Good)))
            add(TileData("This app", m.appPssBytes?.let { Fmt.bytes(it) } ?: "—"))
        },
    )
    Callout(
        "Android doesn't let apps see how much memory other apps use, so there's no per-app memory list. Usable total is a " +
            "little below the advertised RAM because the system reserves some.",
    )
}

// Network -------------------------------------------------------

@Composable
private fun NetworkPage(p: PerfState, usageAccess: Boolean, monthData: DataUse?) {
    val n = p.net
    val context = LocalContext.current
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { asked = true }
    val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    val (dv, du) = splitUnit(Fmt.bits(p.rxPerSec))
    ChartPanel(
        "Download",
        dv,
        du,
        Accent.Network,
        p.rxHist,
        netScale(p),
        { Fmt.bits(it.toDouble()) },
        second = p.txHist,
        secondTone = Accent.Upload,
        legend = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(Accent.Network.end, "↓ ${Fmt.rate(p.rxPerSec)}")
                LegendDot(Accent.Upload.end, "↑ ${Fmt.bits(p.txPerSec)}")
            }
        },
    )
    TileGrid(
        listOf(
            TileData("Internet", if (!n.connected) "Offline" else if (n.validated) "Working" else "No internet", tone = Tone(if (n.validated) Accent.Good else Accent.Warn, Accent.Good)),
            TileData("Metered", if (n.metered) "Yes" else "No"),
            TileData("Link estimate ↓", n.downKbps?.let { Fmt.bits(it * 1000 / 8.0) } ?: "—"),
            TileData("Link estimate ↑", n.upKbps?.let { Fmt.bits(it * 1000 / 8.0) } ?: "—"),
        ),
    )
    n.wifi?.let { w ->
        Panel(tone = Accent.Network) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Wifi, Accent.Network)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(w.ssid ?: "Wi-Fi name hidden", style = Type.Heading, color = P.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(w.frequencyMhz?.let { band(it) }, w.standard, w.linkSpeedMbps?.let { "$it Mbps" }).joinToString(" · "),
                        style = Type.BodySmall,
                        color = P.textSecondary,
                    )
                }
                SignalBars(w.signalLevel ?: 0)
            }
            if (w.ssid == null) {
                Spacer(Modifier.height(12.dp))
                if (!hasLocation) {
                    Callout("Android only shows the Wi-Fi name to apps with location access. It's optional and stays on your phone.")
                    Spacer(Modifier.height(10.dp))
                    PillButton(
                        "Show Wi-Fi name",
                        onClick = { launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
                        tone = Accent.Network,
                    )
                } else {
                    Callout(
                        if (asked) "Turn on Location in quick settings too; Android needs it on to reveal the name." else
                            "Location is allowed; if the name is still hidden, turn on Location in quick settings.",
                    )
                }
            }
        }
        InfoGroup(
            buildList {
                add("Signal" to (w.rssiDbm?.let { "$it dBm" + (w.signalLevel?.let { l -> " · $l/4" } ?: "") } ?: "—"))
                add("Link speed" to (w.linkSpeedMbps?.let { "$it Mbps" } ?: "—"))
                if (w.txLinkMbps != null || w.rxLinkMbps != null) add("Send / receive" to "${w.txLinkMbps ?: "—"} / ${w.rxLinkMbps ?: "—"} Mbps")
                add("Frequency" to (w.frequencyMhz?.let { "$it MHz (${band(it)})" } ?: "—"))
                w.standard?.let { add("Standard" to it) }
            },
        )
    }
    SectionLabel("Connection")
    InfoGroup(
        buildList {
            add("Type" to n.transport + if (n.vpn) " + VPN" else "")
            n.interfaceName?.let { add("Interface" to it) }
            n.addresses.forEach { add("IP address" to it) }
            if (n.dns.isNotEmpty()) add("DNS servers" to n.dns.joinToString("\n"))
            n.privateDns?.let { add("Private DNS" to it) }
            n.carrier?.let { add("Mobile network" to it + if (n.roaming) " (roaming)" else "") }
            n.simCarrier?.let { if (it != n.carrier) add("SIM" to it) }
        },
    )
    SectionLabel("Since the phone started")
    TileGrid(
        listOf(
            TileData("Received", Fmt.bytes(n.totalRx), tone = Accent.Network),
            TileData("Sent", Fmt.bytes(n.totalTx), tone = Accent.Upload),
            TileData("Mobile received", Fmt.bytes(n.mobileRx)),
            TileData("Mobile sent", Fmt.bytes(n.mobileTx)),
        ),
    )
    if (usageAccess) {
        SectionLabel("This month")
        if (monthData == null) {
            Callout("Monthly data use isn't available on this phone.")
        } else {
            Panel {
                StackedBar(listOf(monthData.wifiBytes.toFloat() to Accent.Network.start, monthData.mobileBytes.toFloat() to Accent.Upload.start), monthData.total.toFloat().coerceAtLeast(1f))
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(Accent.Network.start, "Wi-Fi ${Fmt.bytes(monthData.wifiBytes)}")
                    LegendDot(Accent.Upload.start, "Mobile ${Fmt.bytes(monthData.mobileBytes)}")
                }
            }
        }
    } else {
        UsageAccessCard("Monthly and per-app data use")
    }
}

@Composable
private fun SignalBars(level: Int) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        (1..4).forEach { i ->
            Box(
                Modifier
                    .width(5.dp)
                    .height((6 + i * 4).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i <= level) Accent.Network.end else P.track),
            )
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Overline(text, Modifier.padding(start = 8.dp, top = 8.dp))
}

fun band(mhz: Int): String = when (mhz) {
    in 2400..2500 -> "2.4 GHz"
    in 4900..5900 -> "5 GHz"
    in 5925..7125 -> "6 GHz"
    in 57000..71000 -> "60 GHz"
    else -> "${mhz / 1000.0} GHz"
}

// Battery -------------------------------------------------------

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

private fun batteryStatusShort(b: BatterySnapshot): String = when (b.status) {
    BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
    BatteryManager.BATTERY_STATUS_DISCHARGING -> "On battery"
    BatteryManager.BATTERY_STATUS_FULL -> "Full"
    BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
    else -> "—"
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
private fun BatteryPage(p: PerfState) {
    val b = p.battery
    Panel(Modifier.enter(0), tone = Accent.Battery, padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingGauge((b.levelPercent.coerceAtLeast(0) / 100f), Accent.Battery, size = 132.dp, stroke = 11.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ValueText(if (b.levelPercent >= 0) b.levelPercent.toString() else "—", "%", Type.Big)
                    Icon(
                        if (b.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = null,
                        tint = Accent.Battery.end,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniStat("Status", batteryStatusShort(b))
                MiniStat("Power", Fmt.watts(b.powerWatts))
                MiniStat("Time to full", b.chargeTimeRemainingMs?.let { Fmt.duration(it) } ?: "—")
            }
        }
    }
    val peak = (p.currentHist.maxOfOrNull { abs(it) } ?: 0f).coerceAtLeast(100f) * 1.15f
    val (cv, cu) = splitUnit(Fmt.milliamps(b.currentNowMa))
    ChartPanel(
        "Current · + charging, − draining",
        cv,
        cu,
        Accent.Battery,
        p.currentHist,
        peak,
        { Fmt.milliamps(it.toLong()) },
        min = -peak,
        zeroLine = 0f,
        height = 150.dp,
    )
    TileGrid(
        listOf(
            TileData("Health", batteryHealthName(b.health), tone = Accent.Battery),
            TileData("Temperature", Fmt.celsius(b.temperatureC)),
            TileData("Voltage", b.voltageMv?.let { "${Fmt.number(it / 1000.0)} V" } ?: "—"),
            TileData("Average current", Fmt.milliamps(b.currentAvgMa)),
            TileData("Charge left", b.chargeCounterUah?.let { "${it / 1000} mAh" } ?: "—"),
            TileData("Full capacity", b.estimatedCapacityMah?.let { "$it mAh" } ?: "—", sub = "estimate"),
            TileData("Charge cycles", b.cycleCount?.toString() ?: "—", sub = if (b.cycleCount == null) "Android 14+" else null),
            TileData("Energy left", b.energyNwh?.let { "${Fmt.number(it / 1e9, 2)} Wh" } ?: "—"),
            TileData("Technology", b.technology ?: "—"),
            TileData("Battery saver", if (b.powerSaveMode) "On" else "Off"),
        ),
    )
    ChartPanel(
        "Battery temperature",
        b.temperatureC?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
        "°C",
        Accent.Thermal,
        p.batteryTempHist,
        60f,
        { Fmt.celsius(it.toDouble()) },
        height = 110.dp,
    )
    Callout(
        "Health is the coarse status Android reports. Full capacity is estimated from the charge counter, so compare it with " +
            "your phone's rated capacity. Some phones report current with the wrong scale or sign; read it as a trend.",
    )
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Overline(label)
        Text(value, style = Type.ValueSmall, color = P.text, maxLines = 1)
    }
}

// Storage -------------------------------------------------------

@Composable
private fun StoragePage(p: PerfState) {
    val s = p.storage
    Panel(Modifier.enter(0), tone = Accent.Storage, padding = 20.dp) {
        Overline("Used")
        ValueText(Fmt.percent(s.usedFraction).removeSuffix("%"), "%", Type.Hero)
        Spacer(Modifier.height(12.dp))
        Meter(s.usedFraction.toFloat(), Accent.Storage, height = 14.dp)
        Spacer(Modifier.height(10.dp))
        Row {
            Text("${Fmt.bytes(s.usedBytes)} used", style = Type.BodySmall, color = P.textSecondary, modifier = Modifier.weight(1f))
            Text("${Fmt.bytes(s.freeBytes)} free", style = Type.BodySmall, color = P.textSecondary)
        }
    }
    TileGrid(
        listOf(
            TileData("Capacity", Fmt.bytes(s.totalBytes, 0), tone = Accent.Storage),
            TileData("Volumes", s.volumes.size.toString()),
        ),
    )
    Callout("Android hides live disk activity from apps. The Storage tab has the breakdown by app and a speed test.")
}

// Thermal -------------------------------------------------------

@Composable
private fun ThermalPage(p: PerfState) {
    val b = p.battery
    val headroom = b.thermalHeadroom
    Panel(Modifier.enter(0), tone = Accent.Thermal, padding = 20.dp) {
        Overline("Throttling")
        Text(thermalStatusName(b.thermalStatus), style = Type.Big, color = P.text)
        if (headroom != null) {
            Spacer(Modifier.height(14.dp))
            SemiGauge(headroom.coerceIn(0f, 1f), Accent.Thermal, Modifier.fillMaxWidth().height(90.dp), stroke = 12.dp)
            Text(
                "${Fmt.percent(headroom.toDouble())} of the throttling limit",
                style = Type.BodySmall,
                color = P.textSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
    val zones = p.thermal.sortedByDescending { it.celsius }
    if (zones.isEmpty()) {
        Callout("This phone doesn't let apps read its CPU and skin temperature sensors (most phones since Android 10 block them).")
    } else {
        SectionLabel("Sensors")
        Panel {
            val top = zones.maxOf { it.celsius }.coerceAtLeast(60.0)
            zones.forEachIndexed { i, z ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(z.name, style = Type.BodySmall, color = P.textSecondary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Fmt.celsius(z.celsius), style = Type.ValueSmall, color = P.text)
                }
                Spacer(Modifier.height(6.dp))
                Meter((z.celsius / top).toFloat(), Accent.Thermal, height = 6.dp)
                if (i < zones.size - 1) Spacer(Modifier.height(12.dp))
            }
        }
    }
    TileGrid(
        listOf(
            TileData("Battery", Fmt.celsius(b.temperatureC), tone = Accent.Thermal),
            TileData("Hottest", zones.firstOrNull()?.let { Fmt.celsius(it.celsius) } ?: "—", sub = zones.firstOrNull()?.name),
        ),
    )
    Callout("Throttling status comes from Android 10+. Headroom (Android 11+) shows how close the phone is to slowing itself down; 100% means throttling starts.")
}

