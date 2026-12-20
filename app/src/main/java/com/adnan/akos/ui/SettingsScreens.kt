@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.BackupManager
import com.adnan.akos.core.BackupPayload
import com.adnan.akos.core.BackupStrength
import com.adnan.akos.core.Content
import com.adnan.akos.core.D
import com.adnan.akos.core.PasswordStrength
import com.adnan.akos.core.SecurityManager
import com.adnan.akos.core.Settings
import com.adnan.akos.core.Stage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.Locale

private val SETTINGS_SECTIONS = listOf(
    Triple("palette", "Appearance", "Language, font, theme, accent, text size, start tab, 12/24-hour, week start, day rollover, motion") to "settings/appearance",
    Triple("notebook-pen", "Journal", "Default type, privacy, re-authentication window, versions, trash, reminders, prompts") to "settings/journal",
    Triple("sunrise", "Spiritual", "Location, calculation method, offsets, Isha rule, alerts, Sunnah & voluntary types") to "spiritual/settings",
    Triple("target", "Tasks & habits", "Sorting, backfill window, streaks, reminders, weekly review day") to "settings/tasks",
    Triple("trending-up", "Progress", "Heatmap view, streak behaviour, achievement and review notifications") to "settings/progress",
    Triple("bell", "Notifications", "Channels, quiet hours, privacy mode, backup reminder, precise alerts") to "settings/notifications",
    Triple("shield-check", "Privacy & Security", "App Lock, passcode, biometrics, recovery key, lock timeout, screenshots, status") to "settings/security",
    Triple("archive-restore", "Backup & storage", "Encrypted .akos backup, restore, merge, exports, import, storage, delete data") to "settings/backup",
    Triple("layout-grid", "Widgets & integrations", "Widget privacy, Quick Settings tile, launcher shortcuts") to "settings/integrations",
    Triple("accessibility", "Accessibility", "Reduced motion, high contrast, haptics, TalkBack and font-size guidance") to "settings/accessibility",
    Triple("info", "About Raad", "Version, privacy policy, licences, what's new, diagnostics, feedback") to "more/about",
)

@Composable
fun SettingsScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val s by vm.settings.collectAsState()
    var query by remember { mutableStateOf("") }
    val filtered = SETTINGS_SECTIONS.filter { query.isBlank() || it.first.second.contains(query.trim(), true) || it.first.third.contains(query.trim(), true) }
    AkScaffold("Settings", onBack, subtitle = "Searchable · stored locally · no secrets in settings") { pad ->
        Column(modifier.padding(pad).fillMaxSize()) {
            AkTextField(query, { query = it.take(100) }, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), placeholder = "Search settings", leadingIcon = "search", singleLine = true)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
                if (filtered.isEmpty()) EmptyState("search", "No setting matched", "Try a different word, such as “theme”, “passcode”, “backup”, “quiet” or “font”.")
                filtered.forEach { (item, route) ->
                    AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), onClick = { onNavigate(route) }, contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(item.first, null, c.accentText, 19.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(item.second, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text(item.third, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; AkIcon("chevron-right", null, c.muted, 18.dp) }
                    }
                }
                Spacer(Modifier.height(10.dp)); Text("Quick state: ${s.theme} theme · ${s.accent} accent · App Lock ${if (s.appLockEnabled) "on" else "off"} · lock timeout ${lockTimeoutLabel(s.lockTimeoutSeconds)} · trash ${s.trashRetentionDays} days · onboarding ${if (s.onboardingComplete) "complete" else "pending"}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
            }
        }
    }
}

private fun lockTimeoutLabel(sec: Int) = when (sec) { 0 -> "Immediately"; 30 -> "After 30 seconds"; 60 -> "After 1 minute"; 300 -> "After 5 minutes"; 900 -> "After 15 minutes"; 1800 -> "After 30 minutes"; else -> "${sec}s" }

@Composable
private fun SettingsPage(title: String, onBack: () -> Unit, subtitle: String? = null, content: @Composable () -> Unit) {
    AkScaffold(title, onBack, subtitle) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) { content() }
    }
}

@Composable private fun SubTitle(text: String, top: Int = 14) { Spacer(Modifier.height(top.dp)); Text(text, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = LocalAk.current.colors.text); Spacer(Modifier.height(6.dp)) }
@Composable private fun Note(text: String) { Spacer(Modifier.height(4.dp)); Text(text, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = LocalAk.current.colors.text2) }

// ================= Appearance =================
@Composable
fun AppearanceSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = LocalAk.current.colors; val s by vm.settings.collectAsState(); val p = LocalAk.current
    fun set(block: (Settings) -> Settings) { vm.updateSettings(block) }
    SettingsPage("Appearance", onBack) {
        SubTitle("Theme", 0)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (k, label) -> AkChip(label, selected = s.theme == k, onClick = { set { it.copy(theme = k) } }, icon = when (k) { "light" -> "sun"; "dark" -> "moon"; else -> "smartphone" }) } }
        SubTitle("Accent (dynamic colour is disabled)")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { ACCENTS.forEach { a -> val fill = if (p.isDark) a.darkFill else a.lightFill; val sel = s.accent == a.key; Column(Modifier.width(84.dp).clip(RoundedCornerShape(14.dp)).background(if (sel) c.accentSoft else c.surface).border(1.5.dp, if (sel) c.accentGraphic else c.divider, RoundedCornerShape(14.dp)).clickable { set { it.copy(accent = a.key) } }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(9.dp)).background(fill), contentAlignment = Alignment.Center) { if (sel) AkIcon("check", null, if (a.key == "orange") Color(0xFF242321) else if (p.isDark) Color(0xFF171716) else Color(0xFFFAF7F1), 18.dp) }; Spacer(Modifier.height(5.dp)); Text(a.label, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = if (sel) c.accentText else c.text2, textAlign = TextAlign.Center) } } }
        Note("All five accents are checked for contrast in light and dark themes. Semantic colours (success, warning, error, information) never change with the accent.")
        SubTitle("Language")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { lang ->
                AkChip(lang.nativeName, selected = AppLanguage.from(s.appLanguage) == lang, onClick = { vm.setLanguage(lang) })
            }
        }
        Spacer(Modifier.height(6.dp))
        Note("English is the source language. Somali (Soomaali) is a reviewed local translation of the interface. Dates, times and anything you write yourself are shown as entered.")
        SubTitle("Font")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("geist" to "Geist", "osma" to "OLSC Osma").forEach { (key, label) ->
                AkChip(label, selected = s.appFont == key, onClick = { set { it.copy(appFont = key) } })
            }
        }
        Spacer(Modifier.height(8.dp))
        AkCard(containerColor = c.surface2) {
            Text("Your life. Your space. Your OS.", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = if (s.appFont == "osma") OsmaFamily else LoraFamily), color = c.text)
            Spacer(Modifier.height(4.dp))
            Text("Aa Bb Kk · 0123456789 · Raad", style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = if (s.appFont == "osma") OsmaFamily else InterFamily), color = c.text2)
        }
        Spacer(Modifier.height(6.dp))
        Note("Geist is the default reading face. OLSC Osma is a Somali display typeface by Open Library of Somali Community (SIL Open Font License 1.1). It styles headings, titles and labels; paragraphs and journal text stay in Geist for comfortable reading.")
        SubTitle("Default start tab")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("home" to "Home", "journal" to "Journal", "spiritual" to "Spiritual", "tasks" to "Tasks", "progress" to "Progress").forEach { (k, label) -> AkChip(label, selected = s.startTab == k, onClick = { set { it.copy(startTab = k) } }) } }
        Note("The default tab is applied on the next launch after authentication.")
        SubTitle("Density & text")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Comfortable", selected = s.density == "comfortable", onClick = { set { it.copy(density = "comfortable") } }); AkChip("Compact", selected = s.density == "compact", onClick = { set { it.copy(density = "compact") } }) }
        Spacer(Modifier.height(6.dp)); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Journal text size", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f)); Stepper("-", { set { it.copy(journalFontSize = (it.journalFontSize - 1).coerceIn(13, 28)) } }); Text("${s.journalFontSize}sp", style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center); Stepper("+", { set { it.copy(journalFontSize = (it.journalFontSize + 1).coerceIn(13, 28)) } }) }
        Note("Display text follows Android font scale up to 200%; layouts scroll rather than clip. Journal reading size is independent.")
        SubTitle("Time, week & day rollover")
        AkSwitchRow("24-hour time", "Off uses the system locale 12-hour style.", s.use24h) { v -> set { it.copy(use24h = v) } }
        Text("Week starts", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("MONDAY" to "Monday", "SUNDAY" to "Sunday", "SATURDAY" to "Saturday").forEach { (k, label) -> AkChip(label, selected = s.weekStart == k, onClick = { set { it.copy(weekStart = k) } }) } }
        Spacer(Modifier.height(8.dp)); Text("Day rollover", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { listOf(0 to "00:00", 60 to "01:00", 120 to "02:00", 180 to "03:00", 240 to "04:00", 300 to "05:00", 360 to "06:00").forEach { (m, label) -> AkChip(label, selected = s.rolloverMinutes == m, onClick = { set { it.copy(rolloverMinutes = m) } }) } }
        Note("Day rollover defines the logical day boundary for journals, tasks, habits and activity events: not prayer. Each event stores its local date and rollover at event time, so changing this affects only future records; history is never redated.")
        SubTitle("Motion & contrast")
        AkSwitchRow("Reduce motion", "Disables ambient loops, large scale changes, parallax and particle effects. Short opacity and state feedback remain. Android's animator scale is always respected.", s.reducedMotion) { v -> set { it.copy(reducedMotion = v) } }
        AkSwitchRow("High contrast", "Strengthens text and divider contrast and adds shape/pattern fallbacks to heatmap cells and status colours.", s.highContrast) { v -> set { it.copy(highContrast = v) } }
        Note("Home section visibility and ordering are changed from Home → More → Customise Home, using Move up/down/top/bottom alternatives to drag-and-drop.")
    }
}

@Composable private fun Stepper(label: String, onClick: () -> Unit) {
    val c = LocalAk.current.colors
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) { Text(label, style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text) }
}

