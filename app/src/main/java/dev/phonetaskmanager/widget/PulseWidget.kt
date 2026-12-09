package dev.phonetaskmanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.RemoteViews
import dev.phonetaskmanager.MainActivity
import dev.phonetaskmanager.R
import dev.phonetaskmanager.bg.Background
import dev.phonetaskmanager.core.Fmt
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.min

data class WidgetData(
    val batteryPct: Int,
    val charging: Boolean,
    val tempC: Double?,
    val memFraction: Double,
    val memUsedBytes: Long,
    val storageFraction: Double,
    val storageFreeBytes: Long,
    val updatedMs: Long,
)

/**
 * Home screen widget: battery, memory and storage rings in the app's own look.
 * Android lets widgets refresh only now and then, so it reads the phone fresh whenever Android asks it to
 * redraw, every 15 minutes in the background, every few minutes while plugged in, as soon as a charger
 * goes in, every 15 seconds while the app is open, and right away when you tap the refresh mark.
 */
class PulseWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            val pending = goAsync()
            thread {
                try {
                    // Show the tap landed for a moment, then read the phone and draw the fresh numbers.
                    lastData?.let {
                        drawAll(context, it, refreshing = true)
                        Thread.sleep(350)
                    }
                    runCatching { Background.refreshWidget(context) }
                    runCatching { Background.ensureScheduled(context) }
                } finally {
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Android calls this when the widget is placed, every 30 minutes, and when the launcher asks for
        // a redraw. Always read the phone fresh: the numbers kept in memory may be hours old.
        refreshAsync(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        // Resized: redraw at the new size straight away, then with fresh numbers.
        lastData?.let { draw(context, manager, id, it) }
        refreshAsync(context)
    }

    override fun onEnabled(context: Context) {
        Background.ensureScheduled(context)
    }

    private fun refreshAsync(context: Context) {
        val pending = goAsync()
        thread {
            try {
                runCatching { Background.refreshWidget(context) }
                runCatching { Background.ensureScheduled(context) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "dev.phonetaskmanager.widget.REFRESH"

        @Volatile private var lastData: WidgetData? = null

        /** How old the numbers on the widget are, or null if it hasn't drawn since the app started. */
        fun ageMs(): Long? = lastData?.let { System.currentTimeMillis() - it.updatedMs }

        /** The battery level and charging state the widget shows now, to skip redraws that change nothing. */
        fun shownBattery(): Pair<Int, Boolean>? = lastData?.let { it.batteryPct to it.charging }

        fun hasWidgets(context: Context): Boolean =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, PulseWidget::class.java)).isNotEmpty()

        fun update(context: Context, data: WidgetData) {
            // Never let an older reading overwrite a newer one (two refreshes can finish out of order).
            val prev = lastData
            if (prev != null && data.updatedMs < prev.updatedMs) return
            lastData = data
            drawAll(context, data)
        }

        private fun drawAll(context: Context, data: WidgetData, refreshing: Boolean = false) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PulseWidget::class.java))
            ids.forEach { draw(context, manager, it, data, refreshing) }
        }

        /** Shows Android's "Add to home screen" prompt for the widget, where the launcher supports it. */
        fun requestPin(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            return runCatching { manager.requestPinAppWidget(ComponentName(context, PulseWidget::class.java), null, null) }
                .getOrDefault(false)
        }

        private fun draw(context: Context, manager: AppWidgetManager, id: Int, data: WidgetData, refreshing: Boolean = false) {
            val opts = manager.getAppWidgetOptions(id)
            val portrait = context.resources.configuration.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE
            var wDp = if (portrait) opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) else opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
            var hDp = if (portrait) opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) else opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            if (wDp <= 0) wDp = 250
            if (hDp <= 0) hDp = 110
            val density = context.resources.displayMetrics.density
            // Keep the picture small enough for Android's widget memory limit.
            val scale = min(density, 2.75f)
            val bmp = WidgetPainter.paint(wDp * scale, hDp * scale, scale, data, DateFormat.is24HourFormat(context), refreshing)

            val views = RemoteViews(context.packageName, R.layout.widget_pulse)
            views.setImageViewBitmap(R.id.widget_image, bmp)
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            // The top-right corner, where the time and the refresh mark are drawn, refreshes instead of opening the app.
            // A short widget has no header row, so there the whole widget opens the app (which refreshes it).
            if (WidgetPainter.isCompact(hDp * scale, scale)) {
                views.setViewVisibility(R.id.widget_refresh, android.view.View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_refresh, android.view.View.VISIBLE)
                val refresh = PendingIntent.getBroadcast(
                    context,
                    1,
                    Intent(context, PulseWidget::class.java).setAction(ACTION_REFRESH),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                views.setOnClickPendingIntent(R.id.widget_refresh, refresh)
            }
            runCatching { manager.updateAppWidget(id, views) }
        }
    }
}

