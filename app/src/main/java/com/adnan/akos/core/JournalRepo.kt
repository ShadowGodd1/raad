package com.adnan.akos.core

import android.database.Cursor
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// ================= Types / Collections / Tags / Moods / Templates / Prompts =================
fun Repository.entryTypes(includeArchived: Boolean = false): List<EntryType> {
    val state = if (includeArchived) "('ACTIVE','ARCHIVED')" else "('ACTIVE')"
    return db.query("SELECT * FROM journal_entry_types WHERE record_state IN $state ORDER BY sort_order, name") { EntryType(it.str("id"), it.str("name"), it.str("icon_key"), it.intg("sort_order"), it.boo("is_system"), it.strN("system_key"), it.str("record_state")) }
}
fun Repository.saveEntryType(t: EntryType, isNew: Boolean) {
    val now = D.now()
    if (isNew) db.insert("journal_entry_types", mapOf("id" to t.id, "name" to t.name.take(60), "icon_key" to t.iconKey, "sort_order" to t.sortOrder, "is_system" to 0, "system_key" to null, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
    else db.update("journal_entry_types", "id = ?", arrayOf(t.id), mapOf("name" to t.name.take(60), "icon_key" to t.iconKey, "sort_order" to t.sortOrder, "updated_at_utc" to now))
}
fun Repository.archiveEntryType(id: String) {
    val t = db.queryOne("SELECT * FROM journal_entry_types WHERE id = ?", id) { EntryType(it.str("id"), it.str("name"), it.str("icon_key"), it.intg("sort_order"), it.boo("is_system"), it.strN("system_key")) } ?: return
    val others = db.scalarLong("SELECT COUNT(*) FROM journal_entry_types WHERE record_state='ACTIVE' AND id != ?", id) ?: 0
    if (t.isSystem && others == 0L) return
    val fallback = db.queryOne("SELECT id FROM journal_entry_types WHERE record_state='ACTIVE' AND id != ? ORDER BY is_system DESC, sort_order LIMIT 1", id) { it.str("id") } ?: return
    db.transaction {
        db.update("journal_entries", "entry_type_id = ?", arrayOf(id), mapOf("entry_type_id" to fallback))
        db.update("journal_entry_types", "id = ?", arrayOf(id), mapOf("record_state" to "ARCHIVED", "updated_at_utc" to D.now()))
    }
}
fun Repository.deleteEntryTypePermanently(id: String) {
    val isSys = db.scalarLong("SELECT is_system FROM journal_entry_types WHERE id = ?", id) ?: 1
    if (isSys == 1L) return
    val fallback = db.queryOne("SELECT id FROM journal_entry_types WHERE record_state='ACTIVE' AND id != ? ORDER BY is_system DESC LIMIT 1", id) { it.str("id") } ?: "type_daily"
    db.transaction {
        db.update("journal_entries", "entry_type_id = ?", arrayOf(id), mapOf("entry_type_id" to fallback))
        db.delete("journal_entry_types", "id = ?", id)
    }
}

fun Repository.collections(includeArchived: Boolean = false, includeHidden: Boolean = false): List<Collection> {
    val state = if (includeArchived) "('ACTIVE','ARCHIVED')" else "('ACTIVE')"
    val hidden = if (includeHidden) "" else " AND is_hidden = 0"
    return db.query("SELECT * FROM journal_collections WHERE record_state IN $state$hidden ORDER BY sort_order, name") { Collection(it.str("id"), it.str("name"), it.strN("description") ?: "", it.str("colour_key"), it.boo("is_hidden"), it.intg("sort_order"), it.str("record_state")) }
}
fun Repository.allCollectionsForManagement(): List<Collection> = db.query("SELECT * FROM journal_collections WHERE record_state IN ('ACTIVE','ARCHIVED') ORDER BY sort_order, name") { Collection(it.str("id"), it.str("name"), it.strN("description") ?: "", it.str("colour_key"), it.boo("is_hidden"), it.intg("sort_order"), it.str("record_state")) }
fun Repository.saveCollection(c: Collection, isNew: Boolean) {
    val now = D.now()
    if (isNew) db.insert("journal_collections", mapOf("id" to c.id, "name" to c.name.take(60), "description" to c.description.take(500), "colour_key" to c.colourKey, "is_hidden" to c.isHidden, "sort_order" to c.sortOrder, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
    else db.update("journal_collections", "id = ?", arrayOf(c.id), mapOf("name" to c.name.take(60), "description" to c.description.take(500), "colour_key" to c.colourKey, "is_hidden" to c.isHidden, "sort_order" to c.sortOrder, "updated_at_utc" to now))
}
fun Repository.deleteCollection(id: String, trashContent: Boolean = false) {
    db.transaction {
        if (trashContent) {
            val entries = db.query("SELECT id, title, is_private FROM journal_entries WHERE collection_id = ?", id) { Triple(it.str("id"), it.str("title"), it.boo("is_private")) }
            val frags = db.query("SELECT id, title, body FROM fragments WHERE collection_id = ?", id) { Triple(it.str("id"), it.str("title"), it.str("body")) }
            // moveToTrash starts its own transaction; perform inline updates instead.
            val now = D.now(); val purge = now + loadSettings().trashRetentionDays * 86_400_000L
            entries.forEach { (eid, t, p) -> db.update("journal_entries", "id = ?", arrayOf(eid), mapOf("record_state" to "TRASHED", "trashed_at_utc" to now, "collection_id" to null)); db.insertOrReplace("trash_records", mapOf("id" to D.uuid(), "record_type" to "JOURNAL_ENTRY", "record_id" to eid, "trashed_at_utc" to now, "purge_at_utc" to purge, "snapshot_json" to JSONObject().put("title", if (p) "Private entry" else t).toString())) }
            frags.forEach { (fid, t, b) -> db.update("fragments", "id = ?", arrayOf(fid), mapOf("record_state" to "TRASHED", "trashed_at_utc" to now, "collection_id" to null)); db.insertOrReplace("trash_records", mapOf("id" to D.uuid(), "record_type" to "FRAGMENT", "record_id" to fid, "trashed_at_utc" to now, "purge_at_utc" to purge, "snapshot_json" to JSONObject().put("title", t.ifBlank { b.take(40) }).toString())) }
        } else {
            db.update("journal_entries", "collection_id = ?", arrayOf(id), mapOf("collection_id" to null))
            db.update("fragments", "collection_id = ?", arrayOf(id), mapOf("collection_id" to null))
        }
        db.delete("journal_collections", "id = ?", id)
    }
}
fun Repository.mergeCollections(fromId: String, intoId: String) {
    db.transaction {
        db.update("journal_entries", "collection_id = ?", arrayOf(fromId), mapOf("collection_id" to intoId))
        db.update("fragments", "collection_id = ?", arrayOf(fromId), mapOf("collection_id" to intoId))
        db.update("journal_collections", "id = ?", arrayOf(fromId), mapOf("record_state" to "ARCHIVED", "updated_at_utc" to D.now()))
    }
}

fun Repository.tags(): List<Tag> = db.query("SELECT * FROM tags WHERE record_state='ACTIVE' ORDER BY name COLLATE NOCASE") { Tag(it.str("id"), it.str("name"), it.str("normalised_name"), it.str("colour_key"), it.str("record_state")) }
fun Repository.ensureTag(name: String): Tag? {
    val n = name.trim().take(40); if (n.isEmpty()) return null
    val norm = n.lowercase()
    db.queryOne("SELECT * FROM tags WHERE normalised_name = ?", norm) { Tag(it.str("id"), it.str("name"), it.str("normalised_name"), it.str("colour_key"), it.str("record_state")) }?.let { return it }
    if ((db.scalarLong("SELECT COUNT(*) FROM tags") ?: 0) >= 1000) return null
    val tag = Tag(D.uuid(), n, norm)
    val now = D.now()
    db.insert("tags", mapOf("id" to tag.id, "name" to tag.name, "normalised_name" to tag.normalisedName, "colour_key" to tag.colourKey, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
    return tag
}
fun Repository.setRecordTags(recordType: String, recordId: String, names: List<String>) {
    db.delete("record_tags", "record_type = ? AND record_id = ?", recordType, recordId)
    names.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(20).forEach { n -> ensureTag(n)?.let { t -> db.insertOrReplace("record_tags", mapOf("record_type" to recordType, "record_id" to recordId, "tag_id" to t.id)) } }
}
fun Repository.tagsForRecord(recordType: String, recordId: String): List<String> = db.query("SELECT t.name AS name FROM record_tags rt JOIN tags t ON t.id = rt.tag_id WHERE rt.record_type = ? AND rt.record_id = ? ORDER BY t.name", recordType, recordId) { it.str("name") }
fun Repository.renameTag(id: String, newName: String) {
    val n = newName.trim().take(40); if (n.isEmpty()) return
    try { db.update("tags", "id = ?", arrayOf(id), mapOf("name" to n, "normalised_name" to n.lowercase(), "updated_at_utc" to D.now())) } catch (_: Exception) {}
    reindexRecordsForTag(id)
}
fun Repository.deleteTag(id: String) {
    val affected = db.query("SELECT record_type, record_id FROM record_tags WHERE tag_id = ?", id) { it.str("record_type") to it.str("record_id") }
    db.transaction { db.delete("record_tags", "tag_id = ?", id); db.delete("tags", "id = ?", id) }
    affected.forEach { (rt, rid) -> indexSearchRecord(rt, rid) }
}
fun Repository.mergeTags(fromId: String, intoId: String) {
    if (fromId == intoId) return
    val affected = db.query("SELECT record_type, record_id FROM record_tags WHERE tag_id = ?", fromId) { it.str("record_type") to it.str("record_id") }
    db.transaction {
        affected.forEach { (rt, rid) -> db.insertOrReplace("record_tags", mapOf("record_type" to rt, "record_id" to rid, "tag_id" to intoId)) }
        db.delete("tags", "id = ?", fromId)
    }
    affected.forEach { (rt, rid) -> indexSearchRecord(rt, rid) }
}

fun Repository.moods(): List<Mood> = db.query("SELECT * FROM moods WHERE record_state='ACTIVE' ORDER BY sort_order, label") { Mood(it.str("id"), it.str("label"), it.str("icon_key"), it.intg("sort_order")) }
fun Repository.saveMood(m: Mood, isNew: Boolean) {
    if (isNew) { if ((db.scalarLong("SELECT COUNT(*) FROM moods WHERE record_state='ACTIVE'") ?: 0) >= 50) return; val now = D.now(); db.insert("moods", mapOf("id" to m.id, "label" to m.label.take(30), "icon_key" to m.iconKey, "sort_order" to m.sortOrder, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now)) }
    else db.update("moods", "id = ?", arrayOf(m.id), mapOf("label" to m.label.take(30), "icon_key" to m.iconKey, "sort_order" to m.sortOrder, "updated_at_utc" to D.now()))
}
fun Repository.deleteMood(id: String) {
    db.transaction { db.update("journal_entries", "mood_id = ?", arrayOf(id), mapOf("mood_id" to null)); db.delete("moods", "id = ?", id) }
}

fun Repository.templatesList(includeArchived: Boolean = false): List<Template> = db.query("SELECT * FROM templates WHERE record_state ${if (includeArchived) "IN ('ACTIVE','ARCHIVED')" else "= 'ACTIVE'"} ORDER BY is_system DESC, name") { Template(it.str("id"), it.str("name"), it.strN("description") ?: "", it.strN("entry_type_id"), it.str("body"), it.boo("is_system"), it.strN("system_key"), it.str("record_state")) }
fun Repository.saveTemplate(t: Template, isNew: Boolean) {
    val now = D.now()
    if (isNew) { if ((db.scalarLong("SELECT COUNT(*) FROM templates WHERE is_system=0") ?: 0) >= 100) return; db.insert("templates", mapOf("id" to t.id, "name" to t.name.take(60), "description" to t.description.take(200), "entry_type_id" to t.entryTypeId, "body" to t.body.take(50_000), "is_system" to 0, "system_key" to null, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now)) }
    else db.update("templates", "id = ?", arrayOf(t.id), mapOf("name" to t.name.take(60), "description" to t.description.take(200), "entry_type_id" to t.entryTypeId, "body" to t.body.take(50_000), "updated_at_utc" to now))
}
fun Repository.deleteTemplate(id: String) {
    val isSys = db.scalarLong("SELECT is_system FROM templates WHERE id = ?", id) ?: 1
    if (isSys == 1L) db.update("templates", "id = ?", arrayOf(id), mapOf("record_state" to "ARCHIVED", "updated_at_utc" to D.now())) else db.delete("templates", "id = ?", id)
}

fun Repository.promptsList(): List<Prompt> = db.query("SELECT * FROM writing_prompts WHERE record_state='ACTIVE' ORDER BY category, id") { Prompt(it.str("id"), it.str("text"), it.str("category"), it.boo("is_system"), it.strN("system_key"), it.str("record_state")) }
fun Repository.savePrompt(text: String, category: String = "Reflection"): Boolean {
    if ((db.scalarLong("SELECT COUNT(*) FROM writing_prompts WHERE is_system=0 AND record_state='ACTIVE'") ?: 0) >= 200) return false
    val now = D.now(); val id = D.uuid()
    db.insert("writing_prompts", mapOf("id" to id, "text" to text.trim().take(500), "category" to category.take(30), "locale" to "en", "is_system" to 0, "system_key" to null, "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
    return true
}
fun Repository.deletePrompt(id: String) { val sys = db.scalarLong("SELECT is_system FROM writing_prompts WHERE id = ?", id) ?: 1; if (sys == 1L) db.update("writing_prompts", "id = ?", arrayOf(id), mapOf("record_state" to "ARCHIVED", "updated_at_utc" to D.now())) else db.delete("writing_prompts", "id = ?", id) }

// ================= Entries =================
private fun Cursor.toEntry(): JournalEntry = JournalEntry(
    id = str("id"), title = str("title"), body = str("body"), entryTypeId = str("entry_type_id"), collectionId = strN("collection_id"),
    moodId = strN("mood_id"), isPrivate = boo("is_private"), isPinned = boo("is_pinned"), isFavourite = boo("is_favourite"),
    locationLabel = strN("location_label"), localDate = str("local_date"), timezoneId = str("timezone_id"), rolloverMinutes = intg("rollover_minutes"),
    publishedAt = lngN("published_at_utc"), versionNumber = intg("version_number"), wordCount = intg("word_count"),
    createdAt = lng("created_at_utc"), updatedAt = lng("updated_at_utc"), recordState = str("record_state"),
    archivedAt = lngN("archived_at_utc"), trashedAt = lngN("trashed_at_utc"),
)

fun Repository.getEntry(id: String): JournalEntry? = db.queryOne("SELECT * FROM journal_entries WHERE id = ?", id) { it.toEntry() }

fun Repository.listEntries(
    state: String = "ACTIVE", typeId: String? = null, collectionId: String? = null, favouriteOnly: Boolean = false,
    includeHidden: Boolean = false, includePrivate: Boolean = true, search: String? = null, limit: Int = 300,
): List<JournalEntry> {
    val hidden = if (includeHidden) emptyList() else allCollectionsForManagement().filter { it.isHidden }.map { it.id }
    val where = StringBuilder("record_state = ?"); val args = ArrayList<Any?>(); args.add(state)
    if (typeId != null) { where.append(" AND entry_type_id = ?"); args.add(typeId) }
    if (collectionId != null) { where.append(" AND collection_id = ?"); args.add(collectionId) }
    if (favouriteOnly) where.append(" AND is_favourite = 1")
    if (!includePrivate) where.append(" AND is_private = 0")
    if (!search.isNullOrBlank()) { where.append(" AND (title LIKE ? OR body LIKE ?)"); args.add("%${search.trim()}%"); args.add("%${search.trim()}%") }
    val rows = db.query("SELECT * FROM journal_entries WHERE $where ORDER BY is_pinned DESC, COALESCE(published_at_utc, updated_at_utc) DESC LIMIT $limit", *args.toTypedArray()) { it.toEntry() }
    return if (hidden.isEmpty()) rows else rows.filter { it.collectionId == null || it.collectionId !in hidden }
}

/** Creates or publishes an entry, snapshotting a version, syncing tags/search and logging the first publish. */
fun Repository.saveEntry(e: JournalEntry, tagNames: List<String>, origin: String = "SAVE"): JournalEntry {
    val now = D.now(); val existing = getEntry(e.id)
    val s = loadSettings(); val roll = s.rolloverMinutes
    val published = existing?.publishedAt ?: now
    val version = (existing?.versionNumber ?: 0) + 1
    val words = D.wordCount(e.body)
    val entry = e.copy(
        title = e.title.trim().take(200), body = e.body.take(1_000_000), wordCount = words,
        publishedAt = published, versionNumber = version, updatedAt = now, createdAt = existing?.createdAt ?: e.createdAt,
        localDate = existing?.localDate ?: e.localDate.ifBlank { D.logicalDate(java.time.LocalDateTime.now(), roll) },
        timezoneId = existing?.timezoneId ?: java.time.ZoneId.systemDefault().id, rolloverMinutes = roll,
    )
    db.transaction {
        val base = mapOf(
            "id" to entry.id, "title" to entry.title, "body" to entry.body, "body_document_json" to JSONObject().put("type", "doc").put("plain", entry.body).toString(),
            "plain_text_search" to entry.body, "entry_type_id" to entry.entryTypeId, "collection_id" to entry.collectionId, "mood_id" to entry.moodId,
            "is_private" to if (entry.isPrivate) 1 else 0, "is_pinned" to if (entry.isPinned) 1 else 0, "is_favourite" to if (entry.isFavourite) 1 else 0,
            "location_label" to entry.locationLabel, "location_latitude" to null, "location_longitude" to null, "local_date" to entry.localDate,
            "timezone_id" to entry.timezoneId, "rollover_minutes" to entry.rolloverMinutes, "published_at_utc" to entry.publishedAt,
            "version_number" to entry.versionNumber, "word_count" to entry.wordCount, "created_at_utc" to entry.createdAt, "updated_at_utc" to entry.updatedAt,
            "record_state" to entry.recordState, "archived_at_utc" to entry.archivedAt, "trashed_at_utc" to entry.trashedAt,
        )
        if (existing == null) db.insert("journal_entries", base) else db.update("journal_entries", "id = ?", arrayOf(entry.id), base)
        db.insertOrReplace("journal_versions", mapOf("id" to D.uuid(), "entry_id" to entry.id, "version_number" to version, "body" to entry.body, "title_snapshot" to entry.title, "word_count" to words, "saved_at_utc" to now, "change_origin" to origin))
        val keep = s.versionRetention.coerceIn(5, 50)
        val oldVersions = db.query("SELECT id FROM journal_versions WHERE entry_id = ? ORDER BY version_number DESC LIMIT -1 OFFSET ?", entry.id, keep + 0) { it.str("id") }
        // newest version is current; never purge it. Keep `keep` newest including current.
        oldVersions.forEach { db.delete("journal_versions", "id = ?", it) }
        setRecordTags("JOURNAL_ENTRY", entry.id, tagNames)
        indexSearchRecord("JOURNAL_ENTRY", entry.id)
        deleteDraftByTarget(entry.id)
        if (existing?.publishedAt == null) logEvent("JOURNAL_ENTRY_SAVED", "JOURNAL_ENTRY", entry.id, idempotencyKey = "entry_first_publish:${entry.id}")
    }
    return entry
}

fun Repository.entryTagList(entryId: String): List<String> = tagsForRecord("JOURNAL_ENTRY", entryId)
fun Repository.entryVersions(entryId: String): List<Triple<String, Int, Long>> = db.query("SELECT id, version_number, saved_at_utc FROM journal_versions WHERE entry_id = ? ORDER BY version_number DESC", entryId) { Triple(it.str("id"), it.intg("version_number"), it.lng("saved_at_utc")) }
fun Repository.entryVersionBody(versionId: String): Pair<String, String>? = db.queryOne("SELECT title_snapshot, body FROM journal_versions WHERE id = ?", versionId) { it.str("title_snapshot") to it.str("body") }
fun Repository.restoreEntryVersion(entryId: String, versionId: String): JournalEntry? {
    val current = getEntry(entryId) ?: return null
    val v = entryVersionBody(versionId) ?: return null
    return saveEntry(current.copy(title = v.first, body = v.second), entryTagList(entryId), origin = "RESTORE")
}
fun Repository.duplicateEntry(entryId: String): JournalEntry? {
    val e = getEntry(entryId) ?: return null
    val copy = e.copy(id = D.uuid(), title = (e.title.ifBlank { "Untitled" } + " (copy)").take(200), publishedAt = null, versionNumber = 0, createdAt = D.now(), updatedAt = D.now(), recordState = "ACTIVE", archivedAt = null, trashedAt = null)
    return saveEntry(copy, entryTagList(entryId), origin = "DUPLICATE")
}
fun Repository.setEntryFlag(id: String, field: String, value: Boolean) {
    val col = when (field) { "pin" -> "is_pinned"; "favourite" -> "is_favourite"; "private" -> "is_private"; else -> return }
    db.update("journal_entries", "id = ?", arrayOf(id), mapOf(col to if (value) 1 else 0, "updated_at_utc" to D.now()))
}
fun Repository.trashEntry(entryId: String) { val e = getEntry(entryId) ?: return; moveToTrash("JOURNAL_ENTRY", entryId, if (e.isPrivate) "Private entry" else e.title.ifBlank { "Untitled" }) }
fun Repository.archiveEntry(entryId: String) { val e = getEntry(entryId) ?: return; archiveRecord("JOURNAL_ENTRY", entryId, if (e.isPrivate) "Private entry" else e.title) }
fun Repository.deleteEntryPermanently(entryId: String) { deletePermanently("JOURNAL_ENTRY", entryId) }
fun Repository.entriesOnDate(date: String, allowPrivate: Boolean = true): List<JournalEntry> = listEntries().filter { it.localDate == date && (allowPrivate || !it.isPrivate) }

// ================= Fragments =================
private fun Cursor.toFragment(): Fragment = Fragment(
    id = str("id"), title = str("title"), body = str("body"), isFavourite = boo("is_favourite"), collectionId = strN("collection_id"),
    localDate = str("local_date"), convertedEntryId = strN("converted_entry_id"), versionNumber = intg("version_number"),
    createdAt = lng("created_at_utc"), updatedAt = lng("updated_at_utc"), recordState = str("record_state"), archivedAt = lngN("archived_at_utc"), trashedAt = lngN("trashed_at_utc"),
)
fun Repository.getFragment(id: String): Fragment? = db.queryOne("SELECT * FROM fragments WHERE id = ?", id) { it.toFragment() }
fun Repository.listFragments(state: String = "ACTIVE", limit: Int = 300, includeHidden: Boolean = false): List<Fragment> {
    val hidden = if (includeHidden) emptySet() else allCollectionsForManagement().filter { it.isHidden }.map { it.id }.toSet()
    val rows = db.query("SELECT * FROM fragments WHERE record_state = ? ORDER BY is_favourite DESC, created_at_utc DESC LIMIT $limit", state) { it.toFragment() }
    return if (hidden.isEmpty()) rows else rows.filter { it.collectionId == null || it.collectionId !in hidden }
}
fun Repository.saveFragment(f: Fragment, isNew: Boolean, tagNames: List<String>, origin: String = "SAVE"): Fragment {
    val now = D.now(); val existing = getFragment(f.id); val s = loadSettings()
    val version = (existing?.versionNumber ?: 0) + 1
    val frag = f.copy(title = f.title.trim().take(200), body = f.body.take(10_000), versionNumber = version, updatedAt = now, createdAt = existing?.createdAt ?: f.createdAt, localDate = existing?.localDate ?: f.localDate.ifBlank { D.today(s.rolloverMinutes) }, recordState = existing?.recordState ?: "ACTIVE")
    db.transaction {
        val base = mapOf("id" to frag.id, "title" to frag.title, "body" to frag.body, "body_document_json" to JSONObject().put("plain", frag.body).toString(), "plain_text_search" to frag.body, "is_favourite" to if (frag.isFavourite) 1 else 0, "collection_id" to frag.collectionId, "local_date" to frag.localDate, "timezone_id" to java.time.ZoneId.systemDefault().id, "rollover_minutes" to s.rolloverMinutes, "timestamp_overridden" to 0, "converted_entry_id" to frag.convertedEntryId, "version_number" to version, "created_at_utc" to frag.createdAt, "updated_at_utc" to now, "record_state" to frag.recordState, "archived_at_utc" to frag.archivedAt, "trashed_at_utc" to frag.trashedAt)
        if (existing == null) db.insert("fragments", base) else db.update("fragments", "id = ?", arrayOf(frag.id), base)
        db.insertOrReplace("fragment_versions", mapOf("id" to D.uuid(), "fragment_id" to frag.id, "version_number" to version, "body" to frag.body, "saved_at_utc" to now, "change_origin" to if (isNew) "CREATE" else origin))
        val keep = s.versionRetention.coerceIn(5, 50)
        db.query("SELECT id FROM fragment_versions WHERE fragment_id = ? ORDER BY version_number DESC LIMIT -1 OFFSET ?", frag.id, keep) { it.str("id") }.forEach { db.delete("fragment_versions", "id = ?", it) }
        setRecordTags("FRAGMENT", frag.id, tagNames)
        indexSearchRecord("FRAGMENT", frag.id)
        if (existing == null) logEvent("FRAGMENT_CREATED", "FRAGMENT", frag.id, idempotencyKey = "fragment_created:${frag.id}")
    }
    return frag
}
fun Repository.trashFragment(id: String) { val f = getFragment(id) ?: return; moveToTrash("FRAGMENT", id, f.title.ifBlank { f.body.take(40) }) }
fun Repository.convertFragmentToEntry(fragmentId: String, typeId: String? = null): JournalEntry? {
    val f = getFragment(fragmentId) ?: return null
    val s = loadSettings()
    val type = typeId ?: s.defaultEntryTypeId.ifBlank { "type_daily" }
    val entry = JournalEntry(id = D.uuid(), title = f.title.ifBlank { f.body.lineSequence().firstOrNull()?.take(60) ?: "Fragment" }, body = f.body, entryTypeId = type, collectionId = f.collectionId, isFavourite = f.isFavourite, localDate = f.localDate, createdAt = f.createdAt, updatedAt = D.now(), publishedAt = null, versionNumber = 0)
    val saved = saveEntry(entry, tagsForRecord("FRAGMENT", fragmentId), origin = "FRAGMENT_CONVERSION")
    db.update("fragments", "id = ?", arrayOf(fragmentId), mapOf("converted_entry_id" to saved.id, "updated_at_utc" to D.now()))
    addLink("JOURNAL_ENTRY", saved.id, "FRAGMENT", fragmentId, "RESULTED_FROM")
    return saved
}
fun Repository.fragmentVersions(fragmentId: String): List<Triple<String, Int, Long>> = db.query("SELECT id, version_number, saved_at_utc FROM fragment_versions WHERE fragment_id = ? ORDER BY version_number DESC", fragmentId) { Triple(it.str("id"), it.intg("version_number"), it.lng("saved_at_utc")) }
fun Repository.fragmentVersionBody(versionId: String): String? = db.queryOne("SELECT body FROM fragment_versions WHERE id = ?", versionId) { it.str("body") }
fun Repository.restoreFragmentVersion(fragmentId: String, versionId: String): Fragment? {
    val f = getFragment(fragmentId) ?: return null; val body = fragmentVersionBody(versionId) ?: return null
    return saveFragment(f.copy(body = body), false, tagsForRecord("FRAGMENT", fragmentId), origin = "RESTORE")
}

// ================= Drafts =================
data class Draft(val id: String, val draftType: String, val targetId: String?, val title: String, val body: String, val isPrivate: Boolean, val updatedAt: Long)
fun Repository.draftForTarget(targetId: String): Draft? = db.queryOne("SELECT * FROM drafts WHERE target_record_id = ? LIMIT 1", targetId) { Draft(it.str("id"), it.str("draft_type"), it.strN("target_record_id"), it.str("title"), it.str("body"), it.boo("is_private"), it.lng("updated_at_utc")) }
fun Repository.upsertDraft(targetId: String, draftType: String, title: String, body: String, isPrivate: Boolean) {
    val existing = draftForTarget(targetId)
    val values = mapOf("draft_type" to draftType, "target_record_id" to targetId, "title" to title, "body" to body, "is_private" to if (isPrivate) 1 else 0, "updated_at_utc" to D.now())
    if (existing == null) db.insert("drafts", values + ("id" to D.uuid())) else db.update("drafts", "id = ?", arrayOf(existing.id), values)
}
fun Repository.deleteDraftByTarget(targetId: String) { db.delete("drafts", "target_record_id = ?", targetId) }
fun Repository.listDrafts(draftType: String = "ENTRY"): List<Draft> = db.query("SELECT * FROM drafts WHERE draft_type = ? ORDER BY updated_at_utc DESC LIMIT 100", draftType) { Draft(it.str("id"), it.str("draft_type"), it.strN("target_record_id"), it.str("title"), it.str("body"), it.boo("is_private"), it.lng("updated_at_utc")) }
fun Repository.entryTagSummary(entry: JournalEntry): String = tagsForRecord("JOURNAL_ENTRY", entry.id).joinToString(" · ")

// ================= Attachments (AES-256-GCM at rest, key derived from the database key) =================
private fun Repository.attachmentKey(): SecretKeySpec {
    val digest = MessageDigest.getInstance("SHA-256").digest(dek + "akos-attachments-v1".toByteArray())
    return SecretKeySpec(digest, "AES")
}
fun Repository.attachmentCount(parentType: String, parentId: String): Int = (db.scalarLong("SELECT COUNT(*) FROM attachments WHERE parent_record_type = ? AND parent_record_id = ? AND record_state != 'TRASHED'", parentType, parentId) ?: 0).toInt()
fun Repository.addAttachment(parentType: String, parentId: String, displayName: String, mimeType: String, bytes: ByteArray): Attachment? {
    if (bytes.size > 100 * 1024 * 1024) return null
    if (attachmentCount(parentType, parentId) >= 20) return null
    if ((db.scalarLong("SELECT COALESCE(SUM(byte_size),0) FROM attachments") ?: 0) + bytes.size > 1024L * 1024 * 1024) return null
    val safeMime = when {
        mimeType in setOf("image/jpeg", "image/png", "image/webp", "application/pdf", "text/plain", "text/markdown") -> mimeType
        displayName.endsWith(".md", true) -> "text/markdown"; displayName.endsWith(".txt", true) -> "text/plain"; displayName.endsWith(".pdf", true) -> "application/pdf"; displayName.endsWith(".png", true) -> "image/png"; displayName.endsWith(".webp", true) -> "image/webp"; displayName.endsWith(".jpg", true) || displayName.endsWith(".jpeg", true) -> "image/jpeg"
        else -> return null
    }
    return try {
        val id = D.uuid(); val dir = File(ctx.filesDir, "attachments").apply { mkdirs() }
        val iv = ByteArray(12).also { java.security.SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, attachmentKey(), GCMParameterSpec(128, iv)); val ct = c.doFinal(bytes)
        val rel = "attachments/$id.enc"; File(ctx.filesDir, rel).writeBytes(iv + ct)
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val name = displayName.substringAfterLast('/').substringAfterLast('\\').take(120).ifBlank { "attachment" }
        db.insert("attachments", mapOf("id" to id, "parent_record_type" to parentType, "parent_record_id" to parentId, "relative_path" to rel, "display_name" to name, "description" to "", "mime_type" to safeMime, "byte_size" to bytes.size.toLong(), "sha256" to sha, "is_original_kept" to 0, "created_at_utc" to D.now(), "record_state" to "ACTIVE", "trashed_at_utc" to null))
        indexSearchRecord("ATTACHMENT", id)
        Attachment(id, parentType, parentId, rel, name, "", safeMime, bytes.size.toLong(), sha, D.now())
    } catch (e: Exception) { logDiagnostic("ATTACH_WRITE", "attachments", e.javaClass.simpleName); null }
}
fun Repository.attachmentsFor(parentType: String, parentId: String): List<Attachment> = db.query("SELECT * FROM attachments WHERE parent_record_type = ? AND parent_record_id = ? AND record_state != 'TRASHED' ORDER BY created_at_utc", parentType, parentId) { Attachment(it.str("id"), it.str("parent_record_type"), it.str("parent_record_id"), it.str("relative_path"), it.str("display_name"), it.strN("description") ?: "", it.str("mime_type"), it.lng("byte_size"), it.str("sha256"), it.lng("created_at_utc"), it.str("record_state")) }
fun Repository.readAttachment(id: String): ByteArray? {
    return try {
        val a = db.queryOne("SELECT relative_path FROM attachments WHERE id = ?", id) { it.str("relative_path") } ?: return null
        val blob = File(ctx.filesDir, a).readBytes(); val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, attachmentKey(), GCMParameterSpec(128, blob.copyOfRange(0, 12))); c.doFinal(blob, 12, blob.size - 12)
    } catch (e: Exception) { null }
}
fun Repository.deleteAttachment(id: String) {
    val rel = db.queryOne("SELECT relative_path FROM attachments WHERE id = ?", id) { it.str("relative_path") }
    db.delete("attachments", "id = ?", id)
    deleteSearchIndex("ATTACHMENT", id)
    if (rel != null) try { File(ctx.filesDir, rel).delete() } catch (_: Exception) {}
}
fun Repository.attachmentBytesForBackup(): JSONObject {
    val out = JSONObject()
    db.query("SELECT id, relative_path FROM attachments") { it.str("id") to it.str("relative_path") }.forEach { (id, rel) ->
        try { val f = File(ctx.filesDir, rel); if (f.exists()) out.put(id, android.util.Base64.encodeToString(f.readBytes(), android.util.Base64.NO_WRAP)) } catch (_: Exception) {}
    }
    return out
}
fun Repository.restoreAttachmentBytes(o: JSONObject) {
    val it = o.keys()
    while (it.hasNext()) {
        val id = it.next(); try {
            val rel = db.queryOne("SELECT relative_path FROM attachments WHERE id = ?", id) { it.str("relative_path") } ?: continue
            val f = File(ctx.filesDir, rel); f.parentFile?.mkdirs(); f.writeBytes(android.util.Base64.decode(o.getString(id), android.util.Base64.NO_WRAP))
        } catch (_: Exception) {}
    }
}
