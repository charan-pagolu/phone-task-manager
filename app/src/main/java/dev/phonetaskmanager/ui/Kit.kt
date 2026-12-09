package dev.phonetaskmanager.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.phonetaskmanager.data.AppsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val CardShape = RoundedCornerShape(24.dp)
val TileShape = RoundedCornerShape(18.dp)

// ---------------------------------------------------------------- Interaction

/** Tap with a springy press-down instead of a ripple, plus an optional haptic tick. */
fun Modifier.tap(haptic: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.965f else 1f, spring(dampingRatio = 0.55f, stiffness = 700f), label = "press")
    val h = LocalHapticFeedback.current
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (onLongClick != null) {
                Modifier.combinedClick(src, onLongClick = {
                    h.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }) {
                    if (haptic) h.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            } else {
                Modifier.clickable(interactionSource = src, indication = null) {
                    if (haptic) h.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            },
        )
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClick(src: MutableInteractionSource, onLongClick: () -> Unit, onClick: () -> Unit): Modifier =
    combinedClickable(interactionSource = src, indication = null, onLongClick = onLongClick, onClick = onClick)

/** Fades and lifts content in the first time it appears, [index] staggers a group. */
fun Modifier.enter(index: Int = 0): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index * 45L).coerceAtMost(400L))
        a.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow))
    }
    val px = with(LocalDensity.current) { 18.dp.toPx() }
    graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * px
    }
}

/** Moving highlight for loading placeholders. */
fun Modifier.shimmer(): Modifier = composed {
    val p = P
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "shimmerX")
    drawBehind {
        val w = size.width
        drawRect(
            Brush.linearGradient(
                listOf(p.surfaceHigh, p.surfaceHighest, p.surfaceHigh),
                start = Offset(w * x - w, 0f),
                end = Offset(w * x, size.height),
            ),
        )
    }
}

// ---------------------------------------------------------------- Surfaces

/** The main card: layered surface, hairline edge and, with a [tone], a faint coloured glow in one corner. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    tone: Tone? = null,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = P
    val clickMod = if (onClick != null) Modifier.tap(onClick = onClick) else Modifier
    Column(
        modifier
            .then(clickMod)
            .fillMaxWidth()
            .clip(CardShape)
            .background(p.surface)
            .drawBehind {
                if (tone != null) {
                    drawRect(
                        Brush.radialGradient(
                            listOf(tone.start.copy(alpha = if (p.dark) 0.16f else 0.08f), Color.Transparent),
                            center = Offset(0f, 0f),
                            radius = size.maxDimension * 0.8f,
                        ),
                    )
                }
            }
            .border(1.dp, p.hairline, CardShape)
            .padding(padding),
        content = content,
    )
}

/** Small uppercase label above a group, like an overline. */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = P.textMuted) {
    Text(text.uppercase(), style = Type.Label, color = color, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Section heading between cards. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Type.Heading, color = P.text, modifier = Modifier.weight(1f))
        trailing?.invoke(this)
    }
}

/** Big screen title with a subtitle and optional actions on the right. */
@Composable
fun ScreenHeader(title: String, subtitle: String?, modifier: Modifier = Modifier, actions: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.Title, color = P.text)
            if (subtitle != null) {
                Text(subtitle, style = Type.BodySmall, color = P.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (actions != null) Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** Rounded square with a tinted background and an icon in the tone's colour. */
@Composable
fun IconBadge(icon: ImageVector, tone: Tone, size: Dp = 36.dp, iconSize: Dp = 20.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(tone.soft(if (P.dark) 0.18f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (P.dark) tone.end else tone.start, modifier = Modifier.size(iconSize))
    }
}

/** Round icon button on a subtle surface. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = P.text) {
    Box(
        modifier
            .size(42.dp)
            .tap(onClick = onClick)
            .clip(CircleShape)
            .background(P.surfaceHigh)
            .border(1.dp, P.hairline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Value with a smaller unit after it: "2.41" "GHz". */
@Composable
fun ValueText(value: String, unit: String?, style: TextStyle = Type.Value, color: Color = P.text, unitColor: Color = P.textSecondary) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = style, color = color, maxLines = 1)
        if (!unit.isNullOrEmpty()) {
            Spacer(Modifier.width(3.dp))
            Text(unit, style = Type.Unit, color = unitColor, maxLines = 1, modifier = Modifier.padding(bottom = (style.fontSize.value * 0.12f).dp))
        }
    }
}

