package dev.phonetaskmanager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.phonetaskmanager.core.History
import kotlin.math.abs
import kotlin.math.roundToInt

/** The sampling clock: a new [key] arrives with every sample, [intervalMs] apart. Charts scroll in step with it. */
@Immutable
data class Tick(val key: Long, val intervalMs: Long)

val LocalTick = compositionLocalOf { Tick(0L, 1000L) }

/**
 * The current frame's time on the same clock as [Tick.key] (SystemClock.elapsedRealtime), updated every frame.
 * Charts read it only while drawing, so scrolling them redraws the canvas without recomposing any screen.
 */
val LocalFrameTime = staticCompositionLocalOf<State<Long>> { mutableLongStateOf(0L) }

/**
 * A live, smoothly scrolling area chart. The newest sample slides in from the right over one sample
 * interval, driven by the frame clock, the curve is a Catmull-Rom spline, the scale eases when it changes, and a finger on the
 * chart shows the value at that moment.
 */
@Composable
fun LiveChart(
    values: List<Float>,
    max: Float,
    tone: Tone,
    modifier: Modifier = Modifier,
    min: Float = 0f,
    second: List<Float>? = null,
    secondTone: Tone? = null,
    grid: Boolean = false,
    strokeWidth: Dp = 2.dp,
    fillAlpha: Float = 0.32f,
    zeroLine: Float? = null,
    scrubLabel: ((Float) -> String)? = null,
) {
    val p = P
    val tick = LocalTick.current
    val top by animateFloatAsState(
        targetValue = if (max > min) max else min + 1f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "chartMax",
    )
    val frame = LocalFrameTime.current
    var scrubX by remember { mutableStateOf<Float?>(null) }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")

    val gesture = if (scrubLabel != null) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                scrubX = down.position.x
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    if (!change.pressed) break
                    scrubX = change.position.x
                }
                scrubX = null
            }
        }
    } else {
        Modifier
    }

    Canvas(modifier.clipToBounds().then(gesture)) {
        val w = size.width
        val h = size.height
        val padTop = 6.dp.toPx()
        val usable = h - padTop - 1.dp.toPx()
        val step = w / (History.CAPACITY - 1).coerceAtLeast(1)
        // Scroll by the time since the newest sample arrived, read from the frame clock, so the chart glides
        // continuously at the sampling rate instead of restarting an animation (and hitching) on every sample.
        val progress = if (tick.intervalMs > 0 && tick.key > 0) {
            ((frame.value - tick.key).toFloat() / tick.intervalMs).coerceIn(0f, 1f)
        } else {
            1f
        }
        val dx = (1f - progress) * step

        fun yOf(v: Float): Float = padTop + usable - ((v - min) / (top - min)).coerceIn(0f, 1f) * usable
        fun points(data: List<Float>): List<Offset> {
            val offset = History.CAPACITY - data.size
            return data.mapIndexed { i, v -> Offset((offset + i) * step + dx, yOf(v)) }
        }

        if (grid) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
            for (i in 1..3) {
                val y = padTop + usable * i / 4f
                drawLine(p.track, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx(), pathEffect = dash)
            }
        }
        zeroLine?.let { z ->
            val y = yOf(z)
            drawLine(p.textMuted.copy(alpha = 0.5f), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }

        fun series(data: List<Float>, t: Tone, fill: Boolean, glow: Boolean) {
            if (data.isEmpty()) return
            val pts = points(data)
            val line = spline(pts, 0f, h)
            if (fill && pts.size > 1) {
                val area = Path().apply {
                    addPath(line)
                    lineTo(pts.last().x, h)
                    lineTo(pts.first().x, h)
                    close()
                }
                drawPath(
                    area,
                    Brush.verticalGradient(
                        listOf(t.start.copy(alpha = fillAlpha), t.start.copy(alpha = fillAlpha * 0.25f), Color.Transparent),
                        startY = padTop,
                        endY = h,
                    ),
                )
            }
            drawPath(
                line,
                Brush.horizontalGradient(listOf(t.start, t.end)),
                style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            if (glow) {
                val last = pts.last()
                drawCircle(t.end.copy(alpha = 0.22f), radius = 7.dp.toPx(), center = last)
                drawCircle(t.end, radius = 3.dp.toPx(), center = last)
            }
        }
        series(values, tone, fill = true, glow = scrubX == null)
        if (second != null && secondTone != null) series(second, secondTone, fill = false, glow = scrubX == null)

        val sx = scrubX
        if (sx != null && scrubLabel != null && values.isNotEmpty()) {
            val pts = points(values)
            val idx = pts.indices.minByOrNull { abs(pts[it].x - sx) } ?: return@Canvas
            val pt = pts[idx]
            drawLine(p.text.copy(alpha = 0.35f), Offset(pt.x, 0f), Offset(pt.x, h), strokeWidth = 1.dp.toPx())
            drawCircle(tone.end.copy(alpha = 0.3f), radius = 9.dp.toPx(), center = pt)
            drawCircle(tone.end, radius = 4.dp.toPx(), center = pt)
            val secondsAgo = ((values.size - 1 - idx) * tick.intervalMs / 1000f).roundToInt()
            val text = scrubLabel(values[idx]) + if (secondsAgo > 0) "  ·  ${secondsAgo}s ago" else "  ·  now"
            val layout = measurer.measure(text, labelStyle)
            val padX = 8.dp.toPx()
            val padY = 5.dp.toPx()
            val bw = layout.size.width + padX * 2
            val bh = layout.size.height + padY * 2
            val bx = (pt.x - bw / 2).coerceIn(0f, (w - bw).coerceAtLeast(0f))
            drawRoundRect(
                p.surfaceHighest,
                topLeft = Offset(bx, 0f),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bh / 2, bh / 2),
            )
            drawText(layout, topLeft = Offset(bx + padX, padY))
        }
    }
}