// ================= Journal settings =================
@Composable
fun JournalSettingsScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val c = LocalAk.current.colors; val s by vm.settings.collectAsState(); val version by vm.version.collectAsState(); val repo = vm.repo
    val types = remember(version) { repo.entryTypes() }; val cols = remember(version) { repo.collections(includeHidden = true) }
    var reminderTime by remember { mutableStateOf(s.journalReminderTime) }
    fun set(block: (Settings) -> Settings) { vm.updateSettings(block) }
    SettingsPage("Journal settings", onBack) {
        SubTitle("Defaults for new entries", 0)
        Text("Default entry type", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { types.forEach { t -> AkChip(t.name, selected = s.defaultEntryTypeId == t.id, onClick = { set { it.copy(defaultEntryTypeId = t.id) } }, icon = t.iconKey) } }
        Spacer(Modifier.height(8.dp)); Text("Default collection", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Unfiled", selected = s.defaultCollectionId.isBlank(), onClick = { set { it.copy(defaultCollectionId = "") } }); cols.forEach { col -> AkChip(col.name, selected = s.defaultCollectionId == col.id, onClick = { set { it.copy(defaultCollectionId = col.id) } }, icon = "folder") } }
        AkSwitchRow("New entries private by default", "Private entries are hidden behind re-authentication. This is a UI access gate, not a separate cryptographic vault.", s.journalDefaultPrivate) { v -> set { it.copy(journalDefaultPrivate = v) } }
        SubTitle("Private-entry re-authentication")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0 to "Every time", 1 to "1 minute", 5 to "5 minutes", 15 to "15 minutes").forEach { (m, label) -> AkChip(label, selected = s.privateReauthMinutes == m, onClick = { set { it.copy(privateReauthMinutes = m) } }) } }
        Note("A successful re-authentication opens a private-access window. It ends immediately when Raad locks, goes to background past the lock timeout, or the process dies. “Every time” closes the window as soon as you leave the private content. If App Lock is off, private entries only hide until you tap Reveal.")
        SubTitle("Versions, trash & searches")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Version snapshots kept per entry", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f)); Stepper("-", { set { it.copy(versionRetention = (it.versionRetention - 5).coerceIn(5, 50)) } }); Text("${s.versionRetention}", style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text, modifier = Modifier.width(36.dp), textAlign = TextAlign.Center); Stepper("+", { set { it.copy(versionRetention = (it.versionRetention + 5).coerceIn(5, 50)) } }) }
        Spacer(Modifier.height(8.dp)); Text("Trash retention", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(7, 14, 30, 60, 90).forEach { d -> AkChip("$d days", selected = s.trashRetentionDays == d, onClick = { set { it.copy(trashRetentionDays = d) } }) } }
        AkSwitchRow("Remember recent searches", "Local only, maximum 20, clearable at any time. Recent searches are stored in the encrypted database.", s.recentSearchEnabled) { v -> set { it.copy(recentSearchEnabled = v) } }
        if (s.recentSearchEnabled) { AkButton("Clear recent searches", { repo.clearRecentSearches(); vm.refresh(); vm.postToast("Recent searches cleared.") }, variant = "secondary", small = true, icon = "trash-2") }
        SubTitle("Reminders & reflections")
        AkSwitchRow("Daily journal reminder", "A quiet local reminder; skipped automatically if you have already written an entry or fragment that day.", s.journalReminderEnabled) { v -> set { it.copy(journalReminderEnabled = v) }; repo.setSimpleReminder("JOURNAL_DAILY", null, if (v) reminderTime else null, "journal_reminders"); vm.scheduleRebuild() }
        if (s.journalReminderEnabled) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(reminderTime, { reminderTime = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, Modifier.weight(1f), label = "Reminder time (HH:mm)", singleLine = true); AkButton("Apply time", { if (Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(reminderTime)) { set { it.copy(journalReminderTime = reminderTime) }; repo.setSimpleReminder("JOURNAL_DAILY", null, reminderTime, "journal_reminders"); vm.scheduleRebuild(); vm.postToast("Reminder time updated.") } else vm.postToast("Use 24-hour HH:mm, for example 21:00.") }, variant = "secondary", small = true) } }
        AkSwitchRow("Daily reflection message", "One original short message per local day, dismissible. No attributed quotations and no online retrieval.", s.motivationalEnabled) { v -> set { it.copy(motivationalEnabled = v) } }
        SubTitle("Manage")
        AkButton("Collections, tags, entry types, moods, templates & prompts", { onNavigate("journal/manage") }, variant = "secondary", icon = "sliders-horizontal", modifier = Modifier.fillMaxWidth())
        Note("Autosave writes encrypted drafts after 500 ms of inactivity and immediately on lifecycle pause. Drafts are never written as plaintext to preferences, logs or ordinary files.")
    }
}

// ================= Tasks / Habits / Progress =================
@Composable
fun TaskHabitSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = LocalAk.current.colors; val s by vm.settings.collectAsState()
    fun set(block: (Settings) -> Settings) { vm.updateSettings(block) }
    SettingsPage("Tasks & habits", onBack) {
        SubTitle("Tasks", 0)
        Text("Default sort", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("due" to "Due date", "priority" to "Priority", "manual" to "Manual").forEach { (k, label) -> AkChip(label, selected = s.defaultTaskSort == k, onClick = { set { it.copy(defaultTaskSort = k) } }) } }
        AkSwitchRow("Actionable task notifications", "Allows a “Mark complete” action on task reminders only. Recorded as completed_from=NOTIFICATION and undoable for 10 seconds after you next open Raad.", s.actionableTaskNotifications) { v -> set { it.copy(actionableTaskNotifications = v) } ; vm.scheduleRebuild() }
        AkSwitchRow("Precise task reminders", "Uses exact alarms for tasks when Android grants access; otherwise inexact alarms. Off by default. Tasks, habits, routines, journal and review reminders otherwise use inexact alarms.", s.preciseTaskReminders) { v -> set { it.copy(preciseTaskReminders = v) }; vm.scheduleRebuild() }
        SubTitle("Habits")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Backfill window", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f)); Stepper("-", { set { it.copy(habitBackfillDays = (it.habitBackfillDays - 1).coerceIn(7, 30)) } }); Text("${s.habitBackfillDays} days", style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text, modifier = Modifier.width(72.dp), textAlign = TextAlign.Center); Stepper("+", { set { it.copy(habitBackfillDays = (it.habitBackfillDays + 1).coerceIn(7, 30)) } }) }
        Note("Backfill is allowed for recent dates within this window (7–30 days). Older backfill needs extra confirmation. Backfilled records are marked BACKFILLED and recalculate affected streaks.")
        SubTitle("Streaks")
        AkSwitchRow("Pause streaks when not using Raad", "Off by default. When on, days with no app activity at all pause a streak instead of ending it. Unknown days never create missed records.", s.pauseStreaksWhenAway) { v -> set { it.copy(pauseStreaksWhenAway = v) } }
        Note("Paused or retired habits and paused routines generate no expected days. Rest days and configured exclusions are skipped. Streak values are cached and fully rebuildable from immutable history.")
        SubTitle("Weekly review")
        Text("Review day", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY").forEach { day -> AkChip(day.take(3).lowercase().replaceFirstChar { it.uppercase() }, selected = s.weeklyReviewDay == day, onClick = { set { it.copy(weeklyReviewDay = day) } }) } }
        AkSwitchRow("Weekly review reminder", "A silent local notification inviting you to write a review. It never generates a review for you.", s.weeklyReviewReminder) { v -> set { it.copy(weeklyReviewReminder = v) }; vm.scheduleRebuild() }
    }
}

@Composable
fun ProgressSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = LocalAk.current.colors; val s by vm.settings.collectAsState()
    fun set(block: (Settings) -> Settings) { vm.updateSettings(block) }
    SettingsPage("Progress settings", onBack) {
        SubTitle("Heatmap", 0)
        Text("Default view", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Absolute", selected = s.heatmapView == "absolute", onClick = { set { it.copy(heatmapView = "absolute") } }); AkChip("Normalised by category", selected = s.heatmapView == "normalised", onClick = { set { it.copy(heatmapView = "normalised") } }) }
        Note("Absolute thresholds: 0 · 1 · 2–3 · 4–6 · 7+. Normalised view scores Journal, Tasks, Habits and Spiritual-voluntary against your own trailing 90-day P90 with a floor of 4; fewer than 14 non-zero days falls back to the absolute thresholds. Obligatory prayers are excluded from the heatmap and shown separately.")
        SubTitle("Streaks")
        AkSwitchRow("Pause streaks when not using Raad", "Days with no app activity at all pause rather than end the streak. Off by default.", s.pauseStreaksWhenAway) { v -> set { it.copy(pauseStreaksWhenAway = v) } }
        Note("Streaks are separate and never combined: Journal, Task, Habit, Routine, Prayer consistency and Sunnah. A day with no record is unknown, not failed. Excused prayer days are neutral; Qada never retroactively completes a day.")
        SubTitle("Notifications")
        AkSwitchRow("Achievement notifications", "A silent notification when a local achievement unlocks. Achievement unlocks are historical facts and are never revoked by trashing a source record.", s.achievementNotifications) { v -> set { it.copy(achievementNotifications = v) } }
        AkSwitchRow("Weekly review reminder", "Invites you to start a weekly review on your configured review day.", s.weeklyReviewReminder) { v -> set { it.copy(weeklyReviewReminder = v) }; vm.scheduleRebuild() }
        AkSwitchRow("Monthly review reminder", "Invites you to review the previous calendar month.", s.monthlyReviewReminder) { v -> set { it.copy(monthlyReviewReminder = v) }; vm.scheduleRebuild() }
        Note("Review reminders are silent and optional. Nothing is generated automatically.")
    }
}

