package dev.phonetaskmanager.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.AppsState
import dev.phonetaskmanager.MainViewModel
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.SpeedTestResult
import dev.phonetaskmanager.data.StorageSnapshot

@Composable
fun StorageScreen(
    vm: MainViewModel,
    storage: StorageSnapshot,
    apps: AppsState,
    usageAccess: Boolean,
    speed: SpeedTestResult?,
    speedRunning: Boolean,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val appTotal = apps.sizes.values.sumOf { it.total }
    val cacheTotal = apps.sizes.values.sumOf { it.cacheBytes }
    val other = (storage.usedBytes - appTotal).coerceAtLeast(0)
    val top = apps.apps
        .mapNotNull { a -> apps.sizes[a.pkg]?.let { a to it } }
        .sortedByDescending { it.second.total }
        .take(20)
    val appColor = Accent.Storage.start
    val otherColor = Accent.Sensors.start
    val freeColor = P.track

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { ScreenHeader("Storage", "Internal · ${Fmt.bytes(storage.totalBytes, 0)}") }
        item {
            Panel(Modifier.padding(horizontal = 16.dp).enter(0), tone = Accent.Storage, padding = 20.dp) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val parts = if (usageAccess && appTotal > 0) {
                        listOf(appTotal.toFloat() to appColor, other.toFloat() to otherColor)
                    } else {
                        listOf(storage.usedBytes.toFloat() to appColor)
                    }
                    Donut(parts, storage.totalBytes.toFloat(), size = 200.dp, stroke = 20.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ValueText(Fmt.percent(storage.usedFraction).removeSuffix("%"), "%", Type.Big)
                            Text("used", style = Type.BodySmall, color = P.textMuted)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (usageAccess && appTotal > 0) {
                    LegendRow(appColor, "Apps and their data", Fmt.bytes(appTotal))
                    LegendRow(otherColor, "Photos, files and system", Fmt.bytes(other))
                } else {
                    LegendRow(appColor, "Used", Fmt.bytes(storage.usedBytes))
                }
                LegendRow(freeColor, "Free", Fmt.bytes(storage.freeBytes))
                if (apps.sizesLoading) {
                    Spacer(Modifier.height(8.dp))
                    Text("Still measuring apps; totals will grow for a few seconds.", style = Type.BodySmall, color = P.textMuted)
                }
            }
        }
        item {
            TileGrid(
                buildList {
                    add(TileData("Free", Fmt.bytes(storage.freeBytes), tone = Accent.Storage))
                    add(TileData("Used", Fmt.bytes(storage.usedBytes)))
                    if (usageAccess && cacheTotal > 0) add(TileData("Clearable cache", Fmt.bytes(cacheTotal), tone = Accent.Network))
                    if (usageAccess) add(TileData("Apps measured", apps.sizes.size.toString()))
                },
                Modifier.padding(16.dp),
            )
        }
        if (!usageAccess) {
            item { UsageAccessCard("The breakdown by app", Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) }
        }
        item {
            Text(
                "Android doesn't let apps break down photos, videos and files without media access, so they're grouped with the system.",
                style = Type.BodySmall,
                color = P.textMuted,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }
        item { SectionTitle("Speed test") }
        item { SpeedTestPanel(vm, speed, speedRunning, Modifier.padding(horizontal = 16.dp)) }
        if (storage.volumes.size > 1 || storage.volumes.any { it.removable }) {
            item { SectionTitle("Volumes") }
            item {
                InfoGroup(
                    storage.volumes.map { v ->
                        val size = if (v.totalBytes != null && v.freeBytes != null) {
                            "${Fmt.bytes(v.totalBytes - v.freeBytes)} of ${Fmt.bytes(v.totalBytes)}"
                        } else {
                            v.state
                        }
                        (v.name + if (v.removable) " (removable)" else "") to size
                    },
                    Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        if (usageAccess) {
            item { SectionTitle("Largest apps") }
            if (top.isEmpty()) {
                item { Callout("Measuring…", Modifier.padding(horizontal = 16.dp)) }
            }
            val biggest = top.firstOrNull()?.second?.total?.toFloat()?.coerceAtLeast(1f) ?: 1f
            itemsIndexed(top, key = { _, pr -> pr.first.pkg }) { i, (a, s) ->
                GroupedRow(first = i == 0, last = i == top.size - 1, modifier = Modifier.animateItem()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tap(haptic = false) { openAppInfo(context, a.pkg) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(vm.repo, a.pkg, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(a.label, style = Type.Body.copy(fontWeight = FontWeight.Medium), color = P.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(Fmt.bytes(s.total), style = Type.ValueSmall.copy(fontSize = Type.BodySmall.fontSize), color = P.text)
                            }
                            Spacer(Modifier.height(6.dp))
                            Meter(s.total / biggest, Accent.Storage, height = 5.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "App ${Fmt.bytes(s.appBytes)} · data ${Fmt.bytes(s.dataBytes)} · cache ${Fmt.bytes(s.cacheBytes)}",
                                style = Type.BodySmall.copy(fontSize = Type.Label.fontSize),
                                color = P.textMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (top.isNotEmpty()) {
                item {
                    Text(
                        "Tap an app to open its system page, where you can clear its cache or storage.",
                        style = Type.BodySmall,
                        color = P.textMuted,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, value: String) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color),
        )
        Spacer(Modifier.width(10.dp))
        Text(label, style = Type.Body, color = P.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = Type.ValueSmall, color = P.text)
    }
}

@Composable
private fun SpeedTestPanel(vm: MainViewModel, speed: SpeedTestResult?, running: Boolean, modifier: Modifier) {
    Panel(modifier, tone = Accent.Storage, padding = 20.dp) {
        val scale = maxOf(1500.0, (speed?.writeMBps ?: 0.0) * 1.2, (speed?.readMBps ?: 0.0) * 1.2)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpeedGauge("Write", speed?.writeMBps, scale, Accent.Storage, Modifier.weight(1f), running)
            SpeedGauge("Read", speed?.readMBps, scale, Accent.Sensors, Modifier.weight(1f), running)
        }
        Spacer(Modifier.height(14.dp))
        PillButton(
            if (running) "Testing…" else if (speed == null) "Run speed test" else "Run again",
            onClick = { vm.runSpeedTest() },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Bolt,
            tone = Accent.Storage,
            enabled = !running,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Writes a 128 MB file to this app's private space, reads it back and deletes it. " +
                if (speed != null) "Read can look faster than it is because Android may serve the file from memory." else "Takes a few seconds.",
            style = Type.BodySmall,
            color = P.textMuted,
        )
    }
}

@Composable
private fun SpeedGauge(label: String, mbps: Double?, scale: Double, tone: Tone, modifier: Modifier, running: Boolean) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.BottomCenter) {
            SemiGauge(((mbps ?: 0.0) / scale).toFloat(), tone, Modifier.fillMaxWidth().height(76.dp), stroke = 10.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (running && mbps == null) {
                    Text("…", style = Type.Value, color = P.textMuted)
                } else {
                    ValueText(mbps?.let { Fmt.number(it, 0) } ?: "—", "MB/s", Type.Value)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Overline(label)
    }
}
