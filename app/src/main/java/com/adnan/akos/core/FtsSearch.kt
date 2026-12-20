package com.adnan.akos.core

import java.io.File

/**
 * FTS5-backed local search for the global search screen.
 *
 * `search_fts` (created in Db.kt with `unicode61 remove_diacritics 2`) stores one row per searchable
 * record: record_type / record_id identify the source row, while title, body and extra hold the text
 * that is indexed. `extra` carries secondary searchable text (journal/fragment/task tags, task
 * categories, the owning project name and routine step titles) so those keep matching after moving
 * from SQL LIKE to FTS5.
 *
 * Visibility is never duplicated in the index: every query joins FTS matches back to the live source
 * table and applies the same record_state / private / hidden-collection filters and result fields as
 * the LIKE path. Archive, trash, restore and hide changes therefore need no index update.
 */
internal object FtsIndex {
    /** Bump when the indexed text layout in [SOURCES] changes; a stale marker triggers a full rebuild. */
    const val VERSION = "2"
    const val MARKER_FILE = "akos_fts_index.version"

    data class Source(val type: String, val table: String, val select: String) {
        /** Same projection restricted to one record. */
        val rowQuery: String get() = "$select WHERE x.id = ?"
    }

    private fun tagExtra(type: String): String =
        "COALESCE((SELECT group_concat(t.name, ' ') FROM record_tags rt JOIN tags t ON t.id = rt.tag_id WHERE rt.record_type = '$type' AND rt.record_id = x.id), '')"

    private fun source(type: String, table: String, title: String, body: String, extra: String): Source = Source(
        type, table,
        "SELECT '$type' AS record_type, x.id AS record_id, $title AS title, $body AS body, $extra AS extra FROM $table x"
    )

    val SOURCES: List<Source> = listOf(
        source("JOURNAL_ENTRY", "journal_entries", "COALESCE(x.title, '')", "COALESCE(x.body, '')", tagExtra("JOURNAL_ENTRY")),
        source("FRAGMENT", "fragments", "COALESCE(x.title, '')", "COALESCE(x.body, '')", tagExtra("FRAGMENT")),
        source(
            "TASK", "tasks", "COALESCE(x.title, '')", "COALESCE(x.description, '')",
            "TRIM(" + tagExtra("TASK") +
                " || ' ' || COALESCE((SELECT group_concat(c.name, ' ') FROM task_category_links l JOIN task_categories c ON c.id = l.category_id WHERE l.task_id = x.id), '')" +
                " || ' ' || COALESCE((SELECT p.name FROM projects p WHERE p.id = x.project_id), '')" + ")"
        ),
        source("PROJECT", "projects", "COALESCE(x.name, '')", "COALESCE(x.description, '')", "''"),
        source("HABIT", "habits", "COALESCE(x.name, '')", "COALESCE(x.description, '')", "''"),
        source(
            "ROUTINE", "routines", "COALESCE(x.name, '')", "COALESCE(x.description, '')",
            "COALESCE((SELECT group_concat(s.title, ' ') FROM routine_steps s WHERE s.routine_id = x.id), '')"
        ),
        source("GOAL", "goals", "COALESCE(x.title, '')", "COALESCE(x.description, '')", "COALESCE(x.category, '')"),
        source("PRAYER_RECORD", "prayer_records", "COALESCE(x.prayer_type, '')", "COALESCE(x.notes_document_json, '')", "''"),
        source("REVIEW", "reviews", "COALESCE(x.period_type, '')", "COALESCE(x.reflection_json, '')", "''"),
        source("ATTACHMENT", "attachments", "COALESCE(x.display_name, '')", "COALESCE(x.description, '')", "''"),
    )

    fun sourceFor(type: String): Source? = SOURCES.firstOrNull { it.type == type }
}

// ================= Index maintenance =================

private fun Repository.ftsMarkerFile(): File = File(ctx.noBackupFilesDir, FtsIndex.MARKER_FILE)

/** Deletes and re-inserts one record's FTS row from the live tables. Safe to call for any type; a missing row just removes the index entry. */
internal fun Repository.indexSearchRecord(type: String, id: String) {
    if (!db.ftsAvailable || id.isBlank()) return
    try {
        db.exec("DELETE FROM search_fts WHERE record_type = ? AND record_id = ?", type, id)
        val src = FtsIndex.sourceFor(type) ?: return
        val row = db.queryOne(src.rowQuery, id) { Triple(it.str("title"), it.str("body"), it.str("extra")) } ?: return
        db.exec("INSERT INTO search_fts(record_type, record_id, title, body, extra) VALUES (?, ?, ?, ?, ?)", type, id, row.first, row.second, row.third)
    } catch (_: Exception) { /* search repairs a mismatched index or falls back to LIKE */ }
}

