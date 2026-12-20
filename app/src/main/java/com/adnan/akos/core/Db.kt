package com.adnan.akos.core

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File

class NewerSchemaException : Exception("This data was created by a newer version of Raad. Update the app to continue.")

/** Encrypted SQLCipher database. All access goes through this thin typed helper. */
private val DB_SCHEMA = listOf(
    "CREATE TABLE IF NOT EXISTS app_settings(key TEXT PRIMARY KEY, value_json TEXT NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS schema_metadata(key TEXT PRIMARY KEY, value TEXT NOT NULL)",
    "CREATE TABLE IF NOT EXISTS journal_entry_types(id TEXT PRIMARY KEY, name TEXT NOT NULL, icon_key TEXT NOT NULL DEFAULT 'book-open', sort_order INTEGER NOT NULL DEFAULT 0, is_system INTEGER NOT NULL DEFAULT 0, system_key TEXT UNIQUE, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS journal_collections(id TEXT PRIMARY KEY, name TEXT NOT NULL, description TEXT, colour_key TEXT NOT NULL DEFAULT 'orange', is_hidden INTEGER NOT NULL DEFAULT 0, sort_order INTEGER NOT NULL DEFAULT 0, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS tags(id TEXT PRIMARY KEY, name TEXT NOT NULL, normalised_name TEXT NOT NULL UNIQUE, colour_key TEXT NOT NULL DEFAULT 'orange', record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS moods(id TEXT PRIMARY KEY, label TEXT NOT NULL, icon_key TEXT NOT NULL DEFAULT 'sun', sort_order INTEGER NOT NULL DEFAULT 0, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS templates(id TEXT PRIMARY KEY, name TEXT NOT NULL, description TEXT, entry_type_id TEXT, body TEXT NOT NULL, is_system INTEGER NOT NULL DEFAULT 0, system_key TEXT UNIQUE, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS writing_prompts(id TEXT PRIMARY KEY, text TEXT NOT NULL, category TEXT NOT NULL, locale TEXT NOT NULL DEFAULT 'en', is_system INTEGER NOT NULL DEFAULT 0, system_key TEXT UNIQUE, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS journal_entries(id TEXT PRIMARY KEY, title TEXT NOT NULL DEFAULT '', body TEXT NOT NULL DEFAULT '', body_document_json TEXT NOT NULL DEFAULT '{}', plain_text_search TEXT NOT NULL DEFAULT '', entry_type_id TEXT NOT NULL, collection_id TEXT, mood_id TEXT, is_private INTEGER NOT NULL DEFAULT 0, is_pinned INTEGER NOT NULL DEFAULT 0, is_favourite INTEGER NOT NULL DEFAULT 0, location_label TEXT, location_latitude REAL, location_longitude REAL, local_date TEXT NOT NULL, timezone_id TEXT NOT NULL, rollover_minutes INTEGER NOT NULL DEFAULT 0, published_at_utc INTEGER, version_number INTEGER NOT NULL DEFAULT 1, word_count INTEGER NOT NULL DEFAULT 0, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, record_state TEXT NOT NULL DEFAULT 'ACTIVE', archived_at_utc INTEGER, trashed_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS fragments(id TEXT PRIMARY KEY, title TEXT, body TEXT NOT NULL, body_document_json TEXT NOT NULL DEFAULT '{}', plain_text_search TEXT NOT NULL DEFAULT '', is_favourite INTEGER NOT NULL DEFAULT 0, collection_id TEXT, local_date TEXT NOT NULL, timezone_id TEXT NOT NULL, rollover_minutes INTEGER NOT NULL DEFAULT 0, timestamp_overridden INTEGER NOT NULL DEFAULT 0, converted_entry_id TEXT, version_number INTEGER NOT NULL DEFAULT 1, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, record_state TEXT NOT NULL DEFAULT 'ACTIVE', archived_at_utc INTEGER, trashed_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS record_tags(record_type TEXT NOT NULL, record_id TEXT NOT NULL, tag_id TEXT NOT NULL, PRIMARY KEY(record_type, record_id, tag_id))",
    "CREATE TABLE IF NOT EXISTS journal_versions(id TEXT PRIMARY KEY, entry_id TEXT NOT NULL, version_number INTEGER NOT NULL, body TEXT NOT NULL, title_snapshot TEXT NOT NULL DEFAULT '', word_count INTEGER NOT NULL DEFAULT 0, saved_at_utc INTEGER NOT NULL, change_origin TEXT NOT NULL DEFAULT 'SAVE', UNIQUE(entry_id, version_number))",
    "CREATE TABLE IF NOT EXISTS fragment_versions(id TEXT PRIMARY KEY, fragment_id TEXT NOT NULL, version_number INTEGER NOT NULL, body TEXT NOT NULL, saved_at_utc INTEGER NOT NULL, change_origin TEXT NOT NULL DEFAULT 'SAVE', UNIQUE(fragment_id, version_number))",
    "CREATE TABLE IF NOT EXISTS drafts(id TEXT PRIMARY KEY, draft_type TEXT NOT NULL, target_record_id TEXT, title TEXT NOT NULL DEFAULT '', body TEXT NOT NULL DEFAULT '', is_private INTEGER NOT NULL DEFAULT 0, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS attachments(id TEXT PRIMARY KEY, parent_record_type TEXT NOT NULL, parent_record_id TEXT NOT NULL, relative_path TEXT NOT NULL, display_name TEXT NOT NULL, description TEXT, mime_type TEXT NOT NULL, byte_size INTEGER NOT NULL, sha256 TEXT NOT NULL, is_original_kept INTEGER NOT NULL DEFAULT 0, created_at_utc INTEGER NOT NULL, record_state TEXT NOT NULL DEFAULT 'ACTIVE', trashed_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS projects(id TEXT PRIMARY KEY, name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', icon_key TEXT NOT NULL DEFAULT 'folder', status TEXT NOT NULL DEFAULT 'ACTIVE', colour_key TEXT NOT NULL DEFAULT 'orange', start_local_date TEXT, target_local_date TEXT, completed_at_utc INTEGER, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, record_state TEXT NOT NULL DEFAULT 'ACTIVE', archived_at_utc INTEGER, trashed_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS tasks(id TEXT PRIMARY KEY, parent_task_id TEXT, project_id TEXT, title TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', status TEXT NOT NULL DEFAULT 'TODO', priority TEXT NOT NULL DEFAULT 'NORMAL', start_local_date TEXT, due_local_date TEXT, due_time TEXT, due_at_utc INTEGER, recurrence_type TEXT, recurrence_config TEXT NOT NULL DEFAULT '{}', source_rule_id TEXT, occurrence_local_date TEXT, occurrence_slot INTEGER, is_pinned INTEGER NOT NULL DEFAULT 0, pinned_sort_order INTEGER, sort_order INTEGER NOT NULL DEFAULT 0, depth INTEGER NOT NULL DEFAULT 0, completed_at_utc INTEGER, completed_from TEXT, cancelled_at_utc INTEGER, reminder_at_utc INTEGER, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, record_state TEXT NOT NULL DEFAULT 'ACTIVE', archived_at_utc INTEGER, trashed_at_utc INTEGER)",
    "CREATE UNIQUE INDEX IF NOT EXISTS idx_task_occurrence ON tasks(source_rule_id, occurrence_local_date, occurrence_slot) WHERE source_rule_id IS NOT NULL",
    "CREATE TABLE IF NOT EXISTS task_categories(id TEXT PRIMARY KEY, name TEXT NOT NULL, colour_key TEXT NOT NULL DEFAULT 'orange', icon_key TEXT NOT NULL DEFAULT 'tag', sort_order INTEGER NOT NULL DEFAULT 0, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS task_category_links(task_id TEXT NOT NULL, category_id TEXT NOT NULL, PRIMARY KEY(task_id, category_id))",
    "CREATE TABLE IF NOT EXISTS saved_filters(id TEXT PRIMARY KEY, name TEXT NOT NULL, filter_type TEXT NOT NULL DEFAULT 'TASK', filter_config_json TEXT NOT NULL DEFAULT '{}', sort_config_json TEXT NOT NULL DEFAULT 'due', group_config_json TEXT NOT NULL DEFAULT 'none', is_pinned INTEGER NOT NULL DEFAULT 0, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS habits(id TEXT PRIMARY KEY, name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', icon_key TEXT NOT NULL DEFAULT 'repeat', lifecycle_state TEXT NOT NULL DEFAULT 'ACTIVE', streak_eligible INTEGER NOT NULL DEFAULT 1, start_local_date TEXT NOT NULL, end_local_date TEXT, current_version_id TEXT NOT NULL, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, record_state TEXT NOT NULL DEFAULT 'ACTIVE', archived_at_utc INTEGER, trashed_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS habit_versions(id TEXT PRIMARY KEY, habit_id TEXT NOT NULL, version_number INTEGER NOT NULL, effective_from_local_date TEXT NOT NULL, frequency_type TEXT NOT NULL, frequency_config_json TEXT NOT NULL DEFAULT '{}', measurement_type TEXT NOT NULL DEFAULT 'BOOLEAN', target_value REAL, unit_label TEXT, created_at_utc INTEGER NOT NULL, UNIQUE(habit_id, version_number))",
    "CREATE TABLE IF NOT EXISTS habit_occurrences(id TEXT PRIMARY KEY, habit_id TEXT NOT NULL, habit_version_id TEXT NOT NULL, scheduled_local_date TEXT NOT NULL, occurrence_slot INTEGER NOT NULL DEFAULT 0, timezone_id TEXT NOT NULL, outcome TEXT NOT NULL, value_total REAL, unit_label_snapshot TEXT, completed_at_utc INTEGER, origin TEXT NOT NULL DEFAULT 'APP', origin_id TEXT, is_backfilled INTEGER NOT NULL DEFAULT 0, idempotency_key TEXT NOT NULL UNIQUE, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, UNIQUE(habit_id, scheduled_local_date, occurrence_slot))",
    "CREATE TABLE IF NOT EXISTS habit_increments(id TEXT PRIMARY KEY, occurrence_id TEXT NOT NULL, value REAL NOT NULL, recorded_at_utc INTEGER NOT NULL, origin TEXT NOT NULL DEFAULT 'APP', origin_id TEXT, idempotency_key TEXT NOT NULL UNIQUE, voided_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS lifecycle_periods(id TEXT PRIMARY KEY, owner_type TEXT NOT NULL, owner_id TEXT NOT NULL, state TEXT NOT NULL, start_local_date TEXT NOT NULL, end_local_date TEXT, created_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS lifecycle_events(id TEXT PRIMARY KEY, owner_type TEXT NOT NULL, owner_id TEXT NOT NULL, from_state TEXT, to_state TEXT NOT NULL, occurred_at_utc INTEGER NOT NULL, note TEXT)",
    "CREATE TABLE IF NOT EXISTS routines(id TEXT PRIMARY KEY, name TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', schedule_config_json TEXT NOT NULL DEFAULT '{}', estimated_duration_minutes INTEGER, lifecycle_state TEXT NOT NULL DEFAULT 'ACTIVE', streak_eligible INTEGER NOT NULL DEFAULT 1, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, record_state TEXT NOT NULL DEFAULT 'ACTIVE', archived_at_utc INTEGER, trashed_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS routine_steps(id TEXT PRIMARY KEY, routine_id TEXT NOT NULL, title TEXT NOT NULL, sort_order INTEGER NOT NULL DEFAULT 0, linked_record_type TEXT, linked_record_id TEXT, also_record_habit INTEGER NOT NULL DEFAULT 0)",
    "CREATE TABLE IF NOT EXISTS routine_sessions(id TEXT PRIMARY KEY, routine_id TEXT NOT NULL, scheduled_local_date TEXT NOT NULL, state TEXT NOT NULL DEFAULT 'NOT_STARTED', started_at_utc INTEGER, ended_at_utc INTEGER, current_step_id TEXT, paused_total_ms INTEGER NOT NULL DEFAULT 0, running_since_elapsed_ms INTEGER, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS routine_session_steps(id TEXT PRIMARY KEY, session_id TEXT NOT NULL, routine_step_id TEXT NOT NULL, state TEXT NOT NULL DEFAULT 'PENDING', completed_at_utc INTEGER, linked_habit_occurrence_id TEXT, origin_id TEXT)",
    "CREATE TABLE IF NOT EXISTS routine_completions(id TEXT PRIMARY KEY, routine_id TEXT NOT NULL, session_id TEXT, scheduled_local_date TEXT NOT NULL, completed_at_utc INTEGER NOT NULL, origin TEXT NOT NULL DEFAULT 'APP', idempotency_key TEXT NOT NULL UNIQUE, UNIQUE(routine_id, scheduled_local_date))",
    "CREATE TABLE IF NOT EXISTS goals(id TEXT PRIMARY KEY, title TEXT NOT NULL, description TEXT NOT NULL DEFAULT '', category TEXT, lifecycle_state TEXT NOT NULL DEFAULT 'DRAFT', progress_type TEXT NOT NULL DEFAULT 'CHECKLIST', target_value REAL, current_value REAL, unit_label TEXT, recurring_target_json TEXT, start_local_date TEXT, target_local_date TEXT, achieved_at_utc INTEGER, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, record_state TEXT NOT NULL DEFAULT 'ACTIVE', archived_at_utc INTEGER, trashed_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS goal_milestones(id TEXT PRIMARY KEY, goal_id TEXT NOT NULL, title TEXT NOT NULL, target_value REAL, due_local_date TEXT, completed_at_utc INTEGER, sort_order INTEGER NOT NULL DEFAULT 0)",
    "CREATE TABLE IF NOT EXISTS goal_progress_log(id TEXT PRIMARY KEY, goal_id TEXT NOT NULL, local_date TEXT NOT NULL, delta REAL NOT NULL, value_after REAL, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, UNIQUE(goal_id, local_date))",
    "CREATE TABLE IF NOT EXISTS recurrence_rules(id TEXT PRIMARY KEY, owner_type TEXT NOT NULL, rule_type TEXT NOT NULL, rule_config_json TEXT NOT NULL DEFAULT '{}', start_local_date TEXT NOT NULL, end_local_date TEXT, local_time TEXT, timezone_id TEXT NOT NULL, anchor_type TEXT NOT NULL DEFAULT 'DUE_DATE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS recurrence_occurrence_log(id TEXT PRIMARY KEY, rule_id TEXT NOT NULL, occurrence_local_date TEXT NOT NULL, occurrence_slot INTEGER NOT NULL DEFAULT 0, outcome TEXT NOT NULL, task_id TEXT, logged_at_utc INTEGER NOT NULL, UNIQUE(rule_id, occurrence_local_date, occurrence_slot))",
    "CREATE TABLE IF NOT EXISTS location_profiles(id TEXT PRIMARY KEY, name TEXT NOT NULL, source TEXT NOT NULL DEFAULT 'CITY_DB', city_db_id TEXT, latitude REAL NOT NULL, longitude REAL NOT NULL, elevation_m REAL, timezone_id TEXT NOT NULL, is_active INTEGER NOT NULL DEFAULT 0, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS prayer_settings(id TEXT PRIMARY KEY, active_location_profile_id TEXT, method_id TEXT NOT NULL DEFAULT 'MWL', method_parameters_json TEXT NOT NULL DEFAULT '{}', asr_factor INTEGER NOT NULL DEFAULT 1, high_latitude_rule TEXT NOT NULL DEFAULT 'MIDDLE_OF_THE_NIGHT', isha_end_rule TEXT NOT NULL DEFAULT 'FAJR', minute_offsets_json TEXT NOT NULL DEFAULT '{}', hijri_offset_days INTEGER NOT NULL DEFAULT 0, prayer_streak_rule TEXT NOT NULL DEFAULT 'ON_TIME_OR_LATE', precise_alerts_enabled INTEGER NOT NULL DEFAULT 1, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS prayer_notification_config(prayer_type TEXT PRIMARY KEY, at_time_enabled INTEGER NOT NULL DEFAULT 1, pre_enabled INTEGER NOT NULL DEFAULT 1, pre_offset_minutes INTEGER NOT NULL DEFAULT 15, post_enabled INTEGER NOT NULL DEFAULT 0, post_offset_minutes INTEGER NOT NULL DEFAULT 30, countdown_enabled INTEGER NOT NULL DEFAULT 0, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS prayer_time_cache(id TEXT PRIMARY KEY, local_date TEXT NOT NULL, location_profile_id TEXT NOT NULL, latitude_snapshot REAL NOT NULL, longitude_snapshot REAL NOT NULL, elevation_m_snapshot REAL, timezone_id TEXT NOT NULL, utc_offset_seconds INTEGER NOT NULL, method_id TEXT NOT NULL, method_parameters_json TEXT NOT NULL, asr_factor INTEGER NOT NULL, high_latitude_rule TEXT NOT NULL, isha_end_rule TEXT NOT NULL, minute_offsets_json TEXT NOT NULL, engine_name TEXT NOT NULL, engine_version TEXT NOT NULL, configuration_hash TEXT NOT NULL, calculated_at_utc INTEGER NOT NULL, times_utc_json TEXT NOT NULL, windows_utc_json TEXT NOT NULL, UNIQUE(local_date, location_profile_id, configuration_hash))",
    "CREATE TABLE IF NOT EXISTS prayer_records(id TEXT PRIMARY KEY, prayer_day_local_date TEXT NOT NULL, prayer_type TEXT NOT NULL, timezone_id TEXT NOT NULL, timetable_snapshot_id TEXT, status TEXT NOT NULL, not_applicable_reason TEXT, actual_time_utc INTEGER, actual_local_datetime TEXT, actual_time_timezone_id TEXT, is_manual_exception INTEGER NOT NULL DEFAULT 0, status_override_reason TEXT, notes_document_json TEXT, qasr INTEGER NOT NULL DEFAULT 0, combined_with_prayer_record_id TEXT, combination_type TEXT, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, UNIQUE(prayer_day_local_date, prayer_type))",
    "CREATE TABLE IF NOT EXISTS prayer_record_history(id TEXT PRIMARY KEY, prayer_record_id TEXT, prayer_day_local_date TEXT NOT NULL, prayer_type TEXT NOT NULL, change_type TEXT NOT NULL, before_json TEXT, after_json TEXT, changed_at_utc INTEGER NOT NULL, changed_via TEXT NOT NULL DEFAULT 'APP')",
    "CREATE TABLE IF NOT EXISTS qada_records(id TEXT PRIMARY KEY, original_prayer_record_id TEXT NOT NULL, made_up_at_utc INTEGER NOT NULL, local_date TEXT NOT NULL, timezone_id TEXT NOT NULL, actual_time_utc INTEGER, note_document_json TEXT, removed_at_utc INTEGER, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS sunnah_prayer_types(id TEXT PRIMARY KEY, system_key TEXT UNIQUE, name TEXT NOT NULL, category TEXT NOT NULL DEFAULT 'SUNNAH', anchor TEXT NOT NULL, rakah_target INTEGER, is_enabled INTEGER NOT NULL DEFAULT 1, counts_toward_streak INTEGER NOT NULL DEFAULT 1, is_system INTEGER NOT NULL DEFAULT 0, sort_order INTEGER NOT NULL DEFAULT 0, notes TEXT, record_state TEXT NOT NULL DEFAULT 'ACTIVE', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS voluntary_prayer_records(id TEXT PRIMARY KEY, type_id TEXT NOT NULL, prayer_day_local_date TEXT NOT NULL, timezone_id TEXT NOT NULL, sequence INTEGER NOT NULL DEFAULT 0, state TEXT NOT NULL, rakahs_performed INTEGER, performed_at_utc INTEGER, note_document_json TEXT, timetable_snapshot_id TEXT, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, UNIQUE(type_id, prayer_day_local_date, sequence))",
    "CREATE TABLE IF NOT EXISTS jumuah_records(id TEXT PRIMARY KEY, prayer_day_local_date TEXT NOT NULL UNIQUE, timezone_id TEXT NOT NULL, performed_at_utc INTEGER, note_document_json TEXT, linked_dhuhr_prayer_record_id TEXT, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS activity_events(id TEXT PRIMARY KEY, event_type TEXT NOT NULL, source_type TEXT NOT NULL, source_id TEXT NOT NULL, occurred_at_utc INTEGER NOT NULL, local_date TEXT NOT NULL, timezone_id TEXT NOT NULL, rollover_minutes INTEGER NOT NULL DEFAULT 0, origin TEXT NOT NULL DEFAULT 'APP', origin_id TEXT, idempotency_key TEXT NOT NULL UNIQUE, previous_state_json TEXT, new_state_json TEXT, reversed_by_event_id TEXT)",
    "CREATE TABLE IF NOT EXISTS streak_cache(id TEXT PRIMARY KEY, streak_type TEXT NOT NULL, subject_type TEXT, subject_id TEXT, current_length INTEGER NOT NULL, longest_length INTEGER NOT NULL, total_qualifying_days INTEGER NOT NULL, computed_through_local_date TEXT NOT NULL, rule_hash TEXT NOT NULL, computed_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS personal_records_cache(id TEXT PRIMARY KEY, record_key TEXT NOT NULL, value REAL NOT NULL, achieved_local_date TEXT, subject_type TEXT, subject_id TEXT, computed_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS achievement_definitions(achievement_key TEXT PRIMARY KEY, name TEXT NOT NULL, description TEXT NOT NULL, icon_key TEXT NOT NULL, condition_type TEXT NOT NULL, condition_json TEXT NOT NULL DEFAULT '{}', sort_order INTEGER NOT NULL, is_system INTEGER NOT NULL DEFAULT 1)",
    "CREATE TABLE IF NOT EXISTS achievement_unlocks(id TEXT PRIMARY KEY, achievement_key TEXT NOT NULL UNIQUE, unlocked_at_utc INTEGER NOT NULL, unlocking_event_id TEXT, notified_at_utc INTEGER)",
    "CREATE TABLE IF NOT EXISTS reviews(id TEXT PRIMARY KEY, period_type TEXT NOT NULL, period_start_local_date TEXT NOT NULL, period_end_local_date TEXT NOT NULL, metrics_snapshot_json TEXT NOT NULL DEFAULT '{}', reflection_json TEXT NOT NULL DEFAULT '{}', status TEXT NOT NULL DEFAULT 'DRAFT', created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL, UNIQUE(period_type, period_start_local_date))",
    "CREATE TABLE IF NOT EXISTS record_links(id TEXT PRIMARY KEY, source_type TEXT NOT NULL, source_id TEXT NOT NULL, target_type TEXT NOT NULL, target_id TEXT NOT NULL, link_type TEXT NOT NULL DEFAULT 'RELATED_TO', note TEXT, created_at_utc INTEGER NOT NULL, UNIQUE(source_type, source_id, target_type, target_id, link_type))",
    "CREATE TABLE IF NOT EXISTS reminders(id TEXT PRIMARY KEY, owner_type TEXT NOT NULL, owner_id TEXT, reminder_type TEXT NOT NULL, offset_seconds INTEGER, local_datetime TEXT, local_time TEXT, repeat_config_json TEXT, timezone_id TEXT NOT NULL, is_enabled INTEGER NOT NULL DEFAULT 1, default_snooze_minutes INTEGER, created_at_utc INTEGER NOT NULL, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS notification_events(id TEXT PRIMARY KEY, channel_id TEXT NOT NULL, event_type TEXT NOT NULL, title_private TEXT NOT NULL, body_private TEXT NOT NULL, title_generic TEXT NOT NULL, body_generic TEXT NOT NULL, created_at_utc INTEGER NOT NULL, read_at_utc INTEGER, action_taken TEXT, source_record_type TEXT, source_record_id TEXT)",
    "CREATE TABLE IF NOT EXISTS notification_preferences(id TEXT PRIMARY KEY, channel_id TEXT NOT NULL UNIQUE, is_enabled INTEGER NOT NULL DEFAULT 1, quiet_hours_json TEXT, sound_mode TEXT, vibration_mode TEXT, privacy_mode INTEGER NOT NULL DEFAULT 0, updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS trash_records(id TEXT PRIMARY KEY, record_type TEXT NOT NULL, record_id TEXT NOT NULL, trashed_at_utc INTEGER NOT NULL, purge_at_utc INTEGER NOT NULL, original_parent_id TEXT, snapshot_json TEXT)",
    "CREATE TABLE IF NOT EXISTS tombstones(id TEXT PRIMARY KEY, record_type TEXT NOT NULL, record_id TEXT NOT NULL, deleted_at_utc INTEGER NOT NULL, expires_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS dashboard_layout(section_key TEXT PRIMARY KEY, position INTEGER NOT NULL, is_visible INTEGER NOT NULL DEFAULT 1, density TEXT NOT NULL DEFAULT 'expanded', updated_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS recent_searches(id TEXT PRIMARY KEY, query TEXT NOT NULL, searched_at_utc INTEGER NOT NULL)",
    "CREATE TABLE IF NOT EXISTS diagnostic_events(id TEXT PRIMARY KEY, event_code TEXT NOT NULL, category TEXT NOT NULL, redacted_message TEXT NOT NULL, stack_hash TEXT, app_version TEXT NOT NULL, android_api INTEGER NOT NULL, created_at_utc INTEGER NOT NULL)",
)

