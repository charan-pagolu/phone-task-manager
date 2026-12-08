package dev.phonetaskmanager.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.AppsState
import dev.phonetaskmanager.MainViewModel
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.SpeedTestResult
import dev.phonetaskmanager.data.StorageSnapshot

@Composable
fun StorageTab(
    vm: MainViewModel,
    storage: StorageSnapshot,
    apps: AppsState,
    usageAccess: Boolean,
    speed: SpeedTestResult?,
    speedRunning: Boolean,
) {
    val context = LocalContext.current
    val appTotal = apps.sizes.values.sumOf { it.total }
    val cacheTotal = apps.sizes.values.sumOf { it.cacheBytes }
    val other = (storage.usedBytes - appTotal).coerceAtLeast(0)
    val top = apps.apps
        .mapNotNull { a -> apps.sizes[a.pkg]?.let { a to it } }
        .sortedByDescending { it.second.total }
        .take(25)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            SectionCard("Internal storage") {
                Text(
                    "${Fmt.bytes(storage.usedBytes)} used of ${Fmt.bytes(storage.totalBytes, 0)}",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(8.dp))
                val appColor = Accent.Storage
                val otherColor = Accent.Storage.copy(alpha = 0.45f)
                SegmentBar(
                    if (usageAccess && appTotal > 0) {
                        listOf(appTotal.toFloat() to appColor, other.toFloat() to otherColor)
                    } else {
                        listOf(storage.usedBytes.toFloat() to appColor)
                    },
                    storage.totalBytes.toFloat(),
                    height = 22.dp,
                )
                Spacer(Modifier.height(8.dp))
                if (usageAccess && appTotal > 0) {
                    Legend(appColor, "Apps and their data", Fmt.bytes(appTotal))
                    Legend(otherColor, "Photos, files, system and other users", Fmt.bytes(other))
                }
                Legend(MaterialTheme.colorScheme.surfaceVariant, "Free", Fmt.bytes(storage.freeBytes))
                if (usageAccess && cacheTotal > 0) {
                    InfoRow("Clearable app cache", Fmt.bytes(cacheTotal))
                }
                if (apps.sizesLoading) {
                    NoteText("Still measuring apps, totals will grow for a few seconds.")
                }
                NoteText(
                    "Android doesn't let apps break down photos, videos and files without media access, so they're grouped " +
                        "with the system as \"other\".",
                )
            }
        }
        if (storage.volumes.size > 1 || storage.volumes.any { it.removable }) {
            item {
                SectionCard("Volumes") {
                    storage.volumes.forEach { v ->
                        val size = if (v.totalBytes != null && v.freeBytes != null) {
                            "${Fmt.bytes(v.totalBytes - v.freeBytes)} used of ${Fmt.bytes(v.totalBytes)}"
                        } else {
                            v.state
                        }
                        InfoRow(v.name + if (v.removable) " (removable)" else "", size)
                    }
                }
            }
        }
        item {
            SectionCard("Speed test") {
                Text(
                    "Writes a 128 MB file to this app's private space, flushes it to the chip, reads it back and deletes it. " +
                        "Takes a few seconds.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { vm.runSpeedTest() }, enabled = !speedRunning) { Text("Run speed test") }
                    if (speedRunning) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(Modifier.size(24.dp))
                    }
                }
                speed?.let {
                    Spacer(Modifier.height(8.dp))
                    StatGrid(
                        listOf(
                            "Sequential write" to "${Fmt.number(it.writeMBps, 0)} MB/s",
                            "Read back" to "${Fmt.number(it.readMBps, 0)} MB/s",
                        ),
                    )
                    NoteText("The read figure can be inflated because Android may serve the file from memory it just wrote.")
                }
            }
        }
        item {
            SectionCard("Largest apps") {
                when {
                    !usageAccess -> Text("Needs Usage Access.", style = MaterialTheme.typography.bodyMedium)
                    top.isEmpty() -> Text("Measuring…", style = MaterialTheme.typography.bodyMedium)
                    else -> top.forEach { (a, s) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { openAppInfo(context, a.pkg) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(vm.repo, a.pkg, 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "App ${Fmt.bytes(s.appBytes)} · data ${Fmt.bytes(s.dataBytes)} · cache ${Fmt.bytes(s.cacheBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(Fmt.bytes(s.total), style = MaterialTheme.typography.labelLarge)
                        }
                        SegmentBar(listOf(s.total.toFloat() to Accent.Storage), top.first().second.total.toFloat(), height = 4.dp)
                    }
                }
                if (usageAccess && top.isNotEmpty()) {
                    NoteText("Tap an app to open its system page, where you can clear its cache or storage.")
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String, value: String) {
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        SegmentBar(listOf(1f to color), 1f, Modifier.width(14.dp), height = 14.dp)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
