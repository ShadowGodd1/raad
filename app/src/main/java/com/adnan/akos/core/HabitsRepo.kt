package com.adnan.akos.core

import android.database.Cursor
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// ================= Habits =================
private fun Cursor.toHabitVersion(): HabitVersion = HabitVersion(str("id"), str("habit_id"), intg("version_number"), str("effective_from_local_date"), str("frequency_type"), str("frequency_config_json"), str("measurement_type"), dblN("target_value"), strN("unit_label"))
private fun Cursor.toHabitBase(): Habit = Habit(str("id"), str("name"), str("description"), str("icon_key"), str("lifecycle_state"), boo("streak_eligible"), str("start_local_date"), strN("end_local_date"), str("current_version_id"), lng("created_at_utc"), lng("updated_at_utc"), str("record_state"), lngN("archived_at_utc"), lngN("trashed_at_utc"))
private fun Cursor.toOccurrence(): HabitOccurrence = HabitOccurrence(str("id"), str("habit_id"), str("habit_version_id"), str("scheduled_local_date"), intg("occurrence_slot"), str("outcome"), dblN("value_total"), strN("unit_label_snapshot"), lngN("completed_at_utc"), str("origin"), boo("is_backfilled"), lng("created_at_utc"), lng("updated_at_utc"))

fun Repository.habitVersion(id: String): HabitVersion? = db.queryOne("SELECT * FROM habit_versions WHERE id = ?", id) { it.toHabitVersion() }
fun Repository.habitVersionOn(habitId: String, date: String): HabitVersion? = db.queryOne("SELECT * FROM habit_versions WHERE habit_id = ? AND effective_from_local_date <= ? ORDER BY version_number DESC LIMIT 1", habitId, date) { it.toHabitVersion() } ?: db.queryOne("SELECT v.* FROM habit_versions v JOIN habits h ON h.current_version_id = v.id WHERE h.id = ?", habitId) { it.toHabitVersion() }
fun Repository.allHabitsRaw(): List<Habit> = db.query("SELECT * FROM habits WHERE record_state='ACTIVE' ORDER BY created_at_utc") { c -> val h = c.toHabitBase(); h.copy(version = habitVersion(h.currentVersionId)) }
fun Repository.getHabit(id: String): Habit? = db.queryOne("SELECT * FROM habits WHERE id = ?", id) { c -> val h = c.toHabitBase(); h.copy(version = habitVersion(h.currentVersionId)) }

fun Repository.saveHabit(h: Habit, newVersion: HabitVersion?, isNew: Boolean): Habit? {
    if (h.name.isBlank() || h.name.length > 80 || h.description.length > 1000) return null
    val now = D.now()
    if (isNew) {
        val v = newVersion ?: return null
        if (v.measurementType != "BOOLEAN") { val tv = v.targetValue ?: return null; if (tv <= 0 || tv > 1_000_000) return null; if ((v.unitLabel ?: "").length > 20) return null }
        db.transaction {
            db.insert("habits", mapOf("id" to h.id, "name" to h.name.trim(), "description" to h.description.take(1000), "icon_key" to h.iconKey, "lifecycle_state" to "ACTIVE", "streak_eligible" to if (h.streakEligible) 1 else 0, "start_local_date" to h.startDate, "end_local_date" to h.endDate, "current_version_id" to v.id, "created_at_utc" to now, "updated_at_utc" to now, "record_state" to "ACTIVE", "archived_at_utc" to null, "trashed_at_utc" to null))
            db.insert("habit_versions", mapOf("id" to v.id, "habit_id" to h.id, "version_number" to 1, "effective_from_local_date" to h.startDate, "frequency_type" to v.frequencyType, "frequency_config_json" to v.frequencyConfig, "measurement_type" to v.measurementType, "target_value" to v.targetValue, "unit_label" to v.unitLabel, "created_at_utc" to now))
        }
    } else {
        val existing = getHabit(h.id) ?: return null
        db.transaction {
            db.update("habits", "id = ?", arrayOf(h.id), mapOf("name" to h.name.trim(), "description" to h.description.take(1000), "icon_key" to h.iconKey, "streak_eligible" to if (h.streakEligible) 1 else 0, "start_local_date" to h.startDate, "end_local_date" to h.endDate, "updated_at_utc" to now))
            if (newVersion != null) {
                val maxV = (db.scalarLong("SELECT MAX(version_number) FROM habit_versions WHERE habit_id = ?", h.id) ?: 0L).toInt()
                val eff = newVersion.effectiveFrom.ifBlank { D.today(loadSettings().rolloverMinutes) }
                db.insert("habit_versions", mapOf("id" to newVersion.id, "habit_id" to h.id, "version_number" to maxV + 1, "effective_from_local_date" to eff, "frequency_type" to newVersion.frequencyType, "frequency_config_json" to newVersion.frequencyConfig, "measurement_type" to newVersion.measurementType, "target_value" to newVersion.targetValue, "unit_label" to newVersion.unitLabel, "created_at_utc" to now))
                db.update("habits", "id = ?", arrayOf(h.id), mapOf("current_version_id" to newVersion.id))
            }
        }
    }
    indexSearchRecord("HABIT", h.id)
    return getHabit(h.id)
}