private val DB_INDEXES = listOf(
    "CREATE INDEX IF NOT EXISTS idx_entries_date ON journal_entries(local_date)",
    "CREATE INDEX IF NOT EXISTS idx_entries_state ON journal_entries(record_state)",
    "CREATE INDEX IF NOT EXISTS idx_entries_type ON journal_entries(entry_type_id)",
    "CREATE INDEX IF NOT EXISTS idx_frag_state ON fragments(record_state)",
    "CREATE INDEX IF NOT EXISTS idx_tasks_status ON tasks(status)",
    "CREATE INDEX IF NOT EXISTS idx_tasks_due ON tasks(due_local_date)",
    "CREATE INDEX IF NOT EXISTS idx_tasks_parent ON tasks(parent_task_id)",
    "CREATE INDEX IF NOT EXISTS idx_tasks_project ON tasks(project_id)",
    "CREATE INDEX IF NOT EXISTS idx_tasks_state ON tasks(record_state)",
    "CREATE INDEX IF NOT EXISTS idx_habit_occ ON habit_occurrences(habit_id, scheduled_local_date)",
    "CREATE INDEX IF NOT EXISTS idx_events_date ON activity_events(local_date)",
    "CREATE INDEX IF NOT EXISTS idx_events_type ON activity_events(event_type, local_date)",
    "CREATE INDEX IF NOT EXISTS idx_events_source ON activity_events(source_id)",
    "CREATE INDEX IF NOT EXISTS idx_prayer_history ON prayer_record_history(prayer_day_local_date)",
    "CREATE INDEX IF NOT EXISTS idx_links_source ON record_links(source_type, source_id)",
    "CREATE INDEX IF NOT EXISTS idx_links_target ON record_links(target_type, target_id)",
    "CREATE INDEX IF NOT EXISTS idx_tags_record ON record_tags(record_id)",
    "CREATE INDEX IF NOT EXISTS idx_voluntary_day ON voluntary_prayer_records(prayer_day_local_date)",
    "CREATE INDEX IF NOT EXISTS idx_attachments_parent ON attachments(parent_record_id)",
)