// ================= Notifications settings =================
@Composable
fun NotificationSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = LocalAk.current.colors; val s by vm.settings.collectAsState(); val version by vm.version.collectAsState(); val repo = vm.repo; val context = LocalContext.current
    var qStart by remember { mutableStateOf(s.quietHoursStart) }; var qEnd by remember { mutableStateOf(s.quietHoursEnd) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> vm.postToast(if (granted) "Notification permission granted." else "Permission denied. Raad still works; you can enable it in Android settings later.") }
    fun set(block: (Settings) -> Settings) { vm.updateSettings(block) }
    val prefs = remember(version) { NotificationHelper.CHANNELS.associate { it.first to repo.notificationChannelEnabled(it.first) } }
    SettingsPage("Notifications", onBack) {
        if (Build.VERSION.SDK_INT >= 33) { AkCard(containerColor = c.surface2, borderColor = c.surface2) { Text("Android notification permission", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Note("Raad asks for POST_NOTIFICATIONS only when you enable a notification feature. If denied, it explains and links to settings without repeatedly prompting."); Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Request permission", { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, variant = "secondary", small = true, icon = "bell"); AkButton("Channel settings", { vm.expectExternalAction(); runCatching { context.startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)) } }, variant = "tertiary", small = true) } } ; Spacer(Modifier.height(10.dp)) }
        SubTitle("Channels", 0)
        NotificationHelper.CHANNELS.forEach { (id, label) ->
            val enabled = prefs[id] ?: true
            AkSwitchRow(label, when (id) { "prayer_reminders" -> "High importance · system default sound (never adhan) · vibration"; "prayer_countdown" -> "Low, silent, ongoing countdown to the next prayer"; "task_reminders" -> "Default · system sound · no vibration"; "backup_reminders" -> "Low · silent · after first verified backup"; else -> "Default importance · silent by default" }, enabled) { v -> repo.setNotificationChannelEnabled(id, v); vm.scheduleRebuild() }
        }
        Note("Android ultimately owns channel importance, sound and vibration; use Channel settings above to change them. The in-app switches decide whether Raad posts to that channel.")
        SubTitle("Quiet hours")
        AkSwitchRow("Enable quiet hours", "Default off. Suppresses optional reminders on enabled days and times. Do Not Disturb is always respected; Raad never requests notification-policy access.", s.quietHoursEnabled) { v -> set { it.copy(quietHoursEnabled = v) }; vm.scheduleRebuild() }
        if (s.quietHoursEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { AkTextField(qStart, { qStart = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, Modifier.weight(1f), label = "Start (HH:mm)", singleLine = true); AkTextField(qEnd, { qEnd = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, Modifier.weight(1f), label = "End (HH:mm)", singleLine = true); AkButton("Apply", { if (Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(qStart) && Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(qEnd)) { set { it.copy(quietHoursStart = qStart, quietHoursEnd = qEnd) }; vm.postToast("Quiet hours updated.") } else vm.postToast("Use HH:mm for both times.") }, variant = "secondary", small = true) }
            AkSwitchRow("Allow prayer alerts during quiet hours", "On by default. Optional reminders remain suppressed.", s.prayerAlertsInQuietHours) { v -> set { it.copy(prayerAlertsInQuietHours = v) }; vm.scheduleRebuild() }
        }
        SubTitle("Privacy & catch-up")
        AkSwitchRow("Notification privacy mode", "When on, notifications show only the title Raad reminder and the body Open Raad to view this reminder. Generic text is always used on lock-screen public versions, and journal content is never placed in notification text.", s.notificationPrivacy) { v -> set { it.copy(notificationPrivacy = v) }; vm.scheduleRebuild() }
        AkSwitchRow("Catch-up summary after device off", "On boot, expired reminders are grouped into one summary instead of a burst of stale alerts. Off discards expired catch-up alerts; current reminders still fire on time.", s.catchUpSummary) { v -> set { it.copy(catchUpSummary = v) } }
        SubTitle("Backup reminder")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(7, 30, 60, 90, 0).forEach { d -> AkChip(if (d == 0) "Off" else "Every $d days", selected = s.backupReminderDays == d, onClick = { set { it.copy(backupReminderDays = d) }; vm.scheduleRebuild() }) } }
        Note("Backup reminders begin after your first verified encrypted backup. Raad never silently deletes previous backups.")
        SubTitle("Precise alerts & battery")
        val exact = vm.scheduler.canExact()
        Text(if (exact) "Exact alarms are available. Prayer alerts use setExactAndAllowWhileIdle when enabled." else "Exact-alarm access is not granted. Prayer alerts fall back to setAndAllowWhileIdle and may arrive a few minutes late. Use the button below to grant precise access.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
        Spacer(Modifier.height(6.dp)); if (!exact) AkButton("Open precise alarm access", { vm.expectExternalAction(); runCatching { context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) } }, variant = "secondary", small = true, icon = "alarm-clock")
        Note("OEM battery optimisation can delay alerts. If reminders arrive late, allow unrestricted battery use for Raad in Android settings. Raad never claims guaranteed delivery and never bypasses Do Not Disturb.")
        AkButton("Open Android app settings", { vm.expectExternalAction(); runCatching { context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) } }, variant = "tertiary", small = true, icon = "smartphone")
    }
}

// ================= Security settings =================
@Composable
fun SecuritySettingsScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val c = LocalAk.current.colors; val s by vm.settings.collectAsState(); val version by vm.version.collectAsState()
    val context = LocalContext.current
    // MainActivity is a FragmentActivity; LocalActivity keeps the cast explicit and lint-clean.
    val activity = androidx.activity.compose.LocalActivity.current as? FragmentActivity
    val insp = remember(version) { vm.inspectSecurity() }
    var showDisableLock by remember { mutableStateOf(false) }; var disablePin by remember { mutableStateOf("") }; var disableErr by remember { mutableStateOf<String?>(null) }
    var showEnableLock by remember { mutableStateOf(false) }; var newPin by remember { mutableStateOf("") }; var newPin2 by remember { mutableStateOf("") }; var pinErr by remember { mutableStateOf<String?>(null) }
    var confirmRegen by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf<String?>(null) }
    val saveKeyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri -> vm.cancelExpectedExternalAction(); if (uri != null) showKey?.let { vm.security.saveTextToUri(uri, "Raad recovery key\n\n$it\n\nKeep this key private. Anyone with this key and access to your device's Raad data may be able to decrypt it. Raad does not store this key.") } }
    fun set(block: (Settings) -> Settings) { vm.updateSettings(block) }
    SettingsPage("Privacy & Security", onBack) {
        SubTitle("App Lock", 0)
        AkSwitchRow("App Lock", "Ask for your eight-digit passcode when Raad opens. Turning it off stores the database key in a device-bound Android Keystore envelope only: encryption still protects files at rest, but anyone using your unlocked phone can open Raad. Private entries then only hide until you tap Reveal.", s.appLockEnabled) { v -> if (v) { newPin = ""; newPin2 = ""; pinErr = null; showEnableLock = true } else { disablePin = ""; disableErr = null; showDisableLock = true } }
        if (!s.appLockEnabled) Note("App Lock is currently OFF. Anyone with your unlocked phone can open Raad. You can enable it at any time.")
        if (s.appLockEnabled) { AkButton("Change passcode", { onNavigate("security/passcode") }, variant = "secondary", icon = "key-round", small = true); Spacer(Modifier.height(8.dp)) }
        SubTitle("Biometric unlock")
        val bioAvail = remember { vm.security.biometricAvailable() }
        AkSwitchRow("Biometric unlock", when { !bioAvail -> "Not available: no strong biometric (fingerprint or face) is enrolled on this device. Class 2/weak biometrics are not accepted."; !s.appLockEnabled -> "Enable App Lock first. Biometric unlock uses a separate authentication-bound Android Keystore envelope."; insp.biometricEnvelopePresent && !insp.biometricEnabled -> "Biometric enrolment changed; Android invalidated the local key. Re-authenticate with your passcode to create a new biometric envelope."; s.biometricEnabled -> "Enabled with BIOMETRIC_STRONG. After a device restart your passcode is required first. Enrolment changes invalidate the biometric envelope; your passcode still works."; else -> "Uses a separate authentication-bound Keystore key. Raad never sees biometric templates." }, s.biometricEnabled && insp.biometricEnabled) { v ->
            if (!v) { vm.disableBiometric(); vm.postToast("Biometric unlock disabled. Your passcode still works.") }
            else if (!bioAvail || !s.appLockEnabled) vm.postToast(if (!s.appLockEnabled) "Enable App Lock first." else "No strong biometric is enrolled on this device.")
            else if (activity != null) vm.enableBiometric(activity) { ok -> vm.postToast(if (ok) "Biometric unlock enabled." else "Biometric setup was cancelled or failed.") }
            else vm.postToast("Biometric prompt is unavailable. Reopen Settings and try again.")
        }
        if (insp.biometricEnvelopePresent && s.appLockEnabled && !insp.biometricEnabled) { AkButton("Re-enable biometrics with passcode", { disablePin = ""; disableErr = null; showDisableLock = false; showEnableLock = false; if (activity != null) vm.enableBiometric(activity) { ok -> vm.postToast(if (ok) "Biometric envelope created again." else "Biometric setup was cancelled.") } }, variant = "secondary", small = true, icon = "fingerprint"); Spacer(Modifier.height(6.dp)) }
        Note("Device-credential fallback is OFF and is not offered in this build; only strong biometrics can unlock the biometric envelope. After a restart, the passcode is required before biometrics are offered again.")
        SubTitle("Lock triggers")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { listOf(0, 30, 60, 300, 900, 1800).forEach { sec -> AkChip(lockTimeoutLabel(sec).replace("After ", ""), selected = s.lockTimeoutSeconds == sec, onClick = { set { it.copy(lockTimeoutSeconds = sec) } }) } }
        AkSwitchRow("Lock when screen turns off", "Immediately lock Raad when the device screen turns off. Independent of the away timeout.", s.lockOnScreenOff) { v -> set { it.copy(lockOnScreenOff = v) } }
        Note("The away timer uses a monotonic clock while the process lives. If the app process is killed while unlocked, the next launch requires authentication according to the configured timeout; with “Immediately” (default) every return to the app requires your passcode.")
        SubTitle("Screenshots & recents")
        AkSwitchRow("Screenshot protection", "Applies FLAG_SECURE to every Raad screen, including the lock screen and private-entry views, and shows a neutral placeholder in the recents overview. Turning this off allows screenshots after a clear warning.", s.screenshotProtection) { v -> if (!v) vm.postToast("Warning: screenshots and screen recording are now allowed anywhere in Raad, including private entries while unlocked."); set { it.copy(screenshotProtection = v) } }
        Note("Private-entry access window: ${if (s.privateReauthMinutes == 0) "Every time" else "${s.privateReauthMinutes} minutes"}. Change it in Journal settings.")
        SubTitle("Recovery key")
        AkCard(containerColor = c.surface2, borderColor = c.surface2) {
            Row(verticalAlignment = Alignment.CenterVertically) { AkIcon(if (insp.recoveryPresent) "shield-check" else "shield-alert", null, if (insp.recoveryPresent) c.success else c.warning, 20.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(if (insp.recoveryPresent) "Recovery key envelope present" else "No recovery key generated", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text(if (insp.recoveryPresent) "The recovery key itself is never stored on this device. Only an independently encrypted envelope of the database key is kept." else "Without a recovery key, forgetting your passcode means your encrypted data cannot be recovered unless you restore an encrypted backup.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) } }
            Spacer(Modifier.height(8.dp)); AkButton(if (insp.recoveryPresent) "Regenerate recovery key" else "Generate recovery key", { if (!s.appLockEnabled) vm.postToast("Enable App Lock first; a recovery key protects the passcode envelope.") else if (insp.recoveryPresent) confirmRegen = true else { showKey = vm.regenerateRecoveryKey(); if (showKey == null) vm.postToast("Could not generate a recovery key.") } }, variant = "secondary", small = true, icon = "key-round", enabled = s.appLockEnabled)
        }
        Note("A recovery key is 13 groups of four Crockford Base32 characters plus a checksum group (256 random bits). It is shown once. It is a bearer secret with the same power as your data. Save it to paper or a file you control; copy is not automatic.")
        SubTitle("Status & guidance")
        AkButton("View security status", { onNavigate("security/status") }, variant = "secondary", icon = "shield", modifier = Modifier.fillMaxWidth())
        Note("Forgot passcode: there is no online reset. Use your recovery key from the lock screen to set a new passcode, or start fresh and restore an encrypted backup. If Android invalidates the local security key (for example after some biometric enrolment changes or device repairs), Raad shows a dedicated recovery screen and never retries the invalid key. Changing your passcode rewraps only the passcode envelope; your data is not re-encrypted and is preserved.")
    }
    if (showDisableLock) {
        androidx.compose.material3.AlertDialog(onDismissRequest = { showDisableLock = false }, containerColor = c.surface, shape = RoundedCornerShape(20.dp), title = { Text("Turn off App Lock?", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text) }, text = { Column { Text("Confirm your current passcode. The database key will be wrapped by a device-bound Keystore envelope only. Biometrics and the recovery key envelope are removed because there is no passcode to recover.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(10.dp)); AkTextField(disablePin, { disablePin = it.filter { ch -> ch.isDigit() }.take(8); disableErr = null }, label = "Current 8-digit passcode", singleLine = true, keyboardType = KeyboardType.NumberPassword, isError = disableErr != null, supportingText = disableErr) } }, confirmButton = { AkButton("Turn off App Lock", { if (vm.disableAppLock(disablePin)) { showDisableLock = false; disablePin = ""; vm.postToast("App Lock turned off.") } else { disableErr = "Incorrect passcode."; disablePin = "" } }, variant = "destructive", enabled = disablePin.length == 8) }, dismissButton = { AkButton("Cancel", { showDisableLock = false }, variant = "tertiary") })
    }
    if (showEnableLock) {
        androidx.compose.material3.AlertDialog(onDismissRequest = { showEnableLock = false }, containerColor = c.surface, shape = RoundedCornerShape(20.dp), title = { Text("Turn on App Lock", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text) }, text = { Column { Text("Choose an eight-digit passcode. Avoid repeated digits, 12345678 and 87654321. You can generate a recovery key afterwards in Security settings.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(8.dp)); AkTextField(newPin, { newPin = it.filter { ch -> ch.isDigit() }.take(8); pinErr = null }, label = "New 8-digit passcode", singleLine = true, keyboardType = KeyboardType.NumberPassword); Spacer(Modifier.height(8.dp)); AkTextField(newPin2, { newPin2 = it.filter { ch -> ch.isDigit() }.take(8); pinErr = null }, label = "Confirm passcode", singleLine = true, keyboardType = KeyboardType.NumberPassword, isError = pinErr != null, supportingText = pinErr) } }, confirmButton = { AkButton("Enable App Lock", { if (!SecurityManager.passcodeValid(newPin)) pinErr = "Choose a different eight-digit passcode." else if (newPin != newPin2) pinErr = "The passcodes did not match." else if (vm.enableAppLock(newPin)) { showEnableLock = false; vm.postToast("App Lock enabled. Generate a recovery key next.") } else pinErr = "Could not enable App Lock." }, enabled = newPin.length == 8 && newPin2.length == 8) }, dismissButton = { AkButton("Cancel", { showEnableLock = false }, variant = "tertiary") })
    }
    if (confirmRegen) ConfirmDialog("Generate a new recovery key?", "Your current recovery key will stop working immediately. The new key is shown once. Make sure you can save it before continuing.", { confirmRegen = false; showKey = vm.regenerateRecoveryKey(); if (showKey == null) vm.postToast("Could not generate a recovery key.") }, { confirmRegen = false }, confirmLabel = "Generate new key", destructive = true)
    showKey?.let { key -> RecoveryKeySheet(key, onSave = { vm.expectExternalAction(); saveKeyLauncher.launch("AKOS_Recovery_Key.txt") }, onDismiss = { showKey = null }) }
}

@Composable
fun RecoveryKeySheet(key: String, onSave: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalAk.current.colors
    AkSheet("Your recovery key (shown once)", onDismiss) {
        Text("Write this down or save it somewhere only you control. Raad does not store it and cannot show it again. Anyone with this key and access to your data may be able to decrypt it.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
        Spacer(Modifier.height(10.dp))
        val groups = key.split("-")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(10.dp)) { groups.chunked(4).forEach { row -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { g -> Text(g, modifier = Modifier.weight(1f).clip(RoundedCornerShape(7.dp)).background(c.surface).padding(vertical = 8.dp), style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily, letterSpacing = 1.1.sp, fontSize = 14.sp), color = c.text, textAlign = TextAlign.Center) } } }; Spacer(Modifier.height(4.dp)); Text("14 groups · last group is a checksum", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        Spacer(Modifier.height(10.dp)); Text("Need to confirm later? Test that your saved copy matches by checking three groups in Settings → Security after you close this sheet.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Save to file", onSave, variant = "secondary", icon = "download", small = true); AkButton("I have saved it", onDismiss, icon = "check", small = true) }
        Spacer(Modifier.height(6.dp)); Text("Saving to a file creates a plaintext file wherever you choose. Anyone who can read that file can use the key.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.error)
    }
}

@Composable
fun PasscodeChangeScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = LocalAk.current.colors
    var current by remember { mutableStateOf("") }; var next by remember { mutableStateOf("") }; var confirm by remember { mutableStateOf("") }; var err by remember { mutableStateOf<String?>(null) }
    SettingsPage("Change passcode", onBack) {
        Text("Changing your passcode re-wraps only the passcode envelope of the database key. Your data is not re-encrypted and is preserved. Enter your current passcode first, then choose and confirm a new eight-digit passcode.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
        Spacer(Modifier.height(14.dp))
        AkTextField(current, { current = it.filter { ch -> ch.isDigit() }.take(8); err = null }, label = "Current passcode", singleLine = true, keyboardType = KeyboardType.NumberPassword, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(8.dp)); AkTextField(next, { next = it.filter { ch -> ch.isDigit() }.take(8); err = null }, label = "New 8-digit passcode", singleLine = true, keyboardType = KeyboardType.NumberPassword, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(8.dp)); AkTextField(confirm, { confirm = it.filter { ch -> ch.isDigit() }.take(8); err = null }, label = "Confirm new passcode", singleLine = true, keyboardType = KeyboardType.NumberPassword, visualTransformation = PasswordVisualTransformation(), isError = err != null, supportingText = err)
        Note("Avoid repeated digits, 12345678 and 87654321. A predictable pattern may be rejected. The passcode is never stored or logged.")
        Spacer(Modifier.height(12.dp)); AkButton("Update passcode", { if (!SecurityManager.passcodeValid(next)) err = "Choose a different eight-digit passcode." else if (next != confirm) err = "The new passcodes did not match." else if (next == current) err = "Choose a passcode different from your current one." else if (vm.changePasscode(current, next)) { vm.postToast("Passcode updated."); onBack() } else err = "The current passcode was incorrect or the change failed." }, icon = "check", enabled = current.length == 8 && next.length == 8 && confirm.length == 8, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun SecurityStatusScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = LocalAk.current.colors; val s by vm.settings.collectAsState(); val version by vm.version.collectAsState(); val insp = remember(version) { vm.inspectSecurity() }
    val rows = listOf(
        "Database encryption" to "Active: SQLCipher encrypted database (WAL, foreign keys, secure_delete, synchronous=FULL)",
        "Key security level" to insp.keySecurityLevel,
        "Passcode key derivation" to "Argon2id, 64 MiB × 3 or fallback 32 MiB × 4 (benchmarked at setup; floor 32 MiB × 4), random 16-byte salt; legacy PBKDF2 envelopes upgrade at next unlock; wrapped by Android Keystore envelope P",
        "Active passcode profile" to insp.argon2Profile,
        "Backup key derivation" to "Argon2id: 128 MiB memory, 3 iterations, parallelism 1, 32-byte output; header limits enforced",
        "Biometric availability" to if (vm.security.biometricAvailable()) "Strong biometric enrolled and usable" else "No strong biometric available",
        "Biometric state" to when { !s.biometricEnabled -> "Off"; insp.biometricEnvelopePresent -> "Enabled: authentication-bound Keystore envelope B present"; else -> "Disabled (envelope cleared or invalidated)" },
        "Recovery key" to if (insp.recoveryPresent) "Present: independent envelope R; key not stored on device" else "Not generated",
        "Last verified backup" to if (s.lastBackupAt > 0) D.fmtMillis(s.lastBackupAt, "d MMM yyyy, HH:mm") else "None yet",
        "Lock timeout" to lockTimeoutLabel(s.lockTimeoutSeconds) + if (s.lockOnScreenOff) " · locks when screen turns off" else "",
        "App Lock" to if (s.appLockEnabled) "On" else "Off: device-bound envelope only",
        "Screenshot policy" to if (s.screenshotProtection) "FLAG_SECURE on (screenshots blocked, neutral recents placeholder)" else "Screenshots allowed (warning accepted by user)",
        "Exact-alarm access" to if (vm.scheduler.canExact()) "Available: prayer alerts use exact alarms" else "Not granted: prayer alerts may arrive a few minutes late",
        "Security file integrity" to if (insp.integrityOk) "HMAC-authenticated bootstrap file verified" else "FAILED: use recovery key or restore a backup",
        "Bootstrap file location" to "App-private noBackupFilesDir (excluded from Android backup and device transfer)",
        "Exported components" to "Launcher, share intake, widgets, Quick Settings tile, system receivers only; everything else non-exported",
        "Network permission" to "Not declared: android.permission.INTERNET is absent from the release manifest",
    )
    SettingsPage("Security status", onBack, "Read-only · never exposes secrets") {
        AkCard(containerColor = c.surface2, borderColor = c.surface2) { Row(verticalAlignment = Alignment.CenterVertically) { AkIcon(if (insp.integrityOk) "shield-check" else "shield-alert", null, if (insp.integrityOk) c.success else c.error, 24.dp); Spacer(Modifier.width(10.dp)); Column { Text(if (insp.integrityOk) "Security checks available" else "Security file integrity failed", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text("This page never shows keys, passcodes, recovery keys or database contents.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) } } }
        Spacer(Modifier.height(10.dp))
        AkCard { rows.forEachIndexed { i, (k, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) { Text(k, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, modifier = Modifier.width(132.dp)); Text(v, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = c.text, modifier = Modifier.weight(1f)) }; if (i < rows.lastIndex) AkDivider() } }
        Spacer(Modifier.height(10.dp)); Note("Known limits: Raad does not protect against a rooted or compromised OS, a malicious accessibility service, a sophisticated forensic lab, a person who knows your passcode and has physical access, or rollback of app-private files by an attacker with root-equivalent control. Private entries are UI-gated, not a separate vault.")
    }
}

@Composable
fun IntegrationSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = LocalAk.current.colors; val s by vm.settings.collectAsState()
    SettingsPage("Widgets & integrations", onBack) {
        SubTitle("Home-screen widgets", 0)
        Note("Three widgets: Daily Overview (4×2, resizable up to 4×3), Prayer (4×2, up to 4×4) and Quick Capture (4×1, up to 4×2). Long-press your home screen → Widgets → Raad. Widgets read an aggregate snapshot only: they never open the database and never show journal text, private task titles, prayer notes or private content.")
        Text("Widget privacy", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("always" to "Always show", "hide_when_locked" to "Hide details while locked (default)", "never" to "Never show details").forEach { (k, label) -> AkChip(label, selected = s.widgetPrivacy == k, onClick = { vm.updateSettings { it.copy(widgetPrivacy = k) }; vm.scheduleRebuild() }) } }
        Note("When hiding, Daily Overview shows the date and “Raad · Locked”; the Prayer widget shows only the next prayer name/time and countdown; Quick Capture keeps its buttons. Snapshot refresh happens on data changes, prayer boundaries and midnight, every 30 minutes, and on boot. All widget actions route through the lock gate.")
        SubTitle("Quick Settings tile")
        Note("Android Quick Settings → Edit tiles → drag “Raad Capture” into your active tiles. Tap opens fragment capture through the lock gate; long-press opens Raad. No network.")
        SubTitle("Launcher shortcuts")
        Note("Long-press the Raad app icon for three static shortcuts: New fragment, New task and Today's journal entry. Each passes through the lock gate. There are no dynamic shortcuts and no pinned-shortcut content from your records.")
        SubTitle("Share intake")
        Note("Raad appears in Android's share sheet for plain text, Markdown, other safe text, JPEG, PNG, WebP and PDF. Shared content passes through the lock gate and a review screen; nothing is auto-published. Executables, archives, HTML, audio, video and unknown types are rejected.")
    }
}

@Composable
fun AccessibilitySettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsState()
    fun set(block: (Settings) -> Settings) { vm.updateSettings(block) }
    SettingsPage("Accessibility", onBack) {
        SubTitle("Motion & contrast", 0)
        AkSwitchRow("Reduce motion", "Disables ambient loops, parallax, large scale changes and particle effects. Short fade/state feedback remains. Android animator scale 0 is always respected.", s.reducedMotion) { v -> set { it.copy(reducedMotion = v) } }
        AkSwitchRow("High contrast", "Strengthens text contrast, adds borders to heatmap cells and shape/pattern cues so status never relies on colour alone.", s.highContrast) { v -> set { it.copy(highContrast = v) } }
        AkSwitchRow("Haptic feedback", "Optional gentle haptics for key actions. Haptics are never the sole indication of anything.", s.haptics) { v -> set { it.copy(haptics = v) } }
        SubTitle("TalkBack, Switch Access & keyboard")
        Note("Every icon-only control has a meaningful description and a 48dp touch target. Dialog focus is managed by Compose and restored on dismissal. Heatmap cells are grouped into week columns with date-range and activity summaries; the day sheet lists activity as text. Charts have text summaries and table alternatives. Reorder controls use Move up/down/top/bottom buttons instead of drag-only gestures. Every swipe alternative has a visible button.")
        SubTitle("Text size")
        Note("Android Settings → Display → Font size scales Raad text up to 200%; layouts scroll rather than clip. Journal reading size is separately adjustable in Appearance (currently ${'$'}{s.journalFontSize}sp). Large text may require scrolling on small screens: no essential control is clipped.")
        SubTitle("Heatmap navigation")
        Note("The heatmap is visual; the selected-day sheet and the weekly bar table in Progress and Prayer history provide list/table alternatives for screen-reader and keyboard users.")
    }
}

// ================= Backup & storage =================
@Composable
fun BackupSettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = LocalAk.current.colors
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsState(); val version by vm.version.collectAsState(); val repo = vm.repo
    var mode by remember { mutableStateOf("MAIN") }
    var password by remember { mutableStateOf("") }; var password2 by remember { mutableStateOf("") }
    var excludeDrafts by remember { mutableStateOf(false) }; var redactCoords by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }; var message by remember { mutableStateOf<String?>(null) }; var error by remember { mutableStateOf<String?>(null) }
    var plainIncludePrivate by remember { mutableStateOf(false) }; var plainIncludeCoords by remember { mutableStateOf(false) }; var plainWarningAccepted by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }; var restorePassword by remember { mutableStateOf("") }
    var payload by remember { mutableStateOf<BackupPayload?>(null) }
    var mergePlan by remember { mutableStateOf<BackupManager.MergePlan?>(null) }
    var decisions by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var confirmReplace by remember { mutableStateOf(false) }
    var confirmReplaceNoSafety by remember { mutableStateOf(false) }
    var importTab by remember { mutableStateOf("MARKDOWN") }
    var mdItems by remember { mutableStateOf<List<BackupManager.ImportItem>>(emptyList()) }; var jsonRoot by remember { mutableStateOf<JSONObject?>(null) }; var jsonCount by remember { mutableStateOf(0) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var confirmClearTrash by remember { mutableStateOf(false) }
    var confirmEraseRefs by remember { mutableStateOf(false) }
    var confirmWipeReauth by remember { mutableStateOf(false) }; var wipeText by remember { mutableStateOf("") }
    val strength = remember(password) { PasswordStrength.estimate(password) }
    val backupName = remember { BackupManager.defaultBackupName() }

    val createBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        vm.cancelExpectedExternalAction()
        if (uri != null) {
            error = null; message = null; busy = true
            scope.launch {
                val res = withContext(Dispatchers.Default) { runCatching { BackupManager.exportBackup(context, repo, uri, password, excludeDrafts, redactCoords) } }
                busy = false
                res.onSuccess { message = "Encrypted backup created and verified. Store it somewhere safe; the backup password cannot be recovered."; password = ""; password2 = ""; vm.refresh(); vm.scheduleRebuild() }.onFailure { error = it.message ?: "The backup could not be created." }
            }
        }
    }
    val restoreOpenLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vm.cancelExpectedExternalAction()
        if (uri != null) { restoreUri = uri; restorePassword = ""; error = null; message = null; mode = "RESTORE_PASSWORD" }
    }
    val plainJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        vm.cancelExpectedExternalAction()
        if (uri != null) { error = null; message = null; busy = true; scope.launch {
            val res = withContext(Dispatchers.Default) { runCatching { val obj = BackupManager.buildJsonV1(repo, plainIncludePrivate, plainIncludeCoords); if (!BackupManager.writeText(context, uri, obj.toString(2))) error("The file could not be written.") } }
            busy = false
            res.onSuccess { message = "Plaintext JSON v1 export written. This file is NOT encrypted." }.onFailure { android.util.Log.e("AKOS", "Plaintext JSON export failed", it); error = "Unable to write the JSON export: ${it.message ?: it.javaClass.simpleName}" }
        } }
    }
    val plainZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        vm.cancelExpectedExternalAction()
        if (uri != null) { error = null; message = null; busy = true; scope.launch {
            val res = withContext(Dispatchers.Default) { runCatching { if (!BackupManager.exportCsvZip(context, repo, uri, plainIncludePrivate)) error("The file could not be written.") } }
            busy = false
            res.onSuccess { message = "Plaintext CSV archive written. This file is NOT encrypted." }.onFailure { android.util.Log.e("AKOS", "Plaintext CSV export failed", it); error = "Unable to write the CSV export: ${it.message ?: it.javaClass.simpleName}" }
        } }
    }
    val plainMdLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        vm.cancelExpectedExternalAction()
        if (uri != null) { error = null; message = null; busy = true; scope.launch {
            val res = withContext(Dispatchers.Default) { runCatching { if (!BackupManager.exportMarkdownZip(context, repo, uri, plainIncludePrivate)) error("The file could not be written.") } }
            busy = false
            res.onSuccess { message = "Plaintext Markdown journal archive written. This file is NOT encrypted." }.onFailure { android.util.Log.e("AKOS", "Plaintext Markdown export failed", it); error = "Unable to write the Markdown export: ${it.message ?: it.javaClass.simpleName}" }
        } }
    }
    val mdPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.cancelExpectedExternalAction()
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        if (uris.size > 500) { error = "At most 500 files can be imported at once."; return@rememberLauncherForActivityResult }
        scope.launch { val items = withContext(Dispatchers.IO) { runCatching { BackupManager.parseMarkdownImport(context, repo, uris) }.getOrDefault(emptyList()) }; mdItems = items; importMessage = if (items.isEmpty()) "No readable Markdown or text files were found." else "Preview: ${items.size} files. Files over 5 MiB are skipped." }
    }
    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vm.cancelExpectedExternalAction()
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: error("Could not read file."); val root = JSONObject(text); if (root.optString("format") != "Raad JSON v1") error("This is not a Raad JSON v1 export."); val recs = root.optJSONArray("records") ?: error("The JSON export has no records."); if (recs.length() > 100_000) error("JSON export has too many records."); root } }
            res.onSuccess { jsonRoot = it; jsonCount = it.optJSONArray("records")?.length() ?: 0; importMessage = "Preview: $jsonCount records in this JSON v1 export. Existing IDs are skipped; unknown record types go to a quarantine report."; error = null }.onFailure { error = it.message ?: "Invalid JSON file." }
        }
    }
    fun set(block: (Settings) -> Settings) { vm.updateSettings(block) }

    AkScaffold("Backup & storage", onBack) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (message != null) { AkCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), containerColor = c.success.copy(alpha = 0.14f), borderColor = c.success) { Text(message!!, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text) } }
            if (error != null) { AkCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), containerColor = c.error.copy(alpha = 0.12f), borderColor = c.error) { Text(error!!, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text) } }
            when (mode) {
                "MAIN" -> {
                    AkCard(containerColor = c.surface2, borderColor = c.surface2) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(40.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("shield-check", null, c.accentText, 20.dp) }; Spacer(Modifier.width(10.dp)); Column { Text("Last verified backup", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text2); Text(if (s.lastBackupAt > 0) D.fmtMillis(s.lastBackupAt, "d MMM yyyy, HH:mm") else "No verified backup yet", style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text) } }
                        Spacer(Modifier.height(8.dp)); Text("Storage used by Raad: ${formatBytes(repo.storageUsageBytes())} · Trash items: ${repo.trashItems().size}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2)
                    }
                    Spacer(Modifier.height(10.dp))
                    AkButton("Create encrypted backup (.akos)", { error = null; message = null; mode = "CREATE" }, icon = "lock-keyhole", modifier = Modifier.fillMaxWidth())
                    Note("Canonical, full-fidelity, password-protected backup of the database and encrypted attachments. Recommended before changing phones or making large changes.")
                    Spacer(Modifier.height(8.dp)); AkButton("Restore from encrypted backup", { vm.expectExternalAction(); restoreOpenLauncher.launch(arrayOf("*/*")) }, icon = "archive-restore", variant = "secondary", modifier = Modifier.fillMaxWidth())
                    Note("Choose an .akos file, enter its backup password, then review the restore summary and choose Replace or Merge. A failed import leaves current data untouched.")
                    SubTitle("Plaintext exports")
                    Note("Warning: these files are NOT encrypted. Anyone with access to their destination may be able to read them. The encrypted backup above is the recommended option.")
                    AkSwitchRow("Include private entries in plaintext exports", "Excluded by default. Only include after re-authenticating if you truly need them in plaintext.", plainIncludePrivate) { v -> plainIncludePrivate = v }
                    AkSwitchRow("Include coordinates in plaintext exports", "Location labels are exported only when chosen; no coordinates are included unless this is on.", plainIncludeCoords) { v -> plainIncludeCoords = v }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("JSON v1", { vm.expectExternalAction(); plainJsonLauncher.launch("AKOS_Export_${D.today()}.json") }, variant = "secondary", small = true, icon = "file-json"); AkButton("CSV archive", { vm.expectExternalAction(); plainZipLauncher.launch("AKOS_CSV_${D.today()}.zip") }, variant = "secondary", small = true, icon = "file-archive"); AkButton("Markdown journal", { vm.expectExternalAction(); plainMdLauncher.launch("AKOS_Journal_${D.today()}.zip") }, variant = "secondary", small = true, icon = "notebook-pen") }
                    Note("JSON v1 and CSV include tasks, projects, habits, routines, goals, prayer records, voluntary prayers, qada and reviews; Markdown exports journal entries with YAML front matter. Every export carries schema version and timestamp.")
                    SubTitle("Import")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Markdown / plain text", selected = importTab == "MARKDOWN", onClick = { importTab = "MARKDOWN" }); AkChip("Raad JSON v1", selected = importTab == "JSON", onClick = { importTab = "JSON" }) }
                    Spacer(Modifier.height(6.dp)); if (importTab == "MARKDOWN") { AkButton("Choose Markdown / text files", { vm.expectExternalAction(); mdPicker.launch(arrayOf("text/*", "application/octet-stream")) }, variant = "secondary", icon = "upload", small = true) } else { AkButton("Choose Raad JSON v1 file", { vm.expectExternalAction(); jsonPicker.launch(arrayOf("application/json", "text/plain", "*/*")) }, variant = "secondary", icon = "upload", small = true) }
                    Note("Markdown/text: up to 500 files, 5 MiB each. Files with Raad YAML front matter map to entries; files without it become Daily Journals titled by filename. Duplicates are detected by id or title + created date. Nothing is created until you confirm in the preview below.")
                    if (importMessage != null) { Spacer(Modifier.height(8.dp)); Text(importMessage!!, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.accentText) }
                    if (mdItems.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp)); Text("Markdown import preview", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
                        mdItems.forEachIndexed { idx, item -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(10.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) { AkChip(if (item.include) "Include" else "Skip", selected = item.include, onClick = { mdItems = mdItems.toMutableList().also { it[idx] = item.copy(include = !item.include) } }); Spacer(Modifier.width(6.dp)); Column(Modifier.weight(1f)) { Text(item.title, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("${item.fileName} · ${D.fmt(item.localDate)}" + (if (item.duplicate) " · duplicate" else "") + (if (item.tags.isNotEmpty()) " · tags: ${item.tags.joinToString(", ")}" else "") + (if (item.unknownKeys.isNotEmpty()) " · ignored keys: ${item.unknownKeys.joinToString(", ")}" else ""), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = if (item.duplicate) c.warning else c.text2) } } }
                        Spacer(Modifier.height(8.dp)); AkButton("Import ${mdItems.count { it.include }} items", { busy = true; scope.launch { val n = withContext(Dispatchers.Default) { BackupManager.commitMarkdownImport(repo, mdItems) }; mdItems = emptyList(); importMessage = "Imported $n ${if (n == 1) "entry" else "entries"}. One IMPORT summary event was recorded; original timestamps were preserved."; busy = false; vm.refreshAndSchedule() } }, icon = "check", enabled = !busy && mdItems.any { it.include })
                    }
                    if (jsonRoot != null) { Spacer(Modifier.height(8.dp)); AkButton("Import $jsonCount JSON records", { val root = jsonRoot ?: return@AkButton; busy = true; scope.launch { val (n, quarantine) = withContext(Dispatchers.Default) { importJsonV1(repo, root) }; jsonRoot = null; importMessage = "Imported $n records." + if (quarantine.isNotEmpty()) " Quarantine report: ${quarantine.joinToString(", ")}" else " No unknown record types."; busy = false; vm.refreshAndSchedule() } }, icon = "check", enabled = !busy) ; Spacer(Modifier.height(4.dp)); AkButton("Cancel JSON preview", { jsonRoot = null; importMessage = null }, variant = "tertiary", small = true) }
                    SubTitle("Backup reminder")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(7, 30, 60, 90, 0).forEach { d -> AkChip(if (d == 0) "Off" else "Every $d days", selected = s.backupReminderDays == d, onClick = { set { it.copy(backupReminderDays = d) }; vm.scheduleRebuild() }) } }
                    SubTitle("Storage & cleanup")
                    AkButton("Clear Trash (${repo.trashItems().size})", { confirmClearTrash = true }, variant = "secondary", small = true, icon = "trash-2", enabled = repo.trashItems().isNotEmpty()); Spacer(Modifier.height(6.dp))
                    AkButton("Erase activity references", { confirmEraseRefs = true }, variant = "secondary", small = true, icon = "history"); Note("Removes details of permanently deleted sources and clears previous/new state summaries from activity events. Progress history may change; append-only counts and timestamps remain. Use only when you understand the effect.")
                    Spacer(Modifier.height(8.dp)); AkButton("Delete all application data", { confirmWipeReauth = true }, variant = "destructive", icon = "trash-2", modifier = Modifier.fillMaxWidth())
                    Note("Removes the database, attachments, keys, bootstrap file, caches and preferences, then returns to first launch. Create an encrypted backup first: this cannot be undone. Exported copies are unaffected.")
                }
                "CREATE" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) { AkIconButton("arrow-left", "Back", { mode = "MAIN"; error = null }); Spacer(Modifier.width(4.dp)); Text("Create encrypted backup", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text) }
                    Spacer(Modifier.height(8.dp)); Text("Default file: $backupName. Backup password rules: at least 12 characters, not equal to your app passcode, and rated Strong (3 of 4) or Very strong. Four unrelated random words make an excellent passphrase. There is no password hint and no password recovery.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                    Spacer(Modifier.height(10.dp)); AkTextField(password, { password = it.take(256) }, label = "Backup password", singleLine = true, keyboardType = KeyboardType.Password, visualTransformation = PasswordVisualTransformation(), supportingText = "Strength: ${strength.label} (${strength.score}/4). ${strength.feedback}")
                    Spacer(Modifier.height(2.dp)); LinearBar(strength.score / 4f, when (strength.score) { 4 -> c.success; 3 -> c.success; 2 -> c.warning; else -> c.error })
                    Spacer(Modifier.height(8.dp)); AkTextField(password2, { password2 = it.take(256) }, label = "Confirm backup password", singleLine = true, keyboardType = KeyboardType.Password, visualTransformation = PasswordVisualTransformation(), isError = password2.isNotBlank() && password2 != password, supportingText = if (password2.isNotBlank() && password2 != password) "Passwords do not match." else null)
                    Spacer(Modifier.height(6.dp)); AkSwitchRow("Exclude drafts", "Drafts are included in encrypted backups by default. Exclude them if you prefer.", excludeDrafts) { excludeDrafts = it }
                    AkSwitchRow("Redact coordinates (privacy-redacted backup)", "Omits coordinates from location profiles while keeping names and time zones. Prayer timetable snapshots keep their stored coordinates.", redactCoords) { redactCoords = it }
                    val pwMismatch = password2 != password || password2.isBlank(); val weak = strength.score < 3; val sameAsPin = password.length == 8 && password.all { it.isDigit() }
                    if (sameAsPin) { Spacer(Modifier.height(4.dp)); Text("The backup password must not equal your app passcode or be an 8-digit code.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.error) }
                    Spacer(Modifier.height(8.dp)); Text("Encryption: Argon2id (128 MiB, 3 iterations, parallelism 1, 16-byte random salt) → AES-256-GCM over gzip-compressed database payload and encrypted attachments. On import, headers requesting more than 512 MiB or 10 iterations are rejected.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(10.dp)); AkButton(if (busy) "Creating and verifying…" else "Choose destination & create", { error = null; if (password != password2) error = "The backup passwords do not match." else if (weak) error = "Choose a stronger backup password. ${strength.feedback}" else if (sameAsPin) error = "The backup password must be independent of your app passcode." else { vm.expectExternalAction(); createBackupLauncher.launch(backupName) } }, icon = "lock-keyhole", enabled = !busy && password.isNotBlank() && password2.isNotBlank(), modifier = Modifier.fillMaxWidth())
                    Note("After writing, Raad reopens the file and verifies its header, authentication, byte length and payload before reporting success. Only a verified backup updates the last verified backup date and unlocks the “First Backup Verified” achievement.")
                }
                "RESTORE_PASSWORD" -> {
                    Row(verticalAlignment = Alignment.CenterVertically) { AkIconButton("arrow-left", "Back", { mode = "MAIN"; error = null }); Spacer(Modifier.width(4.dp)); Text("Restore encrypted backup", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text) }
                    Spacer(Modifier.height(8.dp)); Text("Enter the backup password you set when this .akos file was created. This is independent of your current app passcode and is not stored anywhere in Raad. If you do not know it, the backup cannot be decrypted.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                    Spacer(Modifier.height(10.dp)); AkTextField(restorePassword, { restorePassword = it.take(256) }, label = "Backup password", singleLine = true, keyboardType = KeyboardType.Password, visualTransformation = PasswordVisualTransformation())
                    Spacer(Modifier.height(10.dp)); AkButton(if (busy) "Decrypting…" else "Decrypt & inspect", { val uri = restoreUri ?: return@AkButton; if (restorePassword.isBlank()) { error = "Enter the backup password."; return@AkButton }; error = null; busy = true; scope.launch { val res = withContext(Dispatchers.Default) { runCatching { BackupManager.readBackup(context, uri, restorePassword) } }; busy = false; res.onSuccess { payload = it; mode = "RESTORE_SUMMARY" }.onFailure { error = it.message ?: "This backup could not be read." } } }, icon = "lock-open", enabled = !busy, modifier = Modifier.fillMaxWidth())
                    Note("Parsing limits: archive ≤ 2 GiB, ≤ 100,000 records, ≤ 1,000 attachments, strict length and format validation, sanitised table names. A new-format backup is refused with a clear message. A failed import leaves your current database untouched.")
                }
                "RESTORE_SUMMARY" -> {
                    val p = payload
                    Row(verticalAlignment = Alignment.CenterVertically) { AkIconButton("arrow-left", "Cancel restore", { payload = null; restorePassword = ""; mergePlan = null; mode = "MAIN"; error = null }); Spacer(Modifier.width(4.dp)); Text("Restore summary", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text) }
                    if (p != null) {
                        Spacer(Modifier.height(8.dp)); AkCard {
                            Text("Backup verified and decrypted", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.success); Spacer(Modifier.height(4.dp))
                            LabelValue("Created", if (p.createdAt > 0) D.fmtMillis(p.createdAt, "d MMM yyyy, HH:mm") else "unknown"); LabelValue("App version", p.appVersion.ifBlank { "unknown" }); LabelValue("KDF header", "Argon2id · ${p.header.memoryKiB / 1024} MiB · ${p.header.iterations} iterations · parallelism ${p.header.parallelism}"); LabelValue("Tables", p.tables.length().toString()); LabelValue("Attachments", "${p.attachments.length()} encrypted files")
                            val total = (p.tables.keys().asSequence().sumOf { p.tables.optJSONArray(it)?.length() ?: 0 })
                            LabelValue("Records", total.toString()); LabelValue("Contains settings & keys?", "The backup contains records and settings; local Keystore keys never leave the device.")
                        }
                        Spacer(Modifier.height(8.dp)); Text("Replace this device's data", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Note("Deletes all current Raad records and attachments and replaces them with the backup, then rebuilds search, recomputes caches, re-arms reminders and writes a RESTORE event. Before replacing, Raad saves an encrypted safety backup of the current data inside the app (backup password you entered; three newest copies kept). If that copy cannot be created, you are asked explicitly before anything is deleted.")
                        Spacer(Modifier.height(6.dp)); AkButton("Replace this device's data…", { confirmReplace = true }, variant = "destructive", icon = "archive-restore", modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp)); Text("Merge instead", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Note("Merge keeps local records and adds backup records. Records with the same stable UUID but different content are listed as conflicts for you to resolve: Keep mine, Keep backup's or Keep both. Nothing is applied until you confirm.")
                        Spacer(Modifier.height(6.dp)); AkButton("Review merge…", { busy = true; error = null; scope.launch { val res = withContext(Dispatchers.Default) { runCatching { val plan = BackupManager.buildMergePlan(repo, p); plan } }; busy = false; res.onSuccess { mergePlan = it; decisions = it.conflicts.associate { c0 -> c0.key to if (c0.kind == "DELETED_HERE") "SKIP" else "MINE" }; mode = "MERGE_REVIEW" }.onFailure { error = it.message ?: "Merge could not be prepared." } } }, icon = "layers", enabled = !busy, modifier = Modifier.fillMaxWidth())
                    }
                }
                "MERGE_REVIEW" -> {
                    val p = payload; val plan = mergePlan
                    Row(verticalAlignment = Alignment.CenterVertically) { AkIconButton("arrow-left", "Cancel merge", { mode = "RESTORE_SUMMARY"; error = null }); Spacer(Modifier.width(4.dp)); Column { Text("Merge review", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text); if (plan != null) Text(plan.summary, style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.accentText) } }
                    if (p != null && plan != null) {
                        Spacer(Modifier.height(8.dp)); Text("Nothing has been applied yet. New records (${plan.newRows.size}) and identical records (${plan.identical}) are handled automatically. Resolve each conflict below, then apply the merge. “Keep both” gives the backup copy a new UUID and appends “(restored copy)” to its title where applicable. Deleted-here conflicts default to Skip and offer Restore.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                        Spacer(Modifier.height(8.dp)); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { AkChip("Keep newer for all", onClick = { decisions = plan.conflicts.associate { c0 -> c0.key to when (c0.kind) { "DELETED_HERE" -> "SKIP"; else -> if (c0.backup.optLong("updated_at_utc") > c0.local.optLong("updated_at_utc")) "BACKUP" else "MINE" } } }); AkChip("Keep mine for all", onClick = { decisions = plan.conflicts.associate { it.key to if (it.kind == "DELETED_HERE") "SKIP" else "MINE" } }); AkChip("Keep backup's for all", onClick = { decisions = plan.conflicts.associate { it.key to if (it.kind == "DELETED_HERE") "RESTORE" else "BACKUP" } }) }
                        Spacer(Modifier.height(8.dp))
                        if (plan.conflicts.isEmpty()) AkCard { Text("No conflicts", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.success); Note("All backup records are either new or identical to local records. Applying merge will add the new records and event history without overwriting anything.") }
                        plan.conflicts.groupBy { it.typeLabel }.forEach { (label, list) ->
                            Spacer(Modifier.height(8.dp)); SectionTitle("$label (${list.size})")
                            list.forEach { cf ->
                                val d = decisions[cf.key] ?: if (cf.kind == "DELETED_HERE") "SKIP" else "MINE"
                                AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), contentPadding = PaddingValues(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(cf.title, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(if (cf.kind == "DELETED_HERE") "Deleted here: backup still contains this record" else "Same UUID, different content · local updated ${D.fmtMillis(cf.local.optLong("updated_at_utc"), "d MMM yyyy HH:mm")} · backup updated ${D.fmtMillis(cf.backup.optLong("updated_at_utc"), "d MMM yyyy HH:mm")}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = if (cf.kind == "DELETED_HERE") c.warning else c.text2) } }
                                    Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { if (cf.kind == "DELETED_HERE") { AkChip("Skip (keep deleted)", selected = d == "SKIP", onClick = { decisions = decisions + (cf.key to "SKIP") }); AkChip("Restore from backup", selected = d == "RESTORE", onClick = { decisions = decisions + (cf.key to "RESTORE") }) } else { AkChip("Keep mine", selected = d == "MINE", onClick = { decisions = decisions + (cf.key to "MINE") }); AkChip("Keep backup's", selected = d == "BACKUP", onClick = { decisions = decisions + (cf.key to "BACKUP") }); if (BackupManager.pkFor(cf.table) == listOf("id")) AkChip("Keep both", selected = d == "BOTH", onClick = { decisions = decisions + (cf.key to "BOTH") }) } }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp)); AkButton(if (busy) "Applying merge…" else "Apply merge (${plan.newRows.size} new, ${plan.conflicts.size} conflicts)", { error = null; busy = true; scope.launch { val res = withContext(Dispatchers.Default) { runCatching { BackupManager.applyMerge(repo, p, plan, decisions) } }; busy = false; res.onSuccess { n -> message = "Merge complete: $n records applied. Conflicts resolved as chosen; nothing was overwritten silently."; payload = null; mergePlan = null; mode = "MAIN"; vm.reconcileSecuritySettingsAfterRestore(); vm.scheduleRebuild() }.onFailure { error = it.message ?: "Merge failed and was rolled back." } } }, icon = "layers", enabled = !busy, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp)); AkButton("Cancel merge", { mergePlan = null; mode = "RESTORE_SUMMARY" }, variant = "tertiary")
                    }
                }
            }
        }
    }
    if (confirmReplace && payload != null) {
        val p = payload!!
        ConfirmDialog("Replace this device's data?", "All current Raad records, settings and attachments on this device will be deleted and replaced by the backup. Records created since the backup will be lost. First Raad creates an encrypted safety backup of your current data inside the app, using the backup password you entered; it is kept alongside the three newest safety copies. Then the replace runs in one transaction, and Raad rebuilds search, recomputes caches, re-arms reminders and writes a RESTORE event.", {
            confirmReplace = false; busy = true; error = null
            scope.launch {
                val safety = withContext(Dispatchers.Default) { runCatching { BackupManager.createSafetyBackup(context, repo, restorePassword) }.getOrNull() }
                if (safety == null) { busy = false; confirmReplaceNoSafety = true; return@launch }
                val res = withContext(Dispatchers.Default) { runCatching { BackupManager.replaceAll(repo, p) } }
                busy = false
                res.onSuccess { message = "Restore complete. A safety backup of your previous data was saved inside the app as $safety. Search, caches and reminders have been rebuilt from the restored records."; payload = null; restorePassword = ""; mode = "MAIN"; vm.reconcileSecuritySettingsAfterRestore(); vm.scheduleRebuild() }
                    .onFailure { error = it.message ?: "Restore failed. Current data was not replaced." }
            }
        }, { confirmReplace = false }, confirmLabel = "Create safety backup and replace", destructive = true)
    }
    if (confirmReplaceNoSafety && payload != null) {
        val p = payload!!
        ConfirmDialog("Proceed without a safety backup?", "Raad could not create and verify an encrypted safety copy of your current data. Storage may be full, or the database check failed. If you replace now, the current data is deleted with no in-app copy. You can cancel, free some space and try again.", {
            confirmReplaceNoSafety = false; busy = true; error = null
            scope.launch {
                val res = withContext(Dispatchers.Default) { runCatching { BackupManager.replaceAll(repo, p) } }
                busy = false
                res.onSuccess { message = "Restore complete. Search, caches and reminders have been rebuilt from the restored records. No safety backup was created."; payload = null; restorePassword = ""; mode = "MAIN"; vm.reconcileSecuritySettingsAfterRestore(); vm.scheduleRebuild() }
                    .onFailure { error = it.message ?: "Restore failed. Current data was not replaced." }
            }
        }, { confirmReplaceNoSafety = false }, confirmLabel = "Proceed without safety backup", destructive = true)
    }
    if (confirmClearTrash) ReauthDialog(vm, "Empty Trash?", "All items in Trash and their dependent data and encrypted attachments will be permanently removed. Tombstones are kept for safe merging. Exported copies are unaffected.", "Empty Trash", true, { repo.emptyTrash(); vm.refresh(); message = "Trash emptied."; vm.refresh() }, { confirmClearTrash = false })
    if (confirmEraseRefs) ReauthDialog(vm, "Erase activity references?", "This is a privacy operation, not routine cleanup. It erases details of permanently deleted sources and clears previous/new state summaries from activity events. Append-only counts and timestamps remain, but progress history may change. Activity events cannot be restored except from an older backup.", "Erase references", true, { repo.db.exec("UPDATE activity_events SET source_id = '[erased]', origin_id = NULL, previous_state_json = NULL, new_state_json = NULL WHERE source_id NOT IN (SELECT id FROM journal_entries UNION SELECT id FROM fragments UNION SELECT id FROM tasks UNION SELECT id FROM projects UNION SELECT id FROM habits UNION SELECT id FROM routines UNION SELECT id FROM goals)"); vm.refresh(); vm.postToast("Erased references of permanently deleted sources.") }, { confirmEraseRefs = false })
    if (confirmWipeReauth) ReauthDialog(vm, "Delete all application data?", "This permanently removes the encrypted database, attachments, keys, bootstrap file, caches, schedules and preferences from Raad, then returns to first launch. Create an encrypted backup first if you may want your data later. This cannot be undone.", "Continue to typed confirmation", true, { wipeText = ""; confirmWipeReauth = false; mode = "WIPE_CONFIRM" }, { confirmWipeReauth = false })
    if (mode == "WIPE_CONFIRM") ConfirmDialog("Type DELETE to erase everything", "This is the final confirmation. All Raad data, keys and backups stored inside the app will be removed. Exported files outside the app are unaffected. Flash storage cannot guarantee forensic erasure.", { vm.wipeAllData() }, { mode = "MAIN" }, confirmLabel = "Delete everything", destructive = true, requireTyped = "DELETE")
}

@Composable
private fun LinearBar(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(c.surface2)) { Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(50)).background(color)) }
}

