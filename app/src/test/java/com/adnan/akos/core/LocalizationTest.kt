package com.adnan.akos.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Structural checks for the offline Somali dictionary and the [L10n] lookup layer. These tests guard
 * placeholder integrity, template matching, value/date localisation and English fall-through.
 */
class LocalizationTest {
    @After fun resetLanguage() {
        L10n.setLanguage(AppLanguage.ENGLISH)
    }

    @Test fun dictionaryEntriesAreComplete() {
        assertTrue("expected a substantial dictionary", SomaliStrings.exact.size > 1500)
        for ((key, value) in SomaliStrings.exact) {
            assertTrue("blank key", key.isNotBlank())
            assertTrue("blank translation for: $key", value.isNotBlank())
            assertFalse("template left in static map: $key", Regex("\\{\\d+\\}").containsMatchIn(key))
        }
        for ((key, value) in SomaliStrings.templates) {
            assertTrue("template without placeholder: $key", Regex("\\{\\d+\\}").containsMatchIn(key))
            assertTrue("blank template translation for: $key", value.isNotBlank())
            assertEquals("placeholder mismatch for: $key", Regex("\\{\\d+\\}").findAll(key).map { it.value }.toSet(), Regex("\\{\\d+\\}").findAll(value).map { it.value }.toSet())
        }
    }

    @Test fun englishIsAlwaysUnchanged() {
        L10n.setLanguage(AppLanguage.ENGLISH)
        assertEquals("Save", L10n.t("Save"))
        assertEquals("Today at a glance", L10n.t("Today at a glance"))
        assertEquals("Something not in the dictionary", L10n.t("Something not in the dictionary"))
    }

    @Test fun exactLookupReturnsSomali() {
        L10n.setLanguage(AppLanguage.SOMALI)
        assertEquals(SomaliStrings.exact["Save"], L10n.t("Save", AppLanguage.SOMALI))
        assertNotEquals("Save", L10n.t("Save", AppLanguage.SOMALI))
        assertEquals(SomaliStrings.exact["Settings"], L10n.t("Settings", AppLanguage.SOMALI))
    }

    @Test fun templateRulesSubstituteRuntimeValues() {
        // "{0} of {1}" style copy must match a sentence with runtime numbers and keep them in the output.
        val template = SomaliStrings.templates.keys.firstOrNull { it == "{0} of {1}" }
            ?: SomaliStrings.templates.keys.first { it.startsWith("{0} ") && !it.contains("{1}") }
        val sample = template.replace("{0}", "42").replace("{1}", "7")
        val out = L10n.t(sample, AppLanguage.SOMALI)
        assertNotEquals(sample, out)
        if (template.contains("{0}")) assertTrue(out.contains("42"))
        if (template.contains("{1}")) assertTrue(out.contains("7"))
    }

    @Test fun formatHelperInterpolatesThenLocalizes() {
        val out = L10n.format("{0} of {1}", 2, 5)
        // In English the helper only fills placeholders; in Somali it must be translated.
        assertEquals("2 of 5", out)
        L10n.setLanguage(AppLanguage.SOMALI)
        val so = L10n.format("{0} of {1}", 2, 5)
        assertNotEquals("2 of 5", so)
        assertTrue(so.contains("2") && so.contains("5"))
    }

    @Test fun datesUseSomaliWeekdaysAndMonths() {
        assertEquals("Axa, 20 Dis 2026", L10n.localizeDates("Sun, 20 Dec 2026"))
        assertEquals("Axad, 20 Diseembar 2026", L10n.localizeDates("Sunday, 20 December 2026"))
        assertEquals("Jimce, 1 Janaayo 2027", L10n.localizeDates("Friday, 1 January 2027"))
        // Ordinary words and user text are not rewritten by the date localizer.
        assertEquals("Save 20 files", L10n.localizeDates("Save 20 files"))
        assertEquals("May Allah accept your deeds.", L10n.localizeDates("May Allah accept your deeds."))
    }

    @Test fun runtimeValueTokensAreLocalized() {
        assertEquals("maanta", L10n.localizeValue("today"))
        assertEquals("maalmo", L10n.localizeValue("days"))
        assertEquals("Axa, 21 Dis", L10n.localizeValue("Sun, 21 Dec"))
        // Unknown user content passes through untouched.
        assertEquals("My own title", L10n.localizeValue("My own title"))
    }
}
