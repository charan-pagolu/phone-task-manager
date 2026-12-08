package dev.phonetaskmanager.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.AppsState
import dev.phonetaskmanager.HistoryRange
import dev.phonetaskmanager.HistoryState
import dev.phonetaskmanager.MainViewModel
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.DataUse

private enum class ActivitySort(val label: String) { Screen("Screen time"), Data("Data used") }

private data class ActivityRow(
    val pkg: String,
    val label: String,
    val foregroundMs: Long,
    val opens: Int?,
    val data: DataUse?,
)

/** Like Task Manager's App history: what each app used over a period. Everything here needs Usage Access. */
@Composable
fun ActivityScreen(vm: MainViewModel, history: HistoryState, apps: AppsState, usageAccess: Boolean, contentPadding: PaddingValues) {
    var sort by rememberSaveable { mutableStateOf(ActivitySort.Screen) }
    val rows = remember(history, apps.apps, sort) {
        val byPkg = apps.apps.associateBy { it.pkg }
        // Data use is per Linux user ID; several system packages can share one, so give it to the first app only.
        val uidOwner = HashMap<Int, String>()
        apps.apps.forEach { a -> uidOwner.putIfAbsent(a.uid, a.pkg) }
        val pkgs = history.foregroundMs.keys + apps.apps
            .filter { uidOwner[it.uid] == it.pkg && (history.dataByUid[it.uid]?.total ?: 0L) > 0 }
            .map { it.pkg }
        pkgs.distinct().mapNotNull { pkg ->
            val a = byPkg[pkg] ?: return@mapNotNull null
            ActivityRow(
                pkg = pkg,
                label = a.label,
                foregroundMs = history.foregroundMs[pkg] ?: 0L,
                opens = history.opens[pkg],
                data = if (uidOwner[a.uid] == pkg) history.dataByUid[a.uid] else null,
            )
        }.let { list ->
            when (sort) {
                ActivitySort.Screen -> list.filter { it.foregroundMs > 0 }.sortedByDescending { it.foregroundMs }
                ActivitySort.Data -> list.filter { (it.data?.total ?: 0L) > 0 }.sortedByDescending { it.data?.total ?: 0L }
            }
        }
    }
    val totalScreen = history.foregroundMs.values.sum()
    val top5 = remember(history) {
        history.foregroundMs.entries.sortedByDescending { it.value }.take(5)
    }
    val labels = remember(apps.apps) { apps.apps.associate { it.pkg to it.label } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { ScreenHeader("Activity", "Screen time and data per app") }
        if (!usageAccess) {
            item { UsageAccessCard("App activity (screen time and data per app)", Modifier.padding(horizontal = 16.dp)) }
            return@LazyColumn
        }
        item {
            Segmented(
                HistoryRange.entries.map { it.label },
                history.range.ordinal,
                { vm.loadHistory(HistoryRange.entries[it]) },
                Modifier.padding(horizontal = 16.dp),
                tone = Accent.Cpu,
            )
        }
        item {
            Panel(Modifier.padding(16.dp).enter(0), tone = Accent.Cpu, padding = 20.dp) {
                Overline(if (history.range == HistoryRange.Today) "Screen time today" else "Screen time · ${history.range.label}")
                Spacer(Modifier.height(4.dp))
                if (history.loading) {
                    Text("…", style = Type.Hero, color = P.textMuted)
                } else {
                    HeroDuration(totalScreen)
                    if (history.range != HistoryRange.Today && totalScreen > 0) {
                        val days = if (history.range == HistoryRange.Week) 7 else 30
                        Text("${Fmt.duration(totalScreen / days)} a day on average", style = Type.BodySmall, color = P.textSecondary)
                    }
                }
                if (top5.isNotEmpty() && totalScreen > 0) {
                    Spacer(Modifier.height(16.dp))
                    val parts = top5.mapIndexed { i, e -> e.value.toFloat() to Accent.series[i % Accent.series.size].start }
                    val rest = (totalScreen - top5.sumOf { it.value }).toFloat()
                    StackedBar(parts + (rest to P.textMuted.copy(alpha = 0.35f)), totalScreen.toFloat(), height = 12.dp)
                    Spacer(Modifier.height(12.dp))
                    top5.chunked(2).forEachIndexed { r, pair ->
                        Row(Modifier.padding(bottom = 6.dp)) {
                            pair.forEachIndexed { j, e ->
                                val i = r * 2 + j
                                Row(Modifier.weight(1f)) {
                                    LegendSmall(Accent.series[i % Accent.series.size].start, "${labels[e.key] ?: e.key} · ${Fmt.duration(e.value)}")
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                TileGrid(
                    buildList {
                        history.unlocks?.let { add(TileData("Unlocks", it.toString(), tone = Accent.Memory)) }
                        add(TileData("Apps used", history.foregroundMs.count { it.value > 0 }.toString(), tone = Accent.Apps))
                        history.deviceData?.let {
                            add(TileData("Wi-Fi data", Fmt.bytes(it.wifiBytes), tone = Accent.Network))
                            add(TileData("Mobile data", Fmt.bytes(it.mobileBytes), tone = Accent.Upload))
                        }
                    },
                )
            }
        }
        item {
            Segmented(
                ActivitySort.entries.map { it.label },
                sort.ordinal,
                { sort = ActivitySort.entries[it] },
                Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                tone = if (sort == ActivitySort.Screen) Accent.Cpu else Accent.Network,
            )
        }
        if (!history.loading && rows.isEmpty()) {
            item { EmptyState(Icons.Rounded.BarChart, "Nothing recorded yet", "No app activity for this period.", tone = Accent.Cpu) }
        }
        val maxScreen = rows.maxOfOrNull { it.foregroundMs }?.coerceAtLeast(1L) ?: 1L
        val maxData = rows.maxOfOrNull { it.data?.total ?: 0L }?.coerceAtLeast(1L) ?: 1L
        itemsIndexed(rows, key = { _, r -> r.pkg }) { i, r ->
            GroupedRow(first = i == 0, last = i == rows.size - 1, modifier = Modifier.animateItem()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${i + 1}",
                        style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        color = P.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    AppIcon(vm.repo, r.pkg, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(r.label, style = Type.Body.copy(fontWeight = FontWeight.Medium), color = P.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(
                                if (sort == ActivitySort.Screen) Fmt.duration(r.foregroundMs) else Fmt.bytes(r.data?.total ?: 0),
                                style = Type.ValueSmall.copy(fontSize = Type.BodySmall.fontSize),
                                color = P.text,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        if (sort == ActivitySort.Screen) {
                            Meter(r.foregroundMs.toFloat() / maxScreen, Accent.Cpu, height = 5.dp)
                        } else {
                            Meter((r.data?.total ?: 0L).toFloat() / maxData, Accent.Network, height = 5.dp)
                        }
                        Spacer(Modifier.height(5.dp))
                        val sub = buildList {
                            r.opens?.let { add("opened $it×") }
                            r.data?.takeIf { it.total > 0 }?.let { add("Wi-Fi ${Fmt.bytes(it.wifiBytes)} · mobile ${Fmt.bytes(it.mobileBytes)}") }
                        }.joinToString(" · ")
                        if (sub.isNotEmpty()) Text(sub, style = Type.BodySmall.copy(fontSize = Type.Label.fontSize), color = P.textMuted, maxLines = 1)
                    }
                }
            }
        }
        if (history.range != HistoryRange.Today) {
            item {
                Text(
                    "Longer periods use Android's daily usage totals, so they can differ slightly from Digital Wellbeing.",
                    style = Type.BodySmall,
                    color = P.textMuted,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                )
            }
        }
    }
}

/** "3 h 12 m" set large, with the h and m smaller. */
@Composable
private fun HeroDuration(ms: Long) {
    val totalMin = ms / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    Row(verticalAlignment = Alignment.Bottom) {
        if (h > 0) {
            ValueText(h.toString(), "h", Type.Hero)
            Spacer(Modifier.width(10.dp))
        }
        ValueText(m.toString(), "m", Type.Hero)
    }
}