/** Re-indexes every record (entry, fragment, task) currently carrying [tagId], e.g. after a tag rename or removal. */
internal fun Repository.reindexRecordsForTag(tagId: String) {
    if (!db.ftsAvailable) return
    val refs = try { db.query("SELECT record_type, record_id FROM record_tags WHERE tag_id = ?", tagId) { it.str("record_type") to it.str("record_id") } } catch (_: Exception) { emptyList() }
    refs.forEach { (type, id) -> indexSearchRecord(type, id) }
}

/** Re-indexes every task linked to [categoryId], e.g. after a category rename or removal. */
internal fun Repository.reindexTasksForCategory(categoryId: String) {
    if (!db.ftsAvailable) return
    val ids = try { db.query("SELECT task_id FROM task_category_links WHERE category_id = ?", categoryId) { it.str("task_id") } } catch (_: Exception) { emptyList() }
    ids.forEach { indexSearchRecord("TASK", it) }
}

/** Full rebuild of `search_fts` from the canonical tables. Called after restore/merge and whenever the index version or row counts indicate it is stale. */
internal fun Repository.ftsRebuildAll() {
    if (!db.ftsAvailable) return
    try {
        db.transaction {
            db.exec("DELETE FROM search_fts")
            FtsIndex.SOURCES.forEach { src ->
                db.exec("INSERT INTO search_fts(record_type, record_id, title, body, extra) " + src.select)
            }
        }
        try { ftsMarkerFile().writeText(FtsIndex.VERSION) } catch (_: Exception) {}
    } catch (_: Exception) { /* keep the old index; ensureFtsReady() reports the mismatch and search falls back to LIKE */ }
}

private fun Repository.ftsSourceRowCount(): Long {
    var total = 0L
    for (src in FtsIndex.SOURCES) {
        total += db.scalarLong("SELECT COUNT(*) FROM ${src.table}") ?: return -1L
    }
    return total
}

private fun Repository.ftsRowCount(): Long = db.scalarLong("SELECT COUNT(*) FROM search_fts") ?: -1L

private fun Repository.ftsMarkerCurrent(): Boolean = try {
    val f = ftsMarkerFile(); f.isFile && f.readText().trim() == FtsIndex.VERSION
} catch (_: Exception) { false }

/**
 * Verifies the FTS index before a query. A missing/old version marker (first search after install, upgrade or data reset)
 * or a row-count mismatch against the source tables (bulk import, raw restore, interrupted write) triggers one rebuild;
 * otherwise this is just a marker read plus row counts, never a rebuild. Returns false when FTS cannot be trusted, in
 * which case the caller falls back to LIKE.
 */
internal fun Repository.ensureFtsReady(): Boolean {
    if (!db.ftsAvailable) return false
    return try {
        if (!ftsMarkerCurrent()) {
            ftsRebuildAll()
            return ftsMarkerCurrent() && ftsRowCount() == ftsSourceRowCount()
        }
        if (ftsRowCount() != ftsSourceRowCount()) {
            ftsRebuildAll()
            return ftsRowCount() == ftsSourceRowCount()
        }
        true
    } catch (_: Exception) { false }
}

// ================= Query path =================

/**
 * Turns arbitrary user input into a safe FTS5 MATCH expression. The input is split into letter/digit runs, so quotes,
 * operators (`AND`, `OR`, `NOT`, `NEAR`), `*`, `-`, `:`, parentheses and punctuation can never be interpreted as FTS
 * syntax. Each token is quoted and prefix-matched, and tokens are implicitly ANDed. Returns null when there is nothing
 * searchable (e.g. punctuation-only input), which makes the caller use the LIKE path.
 */
internal fun buildFtsMatchQuery(raw: String): String? {
    val tokens = ArrayList<String>()
    val sb = StringBuilder()
    fun flush() {
        if (sb.isNotEmpty()) { tokens.add(sb.toString()); sb.setLength(0) }
    }
    for (ch in raw) {
        if (ch.isLetterOrDigit()) sb.append(ch) else flush()
    }
    flush()
    if (tokens.isEmpty()) return null
    return tokens.take(16).joinToString(" ") { "\"" + it.replace("\"", "\"\"") + "\"*" }
}

/**
 * Runs an FTS5 MATCH on `search_fts` and joins matches back to the live source table so state, privacy and hidden-collection
 * filters stay authoritative. Orders by bm25 relevance (lower is better in FTS5) with a recency tie-breaker.
 */
