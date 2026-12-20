@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*
import com.adnan.akos.R

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.BackupManager
import com.adnan.akos.core.Content
import com.adnan.akos.core.D
import com.adnan.akos.core.JournalEntry
import com.adnan.akos.core.NotificationEvent
import com.adnan.akos.core.SearchHit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.ceil

fun routeForSourceType(type: String?, id: String?): String? = when (type) {
    // Uppercase source types come from notifications and links; the human labels come from Repository.search hits.
    "JOURNAL_ENTRY", "Journal entry" -> id?.let { "journal/edit?entryId=$it" }
    "FRAGMENT", "Fragment" -> id?.let { "journal/fragment?fragmentId=$it" }
    "TASK", "Task" -> id?.let { "tasks/detail/$it" }
    "PROJECT", "Project" -> id?.let { "tasks/project/$it" }
    "HABIT", "Habit" -> id?.let { "tasks/habit/$it" }
    "ROUTINE", "Routine" -> id?.let { "tasks/routine/$it" }
    "GOAL", "Goal" -> id?.let { "tasks/goal/$it" }
    "REVIEW", "Review" -> id?.let { "progress/review?id=$it" }
    "PRAYER", "PRAYER_RECORD", "Prayer note" -> "spiritual"
    "BACKUP" -> "settings/backup"
    "ACHIEVEMENT" -> "progress"
    "CATCHUP" -> "home"
    else -> null
}

// ================= Archive =================
@Composable
fun ArchiveScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val repo = vm.repo
    val settings by vm.settings.collectAsState()
    val allowPrivate = vm.privateAccessOpen() || (!settings.appLockEnabled && vm.privateRevealWithoutAuth.collectAsState().value)
    val today = D.parse(D.today(settings.rolloverMinutes))
    var tab by remember { mutableStateOf("ARCHIVED") }
    var typeFilter by remember { mutableStateOf("ALL") }
    val archived = remember(version, allowPrivate) { repo.archivedRecords(allowPrivate = allowPrivate) }
    val onThisDay = remember(version, allowPrivate) { repo.onThisDay(today, allowPrivate) }
    val types = listOf("ALL" to "All", "JOURNAL_ENTRY" to "Journal", "FRAGMENT" to "Fragments", "TASK" to "Tasks", "PROJECT" to "Projects", "HABIT" to "Habits", "ROUTINE" to "Routines", "GOAL" to "Goals")
    AkScaffold("Archive", onBack, subtitle = "Retained, hidden from default lists, always restorable") { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Archived records (${archived.size})", selected = tab == "ARCHIVED", onClick = { tab = "ARCHIVED" }); AkChip("On This Day (${onThisDay.size})", selected = tab == "ON_THIS_DAY", onClick = { tab = "ON_THIS_DAY" }) }
            Spacer(Modifier.height(8.dp))
            if (tab == "ARCHIVED") {
                Text("Archive is a filtered view, not a second trash. Archived records are retained, hidden from default lists, searchable with “include archived”, and restorable.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(6.dp)); ChipRow(types, typeFilter, { typeFilter = it })
                Spacer(Modifier.height(6.dp))
                val list = archived.filter { typeFilter == "ALL" || it.type == typeFilter }
                if (list.isEmpty()) EmptyState("archive", "Nothing archived yet", "Archiving keeps a record and hides it from normal lists. You can archive entries, fragments, tasks, projects, habits, routines and goals, and restore them here at any time.")
                list.forEach { a -> ArchiveRow(a, onOpen = { routeForSourceType(a.type, a.id)?.let(onNavigate) }, onRestore = { repo.unarchiveRecord(a.type, a.id); vm.refresh(); vm.postToast("Restored from Archive.") }) }
            } else {
                Text("Records from this calendar date in previous years: journal entries, fragments, completed projects, goals and saved reviews. Private entries stay hidden unless the private-access window is open.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(8.dp))
                if (onThisDay.isEmpty()) EmptyState("history", "Nothing from this day in earlier years", "This is a neutral empty state, no records were found for ${D.fmt(today.toString(), "d MMMM")} in previous years. As you use Raad, this view becomes a quiet annual record.")
                onThisDay.forEach { a -> ArchiveRow(a, onOpen = { routeForSourceType(a.type, a.id)?.let(onNavigate) }, onRestore = null) }
            }
        }
    }
}

