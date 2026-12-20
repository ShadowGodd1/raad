package com.adnan.akos.core

import android.database.Cursor
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

// ================= Tasks =================
internal fun Cursor.toTaskBase(): Task = Task(
    id = str("id"), parentTaskId = strN("parent_task_id"), projectId = strN("project_id"), title = str("title"), description = str("description"),
    status = str("status"), priority = str("priority"), startDate = strN("start_local_date"), dueDate = strN("due_local_date"), dueTime = strN("due_time"),
    dueAtUtc = lngN("due_at_utc"), recurrenceType = strN("recurrence_type"), recurrenceConfig = str("recurrence_config"),
    sourceRuleId = strN("source_rule_id"), occurrenceDate = strN("occurrence_local_date"), isPinned = boo("is_pinned"), pinnedOrder = lngN("pinned_sort_order")?.toInt(),
    sortOrder = intg("sort_order"), depth = intg("depth"), completedAt = lngN("completed_at_utc"), completedFrom = strN("completed_from"),
    cancelledAt = lngN("cancelled_at_utc"), reminderAtUtc = lngN("reminder_at_utc"), createdAt = lng("created_at_utc"), updatedAt = lng("updated_at_utc"),
    recordState = str("record_state"), archivedAt = lngN("archived_at_utc"), trashedAt = lngN("trashed_at_utc"),
)

fun Repository.getTask(id: String): Task? {
    val t = db.queryOne("SELECT * FROM tasks WHERE id = ?", id) { it.toTaskBase() } ?: return null
    val cats = db.query("SELECT category_id FROM task_category_links WHERE task_id = ?", id) { it.str("category_id") }
    return t.copy(categoryIds = cats, tags = tagsForRecord("TASK", id))
}

fun Repository.allTasksRaw(includeArchived: Boolean = false): List<Task> {
    val state = if (includeArchived) "('ACTIVE','ARCHIVED')" else "('ACTIVE')"
    val tasks = db.query("SELECT * FROM tasks WHERE record_state IN $state ORDER BY is_pinned DESC, COALESCE(pinned_sort_order, 999), sort_order, CASE priority WHEN 'URGENT' THEN 0 WHEN 'HIGH' THEN 1 WHEN 'NORMAL' THEN 2 ELSE 3 END, COALESCE(due_local_date, '9999-12-31'), created_at_utc DESC") { it.toTaskBase() }
    val catMap = HashMap<String, MutableList<String>>()
    db.query("SELECT task_id, category_id FROM task_category_links") { it.str("task_id") to it.str("category_id") }.forEach { (tid, cid) -> catMap.getOrPut(tid) { ArrayList() }.add(cid) }
    val tagMap = HashMap<String, MutableList<String>>()
    db.query("SELECT rt.record_id AS rid, t.name AS name FROM record_tags rt JOIN tags t ON t.id = rt.tag_id WHERE rt.record_type='TASK'") { it.str("rid") to it.str("name") }.forEach { (tid, name) -> tagMap.getOrPut(tid) { ArrayList() }.add(name) }
    return tasks.map { it.copy(categoryIds = catMap[it.id].orEmpty(), tags = tagMap[it.id].orEmpty()) }
}

fun Repository.taskView(view: String, projectId: String? = null): List<Task> {
    val today = D.today(loadSettings().rolloverMinutes)
    val all = allTasksRaw().filter { it.status != "CANCELLED" || view == "CANCELLED" }
    val list = when (view) {
        "INBOX" -> all.filter { it.status == "INBOX" }
        "TODAY" -> all.filter { it.dueDate == today && it.status in setOf("TODO", "IN_PROGRESS") }
        "UPCOMING" -> all.filter { it.dueDate != null && it.dueDate > today && it.status in setOf("TODO", "IN_PROGRESS") }
        "OVERDUE" -> all.filter { it.dueDate != null && it.dueDate < today && it.status in setOf("TODO", "IN_PROGRESS") }
        "COMPLETED" -> all.filter { it.status == "COMPLETED" }
        "CANCELLED" -> all.filter { it.status == "CANCELLED" }
        "PROJECT" -> all.filter { it.projectId == projectId && it.status != "COMPLETED" }
        "ALL" -> all.filter { it.parentTaskId == null }
        else -> all.filter { it.status in setOf("INBOX", "TODO", "IN_PROGRESS") && it.parentTaskId == null }
    }
    return list
}

fun Repository.subtasks(parentId: String): List<Task> = allTasksRaw().filter { it.parentTaskId == parentId }

/**
 * One-tap suggestion after completing a subtask: returns the parent when it is still open and has no open
 * children left. The parent is never completed automatically.
 */
