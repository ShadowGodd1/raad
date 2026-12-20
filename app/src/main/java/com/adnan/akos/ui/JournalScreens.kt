@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.BackupManager
import com.adnan.akos.core.Collection
import com.adnan.akos.core.D
import com.adnan.akos.core.EntryType
import com.adnan.akos.core.Fragment
import com.adnan.akos.core.JournalEntry
import com.adnan.akos.core.Prompt
import com.adnan.akos.core.Repository
import com.adnan.akos.core.Tag
import com.adnan.akos.core.Template
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ================= Journal landing =================
@Composable
fun JournalScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onCreate: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState()
    val s by vm.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("TIMELINE") }
    var selectedType by remember { mutableStateOf<String?>(null) }
    var selectedCollection by remember { mutableStateOf<String?>(null) }
    var showHiddenCollections by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var pendingPrivate by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmDelete by remember { mutableStateOf<JournalEntry?>(null) }
    var undoMsg by remember { mutableStateOf<String?>(null) }; var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showMore by remember { mutableStateOf(false) }
    val repo = vm.repo; val today = D.today(s.rolloverMinutes)
    val privateOpen = vm.privateAccessOpen() || (!s.appLockEnabled && vm.privateRevealWithoutAuth.collectAsState().value)
    val types = remember(version) { repo.entryTypes() }
    // Hidden collections are only revealed while the re-authentication window that unlocked them is still open.
    val showHiddenNow = showHiddenCollections && privateOpen
    val typedEntries = remember(version, selectedType, selectedCollection, showHiddenNow) { repo.listEntries(typeId = selectedType, collectionId = selectedCollection, includeHidden = showHiddenNow) }
    val fragments = remember(version, showHiddenNow) { repo.listFragments(includeHidden = showHiddenNow) }
    val collections = remember(version, privateOpen, showHiddenCollections) { repo.collections(includeHidden = showHiddenNow) }
    val drafts = remember(version) { repo.listDrafts("ENTRY") + repo.listDrafts("FRAGMENT") }
    val searchHits = remember(version, query, privateOpen, showHiddenNow) { if (query.isBlank()) emptyList() else repo.search(query, allowPrivate = privateOpen, allowHidden = showHiddenNow).filter { it.type == "Journal entry" || it.type == "Fragment" } }
    LaunchedEffect(undoMsg) { if (undoMsg != null) { delay(5000); undoMsg = null; undoAction = null } }
    LaunchedEffect(showHiddenNow, selectedCollection) {
        if (!showHiddenNow && selectedCollection != null) {
            val col = repo.allCollectionsForManagement().firstOrNull { it.id == selectedCollection }
            if (col != null && col.isHidden) selectedCollection = null
        }
    }

    fun guarded(action: () -> Unit) { if (vm.privateAccessOpen() || (!s.appLockEnabled && vm.privateRevealWithoutAuth.value)) action() else pendingPrivate = action }
    fun openEntry(e: JournalEntry) { if (e.isPrivate) guarded { onNavigate("journal/edit?entryId=${e.id}") } else onNavigate("journal/edit?entryId=${e.id}") }

    AkScaffold("Journal", actions = {
        AkIconButton("search", "Search journal", { searchOpen = !searchOpen })
        AkIconButton("sliders-horizontal", "Manage collections, tags, types, moods, templates and prompts", { onNavigate("journal/manage") })
        AkIconButton("list-checks", if (selectMode) "Exit selection" else "Select entries", { selectMode = !selectMode; selectedIds = emptySet() }, tint = if (selectMode) c.accentText else c.text)
        AkIconButton("more-vertical", "More journal actions", { showMore = true })
        AkIconButton("plus", "Create new", onCreate, tint = c.accentGraphic)
    }) { pad ->
        Column(modifier.padding(pad).fillMaxSize()) {
            if (searchOpen) {
                AkTextField(query, { query = it.take(200) }, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), placeholder = "Search titles, bodies and tags", leadingIcon = "search", singleLine = true, trailing = { if (query.isNotEmpty()) AkIconButton("x", "Clear search", { query = "" }, iconSize = 18.dp) })
            }
            ChipRow(if (searchOpen && query.isNotBlank()) listOf("TIMELINE" to "Search results") else listOf("TIMELINE" to "Timeline", "FRAGMENTS" to "Fragments", "COLLECTIONS" to "Collections"), tab, { tab = it }, Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            if (selectMode) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${selectedIds.size} selected", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text, modifier = Modifier.weight(1f))
                    AkButton("Archive", { selectedIds.forEach { id -> repo.archiveEntry(id) }; selectedIds = emptySet(); selectMode = false; vm.refresh() }, variant = "secondary", small = true)
                    Spacer(Modifier.width(6.dp))
                    AkButton("Trash", { selectedIds.forEach { id -> repo.trashEntry(id) }; selectedIds = emptySet(); selectMode = false; vm.refresh() }, variant = "destructive", small = true)
                }
            }
            if (undoMsg != null) UndoBar(undoMsg, { undoAction?.invoke(); undoMsg = null; undoAction = null }, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            when {
                searchOpen && query.isNotBlank() -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                    if (searchHits.isEmpty()) EmptyState("search", "No matches found", "Try a shorter phrase, a tag name, or check your spelling. Private and hidden content is excluded unless you have unlocked it.")
                    searchHits.forEach { hit ->
                        AkCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = { if (hit.isPrivate) guarded { onNavigate(if (hit.type == "Fragment") "journal/fragment?fragmentId=${hit.id}" else "journal/edit?entryId=${hit.id}") } else onNavigate(if (hit.type == "Fragment") "journal/fragment?fragmentId=${hit.id}" else "journal/edit?entryId=${hit.id}") }) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(hit.type, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentText); Spacer(Modifier.weight(1f)); Text(hit.date ?: "", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                            Spacer(Modifier.height(4.dp)); Text(hit.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); if (hit.snippet.isNotBlank()) { Spacer(Modifier.height(3.dp)); Text(hit.snippet, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
                tab == "FRAGMENTS" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { SectionTitle("Fragments", Modifier.weight(1f), icon = "feather"); AkButton("New fragment", { onNavigate("journal/fragment") }, small = true, icon = "plus") }
                    Spacer(Modifier.height(6.dp)); Text("Short, independent thoughts. Text is saved as soon as you enter it and whitespace is preserved.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(10.dp))
                    if (fragments.isEmpty()) EmptyState("feather", "Capture a passing thought", "Fragments are for the half-formed idea, the line of poetry, the observation you do not want to lose. You can expand one into a journal entry later.", actionLabel = "New fragment", onAction = { onNavigate("journal/fragment") })
                    fragments.forEach { f ->
                        AkCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = { onNavigate("journal/fragment?fragmentId=${f.id}") }) {
                            if (f.title.isNotBlank()) { Text(f.title, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(3.dp)) }
                            Text(f.body, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFamily), color = c.text, maxLines = 5, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(D.fmtMillis(f.createdAt, "d MMM yyyy · HH:mm"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2, modifier = Modifier.weight(1f))
                                if (f.convertedEntryId != null) AkTag("Expanded to entry")
                                if (f.isFavourite) { Spacer(Modifier.width(6.dp)); AkIcon("heart", "Favourite", c.accentGraphic, 15.dp) }
                            }
                        }
                    }
                }
                tab == "COLLECTIONS" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { SectionTitle("Collections", Modifier.weight(1f), icon = "folder"); if (!showHiddenNow) AkButton("Show hidden", { pendingPrivate = { showHiddenCollections = true } }, variant = "secondary", small = true, icon = "eye"); Spacer(Modifier.width(6.dp)); AkButton("Manage", { onNavigate("journal/manage?tab=COLLECTIONS") }, variant = "secondary", small = true) }
                    Spacer(Modifier.height(6.dp)); Text("Collections reference entries and fragments rather than duplicating them. Hidden collections are excluded from normal lists and search.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(10.dp))
                    if (collections.isEmpty()) EmptyState("folder", "No collections yet", "Group related entries, for example Personal Reflections or Poetry Drafts. You can hide a collection for extra privacy on the Journal screen.", actionLabel = "Create in Manage", onAction = { onNavigate("journal/manage?tab=COLLECTIONS") })
                    collections.forEach { col ->
                        val count = repo.listEntries(collectionId = col.id, includeHidden = true).size + repo.listFragments(includeHidden = true).count { it.collectionId == col.id }
                        AkCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = { selectedCollection = col.id; selectedType = null; tab = "TIMELINE"; query = ""; searchOpen = false }) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("folder", null, c.accentText, 18.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(col.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text("$count ${if (count == 1) "item" else "items"}" + (if (col.isHidden) " · Hidden" else ""), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; if (col.isHidden) AkIcon("eye-off", "Hidden collection", c.text2, 18.dp) }
                        }
                    }
                }
                else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                    // Type filter
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedCollection != null) AkChip("Collection: ${collections.firstOrNull { it.id == selectedCollection }?.name ?: "Unfiled"} ×", selected = true, icon = "folder", onClick = { selectedCollection = null })
                        AkChip("All types", selected = selectedType == null, onClick = { selectedType = null })
                        types.forEach { t -> AkChip(t.name, selected = selectedType == t.id, onClick = { selectedType = t.id }, icon = t.iconKey) }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Today's entry shortcut
                    val todays = typedEntries.filter { it.localDate == today }
                    if (todays.isEmpty() && selectedType == null) {
                        AkCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), containerColor = c.accentSoft, borderColor = c.accentSoft, onClick = { onNavigate("journal/edit?type=${s.defaultEntryTypeId.ifBlank { "type_daily" }}") }) {
                            Text("Today", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText)
                            Spacer(Modifier.height(4.dp)); Text("What is worth remembering about today?", style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFamily), color = c.text)
                            Spacer(Modifier.height(8.dp)); Row(verticalAlignment = Alignment.CenterVertically) { AkIcon("plus", null, c.accentText, 16.dp); Spacer(Modifier.width(6.dp)); Text("Write today's entry", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText) }
                        }
                    }
                    if (todays.isNotEmpty() && selectedType == null) { SectionTitle("Today's entry", icon = "notebook-pen"); Spacer(Modifier.height(6.dp)); todays.forEach { e -> EntryCard(e, vm, privateOpen, selectMode, e.id in selectedIds, { if (selectMode) selectedIds = if (e.id in selectedIds) selectedIds - e.id else selectedIds + e.id else openEntry(e) }, { guarded { onNavigate("journal/edit?entryId=${e.id}") } }, { scope.launch { repo.setEntryFlag(e.id, "pin", !e.isPinned); vm.refresh(); undoMsg = if (e.isPinned) "Unpinned" else "Pinned"; undoAction = { repo.setEntryFlag(e.id, "pin", e.isPinned); vm.refresh() } } }, { scope.launch { repo.archiveEntry(e.id); vm.refresh(); undoMsg = "Entry archived"; undoAction = { repo.unarchiveRecord("JOURNAL_ENTRY", e.id); vm.refresh() } } }, { confirmDelete = e }); Spacer(Modifier.height(6.dp)) } }
                    // Drafts
                    if (drafts.isNotEmpty() && selectedType == null) {
                        Spacer(Modifier.height(10.dp)); SectionTitle("Unfinished drafts", icon = "pencil"); Spacer(Modifier.height(6.dp))
                        drafts.forEach { d ->
                            AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = {
                                val target = d.targetId ?: d.id
                                if (d.draftType == "FRAGMENT") onNavigate("journal/fragment?fragmentId=${Uri.encode(target.removePrefix("F:"))}") else onNavigate("journal/edit?draftId=${Uri.encode(target)}")
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) { AkIcon(if (d.draftType == "FRAGMENT") "feather" else "pencil", null, c.accentText, 16.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(d.title.ifBlank { if (d.draftType == "FRAGMENT") "Untitled fragment" else "Untitled draft" }, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(d.body.lineSequence().firstOrNull()?.take(90) ?: "No text yet", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis) }; Text(D.timeAgo(d.updatedAt), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
                            }
                        }
                    }
                    // Recent entries
                    val recent = typedEntries.filter { !selectMode || true }
                    Spacer(Modifier.height(10.dp))
                    SectionTitle(if (selectedType != null) types.firstOrNull { it.id == selectedType }?.name ?: "Entries" else "Recent entries", icon = "book-open", actionLabel = "View all", onAction = { selectedType = null; selectedCollection = null })
                    Spacer(Modifier.height(6.dp))
                    if (recent.isEmpty()) {
                        EmptyState("notebook-pen", "Your first page is waiting", "Write an entry, a poem, an argument or an observation. Nothing leaves this device. Use the + button to start an entry, a fragment or a prompt-led reflection.", actionLabel = "Write an entry", onAction = { onNavigate("journal/edit?type=${types.firstOrNull()?.id ?: "type_daily"}") })
                    }
                    recent.forEach { e -> EntryCard(e, vm, privateOpen, selectMode, e.id in selectedIds, { if (selectMode) selectedIds = if (e.id in selectedIds) selectedIds - e.id else selectedIds + e.id else openEntry(e) }, { guarded { onNavigate("journal/edit?entryId=${e.id}") } }, { scope.launch { repo.setEntryFlag(e.id, "pin", !e.isPinned); vm.refresh(); undoMsg = if (e.isPinned) "Unpinned" else "Pinned"; undoAction = { repo.setEntryFlag(e.id, "pin", e.isPinned); vm.refresh() } } }, { scope.launch { repo.archiveEntry(e.id); vm.refresh(); undoMsg = "Entry archived"; undoAction = { repo.unarchiveRecord("JOURNAL_ENTRY", e.id); vm.refresh() } } }, { confirmDelete = e }) }
                    Spacer(Modifier.height(10.dp))
                    if (fragments.isNotEmpty()) {
                        SectionTitle("Recent fragments", icon = "feather", actionLabel = "All fragments", onAction = { tab = "FRAGMENTS" }); Spacer(Modifier.height(6.dp))
                        fragments.take(3).forEach { f -> AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { onNavigate("journal/fragment?fragmentId=${f.id}") }) { Row(verticalAlignment = Alignment.Top) { Box(Modifier.width(3.dp).height(38.dp).clip(RoundedCornerShape(50)).background(c.accent)); Spacer(Modifier.width(10.dp)); Column { Text(f.body, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFamily), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(D.fmtMillis(f.createdAt, "d MMM · HH:mm"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) } } } }
                    }
                }
            }
        }
    }
    PrivateGateHost(vm, pendingPrivate) { pendingPrivate = null }
    confirmDelete?.let { e ->
        ConfirmDialog("Move to Trash?", "“${if (e.isPrivate) "Private entry" else e.title.ifBlank { "Untitled" }}” will be kept in Trash for ${s.trashRetentionDays} days. You can restore it until then.", { val id = e.id; repo.trashEntry(id); confirmDelete = null; vm.refresh(); undoMsg = "Moved to Trash"; undoAction = { repo.restoreTrash("JOURNAL_ENTRY", id); vm.refresh() } }, { confirmDelete = null }, confirmLabel = "Move to Trash", destructive = true)
    }
    if (showMore) AkSheet("Journal actions", { showMore = false }) {
        listOf(Triple("sliders-horizontal", "Manage labels & templates", "Collections, tags, types, moods, templates, prompts") to "journal/manage", Triple("feather", "New fragment", "A passing thought, saved immediately") to "journal/fragment", Triple("search", "Search journal", "Titles, bodies and tags") to "search", Triple("archive", "Journal archive", "Archived entries") to "more/archive").forEach { (item, route) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showMore = false; onNavigate(route) }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) { AkIcon(item.first, null, c.text, 17.dp) }; Spacer(Modifier.width(10.dp)); Column { Text(item.second, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text); Text(item.third, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) } }
        }
    }
}