@Composable
private fun ArchiveRow(a: com.adnan.akos.core.ArchiveItem, onOpen: () -> Unit, onRestore: (() -> Unit)?) {
    val c = LocalAk.current.colors
    AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) { AkIcon(when (a.type) { "JOURNAL_ENTRY" -> "notebook-pen"; "FRAGMENT" -> "feather"; "TASK" -> "circle-check"; "PROJECT" -> "folder"; "HABIT" -> "repeat"; "ROUTINE" -> "list-checks"; "GOAL" -> "target"; else -> "archive" }, null, c.text2, 17.dp) }
            Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f).clickable(onClick = onOpen)) { Text(a.title, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(a.subtitle + if (a.date.isNotBlank()) " · ${D.fmt(a.date, "d MMM yyyy")}" else "", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2) }
            if (onRestore != null) AkButton("Restore", onRestore, variant = "secondary", small = true, icon = "rotate-ccw") else AkIcon("chevron-right", null, c.muted, 17.dp)
        }
    }
}

// ================= Trash =================
@Composable
fun TrashScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val repo = vm.repo
    val settings by vm.settings.collectAsState()
    val items = remember(version) { repo.trashItems() }
    val now = System.currentTimeMillis()
    var typeFilter by remember { mutableStateOf("ALL") }
    var deleteTarget by remember { mutableStateOf<com.adnan.akos.core.TrashItem?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    val types = listOf("ALL" to "All") + items.map { it.recordType }.distinct().map { it to it.lowercase().replace('_', ' ').replaceFirstChar { ch -> ch.uppercase() } }
    AkScaffold("Trash", onBack, actions = { if (items.isNotEmpty()) AkButton("Empty Trash", { confirmEmpty = true }, variant = "destructive", small = true, icon = "trash-2") }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Text("Items in Trash are hidden from normal lists and recoverable until their retention period ends (currently ${settings.trashRetentionDays} days). Prayer records and activity events are never trashable. Permanent deletion and emptying Trash require re-authentication and write tombstones; flash storage cannot guarantee forensic erasure, and exported copies are unaffected.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); ChipRow(types, typeFilter, { typeFilter = it })
            Spacer(Modifier.height(6.dp))
            val shown = items.filter { typeFilter == "ALL" || it.recordType == typeFilter }
            if (shown.isEmpty()) EmptyState("trash-2", "Trash is empty", "Deleted entries, fragments, tasks, projects, habits, routines and goals appear here with a retention countdown. You can restore them until they expire.")
            shown.forEach { it ->
                val days = ceil((it.purgeAt - now).coerceAtLeast(0).toDouble() / 86_400_000.0).toInt()
                AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) { AkIcon(when (it.recordType) { "JOURNAL_ENTRY" -> "notebook-pen"; "FRAGMENT" -> "feather"; "TASK" -> "circle-check"; "PROJECT" -> "folder"; "HABIT" -> "repeat"; "ROUTINE" -> "list-checks"; else -> "target" }, null, c.text2, 17.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(it.title, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); Text("${it.recordType.lowercase().replace('_', ' ')} · deleted ${D.fmtMillis(it.trashedAt, "d MMM yyyy")} · $days ${if (days == 1) "day" else "days"} remaining", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) } }
                    Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Restore", { repo.restoreTrash(it.recordType, it.recordId); vm.refresh(); vm.postToast("Restored from Trash.") }, variant = "secondary", small = true, icon = "rotate-ccw"); AkButton("Delete permanently", { deleteTarget = it }, variant = "tertiary", small = true, icon = "trash-2") }
                }
            }
            if (items.isNotEmpty()) { Spacer(Modifier.height(10.dp)); Text("Expired items are purged automatically on app start. Deleting a parent moves its versions, tags, links and attachments with it; restoring the parent restores its attachments where they still exist.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
        }
    }
    deleteTarget?.let { t -> ReauthDialog(vm, "Delete permanently?", "“${t.title}” (${t.recordType.lowercase().replace('_', ' ')}) will be removed from Raad, with its dependent data and encrypted attachment files. A tombstone is kept for safe merging. Physical erasure on flash storage cannot be guaranteed, and copies you exported are unaffected.", "Delete permanently", true, { repo.deletePermanently(t.recordType, t.recordId); deleteTarget = null; vm.refresh(); vm.postToast("Permanently deleted.") }, { deleteTarget = null }) }
    if (confirmEmpty) ReauthDialog(vm, "Empty Trash?", "All ${items.size} items in Trash and their dependent versions, tags, links and attachments will be permanently removed. Tombstones are kept. This cannot be undone.", "Empty Trash", true, { repo.emptyTrash(); confirmEmpty = false; vm.refresh(); vm.postToast("Trash emptied.") }, { confirmEmpty = false })
}