fun Repository.parentCompletionSuggestion(task: Task): Task? {
    val pid = task.parentTaskId ?: return null
    val parent = getTask(pid) ?: return null
    if (parent.status !in setOf("INBOX", "TODO", "IN_PROGRESS")) return null
    val kids = subtasks(pid)
    if (kids.isEmpty()) return null
    return if (kids.none { it.status !in setOf("COMPLETED", "CANCELLED") }) parent else null
}

/** Captures a task into the Inbox without triage (no due date, no project). */
fun Repository.quickAddTask(title: String): Task? {
    val t = title.trim().take(200); if (t.isEmpty()) return null
    val now = D.now(); val id = D.uuid()
    db.insert("tasks", mapOf("id" to id, "parent_task_id" to null, "project_id" to null, "title" to t, "description" to "", "status" to "INBOX", "priority" to "NORMAL", "start_local_date" to null, "due_local_date" to null, "due_time" to null, "due_at_utc" to null, "recurrence_type" to null, "recurrence_config" to "{}", "source_rule_id" to null, "occurrence_local_date" to null, "occurrence_slot" to null, "is_pinned" to 0, "pinned_sort_order" to null, "sort_order" to 0, "depth" to 0, "completed_at_utc" to null, "completed_from" to null, "cancelled_at_utc" to null, "reminder_at_utc" to null, "created_at_utc" to now, "updated_at_utc" to now, "record_state" to "ACTIVE", "archived_at_utc" to null, "trashed_at_utc" to null))
    indexSearchRecord("TASK", id)
    return getTask(id)
}

fun Repository.saveTask(task: Task, isNew: Boolean, tagNames: List<String>, categoryIds: List<String>): Task? {
    val now = D.now(); val s = loadSettings()
    var depth = 0
    if (task.parentTaskId != null) {
        val parent = getTask(task.parentTaskId) ?: return null
        depth = parent.depth + 1
        if (depth > 2) return null
        if ((db.scalarLong("SELECT COUNT(*) FROM tasks WHERE parent_task_id = ?", parent.id) ?: 0) >= 100) return null
    }
    var status = task.status
    if (status == "INBOX" && (task.dueDate != null || task.projectId != null || task.startDate != null)) status = "TODO"
    val dueAt = if (task.dueDate != null && task.dueTime != null) D.millisAt(task.dueDate, task.dueTime) else null
    val t = task.copy(title = task.title.trim().take(200), description = task.description.take(20_000), status = status, depth = depth, dueAtUtc = dueAt, updatedAt = now)
    val base = mapOf(
        "id" to t.id, "parent_task_id" to t.parentTaskId, "project_id" to t.projectId, "title" to t.title, "description" to t.description, "status" to t.status,
        "priority" to t.priority, "start_local_date" to t.startDate, "due_local_date" to t.dueDate, "due_time" to t.dueTime, "due_at_utc" to t.dueAtUtc,
        "recurrence_type" to t.recurrenceType, "recurrence_config" to t.recurrenceConfig, "source_rule_id" to t.sourceRuleId, "occurrence_local_date" to t.occurrenceDate,
        "occurrence_slot" to 0, "is_pinned" to if (t.isPinned) 1 else 0, "pinned_sort_order" to t.pinnedOrder, "sort_order" to t.sortOrder, "depth" to t.depth,
        "completed_at_utc" to t.completedAt, "completed_from" to t.completedFrom, "cancelled_at_utc" to t.cancelledAt, "reminder_at_utc" to t.reminderAtUtc,
        "created_at_utc" to t.createdAt, "updated_at_utc" to now, "record_state" to "ACTIVE", "archived_at_utc" to null, "trashed_at_utc" to null,
    )
    db.transaction {
        if (isNew) db.insert("tasks", base) else db.update("tasks", "id = ?", arrayOf(t.id), base)
        db.delete("task_category_links", "task_id = ?", t.id)
        categoryIds.distinct().forEach { cid -> db.insertOrReplace("task_category_links", mapOf("task_id" to t.id, "category_id" to cid)) }
        setRecordTags("TASK", t.id, tagNames)
        indexSearchRecord("TASK", t.id)
    }
    return getTask(t.id)
}

fun Repository.toggleTaskPin(id: String) {
    val t = getTask(id) ?: return
    val count = (db.scalarLong("SELECT COALESCE(MAX(pinned_sort_order), -1) FROM tasks WHERE is_pinned = 1") ?: -1L).toInt() + 1
    db.update("tasks", "id = ?", arrayOf(id), mapOf("is_pinned" to if (t.isPinned) 0 else 1, "pinned_sort_order" to if (t.isPinned) null else count, "updated_at_utc" to D.now()))
}

fun Repository.openDescendants(taskId: String): List<Task> {
    val out = ArrayList<Task>()
    fun walk(id: String) { subtasks(id).forEach { c -> out.add(c); walk(c.id) } }
    walk(taskId)
    return out
}

