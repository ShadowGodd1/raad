@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.adnan.akos.core.CalendarItem
import com.adnan.akos.core.D
import com.adnan.akos.core.Project
import com.adnan.akos.core.Repository
import com.adnan.akos.core.SavedFilter
import com.adnan.akos.core.Task
import com.adnan.akos.core.TaskCategory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TASK_VIEWS = listOf("TODAY" to "Today", "INBOX" to "Inbox", "UPCOMING" to "Upcoming", "OVERDUE" to "Overdue", "COMPLETED" to "Completed", "CANCELLED" to "Cancelled", "ALL" to "All tasks")
private val PRIORITIES = listOf("LOW" to "Low", "NORMAL" to "Normal", "HIGH" to "High", "URGENT" to "Urgent")

@Composable
fun TasksScreen(vm: AppViewModel, onNavigate: (String) -> Unit, openFilters: Boolean = false, onCreate: () -> Unit = {}, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState()
    val repo = vm.repo; val today = D.today(s.rolloverMinutes)
    var view by remember { mutableStateOf(if (s.startTab == "tasks") "TODAY" else "TODAY") }
    var priorityFilter by remember { mutableStateOf<String?>(null) }
    var sort by remember { mutableStateOf(s.defaultTaskSort) }
    var groupBy by remember { mutableStateOf("NONE") }
    var pinNewFilter by remember { mutableStateOf(false) }
    var quickAdd by remember { mutableStateOf("") }
    var selectMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var actionTask by remember { mutableStateOf<Task?>(null) }
    var showModules by remember { mutableStateOf(false) }
    var showFilters by remember(openFilters) { mutableStateOf(openFilters) }
    var showBulkSheet by remember { mutableStateOf<String?>(null) }
    var bulkDate by remember { mutableStateOf(today) }
    var bulkProject by remember { mutableStateOf<String?>(null) }
    var undoMsg by remember { mutableStateOf<String?>(null) }; var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var completeChoice by remember { mutableStateOf<Task?>(null) }
    var cancelChoice by remember { mutableStateOf<Task?>(null) }
    var suggestParent by remember { mutableStateOf<Task?>(null) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var newFilterName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(undoMsg) { if (undoMsg != null) { delay(5000); undoMsg = null; undoAction = null } }
    val projects = remember(version) { repo.listProjects() }
    val categories = remember(version) { repo.taskCategories() }
    val filters = remember(version) { repo.savedFilters() }
    val tasksAll = remember(version) { repo.allTasksRaw() }
    val openSubtaskCounts = remember(version, tasksAll) { tasksAll.filter { it.parentTaskId != null && it.status !in setOf("COMPLETED", "CANCELLED") }.groupingBy { it.parentTaskId!! }.eachCount() }
    val visible = remember(version, view, priorityFilter, sort) {
        var list = repo.taskView(view).filter { priorityFilter == null || it.priority == priorityFilter }
        list = when (sort) { "priority" -> list.sortedWith(compareBy<Task> { if (it.isPinned) 0 else 1 }.thenBy { listOf("URGENT", "HIGH", "NORMAL", "LOW").indexOf(it.priority) }) ; "title" -> list.sortedBy { it.title.lowercase() }; "due" -> list.sortedWith(compareBy<Task> { if (it.isPinned) 0 else 1 }.thenBy { it.dueDate ?: "9999-12-31" }) ; else -> list }
        list
    }
    val pinned = visible.filter { it.isPinned && it.status in setOf("TODO", "IN_PROGRESS", "INBOX") }
    val completedToday = tasksAll.count { it.status == "COMPLETED" && it.completedAt != null && D.dateOf(it.completedAt) == today }
    val dueToday = tasksAll.count { it.dueDate == today && it.status in setOf("TODO", "IN_PROGRESS") }
    val overdue = tasksAll.count { it.status in setOf("TODO", "IN_PROGRESS") && it.dueDate != null && it.dueDate < today }

    fun complete(t: Task, children: Boolean = false) {
        val kids = repo.subtasks(t.id).any { it.status !in setOf("COMPLETED", "CANCELLED") }
        if (!children && kids && t.status != "COMPLETED") { completeChoice = t; return }
        if (t.status == "COMPLETED") { repo.reopenTask(t.id); vm.refresh(); undoMsg = "Task reopened"; undoAction = { repo.completeTask(t.id, "APP", false); vm.refresh() } }
        else {
            repo.completeTask(t.id, "APP", children); vm.refreshAndSchedule()
            val parent = repo.parentCompletionSuggestion(t)
            if (parent != null) suggestParent = parent
            undoMsg = "Task completed"; undoAction = { repo.reopenTask(t.id); suggestParent = null; vm.refresh() }
        }
    }
    fun openTask(t: Task) { if (selectMode) selected = if (t.id in selected) selected - t.id else selected + t.id else onNavigate("tasks/detail/${t.id}") }

    AkScaffold("Tasks", actions = {
        AkIconButton("search", "Search tasks", { onNavigate("search") })
        AkIconButton("list-checks", if (selectMode) "Exit selection" else "Select tasks", { selectMode = !selectMode; selected = emptySet() }, tint = if (selectMode) c.accentText else c.text)
        AkIconButton("filter", "Saved filters and sort", { showFilters = true }, tint = if (priorityFilter != null) c.accentText else c.text)
        AkIconButton("layout-grid", "Projects, habits, routines, goals, calendar", { showModules = true })
        AkIconButton("plus", "Create new", onCreate, tint = c.accentGraphic)
    }) { pad ->
        Column(modifier.padding(pad).fillMaxSize()) {
            if (undoMsg != null) UndoBar(undoMsg, { undoAction?.invoke(); undoMsg = null; undoAction = null }, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            if (selectMode) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${selected.size} selected", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text, modifier = Modifier.weight(1f))
                    AkButton("Complete", { var n = 0; selected.forEach { if (repo.completeTask(it, "BULK")) n++ }; vm.refreshAndSchedule(); undoMsg = "$n tasks completed in bulk"; selected = emptySet(); selectMode = false }, variant = "secondary", small = true)
                    Spacer(Modifier.width(4.dp)); AkButton("More", { showBulkSheet = "ACTIONS" }, variant = "secondary", small = true)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AkTextField(quickAdd, { quickAdd = it.take(200) }, Modifier.weight(1f), placeholder = "Quick add to Inbox…", leadingIcon = "plus", singleLine = true, supportingText = null)
                Spacer(Modifier.width(8.dp)); AkButton("Add", { val t = repo.quickAddTask(quickAdd); if (t != null) { quickAdd = ""; vm.refreshAndSchedule(); undoMsg = "Captured in Inbox" } }, small = true, enabled = quickAdd.isNotBlank())
            }
            ChipRow(TASK_VIEWS, view, { view = it }, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            val pinnedFilters = filters.filter { it.isPinned }
            if (pinnedFilters.isNotEmpty() && !selectMode) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pinnedFilters.forEach { f ->
                        val cfg = remember(f.id, f.filterConfig) { runCatching { JSONObject(f.filterConfig) }.getOrDefault(JSONObject()) }
                        AkChip(f.name, icon = "pin", onClick = { view = cfg.optString("view", "TODAY"); priorityFilter = cfg.optString("priority").ifBlank { null }; sort = f.sortConfig.ifBlank { "due" }; groupBy = cfg.optString("group", "NONE") })
                    }
                }
            }
            suggestParent?.let { parent ->
                AkCard(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), containerColor = c.accentSoft, borderColor = c.accentSoft, contentPadding = PaddingValues(12.dp)) {
                    Text("All subtasks complete", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text)
                    Spacer(Modifier.height(2.dp)); Text("Complete the parent \u201c${parent.title}\u201d? It is never completed automatically.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AkButton("Complete parent", { repo.completeTask(parent.id, "APP", false); suggestParent = null; vm.refreshAndSchedule(); undoMsg = "Parent completed"; undoAction = { repo.reopenTask(parent.id); vm.refresh() } }, small = true, icon = "check")
                        AkButton("Not now", { suggestParent = null }, variant = "tertiary", small = true)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Due today: $completedToday of ${completedToday + dueToday} complete" + if (overdue > 0) " · $overdue overdue" else "", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2, modifier = Modifier.weight(1f))
                if (priorityFilter != null) AkChip(priorityFilter!!.lowercase().replaceFirstChar { it.uppercase() } + " ×", selected = true, onClick = { priorityFilter = null })
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                if (pinned.isNotEmpty() && !selectMode) {
                    Spacer(Modifier.height(6.dp)); SectionTitle("Pinned priorities", icon = "pin"); Spacer(Modifier.height(4.dp))
                    pinned.take(5).forEach { t -> TaskRow(t, projects, categories, today, s.use24h, false, t.id in selected, false, openSubtaskCounts[t.id] ?: 0, onOpen = { openTask(t) }, onComplete = { complete(t) }, onMenu = { actionTask = t }) }
                    Spacer(Modifier.height(8.dp))
                }
                if (visible.isEmpty()) {
                    val (icon, title, body) = when (view) { "TODAY" -> Triple("sun", "Nothing due today", "A clear day is not an empty one. Capture something in the Inbox or plan a task for later."); "INBOX" -> Triple("archive", "Inbox zero", "Quick captures land here without a due date or project. Open one to give it a home."); "COMPLETED" -> Triple("circle-check", "Nothing completed yet", "Completed tasks appear here with the date and origin. You can reopen one and its history is preserved."); "CANCELLED" -> Triple("x", "Nothing cancelled", "Cancelled tasks leave completion-rate denominators and remain in history. Open the actions menu on a cancelled task to restore it to To do."); "OVERDUE" -> Triple("circle-check", "Nothing overdue", "Overdue is a calculated display condition, not a status. Your due dates are all in the present or future."); "UPCOMING" -> Triple("calendar", "Nothing upcoming", "Plan ahead by setting a due date on a task."); else -> Triple("target", "No tasks yet", "Capture what needs doing. Tasks can have projects, categories, tags, subtasks, reminders and recurrence.") }
                    EmptyState(icon, title, body, actionLabel = "New task", onAction = { onNavigate("tasks/detail") })
                } else {
                    if (!selectMode && view != "COMPLETED" && pinned.isNotEmpty()) { SectionTitle(if (view == "TODAY") "Due today" else TASK_VIEWS.firstOrNull { it.first == view }?.second ?: "Tasks", icon = "list"); Spacer(Modifier.height(4.dp)) }
                    if (groupBy == "NONE") {
                        visible.forEach { t -> TaskRow(t, projects, categories, today, s.use24h, selectMode, t.id in selected, false, openSubtaskCounts[t.id] ?: 0, onOpen = { openTask(t) }, onComplete = { complete(t) }, onMenu = { actionTask = t }) }
                    } else {
                        val grouped: Map<String, List<Task>> = if (groupBy == "PROJECT") visible.groupBy { t -> t.projectId?.let { id -> projects.firstOrNull { it.id == id }?.name } ?: "No project" }
                            else visible.groupBy { t -> when (t.priority) { "URGENT" -> "Urgent"; "HIGH" -> "High"; "NORMAL" -> "Normal"; else -> "Low" } }
                        val order = if (groupBy == "PROJECT") listOf("No project") + projects.map { it.name } else listOf("Urgent", "High", "Normal", "Low")
                        val keys = order.filter { grouped.containsKey(it) } + grouped.keys.filter { it !in order }
                        keys.forEach { key ->
                            val list = grouped[key] ?: emptyList()
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) { Text(key, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f)); Text("${list.size}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text2) }
                            list.forEach { t -> TaskRow(t, projects, categories, today, s.use24h, selectMode, t.id in selected, false, openSubtaskCounts[t.id] ?: 0, onOpen = { openTask(t) }, onComplete = { complete(t) }, onMenu = { actionTask = t }) }
                        }
                    }
                    if (view == "COMPLETED" && visible.isNotEmpty()) Text("Select tasks to reopen from their detail screen. Cancelled tasks are kept in history and can be restored.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AkChip("Projects", onClick = { onNavigate("tasks/projects") }, icon = "folder")
                    AkChip("Habits", onClick = { onNavigate("tasks/habits") }, icon = "repeat")
                    AkChip("Routines", onClick = { onNavigate("tasks/routines") }, icon = "list-checks")
                    AkChip("Goals", onClick = { onNavigate("tasks/goals") }, icon = "target")
                    AkChip("Calendar", onClick = { onNavigate("tasks/calendar") }, icon = "calendar-days")
                    AkChip("Categories", onClick = { onNavigate("tasks/categories") }, icon = "tag")
                }
                Spacer(Modifier.height(8.dp)); Text("Overdue tasks are shown separately from the daily completion ring. Cancelled tasks are excluded from completion-rate denominators.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            }
        }
    }

    // Task action sheet
    actionTask?.let { t ->
        AkSheet(t.title.take(60), { actionTask = null }) {
            MenuRow("pencil", "Open task", "Edit details, subtasks, reminders and links") { actionTask = null; onNavigate("tasks/detail/${t.id}") }
            MenuRow("pin", if (t.isPinned) "Unpin task" else "Pin task", "Pinned tasks appear first and on Home (up to three)") { repo.toggleTaskPin(t.id); actionTask = null; vm.refresh() }
            MenuRow("copy", "Duplicate task", "Create a new copy") { repo.duplicateTask(t.id); actionTask = null; vm.refresh(); vm.postToast("Task duplicated.") }
            if (t.status == "CANCELLED") MenuRow("rotate-ccw", "Restore to To do", "Keep the task and its history") { repo.restoreCancelledTask(t.id); actionTask = null; vm.refresh() }
            else if (t.status != "COMPLETED") MenuRow("x", "Cancel task", "Cancelled tasks leave completion-rate denominators and can be restored") {
                actionTask = null
                val openKids = repo.openDescendants(t.id).filter { it.status !in setOf("COMPLETED", "CANCELLED") }
                if (openKids.isNotEmpty()) cancelChoice = t else { repo.cancelTask(t.id, false, "APP"); vm.refreshAndSchedule(); undoMsg = "Task cancelled"; undoAction = { repo.restoreCancelledTask(t.id); vm.refresh() } }
            }
            MenuRow("archive", "Archive task", "Hidden from default lists; restorable from Archive") { repo.archiveTask(t.id); actionTask = null; vm.refresh(); undoMsg = "Task archived"; undoAction = { repo.unarchiveRecord("TASK", t.id); vm.refresh() } }
            MenuRow("trash-2", "Move to Trash", "Recoverable for ${s.trashRetentionDays} days", destructive = true) { repo.trashTask(t.id); actionTask = null; vm.refresh(); undoMsg = "Moved to Trash"; undoAction = { repo.restoreTrash("TASK", t.id); vm.refresh() } }
        }
    }
    if (completeChoice != null) { val t = completeChoice!!
        val openKids = remember(t.id, version) { repo.subtasks(t.id).filter { it.status !in setOf("COMPLETED", "CANCELLED") } }
        AkSheet("Complete \u201c${t.title.take(40)}\u201d?", { completeChoice = null }) {
            Text("This task has ${openKids.size} open ${if (openKids.size == 1) "subtask" else "subtasks"}. Choose how to complete it. The default focus is completing the parent only; completed descendants stay completed.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
            Spacer(Modifier.height(10.dp))
            AkButton("Complete parent only", { repo.completeTask(t.id, "APP", false); completeChoice = null; vm.refreshAndSchedule(); suggestParent = repo.parentCompletionSuggestion(t); undoMsg = "Parent completed; subtasks stay open"; undoAction = { repo.reopenTask(t.id); vm.refresh() } }, icon = "check", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            AkButton("Complete parent and all open descendants", { repo.completeTask(t.id, "APP", true); completeChoice = null; vm.refreshAndSchedule(); suggestParent = repo.parentCompletionSuggestion(t); undoMsg = "Task and open descendants completed"; undoAction = { repo.reopenTask(t.id); vm.refresh() } }, variant = "secondary", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            AkButton("Return without changes", { completeChoice = null }, variant = "tertiary", modifier = Modifier.fillMaxWidth())
        }
    }
    if (cancelChoice != null) { val t = cancelChoice!!
        val openKids = remember(t.id, version) { repo.openDescendants(t.id).filter { it.status !in setOf("COMPLETED", "CANCELLED") } }
        AkSheet("Cancel \u201c${t.title.take(40)}\u201d?", { cancelChoice = null }) {
            Text("This task has ${openKids.size} open ${if (openKids.size == 1) "descendant" else "descendants"}. Cancel the parent only to leave them open, or cancel every open descendant too. Completed descendants stay completed. Cancelled tasks leave completion-rate denominators and remain in history.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
            Spacer(Modifier.height(10.dp))
            AkButton("Cancel parent only", { repo.cancelTask(t.id, false, "APP"); cancelChoice = null; vm.refreshAndSchedule(); undoMsg = "Parent cancelled; descendants stay open"; undoAction = { repo.restoreCancelledTask(t.id); vm.refresh() } }, icon = "x", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            val kidIds = openKids.map { it.id }
            AkButton("Cancel parent and all open descendants", { repo.cancelTask(t.id, true, "APP"); cancelChoice = null; vm.refreshAndSchedule(); undoMsg = "Task and ${kidIds.size} open ${if (kidIds.size == 1) "descendant" else "descendants"} cancelled"; undoAction = { kidIds.forEach { repo.restoreCancelledTask(it) }; repo.restoreCancelledTask(t.id); vm.refresh() } }, variant = "secondary", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            AkButton("Return without changes", { cancelChoice = null }, variant = "tertiary", modifier = Modifier.fillMaxWidth())
        }
    }

    if (showBulkSheet == "ACTIONS") AkSheet("Bulk actions", { showBulkSheet = null }) {
        Text("${selected.size} selected. Bulk completions are marked completed_from=BULK and do not count for the task streak unless individually confirmed.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        Spacer(Modifier.height(8.dp))
        MenuRow("calendar", "Reschedule", "Set a new due date") { showBulkSheet = "RESCHEDULE" }
        MenuRow("folder", "Move to project", "Choose a project or clear it") { showBulkSheet = "MOVE" }
        MenuRow("tag", "Add a category", "Apply one category to selected tasks") { showBulkSheet = "CATEGORY" }
        MenuRow("x", "Cancel tasks", "Exclude from completion-rate denominators") { selected.forEach { repo.cancelTask(it, false, "BULK") }; vm.refresh(); selected = emptySet(); selectMode = false; showBulkSheet = null }
        MenuRow("pin", "Pin tasks", "Show at the top of lists") { repo.bulkTasks(selected.toList(), "PIN"); vm.refresh(); selected = emptySet(); selectMode = false; showBulkSheet = null }
        MenuRow("archive", "Archive tasks", "Hide from default lists") { repo.bulkTasks(selected.toList(), "ARCHIVE"); vm.refresh(); selected = emptySet(); selectMode = false; showBulkSheet = null }
        MenuRow("trash-2", "Delete to Trash", "Recoverable for ${s.trashRetentionDays} days", destructive = true) { confirmBulkDelete = true; showBulkSheet = null }
    }
    if (showBulkSheet == "RESCHEDULE") AkSheet("Reschedule selected tasks", { showBulkSheet = null }) {
        AkTextField(bulkDate, { bulkDate = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, label = "New due date (YYYY-MM-DD)", singleLine = true, isError = runCatching { LocalDate.parse(bulkDate) }.isFailure)
        Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Today", onClick = { bulkDate = D.today(s.rolloverMinutes) }); AkChip("Tomorrow", onClick = { bulkDate = LocalDate.now().plusDays(1).toString() }); AkChip("Next week", onClick = { bulkDate = LocalDate.now().plusWeeks(1).toString() }) }
        Spacer(Modifier.height(10.dp)); AkButton("Apply date", { if (runCatching { LocalDate.parse(bulkDate) }.isSuccess) { repo.bulkTasks(selected.toList(), "RESCHEDULE", date = bulkDate); vm.refreshAndSchedule(); selected = emptySet(); selectMode = false; showBulkSheet = null } }, icon = "check")
    }
    if (showBulkSheet == "MOVE") AkSheet("Move selected tasks", { showBulkSheet = null }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("No project", selected = bulkProject == null, onClick = { bulkProject = null }); projects.forEach { pr -> AkChip(pr.name, selected = bulkProject == pr.id, icon = "folder", onClick = { bulkProject = pr.id }) } }
        Spacer(Modifier.height(10.dp)); AkButton("Move", { repo.bulkTasks(selected.toList(), "MOVE", projectId = bulkProject); vm.refresh(); selected = emptySet(); selectMode = false; showBulkSheet = null }, icon = "check")
    }
    if (showBulkSheet == "CATEGORY") AkSheet("Add category to selected tasks", { showBulkSheet = null }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { categories.forEach { cat -> AkChip(cat.name, onClick = { repo.bulkTasks(selected.toList(), "CATEGORY", categoryId = cat.id); vm.refresh(); selected = emptySet(); selectMode = false; showBulkSheet = null }, icon = "tag") } }
        if (categories.isEmpty()) Text("No categories yet. Create categories from Tasks → Categories.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
    }
    if (confirmBulkDelete) ConfirmDialog("Delete ${selected.size} tasks?", "Selected tasks and their subtasks will move to Trash and are recoverable for ${s.trashRetentionDays} days. This is a bulk action.", { repo.bulkTasks(selected.toList(), "DELETE"); confirmBulkDelete = false; vm.refresh(); selected = emptySet(); selectMode = false }, { confirmBulkDelete = false }, confirmLabel = "Delete ${selected.size} tasks", destructive = true)
    if (showModules) AkSheet("Tasks & productivity", { showModules = false }) {
        listOf(Triple("folder", "Projects", "Groups of tasks that share an outcome, each with its own colour") to "tasks/projects", Triple("repeat", "Habits", "Repeated behaviours with schedules, increments and history") to "tasks/habits", Triple("list-checks", "Routines", "Ordered checklists with a persistent session runner") to "tasks/routines", Triple("target", "Goals", "Draft, active, achieved, paused and abandoned goals with milestones") to "tasks/goals", Triple("calendar-days", "Calendar", "Tasks, habits, routines, prayers and journal activity in one place") to "tasks/calendar", Triple("tag", "Categories", "Label tasks across projects") to "tasks/categories", Triple("filter", "Saved filters", "Named local filter, sort and group configurations") to "tasks/filters").forEach { (item, route) -> MenuRow(item.first, item.second, item.third) { showModules = false; onNavigate(route) } }
    }
    if (showFilters) {
        AkSheet("Filters, sort and saved filters", { showFilters = false }) {
            Text("Sort", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("due" to "Due date", "priority" to "Priority", "title" to "Title", "default" to "Manual").forEach { (k, label) -> AkChip(label, selected = sort == k, onClick = { sort = k }) } }
            Spacer(Modifier.height(10.dp)); Text("Group", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("NONE" to "None", "PROJECT" to "Project", "PRIORITY" to "Priority").forEach { (k, label) -> AkChip(label, selected = groupBy == k, onClick = { groupBy = k }) } }
            Spacer(Modifier.height(10.dp)); Text("Priority filter", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Any priority", selected = priorityFilter == null, onClick = { priorityFilter = null }); PRIORITIES.forEach { (k, label) -> AkChip(label, selected = priorityFilter == k, onClick = { priorityFilter = k }) } }
            Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(10.dp))
            Text("Saved filters (up to 50)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(6.dp))
            if (filters.isEmpty()) Text("No saved filters yet. Choose a view, priority, sort and group above, then save it with a name.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            filters.forEach { f ->
                val cfg = remember(f.id) { runCatching { JSONObject(f.filterConfig) }.getOrDefault(JSONObject()) }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2).clickable { view = cfg.optString("view", "TODAY"); priorityFilter = cfg.optString("priority").ifBlank { null }; sort = f.sortConfig.ifBlank { "due" }; groupBy = cfg.optString("group", "NONE"); showFilters = false }.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(f.name, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text); Text("${cfg.optString("view", "TODAY").lowercase().replaceFirstChar { it.uppercase() }} · ${if (cfg.optString("priority").isBlank()) "any priority" else cfg.optString("priority").lowercase()} · sort ${f.sortConfig} · group ${cfg.optString("group", "NONE").lowercase()}" + if (f.isPinned) " · pinned" else "", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                    AkIconButton("pin", if (f.isPinned) "Unpin saved filter ${f.name}" else "Pin saved filter ${f.name} to Tasks tab", { repo.saveSavedFilter(f.copy(isPinned = !f.isPinned), false); vm.refresh() }, iconSize = 17.dp, tint = if (f.isPinned) c.accentGraphic else c.text2)
                    AkIconButton("trash-2", "Delete saved filter ${f.name}", { repo.deleteSavedFilter(f.id); vm.refresh() }, iconSize = 17.dp)
                }
            }
            Spacer(Modifier.height(8.dp)); AkChip("Pin to Tasks tab", selected = pinNewFilter, icon = "pin", onClick = { pinNewFilter = !pinNewFilter })
            Spacer(Modifier.height(6.dp)); Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(newFilterName, { newFilterName = it.take(60) }, Modifier.weight(1f), placeholder = "Save current filter as…", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Save", { if (newFilterName.isNotBlank()) { val cfg = JSONObject().put("view", view).put("priority", priorityFilter ?: "").put("group", groupBy); repo.saveSavedFilter(SavedFilter(D.uuid(), newFilterName.trim(), "TASK", cfg.toString(), sort, pinNewFilter), true); newFilterName = ""; pinNewFilter = false; vm.refresh(); vm.postToast("Filter saved.") } }, variant = "secondary", small = true, enabled = newFilterName.isNotBlank()) }
        }
    }
}

@Composable
private fun TaskRow(t: Task, projects: List<Project>, categories: List<TaskCategory>, today: String, use24: Boolean, selectMode: Boolean, selected: Boolean, isSubtask: Boolean, openSubtasks: Int, onOpen: () -> Unit, onComplete: () -> Unit, onMenu: () -> Unit) {
    val p = LocalAk.current; val c = p.colors
    val done = t.status == "COMPLETED"; val cancelled = t.status == "CANCELLED"
    val overdue = !done && !cancelled && t.dueDate != null && t.dueDate < today && t.status in setOf("TODO", "IN_PROGRESS")
    val projectName = t.projectId?.let { id -> projects.firstOrNull { it.id == id }?.name }
    val catNames = t.categoryIds.mapNotNull { id -> categories.firstOrNull { it.id == id }?.name }
    AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp).then(if (selected) Modifier.border(1.5.dp, c.accentGraphic, RoundedCornerShape(16.dp)) else Modifier), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), onClick = if (selectMode) onOpen else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectMode) { Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(if (selected) c.accent else c.surface2).border(1.dp, if (selected) c.accent else c.divider, RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onOpen), contentAlignment = Alignment.Center) { if (selected) AkIcon("check", null, c.onAccent, 15.dp) }; Spacer(Modifier.width(8.dp)) }
            else {
                Box(Modifier.size(34.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onComplete).semantics { contentDescription = if (done) "Reopen task ${t.title}" else "Complete task ${t.title}" }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(if (done) c.success else c.surface).border(1.8.dp, if (done) c.success else if (cancelled) c.muted else p.priorityColor(t.priority), CircleShape), contentAlignment = Alignment.Center) { if (done) AkIcon("check", null, if (p.isDark) Color(0xFF171716) else Color.White, 14.dp) else if (cancelled) AkIcon("x", null, c.muted, 13.dp) }
                }
            }
            Column(Modifier.weight(1f).then(if (!selectMode) Modifier.clickable(onClick = onOpen) else Modifier).padding(start = 4.dp, end = 4.dp)) {
                Text(t.title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, textDecoration = if (done || cancelled) androidx.compose.ui.text.style.TextDecoration.LineThrough else null), color = if (done || cancelled) c.text2 else c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = ArrayList<String>()
                if (t.dueDate != null) meta.add(D.relativeDay(t.dueDate, today) + (if (overdue) " · overdue" else ""))
                if (t.priority != "NORMAL") meta.add(t.priority.lowercase().replaceFirstChar { it.uppercase() })
                if (projectName != null) meta.add(projectName)
                if (t.recurrenceType != null) meta.add("repeats")
                if (t.status == "IN_PROGRESS") meta.add("in progress")
                if (t.status == "INBOX") meta.add("inbox")
                if (openSubtasks > 0) meta.add("$openSubtasks open " + if (openSubtasks == 1) "subtask" else "subtasks")
                if (catNames.isNotEmpty()) meta.add(catNames.take(2).joinToString(", "))
                if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = if (overdue) c.error else c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (openSubtasks > 0) AkIcon("list", "$openSubtasks open subtasks", c.accentText, 14.dp)
            if (t.isPinned) AkIcon("pin", "Pinned", c.accentGraphic, 14.dp)
            if (!selectMode) AkIconButton("more-vertical", "Task actions for ${t.title}", onMenu, iconSize = 18.dp)
        }
    }
}

// ================= Task editor / detail =================
@Composable
fun TaskEditorScreen(vm: AppViewModel, taskId: String?, parentId: String? = null, projectId: String? = null, onBack: () -> Unit, onOpenTask: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val s by vm.settings.collectAsState()
    val version by vm.version.collectAsState()
    val repo = vm.repo
    val id = remember(taskId) { taskId ?: D.uuid() }
    val existing = remember(taskId, version) { taskId?.let { repo.getTask(it) } }
    val projects = remember { repo.listProjects(includeArchived = false) }
    val categories = remember { repo.taskCategories() }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var priority by remember { mutableStateOf(existing?.priority ?: "NORMAL") }
    var dueDate by remember { mutableStateOf(existing?.dueDate ?: "") }
    var dueTime by remember { mutableStateOf(existing?.dueTime ?: "") }
    var startDate by remember { mutableStateOf(existing?.startDate ?: "") }
    var project by remember { mutableStateOf(existing?.projectId ?: projectId) }
    var catIds by remember { mutableStateOf(existing?.categoryIds ?: emptyList()) }
    var tags by remember { mutableStateOf(existing?.tags ?: emptyList()) }
    var tagInput by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(existing?.isPinned ?: false) }
    var recType by remember { mutableStateOf(existing?.recurrenceType ?: "NONE") }
    val recCfg0 = remember { runCatching { JSONObject(existing?.recurrenceConfig ?: "{}") }.getOrDefault(JSONObject()) }
    var recInterval by remember { mutableStateOf((recCfg0.optInt("interval", if (recCfg0.optInt("n", 0) > 0) recCfg0.optInt("n") else 2)).toString()) }
    var recDay by remember { mutableStateOf(recCfg0.optInt("day", LocalDate.now().dayOfMonth).toString()) }
    var recMonth by remember { mutableStateOf(recCfg0.optInt("month", LocalDate.now().monthValue).toString()) }
    var recWeekdays by remember { mutableStateOf((recCfg0.optJSONArray("weekdays")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: listOf(LocalDate.now().dayOfWeek.value)).toSet()) }
    var recEnd by remember { mutableStateOf(recCfg0.optString("end", "")) }
    var recAnchor by remember { mutableStateOf(recCfg0.optString("anchor", "DUE_DATE")) }
    val reminders = remember(taskId) {
        mutableStateListOf<TaskReminder>().also { l ->
            if (taskId != null) {
                repo.taskReminders(taskId).forEach { l.add(it) }
                val legacy = existing?.reminderAtUtc
                if (legacy != null && l.none { kotlin.math.abs(it.fireAt - legacy) < 60_000L }) l.add(TaskReminder("legacy", legacy))
            }
        }
    }
    var newRemDate by remember { mutableStateOf("") }
    var newRemTime by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var subtasks by remember(taskId) { mutableStateOf(if (existing != null) repo.subtasks(existing.id) else emptyList()) }
    var subInput by remember { mutableStateOf("") }
    var showMore by remember { mutableStateOf(false) }
    var showLinks by remember { mutableStateOf(false) }
    var showLinkPicker by remember { mutableStateOf(false) }
    var links by remember(taskId) { mutableStateOf(if (existing != null) repo.linksFor("TASK", existing.id) else emptyList()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var completeDialog by remember { mutableStateOf(false) }
    var childrenChoice by remember { mutableStateOf(false) }
    var cancelChoice by remember { mutableStateOf(false) }
    var suggestParent by remember { mutableStateOf<Task?>(null) }
    var undoMsg by remember { mutableStateOf<String?>(null) }; var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val history = remember(taskId, subtasks, undoMsg, completeDialog, childrenChoice) { existing?.let { repo.eventsForSource(it.id) } ?: emptyList() }
    LaunchedEffect(undoMsg) { if (undoMsg != null) { delay(5000); undoMsg = null; undoAction = null } }
    val isNew = existing == null && subtasks.isEmpty() && taskId == null

    var scopeDialog by remember { mutableStateOf(false) }
    var pendingScopeClose by remember { mutableStateOf(true) }
    var chosenScope by remember { mutableStateOf<String?>(null) }

    fun buildRecCfg(): JSONObject = JSONObject().apply {
        when (recType) { "DAILY" -> put("interval", 1); "INTERVAL_DAYS" -> put("interval", (recInterval.toIntOrNull() ?: 2).coerceAtLeast(1)); "WEEKLY" -> { put("weekdays", JSONArray(recWeekdays.sorted())); put("interval", 1) }; "MONTHLY_DATE" -> { put("day", (recDay.toIntOrNull() ?: 1).coerceIn(1, 31)); put("overflow", "LAST_DAY"); put("interval", 1) }; "YEARLY_DATE" -> { put("month", (recMonth.toIntOrNull() ?: 1).coerceIn(1, 12)); put("day", (recDay.toIntOrNull() ?: 1).coerceIn(1, 31)); put("leapPolicy", "FEB_28"); put("interval", 1) } }
        if (recEnd.isNotBlank()) put("end", recEnd); put("anchor", recAnchor)
    }

    fun recurringSeriesChanged(): Boolean {
        val ex = existing ?: return false
        if (ex.recurrenceType == null || ex.recurrenceType == "NONE" || ex.recurrenceType == "ONCE") return false
        val exCfg = canonicalJson(stripSeries(ex.recurrenceConfig))
        val newCfg = if (recType == "NONE" || recType == "ONCE") "{}" else canonicalJson(buildRecCfg())
        return title.trim() != ex.title || description != ex.description || priority != ex.priority || (project ?: "") != (ex.projectId ?: "") || dueTime != (ex.dueTime ?: "") || dueDate != (ex.dueDate ?: "") || recType != (ex.recurrenceType ?: "NONE") || (recType != "NONE" && recType != "ONCE" && newCfg != exCfg)
    }

    fun save(close: Boolean = false): Task? {
        err = null
        if (title.isBlank()) { err = "A task needs a title."; return null }
        if (title.length > 200) { err = "Task titles are limited to 200 characters."; return null }
        if (description.length > 20_000) { err = "Task descriptions are limited to 20,000 characters."; return null }
        if (dueDate.isNotBlank() && runCatching { LocalDate.parse(dueDate) }.isFailure) { err = "Due date must be YYYY-MM-DD."; return null }
        if (dueTime.isNotBlank() && !Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(dueTime)) { err = "Due time must be HH:mm (24-hour)."; return null }
        if (startDate.isNotBlank() && runCatching { LocalDate.parse(startDate) }.isFailure) { err = "Start date must be YYYY-MM-DD."; return null }
        if (tags.size > 20) { err = "A task can have at most 20 tags."; return null }
        if (reminders.size > 5) { err = "A task can have at most 5 reminders."; return null }
        val dueAtForReminders = if (dueDate.isNotBlank()) taskDueAt(dueDate, dueTime) else null
        if (reminders.any { it.kind == "FIXED" && it.fireAt <= D.now() }) { err = "Fixed reminders must be in the future. Remove or update an expired reminder."; return null }
        if (reminders.any { it.kind == "OFFSET" }) {
            if (dueAtForReminders == null) { err = "Reminders relative to the due time need a valid due date. Set the due date or remove the relative reminder."; return null }
            if (reminders.any { it.kind == "OFFSET" && (it.resolveFireAt(dueAtForReminders) ?: 0L) <= D.now() }) { err = "A reminder relative to the due time would already be in the past. Pick an earlier offset or a later due time."; return null }
        }
        // Editing a recurring task: ask whether the edits apply to this occurrence only or to the series.
        if (existing != null && chosenScope == null && recurringSeriesChanged()) {
            pendingScopeClose = close
            scopeDialog = true
            return null
        }
        val scope = chosenScope
        chosenScope = null
        val cfg = buildRecCfg()
        val recurring = recType != "NONE" && recType != "ONCE"
        val oneOnly = recurring && existing != null && scope == "ONE"
        val template = if (recurring) JSONObject().apply {
            put("title", title.trim()); put("description", description); put("priority", priority); put("projectId", project ?: ""); put("dueTime", dueTime)
            put("recurrenceType", recType); put("config", JSONObject(cfg.toString()))
            put("offsetReminders", JSONArray(reminders.filter { it.kind == "OFFSET" }.map { it.offsetSeconds }))
        } else null
        val finalConfig: String = when {
            recType == "NONE" -> "{}"
            !recurring -> cfg.toString()
            oneOnly -> JSONObject(cfg.toString()).put("series", existing?.let { repo.seriesTemplateFor(it) } ?: template!!).toString()
            else -> JSONObject(cfg.toString()).put("series", template!!).toString()
        }
        val nextOccurrence: String? = when {
            !recurring -> existing?.occurrenceDate
            existing != null && scope == "ONE" -> existing.occurrenceDate ?: existing.dueDate
            else -> dueDate.ifBlank { existing?.occurrenceDate ?: existing?.dueDate }
        }
        val status = when { existing != null -> existing.status; project != null || dueDate.isNotBlank() || startDate.isNotBlank() -> "TODO"; else -> "INBOX" }
        val now = D.now()
        val t = Task(id = existing?.id ?: id, parentTaskId = existing?.parentTaskId ?: parentId, projectId = project, title = title.trim(), description = description, status = status, priority = priority, startDate = startDate.ifBlank { null }, dueDate = dueDate.ifBlank { null }, dueTime = dueTime.ifBlank { null }, recurrenceType = recType.takeIf { it != "NONE" }, recurrenceConfig = finalConfig, sourceRuleId = existing?.sourceRuleId, occurrenceDate = nextOccurrence, isPinned = pinned, pinnedOrder = existing?.pinnedOrder, sortOrder = existing?.sortOrder ?: 0, depth = existing?.depth ?: 0, completedAt = existing?.completedAt, completedFrom = existing?.completedFrom, cancelledAt = existing?.cancelledAt, reminderAtUtc = null, createdAt = existing?.createdAt ?: now, updatedAt = now, recordState = existing?.recordState ?: "ACTIVE")
        val saved = repo.saveTask(t, isNew, tags, catIds)
        if (saved == null) { err = "This task could not be saved. Subtasks are limited to three levels (task \u2192 subtask \u2192 sub-subtask) and 100 descendants."; return null }
        if (!repo.replaceTaskReminders(saved.id, reminders.toList())) { err = "Reminders could not be saved (maximum 5 per task)."; return null }
        vm.refreshAndSchedule(); if (close) onBack(); return saved
    }
    BackHandler { if (isNew && title.isBlank() && description.isBlank()) onBack() else { save(true) } }

    AkScaffold(if (isNew) "New task" else if (existing?.status == "COMPLETED") "Completed task" else "Task", onBack, actions = {
        if (!isNew) AkIconButton("more-horizontal", "Task actions", { showMore = true })
        AkButton("Save", { save(true) }, small = true, icon = "check")
    }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (undoMsg != null) { UndoBar(undoMsg, { undoAction?.invoke(); undoMsg = null; undoAction = null }); Spacer(Modifier.height(8.dp)) }
            if (existing != null) {
                AkCard(containerColor = c.surface2, borderColor = c.surface2, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(if (existing.status == "COMPLETED") c.success else c.surface), contentAlignment = Alignment.Center) { AkIcon(if (existing.status == "COMPLETED") "check" else if (existing.status == "CANCELLED") "x" else "circle-dashed", null, if (existing.status == "COMPLETED") (if (p.isDark) Color(0xFF171716) else Color.White) else c.text2, 18.dp) }
                        Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(existing.status.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() } + if (existing.status == "COMPLETED" && existing.completedFrom != null) " · ${existing.completedFrom!!.lowercase()}" else "", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text); if (existing.parentTaskId != null) Text("Subtask · depth ${existing.depth + 1} of 3", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
                        if (existing.status == "COMPLETED") AkButton("Reopen", { repo.reopenTask(existing.id); suggestParent = null; vm.refreshAndSchedule(); undoMsg = "Task reopened"; undoAction = { repo.completeTask(existing.id, "APP", false); vm.refresh() } }, variant = "secondary", small = true)
                        else if (existing.status == "CANCELLED") AkButton("Restore", { repo.restoreCancelledTask(existing.id); vm.refreshAndSchedule() }, variant = "secondary", small = true)
                        else AkButton("Complete", { val openKids = subtasks.filter { it.status !in setOf("COMPLETED", "CANCELLED") }; if (openKids.isNotEmpty()) completeDialog = true else { repo.completeTask(existing.id, "APP", false); suggestParent = repo.parentCompletionSuggestion(existing); vm.refreshAndSchedule(); undoMsg = "Task completed"; undoAction = { repo.reopenTask(existing.id); suggestParent = null; vm.refresh() } } }, small = true, icon = "check")
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            suggestParent?.let { parent ->
                AkCard(Modifier.fillMaxWidth(), containerColor = c.accentSoft, borderColor = c.accentSoft, contentPadding = PaddingValues(12.dp)) {
                    Text("All subtasks complete", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text)
                    Spacer(Modifier.height(2.dp)); Text("Complete the parent \u201c${parent.title}\u201d? It is never completed automatically.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AkButton("Complete parent", { repo.completeTask(parent.id, "APP", false); suggestParent = null; vm.refreshAndSchedule(); undoMsg = "Parent completed"; undoAction = { repo.reopenTask(parent.id); vm.refresh() } }, small = true, icon = "check")
                        AkButton("Not now", { suggestParent = null }, variant = "tertiary", small = true)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            AkTextField(title, { title = it.take(200) }, label = "Title *", placeholder = "What needs doing?", singleLine = false, maxLines = 3, isError = err != null && title.isBlank(), supportingText = "${title.length}/200")
            Spacer(Modifier.height(8.dp))
            AkTextField(description, { description = it.take(20_000) }, label = "Description (optional)", placeholder = "Notes, context, next action…", singleLine = false, minLines = 3, maxLines = 10, supportingText = "${description.length}/20,000")
            Spacer(Modifier.height(4.dp))
            Text("Priority", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { PRIORITIES.forEach { (k, label) -> AkChip(label, selected = priority == k, onClick = { priority = k }, icon = if (k == "URGENT") "triangle-alert" else if (k == "HIGH") "flag" else null) } }
            Spacer(Modifier.height(10.dp))
            Text("Schedule", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(dueDate, { dueDate = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1.2f), label = "Due date", placeholder = "YYYY-MM-DD", singleLine = true); AkTextField(dueTime, { dueTime = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, Modifier.weight(1f), label = "Time", placeholder = "HH:mm", singleLine = true) }
            Spacer(Modifier.height(6.dp)); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { AkChip("Today", onClick = { dueDate = LocalDate.now().toString() }); AkChip("Tomorrow", onClick = { dueDate = LocalDate.now().plusDays(1).toString() }); AkChip("Next week", onClick = { dueDate = LocalDate.now().plusWeeks(1).toString() }); AkChip("Clear", onClick = { dueDate = ""; dueTime = "" }) }
            Spacer(Modifier.height(8.dp)); AkTextField(startDate, { startDate = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, label = "Start date (optional)", placeholder = "YYYY-MM-DD", singleLine = true)
            Spacer(Modifier.height(10.dp))
            Text("Project", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("No project", selected = project == null, onClick = { project = null }); projects.forEach { pr -> AkChip(pr.name, selected = project == pr.id, icon = "folder", onClick = { project = pr.id }) } }
            if (projects.isEmpty()) Text("No projects yet. Create one from Tasks → Projects.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            Text("Categories", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { categories.forEach { cat -> AkChip(cat.name, selected = cat.id in catIds, icon = "tag", onClick = { catIds = if (cat.id in catIds) catIds - cat.id else catIds + cat.id }) } }
            Spacer(Modifier.height(10.dp))
            Text("Tags", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(tagInput, { tagInput = it.take(40) }, Modifier.weight(1f), placeholder = "Add a tag", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { val n = tagInput.trim(); if (n.isNotEmpty() && tags.size < 20 && tags.none { it.equals(n, true) }) tags = tags + n; tagInput = "" }, variant = "secondary", small = true, enabled = tagInput.isNotBlank()) }
            if (tags.isNotEmpty()) { Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { tags.forEach { t -> AkTag("$t  ×", Modifier.clickable { tags = tags - t }) } } }
            Spacer(Modifier.height(8.dp)); AkSwitchRow("Pinned", "Pinned tasks appear first in lists and on Home (up to three).", pinned) { pinned = it }
            Spacer(Modifier.height(10.dp))
            // Reminders (up to five, stored in the generic reminders table)
            Text("Reminders (${reminders.size}/5)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); Text("Up to five local reminders per task. Pick fixed times, or offsets that follow the due date and time. Reminders never complete or cancel the task, and a fired reminder is not rescheduled.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(6.dp))
            val dueAtForReminders = if (dueDate.isNotBlank()) taskDueAt(dueDate, dueTime) else null
            if (reminders.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reminders.forEachIndexed { idx, rem ->
                        val resolved = rem.resolveFireAt(dueAtForReminders)
                        val whenText = if (rem.kind == "OFFSET") reminderOffsetLabel(rem.offsetSeconds) + (if (resolved != null) " (${D.fmtMillis(resolved, "d MMM, HH:mm")})" else "") else D.fmtMillis(rem.fireAt, "d MMM yyyy, HH:mm")
                        Row(Modifier.clip(RoundedCornerShape(50)).background(c.surface2).clickable { reminders.removeAt(idx) }.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            AkIcon("bell", null, c.text2, 13.dp); Spacer(Modifier.width(5.dp)); Text(whenText, style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text); Spacer(Modifier.width(4.dp)); AkIcon("x", "Remove reminder $whenText", c.text2, 13.dp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AkTextField(newRemDate, { newRemDate = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1.2f), label = "Date", placeholder = "YYYY-MM-DD", singleLine = true)
                AkTextField(newRemTime, { newRemTime = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) }, Modifier.weight(1f), label = "Time", placeholder = "HH:mm", singleLine = true)
                AkButton("Add", {
                    val fire = D.millisAt(newRemDate, newRemTime)
                    when {
                        reminders.size >= 5 -> vm.postToast("A task can have at most 5 reminders.")
                        fire == null -> vm.postToast("Enter a valid date (YYYY-MM-DD) and time (HH:mm).")
                        fire <= D.now() -> vm.postToast("Choose a future date and time for the reminder.")
                        reminders.any { it.kind == "FIXED" && kotlin.math.abs(it.fireAt - fire) < 60_000L } -> vm.postToast("That reminder already exists.")
                        else -> { reminders.add(TaskReminder(D.uuid(), fire)); newRemDate = ""; newRemTime = "" }
                    }
                }, variant = "secondary", small = true, enabled = reminders.size < 5 && newRemDate.isNotBlank() && newRemTime.isNotBlank())
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AkChip("In 1 hour", onClick = { if (reminders.size < 5) { val t = java.time.LocalDateTime.now().plusHours(1).withSecond(0).withNano(0); reminders.add(TaskReminder(D.uuid(), t.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())) } else vm.postToast("A task can have at most 5 reminders.") })
                AkChip("Tomorrow 09:00", onClick = { if (reminders.size < 5) { reminders.add(TaskReminder(D.uuid(), D.millisAt(LocalDate.now().plusDays(1).toString(), "09:00") ?: return@AkChip)) } else vm.postToast("A task can have at most 5 reminders.") })
                AkChip("Next week 09:00", onClick = { if (reminders.size < 5) { reminders.add(TaskReminder(D.uuid(), D.millisAt(LocalDate.now().plusWeeks(1).toString(), "09:00") ?: return@AkChip)) } else vm.postToast("A task can have at most 5 reminders.") })
            }
            Spacer(Modifier.height(6.dp)); Text("Relative to the due date and time", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(2.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "At due time", -600 to "10 min before", -1800 to "30 min before", -3600 to "1 hour before", -86400 to "1 day before").forEach { (off, label) ->
                    AkChip(label, onClick = {
                        val dueAt = taskDueAt(dueDate, dueTime)
                        when {
                            reminders.size >= 5 -> vm.postToast("A task can have at most 5 reminders.")
                            dueDate.isBlank() || dueAt == null -> vm.postToast("Set a valid due date first. Date-only tasks use 09:00 as the due time.")
                            reminders.any { it.kind == "OFFSET" && it.offsetSeconds == off } -> vm.postToast("That relative reminder already exists.")
                            dueAt + off * 1000L <= D.now() -> vm.postToast("That reminder would already be in the past. Pick an earlier offset or a later due time.")
                            else -> reminders.add(TaskReminder(D.uuid(), 0L, "OFFSET", off))
                        }
                    })
                }
            }
            Spacer(Modifier.height(12.dp))
            // Recurrence
            Text("Repeat", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("NONE" to "Does not repeat", "DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY_DATE" to "Monthly", "YEARLY_DATE" to "Yearly", "INTERVAL_DAYS" to "Every N days").forEach { (k, label) -> AkChip(label, selected = recType == k, onClick = { recType = k }) } }
            when (recType) {
                "WEEKLY" -> { Spacer(Modifier.height(6.dp)); Text("On days", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { (1..7).forEach { wd -> AkChip(DayOfWeek.of(wd).getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH).take(2), selected = wd in recWeekdays, onClick = { recWeekdays = if (wd in recWeekdays) recWeekdays - wd else recWeekdays + wd }) } } }
                "INTERVAL_DAYS" -> { Spacer(Modifier.height(6.dp)); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Every N days (N \u2265 1)", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); AkTextField(recInterval, { recInterval = it.filter { ch -> ch.isDigit() }.take(3) }, Modifier.width(90.dp), singleLine = true) } }
                "MONTHLY_DATE" -> { Spacer(Modifier.height(6.dp)); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Day of month", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); AkTextField(recDay, { recDay = it.filter { ch -> ch.isDigit() }.take(2) }, Modifier.width(80.dp), singleLine = true); Text("Overflow goes to the last day of shorter months.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) } }
                "YEARLY_DATE" -> { Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(recMonth, { recMonth = it.filter { ch -> ch.isDigit() }.take(2) }, Modifier.weight(1f), label = "Month (1–12)", singleLine = true); AkTextField(recDay, { recDay = it.filter { ch -> ch.isDigit() }.take(2) }, Modifier.weight(1f), label = "Day (1–31)", singleLine = true) }; Text("Leap-day policy: FEB_28 (28 February in non-leap years).", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
            }
            if (recType != "NONE") {
                Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(recEnd, { recEnd = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, Modifier.weight(1f), label = "End date (optional)", placeholder = "YYYY-MM-DD", singleLine = true) }
                Spacer(Modifier.height(4.dp)); Text("Anchor", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Due-date anchored", selected = recAnchor == "DUE_DATE", onClick = { recAnchor = "DUE_DATE" }); AkChip("Completion-anchored", selected = recAnchor == "COMPLETION", onClick = { recAnchor = "COMPLETION" }) }
                Spacer(Modifier.height(4.dp)); Text("One current instance is stored per rule. On completion the next instance is created in the same transaction; earlier passed occurrences are logged as lapsed (not missed) and never create a backlog.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            }
            Spacer(Modifier.height(12.dp))
            // Subtasks
            SectionTitle("Subtasks (${subtasks.size})", icon = "list")
            Spacer(Modifier.height(4.dp)); Text("Up to three levels: task → subtask → sub-subtask. Completing all children does not auto-complete the parent.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(6.dp))
            if (existing == null) Text("Save this task first, then add subtasks.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            else {
                subtasks.forEach { st -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).clickable { onOpenTask(st.id) }.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon(if (st.status == "COMPLETED") "circle-check" else "circle-dashed", null, if (st.status == "COMPLETED") c.success else c.text2, 17.dp); Spacer(Modifier.width(8.dp)); Text(st.title, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); if (st.depth >= 2) AkTag("deepest level"); AkIcon("chevron-right", null, c.muted, 16.dp) } }
                Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(subInput, { subInput = it.take(200) }, Modifier.weight(1f), placeholder = "Add a subtask…", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { if (subInput.isNotBlank()) { val depth = (existing.depth + 1); if (depth > 2) vm.postToast("Subtasks are limited to three levels; a fourth level is not allowed.") else { val st = repo.saveTask(Task(id = D.uuid(), parentTaskId = existing.id, title = subInput.trim(), status = "TODO", depth = depth, createdAt = D.now()), true, emptyList(), emptyList()); if (st == null) vm.postToast("This subtask could not be added. The limit may be reached.") else { subInput = ""; subtasks = repo.subtasks(existing.id); vm.refreshAndSchedule() } } } }, variant = "secondary", small = true, enabled = subInput.isNotBlank()) }
            }
            Spacer(Modifier.height(12.dp))
            // Links
            SectionTitle("Linked records", icon = "link", actionLabel = "Add link", onAction = { showLinkPicker = true })
            Spacer(Modifier.height(4.dp))
            if (links.isEmpty()) Text("No links yet. Link journal reflections, goals, habits, routines or projects. A task's project ownership is separate from links.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            links.forEach { l -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon("link", null, c.accentText, 15.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(l.otherTitle, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text); Text(l.otherType.lowercase().replace('_', ' ') + " · " + l.linkType.lowercase().replace('_', ' '), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; AkIconButton("x", "Remove link to ${l.otherTitle}", { repo.removeLink(l.id); links = if (existing != null) repo.linksFor("TASK", existing.id) else emptyList() }, iconSize = 16.dp) } }
            if (err != null) { Spacer(Modifier.height(8.dp)); Text(err!!, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.error) }
            Spacer(Modifier.height(14.dp))
            AkButton(if (isNew) "Create task" else "Save changes", { save(true) }, icon = "check", modifier = Modifier.fillMaxWidth())
            if (existing != null && existing.status != "COMPLETED" && existing.status != "CANCELLED") { Spacer(Modifier.height(8.dp)); AkButton("Cancel task", { if (repo.openDescendants(existing.id).any { it.status !in setOf("COMPLETED", "CANCELLED") }) cancelChoice = true else { repo.cancelTask(existing.id, false, "APP"); vm.refreshAndSchedule(); undoMsg = "Task cancelled"; undoAction = { repo.restoreCancelledTask(existing.id); vm.refresh() } } }, variant = "secondary", icon = "x", modifier = Modifier.fillMaxWidth()) }
            if (existing != null) {
                Spacer(Modifier.height(12.dp)); Text("Created ${D.fmtMillis(existing.createdAt)} · Modified ${D.fmtMillis(existing.updatedAt)}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                Spacer(Modifier.height(6.dp)); SectionTitle("Activity history", icon = "history"); Spacer(Modifier.height(4.dp))
                if (history.isEmpty()) Text("No activity yet. Completing, reopening and cancelling write append-only events here.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                history.take(12).forEach { h -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(6.dp).clip(CircleShape).background(c.accentGraphic)); Spacer(Modifier.width(8.dp)); Text(h.eventType.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() } + if (h.reversedByEventId != null) " (reversed)" else "", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f)); Text(D.fmtMillis(h.occurredAt, "d MMM HH:mm"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) } }
            }
        }
    }
    if (scopeDialog && existing != null) AkSheet("Apply changes to this recurring task", { scopeDialog = false; chosenScope = null }) {
        Text("This task repeats. Choose whether your edits apply only to this occurrence or to this and all future occurrences. Occurrences already completed are never changed.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
        Spacer(Modifier.height(10.dp))
        AkButton("This occurrence only", { chosenScope = "ONE"; scopeDialog = false; save(pendingScopeClose) }, variant = "secondary", icon = "calendar-days", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AkButton("This and all future occurrences", { chosenScope = "FUTURE"; scopeDialog = false; save(pendingScopeClose) }, icon = "repeat", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        AkButton("Cancel", { scopeDialog = false; chosenScope = null }, variant = "tertiary", modifier = Modifier.fillMaxWidth())
    }
    if (completeDialog && existing != null) {
        ConfirmDialog("Complete parent with open subtasks?", "“${existing.title}” has open subtasks. Complete the parent only (default focus) to leave them open, or choose to complete all open descendants. Return does nothing.", { repo.completeTask(existing.id, "APP", false); completeDialog = false; subtasks = repo.subtasks(existing.id); suggestParent = repo.parentCompletionSuggestion(existing); vm.refreshAndSchedule(); undoMsg = "Parent completed; subtasks stay open"; undoAction = { repo.reopenTask(existing.id); vm.refresh() } }, { completeDialog = false; childrenChoice = true }, confirmLabel = "Complete parent only", dismissLabel = "More choices")
    }
    if (childrenChoice && existing != null) AkSheet("Complete all descendants?", { childrenChoice = false }) {
        Text("This completes “${existing.title}” and every open descendant. Completed descendants stay completed.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
        Spacer(Modifier.height(10.dp)); AkButton("Complete parent and all open descendants", { repo.completeTask(existing.id, "APP", true); childrenChoice = false; subtasks = repo.subtasks(existing.id); suggestParent = repo.parentCompletionSuggestion(existing); vm.refreshAndSchedule(); undoMsg = "Task and open descendants completed"; undoAction = { repo.reopenTask(existing.id); vm.refresh() } }, icon = "check", modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp)); AkButton("Return without changes", { childrenChoice = false }, variant = "tertiary", modifier = Modifier.fillMaxWidth())
    }
    if (cancelChoice && existing != null) {
        val openKids = remember(existing.id, version) { repo.openDescendants(existing.id).filter { it.status !in setOf("COMPLETED", "CANCELLED") } }
        AkSheet("Cancel \u201c${existing.title.take(40)}\u201d?", { cancelChoice = false }) {
            Text("This task has ${openKids.size} open ${if (openKids.size == 1) "descendant" else "descendants"}. Cancel the parent only to leave them open, or cancel every open descendant too. Completed descendants stay completed. Cancelled tasks leave completion-rate denominators and remain in history.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
            Spacer(Modifier.height(10.dp))
            AkButton("Cancel parent only", { repo.cancelTask(existing.id, false, "APP"); cancelChoice = false; vm.refreshAndSchedule(); undoMsg = "Parent cancelled; descendants stay open"; undoAction = { repo.restoreCancelledTask(existing.id); vm.refresh() } }, icon = "x", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            val kidIds = openKids.map { it.id }
            AkButton("Cancel parent and all open descendants", { repo.cancelTask(existing.id, true, "APP"); cancelChoice = false; vm.refreshAndSchedule(); undoMsg = "Task and ${kidIds.size} open ${if (kidIds.size == 1) "descendant" else "descendants"} cancelled"; undoAction = { kidIds.forEach { repo.restoreCancelledTask(it) }; repo.restoreCancelledTask(existing.id); vm.refresh() } }, variant = "secondary", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            AkButton("Return without changes", { cancelChoice = false }, variant = "tertiary", modifier = Modifier.fillMaxWidth())
        }
    }
    if (showMore && existing != null) AkSheet("Task actions", { showMore = false }) {
        MenuRow("pin", if (existing.isPinned) "Unpin task" else "Pin task", "Show first and on Home") { repo.toggleTaskPin(existing.id); showMore = false; vm.refresh() }
        MenuRow("copy", "Duplicate task", "Create a new copy") { repo.duplicateTask(existing.id); showMore = false; vm.refresh(); vm.postToast("Task duplicated.") }
        MenuRow("archive", "Archive task", "Hide from default lists") { repo.archiveTask(existing.id); showMore = false; vm.refresh(); onBack() }
        if (existing.status == "CANCELLED") MenuRow("rotate-ccw", "Restore to To do", "Keep history and restore the task") { repo.restoreCancelledTask(existing.id); showMore = false; vm.refresh() }
        MenuRow("trash-2", "Move to Trash", "Recoverable for ${s.trashRetentionDays} days", destructive = true) { showMore = false; confirmDelete = true }
    }
    if (showLinkPicker) {
        var q by remember { mutableStateOf("") }
        val candidates = remember(q) { repo.linkCandidates(q, existing?.id ?: id) }
        AkSheet("Link a local record", { showLinkPicker = false }) {
            if (existing == null) Text("Save the task first, then add links.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            else { AkTextField(q, { q = it }, placeholder = "Search entries, goals, habits, routines, projects", leadingIcon = "search", singleLine = true); Spacer(Modifier.height(6.dp)); candidates.forEach { (type, tid, ttl) -> Row(Modifier.fillMaxWidth().clickable { repo.addLink("TASK", existing.id, type, tid, "RELATED_TO"); links = repo.linksFor("TASK", existing.id); showLinkPicker = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon("link", null, c.accentText, 16.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(ttl, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text); Text(type.lowercase().replace('_', ' '), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; AkIcon("plus", null, c.accentText, 18.dp) } }; if (candidates.isEmpty()) Text("No matching records.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
        }
    }
    if (confirmDelete && existing != null) ConfirmDialog("Move task to Trash?", "“${existing.title}” and its subtasks move to Trash for ${s.trashRetentionDays} days. Deleting never silently cancels a task.", { repo.trashTask(existing.id); confirmDelete = false; vm.refresh(); onBack() }, { confirmDelete = false }, confirmLabel = "Move to Trash", destructive = true)
}

// ================= Task categories =================
@Composable
fun TaskCategoriesScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val repo = vm.repo
    val cats = remember(version) { repo.taskCategories() }
    var edit by remember { mutableStateOf<TaskCategory?>(null) }
    var name by remember { mutableStateOf("") }
    AkScaffold("Task categories", onBack, subtitle = "A task may have many categories but only one project") { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { AkTextField(name, { name = it.take(60) }, Modifier.weight(1f), placeholder = "New category name", singleLine = true); Spacer(Modifier.width(8.dp)); AkButton("Add", { if (name.isNotBlank()) { repo.saveTaskCategory(TaskCategory(D.uuid(), name.trim(), listOf("orange", "slate", "olive", "clay", "graphite").random(), "tag", cats.size), true); name = ""; vm.refresh() } }, small = true, enabled = name.isNotBlank()) }
            Spacer(Modifier.height(10.dp))
            if (cats.isEmpty()) EmptyState("tag", "No categories yet", "Categories label tasks across projects, for example Personal, Work, Study or Health.")
            cats.forEach { cat -> AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { edit = cat }) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("tag", null, c.accentText, 17.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(cat.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text("${repo.allTasksRaw().count { cat.id in it.categoryIds }} tasks", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2) }; AkIcon("pencil", null, c.text2, 16.dp) } } }
        }
    }
    edit?.let { cat -> var n by remember(cat.id) { mutableStateOf(cat.name) }
        AkSheet("Edit category", { edit = null }) {
            AkTextField(n, { n = it.take(60) }, label = "Name", singleLine = true)
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkButton("Save", { if (n.isNotBlank()) { repo.saveTaskCategory(cat.copy(name = n.trim()), false); edit = null; vm.refresh() } }, enabled = n.isNotBlank(), icon = "check"); AkButton("Delete category", { repo.deleteTaskCategory(cat.id); edit = null; vm.refresh(); vm.postToast("Category archived and removed from tasks; tasks are not deleted.") }, variant = "destructive", small = true) }
        }
    }
}

// ================= Shared calendar =================
@Composable
fun CalendarScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    var mode by remember { mutableStateOf("MONTH") }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var filters by remember { mutableStateOf(setOf("TASK", "HABIT", "ROUTINE", "PRAYER", "JOURNAL", "MILESTONE")) }
    val weekStart = try { DayOfWeek.valueOf(s.weekStart) } catch (_: Exception) { DayOfWeek.MONDAY }
    val month = YearMonth.from(anchor)
    val gridStart = D.isoWeekStart(month.atDay(1), s.weekStart)
    val gridEnd = gridStart.plusDays(41)
    val range = when (mode) { "DAY" -> anchor to anchor; "WEEK" -> D.isoWeekStart(anchor, s.weekStart).let { it to it.plusDays(6) }; else -> gridStart to gridEnd }
    val items = remember(version, range, filters) { repo.calendarItems(range.first.toString(), range.second.toString()).filter { it.type in filters } }
    val byDate = remember(items) { items.groupBy { it.date } }
    val typeColors = mapOf("TASK" to c.info, "HABIT" to c.accentGraphic, "ROUTINE" to c.warning, "PRAYER" to c.success, "JOURNAL" to c.accentText, "MILESTONE" to c.text2)
    val typeIcons = mapOf("TASK" to "circle-check", "HABIT" to "repeat", "ROUTINE" to "list-checks", "PRAYER" to "sunrise", "JOURNAL" to "notebook-pen", "MILESTONE" to "flag")
    val typeLabels = mapOf("TASK" to "Tasks", "HABIT" to "Habits", "ROUTINE" to "Routines", "PRAYER" to "Prayer history", "JOURNAL" to "Journal", "MILESTONE" to "Milestones")
    fun openItem(it: CalendarItem) { when (it.type) { "TASK" -> onNavigate("tasks/detail/${it.id}"); "HABIT" -> onNavigate("tasks/habit/${it.id}"); "ROUTINE" -> onNavigate("tasks/routine/${it.id}"); "PRAYER" -> onNavigate("spiritual"); "JOURNAL" -> onNavigate("journal/edit?entryId=${it.id}"); "MILESTONE" -> onNavigate(if (repo.getGoal(it.id) != null) "tasks/goal/${it.id}" else "tasks/project/${it.id}") } }
    AkScaffold("Calendar", onBack, subtitle = "Local to Raad · no system calendar access") { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChipRow(listOf("MONTH" to "Month", "WEEK" to "Week", "DAY" to "Day"), mode, { mode = it }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { typeLabels.forEach { (k, label) -> AkChip(label, selected = k in filters, onClick = { filters = if (k in filters) filters - k else filters + k }, icon = typeIcons[k]) } }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AkIconButton("chevron-left", "Previous ${mode.lowercase()}", { anchor = when (mode) { "MONTH" -> anchor.minusMonths(1); "WEEK" -> anchor.minusWeeks(1); else -> anchor.minusDays(1) }; selectedDate = anchor.toString() }, filled = true)
                Text(when (mode) { "MONTH" -> month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)); "WEEK" -> "${D.fmt(D.isoWeekStart(anchor, s.weekStart).toString(), "d MMM")} – ${D.fmt(D.isoWeekStart(anchor, s.weekStart).plusDays(6).toString(), "d MMM yyyy")}"; else -> D.fmtLong(anchor) }, style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFamily), color = c.text, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                AkIconButton("chevron-right", "Next ${mode.lowercase()}", { anchor = when (mode) { "MONTH" -> anchor.plusMonths(1); "WEEK" -> anchor.plusWeeks(1); else -> anchor.plusDays(1) }; selectedDate = anchor.toString() }, filled = true)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { AkButton("Today", { anchor = LocalDate.now(); selectedDate = LocalDate.now().toString() }, variant = "secondary", small = true, icon = "calendar"); Spacer(Modifier.weight(1f)); Text("${items.size} items in view", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
            if (mode == "MONTH") {
                val dayLabels = (0..6).map { weekStart.plus(it.toLong()).getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH).take(2) }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { dayLabels.forEach { dl -> Text(dl, modifier = Modifier.weight(1f), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp), color = c.text2, textAlign = TextAlign.Center) } }
                AkCard(contentPadding = PaddingValues(6.dp)) {
                    (0 until 6).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            (0 until 7).forEach { col ->
                                val date = gridStart.plusDays((row * 7 + col).toLong()); val iso = date.toString(); val inMonth = date.month == month.month; val isSel = iso == selectedDate; val isToday = date == LocalDate.now(); val dayItems = byDate[iso].orEmpty()
                                Column(Modifier.weight(1f).heightIn(min = 54.dp).padding(2.dp).clip(RoundedCornerShape(8.dp)).background(if (isSel) c.accentSoft else Color.Transparent).then(if (isToday && !isSel) Modifier.border(1.dp, c.accentGraphic, RoundedCornerShape(8.dp)) else Modifier).clickable { selectedDate = iso; if (!inMonth) anchor = date }.padding(3.dp).semantics { contentDescription = "${D.fmtLong(date)}: ${dayItems.size} items" }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(date.dayOfMonth.toString(), style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal), color = if (!inMonth) c.muted else if (isToday || isSel) c.accentText else c.text)
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 3.dp)) { dayItems.take(4).forEach { it -> Box(Modifier.size(5.dp).clip(CircleShape).background(typeColors[it.type] ?: c.text2)) } }
                                    if (dayItems.size > 4) Text("+${dayItems.size - 4}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 9.sp), color = c.text2)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp)); Text("Unrecorded prayers never appear as missed. Recurring tasks and habits shown in the calendar are projections from their rules, not stored future rows.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            } else if (mode == "WEEK") {
                val ws = D.isoWeekStart(anchor, s.weekStart)
                (0..6).forEach { offset ->
                    val date = ws.plusDays(offset.toLong()); val iso = date.toString(); val dayItems = byDate[iso].orEmpty()
                    AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), containerColor = if (iso == selectedDate) c.accentSoft else c.surface, borderColor = if (iso == selectedDate) c.accentGraphic else c.divider, onClick = { selectedDate = iso }) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text(D.fmt(iso, "EEE"), style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp), color = c.accentText, modifier = Modifier.width(44.dp)); Text(date.dayOfMonth.toString(), style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFamily), color = c.text, modifier = Modifier.width(36.dp)); Text(if (dayItems.isEmpty()) "Nothing recorded" else dayItems.take(2).joinToString(" · ") { it.title } + if (dayItems.size > 2) " · +${dayItems.size - 2}" else "", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
                Spacer(Modifier.height(8.dp)); DayItemsList(selectedDate, byDate[selectedDate].orEmpty(), typeIcons, typeColors, onOpen = { openItem(it) })
                Spacer(Modifier.height(8.dp))
            } else {
                DayItemsList(selectedDate, byDate[selectedDate].orEmpty(), typeIcons, typeColors, onOpen = { openItem(it) })
                Spacer(Modifier.height(8.dp))
            }
            if (mode == "MONTH" || mode == "WEEK") {
                Spacer(Modifier.height(6.dp)); SectionTitle("Selected day · ${D.fmt(selectedDate, "EEEE d MMMM")}", icon = "calendar-days"); Spacer(Modifier.height(6.dp))
                DayItemsList(selectedDate, byDate[selectedDate].orEmpty(), typeIcons, typeColors, onOpen = { openItem(it) })
            }
        }
    }
}

@Composable
private fun DayItemsList(iso: String, items: List<CalendarItem>, icons: Map<String, String>, colors: Map<String, Color>, onOpen: (CalendarItem) -> Unit) {
    val c = LocalAk.current.colors
    if (items.isEmpty()) { Text("Nothing recorded for ${D.fmt(iso, "d MMMM")}. Unrecorded prayers are not shown as missed.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); return }
    items.forEach { item ->
        AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp), onClick = { onOpen(item) }) {
            Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(28.dp).clip(CircleShape).background((colors[item.type] ?: c.text2).copy(alpha = 0.15f)), contentAlignment = Alignment.Center) { AkIcon(icons[item.type] ?: "circle", null, colors[item.type] ?: c.text2, 15.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(item.title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, textDecoration = if (item.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null), color = if (item.done) c.text2 else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(item.subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; AkIcon("chevron-right", null, c.muted, 16.dp) }
        }
    }
}
