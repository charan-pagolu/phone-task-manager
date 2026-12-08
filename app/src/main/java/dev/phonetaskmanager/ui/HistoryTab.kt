package dev.phonetaskmanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.AppsState
import dev.phonetaskmanager.HistoryRange
import dev.phonetaskmanager.HistoryState
import dev.phonetaskmanager.MainViewModel
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.DataUse

private enum class HistorySort(val label: String) { Screen("Screen time"), Data("Data used") }

private data class HistoryRow(
    val pkg: String,
    val label: String,
    val foregroundMs: Long,
    val opens: Int?,
    val data: DataUse?,
)

/** Like Task Manager's App history tab: what each app used over a period. Everything here needs Usage Access. */
@Composable
fun HistoryTab(vm: MainViewModel, history: HistoryState, apps: AppsState, usageAccess: Boolean) {
    if (!usageAccess) {
        Column(Modifier.fillMaxSize()) { UsageAccessBanner("App history (screen time and data use per app)") }
        return
    }
    var sort by rememberSaveable { mutableStateOf(HistorySort.Screen) }
    val rows = remember(history, apps.apps, sort) {
        val byPkg = apps.apps.associateBy { it.pkg }
        // Data use is per Linux user ID; several system packages can share one, so give it to the first app only.
        val uidOwner = HashMap<Int, String>()
        apps.apps.forEach { a -> uidOwner.putIfAbsent(a.uid, a.pkg) }
        val pkgs = history.foregroundMs.keys + apps.apps.filter { uidOwner[it.uid] == it.pkg && (history.dataByUid[it.uid]?.total ?: 0L) > 0 }
            .map { it.pkg }
        pkgs.distinct().mapNotNull { pkg ->
            val a = byPkg[pkg] ?: return@mapNotNull null
            HistoryRow(
                pkg = pkg,
                label = a.label,
                foregroundMs = history.foregroundMs[pkg] ?: 0L,
                opens = history.opens[pkg],
                data = if (uidOwner[a.uid] == pkg) history.dataByUid[a.uid] else null,
            )
        }.let { list ->
            when (sort) {
                HistorySort.Screen -> list.sortedByDescending { it.foregroundMs }
                HistorySort.Data -> list.sortedByDescending { it.data?.total ?: 0L }
            }
        }
    }
    val totalScreen = history.foregroundMs.values.sum()
    val maxScreen = rows.maxOfOrNull { it.foregroundMs }?.coerceAtLeast(1L) ?: 1L
    val maxData = rows.maxOfOrNull { it.data?.total ?: 0L }?.coerceAtLeast(1L) ?: 1L

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HistoryRange.entries.forEach { r ->
                    FilterChip(selected = history.range == r, onClick = { vm.loadHistory(r) }, label = { Text(r.label) })
                }
            }
        }
        item {
            SectionCard("Summary") {
                StatGrid(
                    buildList {
                        add("Screen time" to Fmt.duration(totalScreen))
                        history.unlocks?.let { add("Unlocks" to it.toString()) }
                        history.deviceData?.let {
                            add("Wi-Fi data" to Fmt.bytes(it.wifiBytes))
                            add("Mobile data" to Fmt.bytes(it.mobileBytes))
                        }
                    },
                )
                if (history.range != HistoryRange.Today) {
                    NoteText("Longer periods use Android's daily usage totals, so screen time can differ slightly from Digital Wellbeing.")
                }
            }
        }
        item {
            Row(
                Modifier.padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sort by", style = MaterialTheme.typography.labelMedium)
                HistorySort.entries.forEach { s ->
                    FilterChip(selected = sort == s, onClick = { sort = s }, label = { Text(s.label) })
                }
            }
        }
        if (history.loading) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }
        } else if (rows.isEmpty()) {
            item { Text("No app activity recorded for this period.", Modifier.padding(16.dp)) }
        }
        items(rows, key = { it.pkg }) { r ->
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(vm.repo, r.pkg, 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val sub = buildList {
                            add(Fmt.duration(r.foregroundMs))
                            r.opens?.let { add("opened $it×") }
                            r.data?.let {
                                add("Wi-Fi ${Fmt.bytes(it.wifiBytes)}")
                                add("mobile ${Fmt.bytes(it.mobileBytes)}")
                            }
                        }.joinToString(" · ")
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val (value, max, color) = when (sort) {
                    HistorySort.Screen -> Triple(r.foregroundMs.toFloat(), maxScreen.toFloat(), Accent.Cpu)
                    HistorySort.Data -> Triple((r.data?.total ?: 0L).toFloat(), maxData.toFloat(), Accent.Network)
                }
                SegmentBar(listOf(value to color), max, Modifier.padding(top = 6.dp), height = 6.dp)
            }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp))
        }
    }
}
