package com.adnan.akos.core

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Automated colour-contrast gate for every theme (light, dark, each with normal and high-contrast
 * mode) and all five accent options. Thresholds follow WCAG 2.2 AA: 4.5:1 for normal text and
 * 3:1 for non-text graphics and UI indicators. The human-readable counterpart lives in
 * docs/design/CONTRAST_MATRIX.md.
 */
class ContrastTest {
    private val palettes: List<PaletteSpec> = buildList {
        for (dark in listOf(false, true)) for (hc in listOf(false, true)) for (acc in ACCENT_SPECS) add(paletteSpec(dark, acc.key, hc))
    }

    private fun check(pairName: String, threshold: Double, fg: (PaletteSpec) -> Long, bg: (PaletteSpec) -> Long) {
        val failures = ArrayList<String>()
        for (p in palettes) {
            val ratio = contrastRatio(fg(p), bg(p))
            if (ratio + 1e-9 < threshold) failures.add("${p.name}: $pairName = ${"%.2f".format(ratio)} (< $threshold)")
        }
        assertTrue("Contrast failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun primaryTextPassesOnAllSurfaces() {
        for (surface in listOf<Pair<String, (PaletteSpec) -> Long>>("bg" to { it.bg }, "surface" to { it.surface }, "surface2" to { it.surface2 })) {
            check("text on ${surface.first}", 4.5, { it.text }, surface.second)
        }
    }

    @Test fun secondaryAndMutedTextPassOnAllSurfaces() {
        for (surface in listOf<Pair<String, (PaletteSpec) -> Long>>("bg" to { it.bg }, "surface" to { it.surface }, "surface2" to { it.surface2 })) {
            check("text2 on ${surface.first}", 4.5, { it.text2 }, surface.second)
            check("muted on ${surface.first}", 4.5, { it.muted }, surface.second)
        }
    }

    @Test fun semanticStatusTextPassesOnAllSurfaces() {
        val roles = listOf<Pair<String, (PaletteSpec) -> Long>>("success" to { it.success }, "warning" to { it.warning }, "error" to { it.error }, "info" to { it.info })
        for (surface in listOf<Pair<String, (PaletteSpec) -> Long>>("bg" to { it.bg }, "surface" to { it.surface }, "surface2" to { it.surface2 })) {
            for (role in roles) check("${role.first} on ${surface.first}", 4.5, role.second, surface.second)
        }
    }

    @Test fun accentTextPassesOnBackgroundsAndSoftAccent() {
        for (surface in listOf<Pair<String, (PaletteSpec) -> Long>>("bg" to { it.bg }, "surface" to { it.surface }, "surface2" to { it.surface2 }, "accentSoft" to { it.accentSoft })) {
            check("accentText on ${surface.first}", 4.5, { it.accentText }, surface.second)
        }
        check("text on accentSoft", 4.5, { it.text }, { it.accentSoft })
    }

    @Test fun textOnFilledControlsPasses() {
        check("onAccent on accent", 4.5, { it.onAccent }, { it.accent })
        check("destructive label (white in light, near-black in dark)", 4.5, { if (it.isDark) 0xFF1A0A08L else 0xFFFFFFFFL }, { it.error })
        check("bg on text (inverse card text)", 4.5, { it.bg }, { it.text })
        check("accentOnInverse on text (inverse accent labels and Undo)", 4.5, { it.accentOnInverse }, { it.text })
    }

    @Test fun graphicsMeetNonTextThreshold() {
        for (surface in listOf<Pair<String, (PaletteSpec) -> Long>>("bg" to { it.bg }, "surface" to { it.surface }, "surface2" to { it.surface2 })) {
            check("accentGraphic on ${surface.first}", 3.0, { it.accentGraphic }, surface.second)
            check("error graphic on ${surface.first}", 3.0, { it.error }, surface.second)
            check("success graphic on ${surface.first}", 3.0, { it.success }, surface.second)
        }
    }

    @Test fun everyPaletteAccentCombinationIsCovered() {
        assertTrue(palettes.size == 20)
        assertTrue(palettes.map { it.name }.distinct().size == 20)
    }
}