/** Completes a task atomically: status, activity event, and (for recurring tasks) the next instance with logged lapses. */
/** JSON with object keys in sorted order, so two equivalent rule configs compare equal. */
fun canonicalJson(o: JSONObject): String = o.keys().asSequence().toList().sorted().joinToString(",") { k ->
    val v = o.opt(k)
    k + "=" + when (v) {
        is JSONObject -> "{" + canonicalJson(v) + "}"
        is JSONArray -> (0 until v.length()).joinToString(",", "[", "]") { i -> val e = v.opt(i); if (e is JSONObject) "{" + canonicalJson(e) + "}" else e.toString() }
        else -> v.toString()
    }
}

/** Recurrence rule config without any embedded series template. */
fun stripSeries(cfgJson: String): JSONObject {
    val o = try { JSONObject(cfgJson) } catch (_: Exception) { JSONObject() }
    o.remove("series")
    return o
}

/**
 * The series definition a recurring task carries forward: title, description, priority, project, due time,
 * rule and relative-reminder offsets. Uses the embedded `series` object when present, otherwise derives one
 * from the task itself (tasks created before series templates existed).
 */
fun Repository.seriesTemplateFor(t: Task): JSONObject {
    val cfg = try { JSONObject(t.recurrenceConfig) } catch (_: Exception) { JSONObject() }
    cfg.optJSONObject("series")?.let { return JSONObject(it.toString()) }
    val offs = taskReminders(t.id).filter { it.kind == "OFFSET" }.map { it.offsetSeconds }
    return JSONObject().apply {
        put("title", t.title); put("description", t.description); put("priority", t.priority)
        put("projectId", t.projectId ?: ""); put("dueTime", t.dueTime ?: "")
        put("recurrenceType", t.recurrenceType ?: "NONE"); put("config", stripSeries(t.recurrenceConfig))
        put("offsetReminders", JSONArray(offs))
    }
}

fun Repository.completeTask(taskId: String, from: String = "APP", completeChildren: Boolean = false): Boolean {
    val t = getTask(taskId) ?: return false
    if (t.status == "COMPLETED" || t.status == "CANCELLED") return false
    val now = D.now(); val s = loadSettings(); val today = D.today(s.rolloverMinutes)
    val openKids = openDescendants(taskId).filter { it.status !in setOf("COMPLETED", "CANCELLED") }
    if (completeChildren) openKids.forEach { c -> if (c.depth > t.depth) completeTask(c.id, from, false) }
    var result = false
    db.transaction {
        db.update("tasks", "id = ?", arrayOf(taskId), mapOf("status" to "COMPLETED", "completed_at_utc" to now, "completed_from" to from, "updated_at_utc" to now))
        val inserted = logEvent("TASK_COMPLETED", "TASK", taskId, idempotencyKey = "task_completed:$taskId:$now", origin = from, newJson = JSONObject().put("status", "COMPLETED").toString())
        result = inserted
        if (t.recurrenceType != null && t.recurrenceType != "ONCE") {
            // Next occurrences come from the series template when one exists, so "this occurrence only" edits
            // never leak into future instances while "this and all future" edits update the template.
            val series = seriesTemplateFor(t)
            val ruleType = series.optString("recurrenceType").ifBlank { t.recurrenceType ?: "NONE" }
            val cfg = series.optJSONObject("config")?.let { stripSeries(it.toString()) } ?: stripSeries(t.recurrenceConfig)
            val ruleId = t.sourceRuleId ?: t.id
            val scheduled = t.occurrenceDate ?: t.dueDate ?: today
            db.insertOrReplace("recurrence_occurrence_log", mapOf("id" to D.uuid(), "rule_id" to ruleId, "occurrence_local_date" to scheduled, "occurrence_slot" to 0, "outcome" to "COMPLETED", "task_id" to t.id, "logged_at_utc" to now))
            val anchorDate = if (cfg.optString("anchor", "DUE_DATE") == "COMPLETION") today else scheduled
            var next = nextOccurrenceDate(D.parse(anchorDate), ruleType, cfg)
            // Log skipped middle occurrences as LAPSED; keep at most one overdue instance.
            while (next != null && next.toString() < today) {
                val follower = nextOccurrenceDate(next, ruleType, cfg)
                if (follower != null && follower.toString() < today) {
                    db.insertOrReplace("recurrence_occurrence_log", mapOf("id" to D.uuid(), "rule_id" to ruleId, "occurrence_local_date" to next.toString(), "occurrence_slot" to 0, "outcome" to "LAPSED", "task_id" to null, "logged_at_utc" to now))
                    next = follower
                } else break
            }
            val end = cfg.optString("end", "")
            if (next != null && (end.isBlank() || next.toString() <= end)) {
                val exists = db.scalarLong("SELECT COUNT(*) FROM tasks WHERE source_rule_id = ? AND occurrence_local_date = ? AND occurrence_slot = 0", ruleId, next.toString()) ?: 0
                if (exists == 0L) {
                    val nextDueTime = series.optString("dueTime").ifBlank { t.dueTime ?: "" }.ifBlank { null }
                    val newDueAt = if (nextDueTime != null) D.millisAt(next.toString(), nextDueTime) else null
                    val newId = D.uuid()
                    val newCfg = JSONObject(cfg.toString()).put("series", series).toString()
                    db.insert("tasks", mapOf("id" to newId, "parent_task_id" to t.parentTaskId, "project_id" to series.optString("projectId").ifBlank { t.projectId ?: "" }.ifBlank { null }, "title" to series.optString("title").ifBlank { t.title }, "description" to series.optString("description", t.description), "status" to "TODO", "priority" to series.optString("priority").ifBlank { t.priority }, "start_local_date" to null, "due_local_date" to next.toString(), "due_time" to nextDueTime, "due_at_utc" to newDueAt, "recurrence_type" to ruleType, "recurrence_config" to newCfg, "source_rule_id" to ruleId, "occurrence_local_date" to next.toString(), "occurrence_slot" to 0, "is_pinned" to 0, "pinned_sort_order" to null, "sort_order" to t.sortOrder, "depth" to t.depth, "completed_at_utc" to null, "completed_from" to null, "cancelled_at_utc" to null, "reminder_at_utc" to null, "created_at_utc" to now, "updated_at_utc" to now, "record_state" to "ACTIVE", "archived_at_utc" to null, "trashed_at_utc" to null))
                    indexSearchRecord("TASK", newId)
                    // Carry relative reminders from the series to the new occurrence; fixed-date reminders are not copied.
                    val offs = series.optJSONArray("offsetReminders")
                    if (offs != null) for (i in 0 until offs.length()) addOffsetTaskReminderRow(newId, offs.optInt(i))
                }
            }
        }
    }
    return result
}