// ================= Notification Centre =================
@Composable
fun NotificationCentreScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    val events = remember(version) { repo.notificationEvents() }
    var unreadOnly by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var snoozeEvent by remember { mutableStateOf<NotificationEvent?>(null) }
    val context = LocalContext.current
    val shown = if (unreadOnly) events.filter { it.readAt == null } else events
    fun open(e: NotificationEvent) { repo.markNotificationRead(e.id); vm.refresh(); routeForSourceType(e.sourceType, e.sourceId)?.let(onNavigate) }
    AkScaffold("Notification Centre", onBack, actions = { if (events.isNotEmpty()) AkButton("Clear all", { confirmClear = true }, variant = "tertiary", small = true) }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { AkChip("All (${events.size})", selected = !unreadOnly, onClick = { unreadOnly = false }); Spacer(Modifier.width(8.dp)); AkChip("Unread (${events.count { it.readAt == null }})", selected = unreadOnly, onClick = { unreadOnly = true }) }
            Spacer(Modifier.height(8.dp))
            Text("This is an in-app record of notifications delivered on this device. Opening an item marks it read. Clearing an item never changes the underlying task, prayer, habit or reminder. While Raad is locked, widgets and lock-screen surfaces only show generic text; private notes and journal text are never placed in notifications.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp))
            if (shown.isEmpty()) EmptyState("bell", "No notifications here", "Local reminders you enable, prayer alerts, task reminders, habit and routine nudges, journal prompts, review and backup reminders, appear here after they fire.")
            shown.forEach { e ->
                val unread = e.readAt == null
                val useGeneric = s.notificationPrivacy
                AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp).then(if (unread) Modifier.border(1.dp, c.accentGraphic, RoundedCornerShape(16.dp)) else Modifier), contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (unread) c.accent else Color.Transparent)); Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f).clickable { open(e) }) { Text(if (useGeneric) e.titleGeneric else e.titlePrivate, style = androidx.compose.material3.MaterialTheme.typography.titleSmall.copy(fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal), color = c.text); Spacer(Modifier.height(2.dp)); Text(if (useGeneric) e.bodyGeneric else e.bodyPrivate, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(4.dp)); Text("${e.channelId.lowercase().replace('_', ' ')} · ${D.fmtMillis(e.createdAt, "d MMM HH:mm")}" + if (useGeneric) " · privacy mode" else "", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                        AkIconButton("alarm-clock-plus", "Snooze notification", { snoozeEvent = e }, iconSize = 17.dp)
                        AkIconButton("trash-2", "Clear notification", { repo.clearNotification(e.id); vm.refresh() }, iconSize = 17.dp)
                    }
                }
            }
        }
    }
    snoozeEvent?.let { e ->
        AkSheet("Snooze reminder", { snoozeEvent = null }) {
            Text("Snoozing creates a new local alert instance and never changes the source record or its due date. Choose how long to wait before it fires again.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30, 60).forEach { mins ->
                    AkButton("$mins minutes", {
                        val alert = notificationEventAlert(e, s.notificationPrivacy)
                        val fireAt = NotificationHelper.snoozeAlert(context, alert, mins)
                        snoozeEvent = null
                        repo.markNotificationRead(e.id)
                        vm.refresh()
                        vm.postToast("Snoozed until ${D.fmtMillis(fireAt, "HH:mm")}.")
                    }, variant = "secondary", small = true, icon = "alarm-clock")
                }
            }
            Spacer(Modifier.height(8.dp)); AkButton("Cancel", { snoozeEvent = null }, variant = "tertiary", small = true)
        }
    }
    if (confirmClear) ConfirmDialog("Clear all notifications?", "This clears the in-app Notification Centre list only. It does not change any source record or cancel any scheduled reminder.", { repo.clearAllNotifications(); confirmClear = false; vm.refresh() }, { confirmClear = false }, confirmLabel = "Clear all", destructive = true)
}

