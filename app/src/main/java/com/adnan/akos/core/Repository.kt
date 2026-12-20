package com.adnan.akos.core

import android.content.Context
import android.database.Cursor
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

// ---------- Cursor helpers shared by repository extension files ----------
internal fun Cursor.str(c: String): String = getString(getColumnIndexOrThrow(c)) ?: ""
internal fun Cursor.strN(c: String): String? { val i = getColumnIndexOrThrow(c); return if (isNull(i)) null else getString(i) }
internal fun Cursor.lng(c: String): Long { val i = getColumnIndexOrThrow(c); return if (isNull(i)) 0L else getLong(i) }
internal fun Cursor.lngN(c: String): Long? { val i = getColumnIndexOrThrow(c); return if (isNull(i)) null else getLong(i) }
internal fun Cursor.dbl(c: String): Double { val i = getColumnIndexOrThrow(c); return if (isNull(i)) 0.0 else getDouble(i) }
internal fun Cursor.dblN(c: String): Double? { val i = getColumnIndexOrThrow(c); return if (isNull(i)) null else getDouble(i) }
internal fun Cursor.intg(c: String): Int { val i = getColumnIndexOrThrow(c); return if (isNull(i)) 0 else getInt(i) }
internal fun Cursor.boo(c: String): Boolean = intg(c) != 0

data class Streak(val current: Int, val longest: Int, val total: Int, val weekRate: Int, val label: String = "") {
    val summary: String get() = "Current $current · Longest $longest · $total days"
}
data class DashboardSection(val key: String, val position: Int, val visible: Boolean)
data class ArchiveItem(val id: String, val type: String, val title: String, val subtitle: String, val date: String, val isPrivate: Boolean = false)
data class CategoryStat(val label: String, val count: Int, val unit: String)
data class CalendarItem(val date: String, val type: String, val title: String, val subtitle: String, val id: String, val done: Boolean = false)
data class LinkView(val id: String, val otherType: String, val otherId: String, val otherTitle: String, val linkType: String, val outgoing: Boolean, val unavailable: Boolean = false)

class Repository(val db: AKDatabase, val ctx: Context, val dek: ByteArray) {
    val prayerEngine = AdhanPrayerEngine()
    val prayerService: PrayerService by lazy { PrayerService(this) }

    // ================= Settings =================
    fun loadSettings(): Settings {
        val raw = db.scalarString("SELECT value_json FROM app_settings WHERE key='settings'")
        return Settings.from(raw?.let { try { JSONObject(it) } catch (_: Exception) { null } })
    }
    fun saveSettings(s: Settings) {
        db.insertOrReplace("app_settings", mapOf("key" to "settings", "value_json" to s.json(), "updated_at_utc" to D.now()))
    }
    fun updateSettings(transform: (Settings) -> Settings): Settings {
        val s = transform(loadSettings()); saveSettings(s); return s
    }

