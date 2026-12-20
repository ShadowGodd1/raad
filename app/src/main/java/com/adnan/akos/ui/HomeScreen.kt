package com.adnan.akos.ui
import com.adnan.akos.core.*

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.adnan.akos.R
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adnan.akos.core.AdhanPrayerEngine
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.Content
import com.adnan.akos.core.D
import com.adnan.akos.core.DashboardSection
import com.adnan.akos.core.Habit
import com.adnan.akos.core.PrayerRecord
import com.adnan.akos.core.Repository
import com.adnan.akos.core.Task
import com.adnan.akos.core.Task as TaskModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SECTION_LABELS = linkedMapOf(
    "overview" to "Daily overview", "next_prayer" to "Next prayer", "prayer_summary" to "Prayer summary",
    "priority_tasks" to "Priority tasks", "habit_summary" to "Habit summary", "journal_shortcut" to "Journal shortcut",
    "streaks" to "Streak summary", "activity" to "Activity preview",
)

@Composable
fun HomeScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onCreate: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState()
    val s by vm.settings.collectAsState()
    val unread by remember(version) { mutableStateOf(vm.repo.unreadNotificationCount()) }
    val scope = rememberCoroutineScope()
    val snack = LocalSnack.current
    var showMore by remember { mutableStateOf(false) }
    var showCustomize by remember { mutableStateOf(false) }
    var undoMsg by remember { mutableStateOf<String?>(null) }
    var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var shown by remember { mutableStateOf(false) }
    var clock by remember { mutableStateOf(LocalDateTime.now()) }
    var dismissedMessage by remember { mutableStateOf(false) }
    var pinCompleteChoice by remember { mutableStateOf<TaskModel?>(null) }
    LaunchedEffect(Unit) { shown = true; while (true) { delay(20_000); clock = LocalDateTime.now() } }
    LaunchedEffect(undoMsg) { if (undoMsg != null) { delay(5000); undoMsg = null; undoAction = null } }

    val repo = vm.repo
    val today = D.today(s.rolloverMinutes)
    val nowMs = System.currentTimeMillis()
    val data = remember(version, today) { HomeData(repo, s) }
    val sections = remember(version) { repo.dashboardSections().filter { it.visible }.sortedBy { it.position } }
    val messageId = Content.messageForDay(today).first
    val message = Content.messageForDay(today).second
    LaunchedEffect(today) { if (s.motivationalEnabled && s.lastMotivationDate != today) vm.updateSettings { it.copy(lastMotivationDate = today, lastMotivationId = messageId) } }

    fun runUndo(msg: String, action: () -> Unit) { undoMsg = msg; undoAction = action }

    Column(modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        // Primary header
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(8.dp)); Wordmark(Modifier.weight(1f))
            AkIconButton("search", "Search Raad", { onNavigate("search") })
            AkIconButton("bell", "Notification Centre", { onNavigate("more/notifications") }, badge = unread)
            AkIconButton("menu", "More", { showMore = true })
            AkIconButton("plus", "Create new", onCreate, tint = c.accentGraphic)
        }
        AnimatedVisibility(visible = shown, enter = fadeIn(tween(if (p.reduceMotion) 0 else 320))) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                // Greeting & date
                Text(clock.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)), style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text2)
                Spacer(Modifier.height(4.dp))
                Text((D.greeting(clock.toLocalTime()) + if (s.preferredName.isNotBlank()) ", ${s.preferredName}" else "") + ".", style = androidx.compose.material3.MaterialTheme.typography.displaySmall, color = c.text, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(6.dp))
                Text("Your mind. Your spirit. Your ambitions. Your life.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                Spacer(Modifier.height(12.dp))
                UndoBar(undoMsg, { undoAction?.invoke(); undoMsg = null; undoAction = null })
                if (undoMsg != null) Spacer(Modifier.height(8.dp))
                if (s.motivationalEnabled && !dismissedMessage) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.accentSoft).padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        AkIcon("sparkles", null, c.accentText, 17.dp); Spacer(Modifier.width(10.dp))
                        Text(message, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = LoraFamily, fontSize = 14.sp), color = c.text, modifier = Modifier.weight(1f))
                        AkIconButton("x", "Dismiss reflection", { dismissedMessage = true }, tint = c.text2, iconSize = 17.dp)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(8.dp))

                sections.forEach { sec ->
                    when (sec.key) {
                        "overview" -> {
                            SectionTitle("Today at a glance", icon = "calendar-days", actionLabel = "View details", onAction = { onNavigate("progress") })
                            Spacer(Modifier.height(10.dp))
                            AkCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                                Text("Prayer progress", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text2)
                                Spacer(Modifier.height(2.dp))
                                Text(data.prayerLabel, style = androidx.compose.material3.MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = c.text)
                                Spacer(Modifier.height(10.dp))
                                AkSegmentedProgress(5, active = (data.prayerProgress ?: 0f) * 5f, color = c.accent)
                                Spacer(Modifier.height(8.dp))
                                val prayerCaption = when {
                                    data.prayerTotal == 0 -> "No prayers recorded today"
                                    data.prayerDone == 0 -> "None recorded today"
                                    data.prayerDone == 1 -> "One prayer recorded today"
                                    else -> "${data.prayerDone} prayers recorded today"
                                }
                                Text(prayerCaption, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                                Spacer(Modifier.height(14.dp)); AkDivider(); Spacer(Modifier.height(12.dp))
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onNavigate("tasks/habits") }.padding(end = 6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("repeat", null, c.accentText, 17.dp) }
                                            Spacer(Modifier.width(9.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text("Habits", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text2, maxLines = 1)
                                                Text("${data.habitsDone} / ${data.habitsExpected}", style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = c.text, maxLines = 1)
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        AkLinearProgress(data.habitProgress, color = c.accent, height = 4.dp)
                                    }
                                    Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(52.dp).background(c.divider))
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) {
                                        val e = data.todayEntry
                                        onNavigate(if (e != null) "journal/edit?entryId=${e.id}" else "journal/edit?type=daily")
                                    }.padding(start = 4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("notebook-pen", null, c.accentText, 17.dp) }
                                            Spacer(Modifier.width(9.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text("Journal", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text2, maxLines = 1)
                                                Text(data.journalLabel, style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = if (data.journalProgress >= 1f) c.text else c.accentText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            AkIcon("chevron-right", null, c.muted, 18.dp)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        AkLinearProgress(data.journalProgress, color = c.accent, height = 4.dp)
                                    }
                                }
                                if (data.overdueTasks > 0) {
                                    Spacer(Modifier.height(12.dp))
                                    Row(Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(10.dp)).background(c.surface2).clickable(role = Role.Button) { onNavigate("tasks?view=OVERDUE") }.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AkIcon("triangle-alert", null, c.warning, 14.dp); Spacer(Modifier.width(5.dp)); Text("${data.overdueTasks} overdue ${if (data.overdueTasks == 1) "task" else "tasks"}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text)
                                    }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                        "next_prayer" -> {
                            NextPrayerCard(vm, data, nowMs, onNavigate)
                            Spacer(Modifier.height(20.dp))
                        }
                        "prayer_summary" -> {
                            SectionTitle("Prayer summary", icon = "sunrise", actionLabel = "Open", onAction = { onNavigate("spiritual") })
                            Spacer(Modifier.height(8.dp))
                            AkCard {
                                AdhanPrayerEngine.PRAYERS.forEach { prayer ->
                                    val rec = data.todayPrayerRecords[prayer]
                                    val status = rec?.status
                                    Row(Modifier.fillMaxWidth().clickable { onNavigate("spiritual") }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AkIcon(AdhanPrayerEngine.icon(prayer), null, c.accentText, 19.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(AdhanPrayerEngine.label(prayer), style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text, modifier = Modifier.width(72.dp))
                                        Text(data.todayTimes?.times?.get(prayer)?.let { D.fmtTime(it, s.use24h) } ?: "—", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily), color = c.text2, modifier = Modifier.weight(1f))
                                        AkIcon(AdhanPrayerEngine.statusIcon(status), null, if (status == "ON_TIME") c.success else if (status == "MISSED") c.error else if (status == null) c.muted else c.text2, 15.dp)
                                        Spacer(Modifier.width(5.dp))
                                        Text(AdhanPrayerEngine.statusLabel(status), style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = if (status == null) c.text2 else c.text)
                                    }
                                }
                                Spacer(Modifier.height(4.dp)); AkDivider(); Spacer(Modifier.height(8.dp))
                                Text("Unrecorded is not missed. Recording a prayer is always your choice.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                        "priority_tasks" -> {
                            SectionTitle("Priority tasks", icon = "flag", actionLabel = "All tasks", onAction = { onNavigate("tasks") })
                            Spacer(Modifier.height(8.dp))
                            if (data.priorityTasks.isEmpty()) {
                                AkCard(containerColor = c.surface, borderColor = c.divider) {
                                    Text("No pinned priorities yet", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
                                    Spacer(Modifier.height(4.dp))
                                    Text("Pin up to three tasks to keep them in view here. Empty slots stay empty, nothing is filled in automatically.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                                    Spacer(Modifier.height(10.dp)); AkButton("Open Tasks", { onNavigate("tasks") }, variant = "secondary", icon = "target", small = true)
                                }
                            } else {
                                AkCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                                    data.priorityTasks.forEach { t ->
                                        val openKidCount = remember(version, t.id) { repo.subtasks(t.id).count { it.status !in setOf("COMPLETED", "CANCELLED") } }
                                        Row(Modifier.fillMaxWidth().clickable { onNavigate("tasks/detail/${t.id}") }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(28.dp).clip(CircleShape).border(1.6.dp, p.priorityColor(t.priority), CircleShape).clickable(role = Role.Button) {
                                                if (openKidCount > 0) pinCompleteChoice = t
                                                else { repo.completeTask(t.id); vm.refreshAndSchedule(); runUndo("Task completed") { repo.reopenTask(t.id); vm.refresh() } }
                                            }.semantics { contentDescription = "Complete task ${t.title}" }, contentAlignment = Alignment.Center) { Box(Modifier.size(8.dp).clip(CircleShape).background(p.priorityColor(t.priority).copy(alpha = 0.25f))) }
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(t.title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                val sub = listOfNotNull(if (t.dueDate != null) D.relativeDay(t.dueDate, today) else null, if (t.priority != "NORMAL") t.priority.lowercase().replaceFirstChar { it.uppercase() } else null, data.projectName(t.projectId), if (openKidCount > 0) "$openKidCount open " + if (openKidCount == 1) "subtask" else "subtasks" else null).joinToString(" · ")
                                                if (sub.isNotBlank()) Text(sub, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                                            }
                                            AkIcon("chevron-right", null, c.muted, 18.dp)
                                        }
                                        if (t != data.priorityTasks.last()) AkDivider(Modifier.padding(horizontal = 12.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                        "habit_summary" -> {
                            SectionTitle("Habits today", icon = "repeat", actionLabel = "Manage", onAction = { onNavigate("tasks/habits") })
                            Spacer(Modifier.height(8.dp))
                            AkCard {
                                if (data.todayHabits.isEmpty()) {
                                    Text("Nothing scheduled today", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
                                    Spacer(Modifier.height(4.dp)); Text("Habits are repeated behaviours, not tasks. Create one with a schedule and a clear target.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                                    Spacer(Modifier.height(10.dp)); AkButton("New habit", { onNavigate("tasks/habit") }, variant = "secondary", icon = "plus", small = true)
                                } else {
                                    Text("${data.habitsDone} of ${data.habitsExpected} expected habits completed", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text)
                                    Spacer(Modifier.height(8.dp))
                                    data.todayHabits.take(4).forEach { h ->
                                        val done = repo.habitSatisfiedOn(h, today)
                                        val occ = repo.occurrenceFor(h.id, today, 0)
                                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onNavigate("tasks/habit/${h.id}") }, verticalAlignment = Alignment.CenterVertically) {
                                            val measurable = h.version?.measurementType != "BOOLEAN" && h.version?.measurementType != null
                                            val target = h.version?.targetValue ?: 1.0
                                            if (measurable) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    AkIconButton("minus", "Remove one ${h.version?.unitLabel ?: ""} from ${h.name}", { if (occ != null) { repo.voidLastHabitIncrement(h.id, today); vm.refresh() } }, tint = c.text2, iconSize = 18.dp, enabled = (occ?.valueTotal ?: 0.0) > 0)
                                                    Text("${formatNum(occ?.valueTotal ?: 0.0)}/${formatNum(target)}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = if (done) c.success else c.text, modifier = Modifier.width(62.dp))
                                                    AkIconButton("plus", "Add one ${h.version?.unitLabel ?: ""} to ${h.name}", { repo.addHabitIncrement(h.id, today, 1.0); vm.refresh() }, tint = c.accentText, iconSize = 20.dp)
                                                }
                                            } else {
                                                Box(Modifier.size(30.dp).clip(CircleShape).background(if (done) c.success else c.surface2).border(1.5.dp, if (done) c.success else c.divider, CircleShape).clickable(role = Role.Button) {
                                                    if (done) { repo.undoHabitOccurrence(h.id, today); vm.refresh(); runUndo("Habit unchecked") { repo.recordHabitOutcome(h.id, today, "COMPLETED"); vm.refresh() } }
                                                    else { repo.recordHabitOutcome(h.id, today, "COMPLETED"); vm.refresh(); runUndo("Habit completed") { repo.undoHabitOccurrence(h.id, today); vm.refresh() } }
                                                }.semantics { contentDescription = if (done) "Mark ${h.name} not done" else "Complete ${h.name}" }, contentAlignment = Alignment.Center) { if (done) AkIcon("check", null, Color.White, 16.dp) }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) { Text(h.name, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(repo.frequencyLabel(h.version) + if (h.version?.measurementType != "BOOLEAN" && h.version?.measurementType != null) " · target ${formatNum(target)} ${h.version?.unitLabel ?: ""}" else "", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                                            if (done) AkIcon("circle-check", null, c.success, 18.dp)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                        "journal_shortcut" -> {
                            SectionTitle("Journal", icon = "notebook-pen", actionLabel = "Open Journal", onAction = { onNavigate("journal") })
                            Spacer(Modifier.height(8.dp))
                            val e = data.todayEntry
                            AkCard(onClick = { onNavigate(if (e != null) "journal/edit?entryId=${e.id}" else "journal/edit?type=daily") }) {
                                if (e != null) {
                                    Text("Today's entry", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText)
                                    Spacer(Modifier.height(5.dp))
                                    Text(e.title.ifBlank { "Untitled" }, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(5.dp))
                                    Text(e.body.lineSequence().take(2).joinToString(" ").take(140), style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(8.dp)); Text("${e.wordCount} words · ${D.timeAgo(e.updatedAt)}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2)
                                } else {
                                    Text("A few honest minutes", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text)
                                    Spacer(Modifier.height(4.dp)); Text("You have not written today. Start with one true sentence.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                                    Spacer(Modifier.height(8.dp)); Text("Prompt: ${data.prompt}", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = LoraFamily), color = c.accentText)
                                    Spacer(Modifier.height(10.dp)); AkButton("Write today's entry", { onNavigate("journal/edit?type=daily&prompt=${android.net.Uri.encode(data.prompt)}") }, icon = "feather", small = true)
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                        "streaks" -> {
                            SectionTitle("Current streaks", icon = "flame", actionLabel = "Progress", onAction = { onNavigate("progress") })
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(Triple("Journal", data.journalStreak.current, "notebook-pen"), Triple("Tasks", data.taskStreak.current, "circle-check"), Triple("Habits", data.habitBestStreak, "repeat")).forEach { (label, n, icon) ->
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(16.dp)).clickable { onNavigate("progress") }.padding(horizontal = 8.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        AkIcon(icon, null, if (n > 0) c.accentGraphic else c.muted, 18.dp)
                                        Spacer(Modifier.height(6.dp)); Text(n.toString(), style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFamily, fontWeight = FontWeight.SemiBold), color = c.text)
                                        Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text2)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp)); Text("Streaks are separate and never combined. An unrecorded day is unknown, not a failure.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                            Spacer(Modifier.height(20.dp))
                        }
                        "activity" -> {
                            SectionTitle("Recent activity", icon = "activity", actionLabel = "Progress", onAction = { onNavigate("progress") })
                            Spacer(Modifier.height(8.dp))
                            AkCard {
                                if (data.activityCounts.values.sum() == 0) {
                                    Text("No activity recorded yet", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
                                    Spacer(Modifier.height(4.dp)); Text("The heatmap counts qualifying actions once per local day: writing, tasks, habits, routines, voluntary prayers, goals, projects and reviews. Obligatory prayers are shown separately.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                                } else {
                                    AkHeatmap(data.activityCounts, weeks = 10, onDayClick = { _, _ -> onNavigate("progress") })
                                    Spacer(Modifier.height(8.dp)); Text("${data.activityCounts.values.sum()} qualifying actions in the last 10 weeks", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Raad · offline, local-only, yours", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, letterSpacing = 0.6.sp), color = c.text2)
                    Spacer(Modifier.height(4.dp))
                    Text("Built by Adnan Mohamud", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, letterSpacing = 0.6.sp, fontWeight = FontWeight.SemiBold), color = c.accentText)
                }
            }
        }
    }

    if (showMore) {
        AkSheet("More", { showMore = false }) {
            listOf(
                Triple("archive", "Archive", "Archived records and On This Day") to "more/archive",
                Triple("trash-2", "Trash", "Recover or permanently delete") to "more/trash",
                Triple("bell", "Notification Centre", "Read local notification history") to "more/notifications",
                Triple("settings", "Settings", "Appearance, prayer, security, backup") to "more/settings",
                Triple("circle-help", "Help", "Offline guide and troubleshooting") to "more/help",
                Triple("info", "About Raad", "Version, privacy, licences, feedback") to "more/about",
            ).forEach { (item, route) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showMore = false; onNavigate(route) }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) { AkIcon(item.first, null, c.text, 18.dp) }
                    Spacer(Modifier.width(12.dp)); Column { Text(item.second, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text); Text(item.third, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                }
            }
            Spacer(Modifier.height(4.dp)); AkDivider(); Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showMore = false; showCustomize = true }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(36.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("layout-grid", null, c.accentText, 18.dp) }; Spacer(Modifier.width(12.dp)); Column { Text("Customise Home", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text); Text("Show, hide and reorder sections", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) } }
            Spacer(Modifier.height(4.dp))
        }
    }
    if (showCustomize) {
        var layout by remember { mutableStateOf(repo.dashboardSections().sortedBy { it.position }) }
        AkSheet("Customise Home", { showCustomize = false; vm.refresh() }) {
            Text("Reorder with the arrow buttons, or hide sections you do not need. Changes are saved locally.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            layout.forEachIndexed { idx, sec ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(SECTION_LABELS[sec.key] ?: sec.key, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text); Text(if (sec.visible) "Visible" else "Hidden", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
                    AkIconButton("arrow-up", "Move ${SECTION_LABELS[sec.key]} up", { if (idx > 0) { layout = layout.toMutableList().also { val x = it.removeAt(idx); it.add(idx - 1, x) } } }, enabled = idx > 0, iconSize = 18.dp)
                    AkIconButton("arrow-down", "Move ${SECTION_LABELS[sec.key]} down", { if (idx < layout.lastIndex) { layout = layout.toMutableList().also { val x = it.removeAt(idx); it.add(idx + 1, x) } } }, enabled = idx < layout.lastIndex, iconSize = 18.dp)
                    AkIconButton(if (sec.visible) "eye" else "eye-off", if (sec.visible) "Hide ${SECTION_LABELS[sec.key]}" else "Show ${SECTION_LABELS[sec.key]}", { layout = layout.toMutableList().also { it[idx] = sec.copy(visible = !sec.visible) } }, tint = if (sec.visible) c.accentText else c.text2, iconSize = 18.dp)
                }
                if (idx < layout.lastIndex) AkDivider()
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AkButton("Save layout", { repo.saveDashboardSections(layout); showCustomize = false; vm.refresh() }, icon = "check")
                AkButton("Restore default", { repo.resetDashboardSections(); layout = repo.dashboardSections(); vm.refresh() }, variant = "secondary", small = true)
            }
        }
    }
    pinCompleteChoice?.let { t ->
        val openKids = remember(t.id, version) { repo.subtasks(t.id).filter { it.status !in setOf("COMPLETED", "CANCELLED") } }
        AkSheet("Complete \u201c${t.title.take(40)}\u201d?", { pinCompleteChoice = null }) {
            Text("This task has ${openKids.size} open ${if (openKids.size == 1) "subtask" else "subtasks"}. Complete the parent only (default focus) and leave them open, or complete every open descendant too. Completed descendants stay completed.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
            Spacer(Modifier.height(10.dp))
            AkButton("Complete parent only", { repo.completeTask(t.id, "APP", false); pinCompleteChoice = null; vm.refreshAndSchedule(); runUndo("Parent completed; subtasks stay open") { repo.reopenTask(t.id); vm.refresh() } }, icon = "check", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            AkButton("Complete parent and all open descendants", { repo.completeTask(t.id, "APP", true); pinCompleteChoice = null; vm.refreshAndSchedule(); runUndo("Task and open descendants completed") { repo.reopenTask(t.id); vm.refresh() } }, variant = "secondary", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            AkButton("Return without changes", { pinCompleteChoice = null }, variant = "tertiary", modifier = Modifier.fillMaxWidth())
        }
    }
}

private data class HomeData(
    val taskProgress: Float?, val taskLabel: String, val prayerProgress: Float?, val prayerLabel: String, val prayerDone: Int, val prayerTotal: Int,
    val habitProgress: Float?, val habitLabel: String, val journalProgress: Float, val journalLabel: String,
    val overdueTasks: Int, val todayTimes: com.adnan.akos.core.PrayerDayTimes?, val todayPrayerRecords: Map<String, PrayerRecord>,
    val priorityTasks: List<TaskModel>, val todayHabits: List<Habit>, val habitsDone: Int, val habitsExpected: Int,
    val todayEntry: com.adnan.akos.core.JournalEntry?, val prompt: String, val journalStreak: com.adnan.akos.core.Streak,
    val taskStreak: com.adnan.akos.core.Streak, val habitBestStreak: Int, val activityCounts: Map<String, Int>,
    val nextPrayer: Triple<String, String, Long>?, val currentPeriod: String, val projects: Map<String, String>,
) {
    fun taskChildrenOpen(id: String): Boolean = false
    fun projectName(id: String?): String? = id?.let { projects[it] }
}

private fun formatNum(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v)

private fun buildHomeData(repo: Repository, s: com.adnan.akos.core.Settings): HomeData {
    val today = D.today(s.rolloverMinutes)
    val now = System.currentTimeMillis()
    val tasks = repo.allTasksRaw()
    val completedToday = tasks.count { it.status == "COMPLETED" && it.completedAt != null && D.dateOf(it.completedAt) == today }
    val openDueToday = tasks.count { it.status in setOf("TODO", "IN_PROGRESS") && it.dueDate == today }
    val overdue = tasks.count { it.status in setOf("TODO", "IN_PROGRESS") && it.dueDate != null && it.dueDate < today }
    val taskProgress = if (completedToday + openDueToday == 0) null else completedToday.toFloat() / (completedToday + openDueToday)
    val projects = repo.listProjects(includeArchived = true).associate { it.id to it.name }

    val profile = repo.activeLocation()
    val cfg = repo.prayerConfig()
    val todayTimes = try { profile?.let { repo.prayerService.forDate(LocalDate.now(ZoneId.of(it.timezoneId)), it, cfg) } } catch (_: Exception) { null }
    val prayerRecs = repo.prayerRecords(today, today)
    val recsForDay = prayerRecs.filterKeys { it.first == today }.entries.associate { it.key.second to it.value }
    val applicable = AdhanPrayerEngine.PRAYERS.count { recsForDay[it]?.status !in setOf("EXCUSED", "NOT_APPLICABLE") }
    val performed = AdhanPrayerEngine.PRAYERS.count { recsForDay[it]?.status in setOf("ON_TIME", "LATE") }
    val prayerProgress = if (applicable == 0) null else performed.toFloat() / applicable
    val nextPrayer = try { profile?.let { repo.prayerService.nextPrayer(it, cfg, now) } } catch (_: Exception) { null }
    val current = try { profile?.let { repo.prayerService.currentPeriod(it, cfg, now) } } catch (_: Exception) { null }
    val currentPeriod = if (current != null) "${AdhanPrayerEngine.label(current.second)} until ${D.fmtTime(current.third.second, s.use24h)}" else "Prayer times unavailable"

    val habits = repo.allHabitsRaw().filter { it.lifecycleState == "ACTIVE" && repo.expectedOn(it, today) }
    var habitsDone = 0; var partial = 0.0; var expectedCount = 0
    habits.forEach { h ->
        val occ = repo.occurrenceFor(h.id, today, 0)
        if (occ?.outcome == "SKIPPED") return@forEach
        expectedCount++
        if (repo.habitSatisfiedOn(h, today)) habitsDone++
        else if (occ?.outcome == "PARTIAL" && h.version?.measurementType != "BOOLEAN") partial += ((occ.valueTotal ?: 0.0) / (h.version?.targetValue ?: 1.0)).coerceIn(0.0, 1.0)
    }
    val habitProgress = if (expectedCount == 0) null else ((habitsDone + partial) / expectedCount).toFloat().coerceIn(0f, 1f)

    val entriesToday = repo.listEntries().filter { it.localDate == today }
    val fragmentsToday = repo.listFragments().filter { it.localDate == today }
    val written = entriesToday.isNotEmpty() || fragmentsToday.isNotEmpty()
    val todayEntry = entriesToday.firstOrNull()
    val prompt = repo.promptsList().let { it[(today.hashCode().let { h -> if (h < 0) -h else h }) % it.size].text }
    val journalStreak = repo.journalStreak(); val taskStreak = repo.taskStreak()
    val habitBest = repo.allHabitsRaw().maxOfOrNull { repo.habitStreak(it).current } ?: 0
    val from = LocalDate.now().minusDays(70).toString()
    val counts = repo.activityCounts(from, today)
    val pinned = tasks.filter { it.isPinned && it.status in setOf("TODO", "IN_PROGRESS", "INBOX") }.sortedBy { it.pinnedOrder ?: 999 }.take(3)

    return HomeData(
        taskProgress, if (completedToday + openDueToday == 0) "None" else "$completedToday of ${completedToday + openDueToday}", prayerProgress, if (applicable == 0) "None" else "$performed of $applicable", performed, applicable,
        habitProgress, if (expectedCount == 0) "None" else "$habitsDone of $expectedCount", if (written) 1f else 0f, if (written) "Written" else "Not yet",
        overdue, todayTimes, recsForDay, pinned, habits, habitsDone, expectedCount, todayEntry, prompt, journalStreak, taskStreak, habitBest, counts, nextPrayer, currentPeriod, projects,
    )
}

private fun HomeData(repo: Repository, s: com.adnan.akos.core.Settings): HomeData = buildHomeData(repo, s)

@Composable
private fun NextPrayerCard(vm: AppViewModel, data: HomeData, nowMs: Long, onNavigate: (String) -> Unit) {
    val c = LocalAk.current.colors
    val settings by vm.settings.collectAsState()
    val next = data.nextPrayer
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(c.accentSoft, c.surface2)))
            .border(1.dp, c.divider.copy(alpha = 0.7f), shape)
            .clickable(role = Role.Button, onClick = { onNavigate("spiritual") }),
    ) {
        Image(
            painter = painterResource(R.drawable.ak_hero_sunrise), contentDescription = null,
            modifier = Modifier.align(Alignment.BottomEnd).padding(top = 8.dp).size(width = 176.dp, height = 126.dp),
        )
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(c.accent).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("Next prayer", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = c.onAccent)
            }
            Spacer(Modifier.height(12.dp))
            if (next != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(AdhanPrayerEngine.label(next.second), style = androidx.compose.material3.MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.SemiBold), color = c.text)
                    Spacer(Modifier.width(10.dp))
                    Text(D.fmtTime(next.third, settings.use24h), style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFamily, fontFeatureSettings = "tnum"), color = c.text2, modifier = Modifier.padding(bottom = 4.dp))
                }
                Spacer(Modifier.height(6.dp))
                val rem = (next.third - nowMs).coerceAtLeast(0)
                val h = rem / 3_600_000; val m = (rem % 3_600_000) / 60_000
                val today = D.today(settings.rolloverMinutes)
                val dayLabel = when (next.first) {
                    today -> "today"
                    D.parse(today).plusDays(1).toString() -> "tomorrow"
                    else -> D.fmt(next.first, "EEE d MMM")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AkIcon("timer", null, c.accentText, 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("in ${if (h > 0) "${h}h " else ""}${m}m · $dayLabel", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium), color = c.text)
                }
                Spacer(Modifier.height(6.dp))
                Text(data.currentPeriod, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(c.surface.copy(alpha = 0.86f)).border(1.dp, c.divider, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("View prayer times", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text)
                    Spacer(Modifier.width(8.dp))
                    AkIcon("arrow-right", null, c.text, 16.dp)
                }
            } else {
                Text("Prayer times unavailable", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = c.text)
                Spacer(Modifier.height(4.dp))
                Text("Check the active location and calculation settings in Spiritual.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            }
        }
    }
}
