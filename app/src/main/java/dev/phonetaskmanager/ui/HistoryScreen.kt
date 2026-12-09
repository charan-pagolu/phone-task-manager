package dev.phonetaskmanager.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.phonetaskmanager.TrendRange
import dev.phonetaskmanager.TrendState
import dev.phonetaskmanager.bg.Background
import dev.phonetaskmanager.core.AlertKind
import dev.phonetaskmanager.core.AlertSettings
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.core.Trends
import dev.phonetaskmanager.data.BatterySnapshot
import dev.phonetaskmanager.widget.PulseWidget
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

private const val HOUR = 60 * 60 * 1000L
private const val DAY = 24 * HOUR

private fun timeText(t: Long, is24: Boolean, withDay: Boolean): String {
    val pattern = (if (withDay) "EEE " else "") + (if (is24) "HH:mm" else "h:mm a")
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(t))
}

/** Hour marks for a one-day chart, or weekday marks for a week. */
private fun xLabels(t: TrendState, is24: Boolean): List<Pair<Long, String>> =
    if (t.range == TrendRange.Today) {
        listOf(0, 6, 12, 18).map { h ->
            val label = if (is24) String.format(Locale.US, "%02d:00", h) else when (h) {
                0 -> "12 AM"
                12 -> "12 PM"
                else -> "${h % 12} ${if (h < 12) "AM" else "PM"}"
            }
            (t.startMs + h * HOUR) to label
        }
    } else {
        val f = SimpleDateFormat("EEE", Locale.getDefault())
        (0 until 7).map { d -> (t.startMs + d * DAY + DAY / 2) to f.format(Date(t.startMs + d * DAY + DAY / 2)) }
    }

// ---------------------------------------------------------------- Overview cards

/** "Today" card on the Overview home: battery line for the day and the headline numbers. */
@Composable
fun HistoryCard(today: TrendState, modifier: Modifier, onClick: () -> Unit) {
    val p = P
    val pts = today.points
    val day = remember(pts) { Trends.batteryDay(pts) }
    val data = remember(pts) {
        Trends.dataBuckets(pts, today.startMs, DAY, 1).firstOrNull()?.total ?: 0L
    }
    Panel(modifier, tone = Accent.Battery, padding = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.History, Accent.Battery, 30.dp, 17.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Today", style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold), color = p.textSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        if (pts.size < 2) {
            Text("Your day's history starts now", style = Type.Heading, color = p.text)
            Text(
                "Battery, heat and data are saved every 15 minutes, even with the app closed.",
                style = Type.BodySmall,
                color = p.textMuted,
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column {
                    Overline("Battery used")
                    ValueText(day.usedPct.toString(), "%", Type.Value)
                }
                Column {
                    Overline("Charged")
                    ValueText(day.chargedPct.toString(), "%", Type.Value)
                }
                Column {
                    Overline("Data")
                    val (v, u) = splitUnit(Fmt.bytes(data))
                    ValueText(v, u, Type.Value)
                }
            }
            Spacer(Modifier.height(10.dp))
            TimeChart(
                points = pts.filter { it.battery >= 0 }.map { TimePoint(it.t, it.battery.toFloat(), it.charging) },
                startMs = today.startMs,
                endMs = today.startMs + DAY,
                min = 0f,
                max = 100f,
                tone = Accent.Battery,
                xLabels = emptyList(),
                scrubLabel = { "" },
                compact = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            )
        }
    }
}

