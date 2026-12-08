package dev.phonetaskmanager.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.phonetaskmanager.core.History
import dev.phonetaskmanager.data.AppsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Task Manager style area graph: newest value on the right, [History.CAPACITY] samples across.
 * [max] is the top of the scale; values above it are clipped.
 */
@Composable
fun AreaChart(
    values: List<Float>,
    max: Float,
    color: Color,
    modifier: Modifier = Modifier,
    second: List<Float>? = null,
    secondColor: Color = color,
    gridLines: Boolean = true,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (gridLines) {
            for (i in 1 until 4) {
                val y = h * i / 4f
                drawLine(gridColor.copy(alpha = 0.5f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            for (i in 1 until 6) {
                val x = w * i / 6f
                drawLine(gridColor.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            }
        }
        val top = if (max > 0f) max else 1f
        fun series(data: List<Float>, c: Color, fill: Boolean) {
            if (data.isEmpty()) return
            val step = w / (History.CAPACITY - 1).coerceAtLeast(1)
            val offset = History.CAPACITY - data.size
            val line = Path()
            data.forEachIndexed { i, v ->
                val x = (offset + i) * step
                val y = h - (v / top).coerceIn(0f, 1f) * h
                if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            if (fill) {
                val area = Path().apply {
                    addPath(line)
                    lineTo((offset + data.size - 1) * step, h)
                    lineTo(offset * step, h)
                    close()
                }
                drawPath(area, c.copy(alpha = 0.22f))
            }
            drawPath(line, c, style = Stroke(width = 2.dp.toPx()))
        }
        series(values, color, fill = true)
        if (second != null) series(second, secondColor, fill = false)
        drawRect(color.copy(alpha = 0.6f), style = Stroke(width = 1.dp.toPx()))
    }
}

/** Horizontal bar split into coloured parts that add up to [total]. */
@Composable
fun SegmentBar(parts: List<Pair<Float, Color>>, total: Float, modifier: Modifier = Modifier, height: Dp = 14.dp) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(4.dp)),
    ) {
        drawRect(track)
        if (total <= 0f) return@Canvas
        var x = 0f
        for ((value, c) in parts) {
            val wPart = size.width * (value / total).coerceIn(0f, 1f)
            drawRect(c, topLeft = Offset(x, 0f), size = androidx.compose.ui.geometry.Size(wPart, size.height))
            x += wPart
        }
    }
}

@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(14.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

/** One "label ..... value" line. */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(0.55f)
                .padding(start = 8.dp),
        )
    }
}

/** Task Manager's grid of big numbers under a graph ("Utilization 23%  Speed 1.8 GHz"). */
@Composable
fun StatGrid(stats: List<Pair<String, String>>, columns: Int = 2) {
    Column {
        stats.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (label, value) ->
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Grey note explaining a limit Android puts on apps. */
@Composable
fun NoteText(text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
        Icon(
            Icons.Filled.Info,
            contentDescription = null,
            modifier = Modifier
                .size(16.dp)
                .padding(top = 2.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Shown wherever a feature needs Usage Access and it is off. */
@Composable
fun UsageAccessBanner(what: String) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Usage Access is off", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "$what needs Usage Access. Android asks you to turn it on yourself: find Phone Task Manager in the list and switch it on, then come back.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { openUsageAccessSettings(context) }) { Text("Open Usage Access settings") }
        }
    }
}

@Composable
fun AppIcon(repo: AppsRepository, pkg: String, size: Dp = 40.dp) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bitmap by produceState(initialValue = repo.cachedIcon(pkg), pkg) {
        value = repo.cachedIcon(pkg) ?: withContext(Dispatchers.IO) { repo.icon(pkg, px) }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(size))
    } else {
        Box(
            Modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}

// ---------------------------------------------------------------- Intents

fun safeStart(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    } catch (_: SecurityException) {
    }
}

fun openUsageAccessSettings(context: Context) {
    val direct = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))
    try {
        context.startActivity(direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        safeStart(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }
}

fun openAppInfo(context: Context, pkg: String) =
    safeStart(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))

fun launchApp(context: Context, pkg: String) {
    context.packageManager.getLaunchIntentForPackage(pkg)?.let { safeStart(context, it) }
}

fun uninstallApp(context: Context, pkg: String) =
    safeStart(context, Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))
