package com.adnan.akos.ui
import com.adnan.akos.core.*

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.adnan.akos.R

data class AkColors(
    val bg: Color, val surface: Color, val surface2: Color, val text: Color, val text2: Color, val muted: Color,
    val accent: Color, val onAccent: Color, val accentText: Color, val accentGraphic: Color, val accentSoft: Color,
    val accentOnInverse: Color,
    val divider: Color, val success: Color, val warning: Color, val error: Color, val info: Color,
)

data class AkPalette(
    val colors: AkColors, val isDark: Boolean, val accentKey: String, val reduceMotion: Boolean,
    val highContrast: Boolean, val compact: Boolean,
) {
    fun heat(level: Int): Color {
        val base = if (isDark) colors.surface2 else colors.surface2
        return when (level.coerceIn(0, 4)) {
            0 -> base
            1 -> lerp(base, colors.accentGraphic, 0.25f)
            2 -> lerp(base, colors.accentGraphic, 0.48f)
            3 -> lerp(base, colors.accentGraphic, 0.74f)
            else -> colors.accentGraphic
        }
    }
    fun priorityColor(p: String): Color = when (p) { "URGENT" -> colors.error; "HIGH" -> colors.accentGraphic; "NORMAL" -> colors.info; else -> colors.text2 }
}

val LocalAk = staticCompositionLocalOf { paletteFor(false, "orange", false, false, false) }

// Display and reading family: Geist (the sans-serif used on adnanmohamud.co.ke).
private val GeistFamily = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal), Font(R.font.geist_medium, FontWeight.Medium), Font(R.font.geist_semibold, FontWeight.SemiBold), Font(R.font.geist_bold, FontWeight.Bold)
)
// Kept as an alias so every existing screen picks up Geist for headings and journal prose.
val LoraFamily = GeistFamily
val InterFamily = GeistFamily
// Labels, timestamps and technical values: IBM Plex Mono, the monospace family on the same site.
// OLSC Osma is an optional Somali display typeface (SIL OFL 1.1, Open Library of Somali Community).
val OsmaFamily = FontFamily(
    Font(R.font.olsc_osma, FontWeight.Normal), Font(R.font.olsc_osma, FontWeight.Medium),
    Font(R.font.olsc_osma, FontWeight.SemiBold), Font(R.font.olsc_osma, FontWeight.Bold)
)
val MonoFamily = FontFamily(
    Font(R.font.plex_mono_regular, FontWeight.Normal), Font(R.font.plex_mono_medium, FontWeight.Medium), Font(R.font.plex_mono_semibold, FontWeight.SemiBold)
)
val ArabicFamily = FontFamily(
    Font(R.font.noto_naskh_arabic, FontWeight.Normal), Font(R.font.noto_sans_arabic, FontWeight.Medium), Font(R.font.noto_sans_arabic, FontWeight.SemiBold)
)

data class AccentDef(val key: String, val label: String, val lightFill: Color, val darkFill: Color, val lightText: Color, val lightGraphic: Color)

val ACCENTS = ACCENT_SPECS.map { AccentDef(it.key, it.label, Color(it.lightFill), Color(it.darkFill), Color(it.lightText), Color(it.lightGraphic)) }

fun paletteFor(isDark: Boolean, accentKey: String, reduceMotion: Boolean, highContrast: Boolean, compact: Boolean): AkPalette {
    val spec = paletteSpec(isDark, accentKey, highContrast)
    val c = AkColors(
        bg = Color(spec.bg), surface = Color(spec.surface), surface2 = Color(spec.surface2),
        text = Color(spec.text), text2 = Color(spec.text2), muted = Color(spec.muted),
        accent = Color(spec.accent), onAccent = Color(spec.onAccent), accentText = Color(spec.accentText),
        accentGraphic = Color(spec.accentGraphic), accentSoft = Color(spec.accentSoft),
        accentOnInverse = Color(spec.accentOnInverse),
        divider = Color(spec.divider), success = Color(spec.success), warning = Color(spec.warning),
        error = Color(spec.error), info = Color(spec.info),
    )
    return AkPalette(c, isDark, spec.accentKey, reduceMotion, highContrast, compact)
}

