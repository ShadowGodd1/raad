@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*

import android.os.SystemClock
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.D
import com.adnan.akos.core.Goal
import com.adnan.akos.core.Habit
import com.adnan.akos.core.HabitVersion
import com.adnan.akos.core.Milestone
import com.adnan.akos.core.Project
import com.adnan.akos.core.Repository
import com.adnan.akos.core.Routine
import com.adnan.akos.core.RoutineSession
import com.adnan.akos.core.RoutineStep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun LinearBar(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(c.surface2)) { Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(50)).background(color)) }
}

private val PROJECT_COLOURS = listOf("orange", "slate", "olive", "clay", "graphite")

// ================= Projects =================
@Composable
fun ProjectsScreen(vm: AppViewModel, onBack: () -> Unit, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val repo = vm.repo
    val projects = remember(version) { repo.listProjects(includeArchived = false) }
    var showArchived by remember { mutableStateOf(false) }
    val archived = remember(version) { repo.archivedRecords().filter { it.type == "PROJECT" } }
    AkScaffold("Projects", onBack, actions = { AkIconButton("plus", "New project", { onNavigate("tasks/project") }, tint = c.accentText) }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Text("A project groups tasks toward an outcome. Progress is completed tasks ÷ all non-cancelled tasks. Archives are visibility states; Active, Paused and Completed are workflow states.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            if (projects.isEmpty() && !showArchived) EmptyState("folder", "No projects yet", "Create a project for something with more than one step, then assign tasks to it. Deleting a project never deletes its tasks unless you explicitly choose to trash them.", actionLabel = "New project", onAction = { onNavigate("tasks/project") })
            projects.forEach { pr ->
                val (done, total) = remember(version, pr.id) { repo.projectProgress(pr) }
                val frac = if (total == 0) 0f else done.toFloat() / total
                AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { onNavigate("tasks/project/${pr.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(pr.iconKey, null, c.accentText, 19.dp) }
                        Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(pr.name, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(listOfNotNull("${pr.status.lowercase().replaceFirstChar { it.uppercase() }}", "$done of $total tasks", pr.targetDate?.let { "Target ${D.fmt(it)}" }).joinToString(" · "), style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2) }
                        AkIcon("chevron-right", null, c.muted, 18.dp)
                    }
                    if (pr.description.isNotBlank()) { Spacer(Modifier.height(5.dp)); Text(pr.description.take(140), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Spacer(Modifier.height(8.dp)); LinearBar(frac, if (pr.status == "COMPLETED") c.success else c.accentGraphic)
                }
            }
            Spacer(Modifier.height(10.dp)); AkButton(if (showArchived) "Hide archived" else "Show archived projects (${archived.size})", { showArchived = !showArchived }, variant = "tertiary", icon = "archive", small = true)
            if (showArchived) archived.forEach { a -> AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { AkIcon("folder", null, c.text2, 17.dp); Spacer(Modifier.width(8.dp)); Text(a.title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f)); AkButton("Restore", { repo.unarchiveRecord("PROJECT", a.id); vm.refresh() }, variant = "secondary", small = true) } } }
        }
    }
}

