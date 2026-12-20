package com.adnan.akos.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/**
 * Tiny device-local UI preference store (theme, accent and display language) used before the encrypted
 * database is open. Backed by Jetpack DataStore Preferences instead of SharedPreferences.
 */
private val Context.akosUiStore by preferencesDataStore(name = "akos_ui_store")

/** Snapshot of the persisted UI preferences. Defaults match the onboarding defaults. */
data class UiPrefs(
    val theme: String = DEFAULT_THEME,
    val accent: String = DEFAULT_ACCENT,
    val language: String = DEFAULT_LANGUAGE,
) {
    companion object {
        const val DEFAULT_THEME = "system"
        const val DEFAULT_ACCENT = "orange"
        const val DEFAULT_LANGUAGE = "en"
    }
}

/** Suspend read/write helpers for [UiPrefs], including a one-time migration from legacy SharedPreferences. */
object AppPrefs {
    private const val TAG = "AKOS"
    private val KEY_THEME = stringPreferencesKey("theme")
    private val KEY_ACCENT = stringPreferencesKey("accent")
    private val KEY_LANGUAGE = stringPreferencesKey("language")

    // Legacy location used before the DataStore migration. Other code still references this file,
    // so only the migrated keys are ever removed here; the legacy file is never cleared wholesale.
    private const val LEGACY_PREFS = "akos_ui"
    private const val LEGACY_KEY_THEME = "theme"
    private const val LEGACY_KEY_ACCENT = "accent"

    /**
     * Reads theme, accent and language from DataStore. On the first read after upgrading, values still
     * present in the legacy "akos_ui" SharedPreferences are copied into DataStore once and then removed
     * from the legacy file. Falls back to defaults if DataStore cannot be read, so startup never fails
     * on preferences.
     */
    suspend fun load(ctx: Context): UiPrefs {
        val app = ctx.applicationContext
        val stored = runCatching { app.akosUiStore.data.first() }.getOrNull()
        val legacy = legacyPrefs(app)
        val storedTheme = stored?.get(KEY_THEME)
        val storedAccent = stored?.get(KEY_ACCENT)
        val storedLanguage = stored?.get(KEY_LANGUAGE)
        if (storedTheme != null && storedAccent != null && storedLanguage != null) {
            // Already migrated (or written by this version): drop any leftover legacy keys.
            clearLegacyKeys(legacy)
            return UiPrefs(storedTheme, storedAccent, storedLanguage)
        }
        val legacyTheme = runCatching { legacy?.getString(LEGACY_KEY_THEME, null) }.getOrNull()
        val legacyAccent = runCatching { legacy?.getString(LEGACY_KEY_ACCENT, null) }.getOrNull()
        val result = UiPrefs(
            theme = storedTheme ?: legacyTheme ?: UiPrefs.DEFAULT_THEME,
            accent = storedAccent ?: legacyAccent ?: UiPrefs.DEFAULT_ACCENT,
            language = storedLanguage ?: UiPrefs.DEFAULT_LANGUAGE,
        )
        runCatching {
            app.akosUiStore.edit { prefs ->
                prefs[KEY_THEME] = result.theme
                prefs[KEY_ACCENT] = result.accent
                prefs[KEY_LANGUAGE] = result.language
            }
            // Remove the legacy values only after DataStore has accepted the migrated copy.
            legacy?.let { lp ->
                val editor = lp.edit()
                editor.remove(LEGACY_KEY_THEME)
                editor.remove(LEGACY_KEY_ACCENT)
                editor.apply()
            }
        }.onFailure { Log.w(TAG, "UI preference migration failed", it) }
        return result
    }

    /**
     * Persists theme, accent and language. Never throws: a failed write must not crash the caller's
     * coroutine, and the in-memory state stays authoritative for the current session.
     */
    suspend fun save(ctx: Context, theme: String, accent: String, language: String) {
        val app = ctx.applicationContext
        runCatching {
            app.akosUiStore.edit { prefs ->
                prefs[KEY_THEME] = theme
                prefs[KEY_ACCENT] = accent
                prefs[KEY_LANGUAGE] = language
            }
        }.onFailure { Log.w(TAG, "Unable to save UI preferences", it) }
    }

    private fun legacyPrefs(ctx: Context): SharedPreferences? =
        runCatching { ctx.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE) }.getOrNull()

    private fun clearLegacyKeys(prefs: SharedPreferences?) {
        if (prefs == null) return
        runCatching {
            if (prefs.contains(LEGACY_KEY_THEME) || prefs.contains(LEGACY_KEY_ACCENT)) {
                val editor = prefs.edit()
                editor.remove(LEGACY_KEY_THEME)
                editor.remove(LEGACY_KEY_ACCENT)
                editor.apply()
            }
        }
    }
}
