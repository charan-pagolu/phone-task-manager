package dev.phonetaskmanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.InfoSection

/** Like Task Manager's Details / System information: everything static about the phone. */
@Composable
fun DetailsTab(sections: List<InfoSection>, features: List<String>, uptimeMs: Long) {
    var showFeatures by rememberSaveable { mutableStateOf(false) }
    if (sections.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            SectionCard("Right now") {
                InfoRow("Up time", Fmt.uptime(uptimeMs) + "  (d:hh:mm:ss)")
            }
        }
        items(sections, key = { it.title }) { section ->
            SectionCard(section.title) {
                section.rows.forEach { (k, v) -> InfoRow(k, v) }
            }
        }
        item {
            SectionCard("System features (${features.size})") {
                Text(
                    if (showFeatures) "Tap to hide" else "Tap to show every feature this phone declares",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showFeatures = !showFeatures }
                        .padding(vertical = 4.dp),
                )
                if (showFeatures) {
                    features.forEach {
                        Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 1.dp))
                    }
                }
            }
        }
    }
}