/** Catmull-Rom spline through [pts], with control points kept inside [minY]..[maxY] so it never overshoots. */
internal fun spline(pts: List<Offset>, minY: Float, maxY: Float): Path {
    val path = Path()
    if (pts.isEmpty()) return path
    path.moveTo(pts[0].x, pts[0].y)
    if (pts.size == 1) return path
    for (i in 0 until pts.size - 1) {
        val p0 = pts[(i - 1).coerceAtLeast(0)]
        val p1 = pts[i]
        val p2 = pts[i + 1]
        val p3 = pts[(i + 2).coerceAtMost(pts.size - 1)]
        val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, (p1.y + (p2.y - p0.y) / 6f).coerceIn(minY, maxY))
        val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, (p2.y - (p3.y - p1.y) / 6f).coerceIn(minY, maxY))
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    return path
}

/** A small chart with no grid, for cards. */
@Composable
fun Sparkline(values: List<Float>, max: Float, tone: Tone, modifier: Modifier = Modifier, second: List<Float>? = null, secondTone: Tone? = null) {
    LiveChart(
        values = values,
        max = max,
        tone = tone,
        modifier = modifier,
        second = second,
        secondTone = secondTone,
        strokeWidth = 1.75.dp,
        fillAlpha = 0.26f,
    )
}

/**
 * A 270° ring gauge with a gradient stroke, a soft glow behind it and anything you like in the middle.
 * [fraction] eases with a spring.
 */
@Composable
fun RingGauge(
    fraction: Float,
    tone: Tone,
    modifier: Modifier = Modifier,
    size: Dp = 140.dp,
    stroke: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = P
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val inset = sw / 2 + 4.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val tl = Offset(inset, inset)
            drawCircle(
                Brush.radialGradient(listOf(tone.start.copy(alpha = if (p.dark) 0.22f * (0.4f + f) else 0.10f), Color.Transparent)),
                radius = this.size.minDimension / 2,
            )
            drawArc(p.track, 135f, 270f, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            if (f > 0.001f) {
                drawArc(
                    Brush.linearGradient(listOf(tone.start, tone.end), start = Offset(0f, this.size.height), end = Offset(this.size.width, 0f)),
                    135f,
                    270f * f,
                    false,
                    tl,
                    arcSize,
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

/** Donut chart of parts; it sweeps in when first shown. */
@Composable
fun Donut(parts: List<Pair<Float, Color>>, total: Float, modifier: Modifier = Modifier, size: Dp = 180.dp, stroke: Dp = 18.dp, content: @Composable BoxScope.() -> Unit) {
    val p = P
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessVeryLow)) }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val inset = sw / 2
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            val tl = Offset(inset, inset)
            drawArc(p.track, 0f, 360f, false, tl, arcSize, style = Stroke(sw))
            if (total <= 0f) return@Canvas
            val gap = 3f
            var start = -90f
            parts.forEach { (v, c) ->
                val sweep = 360f * (v / total).coerceIn(0f, 1f) * grow.value
                if (sweep > gap) {
                    drawArc(c, start + gap / 2, sweep - gap, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Butt))
                }
                start += sweep
            }
        }
        content()
    }
}

/** Half-circle gauge for speeds. */
@Composable
fun SemiGauge(fraction: Float, tone: Tone, modifier: Modifier = Modifier, stroke: Dp = 10.dp) {
    val p = P
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessVeryLow), label = "semi")
    Canvas(modifier) {
        val sw = stroke.toPx()
        val d = minOf(size.width, size.height * 2) - sw
        val tl = Offset((size.width - d) / 2, sw / 2)
        drawArc(p.track, 180f, 180f, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
        if (f > 0.001f) {
            drawArc(
                Brush.horizontalGradient(listOf(tone.start, tone.end)),
                180f,
                180f * f,
                false,
                tl,
                Size(d, d),
                style = Stroke(sw, cap = StrokeCap.Round),
            )
        }
    }
}

/** Rounded progress bar with a gradient fill that eases to its value. */
@Composable
fun Meter(fraction: Float, tone: Tone, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val p = P
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(stiffness = Spring.StiffnessLow), label = "meter")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(p.track, cornerRadius = r)
        if (f > 0f) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(tone.start, tone.end), endX = size.width * f.coerceAtLeast(0.05f)),
                size = Size((size.width * f).coerceAtLeast(size.height), size.height),
                cornerRadius = r,
            )
        }
    }
}

/** One bar split into coloured parts with small gaps, like a storage bar. */
@Composable
fun StackedBar(parts: List<Pair<Float, Color>>, total: Float, modifier: Modifier = Modifier, height: Dp = 14.dp) {
    val p = P
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessVeryLow)) }
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(p.track, cornerRadius = r)
        if (total <= 0f) return@Canvas
        val gap = 2.dp.toPx()
        var x = 0f
        parts.forEachIndexed { i, (v, c) ->
            val wPart = size.width * (v / total).coerceIn(0f, 1f) * grow.value
            if (wPart > 0.5f) {
                drawPart(c, x, wPart - if (i < parts.size - 1) gap else 0f, r, first = i == 0)
            }
            x += wPart
        }
    }
}

private fun DrawScope.drawPart(c: Color, x: Float, w: Float, r: CornerRadius, first: Boolean) {
    if (w <= 0f) return
    // Full rounding on the outer ends, small rounding where parts meet.
    val small = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    drawRoundRect(c, topLeft = Offset(x, 0f), size = Size(w, size.height), cornerRadius = if (first) r else small)
}