fun Repository.habitLifecycle(habitId: String, newState: String, note: String = "") {
    val h = getHabit(habitId) ?: return; if (h.lifecycleState == newState) return
    val now = D.now(); val today = D.today(loadSettings().rolloverMinutes)
    db.transaction {
        if (newState == "PAUSED" || newState == "RETIRED") {
            db.insert("lifecycle_periods", mapOf("id" to D.uuid(), "owner_type" to "HABIT", "owner_id" to habitId, "state" to newState, "start_local_date" to today, "end_local_date" to null, "created_at_utc" to now))
        } else if (newState == "ACTIVE") {
            // close open period(s); if paused today only, remove the period so today is expected again
            db.query("SELECT id, start_local_date FROM lifecycle_periods WHERE owner_id = ? AND owner_type='HABIT' AND end_local_date IS NULL", habitId) { it.str("id") to it.str("start_local_date") }.forEach { (pid, start) ->
                if (start >= today) db.delete("lifecycle_periods", "id = ?", pid) else db.update("lifecycle_periods", "id = ?", arrayOf(pid), mapOf("end_local_date" to D.parse(today).minusDays(1).toString()))
            }
        }
        db.update("habits", "id = ?", arrayOf(habitId), mapOf("lifecycle_state" to newState, "updated_at_utc" to now))
        db.insert("lifecycle_events", mapOf("id" to D.uuid(), "owner_type" to "HABIT", "owner_id" to habitId, "from_state" to h.lifecycleState, "to_state" to newState, "occurred_at_utc" to now, "note" to note.ifBlank { null }))
    }
}

/** C.3 expectation: within start/end, not paused/retired, scheduled by the version in force, not a rest day. */
fun Repository.expectedOn(habit: Habit, date: String): Boolean {
    if (habit.recordState != "ACTIVE") return false
    val d = D.parse(date)
    if (d.isBefore(D.parse(habit.startDate))) return false
    if (habit.endDate != null && d.isAfter(D.parse(habit.endDate))) return false
    val inPeriod = (db.scalarLong("SELECT COUNT(*) FROM lifecycle_periods WHERE owner_id = ? AND owner_type='HABIT' AND start_local_date <= ? AND (end_local_date IS NULL OR end_local_date >= ?)", habit.id, date, date) ?: 0) > 0
    if (inPeriod) return false
    val v = habitVersionOn(habit.id, date) ?: return false
    val cfg = try { JSONObject(v.frequencyConfig) } catch (_: Exception) { JSONObject() }
    val rest = cfg.optJSONArray("restDays")?.let { a -> (0 until a.length()).map { a.optInt(it) } }?.toSet().orEmpty()
    if (d.dayOfWeek.value in rest) return false
    return when (v.frequencyType) {
        "DAILY" -> true
        "SELECTED_WEEKDAYS" -> { val wd = cfg.optJSONArray("weekdays")?.let { a -> (0 until a.length()).map { a.optInt(it) } }?.toSet().orEmpty(); d.dayOfWeek.value in wd }
        "X_PER_WEEK" -> true
        "EVERY_N_DAYS" -> { val n = cfg.optInt("n", cfg.optInt("interval", 2)).coerceAtLeast(1); (ChronoUnit.DAYS.between(D.parse(habit.startDate), d) % n) == 0L }
        "CUSTOM_INTERVAL" -> { val n = cfg.optInt("interval", 3).coerceAtLeast(1); (ChronoUnit.DAYS.between(D.parse(habit.startDate), d) % n) == 0L }
        else -> false
    }
}

fun Repository.frequencyLabel(v: HabitVersion?): String {
    if (v == null) return ""
    val cfg = try { JSONObject(v.frequencyConfig) } catch (_: Exception) { JSONObject() }
    return when (v.frequencyType) {
        "DAILY" -> "Every day"
        "SELECTED_WEEKDAYS" -> "On " + (cfg.optJSONArray("weekdays")?.let { a -> (0 until a.length()).map { DayOfWeek.of(a.optInt(it).coerceIn(1, 7)).getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) }.joinToString(", ") } ?: "selected days")
        "X_PER_WEEK" -> "${cfg.optInt("n", 3)} times per week"
        "EVERY_N_DAYS" -> "Every ${cfg.optInt("n", 2)} days"
        "CUSTOM_INTERVAL" -> "Every ${cfg.optInt("interval", 3)} days"
        else -> v.frequencyType
    }
}

fun Repository.occurrenceFor(habitId: String, date: String, slot: Int = 0): HabitOccurrence? = db.queryOne("SELECT * FROM habit_occurrences WHERE habit_id = ? AND scheduled_local_date = ? AND occurrence_slot = ?", habitId, date, slot) { it.toOccurrence() }
fun Repository.occurrencesBetween(habitId: String, from: String, to: String): List<HabitOccurrence> = db.query("SELECT * FROM habit_occurrences WHERE habit_id = ? AND scheduled_local_date BETWEEN ? AND ? ORDER BY scheduled_local_date, occurrence_slot", habitId, from, to) { it.toOccurrence() }
fun Repository.incrementsFor(occurrenceId: String): List<HabitIncrement> = db.query("SELECT * FROM habit_increments WHERE occurrence_id = ? ORDER BY recorded_at_utc", occurrenceId) { HabitIncrement(it.str("id"), it.str("occurrence_id"), it.dbl("value"), it.lng("recorded_at_utc"), it.lngN("voided_at_utc")) }

private fun Repository.reverseHabitEvents(habitId: String, date: String, types: List<String>, compType: String = "HABIT_UNDONE"): String {
    val compId = D.uuid(); val now = D.now(); val s = loadSettings()
    db.insert("activity_events", mapOf("id" to compId, "event_type" to compType, "source_type" to "HABIT", "source_id" to habitId, "occurred_at_utc" to now, "local_date" to date, "timezone_id" to java.time.ZoneId.systemDefault().id, "rollover_minutes" to s.rolloverMinutes, "origin" to "APP", "origin_id" to null, "idempotency_key" to "$compType:$habitId:$date:$compId", "previous_state_json" to null, "new_state_json" to null, "reversed_by_event_id" to null))
    types.forEach { t -> db.exec("UPDATE activity_events SET reversed_by_event_id = ? WHERE source_id = ? AND local_date = ? AND event_type = ? AND reversed_by_event_id IS NULL", compId, habitId, date, t) }
    return compId
}