// ================= Global search =================
@Composable
fun SearchScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    var query by remember { mutableStateOf("") }
    var includeArchived by remember { mutableStateOf(false) }
    var includeTrash by remember { mutableStateOf(false) }
    var pendingPrivate by remember { mutableStateOf<(() -> Unit)?>(null) }
    val privateOpen = vm.privateAccessOpen() || (!s.appLockEnabled && vm.privateRevealWithoutAuth.collectAsState().value)
    val results = remember(version, query, includeArchived, includeTrash, privateOpen) { if (query.isBlank()) emptyList() else repo.search(query, includeArchived, includeTrash, privateOpen) }
    val recent = remember(version, s.recentSearchEnabled) { if (s.recentSearchEnabled) repo.recentSearches() else emptyList() }
    LaunchedEffect(query) { if (query.trim().length >= 2) { delay(900); repo.addRecentSearch(query.trim()) } }
    AkScaffold("Search", onBack, subtitle = "All local content · never sent anywhere") { pad ->
        Column(modifier.padding(pad).fillMaxSize()) {
            AkTextField(query, { query = it.take(200) }, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), placeholder = "Search journal, fragments, tasks, projects, habits, routines, goals, prayer notes, reviews, attachments", leadingIcon = "search", singleLine = true, trailing = { if (query.isNotEmpty()) AkIconButton("x", "Clear search", { query = "" }, iconSize = 18.dp) })
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                AkChip("Archived", selected = includeArchived, onClick = { includeArchived = !includeArchived }); Spacer(Modifier.width(6.dp)); AkChip("Trash", selected = includeTrash, onClick = { includeTrash = !includeTrash })
                Spacer(Modifier.weight(1f)); if (s.recentSearchEnabled && recent.isNotEmpty()) Text("Clear recent", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.accentText, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { repo.clearRecentSearches(); vm.refresh() }.padding(6.dp))
            }
            if (query.length > 200) Text("Search queries are limited to 200 characters.", color = c.error, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
                if (query.isBlank()) {
                    if (recent.isNotEmpty()) { Spacer(Modifier.height(8.dp)); SectionTitle("Recent searches", icon = "history"); Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { recent.forEach { r -> AkChip(r, icon = "search", onClick = { query = r }) } }; Spacer(Modifier.height(12.dp)) }
                    if (recent.isEmpty()) EmptyState("search", "Search everything, locally", "Find a phrase in your journal, a task title, a project, a habit, a prayer note, a review, an attachment filename or a date. Results respect Trash, Archive, hidden collections and private entries.")
                    Text("Search tips", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); listOf("Use a short distinctive phrase rather than a full sentence.", "Search dates as YYYY-MM-DD to find entries and fragments recorded that day.", "Private entries never match by text until you unlock private access; a date search shows them only as “Private entry”.", "Hidden collections and their members are excluded until you unlock private access.").forEach { Text("• $it", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.padding(vertical = 3.dp)) }
                } else {
                    Spacer(Modifier.height(6.dp))
                    val dateHits = if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(query.trim())) repo.searchByDate(query.trim(), includeArchived, includeTrash, privateOpen) else emptyList()
                    val all = (dateHits + results).distinctBy { it.type + it.id }
                    if (all.isEmpty()) EmptyState("search", "No matching records", "Try a shorter phrase, check your spelling, or enable “Archived” / “Trash” above. Private and hidden content stays excluded until unlocked.")
                    else { Text("${all.size} ${if (all.size == 1) "result" else "results"} for “${query.trim()}”", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text2); Spacer(Modifier.height(6.dp)) }
                    all.groupBy { it.type }.forEach { (type, hits) ->
                        SectionTitle("$type (${hits.size})"); Spacer(Modifier.height(4.dp))
                        hits.forEach { hit ->
                            AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), onClick = { val go: () -> Unit = {
                                // Attachment hits open the record they belong to.
                                val target = if (hit.type == "Attachment") {
                                    val parent = repo.db.queryOne("SELECT parent_record_type, parent_record_id FROM attachments WHERE id = ?", hit.id) { it.str("parent_record_type") to it.str("parent_record_id") }
                                    parent?.let { (pt, pid) -> when (pt) { "JOURNAL_ENTRY" -> "journal/edit?entryId=$pid"; "FRAGMENT" -> "journal/fragment?fragmentId=$pid"; else -> null } }
                                } else routeForSourceType(hit.type, hit.id)
                                if (target != null) onNavigate(target)
                            }; if (hit.isPrivate && !privateOpen) pendingPrivate = go else go() }) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(hit.title, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); if (hit.snippet.isNotBlank()) { Spacer(Modifier.height(2.dp)); Text(hit.snippet, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis) }; if (hit.date != null) Text(D.fmt(hit.date, "d MMM yyyy"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }; if (hit.type in setOf("Journal entry", "Fragment")) AkIcon("chevron-right", null, c.muted, 17.dp) }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
    PrivateGateHost(vm, pendingPrivate) { pendingPrivate = null }
}

