package dev.phonetaskmanager.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.core.Fmt

private fun sensorTypeName(s: Sensor): String = when (s.type) {
    Sensor.TYPE_ACCELEROMETER -> "Accelerometer"
    Sensor.TYPE_MAGNETIC_FIELD -> "Magnetometer (compass)"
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
    else -> s.stringType.substringAfterLast('.').replace('_', ' ')
}

/** Names and units for each value a sensor reports. */
private fun valueLabels(type: Int): List<String> = when (type) {
    Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GRAVITY, Sensor.TYPE_LINEAR_ACCELERATION ->
        listOf("X m/s²", "Y m/s²", "Z m/s²")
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
    Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR ->
        listOf("x", "y", "z", "w")
    else -> emptyList()
}

@Composable
fun SensorsTab() {
    val context = LocalContext.current
    val sm = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensors = remember { sm.getSensorList(Sensor.TYPE_ALL).sortedBy { sensorTypeName(it) } }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(
                "${sensors.size} sensors. Tap one to see its live readings.",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(16.dp),
            )
        }
        itemsIndexed(sensors) { index, s ->
            val id = "$index:${s.type}:${s.name}"
            val open = expanded == id
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { expanded = if (open) null else id }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(sensorTypeName(s), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    "${s.name} · ${s.vendor}" + if (s.isWakeUpSensor) " · wake-up" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AnimatedVisibility(open) {
                    Column(Modifier.padding(top = 8.dp)) {
                        LiveSensor(sm, s)
                        InfoRow("Range", "${Fmt.number(s.maximumRange.toDouble(), 2)}")
                        InfoRow("Resolution", Fmt.number(s.resolution.toDouble(), 4))
                        InfoRow("Power", "${Fmt.number(s.power.toDouble(), 2)} mA")
                        InfoRow("Fastest rate", if (s.minDelay > 0) "${1_000_000 / s.minDelay} Hz" else "On change")
                        InfoRow("Version", s.version.toString())
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            InfoRow("Dynamic", if (s.isDynamicSensor) "Yes" else "No")
                        }
                    }
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun LiveSensor(sm: SensorManager, s: Sensor) {
    var values by remember(s) { mutableStateOf<FloatArray?>(null) }
    var registered by remember(s) { mutableStateOf(true) }
    DisposableEffect(s) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                values = event.values.copyOf()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        // One-shot sensors (like significant motion) and body sensors without permission refuse a listener.
        registered = s.reportingMode != Sensor.REPORTING_MODE_ONE_SHOT &&
            sm.registerListener(listener, s, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    val v = values
    when {
        !registered -> Text(
            "This sensor only reports single events or needs a special permission, so there's no live reading.",
            style = MaterialTheme.typography.bodySmall,
        )
        v == null -> Text("Waiting for a reading… (some sensors only report when something changes)", style = MaterialTheme.typography.bodySmall)
        else -> {
            val labels = valueLabels(s.type)
            val shown = if (labels.isNotEmpty()) v.take(labels.size.coerceAtMost(v.size)) else v.take(6)
            shown.forEachIndexed { i, x ->
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        labels.getOrNull(i) ?: "value[$i]",
                        modifier = Modifier.weight(0.5f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(Fmt.number(x.toDouble(), 3), fontFamily = FontFamily.Monospace, modifier = Modifier.weight(0.5f))
                }
            }
        }
    }
}