/** A number that glides to new values. [format] turns the animated value into "value" and "unit". */
@Composable
fun AnimatedValue(
    target: Double?,
    format: (Double) -> Pair<String, String?>,
    style: TextStyle = Type.Value,
    color: Color = P.text,
    placeholder: String = "—",
) {
    if (target == null || target.isNaN()) {
        Text(placeholder, style = style, color = color)
        return
    }
    val v by animateFloatAsState(target.toFloat(), spring(stiffness = Spring.StiffnessLow), label = "value")
    val (a, b) = format(v.toDouble())
    ValueText(a, b, style, color)
}

/** One stat in a tile: label on top, value below. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, unit: String? = null, tone: Tone? = null, sub: String? = null) {
    val p = P
    Column(
        modifier
            .clip(TileShape)
            .background(p.surfaceHigh)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (tone != null) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(tone.brush),
                )
                Spacer(Modifier.width(6.dp))
            }
            Overline(label)
        }
        Spacer(Modifier.height(6.dp))
        ValueText(value, unit, Type.ValueSmall)
        if (sub != null) {
            Text(sub, style = Type.BodySmall, color = p.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Two-column grid of stat tiles. */
@Composable
fun TileGrid(tiles: List<TileData>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t -> StatTile(t.label, t.value, Modifier.weight(1f), t.unit, t.tone, t.sub) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

data class TileData(val label: String, val value: String, val unit: String? = null, val tone: Tone? = null, val sub: String? = null)

/** Split "12.4 GB" into ("12.4", "GB") so the unit can be drawn smaller. */
fun splitUnit(s: String): Pair<String, String?> {
    val i = s.lastIndexOf(' ')
    if (i <= 0) return s to null
    val head = s.substring(0, i)
    val tail = s.substring(i + 1)
    return if (head.any { it.isDigit() } && tail.none { it.isDigit() }) head to tail else s to null
}

/** "Label ……… value" rows in one rounded group, iOS-settings style. Long-press a row to copy it. */
@Composable
fun InfoGroup(rows: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    val p = P
    val context = LocalContext.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(p.surface)
            .border(1.dp, p.hairline, CardShape),
    ) {
        rows.forEachIndexed { i, (k, v) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .tap(haptic = false, onLongClick = { copy(context, k, v) }) { }
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(k, style = Type.BodySmall.copy(fontSize = 14.sp), color = p.textSecondary, modifier = Modifier.weight(0.46f))
                Spacer(Modifier.width(12.dp))
                Text(
                    v,
                    style = Type.BodySmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                    color = p.text,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.54f),
                )
            }
            if (i < rows.size - 1) {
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


fun copy(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, value))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

/** A quiet explanatory note. */
@Composable
fun Callout(text: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Rounded.Info) {
    val p = P
    Row(
        modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(p.surfaceHigh.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(16.dp).offset(y = 1.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = Type.BodySmall, color = p.textSecondary)
    }
}

/** Segmented control with a sliding pill. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, tone: Tone = Accent.Cpu) {
    val p = P
    val h = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(p.surfaceHigh)
            .border(1.dp, p.hairline, CircleShape)
            .padding(4.dp),
    ) {
        val segW = maxWidth / options.size.coerceAtLeast(1)
        val x by animateDpAsState(segW * selected, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow), label = "seg")
        Box(
            Modifier
                .offset(x = x)
                .width(segW)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(if (p.dark) p.surfaceHighest else p.surface)
                .border(1.dp, tone.start.copy(alpha = 0.35f), CircleShape),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { i, label ->
                val c by animateColorAsState(if (i == selected) p.text else p.textSecondary, label = "segText")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (i != selected) {
                                h.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(i)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold), color = c, maxLines = 1)
                }
            }
        }
    }
}

/** Small rounded chip, optionally tinted. */
@Composable
fun Chip(text: String, modifier: Modifier = Modifier, tone: Tone? = null, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    val p = P
    val bg = tone?.soft(if (p.dark) 0.18f else 0.12f) ?: p.surfaceHigh
    val fg = if (tone != null) (if (p.dark) tone.end else tone.start) else p.textSecondary
    Row(
        modifier
            .then(if (onClick != null) Modifier.tap(onClick = onClick) else Modifier)
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
    }
}

/** Pill button. Primary ones get the tone's gradient. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: Tone = Accent.Cpu,
    primary: Boolean = true,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val p = P
    val bgMod = when {
        !enabled -> Modifier.background(p.surfaceHigh)
        primary -> Modifier.background(tone.brush)
        else -> Modifier.background(p.surfaceHigh)
    }
    val fg = when {
        !enabled -> p.textMuted
        primary -> Color.White
        danger -> Accent.Hot
        else -> p.text
    }
    Row(
        modifier
            .then(if (enabled) Modifier.tap(onClick = onClick) else Modifier)
            .height(46.dp)
            .clip(CircleShape)
            .then(bgMod)
            .border(1.dp, if (primary && enabled) Color.Transparent else p.hairline, CircleShape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Type.BodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp), color = fg, maxLines = 1)
    }
}

/** Search box shaped like a pill. */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val p = P
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(p.surfaceHigh)
            .border(1.dp, p.hairline, CircleShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = Type.Body, color = p.textMuted)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = Type.Body.copy(color = p.text),
                cursorBrush = SolidColor(Accent.Cpu.end),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Clear search",
                tint = p.textSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onValueChange("") },
            )
        }
    }
}