/** Next scheduled date strictly after [after] for the recurrence grammar. */
fun nextOccurrenceDate(after: LocalDate, type: String, cfg: JSONObject): LocalDate? {
    return when (type) {
        "ONCE" -> null
        "DAILY" -> after.plusDays((cfg.optInt("interval", 1)).coerceAtLeast(1).toLong())
        "INTERVAL_DAYS" -> after.plusDays((cfg.optInt("interval", 2)).coerceAtLeast(1).toLong())
        "WEEKLY" -> {
            val wd = cfg.optJSONArray("weekdays")?.let { a -> (0 until a.length()).map { a.optInt(it) } }?.filter { it in 1..7 }?.toSet().orEmpty().ifEmpty { setOf(after.dayOfWeek.value) }
            var d = after.plusDays(1)
            for (i in 0 until 8) { if (d.dayOfWeek.value in wd) return d; d = d.plusDays(1) }
            null
        }
        "MONTHLY_DATE" -> {
            val day = cfg.optInt("day", after.dayOfMonth).coerceIn(1, 31)
            val overflow = cfg.optString("overflow", "LAST_DAY")
            val ym = YearMonth.from(after).plusMonths((cfg.optInt("interval", 1)).coerceAtLeast(1).toLong())
            if (day <= ym.lengthOfMonth()) ym.atDay(day) else if (overflow == "SKIP") YearMonth.from(ym.atDay(1)).plusMonths(1).atDay(day.coerceAtMost(ym.plusMonths(1).lengthOfMonth())) else ym.atEndOfMonth()
        }
        "YEARLY_DATE" -> {
            val month = cfg.optInt("month", after.monthValue).coerceIn(1, 12); val day = cfg.optInt("day", after.dayOfMonth).coerceIn(1, 31)
            val year = after.year + (cfg.optInt("interval", 1)).coerceAtLeast(1)
            val ym = YearMonth.of(year, month)
            if (day <= ym.lengthOfMonth()) ym.atDay(day) else when (cfg.optString("leapPolicy", "FEB_28")) { "MAR_1" -> LocalDate.of(year, 3, 1); "SKIP" -> { val ym2 = YearMonth.of(year + 1, month); ym2.atDay(day.coerceAtMost(ym2.lengthOfMonth())) }; else -> ym.atEndOfMonth() }
        }
        else -> null
    }
}

