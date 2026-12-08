package dev.phonetaskmanager.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.core.Fmt
import dev.phonetaskmanager.data.InfoSection

private enum class DevicePane(val label: String) { Specs("Specs"), Sensors("Sensors") }

@Composable
fun DeviceScreen(sections: List<InfoSection>, features: List<String>, uptimeMs: Long, contentPadding: PaddingValues) {
    var pane by rememberSaveable { mutableStateOf(DevicePane.Specs) }
    val context = LocalContext.current
    val sm = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensors = remember { sm.getSensorList(Sensor.TYPE_ALL).sortedBy { sensorTypeName(it) } }
    var showFeatures by rememberSaveable { mutableStateOf(false) }
    var openSensor by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { ScreenHeader("Device", deviceName()) }
        item {
            Segmented(
                DevicePane.entries.map { if (it == DevicePane.Sensors) "Sensors · ${sensors.size}" else it.label },
                pane.ordinal,
                { pane = DevicePane.entries[it] },
                Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp),
                tone = Accent.Sensors,
            )
        }
        when (pane) {
            DevicePane.Specs -> {
                item { HeroDevice(sections, uptimeMs, Modifier.padding(horizontal = 16.dp).enter(0)) }
                if (sections.isEmpty()) {
                    items(3) {
                        Box(
                            Modifier
                                .padding(16.dp)
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(CardShape)
                                .shimmer(),
                        )
                    }
                }
                items(sections, key = { it.title }) { s ->
                    Column {
                        Row(
                            Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val (icon, tone) = sectionLook(s.title)
                            IconBadge(icon, tone, 30.dp, 17.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(s.title, style = Type.Heading, color = P.text)
                        }
                        InfoGroup(s.rows, Modifier.padding(horizontal = 16.dp))
                    }
                }
                if (features.isNotEmpty()) {
                    item {
                        Column(Modifier.padding(top = 22.dp)) {
                            Panel(Modifier.padding(horizontal = 16.dp), onClick = { showFeatures = !showFeatures }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(Icons.Rounded.Layers, Accent.Apps, 30.dp, 17.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("System features", style = Type.Heading, color = P.text)
                                        Text("${features.size} declared by this phone", style = Type.BodySmall, color = P.textSecondary)
                                    }
                                    val r by animateFloatAsState(if (showFeatures) 180f else 0f, label = "chevron")
                                    Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = P.textSecondary, modifier = Modifier.rotate(r))
                                }
                                AnimatedVisibility(showFeatures, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                                    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        features.forEach {
                                            Text(it, style = Type.Mono.copy(fontSize = Type.Label.fontSize), color = P.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        "Long-press any row to copy it.",
                        style = Type.BodySmall,
                        color = P.textMuted,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    )
                }
            }
            DevicePane.Sensors -> {
                item {
                    Text(
                        "Tap a sensor to see it live. Move your phone around and watch.",
                        style = Type.BodySmall,
                        color = P.textMuted,
                        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 10.dp),
                    )
                }
                itemsIndexed(sensors, key = { i, s -> "$i:${s.type}:${s.name}" }) { i, s ->
                    val id = "$i:${s.type}:${s.name}"
                    SensorCard(sm, s, openSensor == id, Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp)) {
                        openSensor = if (openSensor == id) null else id
                    }
                }
            }
        }
    }
}

private fun sectionLook(title: String): Pair<ImageVector, Tone> = when (title) {
    "Device" -> Icons.Rounded.Smartphone to Accent.Apps
    "Android" -> Icons.Rounded.Android to Accent.Battery
    "Processor" -> Icons.Rounded.Speed to Accent.Cpu
    "Memory" -> Icons.Rounded.Memory to Accent.Memory
    "Display" -> Icons.Rounded.PhoneAndroid to Accent.Sensors
    "Cameras" -> Icons.Rounded.CameraAlt to Accent.Upload
    "Graphics & hardware" -> Icons.Rounded.DeveloperBoard to Accent.Network
    "Security" -> Icons.Rounded.Security to Accent.Storage
    else -> Icons.Rounded.Layers to Accent.Apps
}