/** Draws the widget as one picture, so it can use the same gradient rings as the app. */
object WidgetPainter {
    private val BG_TOP = Color.parseColor("#FF151922")
    private val BG_BOTTOM = Color.parseColor("#FF0B0D12")
    private val HAIRLINE = Color.parseColor("#1FFFFFFF")
    private val TRACK = Color.parseColor("#1FFFFFFF")
    private val TEXT = Color.parseColor("#FFF3F5F9")
    private val TEXT2 = Color.parseColor("#FFA6ADBB")
    private val MUTED = Color.parseColor("#FF6B7280")

    private val BATTERY = intArrayOf(Color.parseColor("#FF14B8A6"), Color.parseColor("#FF7CF5C8"))
    private val BATTERY_LOW = intArrayOf(Color.parseColor("#FFEF4444"), Color.parseColor("#FFFF8FA3"))
    private val MEMORY = intArrayOf(Color.parseColor("#FF8B5CF6"), Color.parseColor("#FFD08CFF"))
    private val STORAGE = intArrayOf(Color.parseColor("#FF10B981"), Color.parseColor("#FF5EEAD4"))

    private val ACCENT = Color.parseColor("#FF5EEAD4")

    /** A short widget has no header row (no time, no refresh mark). */
    fun isCompact(hPx: Float, dp: Float): Boolean = hPx < 96 * dp

