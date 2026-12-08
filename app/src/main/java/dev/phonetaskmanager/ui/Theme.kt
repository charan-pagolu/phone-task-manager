package dev.phonetaskmanager.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * "Pulse" design system: near-black layered surfaces, one gradient colour per resource
 * (echoing Windows Task Manager's per-resource colours), big tabular numbers and tracked labels.
 */
@Immutable
data class Tone(val start: Color, val end: Color) {
    val brush: Brush get() = Brush.linearGradient(listOf(start, end))
    fun soft(alpha: Float = 0.16f): Color = start.copy(alpha = alpha)
}

object Accent {
    val Cpu = Tone(Color(0xFF3B82F6), Color(0xFF67B7FF))
    val Memory = Tone(Color(0xFF8B5CF6), Color(0xFFD08CFF))
    val Storage = Tone(Color(0xFF10B981), Color(0xFF5EEAD4))
    val Network = Tone(Color(0xFFF59E0B), Color(0xFFFFD166))
    val Upload = Tone(Color(0xFFF43F5E), Color(0xFFFF8FA3))
    val Battery = Tone(Color(0xFF14B8A6), Color(0xFF7CF5C8))
    val Thermal = Tone(Color(0xFFF97316), Color(0xFFFF6B8B))
    val Sensors = Tone(Color(0xFF06B6D4), Color(0xFF7DD3FC))
    val Apps = Tone(Color(0xFF6366F1), Color(0xFFA5B4FC))

    /** Colours for ranked lists (top apps in the screen-time bar and so on). */
    val series = listOf(Cpu, Memory, Network, Battery, Upload, Storage, Thermal, Sensors)

    val Good = Color(0xFF22C55E)
    val Warn = Color(0xFFF59E0B)
    val Hot = Color(0xFFEF4444)
}

@Immutable
data class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val hairline: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val track: Color,
)

private val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF07080B),
    surface = Color(0xFF111318),
    surfaceHigh = Color(0xFF191C23),
    surfaceHighest = Color(0xFF23272F),
    hairline = Color(0x14FFFFFF),
    text = Color(0xFFF3F5F9),
    textSecondary = Color(0xFFA6ADBB),
    textMuted = Color(0xFF6B7280),
    track = Color(0x1AFFFFFF),
)

private val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFF3F5F9),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFEDF0F5),
    surfaceHighest = Color(0xFFE2E6EE),
    hairline = Color(0x14000000),
    text = Color(0xFF0E1117),
    textSecondary = Color(0xFF555D6B),
    textMuted = Color(0xFF8A919E),
    track = Color(0x14000000),
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

/** Shortcut for the current palette: `P.text`, `P.surface` … */
val P: Palette
    @Composable get() = LocalPalette.current

object Type {
    private val base = TextStyle(fontFamily = FontFamily.Default)

    /** Huge live numbers: light weight, tight tracking, digits that don't jiggle. */
    val Hero = base.copy(fontSize = 46.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.03).em, fontFeatureSettings = "tnum", lineHeight = 50.sp)
    val Big = base.copy(fontSize = 30.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.02).em, fontFeatureSettings = "tnum", lineHeight = 34.sp)
    val Value = base.copy(fontSize = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.01).em, fontFeatureSettings = "tnum", lineHeight = 24.sp)
    val ValueSmall = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum", lineHeight = 20.sp)
    val Title = base.copy(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.025).em, lineHeight = 38.sp)
    val Heading = base.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em, lineHeight = 24.sp)
    val Body = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp)
    val BodySmall = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp)
    val Label = base.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.12.em, lineHeight = 14.sp)
    val Unit = base.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp)
    val Mono = base.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = Accent.Cpu.end,
            onPrimary = Color(0xFF04122B),
            primaryContainer = Color(0xFF15305C),
            onPrimaryContainer = Color(0xFFD6E6FF),
            secondary = Accent.Memory.end,
            background = p.bg,
            onBackground = p.text,
            surface = p.surface,
            onSurface = p.text,
            surfaceVariant = p.surfaceHigh,
            onSurfaceVariant = p.textSecondary,
            surfaceContainerLowest = p.bg,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surfaceHigh,
            surfaceContainerHigh = p.surfaceHigh,
            surfaceContainerHighest = p.surfaceHighest,
            outline = Color(0x33FFFFFF),
            outlineVariant = p.hairline,
            error = Accent.Hot,
        )
    } else {
        lightColorScheme(
            primary = Accent.Cpu.start,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDCE8FF),
            onPrimaryContainer = Color(0xFF0B2A5C),
            secondary = Accent.Memory.start,
            background = p.bg,
            onBackground = p.text,
            surface = p.surface,
            onSurface = p.text,
            surfaceVariant = p.surfaceHigh,
            onSurfaceVariant = p.textSecondary,
            surfaceContainerLowest = p.surface,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surface,
            surfaceContainerHighest = p.surfaceHigh,
            outline = Color(0x33000000),
            outlineVariant = p.hairline,
            error = Accent.Hot,
        )
    }
    val t = Typography()
    val typography = t.copy(
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = Type.Body,
        bodyMedium = Type.BodySmall.copy(fontSize = 14.sp),
        bodySmall = Type.BodySmall,
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
