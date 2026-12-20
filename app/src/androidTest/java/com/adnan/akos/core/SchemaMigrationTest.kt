package com.adnan.akos.core

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Instrumentation tests for the encrypted SQLCipher schema: fresh creation, required columns,
 * schema version, persistence across close/reopen, recreation of dropped tables by
 * CREATE TABLE IF NOT EXISTS and rejection of databases from a newer schema version.
 *
 * Uses an isolated temporary database file under the target app's cache directory.
 */
@RunWith(AndroidJUnit4::class)
class SchemaMigrationTest {
    private lateinit var ctx: Context
    private lateinit var dbFile: File
    private val passphrase = "test-passphrase"

    @Before fun setUp() {
        ctx = InstrumentationRegistry.getInstrumentation().targetContext
        dbFile = File(ctx.cacheDir, "akos_schema_migration_${System.nanoTime()}.db")
        deleteDbFiles()
    }

    @After fun tearDown() {
        deleteDbFiles()
    }

    private fun deleteDbFiles() {
        try { dbFile.delete() } catch (_: Exception) {}
        for (suffix in listOf("-wal", "-shm", "-journal")) {
            try { File(dbFile.path + suffix).delete() } catch (_: Exception) {}
        }
    }

    private fun columns(db: AKDatabase, table: String): Set<String> =
        db.query("PRAGMA table_info(\"$table\")") { it.getString(1) }.toSet()

    private val goalProgressLogColumns = setOf("id", "goal_id", "local_date", "delta", "value_after", "created_at_utc", "updated_at_utc")

    @Test fun freshDatabaseCreatesExpectedSchemaAtCurrentVersion() {
        val db = AKDatabase(ctx, passphrase, dbFile)
        try {
            assertTrue("database file should exist at the injected path", dbFile.exists())
            assertEquals(dbFile.absolutePath, db.file.absolutePath)
            assertEquals("ok", db.integrityCheck())

            // Report whether FTS5 is usable on this device/SQLCipher build without failing when it is not.
            println("SchemaMigrationTest: ftsAvailable=${db.ftsAvailable}")
            if (db.ftsAvailable) {
                val fts = db.scalarLong("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='search_fts'") ?: 0L
                assertEquals("ftsAvailable is true so search_fts must exist", 1L, fts)
            }

            // All schema tables, including the newer feature tables, exist.
            val tables = db.allTableNames().toSet()
            val expectedTables = listOf(
                "app_settings", "schema_metadata",
                "journal_entry_types", "journal_collections", "tags", "moods", "templates", "writing_prompts",
                "journal_entries", "fragments", "record_tags", "journal_versions", "fragment_versions",
                "drafts", "attachments", "projects", "tasks", "task_categories", "task_category_links", "saved_filters",
                "habits", "habit_versions", "habit_occurrences", "habit_increments",
                "lifecycle_periods", "lifecycle_events",
                "routines", "routine_steps", "routine_sessions", "routine_session_steps", "routine_completions",
                "goals", "goal_milestones", "goal_progress_log",
                "recurrence_rules", "recurrence_occurrence_log",
                "location_profiles", "prayer_settings", "prayer_notification_config", "prayer_time_cache",
                "prayer_records", "prayer_record_history", "qada_records",
                "sunnah_prayer_types", "voluntary_prayer_records", "jumuah_records",
                "activity_events", "streak_cache", "personal_records_cache",
                "achievement_definitions", "achievement_unlocks", "reviews", "record_links",
                "reminders", "notification_events", "notification_preferences",
                "trash_records", "tombstones", "dashboard_layout", "recent_searches", "diagnostic_events",
            )
            for (table in expectedTables) assertTrue("missing table: $table", table in tables)

            // Required indexes exist.
            val indexes = db.query("SELECT name FROM sqlite_master WHERE type='index' AND name NOT LIKE 'sqlite_%'") { it.getString(0) }.toSet()
            for (index in listOf("idx_task_occurrence", "idx_entries_date", "idx_tasks_due", "idx_habit_occ", "idx_attachments_parent", "idx_links_source")) {
                assertTrue("missing index: $index", index in indexes)
            }

            // Schema version.
            assertEquals(AKDatabase.DB_VERSION.toLong(), db.scalarLong("PRAGMA user_version") ?: -1L)

            // Column checks for core tables and newer tables.
            val goalColumns = columns(db, "goals")
            assertTrue(
                "goals columns were $goalColumns",
                goalColumns.containsAll(setOf(
                    "id", "title", "description", "category", "lifecycle_state", "progress_type",
                    "target_value", "current_value", "unit_label", "recurring_target_json",
                    "start_local_date", "target_local_date", "achieved_at_utc",
                    "created_at_utc", "updated_at_utc", "record_state", "archived_at_utc", "trashed_at_utc",
                )),
            )
            assertEquals(goalProgressLogColumns, columns(db, "goal_progress_log"))
            assertEquals(
                setOf("id", "goal_id", "title", "target_value", "due_local_date", "completed_at_utc", "sort_order"),
                columns(db, "goal_milestones"),
            )
            assertEquals(
                setOf("id", "draft_type", "target_record_id", "title", "body", "is_private", "updated_at_utc"),
                columns(db, "drafts"),
            )
            assertEquals(
                setOf(
                    "id", "original_prayer_record_id", "made_up_at_utc", "local_date", "timezone_id",
                    "actual_time_utc", "note_document_json", "removed_at_utc", "created_at_utc", "updated_at_utc",
                ),
                columns(db, "qada_records"),
            )
            assertTrue(
                columns(db, "reminders").containsAll(setOf(
                    "id", "owner_type", "owner_id", "reminder_type", "offset_seconds", "local_datetime",
                    "local_time", "repeat_config_json", "timezone_id", "is_enabled", "default_snooze_minutes",
                    "created_at_utc", "updated_at_utc",
                )),
            )
            assertTrue(
                columns(db, "saved_filters").containsAll(setOf(
                    "id", "name", "filter_type", "filter_config_json", "sort_config_json", "group_config_json",
                    "is_pinned", "record_state", "created_at_utc", "updated_at_utc",
                )),
            )
            assertTrue(
                columns(db, "tasks").containsAll(setOf(
                    "id", "title", "status", "priority", "due_local_date", "due_at_utc", "recurrence_type",
                    "recurrence_config", "source_rule_id", "occurrence_local_date", "occurrence_slot", "reminder_at_utc",
                    "created_at_utc", "updated_at_utc", "record_state",
                )),
            )
            assertTrue(
                columns(db, "prayer_records").containsAll(setOf(
                    "id", "prayer_day_local_date", "prayer_type", "timezone_id", "status", "actual_time_utc",
                    "qasr", "combined_with_prayer_record_id", "combination_type", "notes_document_json",
                    "created_at_utc", "updated_at_utc",
                )),
            )
            assertTrue(
                columns(db, "attachments").containsAll(setOf(
                    "id", "parent_record_type", "parent_record_id", "relative_path", "display_name", "mime_type",
                    "byte_size", "sha256", "created_at_utc", "record_state",
                )),
            )
        } finally {
            db.close()
        }
    }