class AKDatabase(private val ctx: Context, passphrase: String, dbFile: File = File(ctx.noBackupFilesDir, "akos.db")) {
    private val db: SQLiteDatabase
    var ftsAvailable = false
        private set
    val file: File = dbFile

    init {
        System.loadLibrary("sqlcipher")
        val existing = file.exists()
        db = try {
            SQLiteDatabase.openOrCreateDatabase(file, passphrase.toByteArray(Charsets.UTF_8), null, null, null)
        } catch (e: Exception) {
            throw IllegalStateException("Unable to open encrypted database", e)
        }
        try {
            if (existing) {
                val v = scalarLong("PRAGMA user_version") ?: 0L
                if (v > DB_VERSION) { db.close(); throw NewerSchemaException() }
            }
            // Some SQLCipher builds reject row-returning PRAGMAs through execSQL; apply each defensively.
            runCatching { db.execSQL("PRAGMA foreign_keys=ON") }
            runCatching { db.execSQL("PRAGMA secure_delete=ON") }
            runCatching { db.rawQuery("PRAGMA journal_mode=WAL", emptyArray<String>()).use { it.moveToFirst() } }
            runCatching { db.execSQL("PRAGMA synchronous=FULL") }
            createSchema()
        } catch (e: NewerSchemaException) { throw e }
    }