/** Explicit user outcome for a habit date. The system never calls this with MISSED by itself. */
fun Repository.recordHabitOutcome(habitId: String, date: String, outcome: String, slot: Int = 0, backfilled: Boolean = false, origin: String = "APP", originId: String? = null): HabitOccurrence? {
    val habit = getHabit(habitId) ?: return null
    val v = habitVersionOn(habitId, date) ?: return null
    val existing = occurrenceFor(habitId, date, slot)
    if (existing?.outcome == outcome) return existing
    val now = D.now(); val s = loadSettings()
    val timezone = s.rolloverMinutes.let { java.time.ZoneId.systemDefault().id }
    val measurable = v.measurementType != "BOOLEAN"
    val target = v.targetValue ?: 1.0
    val total = when (outcome) { "COMPLETED" -> if (measurable) maxOf(existing?.valueTotal ?: 0.0, target) else null; else -> existing?.valueTotal?.takeIf { measurable } }
    val id = existing?.id ?: D.uuid()
    val values = mapOf("habit_id" to habitId, "habit_version_id" to v.id, "scheduled_local_date" to date, "occurrence_slot" to slot, "timezone_id" to timezone, "outcome" to outcome, "value_total" to total, "unit_label_snapshot" to v.unitLabel, "completed_at_utc" to if (outcome == "COMPLETED") (existing?.completedAt ?: now) else null, "origin" to origin, "origin_id" to originId, "is_backfilled" to if (backfilled) 1 else 0, "updated_at_utc" to now)
    db.transaction {
        if (existing == null) db.insert("habit_occurrences", values + ("id" to id) + ("idempotency_key" to "occ:$habitId:$date:$slot") + ("created_at_utc" to now))
        else db.update("habit_occurrences", "id = ?", arrayOf(id), values)
        if (outcome != "COMPLETED" && existing?.outcome == "COMPLETED") reverseHabitEvents(habitId, date, listOf("HABIT_OCCURRENCE_COMPLETED"))
        if (outcome == "COMPLETED" && existing?.outcome != "COMPLETED") {
            logEvent("HABIT_OCCURRENCE_COMPLETED", "HABIT", habitId, idempotencyKey = "habit_completed:$habitId:$date:$slot:${D.uuid()}", origin = origin, originId = originId, localDate = date, newJson = JSONObject().put("outcome", outcome).put("value", total ?: 0).toString())
            if (backfilled) reverseHabitEvents(habitId, date, emptyList(), compType = "HABIT_HISTORY_UPDATED")
        }
        if (outcome == "SKIPPED" && existing?.outcome != "SKIPPED") logEvent("HABIT_SKIPPED", "HABIT", habitId, idempotencyKey = "habit_skipped:$habitId:$date:$slot:${D.uuid()}", origin = origin, localDate = date)
        if (outcome == "MISSED" && existing?.outcome != "MISSED") logEvent("HABIT_MISSED", "HABIT", habitId, idempotencyKey = "habit_missed:$habitId:$date:$slot:${D.uuid()}", origin = origin, localDate = date)
    }
    return occurrenceFor(habitId, date, slot)
}

/** Adds one increment to a measurable habit's occurrence for the date. */
fun Repository.addHabitIncrement(habitId: String, date: String, value: Double, origin: String = "APP"): HabitOccurrence? {
    if (value <= 0 || value.isNaN()) return null
    val habit = getHabit(habitId) ?: return null
    val v = habitVersionOn(habitId, date) ?: return null
    val target = v.targetValue ?: 1.0
    val now = D.now()
    var result: HabitOccurrence? = null
    db.transaction {
        var occ = occurrenceFor(habitId, date, 0)
        val wasCompleted = occ?.outcome == "COMPLETED"
        if (occ == null) {
            val occId = D.uuid()
            db.insert("habit_occurrences", mapOf("id" to occId, "habit_id" to habitId, "habit_version_id" to v.id, "scheduled_local_date" to date, "occurrence_slot" to 0, "timezone_id" to java.time.ZoneId.systemDefault().id, "outcome" to "PARTIAL", "value_total" to 0.0, "unit_label_snapshot" to v.unitLabel, "completed_at_utc" to null, "origin" to origin, "origin_id" to null, "is_backfilled" to 0, "idempotency_key" to "occ:$habitId:$date:0", "created_at_utc" to now, "updated_at_utc" to now))
            occ = occurrenceFor(habitId, date, 0)
        }
        val occId = occ!!.id
        db.insert("habit_increments", mapOf("id" to D.uuid(), "occurrence_id" to occId, "value" to value, "recorded_at_utc" to now, "origin" to origin, "origin_id" to null, "idempotency_key" to "inc:$occId:${D.uuid()}", "voided_at_utc" to null))
        val sum = incrementsFor(occId).filter { it.voidedAt == null }.sumOf { it.value }
        val done = sum >= target
        db.update("habit_occurrences", "id = ?", arrayOf(occId), mapOf("value_total" to sum, "outcome" to if (done) "COMPLETED" else "PARTIAL", "completed_at_utc" to if (done) (occ.completedAt ?: now) else null, "updated_at_utc" to now))
        if (done && !wasCompleted) logEvent("HABIT_OCCURRENCE_COMPLETED", "HABIT", habitId, idempotencyKey = "habit_completed:$habitId:$date:0:${D.uuid()}", origin = origin, localDate = date, newJson = JSONObject().put("value", sum).toString())
        result = occurrenceFor(habitId, date, 0)
    }
    return result
}