@Composable
fun ProjectDetailScreen(vm: AppViewModel, projectId: String?, onBack: () -> Unit, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val s by vm.settings.collectAsState()
    val version by vm.version.collectAsState()
    val repo = vm.repo
    val id = remember(projectId) { projectId ?: D.uuid() }
    val existing = remember(projectId, version) { projectId?.let { repo.getProject(it) } }
    val isNew = existing == null
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var icon by remember { mutableStateOf(existing?.iconKey ?: "folder") }
    var colour by remember { mutableStateOf(existing?.colourKey ?: "orange") }
    var start by remember { mutableStateOf(existing?.startDate ?: "") }
    var target by remember { mutableStateOf(existing?.targetDate ?: "") }
    var err by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var trashTasks by remember { mutableStateOf(false) }
    var showStyle by remember { mutableStateOf(false) }
    val tasks = remember(version, projectId) { projectId?.let { repo.projectTasks(it) } ?: emptyList() }
    val (done, total) = remember(version, tasks) { projectProgressOf(tasks) }
    val history = remember(version, projectId) { projectId?.let { repo.lifecycleHistory("PROJECT", it) } ?: emptyList() }
    fun save(close: Boolean = false): Project? {
        if (name.isBlank() || name.length > 80) { err = "Project names are 1–80 characters."; return null }
        if (desc.length > 5000) { err = "Project descriptions are limited to 5,000 characters."; return null }
        if (start.isNotBlank() && runCatching { LocalDate.parse(start) }.isFailure) { err = "Start date must be YYYY-MM-DD."; return null }
        if (target.isNotBlank() && runCatching { LocalDate.parse(target) }.isFailure) { err = "Target date must be YYYY-MM-DD."; return null }
        val now = D.now()
        val p = Project(id = existing?.id ?: id, name = name.trim(), description = desc, iconKey = icon, status = existing?.status ?: "ACTIVE", colourKey = colour, startDate = start.takeIf { it.isNotBlank() }, targetDate = target.ifBlank { null }, completedAt = existing?.completedAt, createdAt = existing?.createdAt ?: now, updatedAt = now, recordState = existing?.recordState ?: "ACTIVE")
        val saved = repo.saveProject(p, isNew); if (saved != null) { vm.refreshAndSchedule(); if (close) onBack() }; return saved
    }
    fun setStatus(status: String) {
        val cur = repo.getProject(projectId ?: return) ?: return
        if (status == "COMPLETED") { val (d, t) = repo.projectProgress(cur); if (d < t) { val ok = vm.postToast("Warning: ${t - d} tasks are still unfinished. Saving as Completed is a manual milestone."); } }
        repo.saveProject(cur.copy(status = status), false); vm.refreshAndSchedule()
    }
    AkScaffold(if (isNew) "New project" else "Project", onBack, actions = { if (!isNew) AkIconButton("more-horizontal", "Project actions", { confirmDelete = true }) ; AkButton("Save", { save(true) }, small = true, icon = "check") }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (!isNew && existing != null) {
                AkCard(containerColor = c.surface2, borderColor = c.surface2, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("${existing.status.lowercase().replaceFirstChar { it.uppercase() }} · $done of $total tasks", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text); if (existing.status == "COMPLETED") Text("Completed as a milestone${existing.completedAt?.let { " on ${D.fmtMillis(it, "d MMM yyyy")}" } ?: ""}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; if (existing.status != "COMPLETED") AkButton("Mark completed", { setStatus("COMPLETED") }, small = true, icon = "check"); else AkButton("Reopen", { setStatus("ACTIVE") }, variant = "secondary", small = true) }
                    Spacer(Modifier.height(8.dp)); LinearBar(if (total == 0) 0f else done.toFloat() / total, if (existing.status == "COMPLETED") c.success else c.accentGraphic)
                    Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { AkChip("Active", selected = existing.status == "ACTIVE", onClick = { setStatus("ACTIVE") }); AkChip("Paused", selected = existing.status == "PAUSED", onClick = { setStatus("PAUSED") }); AkChip("Completed", selected = existing.status == "COMPLETED", onClick = { setStatus("COMPLETED") }) }
                }
                Spacer(Modifier.height(10.dp))
            }
            AkTextField(name, { name = it.take(80) }, label = "Project name *", placeholder = "What are you bringing into being?", singleLine = true, isError = err != null && name.isBlank(), supportingText = "${name.length}/80")
            Spacer(Modifier.height(8.dp)); AkTextField(desc, { desc = it.take(5000) }, label = "Description (optional)", singleLine = false, minLines = 3, maxLines = 8, supportingText = "${desc.length}/5,000")
            Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(start, { start = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1f), label = "Start date", placeholder = "YYYY-MM-DD", singleLine = true); AkTextField(target, { target = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1f), label = "Target date", placeholder = "YYYY-MM-DD", singleLine = true) }
            Spacer(Modifier.height(8.dp)); AkCard(Modifier.fillMaxWidth(), onClick = { showStyle = true }, contentPadding = PaddingValues(12.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(icon, null, c.accentText, 18.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("Icon and colour", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text); Text("${icon.replace('-', ' ')} · ${PROJECT_COLOURS.firstOrNull { it == colour } ?: "orange"}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; AkIcon("chevron-right", null, c.muted, 18.dp) } }
            if (err != null) { Spacer(Modifier.height(8.dp)); Text(err!!, color = c.error, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(12.dp)); AkButton(if (isNew) "Create project" else "Save project", { save(true) }, icon = "check", modifier = Modifier.fillMaxWidth())
            if (!isNew && existing != null) {
                Spacer(Modifier.height(16.dp)); SectionTitle("Tasks in this project (${tasks.size})", icon = "list-checks", actionLabel = "Add task", onAction = { onNavigate("tasks/detail?projectId=${existing.id}") })
                Spacer(Modifier.height(6.dp))
                if (tasks.isEmpty()) Text("No tasks assigned yet. A task belongs to zero or one project; its project is ownership, not a link.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                tasks.forEach { t -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(10.dp)).clickable { onNavigate("tasks/detail/${t.id}") }.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon(if (t.status == "COMPLETED") "circle-check" else "circle-dashed", null, if (t.status == "COMPLETED") c.success else c.text2, 17.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(t.title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(textDecoration = if (t.status == "COMPLETED") androidx.compose.ui.text.style.TextDecoration.LineThrough else null), color = if (t.status == "COMPLETED") c.text2 else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(t.status.lowercase().replace('_', ' ') + (t.dueDate?.let { " · due ${D.fmt(it)}" } ?: ""), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }; AkIcon("chevron-right", null, c.muted, 16.dp) } }
                Spacer(Modifier.height(10.dp)); AkButton("Add a task to this project", { onNavigate("tasks/detail?projectId=${existing.id}") }, variant = "secondary", icon = "plus", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); SectionTitle("Project status history", icon = "history"); Spacer(Modifier.height(4.dp))
                if (history.isEmpty()) Text("No state changes yet. Active, Paused, Completed and lifecycle events are recorded here.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                history.forEach { (from, to, at) -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(6.dp).clip(CircleShape).background(c.accentGraphic)); Spacer(Modifier.width(8.dp)); Text((from?.let { it.lowercase() + " → " } ?: "") + to.lowercase(), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f)); Text(D.fmtMillis(at, "d MMM yyyy HH:mm"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) } }
                Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Archive", { repo.archiveProject(existing.id); vm.refresh(); onBack() }, variant = "secondary", icon = "archive", small = true); AkButton("Delete project…", { confirmDelete = true }, variant = "tertiary", small = true) }
            }
        }
    }
    if (showStyle) AkSheet("Project appearance", { showStyle = false }) {
        Text("Icon", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("folder", "target", "rocket", "library-big", "briefcase", "graduation-cap", "heart", "home", "orbit", "mountain", "sparkles", "leaf").forEach { ic -> AkChip(ic.replace('-', ' '), selected = icon == ic, onClick = { icon = ic }, icon = ic) } }
        Spacer(Modifier.height(10.dp)); Text("Colour (six colour-blind-safe choices)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { (PROJECT_COLOURS + "info").forEach { k -> AkChip(k.replaceFirstChar { it.uppercase() }, selected = colour == k, onClick = { colour = k }) } }
        Spacer(Modifier.height(10.dp)); AkButton("Done", { showStyle = false }, icon = "check")
    }
    if (confirmDelete && existing != null) ConfirmDialog("Delete project “${existing.name}”?", "Tasks are never deleted unless you choose to. By default their project is cleared and they stay in your task list. The project moves to Trash.", { repo.deleteProject(existing.id, trashTasks); confirmDelete = false; vm.refresh(); onBack() }, { confirmDelete = false }, confirmLabel = "Delete project", destructive = true)
}
private fun Repository.projectProgressOf(tasks: List<com.adnan.akos.core.Task>): Pair<Int, Int> { val all = tasks.filter { it.status != "CANCELLED" }; return all.count { it.status == "COMPLETED" } to all.size }
private fun projectProgressOf(tasks: List<com.adnan.akos.core.Task>): Pair<Int, Int> { val all = tasks.filter { it.status != "CANCELLED" }; return all.count { it.status == "COMPLETED" } to all.size }

// ================= Habits =================
@Composable
fun HabitsScreen(vm: AppViewModel, onBack: () -> Unit, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    val today = D.today(s.rolloverMinutes)
    val habits = remember(version) { repo.allHabitsRaw() }
    var undoMsg by remember { mutableStateOf<String?>(null) }; var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    LaunchedEffect(undoMsg) { if (undoMsg != null) { delay(5000); undoMsg = null; undoAction = null } }
    AkScaffold("Habits", onBack, actions = { AkIconButton("plus", "New habit", { onNavigate("tasks/habit") }, tint = c.accentText) }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (undoMsg != null) { UndoBar(undoMsg, { undoAction?.invoke(); undoMsg = null; undoAction = null }); Spacer(Modifier.height(8.dp)) }
            Text("A habit is a repeated behaviour, not a task. The system never marks a day missed: unrecorded days are “Not recorded”, and only you can set Skipped or Missed. Paused habits generate no expectations and do not break streaks.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            if (habits.isEmpty()) EmptyState("repeat", "No habits yet", "Start with one small repeated behaviour, reading ten minutes, drinking water, a short walk. Choose a schedule, a target and a unit.", actionLabel = "New habit", onAction = { onNavigate("tasks/habit") })
            habits.forEach { h ->
                val st = remember(version, today, h.id) { repo.habitStreak(h) }
                val expected = remember(version, today, h.id) { repo.expectedOn(h, today) }
                val done = remember(version, today, h.id) { repo.habitSatisfiedOn(h, today) }
                val occ = remember(version, today, h.id) { repo.occurrenceFor(h.id, today, 0) }
                val measurable = h.version?.measurementType != "BOOLEAN" && h.version?.measurementType != null
                val target = h.version?.targetValue ?: 1.0
                AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { onNavigate("tasks/habit/${h.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(h.iconKey, null, c.accentText, 19.dp) }
                        Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(h.name, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(repo.frequencyLabel(h.version) + (if (h.lifecycleState != "ACTIVE") " · ${h.lifecycleState.lowercase()}" else "") + if (expected) (if (done) " · done today" else " · expected today") else " · not scheduled today", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Text("Current streak ${st.current} · Longest ${st.longest} · ${st.total} completed", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                        if (expected && h.lifecycleState == "ACTIVE") {
                            if (measurable) Row(verticalAlignment = Alignment.CenterVertically) { AkIconButton("minus", "Void last increment for ${h.name}", { if (occ != null) { repo.voidLastHabitIncrement(h.id, today); vm.refresh() } }, iconSize = 18.dp, enabled = (occ?.valueTotal ?: 0.0) > 0); Text("${fmtNum(occ?.valueTotal ?: 0.0)}/${fmtNum(target)}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = if (done) c.success else c.text); AkIconButton("plus", "Add one ${h.version?.unitLabel ?: "unit"} to ${h.name}", { repo.addHabitIncrement(h.id, today, 1.0); vm.refreshAndSchedule() }, tint = c.accentText, iconSize = 20.dp) }
                            else Box(Modifier.size(36.dp).clip(CircleShape).background(if (done) c.success else c.surface2).border(1.5.dp, if (done) c.success else c.divider, CircleShape).clickable(role = Role.Button) { if (done) { repo.undoHabitOccurrence(h.id, today); vm.refresh(); undoMsg = "Habit unchecked"; undoAction = { repo.recordHabitOutcome(h.id, today, "COMPLETED"); vm.refresh() } } else { repo.recordHabitOutcome(h.id, today, "COMPLETED"); vm.refreshAndSchedule(); undoMsg = "Habit completed"; undoAction = { repo.undoHabitOccurrence(h.id, today); vm.refresh() } } }.semantics { contentDescription = if (done) "Mark ${h.name} not done" else "Complete ${h.name}" }, contentAlignment = Alignment.Center) { if (done) AkIcon("check", null, if (p.isDark) Color(0xFF171716) else Color.White, 18.dp) }
                        } else AkIcon("chevron-right", null, c.muted, 18.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun HabitDetailScreen(vm: AppViewModel, habitId: String?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val s by vm.settings.collectAsState(); val version by vm.version.collectAsState(); val repo = vm.repo
    val id = remember(habitId) { habitId ?: D.uuid() }
    val existing = remember(habitId, version) { habitId?.let { repo.getHabit(it) } }
    val isNew = existing == null
    val today = D.today(s.rolloverMinutes)
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var start by remember { mutableStateOf(existing?.startDate ?: today) }
    var effectiveFrom by remember { mutableStateOf(today) }
    var end by remember { mutableStateOf(existing?.endDate ?: "") }
    var freq by remember { mutableStateOf(existing?.version?.frequencyType ?: "DAILY") }
    val cfg0 = remember { runCatching { JSONObject(existing?.version?.frequencyConfig ?: "{}") }.getOrDefault(JSONObject()) }
    var weekdays by remember { mutableStateOf((cfg0.optJSONArray("weekdays")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: (1..5).toList()).toSet()) }
    var nPerWeek by remember { mutableStateOf(cfg0.optInt("n", 3).toString()) }
    var interval by remember { mutableStateOf(cfg0.optInt("n", cfg0.optInt("interval", 2)).toString()) }
    var restDays by remember { mutableStateOf((cfg0.optJSONArray("restDays")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList()).toSet()) }
    var measurement by remember { mutableStateOf(existing?.version?.measurementType ?: "BOOLEAN") }
    var target by remember { mutableStateOf(existing?.version?.targetValue?.let { fmtNum(it) } ?: "1") }
    var unit by remember { mutableStateOf(existing?.version?.unitLabel ?: "") }
    var streakEligible by remember { mutableStateOf(existing?.streakEligible ?: true) }
    var reminder by remember { mutableStateOf(if (existing != null) repo.simpleReminder("HABIT", existing.id) ?: "" else "") }
    var err by remember { mutableStateOf<String?>(null) }
    var undoMsg by remember { mutableStateOf<String?>(null) }; var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var confirmPermanent by remember { mutableStateOf(false) }
    var pendingBackfill by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showLifecycle by remember { mutableStateOf(false) }
    var habitAddAmount by remember { mutableStateOf("") }
    val measurable = measurement != "BOOLEAN"
    val reviewDays = remember(version, today, habitId) { existing?.let { repo.habitReviewDays(it, 14) } ?: emptyList() }
    val streak = remember(version, today, habitId) { existing?.let { repo.habitStreak(it) } ?: com.adnan.akos.core.Streak(0, 0, 0, 0) }
    val history = remember(version, habitId) { habitId?.let { repo.lifecycleHistory("HABIT", it) } ?: emptyList() }
    val todayOcc = remember(version, today, habitId) { existing?.let { repo.occurrenceFor(it.id, today, 0) } }
    LaunchedEffect(undoMsg) { if (undoMsg != null) { delay(5000); undoMsg = null; undoAction = null } }

    fun applyHistoryDay(date: String, outcome: String) {
        val ex = existing ?: return
        repo.recordHabitOutcome(ex.id, date, outcome, backfilled = date < today)
        if (outcome == "COMPLETED") vm.refreshAndSchedule() else vm.refresh()
        undoMsg = when (outcome) { "COMPLETED" -> "History updated"; "SKIPPED" -> "Marked skipped"; else -> "Marked missed (explicit)" }
    }
    /** Edits older than the configured backfill window require an explicit confirmation dialog. */
    fun markHistoryDay(date: String, outcome: String) {
        if (D.daysBetween(date, today) > s.habitBackfillDays) pendingBackfill = date to outcome else applyHistoryDay(date, outcome)
    }

    fun buildConfig(): String {
        val o = JSONObject()
        when (freq) { "SELECTED_WEEKDAYS" -> o.put("weekdays", JSONArray(weekdays.sorted())); "X_PER_WEEK" -> o.put("n", (nPerWeek.toIntOrNull() ?: 1).coerceIn(1, 7)); "EVERY_N_DAYS" -> o.put("n", (interval.toIntOrNull() ?: 2).coerceAtLeast(1)); "CUSTOM_INTERVAL" -> o.put("interval", (interval.toIntOrNull() ?: 2).coerceAtLeast(1)); else -> {} }
        if (restDays.isNotEmpty()) o.put("restDays", JSONArray(restDays.sorted()))
        return o.toString()
    }
    fun save(close: Boolean = false): Habit? {
        err = null
        if (name.isBlank() || name.length > 80) { err = "Habit names are 1–80 characters."; return null }
        if (desc.length > 1000) { err = "Habit descriptions are limited to 1,000 characters."; return null }
        if (runCatching { LocalDate.parse(start) }.isFailure) { err = "Start date must be YYYY-MM-DD."; return null }
        if (end.isNotBlank() && runCatching { LocalDate.parse(end) }.isFailure) { err = "End date must be YYYY-MM-DD."; return null }
        if (end.isNotBlank() && end < start) { err = "End date cannot be before the start date."; return null }
        val tv = if (measurable) target.toDoubleOrNull() else null
        if (measurable && (tv == null || tv <= 0 || tv > 1_000_000)) { err = "Measurable target must be greater than 0 and at most 1,000,000."; return null }
        if (measurable && unit.length > 20) { err = "Unit label is limited to 20 characters."; return null }
        if (freq == "SELECTED_WEEKDAYS" && weekdays.isEmpty()) { err = "Select at least one weekday."; return null }
        if (reminder.isNotBlank() && !Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(reminder)) { err = "Reminder time must be HH:mm (24-hour) or blank."; return null }
        val cfg = buildConfig(); val now = D.now()
        val changed = existing?.version?.let { it.frequencyType != freq || it.frequencyConfig != cfg || it.measurementType != measurement || it.targetValue != tv || it.unitLabel != unit.ifBlank { null } } ?: true
        if (isNew) {
            val vid = D.uuid()
            val h = Habit(id = id, name = name.trim(), description = desc, iconKey = "repeat", lifecycleState = "ACTIVE", streakEligible = streakEligible, startDate = start, endDate = end.ifBlank { null }, currentVersionId = vid, createdAt = now, updatedAt = now)
            val v = HabitVersion(vid, id, 1, start, freq, cfg, measurement, tv, unit.ifBlank { null })
            val saved = repo.saveHabit(h, v, true)
            if (saved == null) { err = "This habit could not be saved. Check the fields and limits."; return null }
            repo.setSimpleReminder("HABIT", id, reminder.ifBlank { null }, "habit_reminders"); vm.refreshAndSchedule(); if (close) onBack(); return saved
        }
        val ex = existing ?: return null
        if (runCatching { LocalDate.parse(effectiveFrom) }.isFailure) { err = "Effective date must be YYYY-MM-DD."; return null }
        if (effectiveFrom < today) { err = "Version changes can only take effect from today or a later date. Past occurrences are never rewritten."; return null }
        val eff = maxOf(today, start, effectiveFrom)
        val newV = if (changed) HabitVersion(D.uuid(), id, 0, eff, freq, cfg, measurement, tv, unit.ifBlank { null }) else null
        val saved = repo.saveHabit(ex.copy(name = name.trim(), description = desc, startDate = start, streakEligible = streakEligible, endDate = end.ifBlank { null }), newV, false)
        if (saved == null) { err = "This habit could not be saved. Check the fields and limits."; return null }
        repo.setSimpleReminder("HABIT", id, reminder.ifBlank { null }, "habit_reminders"); vm.refreshAndSchedule(); if (close) onBack(); return saved
    }
    BackHandler { if (isNew) { if (name.isBlank()) onBack() else save(true) } else onBack() }

    AkScaffold(if (isNew) "New habit" else "Habit", onBack, actions = { if (!isNew) AkIconButton("history", "Lifecycle history", { showLifecycle = true }); AkButton("Save", { save(true) }, small = true, icon = "check") }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (undoMsg != null) { UndoBar(undoMsg, { undoAction?.invoke(); undoMsg = null; undoAction = null }); Spacer(Modifier.height(8.dp)) }
            if (!isNew && existing != null) {
                AkCard(containerColor = c.surface2, borderColor = c.surface2, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("${existing.lifecycleState.lowercase().replaceFirstChar { it.uppercase() }} · version ${existing.version?.versionNumber ?: 1}", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text); Text("Current streak ${streak.current} · Longest ${streak.longest} · ${streak.total} completed · 7-day rate ${streak.weekRate}%", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2) }
                        when (existing.lifecycleState) { "ACTIVE" -> AkButton("Pause", { repo.habitLifecycle(existing.id, "PAUSED"); vm.refreshAndSchedule(); undoMsg = "Habit paused"; undoAction = { repo.habitLifecycle(existing.id, "ACTIVE"); vm.refreshAndSchedule() } }, variant = "secondary", small = true, icon = "pause"); "PAUSED" -> AkButton("Resume", { repo.habitLifecycle(existing.id, "ACTIVE"); vm.refreshAndSchedule() }, small = true, icon = "play"); else -> AkButton("Reactivate", { repo.habitLifecycle(existing.id, "ACTIVE"); vm.refreshAndSchedule() }, small = true, icon = "rotate-ccw") }
                    }
                    Spacer(Modifier.height(6.dp)); Text("Paused and retired habits generate no expected occurrences and do not break streaks. Editing frequency, target, unit or measurement applies prospectively from the chosen effective date; past occurrences are never rewritten.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (existing.lifecycleState == "ACTIVE" && repo.expectedOn(existing, today)) {
                            if (measurable) {
                                val unitLabel = existing.version?.unitLabel ?: ""
                                val targetStep = existing.version?.targetValue ?: 1.0
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AkButton("+1 $unitLabel", { repo.addHabitIncrement(existing.id, today, 1.0); vm.refreshAndSchedule(); undoMsg = "Increment added"; undoAction = { repo.voidLastHabitIncrement(existing.id, today); vm.refresh() } }, small = true, icon = "plus")
                                        AkButton("+${fmtNum(targetStep)} $unitLabel", { repo.addHabitIncrement(existing.id, today, targetStep); vm.refreshAndSchedule(); undoMsg = "Increment added"; undoAction = { repo.voidLastHabitIncrement(existing.id, today); vm.refresh() } }, variant = "secondary", small = true)
                                        AkButton("Undo last", { val voided = repo.lastActiveHabitIncrement(existing.id, today); repo.voidLastHabitIncrement(existing.id, today); vm.refresh(); undoMsg = if (voided != null) "Voided ${fmtNum(voided)} $unitLabel" else "Last increment voided"; undoAction = { if (voided != null) repo.addHabitIncrement(existing.id, today, voided); vm.refresh() } }, variant = "secondary", small = true, enabled = (todayOcc?.valueTotal ?: 0.0) > 0)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AkTextField(habitAddAmount, { habitAddAmount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(10) }, Modifier.width(112.dp), placeholder = "Amount", singleLine = true, keyboardType = KeyboardType.Decimal)
                                        AkButton("Add custom", { val v = habitAddAmount.toDoubleOrNull(); if (v != null && v > 0) { repo.addHabitIncrement(existing.id, today, v); habitAddAmount = ""; vm.refreshAndSchedule(); undoMsg = "Increment added"; undoAction = { repo.voidLastHabitIncrement(existing.id, today); vm.refresh() } } }, variant = "secondary", small = true, enabled = habitAddAmount.toDoubleOrNull()?.let { it > 0 } == true)
                                        Text("Stored as an individual increment; undo voids only the most recent one.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            else { val done = todayOcc?.outcome == "COMPLETED"; AkButton(if (done) "Completed ✓" else "Complete today", { if (done) { repo.undoHabitOccurrence(existing.id, today); vm.refresh(); undoMsg = "Habit unchecked"; undoAction = { repo.recordHabitOutcome(existing.id, today, "COMPLETED"); vm.refresh() } } else { repo.recordHabitOutcome(existing.id, today, "COMPLETED"); vm.refreshAndSchedule(); undoMsg = "Habit completed"; undoAction = { repo.undoHabitOccurrence(existing.id, today); vm.refresh() } } }, variant = if (done) "secondary" else "primary", small = true, icon = "check") }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            AkTextField(name, { name = it.take(80) }, label = "Habit name *", placeholder = "e.g. Read before bed", singleLine = true, isError = err != null && name.isBlank(), supportingText = "${name.length}/80")
            Spacer(Modifier.height(8.dp)); AkTextField(desc, { desc = it.take(1000) }, label = "Description (optional)", singleLine = false, maxLines = 4, supportingText = "${desc.length}/1,000")
            Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(start, { start = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1f), label = "Start date", placeholder = "YYYY-MM-DD", singleLine = true); AkTextField(end, { end = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1f), label = "End date (optional)", placeholder = "YYYY-MM-DD", singleLine = true) }
            if (!isNew) { Spacer(Modifier.height(6.dp)); AkTextField(effectiveFrom, { effectiveFrom = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, label = "Changes take effect from", placeholder = "YYYY-MM-DD", singleLine = true, supportingText = "Today or a later date. Frequency, target, unit and measurement changes create a new version from this date; past occurrences are never rewritten.") }
            Spacer(Modifier.height(4.dp)); AkSwitchRow("Streak eligible", "Include this habit in streak summaries.", streakEligible) { streakEligible = it }
            Spacer(Modifier.height(8.dp)); Text("Frequency", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("DAILY" to "Daily", "SELECTED_WEEKDAYS" to "Selected weekdays", "X_PER_WEEK" to "X per week", "EVERY_N_DAYS" to "Every N days", "CUSTOM_INTERVAL" to "Custom interval").forEach { (k, label) -> AkChip(label, selected = freq == k, onClick = { freq = k }) } }
            when (freq) {
                "SELECTED_WEEKDAYS" -> { Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { (1..7).forEach { wd -> AkChip(java.time.DayOfWeek.of(wd).getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH).take(2), selected = wd in weekdays, onClick = { weekdays = if (wd in weekdays) weekdays - wd else weekdays + wd }) } } }
                "X_PER_WEEK" -> { Spacer(Modifier.height(6.dp)); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Target completions per week", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); AkTextField(nPerWeek, { nPerWeek = it.filter { ch -> ch.isDigit() }.take(1) }, Modifier.width(70.dp), singleLine = true) } }
                "EVERY_N_DAYS", "CUSTOM_INTERVAL" -> { Spacer(Modifier.height(6.dp)); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Every N days from the start date", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); AkTextField(interval, { interval = it.filter { ch -> ch.isDigit() }.take(3) }, Modifier.width(80.dp), singleLine = true) } }
            }
            Spacer(Modifier.height(6.dp)); Text("Rest days (excluded from expectation)", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { (1..7).forEach { wd -> AkChip(java.time.DayOfWeek.of(wd).getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH).take(2), selected = wd in restDays, onClick = { restDays = if (wd in restDays) restDays - wd else restDays + wd }) } }
            Spacer(Modifier.height(10.dp)); Text("Measurement", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("BOOLEAN" to "Yes / no", "COUNT" to "Count", "DURATION" to "Duration", "QUANTITY" to "Quantity").forEach { (k, label) -> AkChip(label, selected = measurement == k, onClick = { measurement = k }) } }
            if (measurable) { Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(target, { target = it.filter { ch -> ch.isDigit() || ch == '.' }.take(10) }, Modifier.weight(1f), label = "Target (per occurrence)", placeholder = "e.g. 20", keyboardType = KeyboardType.Decimal, singleLine = true); AkTextField(unit, { unit = it.take(20) }, Modifier.weight(1f), label = "Unit label", placeholder = "minutes, pages, litres…", singleLine = true) }; Text("Increments are stored individually. An occurrence completes when non-voided increments reach the target; undo voids one increment without deleting it.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
            Spacer(Modifier.height(10.dp)); AkTextField(reminder, { reminder = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, label = "Daily reminder time (optional)", placeholder = "HH:mm", singleLine = true, supportingText = "Leave blank for no reminder. Skipped automatically when already completed that day.")
            if (err != null) { Spacer(Modifier.height(8.dp)); Text(err!!, color = c.error, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(10.dp)); AkButton(if (isNew) "Create habit" else "Save habit", { save(true) }, icon = "check", modifier = Modifier.fillMaxWidth())
            if (!isNew && existing != null) {
                if (!measurable || existing.version?.measurementType == "BOOLEAN") { Spacer(Modifier.height(4.dp)); Text("Changing a measurable target or unit creates a new version effective today; past occurrences keep the version they were recorded with.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                Spacer(Modifier.height(14.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); SectionTitle("Last 14 days", icon = "history"); Spacer(Modifier.height(2.dp)); Text("Unrecorded expected days are “Not recorded”, never “Missed”. You may backfill up to ${s.habitBackfillDays} days by default; older edits ask for confirmation.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(6.dp))
                reviewDays.forEach { day ->
                    val date = day.date; val isFuture = date > today; if (!day.expected && day.outcome == null) return@forEach
                    val olderThanLimit = D.daysBetween(date, today) > s.habitBackfillDays
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(D.fmt(date, "EEE d MMM"), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = c.text); val label = when (day.outcome) { "COMPLETED" -> "Completed" + (day.value?.let { if (measurable) " · ${fmtNum(it)} ${existing.version?.unitLabel ?: ""}" else "" } ?: ""); "PARTIAL" -> "Partial" + (day.value?.let { " · ${fmtNum(it)}" } ?: ""); "SKIPPED" -> "Skipped"; "MISSED" -> "Missed"; else -> if (day.expected) "Not recorded" else "Not expected" }; Text(label + (if (olderThanLimit && day.expected) " · older than backfill window" else ""), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = if (day.outcome == "COMPLETED") c.success else c.text2) }
                        if (day.expected && !isFuture) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { AkIconButton("circle-check", "Mark $date completed", { markHistoryDay(date, "COMPLETED") }, iconSize = 18.dp, tint = if (day.outcome == "COMPLETED") c.success else c.text2); AkIconButton("skip-forward", "Mark $date skipped", { markHistoryDay(date, "SKIPPED") }, iconSize = 17.dp, tint = if (day.outcome == "SKIPPED") c.accentText else c.text2); AkIconButton("x", "Mark $date missed (explicit)", { markHistoryDay(date, "MISSED") }, iconSize = 17.dp, tint = if (day.outcome == "MISSED") c.error else c.text2) }
                    }
                }
                Spacer(Modifier.height(14.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton(if (existing.lifecycleState == "RETIRED") "Retired" else "Retire habit", { repo.habitLifecycle(existing.id, "RETIRED"); vm.refreshAndSchedule() }, variant = "secondary", small = true, enabled = existing.lifecycleState != "RETIRED"); AkButton("Archive", { repo.archiveHabit(existing.id); vm.refresh(); onBack() }, variant = "secondary", small = true); AkButton("Move to Trash", { confirmPermanent = true }, variant = "tertiary", small = true) }
                Spacer(Modifier.height(6.dp)); Text("Retiring stops future expectations but keeps the habit visible in history. Archive hides it from default lists. Deleting preserves historical occurrences and removes future generated ones.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            }
        }
    }
    if (showLifecycle) AkSheet("Lifecycle history", { showLifecycle = false }) {
        if (history.isEmpty()) Text("No lifecycle changes yet.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        history.forEach { (from, to, at) -> Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(6.dp).clip(CircleShape).background(c.accentGraphic)); Spacer(Modifier.width(8.dp)); Text((from?.let { it.lowercase() + " → " } ?: "") + to.lowercase(), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f)); Text(D.fmtMillis(at, "d MMM yyyy HH:mm"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) } }
    }
    if (confirmPermanent && existing != null) ConfirmDialog("Move habit to Trash?", "“${existing.name}” will be hidden from your habits for ${s.trashRetentionDays} days. Its completed occurrences and activity events are preserved in history. Nothing is erased now.", { repo.trashHabit(existing.id); confirmPermanent = false; vm.refresh(); onBack() }, { confirmPermanent = false }, confirmLabel = "Move to Trash", destructive = true)
    pendingBackfill?.let { (date, outcome) ->
        val label = when (outcome) { "COMPLETED" -> "completed"; "SKIPPED" -> "skipped"; else -> "missed" }
        ConfirmDialog("Backfill outside the window?", "This date is older than your ${s.habitBackfillDays}-day backfill window. Recording it as $label marks the change as BACKFILLED and recalculates affected streaks. Record it anyway?", { applyHistoryDay(date, outcome); pendingBackfill = null }, { pendingBackfill = null }, confirmLabel = "Backfill")
    }
}

// ================= Routines =================
@Composable
fun RoutinesScreen(vm: AppViewModel, onBack: () -> Unit, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    // Load full routines (with steps) for the cards; activeRoutines() is a lightweight base query used by the calendar.
    val routines = remember(version) { repo.activeRoutines().map { r -> repo.getRoutine(r.id) ?: r } }
    val today = D.today(s.rolloverMinutes)
    AkScaffold("Routines", onBack, actions = { AkIconButton("plus", "New routine", { onNavigate("tasks/routine") }, tint = c.accentText) }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Text("A routine is an ordered checklist you run as a persistent session. Start, pause, resume, skip, complete or abandon; the timer and step states survive app close and process death. Finishing writes one completion for the scheduled date.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            if (routines.isEmpty()) EmptyState("list-checks", "No routines yet", "Create a reusable sequence for a morning, an evening, a study session or winding down. Add custom steps or link tasks and habits.", actionLabel = "New routine", onAction = { onNavigate("tasks/routine") })
            routines.forEach { r ->
                val open = remember(version, r.id) { repo.openRoutineSession(r.id) }
                val doneToday = remember(version, r.id) { repo.routineCompletedOn(r.id, today) }
                val streak = remember(version, r.id) { runCatching { repo.routineStreak() }.getOrNull()?.takeIf { r.streakEligible } }
                AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { onNavigate("tasks/routine/${r.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("list-checks", null, c.accentText, 19.dp) }
                        Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(r.name, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); Text("${r.steps.size} ${if (r.steps.size == 1) "step" else "steps"} · ${r.lifecycleState.lowercase()}" + (r.estimatedMinutes?.let { " · ~${it} min" } ?: "") + (if (doneToday) " · completed today" else ""), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                        if (open != null) AkButton(if (open.state == "PAUSED") "Resume" else "Continue", { onNavigate("tasks/routine/run/${open.id}") }, small = true, icon = if (open.state == "PAUSED") "play" else "timer") else AkButton(if (doneToday) "Done today" else "Start", { val ses = repo.startRoutineSession(r.id); if (ses != null) onNavigate("tasks/routine/run/${ses.id}") else vm.postToast("Add at least one step before starting.") }, small = true, icon = if (doneToday) "check" else "play", variant = if (doneToday) "secondary" else "primary", enabled = !doneToday && r.steps.isNotEmpty() && r.lifecycleState == "ACTIVE")
                    }
                    if (r.description.isNotBlank()) { Spacer(Modifier.height(5.dp)); Text(r.description.take(140), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

@Composable
fun RoutineDetailScreen(vm: AppViewModel, routineId: String?, onBack: () -> Unit, onOpenRunner: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    val id = remember(routineId) { routineId ?: D.uuid() }
    val existing = remember(routineId, version) { routineId?.let { repo.getRoutine(it) } }
    val isNew = existing == null
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var minutes by remember { mutableStateOf(existing?.estimatedMinutes?.toString() ?: "") }
    var streakEligible by remember { mutableStateOf(existing?.streakEligible ?: true) }
    val steps = remember(routineId) { mutableStateListOf<RoutineStep>().also { l -> existing?.steps?.forEach { l.add(it) } } }
    var newStep by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var editingStep by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val tasks = remember(version) { repo.allTasksRaw().filter { it.status !in setOf("COMPLETED", "CANCELLED") }.take(80) }
    val habits = remember(version) { repo.allHabitsRaw() }
    val openSession = remember(version, routineId) { routineId?.let { repo.openRoutineSession(it) } }
    val completions = remember(version, routineId) { routineId?.let { repo.routineCompletions(it) } ?: emptyList() }
    fun save(close: Boolean = false): Routine? {
        err = null
        if (name.isBlank() || name.length > 80) { err = "Routine names are 1–80 characters."; return null }
        if (steps.size > 50) { err = "A routine can have at most 50 steps."; return null }
        if (steps.any { it.title.isBlank() || it.title.length > 120 }) { err = "Each step needs a title of 1–120 characters."; return null }
        val now = D.now()
        val r = Routine(id = existing?.id ?: id, name = name.trim(), description = desc.take(1000), estimatedMinutes = minutes.toIntOrNull()?.takeIf { it > 0 }, lifecycleState = existing?.lifecycleState ?: "ACTIVE", streakEligible = streakEligible, createdAt = existing?.createdAt ?: now, updatedAt = now, recordState = existing?.recordState ?: "ACTIVE")
        val saved = repo.saveRoutine(r, steps.toList(), isNew); if (saved == null) { err = "This routine could not be saved. Check the fields and limits."; return null }; vm.refreshAndSchedule(); if (close) onBack(); return saved
    }
    AkScaffold(if (isNew) "New routine" else "Routine", onBack, actions = { AkButton("Save", { save(true) }, small = true, icon = "check") }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (!isNew && existing != null) {
                AkCard(containerColor = c.surface2, borderColor = c.surface2, contentPadding = PaddingValues(12.dp)) {
                    Text("${existing.lifecycleState.lowercase().replaceFirstChar { it.uppercase() }} · ${steps.size} steps · streak eligible: ${if (existing.streakEligible) "yes" else "no"}", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (existing.lifecycleState == "ACTIVE") { if (openSession != null) AkButton(if (openSession.state == "PAUSED") "Resume session" else "Continue session", { onOpenRunner(openSession.id) }, small = true, icon = "timer") else AkButton("Start routine", { val ses = repo.startRoutineSession(existing.id); if (ses != null) onOpenRunner(ses.id) else vm.postToast("Save at least one step first.") }, small = true, icon = "play", enabled = existing.steps.isNotEmpty()); AkButton("Pause routine", { repo.routineLifecycle(existing.id, "PAUSED"); vm.refresh() }, variant = "secondary", small = true, icon = "pause") }
                        else AkButton("Resume routine", { repo.routineLifecycle(existing.id, "ACTIVE"); vm.refresh() }, small = true, icon = "play")
                    }
                    Spacer(Modifier.height(6.dp)); Text("Paused routines do not appear as due and generate no expected days. A session can be paused or abandoned without changing the routine's lifecycle.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                }
                Spacer(Modifier.height(10.dp))
            }
            AkTextField(name, { name = it.take(80) }, label = "Routine name *", placeholder = "e.g. Morning reset", singleLine = true, isError = err != null && name.isBlank(), supportingText = "${name.length}/80")
            Spacer(Modifier.height(8.dp)); AkTextField(desc, { desc = it.take(1000) }, label = "Description (optional)", singleLine = false, maxLines = 4)
            Spacer(Modifier.height(8.dp)); AkTextField(minutes, { minutes = it.filter { ch -> ch.isDigit() }.take(4) }, label = "Estimated duration in minutes (optional)", placeholder = "e.g. 15", singleLine = true, keyboardType = KeyboardType.Number)
            Spacer(Modifier.height(4.dp)); AkSwitchRow("Streak eligible", "Routine completions count toward the Routine streak.", streakEligible) { streakEligible = it }
            Spacer(Modifier.height(10.dp)); SectionTitle("Steps (${steps.size}/50)", icon = "list-checks"); Spacer(Modifier.height(4.dp))
            Text("Steps run in this order. A step can be a custom checklist item or a reference to a task or habit. A linked habit is never recorded automatically unless “Also record this habit” is on.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(6.dp))
            steps.forEachIndexed { idx, st ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(10.dp)).padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${idx + 1}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text2, modifier = Modifier.width(22.dp))
                    Column(Modifier.weight(1f).clickable { editingStep = idx }) { Text(st.title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); val link = when (st.linkedRecordType) { "TASK" -> "Task: " + (tasks.firstOrNull { it.id == st.linkedRecordId }?.title ?: "linked task"); "HABIT" -> "Habit: " + (habits.firstOrNull { it.id == st.linkedRecordId }?.name ?: "linked habit") + if (st.alsoRecordHabit) " · also records habit" else ""; else -> "Custom step" }; Text(link, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    AkIconButton("arrow-up", "Move step ${idx + 1} up", { if (idx > 0) { val x = steps.removeAt(idx); steps.add(idx - 1, x) } }, enabled = idx > 0, iconSize = 16.dp)
                    AkIconButton("arrow-down", "Move step ${idx + 1} down", { if (idx < steps.lastIndex) { val x = steps.removeAt(idx); steps.add(idx + 1, x) } }, enabled = idx < steps.lastIndex, iconSize = 16.dp)
                    AkIconButton("trash-2", "Remove step ${idx + 1}", { steps.removeAt(idx) }, iconSize = 16.dp)
                }
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) { AkTextField(newStep, { newStep = it.take(120) }, Modifier.weight(1f), placeholder = "Add a step…", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { if (newStep.isNotBlank() && steps.size < 50) { steps.add(RoutineStep(D.uuid(), existing?.id ?: id, newStep.trim(), steps.size)); newStep = "" } else if (steps.size >= 50) vm.postToast("A routine can have at most 50 steps.") }, variant = "secondary", small = true, enabled = newStep.isNotBlank() && steps.size < 50) }
            if (err != null) { Spacer(Modifier.height(8.dp)); Text(err!!, color = c.error, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(10.dp)); AkButton(if (isNew) "Create routine" else "Save routine", { save(true) }, icon = "check", modifier = Modifier.fillMaxWidth())
            if (!isNew && existing != null) {
                Spacer(Modifier.height(14.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); SectionTitle("Completion history (${completions.size})", icon = "history"); Spacer(Modifier.height(4.dp))
                if (completions.isEmpty()) Text("No finished sessions yet. Each finished session writes one completion for its scheduled date and one ROUTINE_COMPLETED event.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                completions.take(20).forEach { (date, at) -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(6.dp).clip(CircleShape).background(c.success)); Spacer(Modifier.width(8.dp)); Text(D.fmt(date, "EEE d MMM yyyy"), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f)); Text(D.fmtMillis(at, "HH:mm"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) } }
                Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Archive", { repo.archiveRoutine(existing.id); vm.refresh(); onBack() }, variant = "secondary", icon = "archive", small = true); AkButton("Move to Trash", { confirmDelete = true }, variant = "tertiary", small = true) }
            }
        }
    }
    editingStep?.let { idx ->
        val st = steps.getOrNull(idx) ?: return@let
        var stTitle by remember(idx, steps.size) { mutableStateOf(st.title) }
        var linkType by remember(idx) { mutableStateOf(st.linkedRecordType) }
        var linkId by remember(idx) { mutableStateOf(st.linkedRecordId) }
        var alsoHabit by remember(idx) { mutableStateOf(st.alsoRecordHabit) }
        AkSheet("Edit step ${idx + 1}", { editingStep = null }) {
            AkTextField(stTitle, { stTitle = it.take(120) }, label = "Step title", singleLine = true, supportingText = "1–120 characters")
            Spacer(Modifier.height(8.dp)); Text("Linked record (optional)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { AkChip("None", selected = linkType == null, onClick = { linkType = null; linkId = null; alsoHabit = false }); AkChip("Task", selected = linkType == "TASK", onClick = { linkType = "TASK"; linkId = tasks.firstOrNull()?.id; alsoHabit = false }); AkChip("Habit", selected = linkType == "HABIT", onClick = { linkType = "HABIT"; linkId = habits.firstOrNull()?.id }) }
            if (linkType == "TASK") { Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { tasks.take(12).forEach { t -> AkChip(t.title.take(28), selected = linkId == t.id, onClick = { linkId = t.id }) } }; if (tasks.isEmpty()) Text("No open tasks to link. A routine never silently completes a linked task.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
            if (linkType == "HABIT") { Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { habits.forEach { h -> AkChip(h.name.take(28), selected = linkId == h.id, onClick = { linkId = h.id }) } }; AkSwitchRow("Also record this habit", "When this step is completed, write one completed habit occurrence for the routine's scheduled date. Off by default; a routine never silently records a habit.", alsoHabit) { alsoHabit = it } }
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Update step", { if (stTitle.isNotBlank()) { steps[idx] = st.copy(title = stTitle.trim(), linkedRecordType = linkType, linkedRecordId = if (linkType == null) null else linkId, alsoRecordHabit = linkType == "HABIT" && alsoHabit); editingStep = null } }, enabled = stTitle.isNotBlank(), icon = "check"); AkButton("Delete step", { steps.removeAt(idx); editingStep = null }, variant = "destructive", small = true) }
        }
    }
    if (confirmDelete && existing != null) ConfirmDialog("Move routine to Trash?", "“${existing.name}” moves to Trash for ${s.trashRetentionDays} days. Completion history and activity events are preserved; future generated sessions stop.", { repo.trashRoutine(existing.id); confirmDelete = false; vm.refresh(); onBack() }, { confirmDelete = false }, confirmLabel = "Move to Trash", destructive = true)
}

@Composable
fun RoutineRunnerScreen(vm: AppViewModel, sessionId: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState(); val repo = vm.repo
    val session = remember(sessionId, version) { repo.getRoutineSession(sessionId) }
    val routine = remember(session?.routineId, version) { session?.let { repo.getRoutine(it.routineId) } }
    var tick by remember { mutableIntStateOf(0) }
    var confirmAbandon by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    LaunchedEffect(sessionId) { while (true) { delay(1000); tick++ } }
    if (session == null || routine == null) { EmptyState("timer", "Session not found", "The session may have been removed."); return }
    val elapsed = remember(tick, session.state, session.pausedTotalMs, session.runningSinceElapsedMs) { if (session.state == "RUNNING" && session.runningSinceElapsedMs != null) session.pausedTotalMs + (SystemClock.elapsedRealtime() - session.runningSinceElapsedMs).coerceAtLeast(0) else session.pausedTotalMs }
    val total = session.steps.size; val doneCount = session.steps.count { it.state == "COMPLETED" }; val skipped = session.steps.count { it.state == "SKIPPED" }
    val stepsById = routine.steps.associateBy { it.id }
    val mm = elapsed / 60000; val ss = (elapsed / 1000) % 60; val timer = "%02d:%02d".format(mm, ss)
    BackHandler { onBack() }
    AkScaffold(routine.name, onBack, subtitle = "Session · ${session.scheduledDate}") { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            AkCard(containerColor = c.text, borderColor = c.text, contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(session.state.lowercase().replaceFirstChar { it.uppercase() }, style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentOnInverse); Spacer(Modifier.height(4.dp)); Text(timer, style = androidx.compose.material3.MaterialTheme.typography.displayMedium.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 40.sp), color = c.bg); Text("$doneCount of $total steps completed" + (if (skipped > 0) " · $skipped skipped" else ""), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily), color = c.bg.copy(alpha = 0.8f)) }
                    AkIconButton(if (session.state == "RUNNING") "pause" else if (session.state == "PAUSED") "play" else "timer", if (session.state == "RUNNING") "Pause session" else "Resume session", { if (session.state == "RUNNING") repo.pauseRoutineSession(session.id) else if (session.state == "PAUSED") repo.resumeRoutineSession(session.id); vm.refresh() }, tint = c.bg, filled = false, iconSize = 30.dp)
                }
                Spacer(Modifier.height(8.dp)); LinearBar(if (total == 0) 0f else (doneCount + skipped).toFloat() / total, c.accentOnInverse)
            }
            Spacer(Modifier.height(6.dp)); Text("Elapsed time uses stored accumulations and elapsed-realtime, so pause/resume survives app close and process death. Leaving this screen keeps the session running.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(12.dp)); SectionTitle("Steps", icon = "list-checks"); Spacer(Modifier.height(6.dp))
            val orderedSteps = routine.steps.sortedBy { it.sortOrder }
            orderedSteps.forEachIndexed { idx, rstep ->
                val sstep = session.steps.firstOrNull { it.routineStepId == rstep.id }
                val state = sstep?.state ?: "PENDING"; val isCurrent = session.currentStepId == rstep.id && session.state != "COMPLETED" && session.state != "ABANDONED"
                AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), containerColor = if (isCurrent) c.accentSoft else c.surface, borderColor = if (isCurrent) c.accentGraphic else c.divider, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(30.dp).clip(CircleShape).background(if (state == "COMPLETED") c.success else if (state == "SKIPPED") c.surface2 else c.surface).border(1.dp, if (state == "COMPLETED" || state == "SKIPPED") c.success else c.divider, CircleShape), contentAlignment = Alignment.Center) { when (state) { "COMPLETED" -> AkIcon("check", null, if (p.isDark) Color(0xFF171716) else Color.White, 16.dp); "SKIPPED" -> AkIcon("skip-forward", null, c.text2, 14.dp); else -> Text("${idx + 1}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text2) } }
                        Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(rstep.title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, textDecoration = if (state == "COMPLETED") androidx.compose.ui.text.style.TextDecoration.LineThrough else null), color = if (state == "COMPLETED" || state == "SKIPPED") c.text2 else c.text); if (rstep.linkedRecordType != null) Text(rstep.linkedRecordType.lowercase() + " linked" + if (rstep.linkedRecordType == "HABIT" && rstep.alsoRecordHabit) " · records habit" else "", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2); if (state == "SKIPPED") Text("Skipped", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
                        if (session.state in setOf("RUNNING", "PAUSED") && state == "PENDING" && sstep != null) { AkButton("Complete", { repo.completeRoutineStep(session.id, sstep.id, rstep.linkedRecordType == "HABIT" && rstep.alsoRecordHabit); vm.refreshAndSchedule() }, small = true, variant = if (isCurrent) "primary" else "secondary", icon = "check"); Spacer(Modifier.width(2.dp)); AkIconButton("skip-forward", "Skip ${rstep.title}", { repo.skipRoutineStep(session.id, sstep.id); vm.refreshAndSchedule() }, iconSize = 18.dp) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (session.state in setOf("RUNNING", "PAUSED")) {
                AkButton("Finish routine", { confirmFinish = true }, icon = "check", modifier = Modifier.fillMaxWidth(), enabled = total > 0)
                Spacer(Modifier.height(8.dp)); AkButton("Abandon session", { confirmAbandon = true }, variant = "tertiary", modifier = Modifier.fillMaxWidth())
                if (session.steps.any { it.state == "PENDING" }) Text("You can finish with pending steps; they remain pending in the session record. Finishing writes one routine completion for ${session.scheduledDate}.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.padding(top = 6.dp))
            } else if (session.state == "COMPLETED") {
                Text("Routine completed. This session is now part of your history and the Routine streak.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.success)
                Spacer(Modifier.height(8.dp)); AkButton("Back to routines", onBack, variant = "secondary", icon = "arrow-left")
            } else {
                Text("Session ${session.state.lowercase()}. No routine completion was recorded.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                Spacer(Modifier.height(8.dp)); AkButton("Back to routines", onBack, variant = "secondary", icon = "arrow-left")
            }
        }
    }
    if (confirmFinish) ConfirmDialog("Finish this routine?", "One completion is written for ${session.scheduledDate}. Pending steps stay recorded as pending. If you want to continue later, pause instead.", { repo.finishRoutineSession(session.id); confirmFinish = false; vm.refreshAndSchedule(); onBack() }, { confirmFinish = false }, confirmLabel = "Finish routine")
    if (confirmAbandon) ConfirmDialog("Abandon this session?", "The session ends as ABANDONED and no routine completion is recorded. You can start a fresh session afterwards.", { repo.abandonRoutineSession(session.id); confirmAbandon = false; vm.refresh(); onBack() }, { confirmAbandon = false }, confirmLabel = "Abandon session", destructive = true)
}

// ================= Goals =================
@Composable
fun GoalsScreen(vm: AppViewModel, onBack: () -> Unit, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val repo = vm.repo
    val goals = remember(version) { repo.listGoals() }
    var filter by remember { mutableStateOf("ALL") }
    val shown = if (filter == "ALL") goals else goals.filter { it.lifecycleState == filter }
    AkScaffold("Goals", onBack, actions = { AkIconButton("plus", "New goal", { onNavigate("tasks/goal") }, tint = c.accentText) }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Text("Goals move through Draft, Active, Achieved, Paused and Abandoned. New goals start as drafts. Reopening an achieved or abandoned goal preserves all earlier history; archive and trash are separate visibility states.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(6.dp)); ChipRow(listOf("ALL" to "All", "DRAFT" to "Draft", "ACTIVE" to "Active", "ACHIEVED" to "Achieved", "PAUSED" to "Paused", "ABANDONED" to "Abandoned"), filter, { filter = it })
            Spacer(Modifier.height(6.dp))
            if (shown.isEmpty()) EmptyState("target", "No goals here yet", "A goal is a direction you choose, not a score. Create one as a draft, then shape its milestones or numeric target when you are ready.", actionLabel = "New goal", onAction = { onNavigate("tasks/goal") })
            shown.forEach { g ->
                val prog = remember(version, g.id) { repo.goalProgress(g) }
                AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { onNavigate("tasks/goal/${g.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(if (g.lifecycleState == "ACHIEVED") "trophy" else "target", null, c.accentText, 19.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(g.title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(listOfNotNull(g.lifecycleState.lowercase().replaceFirstChar { it.uppercase() }, g.progressType.lowercase().replace('_', ' '), g.targetDate?.let { "target ${D.fmt(it)}" }, g.category.takeIf { it.isNotBlank() }).joinToString(" · "), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; if (g.lifecycleState == "ACHIEVED") AkIcon("badge-check", "Achieved", c.success, 20.dp) }
                    Spacer(Modifier.height(8.dp)); LinearBar(prog.toFloat(), if (g.lifecycleState == "ACHIEVED") c.success else c.accentGraphic)
                    Spacer(Modifier.height(5.dp)); Text(when (g.progressType) { "NUMERIC_TARGET" -> "${fmtNum(g.currentValue ?: 0.0)} of ${fmtNum(g.targetValue ?: 0.0)} ${g.unitLabel ?: ""}"; else -> "${g.milestones.count { it.completedAt != null }} of ${g.milestones.size} milestones" } + " · ${(prog * 100).toInt()}%", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                }
            }
        }
    }
}

@Composable
fun GoalDetailScreen(vm: AppViewModel, goalId: String?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val s by vm.settings.collectAsState()
    val version by vm.version.collectAsState(); val repo = vm.repo
    val today = D.parse(D.today(s.rolloverMinutes))
    val id = remember(goalId) { goalId ?: D.uuid() }
    val existing = remember(goalId, version) { goalId?.let { repo.getGoal(it) } }
    val isNew = existing == null
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "") }
    var progressType by remember { mutableStateOf(existing?.progressType ?: "CHECKLIST") }
    var targetValue by remember { mutableStateOf(existing?.targetValue?.let { fmtNum(it) } ?: "") }
    var currentValue by remember { mutableStateOf(existing?.currentValue?.let { fmtNum(it) } ?: "") }
    var unit by remember { mutableStateOf(existing?.unitLabel ?: "") }
    val initialRecurring = existing?.recurringTarget
    var recurringFrequency by remember { mutableStateOf(initialRecurring?.frequency ?: "NONE") }
    var recurringTargetText by remember { mutableStateOf(initialRecurring?.target?.let { formatGoalAmount(it) } ?: "") }
    var start by remember { mutableStateOf(existing?.startDate ?: "") }
    var targetDate by remember { mutableStateOf(existing?.targetDate ?: "") }
    val milestones = remember(goalId) { mutableStateListOf<Milestone>().also { l -> existing?.milestones?.forEach { l.add(it) } } }
    var newMilestone by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var achievedPrompt by remember { mutableStateOf(false) }
    var valuePrompt by remember { mutableStateOf(false) }
    var showLinks by remember { mutableStateOf(false) }
    val links = remember(version, goalId) { mutableStateListOf<com.adnan.akos.core.LinkView>().also { l -> if (goalId != null) l.addAll(repo.linksFor("GOAL", goalId)) } }
    var linkPicker by remember { mutableStateOf(false) }
    var undoMsg by remember { mutableStateOf<String?>(null) }; var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val history = remember(version, goalId) { goalId?.let { repo.goalHistory(it) } ?: emptyList() }
    val currentGoal = remember(version, goalId) { goalId?.let { repo.getGoal(it) } }
    // Only computed when the saved goal is ACTIVE or ACHIEVED, numeric and has a valid recurring target; otherwise null and nothing is shown.
    val goalStreak = remember(version, today, currentGoal) { currentGoal?.let { repo.goalStreak(it, today) } }
    LaunchedEffect(undoMsg) { if (undoMsg != null) { delay(5000); undoMsg = null; undoAction = null } }

    fun buildRecurring(): RecurringTarget? = if (progressType == "NUMERIC_TARGET" && recurringFrequency != "NONE") RecurringTarget.of(recurringFrequency, recurringTargetText.toDoubleOrNull()) else null
    fun buildGoal(existingState: String = existing?.lifecycleState ?: "DRAFT"): Goal {
        val now = D.now()
        return Goal(id = existing?.id ?: id, title = title.trim(), description = desc, category = category.trim(), lifecycleState = existingState, progressType = progressType, targetValue = targetValue.toDoubleOrNull(), currentValue = currentValue.toDoubleOrNull(), unitLabel = unit.takeIf { it.isNotBlank() }, startDate = start.takeIf { it.isNotBlank() }, targetDate = targetDate.takeIf { it.isNotBlank() }, achievedAt = existing?.achievedAt, createdAt = existing?.createdAt ?: now, updatedAt = now, recordState = existing?.recordState ?: "ACTIVE", recurringTarget = buildRecurring())
    }
    fun validate(): String? {
        if (title.isBlank() || title.length > 120) return "Goal titles are 1–120 characters."
        if (desc.length > 5000) return "Goal descriptions are limited to 5,000 characters."
        if (milestones.size > 50) return "A goal can have at most 50 milestones."
        if (milestones.any { it.title.isBlank() || it.title.length > 200 }) return "Milestone titles are 1–200 characters."
        if (start.isNotBlank() && runCatching { LocalDate.parse(start) }.isFailure) return "Start date must be YYYY-MM-DD."
        if (targetDate.isNotBlank() && runCatching { LocalDate.parse(targetDate) }.isFailure) return "Target date must be YYYY-MM-DD."
        if (progressType == "NUMERIC_TARGET") { val tv = targetValue.toDoubleOrNull(); if (tv == null || tv <= 0) return "Numeric goals need a target greater than 0."; if (currentValue.isNotBlank() && currentValue.toDoubleOrNull() == null) return "Current value must be a number."; if (recurringFrequency != "NONE") { val rv = recurringTargetText.toDoubleOrNull(); if (rv == null || !rv.isFinite() || rv <= 0.0 || rv > RecurringTarget.MAX_TARGET) return "Recurring target needs an amount greater than 0. Choose No recurring target to turn it off." } }
        return null
    }
    fun save(close: Boolean = false): Goal? {
        err = validate(); if (err != null) return null
        val saved = repo.saveGoal(buildGoal(), isNew, milestones.toList()); if (saved == null) { err = "This goal could not be saved."; return null }; vm.refreshAndSchedule(); if (close) onBack(); return saved
    }
    fun changeState(newState: String, note: String = "") {
        val gid = goalId ?: return
        val old = currentGoal?.lifecycleState
        // Persist any pending edits first so the state change applies to current fields.
        if (validate() == null) repo.saveGoal(buildGoal(old ?: "DRAFT"), false, milestones.toList())
        if (repo.updateGoalState(gid, newState, note)) { vm.refreshAndSchedule(); undoMsg = "Goal moved to ${newState.lowercase()}"; undoAction = { if (old != null) { repo.updateGoalState(gid, old); vm.refresh() } } }
    }
    AkScaffold(if (isNew) "New goal" else "Goal", onBack, actions = { if (!isNew) AkIconButton("more-horizontal", "Goal actions", { confirmDelete = true }); AkButton("Save", { save(true) }, small = true, icon = "check") }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (undoMsg != null) { UndoBar(undoMsg, { undoAction?.invoke(); undoMsg = null; undoAction = null }); Spacer(Modifier.height(8.dp)) }
            if (!isNew && currentGoal != null) {
                AkCard(containerColor = c.surface2, borderColor = c.surface2, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("${currentGoal.lifecycleState.lowercase().replaceFirstChar { it.uppercase() }}" + (currentGoal.achievedAt?.let { " · ${D.fmtMillis(it, "d MMM yyyy")}" } ?: "") + " · ${(repo.goalProgress(currentGoal) * 100).toInt()}%", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text); Text("Lifecycle changes are append-only; reopening preserves earlier history.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                        when (currentGoal.lifecycleState) { "DRAFT" -> AkButton("Activate", { changeState("ACTIVE") }, small = true, icon = "play"); "ACTIVE" -> AkButton("Achieved", { achievedPrompt = true }, small = true, icon = "trophy"); "PAUSED" -> AkButton("Resume", { changeState("ACTIVE") }, small = true, icon = "play"); "ACHIEVED", "ABANDONED" -> AkButton("Reopen", { changeState("ACTIVE", "Reopened by user") }, variant = "secondary", small = true, icon = "rotate-ccw"); else -> {} }
                    }
                    if (currentGoal.lifecycleState == "ACTIVE") { Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { AkButton("Pause", { changeState("PAUSED") }, variant = "secondary", small = true, icon = "pause"); AkButton("Abandon", { changeState("ABANDONED", "Deliberately abandoned") }, variant = "tertiary", small = true, icon = "x"); AkButton("Mark achieved", { achievedPrompt = true }, variant = "secondary", small = true, icon = "trophy") } }
                    Spacer(Modifier.height(8.dp)); LinearBar(repo.goalProgress(currentGoal).toFloat(), if (currentGoal.lifecycleState == "ACHIEVED") c.success else c.accentGraphic)
                }
                // A goal shows a recurring target and streak only when both are real: ACTIVE or ACHIEVED, numeric, and a saved recurring target.
                val savedRecurring = currentGoal.recurringTarget
                if (goalStreak != null && savedRecurring != null) {
                    val unitSuffix = currentGoal.unitLabel?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                    Spacer(Modifier.height(8.dp))
                    AkCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("repeat", null, c.accentText, 18.dp) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Recurring target", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text)
                                Text("${formatGoalAmount(savedRecurring.target)}$unitSuffix per ${goalStreak.periodUnit}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                            }
                            if (goalStreak.currentPeriodMet) AkIcon("circle-check", "Recurring target met ${goalStreak.thisPeriodLabel}", c.success, 19.dp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("${formatGoalAmount(goalStreak.currentPeriodAmount)} / ${formatGoalAmount(savedRecurring.target)}$unitSuffix ${goalStreak.thisPeriodLabel}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text)
                        Spacer(Modifier.height(6.dp))
                        LinearBar((goalStreak.currentPeriodAmount / savedRecurring.target).coerceIn(0.0, 1.0).toFloat(), if (goalStreak.currentPeriodMet) c.success else c.accentGraphic)
                        Spacer(Modifier.height(6.dp))
                        Text(goalStreak.summary, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                        Spacer(Modifier.height(2.dp))
                        Text("Only increases saved with Save progress count. A ${goalStreak.periodUnit} that is not met yet does not break the streak.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            AkTextField(title, { title = it.take(120) }, label = "Goal title *", placeholder = "What are you moving toward?", singleLine = false, maxLines = 2, isError = err != null && title.isBlank(), supportingText = "${title.length}/120")
            Spacer(Modifier.height(8.dp)); AkTextField(desc, { desc = it.take(5000) }, label = "Description (optional)", singleLine = false, minLines = 2, maxLines = 6, supportingText = "${desc.length}/5,000")
            Spacer(Modifier.height(8.dp)); AkTextField(category, { category = it.take(60) }, label = "Category (optional)", placeholder = "e.g. Craft, Faith, Health, Learning", singleLine = true)
            Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(start, { start = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1f), label = "Start date", placeholder = "YYYY-MM-DD", singleLine = true); AkTextField(targetDate, { targetDate = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1f), label = "Target date", placeholder = "YYYY-MM-DD", singleLine = true) }
            Spacer(Modifier.height(8.dp)); Text("Progress type", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("CHECKLIST" to "Checklist", "MILESTONE_BASED" to "Milestone-based", "NUMERIC_TARGET" to "Numeric target").forEach { (k, label) -> AkChip(label, selected = progressType == k, onClick = { progressType = k }) } }
            if (progressType == "NUMERIC_TARGET") {
                Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(currentValue, { currentValue = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' }.take(12) }, Modifier.weight(1f), label = "Current value", placeholder = "0", keyboardType = KeyboardType.Decimal, singleLine = true); AkTextField(targetValue, { targetValue = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) }, Modifier.weight(1f), label = "Target value *", placeholder = "100", keyboardType = KeyboardType.Decimal, singleLine = true); AkTextField(unit, { unit = it.take(20) }, Modifier.weight(1f), label = "Unit", placeholder = "pages", singleLine = true) }
                Spacer(Modifier.height(8.dp)); Text("Recurring target (optional)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
                Spacer(Modifier.height(2.dp)); Text("Choose how often you intend to add to this goal. A streak is shown only while a recurring target is set and the goal is active or achieved.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AkChip("No recurring target", selected = recurringFrequency == "NONE", onClick = { recurringFrequency = "NONE" })
                    listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (k, label) -> AkChip(label, selected = recurringFrequency == k, onClick = { recurringFrequency = k }) }
                }
                if (recurringFrequency != "NONE") {
                    val periodWord = when (recurringFrequency) { "DAILY" -> "day"; "WEEKLY" -> "week"; else -> "month" }
                    val unitHint = unit.takeIf { it.isNotBlank() }?.let { " The unit above ($it) is used for display." } ?: ""
                    Spacer(Modifier.height(6.dp))
                    AkTextField(recurringTargetText, { recurringTargetText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) }, label = "Amount per $periodWord *", placeholder = "30", keyboardType = KeyboardType.Decimal, singleLine = true, supportingText = "How much you aim to add per $periodWord.$unitHint Each increase you save with Save progress adds to the current $periodWord.")
                }
                if (!isNew && currentGoal != null) { Spacer(Modifier.height(6.dp)); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Save progress", { err = validate(); if (err == null) { val v = currentValue.toDoubleOrNull() ?: 0.0; // Save the goal with its previously stored value first, so updateGoalValue can log the true increase for today.
                        val before = currentGoal.currentValue; val saved = repo.saveGoal(buildGoal().copy(currentValue = before), false, milestones.toList()); if (saved != null) { val reached = repo.updateGoalValue(saved.id, v); vm.refresh(); if (reached && saved.lifecycleState != "ACHIEVED") achievedPrompt = true } } }, variant = "secondary", small = true, icon = "trending-up"); Text("If the target is reached, Raad asks you to confirm achieving the goal, it never auto-achieves.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) } }
            }
            Spacer(Modifier.height(12.dp)); SectionTitle("Milestones (${milestones.size}/50)", icon = "flag"); Spacer(Modifier.height(4.dp))
            Text("Milestones can have an optional target value or due date; they help you see the next step.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(6.dp))
            milestones.forEachIndexed { idx, m ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(10.dp)).padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AkIconButton(if (m.completedAt != null) "circle-check" else "circle-dashed", if (m.completedAt != null) "Mark milestone not done" else "Mark milestone done", { val updated = repo.toggleMilestone(m); milestones[idx] = updated; if (goalId != null && !isNew) { repo.saveGoal(buildGoal(currentGoal?.lifecycleState ?: "DRAFT"), false, milestones.toList()); vm.refresh() } }, iconSize = 20.dp, tint = if (m.completedAt != null) c.success else c.text2)
                    Column(Modifier.weight(1f)) { Text(m.title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(textDecoration = if (m.completedAt != null) androidx.compose.ui.text.style.TextDecoration.LineThrough else null), color = if (m.completedAt != null) c.text2 else c.text); if (m.dueDate != null || m.targetValue != null) Text(listOfNotNull(m.dueDate?.let { "due ${D.fmt(it)}" }, m.targetValue?.let { "target ${fmtNum(it)}" }).joinToString(" · "), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                    AkIconButton("trash-2", "Remove milestone ${m.title}", { milestones.removeAt(idx) }, iconSize = 16.dp)
                }
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) { AkTextField(newMilestone, { newMilestone = it.take(200) }, Modifier.weight(1f), placeholder = "Add a milestone…", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { if (newMilestone.isNotBlank() && milestones.size < 50) { milestones.add(Milestone(D.uuid(), existing?.id ?: id, newMilestone.trim(), null, null, null, milestones.size)); newMilestone = "" } }, variant = "secondary", small = true, enabled = newMilestone.isNotBlank() && milestones.size < 50) }
            if (err != null) { Spacer(Modifier.height(8.dp)); Text(err!!, color = c.error, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(10.dp)); AkButton(if (isNew) "Create draft goal" else "Save goal", { save(true) }, icon = "check", modifier = Modifier.fillMaxWidth())
            if (!isNew && currentGoal != null) {
                Spacer(Modifier.height(12.dp)); SectionTitle("Linked records", icon = "link", actionLabel = "Add link", onAction = { linkPicker = true }); Spacer(Modifier.height(4.dp))
                if (links.isEmpty()) Text("No links yet. Goals can link to projects, tasks, habits and journal reflections without duplicating records.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                links.forEach { l -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon("link", null, c.accentText, 15.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(l.otherTitle, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text); Text(l.otherType.lowercase().replace('_', ' ') + " · " + l.linkType.lowercase().replace('_', ' '), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; AkIconButton("x", "Remove link to ${l.otherTitle}", { repo.removeLink(l.id); links.clear(); links.addAll(repo.linksFor("GOAL", currentGoal.id)) }, iconSize = 16.dp) } }
                Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); SectionTitle("Lifecycle history", icon = "history"); Spacer(Modifier.height(4.dp))
                if (history.isEmpty()) Text("No state changes yet. Creating a goal starts it as a draft; activating, achieving, pausing, abandoning and reopening are recorded here.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                history.forEach { (from, to, at) -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(6.dp).clip(CircleShape).background(c.accentGraphic)); Spacer(Modifier.width(8.dp)); Text((from?.let { it.lowercase() + " → " } ?: "") + to.lowercase(), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f)); Text(D.fmtMillis(at, "d MMM yyyy HH:mm"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) } }
                Spacer(Modifier.height(12.dp)); AkButton("Delete goal", { confirmDelete = true }, variant = "tertiary", icon = "trash-2", small = true)
            }
        }
    }
    if (achievedPrompt && currentGoal != null) ConfirmDialog("Mark this goal as achieved?", "You are confirming that “${currentGoal.title}” is achieved. This writes a GOAL_ACHIEVED event. You can reopen it later; earlier history is preserved.", { val gid = currentGoal.id; if (!isNew && validate() == null) repo.saveGoal(buildGoal(currentGoal.lifecycleState), false, milestones.toList()); repo.updateGoalState(gid, "ACHIEVED"); achievedPrompt = false; vm.refreshAndSchedule(); undoMsg = "Goal marked achieved"; undoAction = { repo.updateGoalState(gid, "ACTIVE"); vm.refresh() } }, { achievedPrompt = false }, confirmLabel = "Mark achieved")
    if (confirmDelete && currentGoal != null) ConfirmDialog("Move goal to Trash?", "“${currentGoal.title}” moves to Trash for ${s.trashRetentionDays} days. Its milestones and activity history are retained until permanent deletion.", { repo.trashGoal(currentGoal.id); confirmDelete = false; vm.refresh(); onBack() }, { confirmDelete = false }, confirmLabel = "Move to Trash", destructive = true)
    if (linkPicker && currentGoal != null) { var q by remember { mutableStateOf("") }; val cands = remember(q) { repo.linkCandidates(q, currentGoal.id) }
        AkSheet("Link a local record", { linkPicker = false }) { AkTextField(q, { q = it }, placeholder = "Search entries, tasks, habits, routines, projects", leadingIcon = "search", singleLine = true); Spacer(Modifier.height(6.dp)); cands.forEach { (type, tid, ttl) -> Row(Modifier.fillMaxWidth().clickable { repo.addLink("GOAL", currentGoal.id, type, tid, "SUPPORTS_GOAL"); links.clear(); links.addAll(repo.linksFor("GOAL", currentGoal.id)); linkPicker = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon("link", null, c.accentText, 16.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(ttl, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text); Text(type.lowercase().replace('_', ' '), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; AkIcon("plus", null, c.accentText, 18.dp) } }; if (cands.isEmpty()) Text("No matching records.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) } }
}

private fun fmtNum(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v)