/** Offers the home screen widget, using Android's own "Add to home screen" prompt where the launcher has it. */
@Composable
fun WidgetCard(modifier: Modifier) {
    val context = LocalContext.current
    val p = P
    var added by remember { mutableStateOf(PulseWidget.hasWidgets(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { added = PulseWidget.hasWidgets(context) }
    Panel(modifier, tone = Accent.Memory, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Widgets, Accent.Memory, 40.dp, 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Home screen widget", style = Type.ValueSmall, color = p.text)
                Text(
                    if (added) "On your home screen. Tap it to open the app." else "Battery, memory and storage rings at a glance",
                    style = Type.BodySmall,
                    color = p.textMuted,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (!added) {
                PillButton("Add", onClick = {
                    if (!PulseWidget.requestPin(context)) {
                        Toast.makeText(
                            context,
                            "Long-press your home screen, tap Widgets, then find Phone Task Manager.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }, tone = Accent.Memory)
            }
        }
    }
}

// ---------------------------------------------------------------- History page

@Composable
fun HistoryPage(t: TrendState, onRange: (TrendRange) -> Unit) {
    val context = LocalContext.current
    val is24 = DateFormat.is24HourFormat(context)
    val week = t.range == TrendRange.Week
    val labels = remember(t.startMs, t.range, is24) { xLabels(t, is24) }
    val pts = t.points
    val end = t.startMs + if (week) 7 * DAY else DAY

    Segmented(
        TrendRange.entries.map { it.label },
        t.range.ordinal,
        { onRange(TrendRange.entries[it]) },
        Modifier.enter(0),
        tone = Accent.Battery,
    )

    if (t.loaded && pts.size < 2) {
        Panel(Modifier.enter(1)) {
            EmptyState(
                Icons.Rounded.History,
                "History starts now",
                "A reading is saved about every 15 minutes, even with the app closed. Come back in an hour to see your day take shape.",
                tone = Accent.Battery,
            )
        }
        return
    }

    // Battery
    val day = remember(pts) { Trends.batteryDay(pts) }
    Panel(Modifier.enter(1), tone = Accent.Battery, padding = 0.dp) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
            Overline("Battery used")
            ValueText(day.usedPct.toString(), "%", Type.Hero)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Charged ${day.chargedPct}%", tone = Accent.Battery, icon = Icons.Rounded.BatteryChargingFull)
                day.drainPerHour?.let { Chip("${Trends.pct(it)}% an hour unplugged") }
            }
        }
        TimeChart(
            points = pts.filter { it.battery >= 0 }.map { TimePoint(it.t, it.battery.toFloat(), it.charging) },
            startMs = t.startMs,
            endMs = end,
            min = 0f,
            max = 100f,
            tone = Accent.Battery,
            xLabels = labels,
            scrubLabel = { "${it.v.toInt()}%${if (it.mark) " ⚡" else ""}  ·  ${timeText(it.t, is24, week)}" },
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
        Row(Modifier.padding(start = 20.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Accent.Good.copy(alpha = 0.35f)),
            )
            Spacer(Modifier.width(6.dp))
            Text("Charging", style = Type.BodySmall, color = P.textMuted)
        }
    }

    // Temperature
    val temps = pts.mapNotNull { p -> p.tempC?.let { TimePoint(p.t, it) } }
    if (temps.size >= 2) {
        val lo = floor((temps.minOf { it.v } - 2f) / 5f) * 5f
        val hi = ceil((temps.maxOf { it.v } + 2f) / 5f) * 5f
        Panel(Modifier.enter(2), tone = Accent.Thermal, padding = 0.dp) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                Overline("Battery temperature · peak")
                ValueText(day.peakTempC?.let { String.format(Locale.US, "%.1f", it) } ?: "—", "°C", Type.Hero)
                day.avgTempC?.let {
                    Spacer(Modifier.height(6.dp))
                    Chip(String.format(Locale.US, "Average %.1f°C", it), tone = Accent.Thermal)
                }
            }
            TimeChart(
                points = temps,
                startMs = t.startMs,
                endMs = end,
                min = lo,
                max = hi,
                tone = Accent.Thermal,
                xLabels = labels,
                scrubLabel = { String.format(Locale.US, "%.1f°C  ·  %s", it.v, timeText(it.t, is24, week)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }

    // Data
    val buckets = remember(pts, t.startMs, week) {
        if (week) Trends.dataBuckets(pts, t.startMs, DAY, 7) else Trends.dataBuckets(pts, t.startMs, HOUR, 24)
    }
    val totalWifi = buckets.sumOf { it.wifiBytes }
    val totalMobile = buckets.sumOf { it.mobileBytes }
    Panel(Modifier.enter(3), tone = Accent.Network, padding = 0.dp) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
            Overline("Data used")
            val (v, u) = splitUnit(Fmt.bytes(totalWifi + totalMobile))
            ValueText(v, u, Type.Hero)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Wi-Fi ${Fmt.bytes(totalWifi)}", tone = Accent.Network)
                Chip("Mobile ${Fmt.bytes(totalMobile)}", tone = Accent.Upload)
            }
        }
        val dayFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
        BarChart(
            slots = buckets.map { BarSlot(it.startMs, it.wifiBytes.toFloat(), it.mobileBytes.toFloat()) },
            toneA = Accent.Network,
            toneB = Accent.Upload,
            xLabels = if (week) {
                (0 until 7).associateWith { dayFmt.format(Date(t.startMs + it * DAY + DAY / 2)) }
            } else {
                labels.mapIndexed { i, (_, text) -> i * 6 to text }.toMap()
            },
            scrubLabel = { s ->
                val whenText = if (week) {
                    dayFmt.format(Date(s.startMs + DAY / 2))
                } else {
                    timeText(s.startMs, is24, false)
                }
                "$whenText  ·  ${Fmt.bytes(s.a.toLong())} Wi-Fi  ·  ${Fmt.bytes(s.b.toLong())} mobile"
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
        Spacer(Modifier.height(6.dp))
    }

    // Memory
    Panel(Modifier.enter(4), tone = Accent.Memory, padding = 0.dp) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
            Overline("Memory in use · average")
            val avg = pts.map { it.memUsed }.filter { it > 0f }.average().takeIf { !it.isNaN() }
            ValueText(avg?.let { String.format(Locale.US, "%.0f", it * 100) } ?: "—", "%", Type.Hero)
        }
        TimeChart(
            points = pts.filter { it.memUsed > 0f }.map { TimePoint(it.t, it.memUsed * 100f) },
            startMs = t.startMs,
            endMs = end,
            min = 0f,
            max = 100f,
            tone = Accent.Memory,
            xLabels = labels,
            scrubLabel = { "${it.v.toInt()}%  ·  ${timeText(it.t, is24, week)}" },
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }

    ExportPanel(t, Modifier.enter(5))

    Callout(
        "Saved about every 15 minutes with the app closed, and every few minutes while it's open. " +
            "Android sometimes spaces readings out when the phone sits idle; those show as breaks in the line. " +
            "History is kept for a week and never leaves your phone.",
    )
}

// ---------------------------------------------------------------- Alerts sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsSheet(settings: AlertSettings, battery: BatterySnapshot, onChange: (AlertSettings) -> Unit, onDismiss: () -> Unit) {
    val p = P
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(Background.canNotify(context)) }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        asked = true
        canNotify = Background.canNotify(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { canNotify = Background.canNotify(context) }

    fun openNotificationSettings() {
        safeStart(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun change(s: AlertSettings) {
        onChange(s)
        if (s.anyOn && !Background.canNotify(context)) {
            if (Build.VERSION.SDK_INT >= 33 && !asked) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.bg,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(horizontal = 8.dp)) {
                Text("Battery alerts", style = Type.Heading, color = p.text)
                Text(
                    "Checked every 15 minutes with the app closed, and every minute or two when an alert is close.",
                    style = Type.BodySmall,
                    color = p.textSecondary,
                )
            }

            if (settings.anyOn && !canNotify) {
                Panel(tone = Accent.Upload, padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.NotificationsOff, Accent.Upload, 36.dp, 20.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Notifications are off", style = Type.ValueSmall, color = p.text)
                            Text("Alerts can't reach you until you allow them.", style = Type.BodySmall, color = p.textMuted)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    PillButton("Allow notifications", onClick = {
                        if (Build.VERSION.SDK_INT >= 33 && !asked) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings()
                    }, tone = Accent.Upload)
                }
            }

            AlertCard(
                icon = Icons.Rounded.BatteryChargingFull,
                tone = Accent.Battery,
                title = "Charge limit",
                line = "Tell me when charging reaches ${settings.chargeLevel}%",
                on = settings.chargeOn,
                onToggle = { change(settings.copy(chargeOn = it)) },
                value = settings.chargeLevel,
                range = 50..100,
                step = 5,
                unit = "%",
                onValue = { change(settings.copy(chargeLevel = it)) },
            )
            AlertCard(
                icon = Icons.Rounded.BatteryAlert,
                tone = Accent.Upload,
                title = "Low battery",
                line = "Tell me when the battery drops to ${settings.lowLevel}%",
                on = settings.lowOn,
                onToggle = { change(settings.copy(lowOn = it)) },
                value = settings.lowLevel,
                range = 5..50,
                step = 5,
                unit = "%",
                onValue = { change(settings.copy(lowLevel = it)) },
            )
            AlertCard(
                icon = Icons.Rounded.DeviceThermostat,
                tone = Accent.Thermal,
                title = "Battery heat",
                line = "Tell me when the battery reaches ${settings.heatC}°C",
                on = settings.heatOn,
                onToggle = { change(settings.copy(heatOn = it)) },
                value = settings.heatC,
                range = 35..50,
                step = 1,
                unit = "°C",
                onValue = { change(settings.copy(heatC = it)) },
            )

            PillButton(
                "Send a test alert",
                onClick = {
                    if (Background.canNotify(context)) {
                        Background.notify(context, AlertKind.Charged, battery, test = true)
                    } else if (Build.VERSION.SDK_INT >= 33 && !asked) {
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openNotificationSettings()
                    }
                },
                icon = Icons.Rounded.NotificationsActive,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AlertCard(
    icon: ImageVector,
    tone: Tone,
    title: String,
    line: String,
    on: Boolean,
    onToggle: (Boolean) -> Unit,
    value: Int,
    range: IntRange,
    step: Int,
    unit: String,
    onValue: (Int) -> Unit,
) {
    val p = P
    // The slider moves freely while dragging and saves once, when you let go.
    var drag by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(p.surface)
            .border(1.dp, if (on) tone.start.copy(alpha = 0.35f) else p.hairline, CardShape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tone, 38.dp, 21.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.ValueSmall, color = p.text)
                Text(line.replace(value.toString() + unit, drag.toInt().toString() + unit), style = Type.BodySmall, color = p.textMuted)
            }
            Switch(
                checked = on,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = tone.start,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = p.textSecondary,
                    uncheckedTrackColor = p.surfaceHigh,
                    uncheckedBorderColor = p.hairline,
                ),
            )
        }
        if (on) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = drag,
                    onValueChange = { drag = (Math.round(it / step) * step).toFloat() },
                    onValueChangeFinished = { onValue(drag.toInt()) },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
                    colors = SliderDefaults.colors(
                        thumbColor = tone.end,
                        activeTrackColor = tone.start,
                        inactiveTrackColor = p.track,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(tone.soft(if (p.dark) 0.2f else 0.12f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        "${drag.toInt()}$unit",
                        style = Type.ValueSmall,
                        color = if (p.dark) tone.end else tone.start,
                    )
                }
            }
        }
    }
}

/** Midnight today, local time. */
fun startOfDay(daysAgo: Int = 0): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -daysAgo)
}.timeInMillis
