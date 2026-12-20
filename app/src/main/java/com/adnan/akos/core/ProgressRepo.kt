package com.adnan.akos.core

import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ReviewPeriod(val type: String, val start: String, val end: String, val label: String)

fun periodFor(type: String, anchor: LocalDate = LocalDate.now(), previous: Boolean = true, settings: Settings = Settings()): ReviewPeriod {
    return when (type) {
        "WEEK" -> {
            var ws = D.isoWeekStart(anchor, settings.weekStart); if (previous) ws = ws.minusWeeks(1)
            val we = ws.plusDays(6)
            ReviewPeriod("WEEK", ws.toString(), we.toString(), "Week of ${ws.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))} – ${we.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))}")
        }
        "MONTH" -> {
            val ym = YearMonth.from(anchor).let { if (previous) it.minusMonths(1) else it }
            ReviewPeriod("MONTH", ym.atDay(1).toString(), ym.atEndOfMonth().toString(), ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)))
        }
        else -> {
            val y = anchor.year - (if (previous) 1 else 0)
            ReviewPeriod("YEAR", "$y-01-01", "$y-12-31", "$y")
        }
    }
}

fun Repository.computePeriodMetrics(from: String, to: String): JSONObject {
    val counts = activityCounts(from, to)
    val entries = db.query("SELECT word_count FROM journal_entries WHERE local_date BETWEEN ? AND ? AND record_state='ACTIVE'", from, to) { it.intg("word_count") }
    val tasksCompleted = db.scalarLong("SELECT COUNT(*) FROM tasks WHERE status='COMPLETED' AND completed_at_utc BETWEEN ? AND ?", D.startOfDay(D.parse(from)), D.endOfDay(D.parse(to))) ?: 0
    val habitDone = db.scalarLong("SELECT COUNT(*) FROM habit_occurrences WHERE outcome='COMPLETED' AND scheduled_local_date BETWEEN ? AND ?", from, to) ?: 0
    val routinesDone = db.scalarLong("SELECT COUNT(*) FROM routine_completions WHERE scheduled_local_date BETWEEN ? AND ?", from, to) ?: 0
    val ps = prayerStats(from, to)
    val goals = db.scalarLong("SELECT COUNT(*) FROM activity_events WHERE event_type='GOAL_ACHIEVED' AND local_date BETWEEN ? AND ? AND reversed_by_event_id IS NULL", from, to) ?: 0
    return JSONObject().apply {
        put("period_start", from); put("period_end", to)
        put("active_days", counts.size); put("qualifying_actions", counts.values.sum())
        put("journal_entries", entries.size); put("journal_words", entries.sum())
        put("tasks_completed", tasksCompleted); put("habits_completed", habitDone); put("routines_completed", routinesDone)
        put("voluntary_prayers", ps.sunnahCompleted); put("prayers_on_time", ps.onTime); put("prayers_late", ps.late); put("prayers_missed", ps.missed)
        put("qada_made_up", ps.qada); put("jumuah", ps.jumuahCount); put("goals_achieved", goals)
        put("heatmap", JSONObject(counts as Map<*, *>))
    }
}

fun Repository.review(periodType: String, start: String): Review? = db.queryOne("SELECT * FROM reviews WHERE period_type = ? AND period_start_local_date = ?", periodType, start) { c ->
    Review(c.str("id"), c.str("period_type"), c.str("period_start_local_date"), c.str("period_end_local_date"), c.str("metrics_snapshot_json"), c.str("reflection_json"), c.str("status"), c.lng("created_at_utc"), c.lng("updated_at_utc"))
}
fun Repository.reviews(): List<Review> = db.query("SELECT * FROM reviews ORDER BY period_start_local_date DESC") { c -> Review(c.str("id"), c.str("period_type"), c.str("period_start_local_date"), c.str("period_end_local_date"), c.str("metrics_snapshot_json"), c.str("reflection_json"), c.str("status"), c.lng("created_at_utc"), c.lng("updated_at_utc")) }

/** Creates (or returns existing) review with metrics frozen at creation time. */
fun Repository.ensureReview(period: ReviewPeriod): Review {
    review(period.type, period.start)?.let { return it }
    val metrics = computePeriodMetrics(period.start, period.end).toString()
    val id = D.uuid(); val now = D.now()
    db.insert("reviews", mapOf("id" to id, "period_type" to period.type, "period_start_local_date" to period.start, "period_end_local_date" to period.end, "metrics_snapshot_json" to metrics, "reflection_json" to JSONObject().apply { put("worked", ""); put("difficult", ""); put("change", ""); put("free", "") }.toString(), "status" to "DRAFT", "created_at_utc" to now, "updated_at_utc" to now))
    indexSearchRecord("REVIEW", id)
    return review(period.type, period.start)!!
}

fun Repository.saveReview(review: Review, worked: String, difficult: String, change: String, free: String, status: String): Review {
    val now = D.now(); val wasSaved = review.status == "SAVED"
    val reflection = JSONObject().apply { put("worked", worked.take(20_000)); put("difficult", difficult.take(20_000)); put("change", change.take(20_000)); put("free", free.take(20_000)) }.toString()
    db.transaction {
        db.update("reviews", "id = ?", arrayOf(review.id), mapOf("reflection_json" to reflection, "status" to status, "updated_at_utc" to now))
        if (status == "SAVED" && !wasSaved) logEvent("REVIEW_SAVED", "REVIEW", review.id, idempotencyKey = "review_saved:${review.id}:$now", localDate = review.periodEnd.let { D.today(loadSettings().rolloverMinutes) })
        indexSearchRecord("REVIEW", review.id)
    }
    return review.copy(reflectionJson = reflection, status = status, updatedAt = now)
}

