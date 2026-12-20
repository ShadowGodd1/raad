package com.adnan.akos.core

/**
 * Colour tokens for the design system as plain ARGB values, so the palette can be verified by
 * ordinary JVM tests (docs/design/CONTRAST_MATRIX.md and ContrastTest) and mapped to Compose
 * Colors in the UI layer without duplicating the numbers.
 */
data class AccentSpec(val key: String, val label: String, val lightFill: Long, val darkFill: Long, val lightText: Long, val lightGraphic: Long)

val ACCENT_SPECS = listOf(
    AccentSpec("orange", "Brand Orange", 0xFFF47A1F, 0xFFF58B45, 0xFFA8490F, 0xFFD25C10),
    AccentSpec("graphite", "Graphite", 0xFF4A4742, 0xFFD8D2C7, 0xFF4A4742, 0xFF4A4742),
    AccentSpec("slate", "Slate", 0xFF3F5A6E, 0xFF8FB0C8, 0xFF2F4859, 0xFF3F5A6E),
    AccentSpec("olive", "Olive", 0xFF55663B, 0xFFA9BC86, 0xFF44532E, 0xFF55663B),
    AccentSpec("clay", "Clay", 0xFF9C4A2C, 0xFFD99A7F, 0xFF843A1F, 0xFF9C4A2C),
)

fun accentSpec(key: String): AccentSpec = ACCENT_SPECS.firstOrNull { it.key == key } ?: ACCENT_SPECS.first()

data class PaletteSpec(
    val isDark: Boolean, val highContrast: Boolean, val accentKey: String, val accentLabel: String,
    val bg: Long, val surface: Long, val surface2: Long, val text: Long, val text2: Long, val muted: Long,
    val accent: Long, val onAccent: Long, val accentText: Long, val accentGraphic: Long, val accentSoft: Long,
    val accentOnInverse: Long, val divider: Long, val success: Long, val warning: Long, val error: Long, val info: Long,
) {
    val name: String get() = (if (isDark) "Dark" else "Light") + (if (highContrast) " high contrast" else "") + " · " + accentLabel
}

/** sRGB channel-wise interpolation used for soft accent surfaces; deterministic and identical across JVM and Android. */
fun lerpArgb(from: Long, to: Long, fraction: Float): Long {
    fun ch(shift: Int): Long {
        val a = ((from shr shift) and 0xFF).toDouble()
        val b = ((to shr shift) and 0xFF).toDouble()
        return Math.round(a + (b - a) * fraction).coerceIn(0, 255).toLong() shl shift
    }
    return 0xFF000000L or ch(16) or ch(8) or ch(0)
}

private fun relLum(argb: Long): Double {
    fun lin(c: Int): Double {
        val s = c / 255.0
        return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }
    val r = ((argb shr 16) and 0xFF).toInt()
    val g = ((argb shr 8) and 0xFF).toInt()
    val b = (argb and 0xFF).toInt()
    return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
}

/** WCAG 2.x contrast ratio between two opaque colours. */
fun contrastRatio(fg: Long, bg: Long): Double {
    val a = relLum(fg); val b = relLum(bg)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}

/** Accent colour for text or graphics placed on an inverse (text-coloured) card or bar. */
fun accessibleInverseAccent(base: Long, onInverse: Long, lighten: Boolean): Long {
    val target = if (lighten) 0xFFFFFFFFL else 0xFF000000L
    var t = 0f
    var c = base
    while (contrastRatio(c, onInverse) < 4.6 && t < 1f) {
        t = (t + 0.02f).coerceAtMost(1f)
        c = lerpArgb(base, target, t)
    }
    return c
}

fun paletteSpec(isDark: Boolean, accentKey: String, highContrast: Boolean): PaletteSpec {
    val acc = accentSpec(accentKey)
    return if (!isDark) {
        // Design System 2.0 warm-neutral light tokens (text2 and semantic tones darkened just enough
        // to keep WCAG 2.2 AA contrast on all three surfaces; see ContrastTest).
        val bg = if (highContrast) 0xFFFCFAF6L else 0xFFFAF9F6L
        val surface = if (highContrast) 0xFFFFFFFFL else 0xFFFFFFFFL
        val surface2 = if (highContrast) 0xFFEDE7DCL else 0xFFF3F1ECL
        val text = if (highContrast) 0xFF000000L else 0xFF171717L
        val text2 = if (highContrast) 0xFF2E2B27L else 0xFF66615BL
        val muted = if (highContrast) 0xFF4A4640L else 0xFF66615BL
        val onAccent = if (acc.key == "orange") 0xFF1B1408L else 0xFFFAF7F1L
        PaletteSpec(
            false, highContrast, acc.key, acc.label, bg, surface, surface2, text, text2, muted,
            accent = acc.lightFill, onAccent = onAccent, accentText = acc.lightText, accentGraphic = acc.lightGraphic,
            accentSoft = 0xFFFDEFE6L, accentOnInverse = accessibleInverseAccent(acc.lightFill, text, lighten = true),
            divider = if (highContrast) 0xFF6B655DL else 0xFFE6E2DAL,
            success = 0xFF12704DL, warning = 0xFF8A5710L, error = 0xFFB23A30L, info = 0xFF3A6585L,
        )
    } else {
        // Dark mode is designed independently with deep neutral surfaces and restrained orange accents.
        val bg = if (highContrast) 0xFF000000L else 0xFF121211L
        val surface = if (highContrast) 0xFF111111L else 0xFF1D1C1AL
        val surface2 = if (highContrast) 0xFF1E1E1CL else 0xFF282624L
        val text = if (highContrast) 0xFFFFFFFFL else 0xFFF5F2ECL
        val text2 = if (highContrast) 0xFFDAD5CCL else 0xFFB8B2A8L
        val muted = if (highContrast) 0xFFA8A299L else 0xFFA39C91L
        PaletteSpec(
            true, highContrast, acc.key, acc.label, bg, surface, surface2, text, text2, muted,
            accent = acc.darkFill, onAccent = 0xFF17120CL, accentText = acc.darkFill, accentGraphic = acc.darkFill,
            accentSoft = lerpArgb(0xFF1D1C1AL, acc.darkFill, 0.16f),
            accentOnInverse = accessibleInverseAccent(acc.darkFill, text, lighten = false),
            divider = if (highContrast) 0xFF77716AL else 0xFF373430L,
            success = 0xFF65B78BL, warning = 0xFFE1AA56L, error = 0xFFE17A70L, info = 0xFF83AFCBL,
        )
    }
}