/** Voids the most recent non-voided increment only; history rows remain. */
fun Repository.voidLastHabitIncrement(habitId: String, date: String): HabitOccurrence? {
    val habit = getHabit(habitId) ?: return null
    val v = habitVersionOn(habitId, date) ?: return null
    val target = v.targetValue ?: 1.0
    val occ = occurrenceFor(habitId, date, 0) ?: return null
    val inc = incrementsFor(occ.id).lastOrNull { it.voidedAt == null } ?: return occ
    val now = D.now()
    db.transaction {
        db.update("habit_increments", "id = ?", arrayOf(inc.id), mapOf("voided_at_utc" to now))
        val sum = incrementsFor(occ.id).filter { it.voidedAt == null }.sumOf { it.value }
        val done = sum >= target
        db.update("habit_occurrences", "id = ?", arrayOf(occ.id), mapOf("value_total" to sum, "outcome" to if (done) "COMPLETED" else "PARTIAL", "completed_at_utc" to if (done) occ.completedAt else null, "updated_at_utc" to now))
        if (!done && occ.outcome == "COMPLETED") reverseHabitEvents(habitId, date, listOf("HABIT_OCCURRENCE_COMPLETED"), compType = "HABIT_INCREMENT_VOIDED")
    }
    return occurrenceFor(habitId, date, 0)
}

/** Returns the value of the most recent non-voided increment (for restoring it on undo), or null if none. */
fun Repository.lastActiveHabitIncrement(habitId: String, date: String, slot: Int = 0): Double? {
    val occ = occurrenceFor(habitId, date, slot) ?: return null
    return incrementsFor(occ.id).lastOrNull { it.voidedAt == null }?.value
}

fun Repository.undoHabitOccurrence(habitId: String, date: String, slot: Int = 0) {
    val occ = occurrenceFor(habitId, date, slot) ?: return
    db.transaction {
        db.delete("habit_increments", "occurrence_id = ?", occ.id)
        db.delete("habit_occurrences", "id = ?", occ.id)
        if (occ.outcome == "COMPLETED") reverseHabitEvents(habitId, date, listOf("HABIT_OCCURRENCE_COMPLETED"))
    }
}

/** Weekly target completion check for X_PER_WEEK habits. */
fun Repository.weeklyTargetMet(habit: Habit, date: String): Boolean {
    val v = habitVersionOn(habit.id, date) ?: return false
    if (v.frequencyType != "X_PER_WEEK") return false
    val cfg = try { JSONObject(v.frequencyConfig) } catch (_: Exception) { JSONObject() }
    val n = cfg.optInt("n", 3)
    val weekStart = D.isoWeekStart(D.parse(date), loadSettings().weekStart)
    val from = weekStart.toString(); val to = weekStart.plusDays(6).toString()
    val done = db.scalarLong("SELECT COUNT(*) FROM habit_occurrences WHERE habit_id = ? AND scheduled_local_date BETWEEN ? AND ? AND outcome = 'COMPLETED'", habit.id, from, to) ?: 0
    return done >= n
}

/** True if the habit's schedule is satisfied for that date (used by Home ring, calendar and heat-like summaries). */
fun Repository.habitSatisfiedOn(habit: Habit, date: String): Boolean {
    val v = habitVersionOn(habit.id, date) ?: return false
    return if (v.frequencyType == "X_PER_WEEK") weeklyTargetMet(habit, date) else occurrenceFor(habit.id, date, 0)?.outcome == "COMPLETED"
}

fun Repository.habitStreak(habit: Habit, today: LocalDate = LocalDate.now()): Streak {
    val end = if (habit.endDate != null) minOf(today, D.parse(habit.endDate)) else today
    val start = D.parse(habit.startDate)
    if (end.isBefore(start)) return Streak(0, 0, 0, 0, habit.name)
    val s = loadSettings()
    fun qualifies(iso: String): Boolean { val h = habit; return if (habitVersionOn(h.id, iso)?.frequencyType == "X_PER_WEEK") weeklyTargetMet(h, iso) else occurrenceFor(h.id, iso, 0)?.outcome == "COMPLETED" }
    fun skipped(iso: String): Boolean = occurrenceFor(habit.id, iso, 0)?.outcome == "SKIPPED"
    var longest = 0; var run = 0; var total = 0
    var d = start
    while (!d.isAfter(end)) {
        val iso = d.toString()
        if (expectedOn(habit, iso)) {
            when { skipped(iso) -> {}; qualifies(iso) -> { run++; total++; longest = maxOf(longest, run) }; else -> run = 0 }
        }
        d = d.plusDays(1)
    }
    var cur = 0; var x = end
    if (!(expectedOn(habit, x.toString()) && qualifies(x.toString()))) x = x.minusDays(1)
    var guard = 0
    while (!x.isBefore(start) && guard < 5000) {
        val iso = x.toString()
        if (expectedOn(habit, iso)) {
            when {
                skipped(iso) -> {}
                qualifies(iso) -> cur++
                s.pauseStreaksWhenAway && occurrencesBetween(habit.id, iso, iso).isEmpty() && dailyEventCount(iso) == 0 -> {}
                else -> break
            }
        }
        x = x.minusDays(1); guard++
    }
    val weekStart = end.minusDays(6)
    var expectedWeek = 0; var doneWeek = 0
    for (i in 0..6) { val iso = weekStart.plusDays(i.toLong()).toString(); if (!D.parse(iso).isAfter(end) && expectedOn(habit, iso)) { expectedWeek++; if (qualifies(iso)) doneWeek++ } }
    val rate = if (expectedWeek == 0) 0 else doneWeek * 100 / expectedWeek
    return Streak(cur, maxOf(longest, cur), total, rate, habit.name)
}
private fun Repository.dailyEventCount(date: String): Int = (db.scalarLong("SELECT COUNT(*) FROM activity_events WHERE local_date = ?", date) ?: 0L).toInt()

data class HabitDay(val date: String, val expected: Boolean, val outcome: String?, val value: Double?)
fun Repository.habitReviewDays(habit: Habit, days: Int = 14): List<HabitDay> {
    val end = LocalDate.now(); val out = ArrayList<HabitDay>()
    for (i in (days - 1) downTo 0) {
        val d = end.minusDays(i.toLong()).toString()
        val occ = occurrenceFor(habit.id, d, 0)
        out.add(HabitDay(d, expectedOn(habit, d), occ?.outcome, occ?.valueTotal))
    }
    return out
}
fun Repository.habitTotalCompletions(habitId: String): Int = (db.scalarLong("SELECT COUNT(*) FROM habit_occurrences WHERE habit_id = ? AND outcome='COMPLETED'", habitId) ?: 0L).toInt()
fun Repository.trashHabit(id: String) { val h = getHabit(id) ?: return; moveToTrash("HABIT", id, h.name) }
fun Repository.archiveHabit(id: String) { val h = getHabit(id) ?: return; archiveRecord("HABIT", id, h.name) }

