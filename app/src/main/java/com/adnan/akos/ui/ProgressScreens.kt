@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adnan.akos.core.AdhanPrayerEngine
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.D
import com.adnan.akos.core.Review
import com.adnan.akos.core.ReviewPeriod
import com.adnan.akos.core.Streak
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProgressScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onCreate: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    val today = LocalDate.now(); val todayIso = today.toString()
    var overviewRange by remember { mutableStateOf("WEEK") }
    var heatView by remember { mutableStateOf(s.heatmapView) }
    var selectedDay by remember { mutableStateOf<String?>(null) }
    var showStatsTable by remember { mutableStateOf(false) }
    val metrics = remember(version, overviewRange) {
        val period = when (overviewRange) { "WEEK" -> today.minusDays(6) to today; "MONTH" -> today.withDayOfMonth(1) to today; "YEAR" -> today.withDayOfYear(1) to today; else -> today.minusDays(29) to today }
        repo.computePeriodMetrics(period.first.toString(), period.second.toString()) to period
    }
    val m = metrics.first; val period = metrics.second
    val counts = remember(version, heatView) {
        val raw = repo.activityCounts(today.minusDays(7L * 26).toString(), todayIso)
        if (heatView == "absolute") raw else {
            val norm = repo.normalisedHeatLevels(today)
            val out = HashMap<String, Int>()
            raw.keys.forEach { d -> val lvl = norm.values.maxOfOrNull { it[d] ?: 0 } ?: 0; out[d] = when (lvl) { 0 -> 0; 1 -> 1; 2 -> 2; 3 -> 4; else -> 7 } }
            out
        }
    }
    val streaks = remember(version) { listOf(repo.journalStreak(), repo.taskStreak(), repo.prayerStreak(), repo.sunnahStreak(), repo.routineStreak()) }
    val habitStreaks = remember(version) { repo.allHabitsRaw().filter { it.streakEligible }.map { it to repo.habitStreak(it) } }
    val goalToday = D.parse(D.today(s.rolloverMinutes))
    // Only goals that are ACTIVE or ACHIEVED and carry an explicit recurring target produce a streak entry.
    val goalStreaks = remember(version, goalToday) { repo.listGoals().mapNotNull { g -> repo.goalStreak(g, goalToday)?.let { g to it } } }
    val achievements = remember(version) { repo.achievements() }
    val records = remember(version) { repo.personalRecords() }
    val catStats = remember(version, overviewRange) { repo.categoryStats(period.first.toString(), period.second.toString()) }
    val reviews = remember(version) { repo.reviews() }
    val last7Tasks = remember(version) { (6 downTo 0).map { d -> val iso = today.minusDays(d.toLong()).toString(); D.weekdayShort(iso) to repo.eventsOn(iso).filter { it.eventType == "TASK_COMPLETED" && it.reversedByEventId == null && it.origin != "BULK" }.map { it.sourceId }.distinct().size.toFloat() } }

    AkScaffold("Progress", actions = {
        AkIconButton("search", "Search all records", { onNavigate("search") })
        AkIconButton("notebook-pen", "Write a review", { onNavigate("progress/review?type=WEEK") })
        AkIconButton("plus", "Create new", onCreate, tint = c.accentGraphic)
    }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("Everything here comes from what you actually recorded. Heatmaps and statistics are an activity representation, never a spiritual, moral or productivity score.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(12.dp))

            // Activity overview
            SectionTitle("Activity overview", icon = "activity"); Spacer(Modifier.height(6.dp))
            ChipRow(listOf("WEEK" to "7 days", "MONTH" to "This month", "YEAR" to "This year", "DAYS30" to "30 days"), overviewRange, { overviewRange = it })
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Active days", (m.optInt("active_days")).toString(), Modifier.weight(1f)); StatCard("Qualifying actions", m.optInt("qualifying_actions").toString(), Modifier.weight(1f)); StatCard("Journal words", m.optInt("journal_words").toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            AkCard {
                Text("Text summary", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text); Spacer(Modifier.height(4.dp))
                fun count(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"
                Text("${D.fmt(period.first.toString(), "d MMM")} – ${D.fmt(period.second.toString(), "d MMM yyyy")}: ${count(m.optInt("active_days"), "active day")}, ${count(m.optInt("qualifying_actions"), "qualifying action")}, ${count(m.optInt("journal_entries"), "journal entry")} (${count(m.optInt("journal_words"), "word")}), ${count(m.optInt("tasks_completed"), "task")} completed, ${count(m.optInt("habits_completed"), "habit completion")}, ${count(m.optInt("routines_completed"), "routine")}, ${count(m.optInt("voluntary_prayers"), "voluntary prayer")}, ${count(m.optInt("prayers_on_time"), "prayer")} on time and ${m.optInt("prayers_late")} late.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                Spacer(Modifier.height(8.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Text("Last 7 days · tasks completed individually", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text, modifier = Modifier.weight(1f)); Text(if (showStatsTable) "Chart" else "Table", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentText, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showStatsTable = !showStatsTable }.padding(6.dp)) }
                Spacer(Modifier.height(4.dp))
                if (!showStatsTable) AkBarChart(last7Tasks, color = c.info) else last7Tasks.forEach { (label, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text(label, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.width(52.dp)); Text("${v.toInt()} completed", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text) } }
            }
            Spacer(Modifier.height(16.dp))

            // Heatmap
            SectionTitle("Contribution heatmap", icon = "layout-grid"); Spacer(Modifier.height(4.dp))
            Text("Each square is one local day (per the stored event date; future dates are disabled). Qualifying actions: journal entry saved, fragment created, task completed, habit occurrence completed, routine completed, voluntary prayer completed, goal achieved, project completed, review saved. Obligatory prayers, missed, skipped and cancelled items are not counted.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Absolute", selected = heatView == "absolute", onClick = { heatView = "absolute" }); AkChip("Normalised by category", selected = heatView == "normalised", onClick = { heatView = "normalised" }) }
            Spacer(Modifier.height(6.dp))
            AkCard {
                val total = counts.values.sum()
                Text(if (heatView == "absolute") "$total qualifying actions in the last 26 weeks" else "Normalised view: each category is compared with your own trailing 90-day history (P90, floor 4); fewer than 14 non-zero days falls back to absolute thresholds.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(8.dp))
                AkHeatmap(counts, weeks = 26, selectedDate = selectedDay, onDayClick = { d, _ -> selectedDay = if (selectedDay == d) null else d })
                Spacer(Modifier.height(6.dp)); Text("Tap a day for its activity and record links. Screen readers announce each week's date range and daily summaries.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2)
            }
            Spacer(Modifier.height(16.dp))

            // Streaks
            SectionTitle("Streaks, separate, never combined", icon = "flame"); Spacer(Modifier.height(4.dp))
            Text("A day with no record is unknown, not failed. The prayer streak means: “Consecutive days with all applicable prayers recorded as performed (on time or late)”. Qada never retroactively completes a day. ${if (s.pauseStreaksWhenAway) "Pause when not using Raad is ON: days with no app activity at all pause the streak." else "Pause when not using Raad is OFF: a missing expected day ends a strict streak without creating a missed record."}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp))
            listOf(Triple("notebook-pen", "Journal", streaks[0]), Triple("circle-check", "Tasks (individual only; bulk excluded)", streaks[1]), Triple("sunrise", "Prayer consistency", streaks[2]), Triple("sparkles", "Sunnah", streaks[3]), Triple("list-checks", "Routines", streaks[4])).forEach { (icon, label, st) -> StreakCard(icon, label, st, c) ; Spacer(Modifier.height(6.dp)) }
            if (habitStreaks.isNotEmpty()) { Spacer(Modifier.height(4.dp)); Text("Habits", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); habitStreaks.forEach { (h, st) -> StreakCard("repeat", h.name, st, c); Spacer(Modifier.height(6.dp)) } }
            if (goalStreaks.isNotEmpty()) {
                Spacer(Modifier.height(4.dp)); Text("Goals with a recurring target", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp))
                goalStreaks.forEach { (g, st) ->
                    val unitSuffix = g.unitLabel?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                    GoalStreakCard(g.title, "${formatGoalAmount(st.target)}$unitSuffix per ${st.periodUnit}", st, c)
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(12.dp))

            // Achievements
            SectionTitle("Achievements", icon = "trophy"); Spacer(Modifier.height(4.dp))
            Text("${achievements.count { it.unlockedAt != null }} of ${achievements.size} unlocked. Unlocks are local historical facts; trashing a source record never revokes one. No leaderboards or artificial scarcity.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp))
            achievements.forEach { a -> val unlocked = a.unlockedAt != null
                AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), containerColor = if (unlocked) c.surface else c.surface, contentPadding = PaddingValues(12.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(40.dp).clip(CircleShape).background(if (unlocked) c.accentSoft else c.surface2), contentAlignment = Alignment.Center) { AkIcon(if (unlocked) a.iconKey else "lock-keyhole", null, if (unlocked) c.accentText else c.muted, 19.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(a.name, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = if (unlocked) c.text else c.text2); Text(a.description, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2); if (unlocked) Text("Unlocked ${D.fmtMillis(a.unlockedAt!!, "d MMM yyyy")}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.accentText) }; if (unlocked) AkIcon("badge-check", "Unlocked", c.success, 20.dp) } }
            }
            Spacer(Modifier.height(16.dp))

            // Personal records
            SectionTitle("Personal records", icon = "medal"); Spacer(Modifier.height(4.dp))
            Text("Objective maxima and minima from your own records, not rankings.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(6.dp))
            AkCard { records.forEachIndexed { i, (label, value) -> Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, modifier = Modifier.weight(1f)); Text(value, style = androidx.compose.material3.MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFamily), color = c.text) }; if (i < records.lastIndex) AkDivider() } }
            Spacer(Modifier.height(16.dp))

            // Category statistics
            SectionTitle("Category statistics", icon = "bar-chart-3"); Spacer(Modifier.height(4.dp))
            Text("Categories are shown separately so a high-volume task day cannot hide the rest. Every chart has a text summary; the table below is the tabular alternative.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(6.dp))
            AkCard {
                catStats.forEachIndexed { i, cs -> Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Text(cs.label, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, modifier = Modifier.weight(1f)); Text("${cs.count} ${cs.unit}", style = androidx.compose.material3.MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFamily), color = c.text) }; if (i < catStats.lastIndex) AkDivider() }
            }
            Spacer(Modifier.height(16.dp))

            // Reviews
            SectionTitle("Reviews & summaries", icon = "notebook-pen"); Spacer(Modifier.height(4.dp))
            Text("Reviews are written by you. Weekly covers the previous configured week; monthly the previous calendar month; yearly the previous calendar year. Metrics snapshots are frozen at creation. Prompts can be skipped and drafts saved.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val wp = remember(version, s.weekStart) { periodFor("WEEK", today, true, s) }; val mp = remember(version) { periodFor("MONTH", today, true, s) }; val yp = remember(version) { periodFor("YEAR", today, true, s) }
                AkButton("Weekly review", { onNavigate("progress/review?type=WEEK&start=${wp.start}") }, variant = "secondary", small = true, icon = "calendar")
                AkButton("Monthly review", { onNavigate("progress/review?type=MONTH&start=${mp.start}") }, variant = "secondary", small = true, icon = "calendar-days")
                AkButton("Yearly summary", { onNavigate("progress/review?type=YEAR&start=${yp.start}") }, variant = "secondary", small = true, icon = "award")
            }
            Spacer(Modifier.height(8.dp))
            if (reviews.isEmpty()) Text("No reviews yet. A quiet look back can be useful. Raad never generates one for you.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            reviews.forEach { r -> AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), onClick = { onNavigate("progress/review?type=${r.periodType}&start=${r.periodStart}") }) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(34.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon("notebook-pen", null, c.accentText, 17.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("${r.periodType.lowercase().replaceFirstChar { it.uppercase() }} review · ${periodLabel(r.periodType, r.periodStart, r.periodEnd)}", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text); Text((if (r.status == "SAVED") "Saved" else "Draft") + " · updated ${D.fmtMillis(r.updatedAt, "d MMM yyyy HH:mm")}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }; AkIcon("chevron-right", null, c.muted, 17.dp) } } }
            Spacer(Modifier.height(10.dp))
        }
    }

    selectedDay?.let { day ->
        val evs = remember(day, version) { repo.eventsOn(day) }
        val cats = remember(day, version) { repo.activityCategoriesOn(day) }
        AkSheet(D.fmtLong(D.parse(day)), { selectedDay = null }) {
            Text("${evs.count { it.reversedByEventId == null && it.eventType in repo.qualifyingTypes }} qualifying actions · stored local date $day", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily), color = c.text)
            Spacer(Modifier.height(6.dp)); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { cats.forEach { (k, v) -> AkChip("$k: $v", selected = v > 0) } }
            Spacer(Modifier.height(10.dp))
            if (evs.isEmpty()) Text("No activity events recorded for this day.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            evs.forEach { e ->
                val label = e.eventType.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(10.dp)).background(c.surface).clickable(enabled = e.reversedByEventId == null) { selectedDay = null; val route = when (e.sourceType) { "JOURNAL_ENTRY" -> "journal/edit?entryId=${e.sourceId}"; "FRAGMENT" -> "journal/fragment?fragmentId=${e.sourceId}"; "TASK" -> "tasks/detail/${e.sourceId}"; "HABIT" -> "tasks/habit/${e.sourceId}"; "ROUTINE" -> "tasks/routine/${e.sourceId}"; "GOAL" -> "tasks/goal/${e.sourceId}"; "PROJECT" -> "tasks/project/${e.sourceId}"; "REVIEW" -> "progress/review?id=${e.sourceId}"; "VOLUNTARY" -> "spiritual"; else -> "home" }; if (route != "home") onNavigate(route) }.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (e.reversedByEventId != null) c.muted else c.accentGraphic)); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(label + if (e.reversedByEventId != null) " (reversed)" else "", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = if (e.reversedByEventId != null) c.text2 else c.text); Text("${e.sourceType.lowercase().replace('_', ' ')} · ${e.origin.lowercase()} · ${D.fmtMillis(e.occurredAt, "HH:mm")}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }; AkIcon("chevron-right", null, c.muted, 16.dp)
                }
            }
            Spacer(Modifier.height(8.dp)); Text("Events are append-only. Corrections create compensating events, and reversed events are shown crossed out.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        }
    }
}