fun Repository.recurrenceSummary(t: Task): String {
    val cfg = try { JSONObject(t.recurrenceConfig) } catch (_: Exception) { JSONObject() }
    return when (t.recurrenceType) {
        "DAILY" -> "Every day" + (if (cfg.optInt("interval", 1) > 1) " (every ${cfg.optInt("interval", 1)} days)" else "")
        "WEEKLY" -> "Weekly on " + (cfg.optJSONArray("weekdays")?.let { a -> (0 until a.length()).map { D.parse("2024-01-01").with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.of(a.optInt(it)))) .dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) }.joinToString(", ") } ?: "same weekday")
        "MONTHLY_DATE" -> "Monthly on day ${cfg.optInt("day", 1)}"
        "YEARLY_DATE" -> "Yearly on ${cfg.optInt("day", 1)}/${cfg.optInt("month", 1)}"
        "INTERVAL_DAYS" -> "Every ${cfg.optInt("interval", 2)} days"
        else -> "Does not repeat"
    }
}

private fun Repository.reverseEvents(sourceId: String, vararg types: String, byEventId: String) {
    types.forEach { t -> db.exec("UPDATE activity_events SET reversed_by_event_id = ? WHERE source_id = ? AND event_type = ? AND reversed_by_event_id IS NULL", byEventId, sourceId, t) }
}

fun Repository.reopenTask(taskId: String): Boolean {
    val t = getTask(taskId) ?: return false
    if (t.status != "COMPLETED") return false
    val now = D.now(); val compId = D.uuid(); val s = loadSettings()
    db.transaction {
        db.update("tasks", "id = ?", arrayOf(taskId), mapOf("status" to (if (t.parentTaskId == null) "TODO" else "TODO"), "completed_at_utc" to null, "completed_from" to null, "updated_at_utc" to now))
        db.insert("activity_events", mapOf("id" to compId, "event_type" to "TASK_REOPENED", "source_type" to "TASK", "source_id" to taskId, "occurred_at_utc" to now, "local_date" to D.today(s.rolloverMinutes), "timezone_id" to ZoneId.systemDefault().id, "rollover_minutes" to s.rolloverMinutes, "origin" to "APP", "origin_id" to null, "idempotency_key" to "task_reopened:$taskId:$compId", "previous_state_json" to JSONObject().put("status", "COMPLETED").toString(), "new_state_json" to JSONObject().put("status", "TODO").toString(), "reversed_by_event_id" to null))
        reverseEvents(taskId, "TASK_COMPLETED", byEventId = compId)
    }
    return true
}

fun Repository.cancelTask(taskId: String, cancelChildren: Boolean = false, from: String = "APP"): Boolean {
    val t = getTask(taskId) ?: return false
    if (t.status == "CANCELLED") return false
    val now = D.now(); val kids = openDescendants(taskId).filter { it.status !in setOf("COMPLETED", "CANCELLED") }
    db.transaction {
        if (cancelChildren) kids.forEach { k -> db.update("tasks", "id = ?", arrayOf(k.id), mapOf("status" to "CANCELLED", "cancelled_at_utc" to now, "updated_at_utc" to now)); logEvent("TASK_CANCELLED", "TASK", k.id, origin = from) }
        db.update("tasks", "id = ?", arrayOf(taskId), mapOf("status" to "CANCELLED", "cancelled_at_utc" to now, "updated_at_utc" to now))
        logEvent("TASK_CANCELLED", "TASK", taskId, origin = from, newJson = JSONObject().put("status", "CANCELLED").toString())
        // If a completed task is cancelled, its completion no longer qualifies.
        val ev = db.scalarString("SELECT id FROM activity_events WHERE source_id = ? AND event_type = 'TASK_COMPLETED' AND reversed_by_event_id IS NULL LIMIT 1", taskId)
        if (ev != null) { val rev = D.uuid(); db.insert("activity_events", mapOf("id" to rev, "event_type" to "TASK_COMPLETION_REVERSED", "source_type" to "TASK", "source_id" to taskId, "occurred_at_utc" to now, "local_date" to D.today(loadSettings().rolloverMinutes), "timezone_id" to ZoneId.systemDefault().id, "rollover_minutes" to loadSettings().rolloverMinutes, "origin" to from, "origin_id" to null, "idempotency_key" to "task_reversed:$taskId:$rev", "previous_state_json" to null, "new_state_json" to null, "reversed_by_event_id" to null)); reverseEvents(taskId, "TASK_COMPLETED", byEventId = rev) }
    }
    return true
}

fun Repository.restoreCancelledTask(taskId: String): Boolean {
    val t = getTask(taskId) ?: return false
    if (t.status != "CANCELLED") return false
    db.transaction {
        db.update("tasks", "id = ?", arrayOf(taskId), mapOf("status" to "TODO", "cancelled_at_utc" to null, "updated_at_utc" to D.now()))
        logEvent("TASK_RESTORED", "TASK", taskId, newJson = JSONObject().put("status", "TODO").toString())
    }
    return true
}

