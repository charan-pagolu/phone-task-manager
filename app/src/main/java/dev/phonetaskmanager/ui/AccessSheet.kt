package dev.phonetaskmanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val worksWithoutPermission = listOf(
    "CPU clock speed of every core, core types, governor",
    "RAM in use, available, cached, swap",
    "Battery level, health, temperature, voltage, current, charge cycles (Android 14+)",
    "Live download and upload speed, connection type, IP addresses, Wi-Fi signal",
    "Total storage, free space, storage speed test",
    "Every sensor with live readings",
    "Device, Android, display, camera and security details",
    "Installed apps with version, install date and target Android version",
)

private val needsUsageAccess = listOf(
    "Which apps are on screen, running a foreground service, or used recently",
    "Screen time and opens per app, unlocks",
    "App, data and cache size per app",
    "Wi-Fi and mobile data used per app and per month",
)

private val hiddenByAndroid = listOf(
    "Total CPU usage % and per-app CPU (blocked since Android 8): the CPU graph estimates load from clock speeds instead",
    "Per-app memory use and a live list of every running process (blocked since Android 7)",
    "Ending other apps: the Force stop button opens Android's own app page instead",
    "Live disk read/write activity",
    "CPU and skin temperature sensors on most newer phones",
    "Battery design capacity and exact health % (most phones keep these to the system)",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessSheet(usageAccess: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            item {
                Text("What this app can see", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Group("Works with no permission", worksWithoutPermission)
                Group("Needs Usage Access " + if (usageAccess) "(on)" else "(off)", needsUsageAccess)
                if (!usageAccess) {
                    Button(onClick = { openUsageAccessSettings(context) }) { Text("Turn on Usage Access") }
                    Spacer(Modifier.height(12.dp))
                }
                Group("Optional: location", listOf("Only to show the Wi-Fi network's name. Asked when you tap \"Show Wi-Fi name\"."))
                Group("Hidden from all normal apps by Android", hiddenByAndroid)
                Text(
                    "Nothing leaves your phone: the app has no internet permission and sends no data anywhere.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Group(title: String, lines: List<String>) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { line ->
            Row {
                Text("•  ", style = MaterialTheme.typography.bodyMedium)
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}