// ================= Help =================
@Composable
fun HelpScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Int?>(null) }
    val filtered = remember(query) { Content.HELP.filter { query.isBlank() || it.title.contains(query.trim(), true) || it.body.contains(query.trim(), true) } }
    if (selected != null) {
        val article = Content.HELP.getOrNull(selected!!)
        AkScaffold(article?.title ?: "Help", onBack = { selected = null }, subtitle = "Offline guide · updated in version ${article?.updated ?: Content.APP_VERSION}") { pad ->
            Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
                if (article != null) { AkCard { Text(article.body, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp), color = c.text) }; Spacer(Modifier.height(10.dp)); Text("This article is bundled text and works entirely offline. It is general guidance, not a religious ruling, medical advice or legal advice.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
            }
        }
        return
    }
    AkScaffold("Help", onBack, subtitle = "Bundled offline · searchable · 1.0.0") { pad ->
        Column(modifier.padding(pad).fillMaxSize()) {
            AkTextField(query, { query = it.take(200) }, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), placeholder = "Search help articles", leadingIcon = "search", singleLine = true)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
                if (filtered.isEmpty()) EmptyState("circle-help", "No help article matched", "Try a shorter word, or browse the list with an empty search.")
                filtered.forEach { a ->
                    val idx = Content.HELP.indexOf(a)
                    AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), onClick = { selected = idx }) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("circle-help", null, c.accentText, 17.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(a.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text(a.body.lineSequence().firstOrNull()?.take(90) ?: "", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis) }; AkIcon("chevron-right", null, c.muted, 17.dp) } }
                }
            }
        }
    }
}