internal fun Repository.searchWithFts(q: String, includeArchived: Boolean, includeTrash: Boolean, allowPrivate: Boolean, allowHidden: Boolean): List<SearchHit>? {
    val match = buildFtsMatchQuery(q) ?: return null
    val hits = ArrayList<SearchHit>()
    val stateClause = buildString {
        append(if (includeTrash) " AND x.record_state IN ('ACTIVE','ARCHIVED','TRASHED')" else if (includeArchived) " AND x.record_state IN ('ACTIVE','ARCHIVED')" else " AND x.record_state = 'ACTIVE'")
    }
    val hidden = if (allowHidden) emptySet() else allCollectionsForManagement().filter { it.isHidden }.map { it.id }.toSet()
    fun hiddenClause(alias: String): String = if (hidden.isEmpty()) "" else " AND ($alias.collection_id IS NULL OR $alias.collection_id NOT IN (${hidden.joinToString(",") { "'" + it.replace("'", "''") + "'" }}))"
    fun add(type: String, id: String, title: String, snippet: String, date: String?, priv: Boolean = false) { hits.add(SearchHit(type, id, if (priv) "Private entry" else title, if (priv) "Private entry" else snippet, date, priv)) }
    fun from(type: String, table: String): String = "FROM search_fts JOIN $table x ON x.id = search_fts.record_id WHERE search_fts MATCH ? AND search_fts.record_type = '$type'"
    val privClause = if (allowPrivate) "" else " AND x.is_private = 0"
    // Entries (tags are in the FTS index's extra column).
    db.query("SELECT x.* ${from("JOURNAL_ENTRY", "journal_entries")} $stateClause$privClause${hiddenClause("x")} ORDER BY bm25(search_fts), x.updated_at_utc DESC LIMIT 40", match) { c ->
        add("Journal entry", c.str("id"), c.str("title").ifBlank { "Untitled" }, c.str("body").take(140), c.str("local_date"), c.boo("is_private"))
    }
    // Fragments
    db.query("SELECT x.* ${from("FRAGMENT", "fragments")} $stateClause${hiddenClause("x")} ORDER BY bm25(search_fts), x.updated_at_utc DESC LIMIT 30", match) { c ->
        add("Fragment", c.str("id"), c.str("title").ifBlank { c.str("body").lineSequence().firstOrNull()?.take(50) ?: "Fragment" }, c.str("body").take(140), c.str("local_date"))
    }
    db.query("SELECT x.* ${from("TASK", "tasks")} $stateClause ORDER BY bm25(search_fts), x.updated_at_utc DESC LIMIT 30", match) { c ->
        add("Task", c.str("id"), c.str("title"), c.str("description").take(120), c.strN("due_local_date"))
    }
    db.query("SELECT x.* ${from("PROJECT", "projects")} $stateClause ORDER BY bm25(search_fts), x.updated_at_utc DESC LIMIT 20", match) { c ->
        add("Project", c.str("id"), c.str("name"), c.str("description").take(120), c.strN("target_local_date"))
    }
    db.query("SELECT x.* ${from("HABIT", "habits")} $stateClause ORDER BY bm25(search_fts), x.updated_at_utc DESC LIMIT 20", match) { c ->
        add("Habit", c.str("id"), c.str("name"), c.str("description").take(120), c.str("start_local_date"))
    }
    db.query("SELECT x.* ${from("ROUTINE", "routines")} $stateClause ORDER BY bm25(search_fts), x.updated_at_utc DESC LIMIT 20", match) { c ->
        add("Routine", c.str("id"), c.str("name"), c.str("description").take(120), null)
    }
    db.query("SELECT x.* ${from("GOAL", "goals")} $stateClause ORDER BY bm25(search_fts), x.updated_at_utc DESC LIMIT 20", match) { c ->
        add("Goal", c.str("id"), c.str("title"), c.str("description").take(120), c.strN("target_local_date"))
    }
    db.query("SELECT x.* ${from("PRAYER_RECORD", "prayer_records")} ORDER BY bm25(search_fts), x.prayer_day_local_date DESC, x.updated_at_utc DESC LIMIT 20", match) { c ->
        add("Prayer note", c.str("id"), PrayerLabel.of(c.str("prayer_type")) + " · " + c.str("prayer_day_local_date"), c.str("notes_document_json").take(120), c.str("prayer_day_local_date"))
    }
    db.query("SELECT x.* ${from("REVIEW", "reviews")} ORDER BY bm25(search_fts), x.period_start_local_date DESC, x.updated_at_utc DESC LIMIT 20", match) { c ->
        add("Review", c.str("id"), c.str("period_type").lowercase().replaceFirstChar { it.uppercase() } + " review · " + c.str("period_start_local_date"), c.str("reflection_json").take(120), c.str("period_start_local_date"))
    }
    db.query("SELECT x.* ${from("ATTACHMENT", "attachments")} $stateClause ORDER BY bm25(search_fts), x.created_at_utc DESC LIMIT 20", match) { c ->
        add("Attachment", c.str("id"), c.str("display_name"), c.strN("description") ?: c.str("mime_type"), null)
    }
    return hits.distinctBy { it.type + "\u0000" + it.id }
}