private fun formatBytes(b: Long): String = when { b >= 1L shl 30 -> "%.2f GiB".format(b / (1L shl 30).toDouble()); b >= 1L shl 20 -> "%.1f MiB".format(b / (1L shl 20).toDouble()); b >= 1024 -> "%.0f KiB".format(b / 1024.0); else -> "$b B" }

/** Restore-like Raad JSON v1 import (not a full-fidelity backup): skips existing IDs and quarantines unknown record types. */
private fun importJsonV1(repo: com.adnan.akos.core.Repository, root: JSONObject): Pair<Int, List<String>> {
    val recs = root.optJSONArray("records") ?: return 0 to listOf("missing records")
    var imported = 0; val quarantine = LinkedHashSet<String>()
    fun ts(iso: String?, def: Long = D.now()): Long = iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: def
    repo.db.transaction {
        for (i in 0 until recs.length()) {
            val rec = recs.optJSONObject(i) ?: continue; val id = rec.optString("id").ifBlank { D.uuid() }; val type = rec.optString("type"); val payload = rec.optJSONObject("payload") ?: JSONObject()
            val created = ts(rec.optString("created_at_utc")); val updated = ts(rec.optString("updated_at_utc"), created); val localDate = rec.optString("local_date").takeIf { it.length >= 10 } ?: D.dateOf(created)
            try {
                when (type) {
                    "JOURNAL_ENTRY" -> { if (repo.getEntry(id) == null) { val tid = payload.optString("entry_type_id").takeIf { repo.entryTypes(true).any { t -> t.id == it } } ?: repo.entryTypes().firstOrNull()?.id ?: "type_daily"; val body = payload.optString("body"); repo.db.insert("journal_entries", mapOf("id" to id, "title" to payload.optString("title").take(200), "body" to body, "body_document_json" to JSONObject().put("plain", body).toString(), "plain_text_search" to body, "entry_type_id" to tid, "collection_id" to payload.optString("collection_id").ifBlank { null }, "mood_id" to payload.optString("mood_id").ifBlank { null }, "is_private" to if (payload.optBoolean("private", false)) 1 else 0, "is_pinned" to if (payload.optBoolean("is_pinned", false)) 1 else 0, "is_favourite" to if (payload.optBoolean("is_favourite", false)) 1 else 0, "local_date" to localDate, "timezone_id" to java.time.ZoneId.systemDefault().id, "rollover_minutes" to 0, "published_at_utc" to created, "version_number" to 1, "word_count" to D.wordCount(body), "created_at_utc" to created, "updated_at_utc" to updated, "record_state" to "ACTIVE")); val tags = payload.optJSONArray("tags"); if (tags != null) repo.setRecordTags("JOURNAL_ENTRY", id, (0 until tags.length()).map { tags.optString(it) }); imported++ } }
                    "FRAGMENT" -> { if (repo.getFragment(id) == null) { val body = payload.optString("body"); repo.db.insert("fragments", mapOf("id" to id, "title" to payload.optString("title"), "body" to body, "body_document_json" to JSONObject().put("plain", body).toString(), "plain_text_search" to body, "is_favourite" to if (payload.optBoolean("is_favourite")) 1 else 0, "local_date" to localDate, "timezone_id" to java.time.ZoneId.systemDefault().id, "rollover_minutes" to 0, "timestamp_overridden" to 0, "converted_entry_id" to payload.optString("converted_entry_id").ifBlank { null }, "version_number" to 1, "created_at_utc" to created, "updated_at_utc" to updated, "record_state" to "ACTIVE")); imported++ } }
                    "TASK" -> { if (repo.getTask(id) == null) { val safeStatus = payload.optString("status", "TODO").let { v -> if (v in setOf("INBOX", "TODO", "IN_PROGRESS", "COMPLETED", "CANCELLED")) v else "TODO" }; val safePriority = payload.optString("priority", "NORMAL").let { v -> if (v in setOf("URGENT", "HIGH", "NORMAL", "LOW")) v else "NORMAL" }; repo.db.insert("tasks", mapOf<String, Any?>("id" to id, "title" to payload.optString("title").take(200), "description" to payload.optString("description"), "status" to safeStatus, "priority" to safePriority, "project_id" to payload.optString("project_id").ifBlank { null }, "parent_task_id" to payload.optString("parent_task_id").ifBlank { null }, "due_local_date" to localDate, "due_time" to payload.optString("due_time").ifBlank { null }, "completed_at_utc" to (if (payload.optString("status") == "COMPLETED") created else null), "sort_order" to 0, "depth" to 0, "created_at_utc" to created, "updated_at_utc" to updated, "record_state" to "ACTIVE")); val tags = payload.optJSONArray("tags"); if (tags != null) repo.setRecordTags("TASK", id, (0 until tags.length()).map { tags.optString(it) }); imported++ } }
                    "PROJECT" -> { if (repo.getProject(id) == null) { val safeProjectStatus = payload.optString("status", "ACTIVE").let { v -> if (v in setOf("ACTIVE", "PAUSED", "COMPLETED")) v else "ACTIVE" }; repo.db.insert("projects", mapOf<String, Any?>("id" to id, "name" to payload.optString("name").take(80), "description" to payload.optString("description"), "status" to safeProjectStatus, "colour_key" to "orange", "icon_key" to "folder", "target_local_date" to localDate, "created_at_utc" to created, "updated_at_utc" to updated, "record_state" to "ACTIVE")); imported++ } }
                    "HABIT" -> { if (repo.getHabit(id) == null) { val h = Habit(id = id, name = payload.optString("name").take(80), description = payload.optString("description"), startDate = localDate, currentVersionId = D.uuid(), createdAt = created, updatedAt = updated); repo.saveHabit(h, HabitVersion(h.currentVersionId, id, 1, localDate, "DAILY", "{}", "BOOLEAN", null, null), true); if (payload.optString("lifecycle_state") == "PAUSED") repo.habitLifecycle(id, "PAUSED"); imported++ } }
                    "ROUTINE" -> { if (repo.getRoutine(id) == null) { repo.saveRoutine(Routine(id = id, name = payload.optString("name").take(80), description = payload.optString("description"), createdAt = created, updatedAt = updated), emptyList(), true); imported++ } }
                    "GOAL" -> { if (repo.getGoal(id) == null) { val g = Goal(id = id, title = payload.optString("title").take(120), description = payload.optString("description"), createdAt = created); repo.saveGoal(g, true, emptyList()); val st = payload.optString("lifecycle_state"); if (st.isNotBlank() && st != "DRAFT") repo.updateGoalState(id, st); imported++ } }
                    "PRAYER_RECORD" -> { val day = localDate; val pt = payload.optString("prayer_type"); val status = payload.optString("status"); if (pt in AdhanPrayerEngine.PRAYERS && status in AdhanPrayerEngine.STATUSES && repo.prayerRecord(day, pt) == null) { val actual = payload.optString("actual_time_utc").takeIf { it.matches(Regex("\\d+")) }?.toLongOrNull(); repo.setPrayerRecord(day, pt, status, actualTimeUtc = actual, changedVia = "IMPORT"); imported++ } }
                    "REVIEW" -> { val ptype = payload.optString("period_type"); val end = payload.optString("period_end").ifBlank { localDate }; if (ptype in setOf("WEEK", "MONTH", "YEAR") && repo.review(ptype, localDate) == null) { repo.db.insertOrReplace("reviews", mapOf("id" to id, "period_type" to ptype, "period_start_local_date" to localDate, "period_end_local_date" to end, "metrics_snapshot_json" to "{}", "reflection_json" to payload.optString("reflection", "{}"), "status" to payload.optString("status", "SAVED"), "created_at_utc" to created, "updated_at_utc" to updated)); imported++ } }
                    else -> quarantine.add(type.ifBlank { "UNKNOWN" })
                }
            } catch (e: Exception) { quarantine.add("$type (failed)") }
        }
    }
    return imported to quarantine.toList()
}