fun Repository.duplicateTask(taskId: String): Task? {
    val t = getTask(taskId) ?: return null
    val copy = t.copy(id = D.uuid(), title = (t.title + " (copy)").take(200), status = if (t.status == "INBOX") "INBOX" else "TODO", completedAt = null, completedFrom = null, cancelledAt = null, sourceRuleId = null, occurrenceDate = null, isPinned = false, pinnedOrder = null, createdAt = D.now(), updatedAt = D.now(), recordState = "ACTIVE", archivedAt = null, trashedAt = null)
    return saveTask(copy, true, t.tags, t.categoryIds)
}

fun Repository.trashTask(taskId: String) {
    val t = getTask(taskId) ?: return
    val kids = openDescendants(taskId)
    moveToTrash("TASK", taskId, t.title)
    kids.forEach { k -> moveToTrash("TASK", k.id, k.title) }
}
fun Repository.archiveTask(taskId: String) { val t = getTask(taskId) ?: return; archiveRecord("TASK", taskId, t.title) }

fun Repository.bulkTasks(ids: List<String>, action: String, projectId: String? = null, date: String? = null, categoryId: String? = null): Int {
    var n = 0
    if (ids.isEmpty()) return 0
    when (action) {
        "COMPLETE" -> ids.forEach { if (completeTask(it, from = "BULK")) n++ }
        "CANCEL" -> ids.forEach { if (cancelTask(it, false, "BULK")) n++ }
        "RESCHEDULE" -> ids.forEach { id -> val t = getTask(id) ?: return@forEach; db.update("tasks", "id = ?", arrayOf(id), mapOf("due_local_date" to date, "status" to "TODO", "due_at_utc" to (if (t.dueTime != null && date != null) D.millisAt(date, t.dueTime) else null), "updated_at_utc" to D.now())); n++ }
        "MOVE" -> ids.forEach { id -> db.update("tasks", "id = ?", arrayOf(id), mapOf("project_id" to projectId, "updated_at_utc" to D.now())); indexSearchRecord("TASK", id); n++ }
        "PIN" -> ids.forEach { id -> db.update("tasks", "id = ?", arrayOf(id), mapOf("is_pinned" to 1, "updated_at_utc" to D.now())); n++ }
        "ARCHIVE" -> ids.forEach { id -> archiveTask(id); n++ }
        "DELETE" -> ids.forEach { id -> trashTask(id); n++ }
        "CATEGORY" -> { if (categoryId != null) ids.forEach { id -> db.insertOrReplace("task_category_links", mapOf("task_id" to id, "category_id" to categoryId)); indexSearchRecord("TASK", id); n++ } }
    }
    return n
}

fun Repository.reorderPinned(tasks: List<Task>, id: String, direction: String) {
    val list = tasks.filter { it.isPinned }.sortedBy { it.pinnedOrder ?: 999 }.toMutableList()
    val i = list.indexOfFirst { it.id == id }; if (i < 0) return
    val j = when (direction) { "UP" -> i - 1; "DOWN" -> i + 1; "TOP" -> 0; "BOTTOM" -> list.size - 1; else -> i }
    if (j !in list.indices || j == i) return
    val item = list.removeAt(i); list.add(j, item)
    db.transaction { list.forEachIndexed { idx, t -> db.update("tasks", "id = ?", arrayOf(t.id), mapOf("pinned_sort_order" to idx, "updated_at_utc" to D.now())) } }
}