private fun style(family: FontFamily, weight: FontWeight, size: TextUnit, lineHeight: TextUnit, spacing: TextUnit = 0.sp, platform5: Boolean = false) = TextStyle(
    fontFamily = family, fontWeight = weight, fontSize = size, lineHeight = lineHeight, letterSpacing = spacing,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

fun akTypography(font: String = "geist"): Typography {
    val d = Typography()
    val osma = font.equals("osma", true)
    // OLSC Osma is a display face: it carries headings, titles and labels, while long-form body copy
    // stays in Geist so journal entries and explanatory paragraphs remain comfortable to read.
    val display = if (osma) OsmaFamily else LoraFamily
    val label = if (osma) OsmaFamily else InterFamily
    return Typography(
        displayLarge = style(display, FontWeight.SemiBold, 40.sp, 46.sp, if (osma) 0.sp else (-0.5).sp),
        displayMedium = style(display, FontWeight.SemiBold, 32.sp, 37.sp, if (osma) 0.sp else (-0.3).sp),
        displaySmall = style(display, FontWeight.Medium, 28.sp, 34.sp),
        headlineLarge = style(display, FontWeight.Medium, 30.sp, 36.sp),
        headlineMedium = style(display, FontWeight.Medium, 26.sp, 32.sp, if (osma) 0.sp else (-0.2).sp),
        headlineSmall = style(display, FontWeight.Medium, 22.sp, 28.sp),
        titleLarge = style(display, FontWeight.Medium, 19.sp, 25.sp),
        titleMedium = style(InterFamily, FontWeight.SemiBold, 16.sp, 22.sp),
        titleSmall = style(InterFamily, FontWeight.SemiBold, 14.sp, 20.sp),
        bodyLarge = style(InterFamily, FontWeight.Normal, 15.sp, 23.sp),
        bodyMedium = style(InterFamily, FontWeight.Normal, 13.sp, 20.sp),
        bodySmall = style(InterFamily, FontWeight.Normal, 12.sp, 17.sp),
        labelLarge = style(label, FontWeight.SemiBold, 14.sp, 19.sp, if (osma) 0.sp else 0.1.sp),
        labelMedium = style(label, FontWeight.Medium, 12.sp, 16.sp, if (osma) 0.sp else 0.2.sp),
        labelSmall = style(label, FontWeight.Medium, 11.sp, 15.sp, if (osma) 0.sp else 0.4.sp),
    )
}

@Composable
fun AkTheme(theme: String, accent: String, reducedMotion: Boolean = false, highContrast: Boolean = false, compact: Boolean = false, font: String = "geist", content: @Composable () -> Unit) {
    val dark = when (theme.lowercase()) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val p = paletteFor(dark, accent, reducedMotion, highContrast, compact)
    val c = p.colors
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentText,
        secondary = c.accentGraphic, onSecondary = c.onAccent, secondaryContainer = c.surface2, onSecondaryContainer = c.text,
        tertiary = c.info, background = c.bg, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surface2, onSurfaceVariant = c.text2, outline = c.divider, outlineVariant = c.divider,
        error = c.error, onError = Color(0xFF1A0A08), surfaceContainer = c.surface, surfaceContainerHigh = c.surface2,
        surfaceContainerLow = c.surface, surfaceContainerHighest = c.surface2, surfaceContainerLowest = c.bg, scrim = Color(0xCC000000),
        inverseSurface = c.text, inverseOnSurface = c.bg, inversePrimary = c.accentGraphic,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentText,
        secondary = c.accentGraphic, onSecondary = c.onAccent, secondaryContainer = c.surface2, onSecondaryContainer = c.text,
        tertiary = c.info, background = c.bg, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.surface2, onSurfaceVariant = c.text2, outline = c.divider, outlineVariant = c.divider,
        error = c.error, onError = Color.White, surfaceContainer = c.surface, surfaceContainerHigh = c.surface2,
        surfaceContainerLow = c.surface, surfaceContainerHighest = c.surface2, surfaceContainerLowest = c.bg, scrim = Color(0x52000000),
        inverseSurface = c.text, inverseOnSurface = c.bg, inversePrimary = c.accentGraphic,
    )
    CompositionLocalProvider(LocalAk provides p) {
        MaterialTheme(colorScheme = scheme, typography = akTypography(font), content = content)
    }
}