    fun paint(wPx: Float, hPx: Float, dp: Float, d: WidgetData, is24h: Boolean, refreshing: Boolean = false): Bitmap {
        val w = wPx.toInt().coerceAtLeast(1)
        val h = hPx.toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val inset = 1.5f * dp
        val card = RectF(inset, inset, w - inset, h - inset)
        val radius = min(24f * dp, min(w, h) / 2.4f)

        // Card
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), BG_TOP, BG_BOTTOM, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(card, radius, radius, bg)
        // A soft teal glow in the corner, like the app's tab wash.
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                w * 0.1f, 0f, w * 0.7f,
                Color.argb(46, 20, 184, 166), Color.TRANSPARENT, Shader.TileMode.CLAMP,
            )
        }
        c.save()
        val clip = Path().apply { addRoundRect(card, radius, radius, Path.Direction.CW) }
        c.clipPath(clip)
        c.drawRect(card, glow)
        c.restore()
        c.drawRoundRect(card, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f * dp
            color = HAIRLINE
        })

        val pad = 14f * dp
        val compact = isCompact(h.toFloat(), dp)
        val headerH = if (compact) 0f else 22f * dp

        if (!compact) {
            val label = textPaint(11f * dp, MUTED, bold = true).apply { letterSpacing = 0.12f }
            c.drawText("PHONE", pad + 4 * dp, pad + 10 * dp, label)
            val time = DateFormat.format(if (is24h) "HH:mm" else "h:mm a", Date(d.updatedMs)).toString()
            val tp = textPaint(11f * dp, if (refreshing) ACCENT else MUTED)
            tp.textAlign = Paint.Align.RIGHT
            // Refresh mark in the top-right corner, with the time of the reading to its left.
            val iconR = 5.5f * dp
            val iconCx = w - pad - 2 * dp - iconR
            val iconCy = pad + 6 * dp
            drawRefresh(c, iconCx, iconCy, iconR, if (refreshing) ACCENT else TEXT2, dp)
            val wide = w >= 240 * dp
            val stamp = when {
                refreshing -> "Refreshing…"
                wide -> "Updated $time"
                else -> time
            }
            val temp = if (wide && !refreshing) d.tempC?.let { String.format(Locale.US, "%.0f°C  ·  ", it) } ?: "" else ""
            c.drawText(temp + stamp, iconCx - iconR - 6 * dp, pad + 10 * dp, tp)
        }

        val battTone = if (d.batteryPct in 0..15 && !d.charging) BATTERY_LOW else BATTERY
        val rings = listOf(
            Ring("Battery", d.batteryPct.coerceAtLeast(0) / 100f, if (d.batteryPct >= 0) "${d.batteryPct}" else "—",
                if (d.charging) "Charging" else "Battery", battTone, d.charging),
            Ring("Memory", d.memFraction.toFloat(), pctText(d.memFraction), "Memory", MEMORY, false),
            Ring("Storage", d.storageFraction.toFloat(), pctText(d.storageFraction),
                if (compact) "Storage" else "${Fmt.bytes(d.storageFreeBytes, 0)} free", STORAGE, false),
        )

        val top = pad + headerH
        val bottom = h - pad
        val areaH = bottom - top
        val colW = (w - pad * 2) / rings.size
        val labelH = if (compact) 0f else 30f * dp
        val ringSize = min(colW * 0.78f, areaH - labelH).coerceAtLeast(20f * dp)
        val stroke = (ringSize * 0.085f).coerceIn(3f * dp, 9f * dp)

        rings.forEachIndexed { i, r ->
            val cx = pad + colW * i + colW / 2
            val cy = top + (areaH - labelH) / 2
            drawRing(c, cx, cy, ringSize, stroke, r, dp)
            val valueSize = ringSize * 0.27f
            val vp = textPaint(valueSize, TEXT, light = true).apply { textAlign = Paint.Align.CENTER }
            val up = textPaint(valueSize * 0.45f, TEXT2).apply { textAlign = Paint.Align.CENTER }
            val vw = vp.measureText(r.value)
            val uw = up.measureText("%")
            val base = cy + valueSize * 0.36f
            c.drawText(r.value, cx - uw / 2, base, vp)
            if (r.value != "—") c.drawText("%", cx + vw / 2 - uw / 2 + 1.5f * dp, base, up)
            if (r.bolt) drawBolt(c, cx, cy - ringSize * 0.27f, ringSize * 0.11f, r.tone[1])
            if (!compact) {
                val lp = textPaint(12.5f * dp, TEXT, bold = true).apply { textAlign = Paint.Align.CENTER }
                val sp = textPaint(11f * dp, TEXT2).apply { textAlign = Paint.Align.CENTER }
                val ly = cy + ringSize / 2 + 15f * dp
                c.drawText(r.title, cx, ly, lp)
                c.drawText(r.sub, cx, ly + 14f * dp, sp)
            }
        }
        return bmp
    }

    private data class Ring(val title: String, val fraction: Float, val value: String, val sub: String, val tone: IntArray, val bolt: Boolean)

    private fun pctText(f: Double): String = String.format(Locale.US, "%.0f", (f * 100).coerceIn(0.0, 100.0))

    private fun textPaint(size: Float, color: Int, bold: Boolean = false, light: Boolean = false) =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = size
            this.color = color
            typeface = when {
                bold -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                light -> Typeface.create("sans-serif-light", Typeface.NORMAL)
                else -> Typeface.create("sans-serif", Typeface.NORMAL)
            }
            fontFeatureSettings = "tnum"
        }

    /** A 270° ring open at the bottom, like the app's gauges. */
    private fun drawRing(c: Canvas, cx: Float, cy: Float, size: Float, stroke: Float, r: Ring, dp: Float) {
        val half = size / 2 - stroke / 2
        val oval = RectF(cx - half, cy - half, cx + half, cy + half)
        val start = 135f
        val sweepAll = 270f
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = TRACK
        }
        c.drawArc(oval, start, sweepAll, false, track)
        val f = r.fraction.coerceIn(0f, 1f)
        if (f <= 0.005f) return
        val sweep = sweepAll * f
        val shader = SweepGradient(cx, cy, intArrayOf(r.tone[0], r.tone[1], r.tone[0]), floatArrayOf(0f, 0.75f, 1f)).apply {
            val m = android.graphics.Matrix()
            m.setRotate(start - 4f, cx, cy)
            setLocalMatrix(m)
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke * 1.9f
            strokeCap = Paint.Cap.ROUND
            this.shader = shader
            alpha = 70
            maskFilter = BlurMaskFilter(stroke * 1.2f, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawArc(oval, start, sweep, false, glow)
        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            this.shader = shader
        }
        c.drawArc(oval, start, sweep, false, arc)
    }

    /** A circular arrow: the refresh mark. */
    private fun drawRefresh(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, dp: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * dp
            strokeCap = Paint.Cap.ROUND
            this.color = color
        }
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(oval, -60f, 290f, false, p)
        // Arrowhead at the arc's start (top right), pointing clockwise.
        val a = Math.toRadians(-60.0)
        val ex = cx + r * kotlin.math.cos(a).toFloat()
        val ey = cy + r * kotlin.math.sin(a).toFloat()
        val head = Path().apply {
            moveTo(ex + 2.6f * dp, ey - 0.4f * dp)
            lineTo(ex - 0.2f * dp, ey - 2.4f * dp)
            lineTo(ex - 0.6f * dp, ey + 1.6f * dp)
            close()
        }
        c.drawPath(head, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL })
    }

    private fun drawBolt(c: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        val p = Path().apply {
            moveTo(cx + 0.15f * s, cy - 1.0f * s)
            lineTo(cx - 0.55f * s, cy + 0.15f * s)
            lineTo(cx - 0.02f * s, cy + 0.15f * s)
            lineTo(cx - 0.15f * s, cy + 1.0f * s)
            lineTo(cx + 0.55f * s, cy - 0.15f * s)
            lineTo(cx + 0.02f * s, cy - 0.15f * s)
            close()
        }
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }
}