    fun seedIfNeeded() {
        if (db.scalarString("SELECT value_json FROM app_settings WHERE key='seeded'") == "1") return
        val now = D.now()
        db.transaction {
            Content.DEFAULT_TYPES.forEachIndexed { i, (id, name, icon) ->
                db.insertOrReplace("journal_entry_types", mapOf("id" to id, "name" to name, "icon_key" to icon, "sort_order" to i, "is_system" to 1, "system_key" to "default_${i + 1}", "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
            }
            Content.TEMPLATES.forEach { t ->
                db.insertOrReplace("templates", mapOf("id" to t.id, "name" to t.name, "description" to t.description, "entry_type_id" to t.entryTypeId, "body" to t.body, "is_system" to 1, "system_key" to t.systemKey, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
            }
            Content.PROMPTS.forEachIndexed { i, (cat, text) ->
                db.insertOrReplace("writing_prompts", mapOf("id" to "pr_%03d".format(i), "text" to text, "category" to cat, "locale" to "en", "is_system" to 1, "system_key" to "prompt_%03d".format(i), "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
            }
            listOf("cat_personal" to "Personal", "cat_work" to "Work", "cat_study" to "Study", "cat_health" to "Health").forEachIndexed { i, (id, name) ->
                db.insertOrReplace("task_categories", mapOf("id" to id, "name" to name, "colour_key" to listOf("orange", "slate", "olive", "clay")[i], "icon_key" to "tag", "sort_order" to i, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
            }
            Content.SUNNAH_DEFAULTS.forEachIndexed { i, row ->
                val id = "sun_" + row[0]
                db.insertOrReplace("sunnah_prayer_types", mapOf("id" to id, "system_key" to row[0], "name" to row[1], "category" to row[2], "anchor" to row[3], "rakah_target" to row[4].toInt(), "is_enabled" to row[5].toInt(), "counts_toward_streak" to row[6].toInt(), "is_system" to 1, "sort_order" to i, "notes" to row[7], "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
            }
            val nairobi = Content.CITIES.first()
            val locId = D.uuid()
            db.insert("location_profiles", mapOf("id" to locId, "name" to "${nairobi.name}, ${nairobi.country}", "source" to "CITY_DB", "city_db_id" to "nairobi_ke", "latitude" to nairobi.lat, "longitude" to nairobi.lng, "elevation_m" to nairobi.elevation, "timezone_id" to nairobi.tz, "is_active" to 1, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
            db.insert("prayer_settings", mapOf("id" to "singleton", "active_location_profile_id" to locId, "method_id" to "MWL", "method_parameters_json" to "{}", "asr_factor" to 1, "high_latitude_rule" to "MIDDLE_OF_THE_NIGHT", "isha_end_rule" to "FAJR", "minute_offsets_json" to "{}", "hijri_offset_days" to 0, "prayer_streak_rule" to "ON_TIME_OR_LATE", "precise_alerts_enabled" to 1, "updated_at_utc" to now))
            AdhanPrayerEngine.PRAYERS.forEach { p ->
                db.insertOrReplace("prayer_notification_config", mapOf("prayer_type" to p, "at_time_enabled" to 0, "pre_enabled" to 0, "pre_offset_minutes" to 15, "post_enabled" to 0, "post_offset_minutes" to 30, "countdown_enabled" to 0, "updated_at_utc" to now))
            }
            Content.ACHIEVEMENTS.forEachIndexed { i, (key, name, desc) ->
                val icon = listOf("notebook-pen", "circle-check", "feather", "flame", "library-big", "folder", "repeat", "trophy", "sun", "shield-check", "book-open")[i]
                db.insertOrReplace("achievement_definitions", mapOf("achievement_key" to key, "name" to name, "description" to desc, "icon_key" to icon, "condition_type" to key, "condition_json" to "{}", "sort_order" to i, "is_system" to 1))
            }
            defaultSections().forEachIndexed { i, key ->
                db.insertOrReplace("dashboard_layout", mapOf("section_key" to key, "position" to i, "is_visible" to 1, "density" to "expanded", "updated_at_utc" to now))
            }
            listOf("prayer_reminders", "task_reminders", "habit_reminders", "routine_reminders", "journal_reminders", "review_reminders", "achievements", "general_updates", "backup_reminders").forEach { ch ->
                db.insertOrReplace("notification_preferences", mapOf("id" to D.uuid(), "channel_id" to ch, "is_enabled" to 1, "quiet_hours_json" to null, "sound_mode" to "default", "vibration_mode" to "default", "privacy_mode" to 0, "updated_at_utc" to now))
            }
            val s = Settings(defaultEntryTypeId = "type_daily")
            db.insertOrReplace("app_settings", mapOf("key" to "settings", "value_json" to s.json(), "updated_at_utc" to now))
            db.insertOrReplace("schema_metadata", mapOf("key" to "schema_version", "value" to AKDatabase.DB_VERSION.toString()))
            db.insertOrReplace("app_settings", mapOf("key" to "seeded", "value_json" to "1", "updated_at_utc" to now))
        }
    }

    fun logDiagnostic(code: String, category: String, message: String) {
        try {
            db.insert("diagnostic_events", mapOf("id" to D.uuid(), "event_code" to code, "category" to category, "redacted_message" to message.take(300), "stack_hash" to null, "app_version" to Content.APP_VERSION, "android_api" to android.os.Build.VERSION.SDK_INT, "created_at_utc" to D.now()))
            val cutoff = D.now() - 14L * 86_400_000L
            db.delete("diagnostic_events", "created_at_utc < ?", cutoff.toString())
        } catch (_: Exception) {}
    }
    fun diagnostics(): List<Pair<String, String>> = db.query("SELECT category || ' · ' || event_code AS c, redacted_message || ' · ' || created_at_utc AS m FROM diagnostic_events ORDER BY created_at_utc DESC LIMIT 200") { it.str("c") to it.str("m") }

    // ================= Dashboard =================
    fun defaultSections() = listOf("overview", "next_prayer", "prayer_summary", "priority_tasks", "habit_summary", "journal_shortcut", "streaks", "activity")
    fun dashboardSections(): List<DashboardSection> {
        val rows = db.query("SELECT section_key, position, is_visible FROM dashboard_layout ORDER BY position") { DashboardSection(it.str("section_key"), it.intg("position"), it.boo("is_visible")) }
        if (rows.isEmpty()) return defaultSections().mapIndexed { i, k -> DashboardSection(k, i, true) }
        return rows
    }
    fun saveDashboardSections(list: List<DashboardSection>) {
        db.transaction {
            list.forEachIndexed { i, s -> db.insertOrReplace("dashboard_layout", mapOf("section_key" to s.key, "position" to i, "is_visible" to if (s.visible) 1 else 0, "density" to "expanded", "updated_at_utc" to D.now())) }
        }
    }
    fun resetDashboardSections() { saveDashboardSections(defaultSections().mapIndexed { i, k -> DashboardSection(k, i, true) }) }

    // ================= Activity events & progress =================
    val qualifyingTypes = listOf("JOURNAL_ENTRY_SAVED", "FRAGMENT_CREATED", "TASK_COMPLETED", "HABIT_OCCURRENCE_COMPLETED", "ROUTINE_COMPLETED", "VOLUNTARY_PRAYER_RECORDED", "GOAL_ACHIEVED", "PROJECT_COMPLETED", "REVIEW_SAVED")

    fun logEvent(eventType: String, sourceType: String, sourceId: String, idempotencyKey: String? = null, origin: String = "APP", originId: String? = null, localDate: String? = null, occurredAt: Long = D.now(), previousJson: String? = null, newJson: String? = null): Boolean {
        val s = loadSettings()
        val roll = s.rolloverMinutes
        val date = localDate ?: D.logicalDate(LocalDateTime.now(), roll)
        val id = D.uuid()
        val key = idempotencyKey ?: "${eventType.lowercase()}:$sourceId:$id"
        val row = db.insert("activity_events", mapOf("id" to id, "event_type" to eventType, "source_type" to sourceType, "source_id" to sourceId, "occurred_at_utc" to occurredAt, "local_date" to date, "timezone_id" to s.rolloverMinutes.let { ZoneId.systemDefault().id }, "rollover_minutes" to roll, "origin" to origin, "origin_id" to originId, "idempotency_key" to key, "previous_state_json" to previousJson, "new_state_json" to newJson, "reversed_by_event_id" to null))
        if (row > 0) { evaluateAchievements() ; return true }
        return false
    }

    fun eventsBetween(from: String, to: String): List<ActivityEvent> = db.query("SELECT * FROM activity_events WHERE local_date BETWEEN ? AND ? ORDER BY occurred_at_utc DESC", from, to) { cursorEvent(it) }
    fun eventsOn(date: String): List<ActivityEvent> = db.query("SELECT * FROM activity_events WHERE local_date = ? ORDER BY occurred_at_utc DESC", date) { cursorEvent(it) }
    fun eventsForSource(sourceId: String): List<ActivityEvent> = db.query("SELECT * FROM activity_events WHERE source_id = ? ORDER BY occurred_at_utc DESC", sourceId) { cursorEvent(it) }
    private fun cursorEvent(c: Cursor) = ActivityEvent(c.str("id"), c.str("event_type"), c.str("source_type"), c.str("source_id"), c.lng("occurred_at_utc"), c.str("local_date"), c.str("timezone_id"), c.intg("rollover_minutes"), c.str("origin"), c.strN("origin_id"), c.str("idempotency_key"), c.strN("previous_state_json"), c.strN("new_state_json"), c.strN("reversed_by_event_id"))

    /** Unique qualifying actions per local day for the heatmap (obligatory prayers excluded). */
    fun activityCounts(from: String, to: String): Map<String, Int> {
        val placeholders = qualifyingTypes.joinToString(",") { "?" }
        val sql = "SELECT local_date, COUNT(DISTINCT event_type || '|' || source_id) AS n FROM activity_events WHERE reversed_by_event_id IS NULL AND local_date BETWEEN ? AND ? AND event_type IN ($placeholders) GROUP BY local_date"
        val args = arrayOfNulls<Any?>(2 + qualifyingTypes.size); args[0] = from; args[1] = to; qualifyingTypes.forEachIndexed { i, t -> args[i + 2] = t }
        return db.query(sql, *args) { it.str("local_date") to it.intg("n") }.toMap()
    }
    fun activityCategoriesOn(date: String): Map<String, Int> {
        val out = linkedMapOf("Journal" to 0, "Tasks" to 0, "Habits" to 0, "Spiritual" to 0)
        val placeholders = qualifyingTypes.joinToString(",") { "?" }
        db.query("SELECT DISTINCT event_type || '|' || source_id AS k, event_type FROM activity_events WHERE reversed_by_event_id IS NULL AND local_date = ? AND event_type IN ($placeholders)", date, *qualifyingTypes.toTypedArray()) { it.str("event_type") }.forEach { t ->
            when (t) {
                "JOURNAL_ENTRY_SAVED", "FRAGMENT_CREATED" -> out["Journal"] = (out["Journal"] ?: 0) + 1
                "TASK_COMPLETED" -> out["Tasks"] = (out["Tasks"] ?: 0) + 1
                "HABIT_OCCURRENCE_COMPLETED", "ROUTINE_COMPLETED" -> out["Habits"] = (out["Habits"] ?: 0) + 1
                "VOLUNTARY_PRAYER_RECORDED" -> out["Spiritual"] = (out["Spiritual"] ?: 0) + 1
            }
        }
        return out
    }
    fun heatLevel(count: Int): Int = when { count <= 0 -> 0; count == 1 -> 1; count <= 3 -> 2; count <= 6 -> 3; else -> 4 }

    // ----- streaks -----
    fun anyActivityDates(): Set<String> = db.query("SELECT DISTINCT local_date FROM activity_events") { it.str("local_date") }.toSet()

    private fun streakFromQualifying(qualifying: Set<String>, allowPause: Boolean, label: String, firstDate: String? = null, today: LocalDate = LocalDate.now()): Streak {
        if (qualifying.isEmpty()) return Streak(0, 0, 0, 0, label)
        val allDates = if (allowPause) anyActivityDates() else emptySet()
        val sorted = qualifying.sorted()
        val first = firstDate?.let { D.parse(it) } ?: D.parse(sorted.first())
        val end = today
        // longest
        var longest = 0; var run = 0
        var d = first
        var todayDate = today.toString()
        while (!d.isAfter(end)) {
            val iso = d.toString()
            when {
                iso in qualifying -> { run++; if (iso != todayDate) longest = maxOf(longest, run) }
                allowPause && iso !in allDates -> { /* paused unknown day */ }
                else -> run = 0
            }
            d = d.plusDays(1)
        }
        longest = maxOf(longest, run)
        // current: today may be incomplete/unknown without breaking; yesterday must qualify unless paused/skipped
        var cur = 0
        var x = if (today.toString() in qualifying) today else today.minusDays(1)
        var guard = 0
        while (!x.isBefore(first) && guard < 5000) {
            val iso = x.toString()
            when {
                iso in qualifying -> cur++
                allowPause && iso !in allDates -> { }
                else -> break
            }
            x = x.minusDays(1); guard++
        }
        // weekly completion rate: last 7 days
        val weekStart = today.minusDays(6)
        val weekCount = (0..6).count { weekStart.plusDays(it.toLong()).toString() in qualifying }
        return Streak(cur, maxOf(longest, cur), qualifying.size, (weekCount * 100 / 7), label)
    }

    fun journalStreak(today: LocalDate = LocalDate.now()): Streak {
        val s = loadSettings()
        val dates = db.query("SELECT DISTINCT local_date FROM activity_events WHERE reversed_by_event_id IS NULL AND event_type IN ('JOURNAL_ENTRY_SAVED','FRAGMENT_CREATED')") { it.str("local_date") }.toSet()
        return streakFromQualifying(dates, s.pauseStreaksWhenAway, "Journal", today = today)
    }
    fun taskStreak(today: LocalDate = LocalDate.now()): Streak {
        val s = loadSettings()
        val dates = db.query("SELECT DISTINCT local_date FROM activity_events WHERE reversed_by_event_id IS NULL AND event_type = 'TASK_COMPLETED' AND origin != 'BULK'") { it.str("local_date") }.toSet()
        return streakFromQualifying(dates, s.pauseStreaksWhenAway, "Tasks", today = today)
    }
    fun routineStreak(today: LocalDate = LocalDate.now()): Streak {
        val s = loadSettings()
        val dates = db.query("SELECT DISTINCT local_date FROM activity_events WHERE reversed_by_event_id IS NULL AND event_type = 'ROUTINE_COMPLETED'") { it.str("local_date") }.toSet()
        return streakFromQualifying(dates, s.pauseStreaksWhenAway, "Routines", today = today)
    }
    fun sunnahStreak(today: LocalDate = LocalDate.now()): Streak {
        val s = loadSettings()
        val dates = db.query("SELECT DISTINCT v.prayer_day_local_date AS d FROM voluntary_prayer_records v JOIN sunnah_prayer_types t ON t.id = v.type_id WHERE v.state='COMPLETED' AND t.counts_toward_streak=1") { it.str("d") }.toSet()
        return streakFromQualifying(dates, s.pauseStreaksWhenAway, "Sunnah", today = today)
    }

    /** Normative prayer consistency streak (A.9.4.4 / C.5). */
    fun prayerStreak(today: LocalDate = LocalDate.now()): Streak {
        val cfg = prayerConfig(); val s = loadSettings()
        val records = db.query("SELECT prayer_day_local_date, prayer_type, status FROM prayer_records") { Triple(it.str("prayer_day_local_date"), it.str("prayer_type"), it.str("status")) }
        val byDay = records.groupBy({ it.first }, { it.second to it.third })
        if (byDay.isEmpty()) return Streak(0, 0, 0, 0, "Prayer consistency")
        val first = D.parse(byDay.keys.min())
        fun eval(day: String): Int { // 1 qualifying, 0 failed, -1 unknown, -2 neutral
            val dayRecs = byDay[day].orEmpty().toMap()
            val applicable = AdhanPrayerEngine.PRAYERS.filter { dayRecs[it] !in setOf("EXCUSED", "NOT_APPLICABLE") }
            if (applicable.isEmpty()) return -2
            if (applicable.all { dayRecs[it] == "ON_TIME" || (cfg.streakRule == "ON_TIME_OR_LATE" && dayRecs[it] == "LATE") }) return 1
            if (applicable.any { dayRecs[it] == null }) return -1
            return 0
        }
        var longest = 0; var run = 0; var total = 0
        var d = first
        while (!d.isAfter(today)) {
            val ev = eval(d.toString()); if (ev == 1) { run++; total++; longest = maxOf(longest, run) } else if (ev == 0) run = 0
            d = d.plusDays(1)
        }
        var cur = 0
        var x = today
        if (eval(today.toString()) == -1) x = today.minusDays(1)
        var guard = 0
        while (!x.isBefore(first) && guard < 5000) {
            when (eval(x.toString())) {
                1 -> cur++
                -2 -> {}
                -1 -> { if (!s.pauseStreaksWhenAway) break }
                0 -> break
            }
            x = x.minusDays(1); guard++
        }
        val weekStart = today.minusDays(6)
        val weekEligible = (0..6).count { eval(weekStart.plusDays(it.toLong()).toString()) == 1 }
        return Streak(cur, maxOf(longest, cur), total, weekEligible * 100 / 7, "Prayer consistency")
    }

    // ================= Achievements & personal records =================
    fun evaluateAchievements() {
        try {
            val existing = db.query("SELECT achievement_key FROM achievement_unlocks") { it.str("achievement_key") }.toSet()
            fun eventCount(vararg types: String): Int = db.scalarLong("SELECT COUNT(*) FROM activity_events WHERE event_type IN (${types.joinToString(",") { "'$it'" }})")?.toInt() ?: 0
            fun firstEvent(type: String): ActivityEvent? = db.queryOne("SELECT * FROM activity_events WHERE event_type = ? ORDER BY occurred_at_utc LIMIT 1", type) { cursorEvent(it) }
            val activeDays = db.query("SELECT DISTINCT local_date FROM activity_events WHERE reversed_by_event_id IS NULL AND event_type IN (${qualifyingTypes.joinToString(",") { "'$it'" }})") { it.str("local_date") }.size
            val entries = db.scalarLong("SELECT COUNT(*) FROM journal_entries WHERE published_at_utc IS NOT NULL")?.toInt() ?: 0
            val js = journalStreak()
            val s = loadSettings()
            val checks = linkedMapOf(
                "first_journal_entry" to (eventCount("JOURNAL_ENTRY_SAVED") > 0),
                "first_task_completed" to (eventCount("TASK_COMPLETED") > 0),
                "seven_days_writing" to (js.longest >= 7),
                "thirty_active_days" to (activeDays >= 30),
                "hundred_entries" to (entries >= 100),
                "first_project_completed" to (eventCount("PROJECT_COMPLETED") > 0),
                "fifty_habits" to (eventCount("HABIT_OCCURRENCE_COMPLETED") > 0 && (db.scalarLong("SELECT COUNT(*) FROM habit_occurrences WHERE outcome='COMPLETED'") ?: 0) >= 50),
                "hundred_day_milestone" to (activeDays >= 100),
                "first_prayer_recorded" to ((db.scalarLong("SELECT COUNT(*) FROM prayer_records WHERE status IN ('ON_TIME','LATE')") ?: 0) > 0),
                "first_backup_verified" to (eventCount("BACKUP_VERIFIED") > 0),
                "first_review_written" to (eventCount("REVIEW_SAVED") > 0),
            )
            checks.forEach { (key, ok) ->
                if (ok && key !in existing) {
                    val ev = when (key) {
                        "first_journal_entry" -> firstEvent("JOURNAL_ENTRY_SAVED"); "first_task_completed" -> firstEvent("TASK_COMPLETED")
                        "seven_days_writing" -> db.queryOne("SELECT * FROM activity_events WHERE reversed_by_event_id IS NULL AND event_type IN ('JOURNAL_ENTRY_SAVED','FRAGMENT_CREATED') ORDER BY local_date DESC LIMIT 1") { cursorEvent(it) }
                        "first_project_completed" -> firstEvent("PROJECT_COMPLETED"); "first_prayer_recorded" -> firstEvent("OBLIGATORY_PRAYER_RECORDED")
                        "first_backup_verified" -> firstEvent("BACKUP_VERIFIED"); "first_review_written" -> firstEvent("REVIEW_SAVED"); else -> firstEvent("JOURNAL_ENTRY_SAVED")
                    }
                    val whenMs = when (key) { "thirty_active_days", "hundred_day_milestone", "hundred_entries", "fifty_habits" -> D.now(); else -> ev?.occurredAt ?: D.now() }
                    val row = db.insert("achievement_unlocks", mapOf("id" to D.uuid(), "achievement_key" to key, "unlocked_at_utc" to whenMs, "unlocking_event_id" to ev?.id, "notified_at_utc" to null))
                    if (row > 0 && s.achievementNotifications) {
                        val def = db.queryOne("SELECT name FROM achievement_definitions WHERE achievement_key = ?", key) { it.str("name") } ?: key
                        insertNotification("achievements", "ACHIEVEMENT", "Achievement unlocked: $def", "Open Raad to see your progress.", "Raad reminder", "Open Raad to view this reminder.", sourceType = "ACHIEVEMENT", sourceId = key, genericOnly = true)
                    }
                }
            }
        } catch (_: Exception) { /* achievements are derived; never block the action */ }
    }

    fun achievements(): List<Achievement> = db.query("SELECT d.*, u.unlocked_at_utc AS unlocked FROM achievement_definitions d LEFT JOIN achievement_unlocks u ON u.achievement_key = d.achievement_key ORDER BY d.sort_order") {
        Achievement(it.str("achievement_key"), it.str("name"), it.str("description"), it.str("icon_key"), it.intg("sort_order"), it.lngN("unlocked"))
    }

    fun personalRecords(): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        out += "Longest journal streak" to "${journalStreak().longest} days"
        out += "Longest prayer consistency" to "${prayerStreak().longest} days"
        val tasksWeek = db.query("SELECT local_date, COUNT(DISTINCT source_id) AS n FROM activity_events WHERE event_type='TASK_COMPLETED' AND reversed_by_event_id IS NULL GROUP BY substr(local_date,1,10)") { it.str("local_date") to it.intg("n") }
        // compute per ISO week
        val weekCounts = HashMap<String, Int>()
        val rawTasks = db.query("SELECT DISTINCT source_id, local_date FROM activity_events WHERE event_type='TASK_COMPLETED' AND reversed_by_event_id IS NULL") { it.str("source_id") to it.str("local_date") }
        rawTasks.groupBy { it.second }.forEach { (d, list) ->
            val ws = D.isoWeekStart(D.parse(d), loadSettings().weekStart).toString()
            weekCounts[ws] = (weekCounts[ws] ?: 0) + list.size
        }
        out += "Most tasks completed in a week" to "${weekCounts.values.maxOrNull() ?: 0}"
        val words = db.scalarLong("SELECT MAX(word_count) FROM journal_entries") ?: 0
        out += "Most words in an entry" to "$words"
        val habits = db.query("SELECT id FROM habits") { it.str("id") }
        val bestHabit = habits.maxOfOrNull { h -> getHabit(h)?.let { habitStreak(it).longest } ?: 0 } ?: 0
        out += "Longest habit streak" to "$bestHabit days"
        val totalDays = db.scalarLong("SELECT COUNT(DISTINCT local_date) FROM activity_events WHERE reversed_by_event_id IS NULL AND event_type IN (${qualifyingTypes.joinToString(",") { "'$it'" }})") ?: 0
        out += "Total active days" to "$totalDays"
        out += "Journal entries published" to "${db.scalarLong("SELECT COUNT(*) FROM journal_entries WHERE published_at_utc IS NOT NULL") ?: 0}"
        out += "Tasks completed" to "${db.scalarLong("SELECT COUNT(*) FROM tasks WHERE status='COMPLETED'") ?: 0}"
        out += "Prayer records performed" to "${db.scalarLong("SELECT COUNT(*) FROM prayer_records WHERE status IN ('ON_TIME','LATE')") ?: 0}"
        return out
    }

    // ================= Search =================
    fun addRecentSearch(q: String) {
        if (q.isBlank() || !loadSettings().recentSearchEnabled) return
        db.insertOrReplace("recent_searches", mapOf("id" to q.lowercase().take(200), "query" to q.take(200), "searched_at_utc" to D.now()))
        val old = db.query("SELECT id FROM recent_searches ORDER BY searched_at_utc DESC LIMIT -1 OFFSET 20") { it.str("id") }
        old.forEach { db.delete("recent_searches", "id = ?", it) }
    }
    fun recentSearches(): List<String> = db.query("SELECT query FROM recent_searches ORDER BY searched_at_utc DESC LIMIT 20") { it.str("query") }
    fun clearRecentSearches() { db.delete("recent_searches", "1=1") }

    /**
     * Local full-text search. Uses FTS5 (`search_fts MATCH`) when available and the index is in sync, joining matches
     * back to the source tables so archive/trash toggles, private entries and hidden collections follow the same rules
     * as before. Falls back to the SQL LIKE path when FTS5 is unavailable, the query has no searchable tokens, the FTS
     * query fails, or FTS returns nothing (so mid-word substrings and punctuation-only queries still match).
     */
    fun search(rawQuery: String, includeArchived: Boolean = false, includeTrash: Boolean = false, allowPrivate: Boolean = false, allowHidden: Boolean = false): List<SearchHit> {
        val q = rawQuery.trim().take(200)
        if (q.isEmpty()) return emptyList()
        if (db.ftsAvailable) {
            val ftsHits = try {
                if (ensureFtsReady()) searchWithFts(q, includeArchived, includeTrash, allowPrivate, allowHidden) else null
            } catch (_: Exception) { null }
            if (ftsHits != null && ftsHits.isNotEmpty()) return ftsHits
        }
        return searchWithLike(q, includeArchived, includeTrash, allowPrivate, allowHidden)
    }

    /** Fallback substring search over the canonical tables (also the safety net when FTS5 is unavailable or returns nothing). */
    private fun searchWithLike(q: String, includeArchived: Boolean, includeTrash: Boolean, allowPrivate: Boolean, allowHidden: Boolean): List<SearchHit> {
        val like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        val hits = ArrayList<SearchHit>()
        val stateClause = buildString {
            append(if (includeTrash) " AND x.record_state IN ('ACTIVE','ARCHIVED','TRASHED')" else if (includeArchived) " AND x.record_state IN ('ACTIVE','ARCHIVED')" else " AND x.record_state = 'ACTIVE'")
        }
        val hidden = if (allowHidden) emptySet() else allCollectionsForManagement().filter { it.isHidden }.map { it.id }.toSet()
        fun hiddenClause(alias: String): String = if (hidden.isEmpty()) "" else " AND ($alias.collection_id IS NULL OR $alias.collection_id NOT IN (${hidden.joinToString(",") { "'" + it.replace("'", "''") + "'" }}))"
        fun add(type: String, id: String, title: String, snippet: String, date: String?, priv: Boolean = false) { hits.add(SearchHit(type, id, if (priv) "Private entry" else title, if (priv) "Private entry" else snippet, date, priv)) }
        // entries
        val privClause = if (allowPrivate) "" else " AND x.is_private = 0"
        db.query("SELECT x.* FROM journal_entries x WHERE (x.title LIKE ? ESCAPE '\\' OR x.body LIKE ? ESCAPE '\\' OR EXISTS (SELECT 1 FROM record_tags rt JOIN tags t ON t.id=rt.tag_id WHERE rt.record_id=x.id AND t.name LIKE ? ESCAPE '\\')) $stateClause $privClause${hiddenClause("x")} ORDER BY x.updated_at_utc DESC LIMIT 40", like, like, like, map = { c ->
            add("Journal entry", c.str("id"), c.str("title").ifBlank { "Untitled" }, c.str("body").take(140), c.str("local_date"), c.boo("is_private"))
        })
        // fragments
        db.query("SELECT x.* FROM fragments x WHERE (x.title LIKE ? ESCAPE '\\' OR x.body LIKE ? ESCAPE '\\') $stateClause${hiddenClause("x")} ORDER BY x.updated_at_utc DESC LIMIT 30", like, like, map = { c -> add("Fragment", c.str("id"), c.str("title").ifBlank { c.str("body").lineSequence().firstOrNull()?.take(50) ?: "Fragment" }, c.str("body").take(140), c.str("local_date")) })
        db.query("SELECT x.* FROM tasks x WHERE (x.title LIKE ? ESCAPE '\\' OR x.description LIKE ? ESCAPE '\\') $stateClause ORDER BY x.updated_at_utc DESC LIMIT 30", like, like, map = { c -> add("Task", c.str("id"), c.str("title"), c.str("description").take(120), c.strN("due_local_date")) })
        db.query("SELECT x.* FROM projects x WHERE (x.name LIKE ? ESCAPE '\\' OR x.description LIKE ? ESCAPE '\\') $stateClause LIMIT 20", like, like, map = { c -> add("Project", c.str("id"), c.str("name"), c.str("description").take(120), c.strN("target_local_date")) })
        db.query("SELECT x.* FROM habits x WHERE (x.name LIKE ? ESCAPE '\\' OR x.description LIKE ? ESCAPE '\\') $stateClause LIMIT 20", like, like, map = { c -> add("Habit", c.str("id"), c.str("name"), c.str("description").take(120), c.str("start_local_date")) })
        db.query("SELECT x.* FROM routines x WHERE (x.name LIKE ? ESCAPE '\\' OR x.description LIKE ? ESCAPE '\\' OR EXISTS (SELECT 1 FROM routine_steps s WHERE s.routine_id = x.id AND s.title LIKE ? ESCAPE '\\')) $stateClause LIMIT 20", like, like, like, map = { c -> add("Routine", c.str("id"), c.str("name"), c.str("description").take(120), null) })
        db.query("SELECT x.* FROM goals x WHERE (x.title LIKE ? ESCAPE '\\' OR x.description LIKE ? ESCAPE '\\') $stateClause LIMIT 20", like, like, map = { c -> add("Goal", c.str("id"), c.str("title"), c.str("description").take(120), c.strN("target_local_date")) })
        db.query("SELECT x.* FROM prayer_records x WHERE x.notes_document_json LIKE ? ESCAPE '\\' LIMIT 20", like, map = { c -> add("Prayer note", c.str("id"), PrayerLabel.of(c.str("prayer_type")) + " · " + c.str("prayer_day_local_date"), c.str("notes_document_json").take(120), c.str("prayer_day_local_date")) })
        db.query("SELECT x.* FROM reviews x WHERE (x.reflection_json LIKE ? ESCAPE '\\') LIMIT 20", like, map = { c -> add("Review", c.str("id"), c.str("period_type").lowercase().replaceFirstChar { it.uppercase() } + " review · " + c.str("period_start_local_date"), c.str("reflection_json").take(120), c.str("period_start_local_date")) })
        db.query("SELECT x.* FROM attachments x WHERE (x.display_name LIKE ? ESCAPE '\\' OR x.description LIKE ? ESCAPE '\\') $stateClause LIMIT 20", like, like, map = { c -> add("Attachment", c.str("id"), c.str("display_name"), c.strN("description") ?: c.str("mime_type"), null) })
        return hits
    }
    /** Date/type metadata matches. Private entries stay masked unless [allowPrivate]; hidden-collection members stay excluded unless [allowHidden]. */
    fun searchByDate(date: String, includeArchived: Boolean = false, includeTrash: Boolean = false, allowPrivate: Boolean = false, allowHidden: Boolean = false): List<SearchHit> {
        val hits = ArrayList<SearchHit>()
        val state = if (includeTrash) "('ACTIVE','ARCHIVED','TRASHED')" else if (includeArchived) "('ACTIVE','ARCHIVED')" else "('ACTIVE')"
        val hidden = if (allowHidden) emptySet() else allCollectionsForManagement().filter { it.isHidden }.map { it.id }.toSet()
        val hiddenClause = if (hidden.isEmpty()) "" else " AND (collection_id IS NULL OR collection_id NOT IN (${hidden.joinToString(",") { "'" + it.replace("'", "''") + "'" }}))"
        db.query("SELECT id,title,body,local_date,is_private FROM journal_entries WHERE local_date = ? AND record_state IN $state$hiddenClause", date, map = { c ->
            val priv = c.boo("is_private"); val masked = priv && !allowPrivate
            hits.add(SearchHit("Journal entry", c.str("id"), if (masked) "Private entry" else c.str("title").ifBlank { "Untitled" }, if (masked) "Private entry" else "", date, priv))
        })
        db.query("SELECT id,title,body,local_date FROM fragments WHERE local_date = ? AND record_state IN $state$hiddenClause", date, map = { c -> hits.add(SearchHit("Fragment", c.str("id"), c.str("title").ifBlank { "Fragment" }, "", date)) })
        return hits
    }

    // ================= Notifications =================
    fun insertNotification(channelId: String, eventType: String, titlePrivate: String, bodyPrivate: String, titleGeneric: String = "Raad reminder", bodyGeneric: String = "Open Raad to view this reminder.", sourceType: String? = null, sourceId: String? = null, genericOnly: Boolean = false) {
        try {
            db.insert("notification_events", mapOf("id" to D.uuid(), "channel_id" to channelId, "event_type" to eventType, "title_private" to (if (genericOnly) titleGeneric else titlePrivate), "body_private" to (if (genericOnly) bodyGeneric else bodyPrivate), "title_generic" to titleGeneric, "body_generic" to bodyGeneric, "created_at_utc" to D.now(), "read_at_utc" to null, "action_taken" to null, "source_record_type" to sourceType, "source_record_id" to sourceId))
        } catch (_: Exception) {}
    }
    fun notificationEvents(): List<NotificationEvent> = db.query("SELECT * FROM notification_events ORDER BY created_at_utc DESC LIMIT 300") { c -> NotificationEvent(c.str("id"), c.str("channel_id"), c.str("event_type"), c.str("title_private"), c.str("body_private"), c.str("title_generic"), c.str("body_generic"), c.lng("created_at_utc"), c.lngN("read_at_utc"), c.strN("action_taken"), c.strN("source_record_type"), c.strN("source_record_id")) }
    fun unreadNotificationCount(): Int = (db.scalarLong("SELECT COUNT(*) FROM notification_events WHERE read_at_utc IS NULL") ?: 0L).toInt()
    fun markNotificationRead(id: String) { db.update("notification_events", "id = ?", arrayOf(id), mapOf("read_at_utc" to D.now())) }
    fun clearNotification(id: String) { db.delete("notification_events", "id = ?", id) }
    fun clearAllNotifications() { db.delete("notification_events", "1=1") }

    // ================= Links =================
    fun addLink(sourceType: String, sourceId: String, targetType: String, targetId: String, linkType: String = "RELATED_TO", note: String = "") {
        if (sourceId == targetId) return
        db.insertOrReplace("record_links", mapOf("id" to D.uuid(), "source_type" to sourceType, "source_id" to sourceId, "target_type" to targetType, "target_id" to targetId, "link_type" to linkType, "note" to note, "created_at_utc" to D.now()))
    }
    fun removeLink(id: String) { db.delete("record_links", "id = ?", id) }
    fun recordTitle(type: String, id: String): String? = when (type) {
        "JOURNAL_ENTRY" -> db.queryOne("SELECT title, is_private, record_state FROM journal_entries WHERE id = ?", id) { if (it.boo("is_private")) "Private entry" else it.str("title").ifBlank { "Untitled" } + if (it.str("record_state") == "TRASHED") " (in Trash)" else "" }
        "FRAGMENT" -> db.queryOne("SELECT title, body, record_state FROM fragments WHERE id = ?", id) { (it.str("title").ifBlank { it.str("body").take(40) }) + if (it.str("record_state") == "TRASHED") " (in Trash)" else "" }
        "TASK" -> db.queryOne("SELECT title, record_state FROM tasks WHERE id = ?", id) { it.str("title") + if (it.str("record_state") == "TRASHED") " (in Trash)" else "" }
        "PROJECT" -> db.queryOne("SELECT name, record_state FROM projects WHERE id = ?", id) { it.str("name") + if (it.str("record_state") == "TRASHED") " (in Trash)" else "" }
        "HABIT" -> db.queryOne("SELECT name, record_state FROM habits WHERE id = ?", id) { it.str("name") + if (it.str("record_state") == "TRASHED") " (in Trash)" else "" }
        "ROUTINE" -> db.queryOne("SELECT name, record_state FROM routines WHERE id = ?", id) { it.str("name") + if (it.str("record_state") == "TRASHED") " (in Trash)" else "" }
        "GOAL" -> db.queryOne("SELECT title, record_state FROM goals WHERE id = ?", id) { it.str("title") + if (it.str("record_state") == "TRASHED") " (in Trash)" else "" }
        "PRAYER_RECORD" -> db.queryOne("SELECT prayer_type, prayer_day_local_date FROM prayer_records WHERE id = ?", id) { PrayerLabel.of(it.str("prayer_type")) + " · " + it.str("prayer_day_local_date") }
        "REVIEW" -> db.queryOne("SELECT period_type, period_start_local_date FROM reviews WHERE id = ?", id) { it.str("period_type") + " review · " + it.str("period_start_local_date") }
        else -> null
    }
    fun linksFor(type: String, id: String): List<LinkView> {
        val out = ArrayList<LinkView>()
        db.query("SELECT * FROM record_links WHERE source_type = ? AND source_id = ? ORDER BY created_at_utc DESC", type, id, map = { c ->
            val tt = c.str("target_type"); val ti = c.str("target_id"); val title = recordTitle(tt, ti)
            out.add(LinkView(c.str("id"), tt, ti, title ?: "Unavailable record", c.str("link_type"), true, title == null))
        })
        db.query("SELECT * FROM record_links WHERE target_type = ? AND target_id = ? ORDER BY created_at_utc DESC", type, id, map = { c ->
            val st = c.str("source_type"); val si = c.str("source_id"); val title = recordTitle(st, si)
            out.add(LinkView(c.str("id"), st, si, title ?: "Unavailable record", c.str("link_type"), false, title == null))
        })
        return out
    }
    fun linkCandidates(query: String, excludeId: String): List<Triple<String, String, String>> {
        val out = ArrayList<Triple<String, String, String>>()
        val like = "%${query.replace("%", "\\%").replace("_", "\\_")}%"
        val hiddenCols = allCollectionsForManagement().filter { it.isHidden }.map { it.id }.toSet()
        val hiddenClause = if (hiddenCols.isEmpty()) "" else " AND (collection_id IS NULL OR collection_id NOT IN (${hiddenCols.joinToString(",") { "'" + it.replace("'", "''") + "'" }}))"
        db.query("SELECT id, title FROM journal_entries WHERE record_state='ACTIVE' AND is_private=0 AND title LIKE ? ESCAPE '\\' AND id != ?$hiddenClause LIMIT 10", like, excludeId) { out.add(Triple("JOURNAL_ENTRY", it.str("id"), it.str("title").ifBlank { "Untitled" })) }
        db.query("SELECT id, title FROM tasks WHERE record_state='ACTIVE' AND title LIKE ? ESCAPE '\\' AND id != ? LIMIT 10", like, excludeId) { out.add(Triple("TASK", it.str("id"), it.str("title"))) }
        db.query("SELECT id, title FROM goals WHERE record_state='ACTIVE' AND title LIKE ? ESCAPE '\\' AND id != ? LIMIT 10", like, excludeId) { out.add(Triple("GOAL", it.str("id"), it.str("title"))) }
        db.query("SELECT id, name FROM habits WHERE record_state='ACTIVE' AND name LIKE ? ESCAPE '\\' AND id != ? LIMIT 10", like, excludeId) { out.add(Triple("HABIT", it.str("id"), it.str("name"))) }
        db.query("SELECT id, name FROM routines WHERE record_state='ACTIVE' AND name LIKE ? ESCAPE '\\' AND id != ? LIMIT 10", like, excludeId) { out.add(Triple("ROUTINE", it.str("id"), it.str("name"))) }
        db.query("SELECT id, name FROM projects WHERE record_state='ACTIVE' AND name LIKE ? ESCAPE '\\' AND id != ? LIMIT 10", like, excludeId) { out.add(Triple("PROJECT", it.str("id"), it.str("name"))) }
        return out
    }

    // ================= Archive / Trash =================
    private val trashable = mapOf("JOURNAL_ENTRY" to "journal_entries", "FRAGMENT" to "fragments", "TASK" to "tasks", "PROJECT" to "projects", "HABIT" to "habits", "ROUTINE" to "routines", "GOAL" to "goals")
    fun displayTitle(type: String, id: String): String = recordTitle(type, id) ?: type

    fun moveToTrash(type: String, id: String, title: String) {
        val table = trashable[type] ?: return
        val s = loadSettings(); val now = D.now()
        val purge = now + s.trashRetentionDays * 86_400_000L
        db.transaction {
            db.update(table, "id = ?", arrayOf(id), mapOf("record_state" to "TRASHED", "trashed_at_utc" to now, "updated_at_utc" to now))
            if (type == "JOURNAL_ENTRY" || type == "FRAGMENT") db.update("attachments", "parent_record_id = ? AND parent_record_type = ?", arrayOf(id, if (type == "JOURNAL_ENTRY") "JOURNAL_ENTRY" else "FRAGMENT"), mapOf("record_state" to "TRASHED", "trashed_at_utc" to now))
            db.insertOrReplace("trash_records", mapOf("id" to D.uuid(), "record_type" to type, "record_id" to id, "trashed_at_utc" to now, "purge_at_utc" to purge, "original_parent_id" to null, "snapshot_json" to JSONObject().put("title", title).toString()))
        }
    }
    fun trashItems(): List<TrashItem> = db.query("SELECT t.id, t.record_type, t.record_id, t.trashed_at_utc, t.purge_at_utc, t.snapshot_json FROM trash_records t ORDER BY t.trashed_at_utc DESC") { c ->
        val title = try { JSONObject(c.str("snapshot_json")).optString("title", "") } catch (_: Exception) { "" }
        TrashItem(c.str("id"), c.str("record_type"), c.str("record_id"), title.ifBlank { displayTitle(c.str("record_type"), c.str("record_id")) }, c.lng("trashed_at_utc"), c.lng("purge_at_utc"))
    }
    fun restoreTrash(type: String, id: String) {
        val table = trashable[type] ?: return
        val now = D.now()
        db.transaction {
            db.update(table, "id = ?", arrayOf(id), mapOf("record_state" to "ACTIVE", "trashed_at_utc" to null, "updated_at_utc" to now))
            if (type == "JOURNAL_ENTRY" || type == "FRAGMENT") db.update("attachments", "parent_record_id = ? AND parent_record_type = ?", arrayOf(id, if (type == "JOURNAL_ENTRY") "JOURNAL_ENTRY" else "FRAGMENT"), mapOf("record_state" to "ACTIVE", "trashed_at_utc" to null))
            db.delete("trash_records", "record_type = ? AND record_id = ?", type, id)
        }
    }
    fun purgeExpiredTrash() {
        val now = D.now()
        db.query("SELECT record_type, record_id FROM trash_records WHERE purge_at_utc <= ?", now) { it.str("record_type") to it.str("record_id") }.forEach { (t, id) -> deletePermanently(t, id) }
        // Tombstones keep a deleted record's UUID reserved for merge safety; they expire after their retention window.
        runCatching { db.delete("tombstones", "expires_at_utc <= ?", now.toString()) }
    }
    fun deletePermanently(type: String, id: String) {
        val table = trashable[type] ?: return
        val now = D.now()
        db.transaction {
            when (type) {
                "JOURNAL_ENTRY" -> { db.delete("journal_versions", "entry_id = ?", id); deleteAttachmentRows("JOURNAL_ENTRY", id); deleteSearchIndex("JOURNAL_ENTRY", id) }
                "FRAGMENT" -> { db.delete("fragment_versions", "fragment_id = ?", id); deleteSearchIndex("FRAGMENT", id) }
                "TASK" -> {
                    db.delete("task_category_links", "task_id = ?", id)
                    val childIds = db.query("SELECT id FROM tasks WHERE parent_task_id = ?", id) { it.str("id") }
                    db.delete("tasks", "parent_task_id = ?", id)
                    childIds.forEach { deleteSearchIndex("TASK", it) }
                    deleteSearchIndex("TASK", id)
                }
                "PROJECT" -> {
                    val linkedTaskIds = db.query("SELECT id FROM tasks WHERE project_id = ?", id) { it.str("id") }
                    db.update("tasks", "project_id = ?", arrayOf(id), mapOf("project_id" to null))
                    deleteSearchIndex("PROJECT", id)
                    linkedTaskIds.forEach { indexSearchRecord("TASK", it) }
                }
                "HABIT" -> { db.delete("habit_increments", "occurrence_id IN (SELECT id FROM habit_occurrences WHERE habit_id = ?)", id); db.delete("habit_occurrences", "habit_id = ?", id); db.delete("habit_versions", "habit_id = ?", id); db.delete("lifecycle_periods", "owner_id = ?", id); deleteSearchIndex("HABIT", id) }
                "ROUTINE" -> { db.delete("routine_session_steps", "session_id IN (SELECT id FROM routine_sessions WHERE routine_id = ?)", id); db.delete("routine_sessions", "routine_id = ?", id); db.delete("routine_steps", "routine_id = ?", id); db.delete("routine_completions", "routine_id = ?", id); deleteSearchIndex("ROUTINE", id) }
                "GOAL" -> { db.delete("goal_milestones", "goal_id = ?", id); db.delete("goal_progress_log", "goal_id = ?", id); db.delete("lifecycle_events", "owner_id = ?", id); deleteSearchIndex("GOAL", id) }
            }
            db.delete("record_tags", "record_id = ?", id)
            db.delete(table, "id = ?", id)
            db.delete("trash_records", "record_type = ? AND record_id = ?", type, id)
            db.insertOrReplace("tombstones", mapOf("id" to D.uuid(), "record_type" to type, "record_id" to id, "deleted_at_utc" to now, "expires_at_utc" to now + 365L * 86_400_000L))
        }
    }
    fun emptyTrash() { trashItems().forEach { deletePermanently(it.recordType, it.recordId) } }

    fun archiveRecord(type: String, id: String, title: String) {
        val table = trashable[type] ?: return
        db.update(table, "id = ?", arrayOf(id), mapOf("record_state" to "ARCHIVED", "archived_at_utc" to D.now(), "updated_at_utc" to D.now()))
    }
    fun unarchiveRecord(type: String, id: String) {
        val table = trashable[type] ?: return
        db.update(table, "id = ?", arrayOf(id), mapOf("record_state" to "ACTIVE", "archived_at_utc" to null, "updated_at_utc" to D.now()))
    }
    fun archivedRecords(allowHidden: Boolean = false, allowPrivate: Boolean = false): List<ArchiveItem> {
        val out = ArrayList<ArchiveItem>()
        val hidden = if (allowHidden) emptySet() else allCollectionsForManagement().filter { it.isHidden }.map { it.id }.toSet()
        val hiddenClause = if (hidden.isEmpty()) "" else " AND (collection_id IS NULL OR collection_id NOT IN (${hidden.joinToString(",") { "'" + it.replace("'", "''") + "'" }}))"
        db.query("SELECT id, title, local_date, is_private FROM journal_entries WHERE record_state='ARCHIVED'$hiddenClause ORDER BY archived_at_utc DESC", map = { c -> val priv = c.boo("is_private"); out.add(ArchiveItem(c.str("id"), "JOURNAL_ENTRY", if (priv && !allowPrivate) "Private entry" else c.str("title").ifBlank { "Untitled" }, "Journal entry", c.str("local_date"), priv)) })
        db.query("SELECT id, title, body, local_date FROM fragments WHERE record_state='ARCHIVED'$hiddenClause ORDER BY archived_at_utc DESC", map = { c -> out.add(ArchiveItem(c.str("id"), "FRAGMENT", c.str("title").ifBlank { c.str("body").take(40) }, "Fragment", c.str("local_date"))) })
        db.query("SELECT id, title, due_local_date FROM tasks WHERE record_state='ARCHIVED' ORDER BY archived_at_utc DESC", map = { c -> out.add(ArchiveItem(c.str("id"), "TASK", c.str("title"), "Task", c.strN("due_local_date") ?: "")) })
        db.query("SELECT id, name, target_local_date FROM projects WHERE record_state='ARCHIVED' ORDER BY archived_at_utc DESC", map = { c -> out.add(ArchiveItem(c.str("id"), "PROJECT", c.str("name"), "Project", c.strN("target_local_date") ?: "")) })
        db.query("SELECT id, name, start_local_date FROM habits WHERE record_state='ARCHIVED' ORDER BY archived_at_utc DESC", map = { c -> out.add(ArchiveItem(c.str("id"), "HABIT", c.str("name"), "Habit", c.str("start_local_date"))) })
        db.query("SELECT id, name FROM routines WHERE record_state='ARCHIVED' ORDER BY archived_at_utc DESC", map = { c -> out.add(ArchiveItem(c.str("id"), "ROUTINE", c.str("name"), "Routine", "")) })
        db.query("SELECT id, title, target_local_date FROM goals WHERE record_state='ARCHIVED' ORDER BY archived_at_utc DESC", map = { c -> out.add(ArchiveItem(c.str("id"), "GOAL", c.str("title"), "Goal", c.strN("target_local_date") ?: "")) })
        return out
    }
    fun onThisDay(today: LocalDate = LocalDate.now(), allowPrivate: Boolean = false): List<ArchiveItem> {
        val md = today.toString().substring(5)
        val out = ArrayList<ArchiveItem>()
        val pc = if (allowPrivate) "" else " AND is_private = 0"
        val hidden = allCollectionsForManagement().filter { it.isHidden }.map { it.id }.toSet()
        val hiddenClause = if (hidden.isEmpty()) "" else " AND (collection_id IS NULL OR collection_id NOT IN (${hidden.joinToString(",") { "'" + it.replace("'", "''") + "'" }}))"
        db.query("SELECT id, title, local_date, is_private, record_state FROM journal_entries WHERE substr(local_date,6,5) = ? AND substr(local_date,1,4) < ? $pc$hiddenClause ORDER BY local_date DESC", md, today.year.toString(), map = { c -> out.add(ArchiveItem(c.str("id"), "JOURNAL_ENTRY", if (c.boo("is_private") && !allowPrivate) "Private entry" else c.str("title").ifBlank { "Untitled" }, "Journal entry", c.str("local_date"), c.boo("is_private"))) })
        db.query("SELECT id, title, body, local_date FROM fragments WHERE substr(local_date,6,5) = ? AND substr(local_date,1,4) < ?$hiddenClause ORDER BY local_date DESC", md, today.year.toString(), map = { c -> out.add(ArchiveItem(c.str("id"), "FRAGMENT", c.str("title").ifBlank { c.str("body").take(40) }, "Fragment", c.str("local_date"))) })
        db.query("SELECT id, name, completed_at_utc FROM projects WHERE status='COMPLETED' AND completed_at_utc IS NOT NULL", map = { c -> if (D.dateOf(c.lng("completed_at_utc")).substring(5) == md && D.dateOf(c.lng("completed_at_utc")).take(4) < today.year.toString()) out.add(ArchiveItem(c.str("id"), "PROJECT", c.str("name"), "Project completed", D.dateOf(c.lng("completed_at_utc")))) })
        db.query("SELECT id, title, target_local_date FROM goals WHERE lifecycle_state='ACHIEVED'", map = { c -> val d = c.strN("target_local_date") ?: ""; if (d.length >= 10 && d.substring(5) == md && d.take(4) < today.year.toString()) out.add(ArchiveItem(c.str("id"), "GOAL", c.str("title"), "Goal", d)) })
        db.query("SELECT id, period_type, period_start_local_date, status FROM reviews WHERE status='SAVED'", map = { c -> val d = c.str("period_start_local_date"); if (d.substring(5) == md && d.take(4) < today.year.toString()) out.add(ArchiveItem(c.str("id"), "REVIEW", c.str("period_type") + " review", "Review", d)) })
        return out.sortedByDescending { it.date }
    }

    // ================= Raw table export / import (used by BackupManager) =================
    fun dumpTables(excludeDraft: Boolean = false): JSONObject {
        val root = JSONObject()
        db.allTableNames().filter { !it.startsWith("search_fts") && !it.endsWith("_fts") && !it.startsWith("sqlite_") }.forEach { table ->
            if (excludeDraft && table == "drafts") return@forEach
            val arr = JSONArray()
            db.query("SELECT * FROM \"$table\"") { c ->
                val o = JSONObject()
                for (i in 0 until c.columnCount) {
                    val name = c.getColumnName(i)
                    when (c.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> o.put(name, JSONObject.NULL)
                        Cursor.FIELD_TYPE_INTEGER -> o.put(name, c.getLong(i))
                        Cursor.FIELD_TYPE_FLOAT -> o.put(name, c.getDouble(i))
                        Cursor.FIELD_TYPE_BLOB -> o.put(name, JSONObject().put("__blob__", Base64.encodeToString(c.getBlob(i), Base64.NO_WRAP)))
                        else -> o.put(name, c.getString(i))
                    }
                }
                arr.put(o)
                true
            }
            root.put(table, arr)
        }
        return root
    }

    fun clearAllTables() {
        db.transaction {
            db.allTableNames().filter { !it.endsWith("_fts") && !it.startsWith("sqlite_") && !it.startsWith("search_fts") }.forEach { t -> try { db.exec("DELETE FROM \"$t\"") } catch (_: Exception) {} }
            if (db.ftsAvailable) try { db.exec("DELETE FROM search_fts") } catch (_: Exception) {}
        }
    }

    /** Inserts a raw row. mode: IGNORE, REPLACE. Returns 1 inserted, 0 ignored, -1 error. */
    fun insertRawRow(table: String, o: JSONObject, mode: String = "IGNORE"): Int {
        return try {
            val cv = android.content.ContentValues()
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next(); val v = o.get(k)
                when {
                    v == JSONObject.NULL -> cv.putNull(k)
                    v is JSONObject && v.has("__blob__") -> cv.put(k, Base64.decode(v.getString("__blob__"), Base64.NO_WRAP))
                    v is Number -> cv.put(k, v.toDouble())
                    else -> cv.put(k, v.toString())
                }
            }
            // Store integers as longs so INTEGER affinity is preserved cleanly.
            val it2 = o.keys()
            while (it2.hasNext()) { val k = it2.next(); val v = o.get(k); if (v is Int || v is Long) cv.put(k, o.getLong(k)) }
            val conflict = if (mode == "REPLACE") net.zetetic.database.sqlcipher.SQLiteDatabase.CONFLICT_REPLACE else net.zetetic.database.sqlcipher.SQLiteDatabase.CONFLICT_IGNORE
            val r = db.raw().insertWithOnConflict("\"$table\"", null, cv, conflict)
            if (r == -1L) 0 else 1
        } catch (e: Exception) { -1 }
    }

    fun tableRowCounts(): Map<String, Int> = db.allTableNames().filter { !it.endsWith("_fts") && !it.startsWith("sqlite_") && !it.startsWith("search_fts") }.associateWith { t -> (db.scalarLong("SELECT COUNT(*) FROM \"$t\"") ?: 0L).toInt() }
    /** Rebuilds `search_fts` from every searchable source table (see FtsSearch.kt). Also called after restore and merge. */
    fun rebuildFts() { ftsRebuildAll() }
    fun deleteSearchIndex(type: String, id: String) { if (!db.ftsAvailable) return; try { db.exec("DELETE FROM search_fts WHERE record_type = ? AND record_id = ?", type, id) } catch (_: Exception) {} }
    fun deleteAttachmentRows(parentType: String, parentId: String) {
        db.query("SELECT id, relative_path FROM attachments WHERE parent_record_type = ? AND parent_record_id = ?", parentType, parentId) { it.str("id") to it.str("relative_path") }.forEach { (attId, rel) ->
            deleteSearchIndex("ATTACHMENT", attId)
            try { java.io.File(ctx.filesDir, rel).delete() } catch (_: Exception) {}
        }
        db.delete("attachments", "parent_record_type = ? AND parent_record_id = ?", parentType, parentId)
    }
    fun storageUsageBytes(): Long {
        var total = 0L
        fun walk(f: java.io.File) { if (f.isFile) total += f.length() else f.listFiles()?.forEach { walk(it) } }
        walk(ctx.filesDir); walk(ctx.noBackupFilesDir)
        return total
    }
}

object PrayerLabel {
    fun of(type: String): String = AdhanPrayerEngine.label(type)
}