    fun close() { try { db.close() } catch (_: Exception) {} }
    fun raw(): SQLiteDatabase = db

    private fun createSchema() {
        db.beginTransaction()
        try {
            DB_SCHEMA.forEach { db.execSQL(it) }
            DB_INDEXES.forEach { db.execSQL(it) }
            try {
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS search_fts USING fts5(record_type UNINDEXED, record_id UNINDEXED, title, body, extra, tokenize='unicode61 remove_diacritics 2')")
                ftsAvailable = true
            } catch (_: Exception) { ftsAvailable = false }
            runCatching { db.execSQL("PRAGMA user_version=$DB_VERSION") }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    private fun rawQueryCompat(sql: String, args: Array<out Any?>): Cursor =
        if (args.isEmpty()) db.rawQuery(sql, emptyArray<String>()) else db.rawQuery(sql, *args)

    fun exec(sql: String, vararg args: Any?) { if (args.isEmpty()) db.execSQL(sql) else db.execSQL(sql, args) }

    fun <T> query(sql: String, vararg args: Any?, map: (Cursor) -> T): List<T> {
        val out = ArrayList<T>()
        val c = rawQueryCompat(sql, args)
        c.use { cur -> while (cur.moveToNext()) out.add(map(cur)) }
        return out
    }

    fun <T> queryOne(sql: String, vararg args: Any?, map: (Cursor) -> T): T? {
        val c = rawQueryCompat(sql, args)
        c.use { cur -> if (cur.moveToFirst()) return map(cur) }
        return null
    }

    fun scalarLong(sql: String, vararg args: Any?): Long? {
        val c = rawQueryCompat(sql, args)
        c.use { cur -> if (cur.moveToFirst() && !cur.isNull(0)) return cur.getLong(0) }
        return null
    }

    fun scalarString(sql: String, vararg args: Any?): String? {
        val c = rawQueryCompat(sql, args)
        c.use { cur -> if (cur.moveToFirst() && !cur.isNull(0)) return cur.getString(0) }
        return null
    }

    fun insert(table: String, values: Map<String, Any?>): Long {
        val cv = ContentValues()
        values.forEach { (k, v) -> put(cv, k, v) }
        return db.insert(table, null, cv)
    }

    fun insertOrReplace(table: String, values: Map<String, Any?>): Long {
        val cv = ContentValues()
        values.forEach { (k, v) -> put(cv, k, v) }
        return db.insertWithOnConflict(table, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun update(table: String, where: String, whereArgs: Array<String>, values: Map<String, Any?>): Int {
        val cv = ContentValues()
        values.forEach { (k, v) -> put(cv, k, v) }
        return db.update(table, cv, where, whereArgs)
    }

    fun delete(table: String, where: String, vararg whereArgs: String): Int = db.delete(table, where, whereArgs)

    private fun put(cv: ContentValues, k: String, v: Any?) {
        when (v) {
            null -> cv.putNull(k)
            is String -> cv.put(k, v)
            is Boolean -> cv.put(k, if (v) 1 else 0)
            is Int -> cv.put(k, v)
            is Long -> cv.put(k, v)
            is Double -> cv.put(k, v)
            is Float -> cv.put(k, v)
            else -> cv.put(k, v.toString())
        }
    }

    /** Runs a single SQLite transaction; rolls back on any failure. */
    fun <T> transaction(block: () -> T): T {
        db.beginTransaction()
        try {
            val r = block()
            db.setTransactionSuccessful()
            return r
        } finally { db.endTransaction() }
    }

    fun integrityCheck(): String {
        val c = db.rawQuery("PRAGMA integrity_check", emptyArray<String>())
        c.use { cur -> return if (cur.moveToFirst()) cur.getString(0) else "unknown" }
    }

    // GLOB matches the literal "_fts" substring (LIKE's underscore wildcard used to hide the "drafts" table too).
    fun allTableNames(): List<String> = query("SELECT name FROM sqlite_master WHERE type='table' AND name NOT GLOB 'sqlite_*' AND name NOT GLOB '*_fts*' ORDER BY name") { it.getString(0) }

    companion object { const val DB_VERSION = 1 }
}
