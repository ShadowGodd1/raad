package com.adnan.akos.core

import java.util.concurrent.ConcurrentHashMap

/** App display languages. English is the source language; Somali is a reviewed local translation. */
enum class AppLanguage(val code: String, val nativeName: String) {
    ENGLISH("en", "English"),
    SOMALI("so", "Soomaali");

    companion object {
        fun from(code: String?): AppLanguage = entries.firstOrNull { it.code.equals(code?.trim(), true) } ?: ENGLISH
    }
}

/**
 * Offline string localizer. UI copy is written in English in the source and looked up here at render
 * time. Exact matches win; sentences with runtime values (counts, names, dates) are matched against
 * reviewed templates such as "{0} of {1}" and the captured values are substituted into the Somali
 * template. Unknown strings fall through unchanged, so untranslated content is visible as English
 * rather than crashing or showing an empty label.
 */
object L10n {
    @Volatile
    private var active: AppLanguage = AppLanguage.ENGLISH

    private val cache = ConcurrentHashMap<String, String>()
    private val placeholder = Regex("\\{(\\d+)\\}")

    val language: AppLanguage get() = active
    val isSomali: Boolean get() = active == AppLanguage.SOMALI

    /** Switches the language used by non-composable call sites (toasts, notifications, descriptions). */
    fun setLanguage(lang: AppLanguage) {
        if (active != lang) {
            active = lang
            cache.clear()
        }
    }

    fun t(text: String): String = t(text, active)

    fun t(text: String, lang: AppLanguage): String {
        if (lang != AppLanguage.SOMALI || text.isEmpty()) return text
        cache[text]?.let { return it }
        val translated = translate(text) ?: text
        if (cache.size > 6000) cache.clear()
        cache[text] = translated
        return translated
    }

    private fun translate(text: String): String? {
        SomaliStrings.exact[text]?.let { return it }
        if (text.length < 2) return null
        for (rule in SomaliStrings.rules) {
            val match = rule.regex.matchEntire(text) ?: continue
            return rule.render(match)
        }
        return localizeDates(text)
    }

    /**
     * Localizes a runtime value captured by a template (for example "day", "tomorrow" or a status
     * label) without touching user-entered text. Only reviewed value tokens and date-shaped strings
     * are rewritten.
     */
    internal fun localizeValue(value: String): String {
        SomaliStrings.valueTokens[value]?.let { return it }
        val trimmed = value.trim()
        if (trimmed != value) {
            val inner = SomaliStrings.valueTokens[trimmed]
            if (inner != null) return value.replace(trimmed, inner)
        }
        // Counted units inside placeholders, for example "5 minutes" or "3 days".
        Regex("^(\\d+) (minute|minutes|hour|hours|day|days|week|weeks|month|months|year|years|second|seconds)$").matchEntire(trimmed)?.let { m ->
            val unit = SomaliStrings.valueTokens[m.groupValues[2]]
            if (unit != null) {
                val replaced = m.groupValues[1] + " " + unit
                return if (trimmed == value) replaced else value.replace(trimmed, replaced)
            }
        }
        return localizeDates(value)
    }

    /** Rewrites English weekday and month names in formatted dates, leaving all other text untouched. */
    internal fun localizeDates(text: String): String {
        if (text.isEmpty()) return text
        var out = text
        for ((en, so) in SomaliStrings.months) {
            out = Regex("(?<=\\b\\d{1,2}\\s)\\b" + Regex.escape(en) + "\\.?(?=\\s|$)").replace(out, so)
            out = Regex("\\b" + Regex.escape(en) + "\\.?(?=\\s+\\d{1,2}\\b)").replace(out, so)
        }
        for ((en, so) in SomaliStrings.weekdays) {
            out = Regex("\\b" + Regex.escape(en) + "\\b(?=\\s*,|\\s+\\d{1,2}\\s)").replace(out, so)
        }
        return out
    }

    /**
     * Formats a known English template with positional arguments and returns it in the active language.
     * Example: format("{0} of {1}", 2, 5) -> "2 ka mid ah 5" in Somali, "2 of 5" in English.
     */
    fun format(template: String, vararg args: Any?): String {
        val filled = placeholder.replace(template) { m ->
            val index = m.groupValues[1].toIntOrNull()
            val value = if (index != null) args.getOrNull(index) else null
            value?.toString() ?: m.value
        }
        return t(filled)
    }
}

/** One reviewed template rule compiled into a matcher for sentences that contain runtime values. */
class SomaliRule(val regex: Regex, private val source: String, val output: String) {
    fun render(match: MatchResult): String = Regex("\\{(\\d+)\\}").replace(output) { m ->
        val index = m.groupValues[1].toIntOrNull()
        // Placeholder {0} is regex group 1: regex groups are 1-based, placeholders are 0-based.
        val value = if (index != null) match.groupValues.getOrNull(index + 1) else null
        if (value != null) L10n.localizeValue(value) else m.value
    }
}

/** Combines the dictionary parts and compiles the template rules once. */
object SomaliStrings {
    val exact: Map<String, String> =
        SomaliDictionaryPart1.exact + SomaliDictionaryPart2.exact + SomaliDictionaryPart3.exact

    val templates: Map<String, String> =
        SomaliDictionaryPart1.templates + SomaliDictionaryPart2.templates + SomaliDictionaryPart3.templates

    /** Short runtime values that appear inside placeholders of a translated template. */
    val valueTokens: Map<String, String> = SomaliDictionaryPart3.valueTokens

    /** English to Somali month and weekday names for formatted dates. */
    val months: Map<String, String> = SomaliDictionaryPart3.months
    val weekdays: Map<String, String> = SomaliDictionaryPart3.weekdays

    val rules: List<SomaliRule> = templates.mapNotNull { (key, value) ->
        val parts = key.split(Regex("\\{\\d+\\}"))
        val staticLength = parts.sumOf { it.length }
        // Very short anchors (for example "{0}k") would match user content and are never compiled as rules.
        if (staticLength < 3) return@mapNotNull null
        val pattern = "^" + parts.joinToString("([\\s\\S]+?)") { Regex.escape(it) } + "$"
        val regex = runCatching { Regex(pattern) }.getOrNull() ?: return@mapNotNull null
        SomaliRule(regex, key, value)
    }.sortedByDescending { it.output.length + it.regex.pattern.length }
}