// ================= Routines =================
private fun Cursor.toRoutineBase(): Routine = Routine(str("id"), str("name"), str("description"), intg("estimated_duration_minutes").takeIf { intg("estimated_duration_minutes") > 0 }, str("lifecycle_state"), boo("streak_eligible"), lng("created_at_utc"), lng("updated_at_utc"), str("record_state"), lngN("archived_at_utc"), lngN("trashed_at_utc"))
private fun Cursor.toStep(): RoutineStep = RoutineStep(str("id"), str("routine_id"), str("title"), intg("sort_order"), strN("linked_record_type"), strN("linked_record_id"), boo("also_record_habit"))
private fun Cursor.toSession(): RoutineSession = RoutineSession(str("id"), str("routine_id"), str("scheduled_local_date"), str("state"), lngN("started_at_utc"), lngN("ended_at_utc"), strN("current_step_id"), lng("paused_total_ms"), lngN("running_since_elapsed_ms"), lng("created_at_utc"), lng("updated_at_utc"))
private fun Cursor.toSessionStep(): RoutineSessionStep = RoutineSessionStep(str("id"), str("session_id"), str("routine_step_id"), str("state"), lngN("completed_at_utc"))

fun Repository.activeRoutines(): List<Routine> = db.query("SELECT * FROM routines WHERE record_state='ACTIVE' ORDER BY created_at_utc") { it.toRoutineBase() }
fun Repository.routineSteps(routineId: String): List<RoutineStep> = db.query("SELECT * FROM routine_steps WHERE routine_id = ? ORDER BY sort_order, title", routineId) { it.toStep() }
fun Repository.getRoutine(id: String): Routine? = db.queryOne("SELECT * FROM routines WHERE id = ?", id) { it.toRoutineBase() }?.let { it.copy(steps = routineSteps(id)) }
fun Repository.saveRoutine(r: Routine, steps: List<RoutineStep>, isNew: Boolean): Routine? {
    if (r.name.isBlank() || r.name.length > 80) return null
    if (steps.size > 50 || steps.any { it.title.isBlank() || it.title.length > 120 }) return null
    val now = D.now()
    db.transaction {
        if (isNew) db.insert("routines", mapOf("id" to r.id, "name" to r.name.trim(), "description" to r.description.take(1000), "schedule_config_json" to "{}", "estimated_duration_minutes" to r.estimatedMinutes, "lifecycle_state" to "ACTIVE", "streak_eligible" to if (r.streakEligible) 1 else 0, "created_at_utc" to now, "updated_at_utc" to now, "record_state" to "ACTIVE", "archived_at_utc" to null, "trashed_at_utc" to null))
        else db.update("routines", "id = ?", arrayOf(r.id), mapOf("name" to r.name.trim(), "description" to r.description.take(1000), "estimated_duration_minutes" to r.estimatedMinutes, "streak_eligible" to if (r.streakEligible) 1 else 0, "updated_at_utc" to now))
        val keepIds = steps.map { it.id }
        db.query("SELECT id FROM routine_steps WHERE routine_id = ?", r.id) { it.str("id") }.filter { it !in keepIds }.forEach { db.delete("routine_steps", "id = ?", it) }
        steps.forEachIndexed { i, st ->
            val vals = mapOf("id" to st.id, "routine_id" to r.id, "title" to st.title.trim(), "sort_order" to i, "linked_record_type" to st.linkedRecordType, "linked_record_id" to st.linkedRecordId, "also_record_habit" to if (st.alsoRecordHabit) 1 else 0)
            db.insertOrReplace("routine_steps", vals)
        }
    }
    indexSearchRecord("ROUTINE", r.id)
    return getRoutine(r.id)
}
fun Repository.routineLifecycle(id: String, newState: String) {
    val r = getRoutine(id) ?: return; if (r.lifecycleState == newState) return
    val now = D.now(); val today = D.today(loadSettings().rolloverMinutes)
    db.transaction {
        if (newState == "PAUSED") db.insert("lifecycle_periods", mapOf("id" to D.uuid(), "owner_type" to "ROUTINE", "owner_id" to id, "state" to "PAUSED", "start_local_date" to today, "end_local_date" to null, "created_at_utc" to now))
        else db.query("SELECT id, start_local_date FROM lifecycle_periods WHERE owner_id = ? AND owner_type='ROUTINE' AND end_local_date IS NULL", id) { it.str("id") to it.str("start_local_date") }.forEach { (pid, start) -> if (start >= today) db.delete("lifecycle_periods", "id = ?", pid) else db.update("lifecycle_periods", "id = ?", arrayOf(pid), mapOf("end_local_date" to D.parse(today).minusDays(1).toString())) }
        db.update("routines", "id = ?", arrayOf(id), mapOf("lifecycle_state" to newState, "updated_at_utc" to now))
        db.insert("lifecycle_events", mapOf("id" to D.uuid(), "owner_type" to "ROUTINE", "owner_id" to id, "from_state" to r.lifecycleState, "to_state" to newState, "occurred_at_utc" to now, "note" to null))
    }
}
fun Repository.trashRoutine(id: String) { val r = getRoutine(id) ?: return; moveToTrash("ROUTINE", id, r.name); db.update("routines", "id = ?", arrayOf(id), mapOf("lifecycle_state" to "PAUSED", "updated_at_utc" to D.now())) }
fun Repository.archiveRoutine(id: String) { val r = getRoutine(id) ?: return; archiveRecord("ROUTINE", id, r.name) }