@Composable private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 12.dp)) { Text(value, style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium), color = c.text, maxLines = 1); Spacer(Modifier.height(2.dp)); Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2, maxLines = 2) }
}

@Composable private fun StreakCard(icon: String, label: String, st: Streak, c: AkColors) {
    AkCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2), contentAlignment = Alignment.Center) { AkIcon(icon, null, if (st.current > 0) c.accentGraphic else c.text2, 18.dp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(label, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis); Text("Longest ${st.longest} · ${st.total} qualifying days", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
            Column(horizontalAlignment = Alignment.End) { Text("${st.current}", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium), color = c.text); Text("${st.current} ${if (st.current == 1) "day" else "days"} · ${st.weekRate}% wk", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
        }
    }
}

@Composable private fun GoalStreakCard(label: String, targetText: String, st: GoalStreak, c: AkColors) {
    AkCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2), contentAlignment = Alignment.Center) { AkIcon("target", null, if (st.current > 0) c.accentGraphic else c.text2, 18.dp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text("$targetText · ${st.summary}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                Text(st.rateLabel, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${st.current}", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium), color = c.text)
                Text(st.periodUnitPlural, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
            }
        }
    }
}

private fun periodLabel(type: String, start: String, end: String): String = when (type) { "WEEK" -> "${D.fmt(start, "d MMM")} – ${D.fmt(end, "d MMM yyyy")}"; "MONTH" -> D.fmt(start, "MMMM yyyy"); else -> start.take(4) }