// ================= Categories & saved filters =================
fun Repository.taskCategories(): List<TaskCategory> = db.query("SELECT * FROM task_categories WHERE record_state='ACTIVE' ORDER BY sort_order, name") { TaskCategory(it.str("id"), it.str("name"), it.str("colour_key"), it.str("icon_key"), it.intg("sort_order")) }
fun Repository.saveTaskCategory(c: TaskCategory, isNew: Boolean) {
    val now = D.now()
    if (isNew) db.insert("task_categories", mapOf("id" to c.id, "name" to c.name.take(60), "colour_key" to c.colourKey, "icon_key" to c.iconKey, "sort_order" to c.sortOrder, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
    else { db.update("task_categories", "id = ?", arrayOf(c.id), mapOf("name" to c.name.take(60), "colour_key" to c.colourKey, "icon_key" to c.iconKey, "sort_order" to c.sortOrder, "updated_at_utc" to now)); reindexTasksForCategory(c.id) }
}
fun Repository.deleteTaskCategory(id: String) {
    val taskIds = db.query("SELECT task_id FROM task_category_links WHERE category_id = ?", id) { it.str("task_id") }
    db.transaction { db.delete("task_category_links", "category_id = ?", id); db.update("task_categories", "id = ?", arrayOf(id), mapOf("record_state" to "ARCHIVED", "updated_at_utc" to D.now())) }
    taskIds.forEach { indexSearchRecord("TASK", it) }
}

fun Repository.savedFilters(): List<SavedFilter> = db.query("SELECT * FROM saved_filters WHERE record_state='ACTIVE' ORDER BY is_pinned DESC, name") { SavedFilter(it.str("id"), it.str("name"), it.str("filter_type"), it.str("filter_config_json"), it.str("sort_config_json"), it.boo("is_pinned")) }
fun Repository.saveSavedFilter(f: SavedFilter, isNew: Boolean) {
    val now = D.now()
    if (isNew) { if ((db.scalarLong("SELECT COUNT(*) FROM saved_filters WHERE record_state='ACTIVE'") ?: 0) >= 50) return; db.insert("saved_filters", mapOf("id" to f.id, "name" to f.name.take(60), "filter_type" to f.filterType, "filter_config_json" to f.filterConfig, "sort_config_json" to f.sortConfig, "group_config_json" to "none", "is_pinned" to if (f.isPinned) 1 else 0, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now)) }
    else db.update("saved_filters", "id = ?", arrayOf(f.id), mapOf("name" to f.name.take(60), "filter_config_json" to f.filterConfig, "sort_config_json" to f.sortConfig, "is_pinned" to if (f.isPinned) 1 else 0, "updated_at_utc" to now))
}
fun Repository.deleteSavedFilter(id: String) { db.update("saved_filters", "id = ?", arrayOf(id), mapOf("record_state" to "ARCHIVED", "updated_at_utc" to D.now())) }

// ================= Projects =================
private fun Cursor.toProject(): Project = Project(str("id"), str("name"), str("description"), str("icon_key"), str("status"), str("colour_key"), strN("start_local_date"), strN("target_local_date"), lngN("completed_at_utc"), lng("created_at_utc"), lng("updated_at_utc"), str("record_state"), lngN("archived_at_utc"), lngN("trashed_at_utc"))
fun Repository.listProjects(state: String = "ACTIVE", includeArchived: Boolean = false): List<Project> = db.query("SELECT * FROM projects WHERE record_state ${if (includeArchived) "IN ('ACTIVE','ARCHIVED')" else "= ?"} ORDER BY CASE status WHEN 'ACTIVE' THEN 0 WHEN 'PAUSED' THEN 1 ELSE 2 END, name", *if (includeArchived) emptyArray() else arrayOf(state)) { it.toProject() }
fun Repository.getProject(id: String): Project? = db.queryOne("SELECT * FROM projects WHERE id = ?", id) { it.toProject() }
fun Repository.projectTasks(projectId: String): List<Task> = allTasksRaw().filter { it.projectId == projectId }
fun Repository.projectProgress(p: Project): Pair<Int, Int> { val all = projectTasks(p.id).filter { it.status != "CANCELLED" && it.parentTaskId == null }; val done = all.count { it.status == "COMPLETED" }; return done to all.size }
fun Repository.saveProject(p: Project, isNew: Boolean): Project {
    val now = D.now(); val existing = if (isNew) null else getProject(p.id)
    val project = p.copy(name = p.name.trim().take(80), description = p.description.take(5000), updatedAt = now, status = p.status)
    val base = mapOf("id" to project.id, "name" to project.name, "description" to project.description, "icon_key" to project.iconKey, "status" to project.status, "colour_key" to project.colourKey, "start_local_date" to project.startDate, "target_local_date" to project.targetDate, "completed_at_utc" to (if (project.status == "COMPLETED") (existing?.completedAt ?: now) else null), "created_at_utc" to project.createdAt, "updated_at_utc" to now, "record_state" to "ACTIVE", "archived_at_utc" to null, "trashed_at_utc" to null)
    db.transaction {
        if (isNew) db.insert("projects", base) else db.update("projects", "id = ?", arrayOf(project.id), base)
        indexSearchRecord("PROJECT", project.id)
        if (existing?.status != project.status) {
            db.insert("lifecycle_events", mapOf("id" to D.uuid(), "owner_type" to "PROJECT", "owner_id" to project.id, "from_state" to existing?.status, "to_state" to project.status, "occurred_at_utc" to now, "note" to null))
            if (project.status == "COMPLETED") logEvent("PROJECT_COMPLETED", "PROJECT", project.id, idempotencyKey = "project_completed:${project.id}:$now", newJson = JSONObject().put("status", "COMPLETED").toString())
        }
    }
    return project
}
fun Repository.deleteProject(id: String, trashTasks: Boolean = false) {
    val p = getProject(id) ?: return
    val linkedTaskIds = db.query("SELECT id FROM tasks WHERE project_id = ?", id) { it.str("id") }
    projectTasks(id).forEach { t -> if (trashTasks) trashTask(t.id) else db.update("tasks", "id = ?", arrayOf(t.id), mapOf("project_id" to null, "updated_at_utc" to D.now())) }
    if (!trashTasks) linkedTaskIds.forEach { indexSearchRecord("TASK", it) }
    moveToTrash("PROJECT", id, p.name)
}
fun Repository.archiveProject(id: String) { val p = getProject(id) ?: return; archiveRecord("PROJECT", id, p.name) }

// ================= Shared calendar =================
fun Repository.calendarItems(from: String, to: String): List<CalendarItem> {
    val zone = ZoneId.systemDefault(); val start = D.parse(from); val end = D.parse(to)
    val items = ArrayList<CalendarItem>()
    allTasksRaw().forEach { t ->
        if (t.parentTaskId != null) return@forEach
        if (t.dueDate != null && t.dueDate in from..to) items.add(CalendarItem(t.dueDate, "TASK", t.title, "Task · " + if (t.status == "COMPLETED") "Completed" else if (t.status == "CANCELLED") "Cancelled" else t.priority.lowercase().replaceFirstChar { it.uppercase() }, t.id, t.status == "COMPLETED"))
        else if (t.recurrenceType != null && t.recurrenceType != "ONCE" && t.status != "CANCELLED") {
            val cfg = try { JSONObject(t.recurrenceConfig) } catch (_: Exception) { JSONObject() }
            var d = t.occurrenceDate?.let { D.parse(it) } ?: t.dueDate?.let { D.parse(it) } ?: return@forEach
            var guard = 0
            while (guard < 60) { d = nextOccurrenceDate(d, t.recurrenceType, cfg) ?: break; if (d.isAfter(end)) break; if (!d.isBefore(start)) items.add(CalendarItem(d.toString(), "TASK", t.title, "Recurring task", t.id)); guard++ }
        }
    }
    // Habits projected from definitions (expected days, never stored as misses)
    val habits = allHabitsRaw().filter { it.lifecycleState == "ACTIVE" }
    var d = start
    while (!d.isAfter(end)) {
        val iso = d.toString()
        habits.forEach { h ->
            if (expectedOn(h, iso)) {
                val occ = occurrenceFor(h.id, iso, 0)
                items.add(CalendarItem(iso, "HABIT", h.name, "Habit · " + (if (occ?.outcome == "COMPLETED") "Completed" else "Scheduled"), h.id, occ?.outcome == "COMPLETED"))
            }
        }
        activeRoutines().filter { it.lifecycleState == "ACTIVE" }.forEach { r ->
            val done = db.scalarLong("SELECT COUNT(*) FROM routine_completions WHERE routine_id = ? AND scheduled_local_date = ?", r.id, iso) ?: 0
            items.add(CalendarItem(iso, "ROUTINE", r.name, "Routine", r.id, done > 0))
        }
        d = d.plusDays(1)
    }
    db.query("SELECT id, prayer_day_local_date, prayer_type, status FROM prayer_records WHERE prayer_day_local_date BETWEEN ? AND ?", from, to, map = { c ->
        val done = c.str("status") in setOf("ON_TIME", "LATE")
        items.add(CalendarItem(c.str("prayer_day_local_date"), "PRAYER", AdhanPrayerEngine.label(c.str("prayer_type")), "Prayer · " + AdhanPrayerEngine.statusLabel(c.str("status")), c.str("id"), done))
    })
    // Hidden-collection members never appear as calendar markers (spec ?6.7).
    val hiddenCols = allCollectionsForManagement().filter { it.isHidden }.map { it.id }.toSet()
    val hiddenClause = if (hiddenCols.isEmpty()) "" else " AND (collection_id IS NULL OR collection_id NOT IN (${hiddenCols.joinToString(",") { "'" + it.replace("'", "''") + "'" }}))"
    db.query("SELECT id, title, local_date, is_private FROM journal_entries WHERE record_state='ACTIVE' AND local_date BETWEEN ? AND ?$hiddenClause", from, to, map = { c -> items.add(CalendarItem(c.str("local_date"), "JOURNAL", if (c.boo("is_private")) "Private entry" else c.str("title").ifBlank { "Untitled" }, "Journal entry", c.str("id"))) })
    db.query("SELECT id, title, body, local_date FROM fragments WHERE record_state='ACTIVE' AND local_date BETWEEN ? AND ?$hiddenClause", from, to, map = { c -> items.add(CalendarItem(c.str("local_date"), "JOURNAL", c.str("title").ifBlank { "Fragment" }, "Fragment", c.str("id"))) })
    listProjects(includeArchived = false).forEach { p -> p.targetDate?.let { if (it in from..to) items.add(CalendarItem(it, "MILESTONE", p.name, "Project target date", p.id)) } }
    listGoals().forEach { g -> g.targetDate?.let { if (it in from..to) items.add(CalendarItem(it, "MILESTONE", g.title, "Goal target date", g.id)) } }
    return items.distinctBy { it.date + "|" + it.type + "|" + it.id + "|" + it.title }.sortedWith(compareBy<CalendarItem> { it.date }.thenBy { it.type })
}