fun Repository.reviewReflection(review: Review): Map<String, String> = try {
    val o = JSONObject(review.reflectionJson)
    mapOf("worked" to o.optString("worked", ""), "difficult" to o.optString("difficult", ""), "change" to o.optString("change", ""), "free" to o.optString("free", ""))
} catch (_: Exception) { mapOf("worked" to "", "difficult" to "", "change" to "", "free" to "") }

fun Repository.categoryStats(from: String, to: String): List<CategoryStat> {
    val entries = (db.scalarLong("SELECT COUNT(*) FROM journal_entries WHERE local_date BETWEEN ? AND ? AND record_state='ACTIVE'", from, to) ?: 0).toInt()
    val words = (db.scalarLong("SELECT COALESCE(SUM(word_count),0) FROM journal_entries WHERE local_date BETWEEN ? AND ? AND record_state='ACTIVE'", from, to) ?: 0).toInt()
    val tasksDone = (db.scalarLong("SELECT COUNT(*) FROM tasks WHERE status='COMPLETED' AND completed_at_utc BETWEEN ? AND ?", D.startOfDay(D.parse(from)), D.endOfDay(D.parse(to))) ?: 0).toInt()
    val tasksOpen = (db.scalarLong("SELECT COUNT(*) FROM tasks WHERE status IN ('TODO','IN_PROGRESS') AND due_local_date BETWEEN ? AND ? AND record_state='ACTIVE'", from, to) ?: 0).toInt()
    val habitDone = (db.scalarLong("SELECT COUNT(*) FROM habit_occurrences WHERE outcome='COMPLETED' AND scheduled_local_date BETWEEN ? AND ?", from, to) ?: 0).toInt()
    val routines = (db.scalarLong("SELECT COUNT(*) FROM routine_completions WHERE scheduled_local_date BETWEEN ? AND ?", from, to) ?: 0).toInt()
    val ps = prayerStats(from, to)
    val goals = (db.scalarLong("SELECT COUNT(*) FROM goals WHERE record_state='ACTIVE' AND lifecycle_state='ACHIEVED' AND achieved_at_utc BETWEEN ? AND ?", D.startOfDay(D.parse(from)), D.endOfDay(D.parse(to))) ?: 0).toInt()
    return listOf(
        CategoryStat("Journal entries", entries, "entries"), CategoryStat("Words written", words, "words"),
        CategoryStat("Tasks completed", tasksDone, "tasks"), CategoryStat("Tasks due (open)", tasksOpen, "tasks"),
        CategoryStat("Habits completed", habitDone, "occurrences"), CategoryStat("Routines completed", routines, "sessions"),
        CategoryStat("Goals achieved", goals, "goals"), CategoryStat("Prayers on time", ps.onTime, "prayers"), CategoryStat("Prayers late", ps.late, "prayers"),
        CategoryStat("Prayers missed", ps.missed, "prayers"), CategoryStat("Qada made up", ps.qada, "records"), CategoryStat("Sunnah / voluntary completed", ps.sunnahCompleted, "prayers"),
    )
}

/** 90-day normalised heatmap levels per category (A.9.2), falling back to absolute under 14 active days. */
fun Repository.normalisedHeatLevels(today: LocalDate = LocalDate.now()): Map<String, Map<String, Int>> {
    val from = today.minusDays(89).toString(); val to = today.toString()
    val categories = mapOf(
        "JOURNAL" to listOf("JOURNAL_ENTRY_SAVED", "FRAGMENT_CREATED"), "TASKS" to listOf("TASK_COMPLETED"),
        "HABITS" to listOf("HABIT_OCCURRENCE_COMPLETED", "ROUTINE_COMPLETED"), "SPIRITUAL" to listOf("VOLUNTARY_PRAYER_RECORDED")
    )
    val out = HashMap<String, Map<String, Int>>()
    categories.forEach { (cat, types) ->
        val placeholders = types.joinToString(",") { "?" }
        val rows = db.query("SELECT local_date, COUNT(DISTINCT event_type || '|' || source_id) AS n FROM activity_events WHERE reversed_by_event_id IS NULL AND event_type IN ($placeholders) AND local_date BETWEEN ? AND ? GROUP BY local_date", *(types.toTypedArray()), from, to) { it.str("local_date") to it.intg("n") }.toMap()
        val nonzero = rows.values.filter { it > 0 }.sorted()
        val p90 = if (nonzero.size < 14) 4.0 else maxOf(4.0, nonzero[(nonzero.size * 0.9).toInt().coerceAtMost(nonzero.size - 1)].toDouble())
        out[cat] = rows.mapValues { (_, c) -> when { c <= 0 -> 0; c <= 0.25 * p90 -> 1; c <= 0.5 * p90 -> 2; c <= 0.75 * p90 -> 3; else -> 4 } }
    }
    return out
}