fun Repository.routineSessionSteps(sessionId: String): List<RoutineSessionStep> = db.query("SELECT * FROM routine_session_steps WHERE session_id = ? ORDER BY rowid", sessionId) { it.toSessionStep() }
fun Repository.getRoutineSession(id: String): RoutineSession? = db.queryOne("SELECT * FROM routine_sessions WHERE id = ?", id) { it.toSession() }?.let { it.copy(steps = routineSessionSteps(id)) }
fun Repository.openRoutineSession(routineId: String, date: String? = null): RoutineSession? {
    val d = date ?: D.today(loadSettings().rolloverMinutes)
    return db.queryOne("SELECT * FROM routine_sessions WHERE routine_id = ? AND scheduled_local_date = ? AND state IN ('RUNNING','PAUSED') ORDER BY created_at_utc DESC LIMIT 1", routineId, d) { it.toSession() }?.let { it.copy(steps = routineSessionSteps(it.id)) }
}

/** Starts (or resumes) a persisted routine session. */
fun Repository.startRoutineSession(routineId: String, date: String? = null): RoutineSession? {
    val r = getRoutine(routineId) ?: return null
    val d = date ?: D.today(loadSettings().rolloverMinutes)
    openRoutineSession(routineId, d)?.let { return it }
    val now = D.now(); val id = D.uuid(); val elapsed = SystemClock.elapsedRealtime()
    db.transaction {
        db.insert("routine_sessions", mapOf("id" to id, "routine_id" to routineId, "scheduled_local_date" to d, "state" to "RUNNING", "started_at_utc" to now, "ended_at_utc" to null, "current_step_id" to r.steps.firstOrNull()?.id, "paused_total_ms" to 0L, "running_since_elapsed_ms" to elapsed, "created_at_utc" to now, "updated_at_utc" to now))
        r.steps.forEach { st -> db.insert("routine_session_steps", mapOf("id" to D.uuid(), "session_id" to id, "routine_step_id" to st.id, "state" to "PENDING", "completed_at_utc" to null, "linked_habit_occurrence_id" to null, "origin_id" to null)) }
    }
    return getRoutineSession(id)
}
fun Repository.pauseRoutineSession(sessionId: String) {
    val s = getRoutineSession(sessionId) ?: return; if (s.state != "RUNNING") return
    val elapsed = SystemClock.elapsedRealtime()
    val total = s.pausedTotalMs + ((elapsed - (s.runningSinceElapsedMs ?: elapsed)).coerceAtLeast(0))
    db.update("routine_sessions", "id = ?", arrayOf(sessionId), mapOf("state" to "PAUSED", "paused_total_ms" to total, "running_since_elapsed_ms" to null, "updated_at_utc" to D.now()))
}
fun Repository.resumeRoutineSession(sessionId: String) {
    val s = getRoutineSession(sessionId) ?: return; if (s.state != "PAUSED") return
    db.update("routine_sessions", "id = ?", arrayOf(sessionId), mapOf("state" to "RUNNING", "running_since_elapsed_ms" to SystemClock.elapsedRealtime(), "updated_at_utc" to D.now()))
}
private fun Repository.advanceRoutineStep(sessionId: String) {
    val s = getRoutineSession(sessionId) ?: return
    val routine = routineSteps(s.routineId).map { it.id }
    val next = s.steps.filter { it.state == "PENDING" }.minByOrNull { routine.indexOf(it.routineStepId).let { i -> if (i < 0) 999 else i } }
    db.update("routine_sessions", "id = ?", arrayOf(sessionId), mapOf("current_step_id" to next?.routineStepId, "updated_at_utc" to D.now()))
}
fun Repository.completeRoutineStep(sessionId: String, sessionStepId: String, alsoHabit: Boolean = false): RoutineSession? {
    val s = getRoutineSession(sessionId) ?: return null
    val step = s.steps.firstOrNull { it.id == sessionStepId } ?: return s
    val r = getRoutine(s.routineId) ?: return s
    val rs = r.steps.firstOrNull { it.id == step.routineStepId }
    val now = D.now(); val originId = D.uuid()
    db.transaction {
        var linkedOccId: String? = null
        if (alsoHabit && rs?.linkedRecordType == "HABIT" && rs.linkedRecordId != null && rs.alsoRecordHabit) {
            linkedOccId = recordHabitOutcome(rs.linkedRecordId, s.scheduledDate, "COMPLETED", origin = "ROUTINE", originId = originId)?.id
        }
        db.update("routine_session_steps", "id = ?", arrayOf(sessionStepId), mapOf("state" to "COMPLETED", "completed_at_utc" to now, "linked_habit_occurrence_id" to linkedOccId, "origin_id" to originId))
    }
    advanceRoutineStep(sessionId)
    return getRoutineSession(sessionId)
}
fun Repository.skipRoutineStep(sessionId: String, sessionStepId: String): RoutineSession? {
    db.update("routine_session_steps", "id = ?", arrayOf(sessionStepId), mapOf("state" to "SKIPPED"))
    advanceRoutineStep(sessionId)
    return getRoutineSession(sessionId)
}
fun Repository.finishRoutineSession(sessionId: String): Boolean {
    val s = getRoutineSession(sessionId) ?: return false
    val now = D.now(); var ok = false
    db.transaction {
        db.update("routine_sessions", "id = ?", arrayOf(sessionId), mapOf("state" to "COMPLETED", "ended_at_utc" to now, "current_step_id" to null, "running_since_elapsed_ms" to null, "updated_at_utc" to now))
        val row = db.insert("routine_completions", mapOf("id" to D.uuid(), "routine_id" to s.routineId, "session_id" to sessionId, "scheduled_local_date" to s.scheduledDate, "completed_at_utc" to now, "origin" to "APP", "idempotency_key" to "routine_completion:${s.routineId}:${s.scheduledDate}"))
        if (row > 0) ok = logEvent("ROUTINE_COMPLETED", "ROUTINE", s.routineId, idempotencyKey = "routine_completed:${s.routineId}:${s.scheduledDate}:$now", localDate = s.scheduledDate)
    }
    return ok
}
fun Repository.abandonRoutineSession(sessionId: String) {
    db.update("routine_sessions", "id = ?", arrayOf(sessionId), mapOf("state" to "ABANDONED", "ended_at_utc" to D.now(), "current_step_id" to null, "running_since_elapsed_ms" to null, "updated_at_utc" to D.now()))
}
fun Repository.routineElapsedMs(s: RoutineSession): Long = if (s.state == "RUNNING" && s.runningSinceElapsedMs != null) s.pausedTotalMs + (SystemClock.elapsedRealtime() - s.runningSinceElapsedMs).coerceAtLeast(0) else s.pausedTotalMs
fun Repository.routineCompletedOn(routineId: String, date: String): Boolean = (db.scalarLong("SELECT COUNT(*) FROM routine_completions WHERE routine_id = ? AND scheduled_local_date = ?", routineId, date) ?: 0) > 0
fun Repository.routineCompletions(routineId: String, limit: Int = 60): List<Pair<String, Long>> = db.query("SELECT scheduled_local_date, completed_at_utc FROM routine_completions WHERE routine_id = ? ORDER BY scheduled_local_date DESC LIMIT ?", routineId, limit) { it.str("scheduled_local_date") to it.lng("completed_at_utc") }

