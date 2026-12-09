package dev.phonetaskmanager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.phonetaskmanager.core.Trends
import kotlin.math.abs

/** One reading on a time chart. [mark] shades the time up to the next reading (used for "charging"). */
data class TimePoint(val t: Long, val v: Float, val mark: Boolean = false)

/** Pointer handling shared by the history charts: reports the finger's x while it's down, null after. */
private fun Modifier.scrub(onX: (Float?) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onX(down.position.x)
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: break
            if (!change.pressed) break
            onX(change.position.x)
        }
        onX(null)
    }
}

private fun DrawScope.bubble(
    text: String,
    x: Float,
    measurer: androidx.compose.ui.text.TextMeasurer,
    style: TextStyle,
    bg: Color,
) {
    val layout = measurer.measure(text, style)
    val padX = 8.dp.toPx()
    val padY = 5.dp.toPx()
    val bw = layout.size.width + padX * 2
    val bh = layout.size.height + padY * 2
    val bx = (x - bw / 2).coerceIn(0f, (size.width - bw).coerceAtLeast(0f))
    drawRoundRect(bg, topLeft = Offset(bx, 0f), size = Size(bw, bh), cornerRadius = CornerRadius(bh / 2, bh / 2))
    drawText(layout, topLeft = Offset(bx + padX, padY))
}

/**
 * A line chart over a fixed time window ([startMs]..[endMs]) with hour or day labels underneath.
 * Gaps longer than [Trends.GAP_MS] break the line; marked stretches get a soft band behind them.
 * Drag across it to read any reading.
 */
@Composable
fun TimeChart(
    points: List<TimePoint>,
    startMs: Long,
    endMs: Long,
    min: Float,
    max: Float,
    tone: Tone,
    xLabels: List<Pair<Long, String>>,
    scrubLabel: (TimePoint) -> String,
    modifier: Modifier = Modifier,
    markColor: Color = Accent.Good,
    gapMs: Long = Trends.GAP_MS,
    compact: Boolean = false,
) {
    val p = P
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessVeryLow)) }
    var scrubX by remember { mutableStateOf<Float?>(null) }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val axisStyle = TextStyle(color = p.textMuted, fontSize = 10.sp, fontFeatureSettings = "tnum")

    Canvas(if (compact) modifier else modifier.scrub { scrubX = it }) {
        val w = size.width
        val axisH = if (compact) 0f else 16.dp.toPx()
        val padTop = if (compact) 4.dp.toPx() else 30.dp.toPx()
        val chartBottom = size.height - axisH
        val usable = chartBottom - padTop
        val span = (endMs - startMs).coerceAtLeast(1L).toFloat()
        val range = if (max > min) max - min else 1f
        fun xOf(t: Long) = ((t - startMs) / span).coerceIn(0f, 1f) * w
        fun yOf(v: Float) = padTop + usable - ((v - min) / range).coerceIn(0f, 1f) * usable * grow.value

        // Grid and time labels.
        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))
        for (i in (if (compact) 3 else 0)..3) {
            val y = padTop + usable * i / 3f
            drawLine(p.track, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx(), pathEffect = if (i == 3) null else dash)
        }
        xLabels.forEach { (t, text) ->
            val x = xOf(t)
            val layout = measurer.measure(text, axisStyle)
            val lx = (x - layout.size.width / 2f).coerceIn(0f, w - layout.size.width)
            drawText(layout, topLeft = Offset(lx, chartBottom + 4.dp.toPx()))
        }

        // Bands behind marked stretches.
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            if (a.mark && b.t - a.t <= gapMs) {
                drawRect(markColor.copy(alpha = 0.10f), topLeft = Offset(xOf(a.t), padTop), size = Size(xOf(b.t) - xOf(a.t), usable))
            }
        }

        // Line and fill, one run at a time so gaps stay empty.
        Trends.runs(points, { it.t }, gapMs).forEach { run ->
            val pts = run.map { Offset(xOf(it.t), yOf(it.v)) }
            if (pts.size == 1) {
                drawCircle(tone.end, radius = 2.5.dp.toPx(), center = pts[0])
                return@forEach
            }
            val line = spline(pts, padTop, chartBottom)
            val area = Path().apply {
                addPath(line)
                lineTo(pts.last().x, chartBottom)
                lineTo(pts.first().x, chartBottom)
                close()
            }
            drawPath(
                area,
                Brush.verticalGradient(
                    listOf(tone.start.copy(alpha = 0.30f), tone.start.copy(alpha = 0.06f), Color.Transparent),
                    startY = padTop,
                    endY = chartBottom,
                ),
            )
            drawPath(
                line,
                Brush.horizontalGradient(listOf(tone.start, tone.end)),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        val last = points.lastOrNull()
        if (last != null && scrubX == null) {
            val c = Offset(xOf(last.t), yOf(last.v))
            drawCircle(tone.end.copy(alpha = 0.22f), radius = 7.dp.toPx(), center = c)
            drawCircle(tone.end, radius = 3.dp.toPx(), center = c)
        }

        val sx = scrubX
        if (sx != null && points.isNotEmpty()) {
            val near = points.minByOrNull { abs(xOf(it.t) - sx) } ?: return@Canvas
            val c = Offset(xOf(near.t), yOf(near.v))
            drawLine(p.text.copy(alpha = 0.35f), Offset(c.x, padTop), Offset(c.x, chartBottom), strokeWidth = 1.dp.toPx())
            drawCircle(tone.end.copy(alpha = 0.3f), radius = 9.dp.toPx(), center = c)
            drawCircle(tone.end, radius = 4.dp.toPx(), center = c)
            bubble(scrubLabel(near), c.x, measurer, labelStyle, p.surfaceHighest)
        }
    }
}