    @Test fun reopenPersistsDataAndRecreatesDroppedTable() {
        val now = 1_790_000_000_000L
        val first = AKDatabase(ctx, passphrase, dbFile)
        try {
            first.insertOrReplace("app_settings", mapOf("key" to "settings", "value_json" to "{\"theme\":\"dark\"}", "updated_at_utc" to now))
            first.insert("tags", mapOf("id" to "tag-1", "name" to "Test", "normalised_name" to "test", "colour_key" to "orange", "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
            first.insert("goals", mapOf("id" to "goal-1", "title" to "Read", "recurring_target_json" to "{\"mode\":\"WEEKLY\"}", "created_at_utc" to now, "updated_at_utc" to now))
            first.insert("goal_progress_log", mapOf("id" to "log-1", "goal_id" to "goal-1", "local_date" to "2026-12-20", "delta" to 1.0, "value_after" to 1.0, "created_at_utc" to now, "updated_at_utc" to now))
            assertTrue("goal_progress_log" in first.allTableNames())
            assertEquals(1L, first.scalarLong("SELECT COUNT(*) FROM goal_progress_log"))

            // Simulate a database that predates the goal_progress_log table (or any IF NOT EXISTS table).
            first.exec("DROP TABLE goal_progress_log")
            assertFalse("goal_progress_log" in first.allTableNames())
            assertEquals(AKDatabase.DB_VERSION.toLong(), first.scalarLong("PRAGMA user_version") ?: -1L)
        } finally {
            first.close()
        }

        // Reopen the same encrypted file: schema creation must restore the dropped table.
        val second = AKDatabase(ctx, passphrase, dbFile)
        try {
            assertTrue("goal_progress_log must be recreated by CREATE TABLE IF NOT EXISTS", "goal_progress_log" in second.allTableNames())
            assertEquals(goalProgressLogColumns, columns(second, "goal_progress_log"))
            assertEquals(AKDatabase.DB_VERSION.toLong(), second.scalarLong("PRAGMA user_version") ?: -1L)
            assertEquals("ok", second.integrityCheck())

            // Previously committed data persists across close/reopen and the ENUM/JSON columns survive intact.
            assertEquals("{\"theme\":\"dark\"}", second.scalarString("SELECT value_json FROM app_settings WHERE key = ?", "settings"))
            assertEquals("Test", second.scalarString("SELECT name FROM tags WHERE id = ?", "tag-1"))
            assertEquals("Read", second.scalarString("SELECT title FROM goals WHERE id = ?", "goal-1"))
            assertEquals("{\"mode\":\"WEEKLY\"}", second.scalarString("SELECT recurring_target_json FROM goals WHERE id = ?", "goal-1"))

            // The recreated table accepts writes again.
            second.insert("goal_progress_log", mapOf("id" to "log-2", "goal_id" to "goal-1", "local_date" to "2026-12-21", "delta" to 2.0, "value_after" to 3.0, "created_at_utc" to now, "updated_at_utc" to now))
            assertEquals(1L, second.scalarLong("SELECT COUNT(*) FROM goal_progress_log"))
            assertEquals(3.0, second.queryOne("SELECT value_after FROM goal_progress_log WHERE id = ?", "log-2") { it.getDouble(0) } ?: -1.0, 0.0)
        } finally {
            second.close()
        }
    }

    @Test fun databaseFromNewerSchemaIsRejected() {
        val first = AKDatabase(ctx, passphrase, dbFile)
        try {
            first.raw().execSQL("PRAGMA user_version=${AKDatabase.DB_VERSION + 1}")
            assertEquals(AKDatabase.DB_VERSION.toLong() + 1L, first.scalarLong("PRAGMA user_version") ?: -1L)
        } finally {
            first.close()
        }

        var thrown: NewerSchemaException? = null
        try {
            AKDatabase(ctx, passphrase, dbFile)
        } catch (e: NewerSchemaException) {
            thrown = e
        }
        assertNotNull("opening a database written by a newer app version must throw NewerSchemaException", thrown)
    }
}