// ================= About =================
@Composable
fun AboutScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val context = LocalContext.current
    val repo = vm.repo
    var sheet by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf("") }
    var includeDiagnostics by remember { mutableStateOf(false) }
    val exportDiag = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri -> vm.cancelExpectedExternalAction(); if (uri != null) { val ok = BackupManager.exportTextFile(context, uri, BackupManager.feedbackReport(repo, true, "Diagnostics export requested by user.")); vm.postToast(if (ok) "Diagnostics bundle exported. It may identify this device." else "Unable to write diagnostics.") } }
    val licences = remember { runCatching { context.assets.list("licenses")?.sorted()?.mapNotNull { f -> runCatching { f + "\n" + context.assets.open("licenses/$f").bufferedReader().use { it.readText() } }.getOrNull() } ?: emptyList() }.getOrDefault(emptyList()) }
    AkScaffold("About Raad", onBack) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Image(painter = painterResource(R.drawable.raad_mark), contentDescription = "Raad logo", modifier = Modifier.size(56.dp)); Spacer(Modifier.width(14.dp)); Column { Text("Raad", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(fontFamily = LoraFamily), color = c.text); Text("Version ${Content.APP_VERSION} (build 1) · com.adnan.akos", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text2) } }
            Spacer(Modifier.height(8.dp)); Text("Your mind. Your spirit. Your ambitions. Your life.", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFamily), color = c.accentText)
            Spacer(Modifier.height(4.dp)); Text("Built by Adnan Mohamud", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily, fontWeight = FontWeight.SemiBold), color = c.text2)
            Spacer(Modifier.height(12.dp))
            listOf(Triple("shield", "Privacy policy", "Plain-language local-only policy") to "privacy", Triple("file-text", "Licences & attributions", "Custom AK icons, Lucide, fonts, GeoNames, Adhan, SQLCipher, BouncyCastle") to "licences", Triple("sparkles", "What's new in 1.0.0", "The complete first release") to "whatsnew", Triple("activity", "Diagnostics", "Review or export the redacted local log") to "diagnostics", Triple("send", "Send feedback", "Compose a local report; share only if you choose") to "feedback").forEach { (item, key) -> MenuRow(item.first, item.second, item.third) { sheet = key } }
            Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(8.dp))
            Text("Acknowledgements", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); Text("Raad is built with Kotlin, Jetpack Compose, SQLCipher for Android, Adhan (MIT), BouncyCastle and AndroidX Biometric. Interface icons are original Raad artwork; remaining utility glyphs are from Lucide (ISC). Fonts Geist, IBM Plex Mono, OLSC Osma, Noto Naskh Arabic and Noto Sans Arabic are bundled under the SIL Open Font License. Built by Adnan Mohamud. The offline city list is a curated subset derived from public geographical knowledge with GeoNames attribution (CC BY 4.0); full GeoNames data is not bundled in this build.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); Text("Raad is a general personal productivity and journaling tool. It is not a religious authority, clinical or therapeutic product, or emergency service. It has no ads, subscriptions, in-app purchases, accounts, analytics or remote services. No data is collected or shared by the app; exports and shares happen only when you initiate them.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); Text("Build hardened: release minified with R8, no INTERNET permission, Android backup and device-transfer excluded, FLAG_SECURE on by default.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
        }
    }
    when (sheet) {
        "privacy" -> AkSheet("Privacy policy", { sheet = null }) { Text(Content.PRIVACY_POLICY, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) }
        "licences" -> AkSheet("Licences & attributions", { sheet = null }) {
            Text("Raad custom icons: original artwork for Raad by Adnan Mohamud. Remaining utility icons from Lucide v1.94.0: ISC License. OLSC Osma by Open Library of Somali Community: SIL OFL 1.1. Font licences (SIL OFL 1.1) and notices are bundled in the app. Adhan 1.2.1: MIT. SQLCipher for Android: BSD-style licence. BouncyCastle: MIT-style licence. AndroidX, Jetpack Compose and Material 3: Apache 2.0. GeoNames city data attribution: CC BY 4.0 (curated subset). Time zone handling uses the device's IANA zone database.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            licences.forEach { txt -> Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2).padding(8.dp)) { Text(txt.take(4000), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, fontSize = 10.sp, lineHeight = 14.sp), color = c.text2) } }
        }
        "whatsnew" -> AkSheet("What's new", { sheet = null }) { Text(Content.WHATS_NEW, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) }
        "diagnostics" -> AkSheet("Local diagnostics", { sheet = null }) {
            Text("No automatic upload, telemetry or remote crash reporting. The local log is bounded to 14 days and 5 MiB, and never contains journal content, passcodes, keys, precise coordinates, file contents or private titles. Exporting includes app version, device model/API level, operation categories and redacted messages, this metadata may identify your device.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); val diags = remember { repo.diagnostics() }
            if (diags.isEmpty()) Text("No diagnostic events recorded.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            diags.take(30).forEach { (h, m) -> Text("• $h: $m", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, fontSize = 10.sp, lineHeight = 14.sp), color = c.text2, modifier = Modifier.padding(vertical = 2.dp)) }
            Spacer(Modifier.height(10.dp)); AkButton("Export diagnostics bundle", { vm.expectExternalAction(); exportDiag.launch("AKOS_Diagnostics_${D.today()}.txt") }, icon = "download", variant = "secondary", small = true)
        }
        "feedback" -> AkSheet("Send feedback", { sheet = null }) {
            Text("Raad has no support server and sends nothing automatically. Write a local report, optionally include redacted diagnostics, then choose whether to share or save it. Never include journal content, private titles, coordinates or secrets.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); AkTextField(feedback, { feedback = it.take(4000) }, label = "Your message", singleLine = false, minLines = 4, maxLines = 10, supportingText = "${feedback.length}/4000")
            AkSwitchRow("Include diagnostics", "App version, device model/API level, operation categories and redacted messages. No personal content.", includeDiagnostics) { includeDiagnostics = it }
            Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Share report", { val text = BackupManager.feedbackReport(repo, includeDiagnostics, feedback.ifBlank { "(no message)" }); val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, "Raad feedback (1.0.0)"); putExtra(Intent.EXTRA_TEXT, text) }; vm.expectExternalAction(); runCatching { context.startActivity(Intent.createChooser(i, "Share feedback report")) } }, icon = "share", enabled = feedback.isNotBlank() || includeDiagnostics); AkButton("Save report", { val text = BackupManager.feedbackReport(repo, includeDiagnostics, feedback.ifBlank { "(no message)" }); vm.expectExternalAction(); exportDiag.launch("AKOS_Feedback_${D.today()}.txt") }, variant = "secondary", icon = "download", small = true) }
            Spacer(Modifier.height(8.dp)); Text("Sharing opens Android's chooser. Raad does not know or control which app you choose; the report leaves the device only through that explicit action.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2)
        }
    }
}

// ================= Share intake =================
data class SharedItem(val kind: String, val text: String? = null, val uri: Uri? = null, val name: String = "", val mime: String = "")
object ShareBus { val pending = mutableStateListOf<SharedItem>() }

@Composable
fun ShareIntakeScreen(vm: AppViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries = remember { vm.repo.listEntries().take(20) }
    var destination by remember { mutableStateOf(if (ShareBus.pending.all { it.kind == "text" }) "FRAGMENT" else "ENTRY") }
    var titleText by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var targetEntry by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    val items = ShareBus.pending.toList()

    fun share(confirm: Boolean = true) {
        error = null
        if (destination == "ATTACH" && targetEntry == null) { error = "Choose an existing entry to attach to."; return }
        busy = true
        scope.launch {
            try {
                val supported = setOf("image/jpeg", "image/png", "image/webp", "application/pdf")
                var totalBytes = 0L; var batchCount = 0
                val attachmentBytes = ArrayList<Triple<String, String, ByteArray>>() // name, mime, bytes
                val textParts = ArrayList<String>()
                items.forEach { item ->
                    if (item.kind == "text") {
                        val t = item.text ?: ""; if (t.toByteArray().size <= 1024 * 1024) textParts.add(t.take(10_000))
                    } else if (item.uri != null) {
                        batchCount++; if (batchCount > 10) throw IllegalArgumentException("A share batch can contain at most 10 items.")
                        val mime = (context.contentResolver.getType(item.uri) ?: item.mime).lowercase()
                        var name = item.name.ifBlank { "shared_item" }; runCatching { context.contentResolver.query(item.uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur -> if (cur.moveToFirst()) name = cur.getString(0) ?: name } }
                        val bytes = context.contentResolver.openInputStream(item.uri)?.use { it.readBytes() } ?: throw IllegalArgumentException("Could not read $name.")
                        totalBytes += bytes.size; if (totalBytes > 100L * 1024 * 1024) throw IllegalArgumentException("Shared attachments exceed the 100 MiB batch limit.")
                        val isText = mime.startsWith("text/") && mime != "text/html"
                        if (isText) {
                            if (bytes.size > 1024 * 1024 && mime == "text/plain") { /* text attachment limit */ }
                            val text = String(bytes, Charsets.UTF_8); val lower = text.take(512).lowercase()
                            if (lower.contains("<html") || lower.contains("<!doctype html") || lower.contains("<script") || bytes.any { it == 0.toByte() }) throw IllegalArgumentException("HTML or binary content disguised as text was rejected.")
                            textParts.add(text.take(10_000))
                        } else if (mime in supported) {
                            if (bytes.size > 25L * 1024 * 1024) throw IllegalArgumentException("$name is larger than the 25 MiB limit for images and PDFs.")
                            val ok = when (mime) { "image/jpeg" -> bytes.size > 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte(); "image/png" -> bytes.size > 8 && bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)); "image/webp" -> bytes.size > 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"; "application/pdf" -> bytes.size > 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "%PDF-"; else -> false }
                            if (!ok) throw IllegalArgumentException("$name does not match its declared type and was rejected.")
                            attachmentBytes.add(Triple(name.substringAfterLast('/').substringAfterLast('\\').take(120).ifBlank { "attachment" }, mime, bytes))
                        } else throw IllegalArgumentException("Unsupported shared file type: ${mime.ifBlank { "unknown" }}. Only plain text, Markdown, JPEG, PNG, WebP and PDF are accepted; executables, archives, HTML, audio and video are rejected.")
                    }
                }
                if (textParts.isEmpty() && attachmentBytes.isEmpty()) throw IllegalArgumentException("Nothing valid to import.")
                val combined = textParts.joinToString("\n\n")
                if (destination == "ATTACH") {
                    val eid = targetEntry!!; var n = 0
                    attachmentBytes.forEach { (n0, m, b) -> if (vm.repo.addAttachment("JOURNAL_ENTRY", eid, n0, m, b) != null) n++ }
                    if (combined.isNotBlank()) { val e = vm.repo.getEntry(eid); if (e != null) vm.repo.saveEntry(e.copy(body = (e.body + "\n\n" + combined).trim(), isPrivate = e.isPrivate), vm.repo.entryTagList(eid), "SHARE_INTAKE") }
                    result = "Added $n ${if (n == 1) "attachment" else "attachments"} and ${if (combined.isNotBlank()) "shared text " else ""}to the entry."
                } else {
                    val id = D.uuid(); val now = D.now(); val s = vm.settings.value
                    if (destination == "FRAGMENT") {
                        val f = com.adnan.akos.core.Fragment(id = id, title = titleText.trim().take(200), body = (combined.ifBlank { "Shared attachment" } + if (caption.isNotBlank()) "\n\n$caption" else "").take(10_000), localDate = D.today(s.rolloverMinutes), createdAt = now, updatedAt = now, versionNumber = 0)
                        vm.repo.saveFragment(f, true, emptyList(), "SHARE_INTAKE")
                        attachmentBytes.forEach { (n0, m, b) -> vm.repo.addAttachment("FRAGMENT", id, n0, m, b) }
                    } else {
                        val body = (combined + if (caption.isNotBlank()) (if (combined.isBlank()) caption else "\n\n$caption") else "").ifBlank { "Shared ${if (attachmentBytes.size == 1) "attachment" else "attachments"}" }
                        val e = JournalEntry(id = id, title = titleText.trim().take(200), body = body.take(1_000_000), entryTypeId = vm.repo.entryTypes().firstOrNull { it.id == s.defaultEntryTypeId }?.id ?: "daily".let { vm.repo.entryTypes().first().id }, localDate = D.today(s.rolloverMinutes), createdAt = now, updatedAt = now, versionNumber = 0, publishedAt = null)
                        vm.repo.saveEntry(e, emptyList(), "SHARE_INTAKE")
                        attachmentBytes.forEach { (n0, m, b) -> vm.repo.addAttachment("JOURNAL_ENTRY", id, n0, m, b) }
                    }
                    result = "Saved as a new ${if (destination == "FRAGMENT") "fragment" else "journal entry"}. Nothing was published silently before this confirmation."
                }
                ShareBus.pending.clear(); vm.refreshAndSchedule()
            } catch (e: Exception) { error = e.message ?: "The shared items could not be imported." }
            busy = false
        }
    }

    AkScaffold("Share to Raad", onDone, subtitle = "Review before saving · stays on device") { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (result != null) { AkCard(containerColor = c.accentSoft, borderColor = c.accentSoft) { Text("Saved", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text); Spacer(Modifier.height(4.dp)); Text(result!!, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text) }; Spacer(Modifier.height(10.dp)); AkButton("Done", onDone, icon = "check") }
            else {
                Text("Shared content arrives only through your explicit Android share action. It passes through the lock gate first, is validated by MIME and content inspection, and is never auto-published. Rejected types: executables, archives, HTML, audio, video and unknown MIME.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(8.dp)); AkCard {
                    Text("${items.size} shared ${if (items.size == 1) "item" else "items"}", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
                    items.forEach { it -> Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) { AkIcon(if (it.kind == "text") "quote" else "file-text", null, c.accentText, 16.dp, Modifier.padding(top = 2.dp)); Spacer(Modifier.width(8.dp)); Column { Text(if (it.kind == "text") "Shared text" else "Shared file: ${it.mime}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text2); if (it.kind == "text") Text((it.text ?: "").take(240) + if ((it.text ?: "").length > 240) "…" else "", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text) } } }
                }
                Spacer(Modifier.height(10.dp)); Text("Destination", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("New journal entry", selected = destination == "ENTRY", onClick = { destination = "ENTRY" }, icon = "notebook-pen"); AkChip("New fragment", selected = destination == "FRAGMENT", onClick = { destination = "FRAGMENT" }, icon = "feather"); AkChip("Attach to existing entry", selected = destination == "ATTACH", onClick = { destination = "ATTACH" }, icon = "paperclip") }
                if (destination != "FRAGMENT") { Spacer(Modifier.height(8.dp)); AkTextField(titleText, { titleText = it.take(200) }, label = "Title (optional)", singleLine = true) }
                if (destination != "ATTACH") { Spacer(Modifier.height(8.dp)); AkTextField(caption, { caption = it.take(2000) }, label = "Caption or note (optional)", singleLine = false, maxLines = 4) }
                if (destination == "ATTACH") { Spacer(Modifier.height(8.dp)); Text("Choose an entry", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text); Spacer(Modifier.height(4.dp)); if (entries.isEmpty()) Text("No journal entries yet. Choose New journal entry instead.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { entries.forEach { e -> AkChip(if (e.isPrivate) "Private entry" else e.title.ifBlank { "Untitled" }.take(28), selected = targetEntry == e.id, onClick = { targetEntry = e.id }) } } }
                if (error != null) { Spacer(Modifier.height(8.dp)); AkCard(containerColor = c.error.copy(alpha = 0.12f), borderColor = c.error) { Text("Could not import", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.error); Spacer(Modifier.height(3.dp)); Text(error!!, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text) } }
                Spacer(Modifier.height(12.dp)); AkButton(if (busy) "Saving…" else "Confirm and save", { share() }, icon = "check", enabled = !busy, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp)); AkButton("Discard shared items", { ShareBus.pending.clear(); onDone() }, variant = "tertiary", modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