/** One bar of a stacked bar chart: [a] at the bottom, [b] on top. */
data class BarSlot(val startMs: Long, val a: Float, val b: Float) {
    val total: Float get() = a + b
}

/** Stacked bars with rounded tops (data per hour or per day), labels underneath, drag to read a bar. */
@Composable
fun BarChart(
    slots: List<BarSlot>,
    toneA: Tone,
    toneB: Tone,
    xLabels: Map<Int, String>,
    scrubLabel: (BarSlot) -> String,
    modifier: Modifier = Modifier,
) {
    val p = P
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessVeryLow)) }
    var scrubX by remember { mutableStateOf<Float?>(null) }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val axisStyle = TextStyle(color = p.textMuted, fontSize = 10.sp, fontFeatureSettings = "tnum")
    val peak = (slots.maxOfOrNull { it.total } ?: 0f).coerceAtLeast(1f)

    Canvas(modifier.scrub { scrubX = it }) {
        if (slots.isEmpty()) return@Canvas
        val w = size.width
        val axisH = 16.dp.toPx()
        val padTop = 30.dp.toPx()
        val chartBottom = size.height - axisH
        val usable = chartBottom - padTop
        val slotW = w / slots.size
        val gap = (slotW * 0.28f).coerceIn(1.5.dp.toPx(), 8.dp.toPx())
        val barW = (slotW - gap).coerceAtLeast(1f)
        val r = (barW / 2).coerceAtMost(4.dp.toPx())
        val sel = scrubX?.let { ((it / slotW).toInt()).coerceIn(0, slots.size - 1) }

        drawLine(p.track, Offset(0f, chartBottom), Offset(w, chartBottom), strokeWidth = 1.dp.toPx())
        slots.forEachIndexed { i, s ->
            val x = i * slotW + gap / 2
            val dim = sel != null && sel != i
            val hA = s.a / peak * usable * grow.value
            val hB = s.b / peak * usable * grow.value
            val alpha = if (dim) 0.35f else 1f
            if (s.total <= 0f) {
                drawRoundRect(p.track, Offset(x, chartBottom - 2.dp.toPx()), Size(barW, 2.dp.toPx()), CornerRadius(1f, 1f))
            } else {
                val top = chartBottom - hA - hB
                // Whole bar in tone A with rounded top, then tone B drawn over its upper part.
                drawRoundRect(
                    Brush.verticalGradient(listOf(toneA.end.copy(alpha = alpha), toneA.start.copy(alpha = alpha)), startY = top, endY = chartBottom),
                    Offset(x, top),
                    Size(barW, hA + hB),
                    CornerRadius(r, r),
                )
                if (hB > 0.5f) {
                    drawRoundRect(
                        Brush.verticalGradient(listOf(toneB.end.copy(alpha = alpha), toneB.start.copy(alpha = alpha)), startY = top, endY = top + hB),
                        Offset(x, top),
                        Size(barW, hB + if (hA > r) r else 0f),
                        CornerRadius(r, r),
                    )
                }
            }
            xLabels[i]?.let { text ->
                val layout = measurer.measure(text, axisStyle)
                val cx = x + barW / 2
                val lx = (cx - layout.size.width / 2f).coerceIn(0f, w - layout.size.width)
                drawText(layout, topLeft = Offset(lx, chartBottom + 4.dp.toPx()))
            }
        }
        if (sel != null) bubble(scrubLabel(slots[sel]), sel * slotW + slotW / 2, measurer, labelStyle, p.surfaceHighest)
    }
}