// ================= Goals =================
private fun Cursor.toGoalBase(): Goal = Goal(str("id"), str("title"), str("description"), strN("category") ?: "", str("lifecycle_state"), str("progress_type"), dblN("target_value"), dblN("current_value"), strN("unit_label"), strN("start_local_date"), strN("target_local_date"), lngN("achieved_at_utc"), lng("created_at_utc"), lng("updated_at_utc"), str("record_state"), lngN("archived_at_utc"), lngN("trashed_at_utc"), recurringTarget = RecurringTarget.parse(strN("recurring_target_json")))
private fun Cursor.toMilestone(): Milestone = Milestone(str("id"), str("goal_id"), str("title"), dblN("target_value"), strN("due_local_date"), lngN("completed_at_utc"), intg("sort_order"))
fun Repository.goalMilestones(goalId: String): List<Milestone> = db.query("SELECT * FROM goal_milestones WHERE goal_id = ? ORDER BY sort_order, title", goalId) { it.toMilestone() }
fun Repository.getGoal(id: String): Goal? = db.queryOne("SELECT * FROM goals WHERE id = ?", id) { it.toGoalBase() }?.let { it.copy(milestones = goalMilestones(id)) }
fun Repository.listGoals(includeArchived: Boolean = false): List<Goal> = db.query("SELECT * FROM goals WHERE record_state IN ${if (includeArchived) "('ACTIVE','ARCHIVED')" else "('ACTIVE')"} ORDER BY CASE lifecycle_state WHEN 'ACTIVE' THEN 0 WHEN 'DRAFT' THEN 1 WHEN 'PAUSED' THEN 2 WHEN 'ACHIEVED' THEN 3 ELSE 4 END, COALESCE(target_local_date,'9999-12-31')") { it.toGoalBase() }.map { it.copy(milestones = goalMilestones(it.id)) }

fun Repository.saveGoal(g: Goal, isNew: Boolean, milestones: List<Milestone>? = null): Goal? {
    if (g.title.isBlank() || g.title.length > 120 || g.description.length > 5000) return null
    if ((milestones?.size ?: 0) > 50) return null
    val now = D.now(); val existing = if (isNew) null else getGoal(g.id)
    val state = if (isNew) "DRAFT" else if (g.lifecycleState == "DRAFT" && existing != null && existing.lifecycleState != "DRAFT") existing.lifecycleState else g.lifecycleState
    val goal = g.copy(title = g.title.trim(), createdAt = existing?.createdAt ?: now, updatedAt = now, lifecycleState = state)
    // A recurring target is stored only for numeric goals and only when it is valid; an invalid or cleared target is stored as NULL.
    val recurring = if (goal.progressType == "NUMERIC_TARGET") goal.recurringTarget?.let { RecurringTarget.of(it.frequency, it.target) } else null
    val base = mapOf("id" to goal.id, "title" to goal.title, "description" to goal.description, "category" to goal.category.ifBlank { null }, "lifecycle_state" to state, "progress_type" to goal.progressType, "target_value" to goal.targetValue, "current_value" to goal.currentValue, "unit_label" to goal.unitLabel, "recurring_target_json" to recurring?.json(), "start_local_date" to goal.startDate, "target_local_date" to goal.targetDate, "achieved_at_utc" to (if (state == "ACHIEVED") (existing?.achievedAt ?: now) else null), "created_at_utc" to goal.createdAt, "updated_at_utc" to now, "record_state" to "ACTIVE", "archived_at_utc" to null, "trashed_at_utc" to null)
    db.transaction {
        if (isNew) db.insert("goals", base) else db.update("goals", "id = ?", arrayOf(goal.id), base)
        if (existing != null && existing.lifecycleState != state) {
            db.insert("lifecycle_events", mapOf("id" to D.uuid(), "owner_type" to "GOAL", "owner_id" to goal.id, "from_state" to existing.lifecycleState, "to_state" to state, "occurred_at_utc" to now, "note" to null))
            if (state == "ACHIEVED") logEvent("GOAL_ACHIEVED", "GOAL", goal.id, idempotencyKey = "goal_achieved:${goal.id}:$now", newJson = JSONObject().put("state", "ACHIEVED").toString())
        }
        if (milestones != null) {
            db.delete("goal_milestones", "goal_id = ?", goal.id)
            milestones.forEachIndexed { i, m -> db.insert("goal_milestones", mapOf("id" to m.id, "goal_id" to goal.id, "title" to m.title.take(200), "target_value" to m.targetValue, "due_local_date" to m.dueDate, "completed_at_utc" to m.completedAt, "sort_order" to i)) }
        }
    }
    indexSearchRecord("GOAL", goal.id)
    return getGoal(goal.id)
}