/** Pulsing "live" dot. */
@Composable
fun LiveDot(color: Color, modifier: Modifier = Modifier, live: Boolean = true) {
    val t = rememberInfiniteTransition(label = "live")
    val a by t.animateFloat(0.25f, 0.9f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "liveA")
    Box(modifier.size(14.dp), contentAlignment = Alignment.Center) {
        if (live) {
            Box(
                Modifier
                    .size(14.dp)
                    .graphicsLayer { alpha = a * 0.5f }
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (live) color else color.copy(alpha = 0.4f)),
        )
    }
}

/** Shown wherever something needs Usage Access and it's off. */
@Composable
fun UsageAccessCard(what: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val p = P
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Brush.linearGradient(listOf(Accent.Apps.start.copy(alpha = 0.28f), Accent.Memory.start.copy(alpha = 0.12f), p.surface)))
            .border(1.dp, Accent.Apps.start.copy(alpha = 0.3f), CardShape)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Lock, Accent.Apps, 40.dp, 22.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Unlock app insights", style = Type.Heading, color = p.text)
                Text("Usage Access is off", style = Type.BodySmall, color = p.textSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "$what needs Usage Access. Find Phone Task Manager in the list, switch it on, and come back.",
            style = Type.BodySmall,
            color = p.textSecondary,
        )
        Spacer(Modifier.height(16.dp))
        PillButton("Turn on Usage Access", onClick = { openUsageAccessSettings(context) }, tone = Accent.Apps)
        if (remember { needsRestrictedSettings(context) }) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Switch greyed out, or a \"Restricted setting\" message? Android 13 and newer does that for apps " +
                    "installed outside an app store. Open App info, tap ⋮ (top right) and choose Allow restricted settings, " +
                    "confirm with your PIN or fingerprint, then come back and turn Usage Access on.",
                style = Type.BodySmall,
                color = p.textMuted,
            )
            Spacer(Modifier.height(10.dp))
            PillButton("Open App info", onClick = { openAppInfo(context, context.packageName) }, tone = Accent.Apps, primary = false)
        }
    }
}

/**
 * True on Android 13+ when this app wasn't installed by an app store, which is when Android
 * may ask you to "Allow restricted settings" before Usage Access can be turned on.
 */
fun needsRestrictedSettings(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 33) return false
    val installer = runCatching {
        context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
    }.getOrNull()
    return installer == null || installer !in setOf("com.android.vending", "com.sec.android.app.samsungapps")
}

/** Centered empty or waiting state. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String?, modifier: Modifier = Modifier, tone: Tone = Accent.Apps) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, tone, 56.dp, 28.dp)
        Spacer(Modifier.height(14.dp))
        Text(title, style = Type.Heading, color = P.text, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(4.dp))
            Text(body, style = Type.BodySmall, color = P.textSecondary, textAlign = TextAlign.Center)
        }
    }
}

/** Standard horizontal page padding for cards. */
val PagePad = PaddingValues(horizontal = 16.dp)

// ---------------------------------------------------------------- App icons

@Composable
fun AppIcon(repo: AppsRepository, pkg: String, size: Dp = 44.dp) {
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
                .clip(RoundedCornerShape(size * 0.3f))
                .shimmer(),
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