@Composable
private fun EntryCard(e: JournalEntry, vm: AppViewModel, privateOpen: Boolean, selectMode: Boolean, selected: Boolean, onOpen: () -> Unit, onPrivateAction: () -> Unit, onPin: () -> Unit, onArchive: () -> Unit, onDelete: () -> Unit) {
    val c = LocalAk.current.colors
    val masked = e.isPrivate && !privateOpen
    val typeName = remember(e.entryTypeId) { vm.repo.entryTypes(true).firstOrNull { it.id == e.entryTypeId }?.name ?: "Journal" }
    val tags = remember(e.id, e.updatedAt, privateOpen) { if (masked) emptyList() else vm.repo.tagsForRecord("JOURNAL_ENTRY", e.id) }
    AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp).then(if (selected) Modifier.border(1.5.dp, c.accentGraphic, RoundedCornerShape(16.dp)) else Modifier), onClick = if (selectMode) onOpen else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectMode) { Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(if (selected) c.accent else c.surface2).border(1.dp, if (selected) c.accent else c.divider, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) { if (selected) AkIcon("check", null, c.onAccent, 15.dp) }; Spacer(Modifier.width(10.dp)) }
            Column(Modifier.weight(1f).then(if (!selectMode) Modifier.clickable(onClick = if (masked) onPrivateAction else onOpen) else Modifier)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(typeName, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentText, maxLines = 1)
                    if (e.isPrivate) { Spacer(Modifier.width(6.dp)); AkIcon("lock-keyhole", "Private", c.text2, 12.dp) }
                    Spacer(Modifier.weight(1f)); Text(D.fmt(e.localDate, "d MMM yyyy"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                }
                Spacer(Modifier.height(4.dp))
                if (masked) {
                    Text("Private entry", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text)
                    Spacer(Modifier.height(3.dp)); Text("Authenticate to view this entry.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                } else {
                    Text(e.title.ifBlank { "Untitled" }, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (e.body.isNotBlank()) { Spacer(Modifier.height(3.dp)); Text(e.body.lineSequence().take(2).joinToString(" ").take(150), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Spacer(Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${e.wordCount} words", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                        if (e.publishedAt == null) { Spacer(Modifier.width(8.dp)); AkTag("Draft") }
                        if (tags.isNotEmpty()) { Spacer(Modifier.width(8.dp)); Text(tags.take(3).joinToString(" · "), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.accentText, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
            if (!selectMode) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (e.isPinned) AkIcon("pin", "Pinned", c.accentGraphic, 15.dp)
                    if (e.isFavourite) AkIcon("heart", "Favourite", c.accentGraphic, 15.dp)
                }
            }
        }
        if (!selectMode && !masked) {
            Spacer(Modifier.height(6.dp)); AkDivider(); Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                AkIconButton("pin", if (e.isPinned) "Unpin entry" else "Pin entry", onPin, iconSize = 17.dp, filled = e.isPinned)
                AkIconButton("archive", "Archive entry", onArchive, iconSize = 17.dp)
                AkIconButton("trash-2", "Move entry to Trash", onDelete, iconSize = 17.dp)
            }
        }
    }
}

// ================= Entry editor =================
@Composable
fun EntryEditorScreen(vm: AppViewModel, entryId: String?, draftTargetId: String? = null, typeIdParam: String? = null, promptParam: String? = null, onBack: () -> Unit, onOpenVersions: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val s by vm.settings.collectAsState()
    val version by vm.version.collectAsState()
    val repo = vm.repo
    val id = remember(entryId, draftTargetId) { entryId ?: draftTargetId ?: D.uuid() }
    val existing = remember(id, version) { repo.getEntry(id) }
    // An unfinished draft wins over the last saved version, for new and existing entries alike.
    val draft = remember(id) { repo.draftForTarget(id) }
    val initialType = remember { existing?.entryTypeId ?: typeIdParam?.takeIf { it.isNotBlank() } ?: s.defaultEntryTypeId.ifBlank { "type_daily" } }
    var title by remember { mutableStateOf(draft?.title ?: existing?.title ?: "") }
    val initialBody = draft?.body ?: existing?.body ?: (promptParam?.let { "Prompt: $it\n\n" } ?: "")
    var field by remember { mutableStateOf(TextFieldValue(initialBody, TextRange(initialBody.length))) }
    var typeId by remember { mutableStateOf(initialType) }
    var collectionId by remember { mutableStateOf(existing?.collectionId) }
    var moodId by remember { mutableStateOf(existing?.moodId) }
    var isPrivate by remember { mutableStateOf(draft?.isPrivate ?: existing?.isPrivate ?: s.journalDefaultPrivate) }
    var isPinned by remember { mutableStateOf(existing?.isPinned ?: false) }
    var isFavourite by remember { mutableStateOf(existing?.isFavourite ?: false) }
    var locationLabel by remember { mutableStateOf(existing?.locationLabel ?: "") }
    var tags by remember { mutableStateOf(if (existing != null) repo.tagsForRecord("JOURNAL_ENTRY", id) else emptyList()) }
    var tagInput by remember { mutableStateOf("") }
    var saveStatus by remember { mutableStateOf(if (draft != null) "Draft restored" else "") }
    var showSettings by remember { mutableStateOf(false) }
    var showTemplates by remember { mutableStateOf(false) }
    var showPrompts by remember { mutableStateOf(false) }
    var showLinkPicker by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var privateUnlocked by remember { mutableStateOf(existing?.isPrivate != true || vm.privateAccessOpen() || (!s.appLockEnabled && vm.privateRevealWithoutAuth.value)) }
    var pendingGate by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showHiddenCollections by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var attachments by remember { mutableStateOf(repo.attachmentsFor("JOURNAL_ENTRY", id)) }
    var links by remember { mutableStateOf(repo.linksFor("JOURNAL_ENTRY", id)) }
    val undoStack = remember { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember { mutableStateListOf<TextFieldValue>() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri -> vm.cancelExpectedExternalAction(); if (uri != null) { val ok = BackupManager.writeText(context, uri, "# ${title.ifBlank { "Untitled" }}\n\n${field.text}\n"); vm.postToast(if (ok) "Plaintext Markdown exported. It is not encrypted." else "Unable to write the file.") } }
    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vm.cancelExpectedExternalAction()
        if (uri != null) scope.launch {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            var name = "attachment"; runCatching { context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur -> if (cur.moveToFirst()) name = cur.getString(0) ?: name } }
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            if (bytes == null) vm.postToast("Could not read the selected file.")
            else { val att = repo.addAttachment("JOURNAL_ENTRY", id, name, mime, bytes); if (att == null) vm.postToast("Unsupported type or size limit reached (images, PDF and text/Markdown only; 100 MiB each).") else { attachments = repo.attachmentsFor("JOURNAL_ENTRY", id); vm.postToast("Attached ${att.displayName} (encrypted locally).") } }
        }
    }
    val types = remember { repo.entryTypes() }
    val privateWindowOpen = vm.privateAccessOpen() || (!s.appLockEnabled && vm.privateRevealWithoutAuth.collectAsState().value)
    val showHiddenNow = showHiddenCollections && privateWindowOpen
    val collections = remember(isPrivate, showHiddenNow, collectionId) {
        val base = repo.collections(includeHidden = showHiddenNow)
        val current = if (collectionId != null && base.none { it.id == collectionId }) repo.allCollectionsForManagement().firstOrNull { it.id == collectionId } else null
        if (current != null) base + current else base
    }
    val hasHiddenCollections = remember { repo.allCollectionsForManagement().any { it.isHidden && it.recordState == "ACTIVE" } }
    val moods = remember { repo.moods() }

    if (!privateUnlocked) {
        Column(modifier.fillMaxSize().background(c.bg).statusBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("lock-keyhole", null, c.accentText, 28.dp) }
            Spacer(Modifier.height(14.dp)); Text("Private entry", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = c.text)
            Spacer(Modifier.height(6.dp)); Text("Re-authenticate to open this entry and its versions or attachments.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(16.dp)); AkButton("Unlock private entry", { pendingGate = { privateUnlocked = true } }, icon = "fingerprint")
            Spacer(Modifier.height(8.dp)); AkButton("Back", onBack, variant = "tertiary")
            PrivateGateHost(vm, pendingGate) { pendingGate = null }
        }
        return
    }

    fun pushUndo(prev: TextFieldValue) { if (prev.text != field.text) { undoStack.add(prev); if (undoStack.size > 60) undoStack.removeAt(0); redoStack.clear() } }
    fun applyFormat(prefix: String, suffix: String = prefix, linePrefix: Boolean = false) {
        val v = field; undoStack.add(v); if (undoStack.size > 60) undoStack.removeAt(0); redoStack.clear()
        val text = v.text; val sel = v.selection
        if (linePrefix) {
            val lineStart = text.lastIndexOf('\n', (sel.start - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
            val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
            field = TextFieldValue(newText, TextRange(sel.start + prefix.length, sel.end + prefix.length))
        } else {
            val start = sel.min.coerceIn(0, text.length); val end = sel.max.coerceIn(start, text.length)
            val selected = text.substring(start, end)
            val newText = text.substring(0, start) + prefix + selected + suffix + text.substring(end)
            field = TextFieldValue(newText, if (selected.isEmpty()) TextRange(start + prefix.length) else TextRange(start + prefix.length, end + prefix.length))
        }
    }
    fun saveAndClose() {
        val body = field.text
        if (title.isBlank() && body.isBlank()) { repo.deleteDraftByTarget(id); onBack(); return }
        if (title.length > 200 || body.length > 1_000_000) { vm.postToast("Title must be 200 characters or fewer and body 1,000,000 characters or fewer."); return }
        saveStatus = "Saving…"
        try {
            val t = title.trim(); val now = D.now(); val s2 = vm.settings.value
            val e = JournalEntry(id = id, title = t, body = body, entryTypeId = typeId, collectionId = collectionId, moodId = moodId, isPrivate = isPrivate, isPinned = isPinned, isFavourite = isFavourite, locationLabel = locationLabel.trim().ifBlank { null }, localDate = existing?.localDate ?: D.logicalDate(LocalDateTime.now(), s2.rolloverMinutes), timezoneId = ZoneId.systemDefault().id, rolloverMinutes = s2.rolloverMinutes, publishedAt = existing?.publishedAt, versionNumber = existing?.versionNumber ?: 0, wordCount = D.wordCount(body), createdAt = existing?.createdAt ?: now, updatedAt = now, recordState = if (existing?.recordState == "ARCHIVED" || existing?.recordState == "TRASHED") "ACTIVE" else (existing?.recordState ?: "ACTIVE"))
            repo.saveEntry(e, tags); saveStatus = "Saved"; vm.refreshAndSchedule(); onBack()
        } catch (e: Exception) { saveStatus = "Unable to save"; vm.postToast("Unable to save your entry. Your draft has been preserved."); repo.logDiagnostic("ENTRY_SAVE_FAIL", "journal", e.javaClass.simpleName) }
    }
    BackHandler { saveAndClose() }
    // Debounced autosave to the encrypted drafts table, plus a version checkpoint every 5 minutes of editing.
    var lastCheckpointAt by remember { mutableStateOf(D.now()) }
    LaunchedEffect(field.text, title, typeId, collectionId, moodId, isPrivate, isPinned, isFavourite) {
        if (field.text == initialBody && title == (existing?.title ?: "") && existing != null) return@LaunchedEffect
        if (existing != null && field.text == existing.body && title == existing.title && typeId == existing.entryTypeId && collectionId == existing.collectionId && moodId == existing.moodId && isPrivate == existing.isPrivate && isPinned == existing.isPinned && isFavourite == existing.isFavourite) return@LaunchedEffect
        saveStatus = "Saving\u2026"; delay(500)
        runCatching {
            repo.upsertDraft(id, "ENTRY", title, field.text, isPrivate); saveStatus = "Draft saved"
            // Autosave checkpoint: for an existing entry, persist the current title and body as a new version at most every 5 minutes.
            val ex = repo.getEntry(id)
            if (ex != null && (ex.body != field.text || ex.title != title.trim()) && D.now() - lastCheckpointAt >= 5 * 60_000L) {
                repo.saveEntry(ex.copy(title = title.trim().take(200), body = field.text.take(1_000_000)), repo.entryTagList(id), origin = "AUTOSAVE_CHECKPOINT")
                lastCheckpointAt = D.now(); saveStatus = "Checkpoint saved"; vm.refresh()
            }
        }
    }

    Column(modifier.fillMaxSize().background(c.bg)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            AkIconButton("arrow-left", "Save and close editor", { saveAndClose() })
            Text(if (saveStatus.isBlank()) "New entry" else saveStatus, style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = if (saveStatus == "Unable to save") c.error else c.text2, modifier = Modifier.weight(1f))
            AkIconButton("sparkles", "Writing prompts", { showPrompts = true })
            AkIconButton("notebook-text", "Templates", { showTemplates = true })
            AkIconButton("more-horizontal", "Entry actions", { showMore = true })
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).imePadding()) {
            BasicTextField(value = title, onValueChange = { title = it.take(201) }, textStyle = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(fontFamily = LoraFamily, fontWeight = FontWeight.Medium, color = c.text), cursorBrush = SolidColor(c.accentGraphic), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), decorationBox = { inner -> Box { if (title.isEmpty()) Text("Title (optional)", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(fontFamily = LoraFamily, color = c.muted), modifier = Modifier.padding(vertical = 8.dp)); inner() } })
            Row(verticalAlignment = Alignment.CenterVertically) { Text(types.firstOrNull { it.id == typeId }?.name ?: "Journal", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentText); if (isPrivate) { Spacer(Modifier.width(8.dp)); AkIcon("lock-keyhole", "Private", c.text2, 13.dp); Spacer(Modifier.width(3.dp)); Text("Private", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; Spacer(Modifier.weight(1f)); Text("${D.wordCount(field.text)} words", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
            Spacer(Modifier.height(8.dp)); AkDivider(); Spacer(Modifier.height(8.dp))
            BasicTextField(
                value = field, onValueChange = { nv -> pushUndo(field); field = nv; if (saveStatus != "Saving…") saveStatus = "Saving…" }, modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp),
                textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFamily, fontSize = s.journalFontSize.sp, lineHeight = (s.journalFontSize * 1.55f).sp, color = c.text),
                cursorBrush = SolidColor(c.accentGraphic),
                decorationBox = { inner -> Box { if (field.text.isEmpty()) Text("Start writing. There is no right way to begin.", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFamily, fontSize = s.journalFontSize.sp, color = c.muted)); inner() } },
            )
            Spacer(Modifier.height(24.dp))
        }
        // Formatting toolbar + bottom actions
        Column(Modifier.fillMaxWidth().background(c.surface).border(1.dp, c.divider, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).padding(top = 6.dp)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AkIconButton("bold", "Bold", { applyFormat("**") }, tint = c.text)
                AkIconButton("italic", "Italic", { applyFormat("*") }, tint = c.text)
                AkIconButton("underline", "Underline", { applyFormat("_") }, tint = c.text)
                AkIconButton("heading-1", "Heading 1", { applyFormat("# ", "", true) }, tint = c.text)
                AkIconButton("heading-2", "Heading 2", { applyFormat("## ", "", true) }, tint = c.text)
                AkIconButton("quote", "Block quote", { applyFormat("> ", "", true) }, tint = c.text)
                AkIconButton("list", "Bullet list", { applyFormat("- ", "", true) }, tint = c.text)
                AkIconButton("list-checks", "Numbered list", { applyFormat("1. ", "", true) }, tint = c.text)
                AkIconButton("code", "Inline code", { applyFormat("`") }, tint = c.text)
                AkIconButton("link", "Link a local record", { showLinkPicker = true }, tint = c.text)
                AkIconButton("undo-2", "Undo", { if (undoStack.isNotEmpty()) { redoStack.add(field); field = undoStack.removeAt(undoStack.lastIndex) } }, tint = if (undoStack.isEmpty()) c.muted else c.text, enabled = undoStack.isNotEmpty())
                AkIconButton("redo-2", "Redo", { if (redoStack.isNotEmpty()) { undoStack.add(field); field = redoStack.removeAt(redoStack.lastIndex) } }, tint = if (redoStack.isEmpty()) c.muted else c.text, enabled = redoStack.isNotEmpty())
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AkButton("Attach", { vm.expectExternalAction(); attachLauncher.launch(arrayOf("image/jpeg", "image/png", "image/webp", "application/pdf", "text/plain", "text/markdown")) }, variant = "tertiary", icon = "paperclip", small = true)
                AkButton("Settings", { showSettings = true }, variant = "tertiary", icon = "sliders-horizontal", small = true)
                AkButton("Text size", { showFontSheet = true }, variant = "tertiary", icon = "type", small = true)
                if (attachments.isNotEmpty() || links.isNotEmpty()) Text("${attachments.size} files · ${links.size} links", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2, modifier = Modifier.padding(start = 6.dp))
                Spacer(Modifier.weight(1f))
                AkButton("Save", { saveAndClose() }, icon = "check", small = true)
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showFontSheet) AkSheet("Editor text size", { showFontSheet = false }) {
        Text("Journal reading size: ${s.journalFontSize}sp", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
        Spacer(Modifier.height(8.dp)); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(15, 17, 19, 21, 24).forEach { size -> AkChip("${size}sp", selected = s.journalFontSize == size, onClick = { vm.updateSettings { it.copy(journalFontSize = size) } }) } }
        Spacer(Modifier.height(8.dp)); Text("The editor never animates typed text. Larger sizes scroll rather than clip.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
    }

    if (showSettings) {
        var newTag by remember { mutableStateOf("") }
        AkSheet("Entry settings", { showSettings = false }) {
            Text("Entry type", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); FlowChips(types.map { it.name }) { name -> types.firstOrNull { it.name == name }?.let { typeId = it.id } }
            Spacer(Modifier.height(4.dp)); Text("Selected: ${types.firstOrNull { it.id == typeId }?.name ?: "Journal"}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.accentText)
            Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(10.dp))
            Text("Collection", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AkChip("Unfiled", selected = collectionId == null, onClick = { collectionId = null })
                collections.forEach { col -> AkChip(col.name + if (col.isHidden) " (hidden)" else "", selected = collectionId == col.id, icon = "folder", onClick = { collectionId = col.id }) }
                if (hasHiddenCollections && !showHiddenNow) AkChip("Show hidden collections", icon = "eye", onClick = { pendingGate = { showHiddenCollections = true } })
            }
            if (hasHiddenCollections) { Spacer(Modifier.height(4.dp)); Text(if (showHiddenNow) "Hidden collections are visible while the private-access window is open." else "Hidden collections stay hidden until you re-authenticate with Show hidden collections.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
            Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(10.dp))
            Text("Mood (optional, user-defined)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("None", selected = moodId == null, onClick = { moodId = null }); moods.forEach { m -> AkChip(m.label, selected = moodId == m.id, onClick = { moodId = m.id }) } }
            if (moods.isEmpty()) Text("No moods defined yet. Create moods in Journal → Manage.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(10.dp))
            Text("Tags (up to 20, 40 characters each)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(tagInput, { tagInput = it.take(40) }, Modifier.weight(1f), placeholder = "Add a tag", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { val n = tagInput.trim(); if (n.isNotEmpty() && tags.size < 20 && tags.none { it.equals(n, true) }) tags = tags + n; tagInput = "" }, variant = "secondary", small = true, enabled = tagInput.isNotBlank()) }
            if (tags.isNotEmpty()) { Spacer(Modifier.height(8.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { tags.forEach { t -> Row(Modifier.clip(RoundedCornerShape(50)).background(c.surface2).clickable { tags = tags - t }.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) { Text(t, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text); Spacer(Modifier.width(4.dp)); AkIcon("x", "Remove tag $t", c.text2, 13.dp) } } } }
            Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(6.dp))
            AkSwitchRow("Private entry", "Hide the title, body, attachments, versions and exports behind re-authentication. This is a UI access gate, not a separate vault; the text lives in the same encrypted database.", isPrivate) { isPrivate = it }
            AkSwitchRow("Pinned", "Keep near the top of the journal.", isPinned) { isPinned = it }
            AkSwitchRow("Favourite", "Mark for quick filtering.", isFavourite) { isFavourite = it }
            Spacer(Modifier.height(6.dp)); AkTextField(locationLabel, { locationLabel = it.take(120) }, label = "Location label (optional)", placeholder = "e.g. Nairobi", singleLine = true, supportingText = "Off by default. Enter manually; no GPS or network lookup is used. Included in plaintext exports only if you choose.")
            Spacer(Modifier.height(10.dp)); AkButton("Done", { showSettings = false; vm.refresh() }, icon = "check")
        }
    }
    if (showTemplates) AkSheet("Templates", { showTemplates = false }) {
        Text("Applying a template copies its body into this entry; it never links back. Your current text is kept below the template.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        Spacer(Modifier.height(8.dp))
        val templates = repo.templatesList()
        templates.forEach { t ->
            AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { undoStack.add(field); field = TextFieldValue((if (field.text.isBlank()) "" else field.text + "\n\n") + t.body, TextRange(((if (field.text.isBlank()) "" else field.text + "\n\n") + t.body).length)); typeId = t.entryTypeId?.takeIf { tid -> types.any { it.id == tid } } ?: typeId; showTemplates = false }) {
                Row(verticalAlignment = Alignment.CenterVertically) { AkIcon("notebook-text", null, c.accentText, 18.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(t.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text(t.description, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; Text("Apply", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText) }
            }
        }
    }
    if (showPrompts) {
        var pcat by remember { mutableStateOf("All") }; var newPrompt by remember { mutableStateOf("") }
        val prompts = repo.promptsList(); val cats = listOf("All") + prompts.map { it.category }.distinct()
        AkSheet("Writing prompts", { showPrompts = false }) {
            Text("60 original prompts ship locally. A prompt can be inserted as the first line or shown as a dismissible hint. No remote generation is ever used.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); ChipRow(cats.map { it to it }, pcat, { pcat = it })
            Spacer(Modifier.height(4.dp))
            prompts.filter { pcat == "All" || it.category == pcat }.forEach { pr ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { val line = "Prompt: ${pr.text}\n\n"; val old = field.text; undoStack.add(field); field = TextFieldValue(line + old, TextRange(line.length)); showPrompts = false }, verticalAlignment = Alignment.Top) { AkIcon("quote", null, c.accentText, 16.dp, Modifier.padding(top = 2.dp)); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(pr.text, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = LoraFamily), color = c.text); Text(pr.category + if (!pr.isSystem) " · yours" else "", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; if (!pr.isSystem) AkIconButton("trash-2", "Delete prompt", { repo.deletePrompt(pr.id); vm.refresh() }, iconSize = 16.dp) }
            }
            Spacer(Modifier.height(10.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); Text("Add your own prompt", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(newPrompt, { newPrompt = it.take(500) }, Modifier.weight(1f), placeholder = "A question worth writing about", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { if (repo.savePrompt(newPrompt, if (pcat == "All") "Reflection" else pcat)) { newPrompt = ""; vm.refresh() } }, small = true, variant = "secondary", enabled = newPrompt.isNotBlank()) }
        }
    }
    if (showMore) AkSheet("Entry actions", { showMore = false }) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (existing != null) { MenuRow("history", "Version history", "Preview and restore earlier versions") { showMore = false; saveAndClose(); onOpenVersions(id) } }
            MenuRow("copy", "Duplicate entry", "Create a copy of the saved entry") { showMore = false; if (existing != null) { repo.duplicateEntry(id)?.let { } ; vm.refresh(); vm.postToast("Entry duplicated.") } else vm.postToast("Save the entry first, then duplicate it.") }
            MenuRow("download", "Export entry as Markdown", "Plaintext export, not encrypted") { showMore = false; vm.expectExternalAction(); exportLauncher.launch("${title.ifBlank { "entry" }.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "entry" }}.md") }
            MenuRow("archive", "Archive entry", "Hide from normal lists; restorable from Archive") { showMore = false; saveAndClose(); repo.archiveEntry(id); vm.refresh(); vm.postToast("Entry archived.") }
            MenuRow("trash-2", "Move to Trash", "Recoverable for ${s.trashRetentionDays} days", destructive = true) { showMore = false; confirmDelete = true }
            Spacer(Modifier.height(8.dp)); AkDivider(); Spacer(Modifier.height(8.dp))
            Text("Created ${existing?.let { D.fmtMillis(it.createdAt) } ?: "when saved"} · Modified ${existing?.let { D.fmtMillis(it.updatedAt) } ?: "not yet"} · ${D.wordCount(field.text)} words", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2)
            if (attachments.isNotEmpty()) { Spacer(Modifier.height(10.dp)); Text("Attachments", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); attachments.forEach { a -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon(when { a.mimeType.startsWith("image") -> "image"; a.mimeType == "application/pdf" -> "file-text"; else -> "paperclip" }, null, c.text2, 17.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(a.displayName, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("${a.mimeType} · ${a.byteSize / 1024} KiB · encrypted", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }; AkIconButton("trash-2", "Delete attachment ${a.displayName}", { repo.deleteAttachment(a.id); attachments = repo.attachmentsFor("JOURNAL_ENTRY", id) }, iconSize = 17.dp) } }
            }
            if (links.isNotEmpty()) { Spacer(Modifier.height(10.dp)); Text("Linked records", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); links.forEach { l -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon("link", null, c.accentText, 16.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(l.otherTitle, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text); Text(l.otherType.lowercase().replace('_', ' ') + " · " + l.linkType.lowercase().replace('_', ' '), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; AkIconButton("x", "Remove link", { repo.removeLink(l.id); links = repo.linksFor("JOURNAL_ENTRY", id) }, iconSize = 16.dp) } }
            }
            Spacer(Modifier.height(8.dp)); AkButton("Add linked record", { showMore = false; showLinkPicker = true }, variant = "secondary", icon = "link", small = true)
        }
    }
    if (showLinkPicker) {
        var q by remember { mutableStateOf("") }
        val candidates = remember(q) { repo.linkCandidates(q, id) }
        AkSheet("Link a local record", { showLinkPicker = false }) {
            Text("Typed links are directional in storage and shown on both records. Journal entries may link to tasks, goals, habits, routines, projects and prayer notes.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); AkTextField(q, { q = it }, placeholder = "Search tasks, goals, habits, routines, projects", leadingIcon = "search", singleLine = true)
            Spacer(Modifier.height(6.dp))
            if (candidates.isEmpty()) Text("No matching records. Type part of a title or name.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            candidates.forEach { (type, tid, title) -> Row(Modifier.fillMaxWidth().clickable { repo.addLink("JOURNAL_ENTRY", id, type, tid, "MENTIONS"); links = repo.linksFor("JOURNAL_ENTRY", id); showLinkPicker = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon("link", null, c.accentText, 16.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text); Text(type.lowercase().replace('_', ' '), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; AkIcon("plus", null, c.accentText, 18.dp) } }
        }
    }
    if (confirmDelete) ConfirmDialog("Move to Trash?", "This entry will be kept in Trash for ${s.trashRetentionDays} days and can be restored until then.", { repo.trashEntry(id); repo.deleteDraftByTarget(id); confirmDelete = false; vm.refresh(); onBack() }, { confirmDelete = false }, confirmLabel = "Move to Trash", destructive = true)
    PrivateGateHost(vm, pendingGate) { pendingGate = null }
}

@Composable
fun MenuRow(icon: String, title: String, subtitle: String, destructive: Boolean = false, onClick: () -> Unit) {
    val c = LocalAk.current.colors
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) { AkIcon(icon, null, if (destructive) c.error else c.text, 17.dp) }; Spacer(Modifier.width(10.dp)); Column { Text(title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = if (destructive) c.error else c.text); Text(subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) } }
}

// ================= Version history =================
@Composable
fun EntryVersionsScreen(vm: AppViewModel, entryId: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState()
    val settings by vm.settings.collectAsState()
    val repo = vm.repo
    val entry = remember(version) { repo.getEntry(entryId) }
    var preview by remember { mutableStateOf<Pair<String, Pair<String, String>>?>(null) }
    val versions = remember(version) { repo.entryVersions(entryId) }
    var confirmRestore by remember { mutableStateOf<String?>(null) }
    AkScaffold("Version history", onBack, subtitle = entry?.let { (if (it.isPrivate) "Private entry" else it.title.ifBlank { "Untitled" }) + " · ${versions.size} versions" }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Text("Each explicit save keeps a snapshot. The newest versions are retained (currently ${settings.versionRetention}, configured 5–50). Restoring creates a new version and never destroys history.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            if (versions.isEmpty()) EmptyState("history", "No versions yet", "Save this entry to create its first version snapshot.")
            versions.forEachIndexed { idx, (vid, num, savedAt) ->
                val body = remember(vid, version) { repo.entryVersionBody(vid) }
                AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { preview = vid to (body ?: ("" to "")) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(if (idx == 0) c.accentSoft else c.surface2), contentAlignment = Alignment.Center) { Text("v$num", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = if (idx == 0) c.accentText else c.text2) }
                        Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(body?.first?.ifBlank { "Untitled" } ?: "Untitled", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(D.fmtMillis(savedAt, "d MMM yyyy, HH:mm") + " · ${D.wordCount(body?.second ?: "")} words" + if (idx == 0) " · current" else "", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                        AkIcon("chevron-right", null, c.muted, 18.dp)
                    }
                }
            }
        }
    }
    preview?.let { (vid, pair) -> AkSheet("Version preview", { preview = null }) {
        Text(pair.first.ifBlank { "Untitled" }, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text); Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().heightIn(max = 360.dp).clip(RoundedCornerShape(12.dp)).background(c.bg).verticalScroll(rememberScrollState()).padding(12.dp)) { MarkdownText(pair.second, color = c.text) }
        Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { AkButton("Restore this version", { confirmRestore = vid; preview = null }, icon = "rotate-ccw"); AkButton("Close", { preview = null }, variant = "tertiary") }
    } }
    confirmRestore?.let { vid -> ConfirmDialog("Restore this version?", "The current text will be saved as a new version first, then replaced with this version's title and body. Nothing is destroyed.", { repo.restoreEntryVersion(entryId, vid); confirmRestore = null; vm.refresh(); vm.postToast("Version restored as a new snapshot.") }, { confirmRestore = null }, confirmLabel = "Restore version") }
}

// ================= Fragment editor =================
@Composable
fun FragmentEditorScreen(vm: AppViewModel, fragmentId: String?, onBack: () -> Unit, onOpenEntry: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val s by vm.settings.collectAsState()
    val repo = vm.repo
    val id = remember(fragmentId) { fragmentId ?: D.uuid() }
    val existing = remember(id) { repo.getFragment(id) }
    // Drafts are restored for existing fragments too, so an interrupted edit is never lost.
    val draft = remember(id) { repo.draftForTarget("F:$id") }
    var title by remember { mutableStateOf(draft?.title ?: existing?.title ?: "") }
    var body by remember { mutableStateOf(draft?.body ?: existing?.body ?: "") }
    var favourite by remember { mutableStateOf(existing?.isFavourite ?: false) }
    var collectionId by remember { mutableStateOf(existing?.collectionId) }
    var tags by remember { mutableStateOf(if (existing != null) repo.tagsForRecord("FRAGMENT", id) else emptyList()) }
    var tagInput by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pendingGate by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showHiddenCollections by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(if (draft != null) "Draft restored" else "") }
    val privateWindowOpen = vm.privateAccessOpen() || (!s.appLockEnabled && vm.privateRevealWithoutAuth.collectAsState().value)
    val showHiddenNow = showHiddenCollections && privateWindowOpen
    val collections = remember(showHiddenNow, collectionId) {
        val base = repo.collections(includeHidden = showHiddenNow)
        val current = if (collectionId != null && base.none { it.id == collectionId }) repo.allCollectionsForManagement().firstOrNull { it.id == collectionId } else null
        if (current != null) base + current else base
    }
    val hasHiddenCollections = remember { repo.allCollectionsForManagement().any { it.isHidden && it.recordState == "ACTIVE" } }
    LaunchedEffect(body, title) {
        if (existing != null && title == existing.title && body == existing.body) return@LaunchedEffect
        if (body.isNotBlank() || title.isNotBlank()) { status = "Saving\u2026"; delay(300); runCatching { repo.upsertDraft("F:$id", "FRAGMENT", title, body, false); status = "Draft saved" } }
    }
    fun save(close: Boolean = true) {
        if (title.isBlank() && body.isBlank()) { repo.deleteDraftByTarget("F:$id"); if (close) onBack(); return }
        if (body.length > 10_000 || title.length > 200 || tags.size > 20) { vm.postToast("Fragment text is limited to 10,000 characters and title to 200."); return }
        val now = D.now()
        val f = Fragment(id = id, title = title.trim(), body = body, isFavourite = favourite, collectionId = collectionId, localDate = existing?.localDate ?: D.today(s.rolloverMinutes), convertedEntryId = existing?.convertedEntryId, versionNumber = existing?.versionNumber ?: 0, createdAt = existing?.createdAt ?: now, updatedAt = now, recordState = existing?.recordState ?: "ACTIVE")
        repo.saveFragment(f, existing == null, tags); repo.deleteDraftByTarget("F:$id"); status = "Saved"; vm.refreshAndSchedule(); if (close) onBack()
    }
    BackHandler { save(true) }
    Column(modifier.fillMaxSize().background(c.bg)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            AkIconButton("arrow-left", "Save and close fragment", { save(true) })
            Text(if (status.isBlank()) "Fragment" else status, style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text2, modifier = Modifier.weight(1f))
            AkIconButton(if (favourite) "heart" else "bookmark", if (favourite) "Remove favourite" else "Favourite fragment", { favourite = !favourite }, tint = if (favourite) c.accentGraphic else c.text)
            AkIconButton("sliders-horizontal", "Fragment settings", { showSettings = true })
            AkIconButton("check", "Save fragment", { save(true) })
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).imePadding()) {
            BasicTextField(title, { title = it.take(201) }, textStyle = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontFamily = InterFamily, color = c.text), cursorBrush = SolidColor(c.accentGraphic), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), decorationBox = { inner -> Box { if (title.isEmpty()) Text("Title (optional)", style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(color = c.muted)); inner() } })
            Spacer(Modifier.height(4.dp)); AkDivider(); Spacer(Modifier.height(8.dp))
            BasicTextField(body, { body = it.take(10_001) }, textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFamily, fontSize = (s.journalFontSize + 1).sp, lineHeight = ((s.journalFontSize + 1) * 1.55f).sp, color = c.text), cursorBrush = SolidColor(c.accentGraphic), modifier = Modifier.fillMaxWidth().heightIn(min = 280.dp), decorationBox = { inner -> Box { if (body.isEmpty()) Text("A passing thought, a line, an observation…", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFamily, fontSize = (s.journalFontSize + 1).sp, color = c.muted)); inner() } })
            Spacer(Modifier.height(8.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Text("${D.wordCount(body)} words · ${body.length} characters", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2); Spacer(Modifier.weight(1f)); if (existing?.convertedEntryId != null) AkTag("Expanded to entry") }
            if (existing?.convertedEntryId != null) { Spacer(Modifier.height(8.dp)); AkButton("Open linked entry", { onOpenEntry(existing.convertedEntryId) }, variant = "secondary", icon = "notebook-pen", small = true) }
            Spacer(Modifier.height(80.dp))
        }
    }
    if (showSettings) AkSheet("Fragment settings", { showSettings = false }) {
        AkSwitchRow("Favourite", "Pin this fragment near the top of the fragments list.", favourite) { favourite = it }
        Spacer(Modifier.height(8.dp)); Text("Collection", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AkChip("Unfiled", selected = collectionId == null, onClick = { collectionId = null })
            collections.forEach { col -> AkChip(col.name + if (col.isHidden) " (hidden)" else "", selected = collectionId == col.id, icon = "folder", onClick = { collectionId = col.id }) }
            if (hasHiddenCollections && !showHiddenNow) AkChip("Show hidden collections", icon = "eye", onClick = { pendingGate = { showHiddenCollections = true } })
        }
        if (hasHiddenCollections) { Spacer(Modifier.height(4.dp)); Text(if (showHiddenNow) "Hidden collections are visible while the private-access window is open." else "Hidden collections stay hidden until you re-authenticate with Show hidden collections.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
        Spacer(Modifier.height(10.dp)); Text("Tags", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(tagInput, { tagInput = it.take(40) }, Modifier.weight(1f), placeholder = "Add a tag", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { val n = tagInput.trim(); if (n.isNotEmpty() && tags.size < 20 && tags.none { it.equals(n, true) }) tags = tags + n; tagInput = "" }, variant = "secondary", small = true) }
        if (tags.isNotEmpty()) { Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { tags.forEach { t -> AkTag(t + "  ×", Modifier.clickable { tags = tags - t }) } } }
        Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(10.dp))
        Text("Created ${existing?.let { D.fmtMillis(it.createdAt, "d MMM yyyy, HH:mm") } ?: "when saved"} · version ${existing?.versionNumber ?: 0}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2)
        Spacer(Modifier.height(12.dp))
        AkButton("Expand into journal entry", {
            save(false)
            val f = repo.getFragment(id)
            if (f == null) { vm.postToast("Write something first, then expand it into an entry."); return@AkButton }
            val e = repo.convertFragmentToEntry(id)
            if (e != null) { vm.refreshAndSchedule(); showSettings = false; vm.postToast("Expanded into a journal entry. The fragment is kept and linked."); onOpenEntry(e.id) }
        }, icon = "notebook-pen", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp)); Text("Conversion creates a new entry linked RESULTED_FROM the fragment, keeps the original timestamp and full text history, and retains this fragment until you archive or delete it.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        Spacer(Modifier.height(10.dp)); AkButton("Move fragment to Trash", { if (existing != null) { repo.trashFragment(id); vm.refresh(); showSettings = false; onBack() } else { repo.deleteDraftByTarget("F:$id"); showSettings = false; onBack() } }, variant = "destructive", icon = "trash-2", modifier = Modifier.fillMaxWidth())
    }
    PrivateGateHost(vm, pendingGate) { pendingGate = null }
}

// ================= Manage labels, templates, prompts =================
@Composable
fun JournalManageScreen(vm: AppViewModel, initialTab: String = "COLLECTIONS", onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState()
    val repo = vm.repo
    val tabs = listOf("COLLECTIONS" to "Collections", "TAGS" to "Tags", "TYPES" to "Entry types", "MOODS" to "Moods", "TEMPLATES" to "Templates", "PROMPTS" to "Prompts")
    var tab by remember { mutableStateOf(if (tabs.any { it.first == initialTab }) initialTab else "COLLECTIONS") }
    var input by remember { mutableStateOf("") }
    var editCollection by remember { mutableStateOf<Collection?>(null) }
    var newCollection by remember { mutableStateOf(false) }
    var editType by remember { mutableStateOf<EntryType?>(null) }
    var editTemplate by remember { mutableStateOf<Template?>(null) }
    var editMood by remember { mutableStateOf<com.adnan.akos.core.Mood?>(null) }
    var deleteCollection by remember { mutableStateOf<Collection?>(null) }
    var editTag by remember { mutableStateOf<Tag?>(null) }
    val cols = remember(version) { repo.allCollectionsForManagement() }
    val tags = remember(version) { repo.tags() }
    val types = remember(version) { repo.entryTypes(true) }
    val moods = remember(version) { repo.moods() }
    val templates = remember(version) { repo.templatesList(true) }
    val prompts = remember(version) { repo.promptsList() }
    AkScaffold("Manage journal", onBack, subtitle = "Labels never delete content unless you explicitly choose to trash it") { pad ->
        Column(modifier.padding(pad).fillMaxSize()) {
            ChipRow(tabs, tab, { tab = it; input = "" }, Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
                when (tab) {
                    "COLLECTIONS" -> {
                        Text("Create, rename, hide or delete collections. Deleting a collection reassigns its entries to Unfiled; it never deletes content by default.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(8.dp))
                        AkButton("New collection", { editCollection = Collection(D.uuid(), ""); newCollection = true }, icon = "plus", small = true)
                        Spacer(Modifier.height(8.dp))
                        if (cols.isEmpty()) EmptyState("folder", "No collections yet", "Group related entries and fragments.")
                        cols.forEach { col ->
                            AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { editCollection = col; newCollection = false }) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("folder", null, c.accentText, 18.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(col.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text((if (col.isHidden) "Hidden from normal lists" else if (col.recordState == "ARCHIVED") "Archived" else "Visible on Journal") + (if (col.description.isNotBlank()) " · ${col.description.take(50)}" else ""), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; if (col.isHidden) AkIcon("eye-off", null, c.text2, 18.dp); AkIcon("chevron-right", null, c.muted, 18.dp) }
                            }
                        }
                    }
                    "TAGS" -> {
                        Text("Tags are shared across journal entries, fragments, tasks, projects, habits, routines and goals. Deleting or merging a tag never deletes content.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(input, { input = it.take(40) }, Modifier.weight(1f), placeholder = "New tag name", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { if (repo.ensureTag(input) != null) { input = ""; vm.refresh() } }, small = true, enabled = input.isNotBlank()) }
                        Spacer(Modifier.height(8.dp)); if (tags.isEmpty()) EmptyState("tag", "No tags yet", "Add tags to organise across modules.")
                        tags.forEach { t -> AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { editTag = t }) { Row(verticalAlignment = Alignment.CenterVertically) { AkIcon("tag", null, c.accentText, 17.dp); Spacer(Modifier.width(10.dp)); Text(t.name, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f)); Text("${repo.db.scalarLong("SELECT COUNT(*) FROM record_tags WHERE tag_id = ?", t.id) ?: 0} uses", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2); Spacer(Modifier.width(6.dp)); AkIcon("chevron-right", null, c.muted, 17.dp) } } }
                    }
                    "TYPES" -> {
                        Text("The four built-in entry types cannot be deleted; they may be renamed, re-iconed and archived while another active type exists. Users can add custom types.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(8.dp))
                        AkButton("New entry type", { editType = EntryType(D.uuid(), "", "book-open", types.size); }, icon = "plus", small = true)
                        Spacer(Modifier.height(8.dp))
                        types.forEach { t -> AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { editType = t }) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(t.iconKey, null, c.accentText, 18.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(t.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text((if (t.isSystem) "Built-in" else "Custom") + if (t.recordState == "ARCHIVED") " · Archived" else "", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; AkIcon("chevron-right", null, c.muted, 18.dp) } } }
                    }
                    "MOODS" -> {
                        Text("Moods are optional, user-defined labels. Raad never infers a mood from your writing.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(input, { input = it.take(30) }, Modifier.weight(1f), placeholder = "New mood label", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { if (input.isNotBlank()) { repo.saveMood(com.adnan.akos.core.Mood(D.uuid(), input.trim(), "sun", moods.size), true); input = ""; vm.refresh() } }, small = true, enabled = input.isNotBlank()) }
                        Spacer(Modifier.height(8.dp)); if (moods.isEmpty()) EmptyState("sun", "No moods defined", "Add labels that mean something to you, none are preselected or inferred.")
                        moods.forEach { m -> AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { editMood = m }) { Row(verticalAlignment = Alignment.CenterVertically) { AkIcon(m.iconKey, null, c.accentText, 17.dp); Spacer(Modifier.width(10.dp)); Text(m.label, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f)); AkIcon("pencil", null, c.text2, 16.dp) } } }
                    }
                    "TEMPLATES" -> {
                        Text("Templates are local records with an optional entry type and body. Applying one copies its body into the entry and never links back.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(8.dp))
                        AkButton("New template", { editTemplate = Template(D.uuid(), "", "", types.firstOrNull { it.recordState == "ACTIVE" }?.id, ""); }, icon = "plus", small = true)
                        Spacer(Modifier.height(8.dp))
                        templates.forEach { t -> AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { editTemplate = t }) { Row(verticalAlignment = Alignment.CenterVertically) { AkIcon("notebook-text", null, c.accentText, 18.dp); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(t.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text((if (t.isSystem) "Built-in" else "Yours") + if (t.recordState == "ARCHIVED") " · Archived" else "" + (if (t.description.isNotBlank()) " · ${t.description.take(60)}" else ""), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; AkIcon("chevron-right", null, c.muted, 18.dp) } } }
                    }
                    else -> {
                        Text("60 original built-in prompts plus your own (up to 200). Prompts are stored locally and never generated remotely.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(input, { input = it.take(500) }, Modifier.weight(1f), placeholder = "Your own prompt", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { if (repo.savePrompt(input)) { input = ""; vm.refresh() } }, small = true, enabled = input.isNotBlank()) }
                        Spacer(Modifier.height(8.dp)); prompts.groupBy { it.category }.forEach { (cat, list) -> SectionTitle("$cat (${list.size})"); list.forEach { pr -> Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) { AkIcon("quote", null, c.accentText, 15.dp, Modifier.padding(top = 2.dp)); Spacer(Modifier.width(8.dp)); Text(pr.text, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = LoraFamily), color = c.text, modifier = Modifier.weight(1f)); if (!pr.isSystem) AkIconButton("trash-2", "Delete prompt", { repo.deletePrompt(pr.id); vm.refresh() }, iconSize = 16.dp) } }; Spacer(Modifier.height(6.dp)) }
                    }
                }
            }
        }
    }
    editCollection?.let { col ->
        var name by remember(col.id) { mutableStateOf(col.name) }; var desc by remember(col.id) { mutableStateOf(col.description) }; var hidden by remember(col.id) { mutableStateOf(col.isHidden) }
        AkSheet(if (newCollection) "New collection" else "Edit collection", { editCollection = null }) {
            AkTextField(name, { name = it.take(60) }, label = "Name", singleLine = true, supportingText = "${name.length}/60")
            Spacer(Modifier.height(8.dp)); AkTextField(desc, { desc = it.take(500) }, label = "Description (optional)", singleLine = false, maxLines = 3)
            Spacer(Modifier.height(6.dp)); AkSwitchRow("Hidden collection", "Hidden from normal lists, calendar markers and search. Reachable only from Collections → Show hidden after re-authentication. Hidden is a visibility flag, not a separate vault.", hidden) { hidden = it }
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AkButton("Save", { if (name.isNotBlank()) { repo.saveCollection(col.copy(name = name.trim(), description = desc, isHidden = hidden), newCollection); editCollection = null; vm.refresh() } }, enabled = name.isNotBlank(), icon = "check")
                if (!newCollection) AkButton("Delete", { deleteCollection = col; editCollection = null }, variant = "destructive", small = true)
            }
            if (!newCollection && cols.size > 1) { Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); Text("Merge into another collection", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { cols.filter { it.id != col.id && it.recordState == "ACTIVE" }.forEach { other -> AkChip(other.name, onClick = { repo.mergeCollections(col.id, other.id); editCollection = null; vm.refresh(); vm.postToast("Merged into ${other.name}.") }, icon = "folder") } } }
        }
    }
    deleteCollection?.let { col -> ConfirmDialog("Delete collection?", "Entries and fragments in “${col.name}” will be reassigned to Unfiled. No content is deleted.", { repo.deleteCollection(col.id, false); deleteCollection = null; vm.refresh() }, { deleteCollection = null }, confirmLabel = "Delete label only", destructive = true) }
    editTag?.let { t -> var name by remember(t.id) { mutableStateOf(t.name) }
        AkSheet("Tag: ${t.name}", { editTag = null }) {
            AkTextField(name, { name = it.take(40) }, label = "Rename tag", singleLine = true)
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Rename", { repo.renameTag(t.id, name); editTag = null; vm.refresh() }, enabled = name.isNotBlank(), icon = "check"); AkButton("Delete tag", { repo.deleteTag(t.id); editTag = null; vm.refresh() }, variant = "destructive", small = true) }
            Spacer(Modifier.height(8.dp)); Text("Deleting a tag removes the label from every record; content is never deleted.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            if (tags.size > 1) { Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); Text("Merge into another tag", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { tags.filter { it.id != t.id }.forEach { other -> AkChip(other.name, onClick = { repo.mergeTags(t.id, other.id); editTag = null; vm.refresh(); vm.postToast("Merged into ${other.name}.") }) } } }
        }
    }
    editType?.let { t ->
        val isNew = types.none { it.id == t.id }
        var name by remember(t.id) { mutableStateOf(t.name) }; var icon by remember(t.id) { mutableStateOf(t.iconKey) }
        AkSheet(if (name.isBlank()) "New entry type" else "Edit entry type", { editType = null }) {
            AkTextField(name, { name = it.take(60) }, label = "Name", singleLine = true)
            Spacer(Modifier.height(8.dp)); Text("Icon", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("book-open", "feather", "brain", "lightbulb", "notebook-pen", "scroll-text", "quote", "sparkles", "heart", "flower", "orbit", "mountain").forEach { ic -> AkChip(ic.replace('-', ' '), selected = icon == ic, onClick = { icon = ic }, icon = ic) } }
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AkButton("Save", { if (name.isNotBlank()) { repo.saveEntryType(t.copy(name = name.trim(), iconKey = icon), isNew); editType = null; vm.refresh() } }, enabled = name.isNotBlank(), icon = "check")
                if (t.id in repo.entryTypes().map { it.id }) { AkButton("Archive", { repo.archiveEntryType(t.id); editType = null; vm.refresh() }, variant = "secondary", small = true) }
                if (!t.isSystem && t.id in repo.entryTypes(true).map { it.id }) { AkButton("Delete permanently", { repo.deleteEntryTypePermanently(t.id); editType = null; vm.refresh() }, variant = "destructive", small = true) }
            }
        }
    }
    editMood?.let { m -> var label by remember(m.id) { mutableStateOf(m.label) }
        AkSheet("Mood: ${m.label}", { editMood = null }) {
            AkTextField(label, { label = it.take(30) }, label = "Label", singleLine = true, supportingText = "Up to 30 characters")
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Save", { if (label.isNotBlank()) { repo.saveMood(m.copy(label = label.trim()), false); editMood = null; vm.refresh() } }, enabled = label.isNotBlank(), icon = "check"); AkButton("Delete mood", { repo.deleteMood(m.id); editMood = null; vm.refresh(); vm.postToast("Mood removed from entries; content unchanged.") }, variant = "destructive", small = true) }
        }
    }
    editTemplate?.let { t ->
        val isNew = templates.none { it.id == t.id }
        var name by remember(t.id) { mutableStateOf(t.name) }; var desc by remember(t.id) { mutableStateOf(t.description) }; var body by remember(t.id) { mutableStateOf(t.body) }; var tid by remember(t.id) { mutableStateOf(t.entryTypeId) }
        AkSheet(if (isNew) "New template" else "Edit template", { editTemplate = null }) {
            AkTextField(name, { name = it.take(60) }, label = "Template name", singleLine = true, supportingText = "${name.length}/60")
            Spacer(Modifier.height(8.dp)); AkTextField(desc, { desc = it.take(200) }, label = "Short description", singleLine = true)
            Spacer(Modifier.height(8.dp)); Text("Entry type (optional)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Any type", selected = tid == null, onClick = { tid = null }); types.filter { it.recordState == "ACTIVE" }.forEach { ty -> AkChip(ty.name, selected = tid == ty.id, onClick = { tid = ty.id }) } }
            Spacer(Modifier.height(8.dp)); AkTextField(body, { body = it }, label = "Template body", singleLine = false, minLines = 6, maxLines = 14)
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AkButton("Save", { if (name.isNotBlank()) { repo.saveTemplate(t.copy(name = name.trim(), description = desc.trim(), entryTypeId = tid, body = body), isNew); editTemplate = null; vm.refresh() } }, enabled = name.isNotBlank(), icon = "check")
                if (!isNew) AkButton(if (t.isSystem) "Archive" else "Delete", { repo.deleteTemplate(t.id); editTemplate = null; vm.refresh() }, variant = if (t.isSystem) "secondary" else "destructive", small = true)
            }
        }
    }
}