// ================= Review editor =================
@Composable
fun ReviewEditorScreen(vm: AppViewModel, type: String, start: String?, reviewId: String? = null, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val s by vm.settings.collectAsState(); val version by vm.version.collectAsState(); val repo = vm.repo
    val period = remember(type, start, reviewId) {
        if (reviewId != null) { repo.reviews().firstOrNull { it.id == reviewId }?.let { ReviewPeriod(it.periodType, it.periodStart, it.periodEnd, periodLabel(it.periodType, it.periodStart, it.periodEnd)) } ?: periodFor(type, LocalDate.now(), true, s) }
        else if (!start.isNullOrBlank() && runCatching { LocalDate.parse(start) }.isSuccess) {
            val st = LocalDate.parse(start); val en = when (type) { "WEEK" -> st.plusDays(6); "MONTH" -> java.time.YearMonth.from(st).atEndOfMonth(); else -> LocalDate.of(st.year, 12, 31) }
            ReviewPeriod(type, st.toString(), en.toString(), periodLabel(type, st.toString(), en.toString()))
        } else periodFor(type, LocalDate.now(), true, s)
    }
    val review = remember(period.type, period.start, reviewId) { if (reviewId != null) repo.reviews().firstOrNull { it.id == reviewId } ?: repo.ensureReview(period) else repo.ensureReview(period) }
    val initial = remember(review.id) { repo.reviewReflection(review) }
    var worked by remember(review.id) { mutableStateOf(initial["worked"] ?: "") }
    var difficult by remember(review.id) { mutableStateOf(initial["difficult"] ?: "") }
    var change by remember(review.id) { mutableStateOf(initial["change"] ?: "") }
    var free by remember(review.id) { mutableStateOf(initial["free"] ?: "") }
    var status by remember(review.id) { mutableStateOf(review.status) }
    var savedMsg by remember { mutableStateOf(if (review.status == "DRAFT" && initial.values.any { it.isNotBlank() }) "Draft restored" else "") }
    val metrics = remember(review.id) { runCatching { JSONObject(review.metricsJson) }.getOrDefault(JSONObject()) }
    val title = when (type) { "WEEK" -> "Weekly review"; "MONTH" -> "Monthly review"; else -> "Yearly summary" }
    BackHandler { onBack() }
    // Autosave draft as the user writes.
    LaunchedEffect(worked, difficult, change, free) {
        if (worked == initial["worked"] && difficult == initial["difficult"] && change == initial["change"] && free == initial["free"]) return@LaunchedEffect
        savedMsg = "Saving…"; delay(700)
        runCatching { repo.saveReview(review, worked, difficult, change, free, if (status == "SAVED") "SAVED" else "DRAFT"); savedMsg = "Draft saved" }
    }
    AkScaffold(title, onBack, subtitle = period.label + if (status == "SAVED") " · Saved" else " · Draft", actions = { AkButton("Save review", { if (worked.length > 20_000 || difficult.length > 20_000 || change.length > 20_000 || free.length > 20_000) { vm.postToast("Each reflection field is limited to 20,000 characters.") } else { repo.saveReview(review, worked, difficult, change, free, "SAVED"); status = "SAVED"; savedMsg = "Saved"; vm.refreshAndSchedule(); vm.postToast("Review saved.") } }, small = true, icon = "check") }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            if (savedMsg.isNotBlank()) Text(savedMsg, style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.accentText)
            Spacer(Modifier.height(6.dp))
            Text("You write this review. No review or summary is generated automatically. You may skip any prompt and save an incomplete draft. The metrics snapshot below was frozen when this review started.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            AkCard(containerColor = c.surface2, borderColor = c.surface2) {
                Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Metrics snapshot", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text("${D.fmt(period.start)} – ${D.fmt(period.end)} · frozen at creation", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; AkIcon("bar-chart-3", null, c.accentText, 20.dp) }
                Spacer(Modifier.height(8.dp))
                val cells = listOf("Active days" to metrics.optInt("active_days").toString(), "Qualifying actions" to metrics.optInt("qualifying_actions").toString(), "Journal entries" to metrics.optInt("journal_entries").toString(), "Journal words" to metrics.optInt("journal_words").toString(), "Tasks completed" to metrics.optInt("tasks_completed").toString(), "Habits completed" to metrics.optInt("habits_completed").toString(), "Routines completed" to metrics.optInt("routines_completed").toString(), "Voluntary prayers" to metrics.optInt("voluntary_prayers").toString(), "Prayers on time" to metrics.optInt("prayers_on_time").toString(), "Prayers late" to metrics.optInt("prayers_late").toString(), "Prayers missed" to metrics.optInt("prayers_missed").toString(), "Qada made up" to metrics.optInt("qada_made_up").toString())
                cells.chunked(3).forEach { row -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { (label, value) -> Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(c.surface).padding(horizontal = 8.dp, vertical = 7.dp)) { Text(value, style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text); Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2, maxLines = 2) } } } }
            }
            Spacer(Modifier.height(12.dp))
            Text("What worked", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); AkTextField(worked, { worked = it.take(20_000) }, placeholder = "What felt right, useful or steady? (optional)", singleLine = false, minLines = 3, maxLines = 10)
            Spacer(Modifier.height(10.dp)); Text("What was difficult", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); AkTextField(difficult, { difficult = it.take(20_000) }, placeholder = "What felt heavy or unclear? (optional)", singleLine = false, minLines = 3, maxLines = 10)
            Spacer(Modifier.height(10.dp)); Text("What I want to change", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); AkTextField(change, { change = it.take(20_000) }, placeholder = "One adjustment worth trying? (optional)", singleLine = false, minLines = 3, maxLines = 10)
            Spacer(Modifier.height(10.dp)); Text("Free writing${if (type == "YEAR") " · optional yearly reflection" else ""}", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); AkTextField(free, { free = it.take(20_000) }, placeholder = "Anything else you want to remember about this period…", singleLine = false, minLines = 5, maxLines = 16)
            Spacer(Modifier.height(12.dp))
            AkButton("Save review", { if (worked.length > 20_000 || difficult.length > 20_000 || change.length > 20_000 || free.length > 20_000) { vm.postToast("Each reflection field is limited to 20,000 characters.") } else { repo.saveReview(review, worked, difficult, change, free, "SAVED"); status = "SAVED"; savedMsg = "Saved"; vm.refreshAndSchedule(); vm.postToast("Review saved.") } }, icon = "check", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp)); Text("Saved reviews are editable. Saving a draft does not write a REVIEW_SAVED activity event; saving marks the review as written and contributes to your activity record.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); AkButton("Back", onBack, variant = "secondary", icon = "arrow-left", modifier = Modifier.fillMaxWidth())
        }
    }
}