fun Repository.updateGoalState(goalId: String, newState: String, note: String = ""): Boolean {
    val g = getGoal(goalId) ?: return false; if (g.lifecycleState == newState) return false
    val now = D.now()
    db.transaction {
        db.update("goals", "id = ?", arrayOf(goalId), mapOf("lifecycle_state" to newState, "achieved_at_utc" to if (newState == "ACHIEVED") now else null, "updated_at_utc" to now))
        db.insert("lifecycle_events", mapOf("id" to D.uuid(), "owner_type" to "GOAL", "owner_id" to goalId, "from_state" to g.lifecycleState, "to_state" to newState, "occurred_at_utc" to now, "note" to note.ifBlank { null }))
        if (newState == "ACHIEVED") logEvent("GOAL_ACHIEVED", "GOAL", goalId, idempotencyKey = "goal_achieved:$goalId:$now", newJson = JSONObject().put("state", "ACHIEVED").toString())
    }
    return true
}
fun Repository.updateGoalValue(goalId: String, value: Double, localDate: String? = null): Boolean {
    val g = getGoal(goalId) ?: return false
    if (!value.isFinite()) return g.targetValue != null && (g.currentValue ?: 0.0) >= g.targetValue
    val now = D.now()
    val previous = g.currentValue ?: 0.0
    val delta = value - previous
    val date = localDate ?: D.today(loadSettings().rolloverMinutes)
    // Only a recurring numeric goal keeps a progress log: each save records the increase for the current local date.
    // A decrease (or no change) updates current_value but logs nothing, so a period total never goes down.
    val logDelta = delta > 0.0 && g.progressType == "NUMERIC_TARGET" && g.recurringTarget != null
    db.transaction {
        db.update("goals", "id = ?", arrayOf(goalId), mapOf("current_value" to value, "updated_at_utc" to now))
        if (logDelta) recordGoalProgressDelta(goalId, date, delta, value, now)
    }
    return g.targetValue != null && value >= g.targetValue
}

/** Adds [delta] to the goal's single log row for [localDate] (increases on the same day are summed). Call inside a transaction. */
fun Repository.recordGoalProgressDelta(goalId: String, localDate: String, delta: Double, valueAfter: Double, now: Long = D.now()) {
    val existing = db.queryOne("SELECT id, delta FROM goal_progress_log WHERE goal_id = ? AND local_date = ?", goalId, localDate) { it.str("id") to it.dbl("delta") }
    if (existing == null) {
        db.insert("goal_progress_log", mapOf("id" to D.uuid(), "goal_id" to goalId, "local_date" to localDate, "delta" to delta, "value_after" to valueAfter, "created_at_utc" to now, "updated_at_utc" to now))
    } else {
        db.update("goal_progress_log", "id = ?", arrayOf(existing.first), mapOf("delta" to existing.second + delta, "value_after" to valueAfter, "updated_at_utc" to now))
    }
}

fun Repository.goalProgressLog(goalId: String): List<GoalProgressEntry> =
    db.query("SELECT local_date, delta, value_after FROM goal_progress_log WHERE goal_id = ? ORDER BY local_date", goalId) { GoalProgressEntry(it.str("local_date"), it.dbl("delta"), it.dblN("value_after")) }

/** Goal streak: null unless the goal is ACTIVE or ACHIEVED, is numeric and has a valid recurring target. */
fun Repository.goalStreak(goal: Goal, today: LocalDate = LocalDate.now()): GoalStreak? {
    if (goal.lifecycleState != "ACTIVE" && goal.lifecycleState != "ACHIEVED") return null
    if (goal.progressType != "NUMERIC_TARGET") return null
    val target = goal.recurringTarget ?: return null
    return computeGoalStreak(target, goalProgressLog(goal.id), today, loadSettings().weekStart)
}
fun Repository.toggleMilestone(m: Milestone): Milestone {
    val done = m.completedAt == null
    db.update("goal_milestones", "id = ?", arrayOf(m.id), mapOf("completed_at_utc" to if (done) D.now() else null))
    return m.copy(completedAt = if (done) D.now() else null)
}
fun Repository.goalProgress(g: Goal): Double {
    return when (g.progressType) {
        "NUMERIC_TARGET" -> { val target = g.targetValue ?: return 0.0; if (target <= 0) 0.0 else ((g.currentValue ?: 0.0) / target).coerceIn(0.0, 1.0) }
        else -> if (g.milestones.isEmpty()) (if (g.lifecycleState == "ACHIEVED") 1.0 else 0.0) else g.milestones.count { it.completedAt != null }.toDouble() / g.milestones.size
    }
}
fun Repository.lifecycleHistory(ownerType: String, ownerId: String): List<Triple<String?, String, Long>> = db.query("SELECT from_state, to_state, occurred_at_utc FROM lifecycle_events WHERE owner_type = ? AND owner_id = ? ORDER BY occurred_at_utc DESC", ownerType, ownerId) { Triple(it.strN("from_state"), it.str("to_state"), it.lng("occurred_at_utc")) }
fun Repository.goalHistory(goalId: String): List<Triple<String?, String, Long>> = db.query("SELECT from_state, to_state, occurred_at_utc FROM lifecycle_events WHERE owner_type='GOAL' AND owner_id = ? ORDER BY occurred_at_utc DESC", goalId) { Triple(it.strN("from_state"), it.str("to_state"), it.lng("occurred_at_utc")) }
fun Repository.trashGoal(id: String) { val g = getGoal(id) ?: return; moveToTrash("GOAL", id, g.title) }
fun Repository.archiveGoal(id: String) { val g = getGoal(id) ?: return; archiveRecord("GOAL", id, g.title) }
