package dev.phonetaskmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.UpdateSpeed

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
    "Ending other apps: App info opens Android's own page, where Force stop is",
    "Live disk read/write activity",
    "CPU and skin temperature sensors on most newer phones",
    "Battery design capacity and exact health % (most phones keep these to the system)",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessSheet(usageAccess: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val p = P
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.bg,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Text("What this app can see", style = Type.Heading.copy(fontSize = Type.Title.fontSize * 0.75f), color = p.text)
                    Spacer(Modifier.height(4.dp))
                    Text("Everything stays on your phone. The app has no internet permission.", style = Type.BodySmall, color = p.textSecondary)
                }
            }
            item { Group(Icons.Rounded.CheckCircle, Accent.Battery, "Works with no permission", null, worksWithoutPermission) }
            item {
                Group(Icons.Rounded.Lock, Accent.Apps, "Needs Usage Access", if (usageAccess) "On" else "Off", needsUsageAccess) {
                    if (!usageAccess) {
                        Spacer(Modifier.height(12.dp))
                        PillButton("Turn on Usage Access", onClick = { openUsageAccessSettings(context) }, tone = Accent.Apps)
                    }
                }
            }
            item {
                Group(
                    Icons.Rounded.LocationOn,
                    Accent.Network,
                    "Optional: location",
                    null,
                    listOf("Only to show the Wi-Fi network's name. Asked when you tap Show Wi-Fi name on the Network page."),
                )
            }
            item { Group(Icons.Rounded.VisibilityOff, Accent.Upload, "Hidden from all normal apps", null, hiddenByAndroid) }
            item {
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = Accent.Good, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Nothing leaves your phone: no internet permission, no data sent anywhere.", style = Type.BodySmall, color = p.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun Group(icon: ImageVector, tone: Tone, title: String, badge: String?, lines: List<String>, extra: (@Composable () -> Unit)? = null) {
    Panel(tone = tone) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tone, 32.dp, 18.dp)
            Spacer(Modifier.width(10.dp))
            Text(title, style = Type.Body.copy(fontWeight = FontWeight.SemiBold), color = P.text, modifier = Modifier.weight(1f))
            if (badge != null) Chip(badge, tone = if (badge == "On") Tone(Accent.Good, Accent.Good) else Tone(Accent.Warn, Accent.Warn))
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lines.forEach { line ->
                Row {
                    Box(
                        Modifier
                            .padding(top = 7.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(tone.start),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(line, style = Type.BodySmall, color = P.textSecondary)
                }
            }
        }
        extra?.invoke()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedSheet(current: UpdateSpeed, onPick: (UpdateSpeed) -> Unit, onDismiss: () -> Unit) {
    val p = P
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.bg,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 40.dp)) {
            Text("Update speed", style = Type.Heading, color = p.text, modifier = Modifier.padding(horizontal = 8.dp))
            Text("How often the live numbers refresh. Faster uses a little more battery.", style = Type.BodySmall, color = p.textSecondary, modifier = Modifier.padding(horizontal = 8.dp))
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(p.surface)
                    .border(1.dp, p.hairline, CardShape),
            ) {
                UpdateSpeed.entries.forEachIndexed { i, s ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tap { onPick(s) }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiveDot(if (s == UpdateSpeed.Paused) Accent.Warn else Accent.Good, live = s == current && s != UpdateSpeed.Paused)
                        Spacer(Modifier.width(10.dp))
                        Text(s.label, style = Type.Body, color = p.text, modifier = Modifier.weight(1f))
                        if (s == current) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Accent.Cpu.end, modifier = Modifier.size(20.dp))
                    }
                    if (i < UpdateSpeed.entries.size - 1) {
                        Box(
                            Modifier
                                .padding(start = 18.dp)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(p.hairline),
                        )
                    }
                }
            }
        }
    }
}