@Composable
private fun HeroDevice(sections: List<InfoSection>, uptimeMs: Long, modifier: Modifier) {
    val p = P
    val android = sections.firstOrNull { it.title == "Android" }?.rows?.toMap().orEmpty()
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(
                Brush.linearGradient(
                    listOf(Accent.Apps.start.copy(alpha = 0.55f), Accent.Memory.start.copy(alpha = 0.35f), Accent.Sensors.start.copy(alpha = 0.25f)),
                ),
            )
            .background(p.surface.copy(alpha = if (p.dark) 0.55f else 0.35f))
            .border(1.dp, p.hairline, CardShape)
            .padding(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Overline(Build.MANUFACTURER, color = p.textSecondary)
                Text(Build.MODEL, style = Type.Title, color = p.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier
                    .size(56.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(p.surface.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = p.text, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Android ${Build.VERSION.RELEASE}", tone = Accent.Battery, icon = Icons.Rounded.Android)
            Chip("API ${Build.VERSION.SDK_INT}")
            android["Security patch"]?.let { Chip(it) }
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Up for ", style = Type.BodySmall, color = p.textSecondary)
            Text(Fmt.duration(uptimeMs), style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = p.text)
            Spacer(Modifier.width(8.dp))
            Text(Fmt.uptime(uptimeMs), style = Type.Mono.copy(fontSize = Type.Label.fontSize), color = p.textMuted)
        }
    }
}

// ---------------------------------------------------------------- Sensors

private fun sensorTypeName(s: Sensor): String = when (s.type) {
    Sensor.TYPE_ACCELEROMETER -> "Accelerometer"
    Sensor.TYPE_MAGNETIC_FIELD -> "Magnetometer"
    Sensor.TYPE_GYROSCOPE -> "Gyroscope"
    Sensor.TYPE_LIGHT -> "Light"
    Sensor.TYPE_PRESSURE -> "Barometer"
    Sensor.TYPE_PROXIMITY -> "Proximity"
    Sensor.TYPE_GRAVITY -> "Gravity"
    Sensor.TYPE_LINEAR_ACCELERATION -> "Linear acceleration"
    Sensor.TYPE_ROTATION_VECTOR -> "Rotation vector"
    Sensor.TYPE_RELATIVE_HUMIDITY -> "Humidity"
    Sensor.TYPE_AMBIENT_TEMPERATURE -> "Ambient temperature"
    Sensor.TYPE_GAME_ROTATION_VECTOR -> "Game rotation vector"
    Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> "Geomagnetic rotation"
    Sensor.TYPE_SIGNIFICANT_MOTION -> "Significant motion"
    Sensor.TYPE_STEP_DETECTOR -> "Step detector"
    Sensor.TYPE_STEP_COUNTER -> "Step counter"
    Sensor.TYPE_HEART_RATE -> "Heart rate"
    Sensor.TYPE_STATIONARY_DETECT -> "Stationary detect"
    Sensor.TYPE_MOTION_DETECT -> "Motion detect"
    Sensor.TYPE_HINGE_ANGLE -> "Hinge angle"
    Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> "Magnetometer (uncalibrated)"
    Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> "Gyroscope (uncalibrated)"
    Sensor.TYPE_ACCELEROMETER_UNCALIBRATED -> "Accelerometer (uncalibrated)"
    else -> s.stringType.substringAfterLast('.').replace('_', ' ').replaceFirstChar { it.uppercase() }
}

private fun sensorLook(type: Int): Pair<ImageVector, Tone> = when (type) {
    Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_LINEAR_ACCELERATION, Sensor.TYPE_GRAVITY,
    Sensor.TYPE_ACCELEROMETER_UNCALIBRATED, Sensor.TYPE_SIGNIFICANT_MOTION, Sensor.TYPE_MOTION_DETECT,
    Sensor.TYPE_STATIONARY_DETECT, Sensor.TYPE_STEP_COUNTER, Sensor.TYPE_STEP_DETECTOR,
    -> Icons.Rounded.TouchApp to Accent.Cpu
    Sensor.TYPE_GYROSCOPE, Sensor.TYPE_GYROSCOPE_UNCALIBRATED, Sensor.TYPE_ROTATION_VECTOR,
    Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR,
    -> Icons.Rounded.Sensors to Accent.Memory
    Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> Icons.Rounded.Explore to Accent.Upload
    Sensor.TYPE_LIGHT -> Icons.Rounded.Lightbulb to Accent.Network
    Sensor.TYPE_PRESSURE, Sensor.TYPE_RELATIVE_HUMIDITY, Sensor.TYPE_AMBIENT_TEMPERATURE -> Icons.Rounded.Thermostat to Accent.Thermal
    Sensor.TYPE_PROXIMITY -> Icons.Rounded.PhoneAndroid to Accent.Sensors
    else -> Icons.Rounded.Sensors to Accent.Sensors
}

/** Names and units for each value a sensor reports. */
private fun valueLabels(type: Int): List<String> = when (type) {
    Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GRAVITY, Sensor.TYPE_LINEAR_ACCELERATION -> listOf("X m/s²", "Y m/s²", "Z m/s²")
    Sensor.TYPE_GYROSCOPE -> listOf("X rad/s", "Y rad/s", "Z rad/s")
    Sensor.TYPE_MAGNETIC_FIELD -> listOf("X µT", "Y µT", "Z µT")
    Sensor.TYPE_LIGHT -> listOf("lux")
    Sensor.TYPE_PRESSURE -> listOf("hPa")
    Sensor.TYPE_PROXIMITY -> listOf("cm")
    Sensor.TYPE_RELATIVE_HUMIDITY -> listOf("%")
    Sensor.TYPE_AMBIENT_TEMPERATURE -> listOf("°C")
    Sensor.TYPE_STEP_COUNTER -> listOf("steps since boot")
    Sensor.TYPE_HEART_RATE -> listOf("bpm")
    Sensor.TYPE_HINGE_ANGLE -> listOf("degrees")
    Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> listOf("x", "y", "z", "w")
    else -> emptyList()
}

@Composable
private fun SensorCard(sm: SensorManager, s: Sensor, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val (icon, tone) = sensorLook(s.type)
    Panel(modifier, tone = if (open) tone else null, padding = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tone, 38.dp, 20.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(sensorTypeName(s), style = Type.Body.copy(fontWeight = FontWeight.SemiBold), color = P.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${s.vendor} · ${s.name}",
                    style = Type.BodySmall,
                    color = P.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (s.isWakeUpSensor) Chip("wake-up")
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(top = 14.dp)) {
                LiveSensor(sm, s, tone)
                Spacer(Modifier.height(12.dp))
                TileGrid(
                    buildList {
                        add(TileData("Range", Fmt.number(s.maximumRange.toDouble(), 2)))
                        add(TileData("Resolution", Fmt.number(s.resolution.toDouble(), 4)))
                        add(TileData("Power", "${Fmt.number(s.power.toDouble(), 2)} mA"))
                        add(TileData("Fastest rate", if (s.minDelay > 0) "${1_000_000 / s.minDelay} Hz" else "On change"))
                        add(TileData("Version", s.version.toString()))
                        add(TileData("Dynamic", if (s.isDynamicSensor) "Yes" else "No"))
                    },
                )
            }
        }
    }
}

private const val SCOPE_POINTS = 90

@Composable
private fun LiveSensor(sm: SensorManager, s: Sensor, tone: Tone) {
    var values by remember(s) { mutableStateOf<FloatArray?>(null) }
    var hist by remember(s) { mutableStateOf<List<FloatArray>>(emptyList()) }
    var registered by remember(s) { mutableStateOf(true) }
    DisposableEffect(s) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val v = event.values.copyOf()
                values = v
                val h = if (hist.size >= SCOPE_POINTS) hist.drop(hist.size - SCOPE_POINTS + 1) else hist
                hist = h + v
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        // One-shot sensors (like significant motion) and body sensors without permission refuse a listener.
        registered = s.reportingMode != Sensor.REPORTING_MODE_ONE_SHOT &&
            sm.registerListener(listener, s, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    val v = values
    val labels = valueLabels(s.type)
    when {
        !registered -> Callout("This sensor only reports single events or needs a special permission, so there's no live reading.")
        v == null -> Callout("Waiting for a reading… some sensors only report when something changes.")
        else -> {
            val axes = (if (labels.isNotEmpty()) labels.size else 3).coerceAtMost(v.size).coerceAtMost(4)
            val colors = listOf(Accent.Cpu.end, Accent.Upload.end, Accent.Battery.end, Accent.Network.end)
            if (hist.size > 1) {
                Scope(hist, axes, colors, Modifier.fillMaxWidth().height(110.dp))
                Spacer(Modifier.height(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0 until axes).forEach { i ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(TileShape)
                            .background(P.surfaceHigh)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (axes > 1) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(colors[i]),
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(labels.getOrNull(i) ?: "value $i", style = Type.Label, color = P.textMuted, maxLines = 1)
                        }
                        Text(Fmt.number(v[i].toDouble(), if (kotlin.math.abs(v[i]) >= 100) 1 else 3), style = Type.ValueSmall, color = P.text, maxLines = 1)
                    }
                }
            }
            if (v.size > axes && labels.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("+${v.size - axes} more values: " + v.drop(axes).joinToString { Fmt.number(it.toDouble(), 3) }, style = Type.BodySmall, color = P.textMuted)
            }
        }
    }
}

/** Mini oscilloscope: one line per axis, auto-scaled. */
@Composable
private fun Scope(hist: List<FloatArray>, axes: Int, colors: List<androidx.compose.ui.graphics.Color>, modifier: Modifier) {
    val p = P
    Canvas(
        modifier
            .clip(TileShape)
            .background(p.surfaceHigh),
    ) {
        var lo = Float.MAX_VALUE
        var hi = -Float.MAX_VALUE
        hist.forEach { a -> for (i in 0 until minOf(axes, a.size)) { lo = minOf(lo, a[i]); hi = maxOf(hi, a[i]) } }
        if (hi - lo < 1e-3f) { hi += 0.5f; lo -= 0.5f }
        val pad = (hi - lo) * 0.12f
        lo -= pad
        hi += pad
        val w = size.width
        val h = size.height
        // Mid grid line.
        drawLine(p.hairline, Offset(0f, h / 2), Offset(w, h / 2), strokeWidth = 1.dp.toPx())
        if (lo < 0 && hi > 0) {
            val zy = h - (0 - lo) / (hi - lo) * h
            drawLine(p.track, Offset(0f, zy), Offset(w, zy), strokeWidth = 1.dp.toPx())
        }
        val step = w / (SCOPE_POINTS - 1)
        val offset = (SCOPE_POINTS - hist.size).coerceAtLeast(0)
        for (axis in 0 until axes) {
            val path = Path()
            var started = false
            hist.forEachIndexed { i, a ->
                if (axis >= a.size) return@forEachIndexed
                val x = (offset + i) * step
                val y = h - (a[axis] - lo) / (hi - lo) * h
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
            }
            drawPath(path, colors[axis % colors.size], style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

