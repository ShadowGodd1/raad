package com.adnan.akos.core

import android.content.Context
import android.net.Uri
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class BackupStrength(val score: Int, val label: String, val feedback: String)
data class BackupPayload(val tables: JSONObject, val attachments: JSONObject, val header: BackupHeader, val createdAt: Long, val appVersion: String)
data class BackupHeader(val version: Int, val kdf: Int, val memoryKiB: Int, val iterations: Int, val parallelism: Int)
class BackupException(message: String) : Exception(message)

object PasswordStrength {
    private val common = listOf("password", "passphrase", "letmein", "welcome", "admin", "iloveyou", "qwerty", "abc123", "123456", "akos", "backup", "secret", "football", "monkey", "dragon", "sunshine", "princess", "trustno")
    fun estimate(pw: String): BackupStrength {
        if (pw.length < 12) return BackupStrength(0, "Too short", "Use at least 12 characters. Four random words make a strong passphrase.")
        if (pw.length > 256) return BackupStrength(0, "Too long", "Use 256 characters or fewer.")
        val lower = pw.any { it.isLowerCase() }; val upper = pw.any { it.isUpperCase() }; val digit = pw.any { it.isDigit() }; val symbol = pw.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        val classes = listOf(lower, upper, digit, symbol).count { it }
        val low = pw.lowercase()
        val hasCommon = common.any { low.contains(it) } || Regex("(.)\\1{3,}").containsMatchIn(pw) || Regex("0123|1234|2345|3456|4567|5678|6789|abcd|bcde|cdef|qwer|asdf|zxcv").containsMatchIn(low)
        val unique = pw.toSet().size.toDouble() / pw.length
        val words = pw.split(Regex("[\\s\\-_.,;:]+")).filter { it.length >= 2 }.size
        var score = when {
            pw.length >= 20 && classes >= 3 && !hasCommon -> 4
            words >= 4 && pw.length >= 16 && !hasCommon -> 4
            pw.length >= 16 && classes >= 3 && !hasCommon -> 3
            pw.length >= 12 && classes >= 3 && !hasCommon && unique > 0.45 -> 3
            pw.length >= 14 && classes >= 2 && !hasCommon && words >= 3 -> 3
            else -> 2
        }
        if (hasCommon) score = minOf(score, 1)
        if (pw.length >= 12 && classes == 1 && !hasCommon) score = 2
        score = score.coerceIn(0, 4)
        val label = when (score) { 0 -> "Too weak"; 1 -> "Weak"; 2 -> "Fair"; 3 -> "Strong"; else -> "Very strong" }
        val feedback = when {
            hasCommon -> "Avoid common words, names, keyboard runs and repeated characters. Try four unrelated random words."
            classes < 2 -> "Mix lower-case and upper-case letters, or use four random words."
            score < 3 -> "Make it longer. Four random, unrelated words are easier to remember and harder to guess."
            score == 3 -> "Good. A longer four-word passphrase would be even stronger."
            else -> "Excellent passphrase."
        }
        return BackupStrength(score, label, feedback)
    }
}

object AkosCrypto {
    private const val MAGIC = "AKOSBAK1"
    const val FORMAT_VERSION = 1
    const val KDF_ARGON2ID = 1
    fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int, outLen: Int = 32): ByteArray {
        BackupLimits.argon2WorkError(memoryKiB, iterations, parallelism)?.let { throw BackupException(it) }
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withVersion(Argon2Parameters.ARGON2_VERSION_13).withSalt(salt).withParallelism(parallelism).withMemoryAsKB(memoryKiB).withIterations(iterations).build()
        val gen = Argon2BytesGenerator(); gen.init(params)
        val out = ByteArray(outLen); gen.generateBytes(password.toByteArray(Charsets.UTF_8), out); return out
    }
    fun encryptContainer(payload: ByteArray, password: String, memoryKiB: Int = 128 * 1024, iterations: Int = 3): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }; val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = argon2id(password, salt, memoryKiB, iterations, 1)
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); val ct = c.doFinal(payload)
        val bos = ByteArrayOutputStream(); val dos = DataOutputStream(bos)
        dos.write(MAGIC.toByteArray(Charsets.US_ASCII)); dos.writeInt(FORMAT_VERSION); dos.writeInt(KDF_ARGON2ID); dos.writeInt(memoryKiB); dos.writeInt(iterations); dos.writeInt(1)
        dos.writeInt(salt.size); dos.write(salt); dos.writeInt(nonce.size); dos.write(nonce); dos.writeLong(ct.size.toLong()); dos.write(ct); dos.flush()
        return bos.toByteArray()
    }
    fun readHeader(input: ByteArray): Triple<BackupHeader, ByteArray, Int> { // header, salt, offset of nonce
        if (input.size < 8 + 4 * 7 + 8) throw BackupException("This file is not a Raad backup.")
        val dis = DataInputStream(ByteArrayInputStream(input))
        var version = 0; var kdf = 0; var mem = 0; var iter = 0; var par = 0; var salt = ByteArray(0)
        try {
            val magic = ByteArray(8); dis.readFully(magic)
            if (String(magic, Charsets.US_ASCII) != MAGIC) throw BackupException("This file is not a Raad encrypted backup (.akos).")
            version = dis.readInt()
            kdf = dis.readInt()
            mem = dis.readInt(); iter = dis.readInt(); par = dis.readInt()
            BackupLimits.headerError(version, kdf, mem, iter, par)?.let { throw BackupException(it) }
            val saltLen = dis.readInt()
            BackupLimits.saltLengthError(saltLen)?.let { throw BackupException(it) }
            salt = ByteArray(saltLen); dis.readFully(salt)
        } catch (_: java.io.EOFException) {
            throw BackupException("Backup header is malformed.")
        }
        return Triple(BackupHeader(version, kdf, mem, iter, par), salt, 0)
    }
    fun decryptContainer(input: ByteArray, password: String): ByteArray {
        BackupLimits.archiveSizeError(input.size.toLong())?.let { throw BackupException(it) }
        val (h, salt) = readHeader(input)
        // magic(8) + six ints (version, kdf, memory, iterations, parallelism, saltLen) + salt
        val off = 8 + 4 * 6 + salt.size
        val dis = DataInputStream(ByteArrayInputStream(input, off, input.size - off))
        var nonceLen = 0; var nonce = ByteArray(0); var ctLen = 0L
        try {
            nonceLen = dis.readInt(); if (nonceLen != 12) throw BackupException("Backup header is malformed.")
            nonce = ByteArray(nonceLen); dis.readFully(nonce)
            ctLen = dis.readLong()
        } catch (_: java.io.EOFException) {
            throw BackupException("Backup header is malformed.")
        }
        BackupLimits.ciphertextLengthError(ctLen)?.let { throw BackupException(it) }
        val remaining = input.size - (off + 4 + nonceLen + 8)
        if (remaining.toLong() != ctLen) throw BackupException("The backup file is incomplete or has unexpected trailing data.")
        val ct = ByteArray(ctLen.toInt()); dis.readFully(ct)
        val key = argon2id(password, salt, h.memoryKiB, h.iterations, h.parallelism)
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); c.doFinal(ct)
        } catch (e: Exception) { throw BackupException("The backup password is incorrect, or the backup file is damaged.") }
    }
    fun gunzipLimited(bytes: ByteArray, limit: Int = BackupLimits.DEFAULT_GUNZIP_LIMIT): ByteArray {
        val out = ByteArrayOutputStream(); val gz = GZIPInputStream(ByteArrayInputStream(bytes)); val buf = ByteArray(64 * 1024); var total = 0
        gz.use { while (true) { val n = it.read(buf); if (n < 0) break; total += n; BackupLimits.uncompressedSizeError(total.toLong(), limit.toLong())?.let { throw BackupException(it) }; out.write(buf, 0, n) } }
        return out.toByteArray()
    }
    fun gzip(bytes: ByteArray): ByteArray { val bos = ByteArrayOutputStream(); GZIPOutputStream(bos).use { it.write(bytes) }; return bos.toByteArray() }
}

object BackupManager {
    private val pkColumns: Map<String, List<String>> = mapOf(
        "record_tags" to listOf("record_type", "record_id", "tag_id"), "task_category_links" to listOf("task_id", "category_id"),
        "app_settings" to listOf("key"), "schema_metadata" to listOf("key"), "dashboard_layout" to listOf("section_key"),
        "prayer_notification_config" to listOf("prayer_type"), "achievement_definitions" to listOf("achievement_key"),
        "achievement_unlocks" to listOf("achievement_key"), "notification_preferences" to listOf("channel_id"),
        "prayer_settings" to listOf("id"), "timetable_snapshot_id" to listOf("id"),
    )
    fun pkFor(table: String): List<String> = pkColumns[table] ?: listOf("id")
    fun keyString(table: String, row: JSONObject): String = pkFor(table).joinToString("|") { row.optString(it) }
    fun defaultBackupName(): String = "AKOS_Backup_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")) + ".akos"

    fun payloadJson(repo: Repository, excludeDrafts: Boolean = false, redactCoords: Boolean = false): JSONObject {
        val tables = repo.dumpTables(excludeDrafts)
        if (redactCoords) {
            tables.optJSONArray("location_profiles")?.let { arr -> for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); o.put("latitude", 0.0); o.put("longitude", 0.0) } }
        }
        val payload = JSONObject().apply {
            put("format", "akos-backup"); put("backup_version", 1); put("schema_version", AKDatabase.DB_VERSION); put("app_version", Content.APP_VERSION)
            put("created_at_utc", D.now()); put("timezone", ZoneId.systemDefault().id); put("tables", tables); put("attachments", repo.attachmentBytesForBackup())
        }
        return payload
    }

    /** Encrypts a full backup to a SAF URI and verifies it by re-reading. Returns true only after successful verification. */
    fun exportBackup(ctx: Context, repo: Repository, uri: Uri, password: String, excludeDrafts: Boolean = false, redactCoords: Boolean = false): Boolean {
        val strength = PasswordStrength.estimate(password); if (strength.score < 3) throw BackupException(strength.feedback)
        val check = repo.db.integrityCheck(); if (check.lowercase() != "ok") throw BackupException("The database did not pass its integrity check. Nothing was exported.")
        val payload = payloadJson(repo, excludeDrafts, redactCoords).toString().toByteArray(Charsets.UTF_8)
        val gz = AkosCrypto.gzip(payload)
        val container = AkosCrypto.encryptContainer(gz, password)
        try { ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(container); it.flush() } ?: throw BackupException("The backup location could not be opened.") } catch (e: BackupException) { throw e } catch (e: Exception) { throw BackupException("The backup could not be written. Check free space and try again.") }
        // Verify header, authentication, length and payload checksum by decrypting the file we just wrote.
        val back = try { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } } catch (_: Exception) { null } ?: throw BackupException("The backup was written but could not be reopened for verification.")
        if (!MessageDigest.isEqual(MessageDigest.getInstance("SHA-256").digest(container), MessageDigest.getInstance("SHA-256").digest(back))) throw BackupException("The backup file could not be verified after writing. Do not rely on it.")
        val plain = AkosCrypto.gunzipLimited(AkosCrypto.decryptContainer(back, password))
        val obj = JSONObject(String(plain, Charsets.UTF_8)); if (obj.optString("format") != "akos-backup") throw BackupException("The backup file could not be verified.")
        repo.logEvent("BACKUP_VERIFIED", "BACKUP", uri.toString(), idempotencyKey = "backup_verified:${D.now()}", newJson = JSONObject().put("bytes", container.size).toString())
        repo.updateSettings { it.copy(lastBackupAt = D.now()) }
        repo.logDiagnostic("BACKUP_EXPORTED", "backup", "Encrypted backup created and verified (${container.size} bytes)")
        return true
    }

    /**
     * Writes and verifies an encrypted pre-restore safety copy of the current data in app-private storage.
     * Uses the same backup password the user entered for the restore. Keeps the newest three copies.
     * Returns the file name, or null when no copy could be created or verified.
     */
    fun createSafetyBackup(ctx: Context, repo: Repository, password: String): String? {
        return try {
            val strength = PasswordStrength.estimate(password); if (strength.score < 3) return null
            val check = repo.db.integrityCheck(); if (check.lowercase() != "ok") return null
            val dir = File(ctx.filesDir, "safety_backups").apply { mkdirs() }
            val name = "AKOS_PreRestore_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")) + ".akos"
            val file = File(dir, name)
            val payload = payloadJson(repo).toString().toByteArray(Charsets.UTF_8)
            val container = AkosCrypto.encryptContainer(AkosCrypto.gzip(payload), password)
            file.writeBytes(container)
            val back = file.readBytes()
            if (!MessageDigest.isEqual(MessageDigest.getInstance("SHA-256").digest(container), MessageDigest.getInstance("SHA-256").digest(back))) { file.delete(); return null }
            val obj = JSONObject(String(AkosCrypto.gunzipLimited(AkosCrypto.decryptContainer(back, password)), Charsets.UTF_8))
            if (obj.optString("format") != "akos-backup") { file.delete(); return null }
            dir.listFiles { f -> f.isFile && f.name.endsWith(".akos") }?.sortedByDescending { it.lastModified() }?.drop(3)?.forEach { it.delete() }
            repo.logDiagnostic("SAFETY_BACKUP", "backup", "Pre-restore safety backup created and verified (${container.size} bytes)")
            name
        } catch (_: Exception) { null }
    }

    fun readBackup(ctx: Context, uri: Uri, password: String): BackupPayload {
        val bytes = try { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } } catch (_: Exception) { null } ?: throw BackupException("The backup file could not be opened.")
        BackupLimits.archiveSizeError(bytes.size.toLong())?.let { throw BackupException(it) }
        val (header, _) = AkosCrypto.readHeader(bytes)
        val gz = AkosCrypto.decryptContainer(bytes, password)
        val plain = AkosCrypto.gunzipLimited(gz)
        val root = try { JSONObject(String(plain, Charsets.UTF_8)) } catch (_: Exception) { throw BackupException("The backup payload is malformed.") }
        if (root.optString("format") != "akos-backup") throw BackupException("This file is not a Raad backup payload.")
        val bv = root.optInt("backup_version", 0); if (bv > 1) throw BackupException("This backup was created by a newer version of Raad. Update the app to restore it.")
        if (root.optInt("schema_version", 0) > AKDatabase.DB_VERSION) throw BackupException("This backup uses a newer database schema. Update the app to restore it.")
        val tables = root.optJSONObject("tables") ?: throw BackupException("The backup contains no data tables.")
        val attachments = root.optJSONObject("attachments") ?: JSONObject()
        BackupLimits.payloadError(tables, attachments)?.let { throw BackupException(it) }
        return BackupPayload(tables, attachments, header, root.optLong("created_at_utc", 0L), root.optString("app_version", ""))
    }

    fun replaceAll(repo: Repository, payload: BackupPayload) {
        repo.clearAllTables()
        repo.db.transaction {
            val tkeys = payload.tables.keys()
            while (tkeys.hasNext()) {
                val t = tkeys.next()
                if (!t.matches(Regex("[a-z_]+"))) continue
                val arr = payload.tables.optJSONArray(t) ?: continue
                for (i in 0 until arr.length()) { val row = arr.optJSONObject(i) ?: continue; repo.insertRawRow(t, row, "REPLACE") }
            }
        }
        repo.restoreAttachmentBytes(payload.attachments)
        repo.seedIfNeeded()
        repo.rebuildFts()
        repo.evaluateAchievements()
        repo.logEvent("RESTORE", "BACKUP", payload.createdAt.toString(), idempotencyKey = "restore:${D.now()}", origin = "RESTORE")
    }

    data class Conflict(val key: String, val table: String, val typeLabel: String, val title: String, val kind: String, val local: JSONObject, val backup: JSONObject)
    data class MergePlan(val newRows: List<Pair<String, JSONObject>>, val identical: Int, val conflicts: List<Conflict>) { val summary: String get() = "${newRows.size} new, $identical identical, ${conflicts.size} conflicts" }
    private fun typeLabelFor(table: String): String = when (table) {
        "journal_entries" -> "Journal entries"; "fragments" -> "Fragments"; "tasks" -> "Tasks"; "projects" -> "Projects"; "habits" -> "Habits"; "routines" -> "Routines"; "goals" -> "Goals"
        "prayer_records" -> "Prayer records"; "reviews" -> "Reviews"; "journal_collections" -> "Collections"; "tags" -> "Tags"; "moods" -> "Moods"; "templates" -> "Templates"; "location_profiles" -> "Locations"; "reminders" -> "Reminders"; "activity_events" -> "Activity events"
        else -> table.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
    private fun titleFor(table: String, row: JSONObject): String = (row.optString("title").ifEmpty { null } ?: row.optString("name").ifEmpty { null } ?: row.optString("label").ifEmpty { null } ?: row.optString("key").ifEmpty { null } ?: row.optString("prayer_type").ifEmpty { null } ?: keyString(table, row)).take(80).ifBlank { "Untitled" }

    fun buildMergePlan(repo: Repository, payload: BackupPayload): MergePlan {
        val newRows = ArrayList<Pair<String, JSONObject>>(); var identical = 0; val conflicts = ArrayList<Conflict>()
        val tomb = repo.db.query("SELECT record_type, record_id FROM tombstones") { it.str("record_type") to it.str("record_id") }.toSet()
        val tombTables = mapOf("journal_entries" to "JOURNAL_ENTRY", "fragments" to "FRAGMENT", "tasks" to "TASK", "projects" to "PROJECT", "habits" to "HABIT", "routines" to "ROUTINE", "goals" to "GOAL")
        val tkeys = payload.tables.keys()
        while (tkeys.hasNext()) {
            val table = tkeys.next(); if (!table.matches(Regex("[a-z_]+"))) continue
            val arr = payload.tables.optJSONArray(table) ?: continue
            val pks = pkFor(table)
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue; val key = keyString(table, row)
                val where = pks.joinToString(" AND ") { "\"$it\" = ?" }; val args = pks.map { row.optString(it) }.toTypedArray()
                val local = repo.db.queryOne("SELECT * FROM \"$table\" WHERE $where", *args) { c -> rowFromCursor(c) }
                if (local == null) {
                    val tombType = tombTables[table]; val rid = row.optString("id")
                    if (tombType != null && Pair(tombType, rid) in tomb) conflicts.add(Conflict("$table|$key", table, typeLabelFor(table), titleFor(table, row), "DELETED_HERE", JSONObject(), row))
                    else newRows.add(table to row)
                } else if (local.toString() == row.toString()) identical++
                else conflicts.add(Conflict("$table|$key", table, typeLabelFor(table), titleFor(table, row), "DIFFERENT", local, row))
            }
        }
        return MergePlan(newRows, identical, conflicts)
    }
    private fun rowFromCursor(c: android.database.Cursor): JSONObject {
        val o = JSONObject()
        for (i in 0 until c.columnCount) { val n = c.getColumnName(i); when (c.getType(i)) { android.database.Cursor.FIELD_TYPE_NULL -> o.put(n, JSONObject.NULL); android.database.Cursor.FIELD_TYPE_INTEGER -> o.put(n, c.getLong(i)); android.database.Cursor.FIELD_TYPE_FLOAT -> o.put(n, c.getDouble(i)); android.database.Cursor.FIELD_TYPE_BLOB -> o.put(n, JSONObject().put("__blob__", android.util.Base64.encodeToString(c.getBlob(i), android.util.Base64.NO_WRAP))); else -> o.put(n, c.getString(i)) } }
        return o
    }

    /** Applies the merge in one transaction. Decisions map conflict.key -> MINE | BACKUP | BOTH | RESTORE | SKIP. */
    fun applyMerge(repo: Repository, payload: BackupPayload, plan: MergePlan, decisions: Map<String, String>): Int {
        var applied = 0
        val titleCol = mapOf("journal_entries" to "title", "tasks" to "title", "projects" to "name", "habits" to "name", "routines" to "name", "goals" to "title")
        repo.db.transaction {
            plan.newRows.forEach { (t, row) -> applied += repo.insertRawRow(t, row, "IGNORE").coerceAtLeast(0) }
            plan.conflicts.forEach { c ->
                val d = decisions[c.key] ?: if (c.kind == "DELETED_HERE") "SKIP" else "MINE"
                when (d) {
                    "BACKUP" -> { applied += repo.insertRawRow(c.table, c.backup, "REPLACE").coerceAtLeast(0) }
                    "RESTORE" -> { applied += repo.insertRawRow(c.table, c.backup, "IGNORE").coerceAtLeast(0); if (c.table in tombTablesValues) repo.db.delete("tombstones", "record_id = ?", c.backup.optString("id")) }
                    "BOTH" -> {
                        val copy = JSONObject(c.backup.toString()); if (pkFor(c.table) == listOf("id") && copy.has("id")) {
                            copy.put("id", D.uuid()); titleCol[c.table]?.let { tc -> copy.put(tc, (copy.optString(tc).ifBlank { "Untitled" } + " (restored copy)").take(200)) }
                            if (copy.has("created_at_utc")) copy.put("created_at_utc", D.now()); if (copy.has("updated_at_utc")) copy.put("updated_at_utc", D.now())
                            applied += repo.insertRawRow(c.table, copy, "IGNORE").coerceAtLeast(0)
                        }
                    }
                    "MINE", "SKIP" -> {}
                }
            }
        }
        repo.restoreAttachmentBytes(payload.attachments)
        repo.seedIfNeeded()
        repo.rebuildFts()
        repo.evaluateAchievements()
        repo.logEvent("MERGE", "BACKUP", payload.createdAt.toString(), idempotencyKey = "merge:${D.now()}", origin = "RESTORE")
        return applied
    }
    private val tombTablesValues = setOf("journal_entries", "fragments", "tasks", "projects", "habits", "routines", "goals")

    // ================= Plaintext exports =================
    fun buildJsonV1(repo: Repository, includePrivate: Boolean = false, includeCoords: Boolean = false): JSONObject {
        val records = JSONArray()
        fun add(id: String, type: String, createdAt: Long, updatedAt: Long, localDate: String?, payload: JSONObject, links: JSONArray = JSONArray()) { records.put(JSONObject().put("id", id).put("type", type).put("created_at_utc", iso(createdAt)).put("updated_at_utc", iso(updatedAt)).put("local_date", localDate ?: JSONObject.NULL).put("payload", payload).put("links", links)) }
        fun linksOf(type: String, id: String): JSONArray { val arr = JSONArray(); repo.linksFor(type, id).filter { it.outgoing }.forEach { l -> arr.put(JSONObject().put("target_type", l.otherType).put("target_id", l.otherId).put("link_type", l.linkType)) }; return arr }
        repo.db.query("SELECT * FROM journal_entries WHERE record_state != 'TRASHED' ${if (includePrivate) "" else "AND is_private = 0"}", map = { c ->
            val id = c.str("id")
            val p = JSONObject().put("title", c.str("title")).put("body", c.str("body")).put("entry_type_id", c.str("entry_type_id")).put("collection_id", c.strN("collection_id")).put("mood_id", c.strN("mood_id")).put("is_favourite", c.boo("is_favourite")).put("is_pinned", c.boo("is_pinned")).put("private", c.boo("is_private")).put("word_count", c.intg("word_count")).put("tags", JSONArray(repo.tagsForRecord("JOURNAL_ENTRY", id)))
            if (includeCoords) p.put("location_label", c.strN("location_label"))
            val links = JSONArray(); repo.linksFor("JOURNAL_ENTRY", id).filter { it.outgoing }.forEach { l -> links.put(JSONObject().put("target_type", l.otherType).put("target_id", l.otherId).put("link_type", l.linkType)) }
            add(id, "JOURNAL_ENTRY", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("local_date"), p, links)
        })
        repo.db.query("SELECT * FROM fragments WHERE record_state != 'TRASHED'", map = { c -> val fid = c.str("id"); add(fid, "FRAGMENT", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("local_date"), JSONObject().put("title", c.str("title")).put("body", c.str("body")).put("is_favourite", c.boo("is_favourite")).put("collection_id", c.strN("collection_id")).put("converted_entry_id", c.strN("converted_entry_id")).put("tags", JSONArray(repo.tagsForRecord("FRAGMENT", fid))), linksOf("FRAGMENT", fid)) })
        repo.db.query("SELECT * FROM tasks WHERE record_state != 'TRASHED'", map = { c ->
            val tid = c.str("id"); val cats = JSONArray(); repo.db.query("SELECT cat.name AS name FROM task_category_links l JOIN task_categories cat ON cat.id = l.category_id WHERE l.task_id = ?", tid) { cats.put(it.str("name")) }
            add(tid, "TASK", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.strN("due_local_date"), JSONObject().put("title", c.str("title")).put("description", c.str("description")).put("status", c.str("status")).put("priority", c.str("priority")).put("project_id", c.strN("project_id")).put("parent_task_id", c.strN("parent_task_id")).put("start_local_date", c.strN("start_local_date")).put("due_time", c.strN("due_time")).put("completed_at_utc", c.lngN("completed_at_utc")).put("recurrence_type", c.strN("recurrence_type")).put("is_pinned", c.boo("is_pinned")).put("tags", JSONArray(repo.tagsForRecord("TASK", tid))).put("categories", cats), linksOf("TASK", tid))
        })
        repo.db.query("SELECT * FROM projects WHERE record_state != 'TRASHED'", map = { c -> val pid = c.str("id"); add(pid, "PROJECT", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.strN("target_local_date"), JSONObject().put("name", c.str("name")).put("description", c.str("description")).put("status", c.str("status")).put("colour_key", c.str("colour_key")).put("start_local_date", c.strN("start_local_date")), linksOf("PROJECT", pid)) })
        repo.db.query("SELECT * FROM habits WHERE record_state != 'TRASHED'", map = { c -> val hid = c.str("id"); add(hid, "HABIT", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("start_local_date"), JSONObject().put("name", c.str("name")).put("description", c.str("description")).put("lifecycle_state", c.str("lifecycle_state")).put("end_local_date", c.strN("end_local_date")), linksOf("HABIT", hid)) })
        repo.db.query("SELECT * FROM routines WHERE record_state != 'TRASHED'", map = { c ->
            val rid = c.str("id"); val steps = JSONArray(); repo.db.query("SELECT id, title, sort_order, linked_record_type, linked_record_id, also_record_habit FROM routine_steps WHERE routine_id = ? ORDER BY sort_order", rid) { steps.put(JSONObject().put("id", it.str("id")).put("title", it.str("title")).put("sort_order", it.intg("sort_order")).put("linked_record_type", it.strN("linked_record_type") ?: JSONObject.NULL).put("linked_record_id", it.strN("linked_record_id") ?: JSONObject.NULL).put("also_record_habit", it.boo("also_record_habit"))) }
            add(rid, "ROUTINE", c.lng("created_at_utc"), c.lng("updated_at_utc"), null, JSONObject().put("name", c.str("name")).put("description", c.str("description")).put("lifecycle_state", c.str("lifecycle_state")).put("steps", steps), linksOf("ROUTINE", rid))
        })
        repo.db.query("SELECT * FROM goals WHERE record_state != 'TRASHED'", map = { c ->
            val gid = c.str("id"); val ms = JSONArray(); repo.db.query("SELECT id, title, target_value, due_local_date, completed_at_utc, sort_order FROM goal_milestones WHERE goal_id = ? ORDER BY sort_order", gid) { ms.put(JSONObject().put("id", it.str("id")).put("title", it.str("title")).put("target_value", it.dblN("target_value") ?: JSONObject.NULL).put("due_local_date", it.strN("due_local_date") ?: JSONObject.NULL).put("completed_at_utc", it.lngN("completed_at_utc") ?: JSONObject.NULL).put("done", it.lngN("completed_at_utc") != null).put("sort_order", it.intg("sort_order"))) }
            val logs = JSONArray(); repo.db.query("SELECT local_date, delta, value_after FROM goal_progress_log WHERE goal_id = ? ORDER BY local_date", gid) { logs.put(JSONObject().put("local_date", it.str("local_date")).put("delta", it.dbl("delta")).put("value_after", it.dblN("value_after") ?: JSONObject.NULL)) }
            add(gid, "GOAL", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.strN("target_local_date"), JSONObject().put("title", c.str("title")).put("description", c.str("description")).put("lifecycle_state", c.str("lifecycle_state")).put("progress_type", c.str("progress_type")).put("target_value", c.dbl("target_value")).put("current_value", c.dbl("current_value")).put("unit_label", c.strN("unit_label")).put("recurring_target", c.strN("recurring_target_json") ?: JSONObject.NULL).put("progress_log", logs).put("milestones", ms), linksOf("GOAL", gid))
        })
        repo.db.query("SELECT * FROM prayer_records", map = { c -> add(c.str("id"), "PRAYER_RECORD", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("prayer_day_local_date"), JSONObject().put("prayer_type", c.str("prayer_type")).put("status", c.str("status")).put("actual_time_utc", c.lngN("actual_time_utc")).put("qasr", c.boo("qasr")).put("note", c.strN("notes_document_json"))) })
        repo.db.query("SELECT * FROM reviews", map = { c -> add(c.str("id"), "REVIEW", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("period_start_local_date"), JSONObject().put("period_type", c.str("period_type")).put("period_end", c.str("period_end_local_date")).put("status", c.str("status")).put("reflection", c.str("reflection_json"))) })
        repo.db.query("SELECT * FROM voluntary_prayer_records", map = { c -> add(c.str("id"), "VOLUNTARY_PRAYER_RECORD", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("prayer_day_local_date"), JSONObject().put("type_id", c.str("type_id")).put("sequence", c.intg("sequence")).put("state", c.str("state")).put("rakahs_performed", c.intg("rakahs_performed")).put("performed_at_utc", c.lngN("performed_at_utc")).put("note", c.strN("note_document_json")).put("timetable_snapshot_id", c.strN("timetable_snapshot_id"))) })
        repo.db.query("SELECT * FROM qada_records", map = { c -> add(c.str("id"), "QADA_RECORD", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("local_date"), JSONObject().put("original_prayer_record_id", c.str("original_prayer_record_id")).put("made_up_at_utc", c.lng("made_up_at_utc")).put("actual_time_utc", c.lngN("actual_time_utc")).put("note", c.strN("note_document_json")).put("removed_at_utc", c.lngN("removed_at_utc"))) })
        repo.db.query("SELECT * FROM habit_occurrences", map = { c -> add(c.str("id"), "HABIT_OCCURRENCE", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("scheduled_local_date"), JSONObject().put("habit_id", c.str("habit_id")).put("habit_version_id", c.str("habit_version_id")).put("occurrence_slot", c.intg("occurrence_slot")).put("outcome", c.str("outcome")).put("value_total", c.dblN("value_total") ?: JSONObject.NULL).put("unit_label_snapshot", c.strN("unit_label_snapshot") ?: JSONObject.NULL).put("completed_at_utc", c.lngN("completed_at_utc") ?: JSONObject.NULL).put("origin", c.str("origin")).put("is_backfilled", c.boo("is_backfilled"))) })
        repo.db.query("SELECT * FROM routine_completions", map = { c -> add(c.str("id"), "ROUTINE_COMPLETION", c.lng("completed_at_utc"), c.lng("completed_at_utc"), c.str("scheduled_local_date"), JSONObject().put("routine_id", c.str("routine_id")).put("session_id", c.strN("session_id") ?: JSONObject.NULL).put("completed_at_utc", c.lng("completed_at_utc")).put("origin", c.str("origin"))) })
        repo.db.query("SELECT * FROM routine_sessions", map = { c -> add(c.str("id"), "ROUTINE_SESSION", c.lng("created_at_utc"), c.lng("updated_at_utc"), c.str("scheduled_local_date"), JSONObject().put("routine_id", c.str("routine_id")).put("state", c.str("state")).put("started_at_utc", c.lngN("started_at_utc") ?: JSONObject.NULL).put("ended_at_utc", c.lngN("ended_at_utc") ?: JSONObject.NULL).put("paused_total_ms", c.lng("paused_total_ms"))) })
        val manifest = JSONArray(); repo.db.query("SELECT id, display_name, mime_type, byte_size FROM attachments", map = { c -> manifest.put(JSONObject().put("id", c.str("id")).put("name", c.str("display_name")).put("mime", c.str("mime_type")).put("bytes", c.lng("byte_size"))) })
        return JSONObject().apply {
            put("format", "Raad JSON v1"); put("schema_version", 1); put("app_version", Content.APP_VERSION); put("exported_at_utc", iso(D.now())); put("timezone", ZoneId.systemDefault().id)
            put("records", records); put("attachments_manifest", manifest)
            // Label definitions and task reminders travel alongside the records so a reader can resolve references.
            fun rows(sql: String, cols: List<String>): JSONArray { val arr = JSONArray(); repo.db.query(sql) { c -> val o = JSONObject(); cols.forEach { col -> val i = c.getColumnIndexOrThrow(col); o.put(col, if (c.isNull(i)) JSONObject.NULL else c.getString(i)) }; arr.put(o) }; return arr }
            put("collections", rows("SELECT id, name, description, colour_key, is_hidden, sort_order, record_state FROM journal_collections", listOf("id", "name", "description", "colour_key", "is_hidden", "sort_order", "record_state")))
            put("entry_types", rows("SELECT id, name, icon_key, is_system, record_state FROM journal_entry_types", listOf("id", "name", "icon_key", "is_system", "record_state")))
            put("moods", rows("SELECT id, label, icon_key, sort_order, record_state FROM moods", listOf("id", "label", "icon_key", "sort_order", "record_state")))
            put("tags", rows("SELECT id, name, record_state FROM tags", listOf("id", "name", "record_state")))
            put("task_categories", rows("SELECT id, name, colour_key, record_state FROM task_categories", listOf("id", "name", "colour_key", "record_state")))
            put("reminders", rows("SELECT id, owner_type, owner_id, reminder_type, offset_seconds, local_datetime, local_time, is_enabled FROM reminders", listOf("id", "owner_type", "owner_id", "reminder_type", "offset_seconds", "local_datetime", "local_time", "is_enabled")))
        }
    }
    private fun iso(ms: Long): String = Instant.ofEpochMilli(ms).toString()
    fun writeText(ctx: Context, uri: Uri, text: String): Boolean = try { ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }; true } catch (_: Exception) { false }

    fun writeZip(ctx: Context, uri: Uri, files: Map<String, String>): Boolean = try {
        BackupLimits.safeZipEntryNamesError(files.keys)?.let { throw BackupException(it) }
        ctx.contentResolver.openOutputStream(uri, "wt")?.use { os -> ZipOutputStream(os).use { zip -> files.forEach { (name, content) -> zip.putNextEntry(ZipEntry(name)); zip.write(content.toByteArray(Charsets.UTF_8)); zip.closeEntry() } } }; true
    } catch (_: Exception) { false }

    fun exportCsvZip(ctx: Context, repo: Repository, uri: Uri, includePrivate: Boolean): Boolean {
        val files = LinkedHashMap<String, String>()
        val manifest = JSONObject().put("format", "Raad CSV export").put("exported_at_utc", iso(D.now())).put("schema_version", 1)
        val tables = listOf("journal_entries" to listOf("id", "title", "body", "entry_type_id", "collection_id", "mood_id", "is_private", "local_date", "word_count", "record_state", "created_at_utc", "updated_at_utc"), "tasks" to listOf("id", "title", "description", "status", "priority", "project_id", "parent_task_id", "due_local_date", "due_time", "completed_at_utc", "record_state", "created_at_utc", "updated_at_utc"), "projects" to listOf("id", "name", "description", "status", "colour_key", "start_local_date", "target_local_date", "record_state"), "habits" to listOf("id", "name", "description", "lifecycle_state", "start_local_date", "current_version_id", "record_state"), "routines" to listOf("id", "name", "description", "lifecycle_state", "record_state"), "goals" to listOf("id", "title", "description", "lifecycle_state", "progress_type", "target_value", "current_value", "unit_label", "recurring_target_json", "target_local_date", "record_state"), "prayer_records" to listOf("id", "prayer_day_local_date", "prayer_type", "status", "actual_time_utc", "qasr", "timetable_snapshot_id", "created_at_utc", "updated_at_utc"), "voluntary_prayer_records" to listOf("id", "type_id", "prayer_day_local_date", "state", "rakahs_performed", "performed_at_utc"), "qada_records" to listOf("id", "original_prayer_record_id", "made_up_at_utc", "local_date", "removed_at_utc"), "reviews" to listOf("id", "period_type", "period_start_local_date", "period_end_local_date", "status", "reflection_json"))
        val allTables = ArrayList<Pair<String, List<String>>>(tables)
        // Auxiliary tables are exported with the columns discovered from the live schema.
        listOf("tags", "record_tags", "journal_collections", "journal_entry_types", "moods", "task_categories", "task_category_links", "record_links", "reminders", "routine_steps", "goal_milestones", "goal_progress_log", "habit_versions", "routine_completions").forEach { aux ->
            val cols = ArrayList<String>(); repo.db.query("PRAGMA table_info(\"$aux\")") { cols.add(it.getString(1)) }
            if (cols.isNotEmpty()) allTables.add(aux to cols)
        }
        allTables.forEach { (t, cols) ->
            val sb = StringBuilder(); sb.append(cols.joinToString(",")).append("\n")
            val where = if (t == "journal_entries" && !includePrivate) " WHERE is_private = 0" else ""
            repo.db.query("SELECT ${cols.joinToString(",")} FROM $t$where", map = { c ->
                sb.append(cols.joinToString(",") { col ->
                    val i = c.getColumnIndexOrThrow(col)
                    when { c.isNull(i) -> ""; c.getType(i) == android.database.Cursor.FIELD_TYPE_INTEGER || c.getType(i) == android.database.Cursor.FIELD_TYPE_FLOAT -> c.getString(i); else -> "\"" + c.getString(i).replace("\"", "\"\"") + "\"" }
                }).append("\n")
            })
            files["$t.csv"] = sb.toString(); manifest.put("row_counts", JSONObject(manifest.optJSONObject("row_counts")?.toString() ?: "{}").put(t, repo.db.scalarLong("SELECT COUNT(*) FROM $t$where") ?: 0))
        }
        files["manifest.json"] = manifest.toString(2)
        return writeZip(ctx, uri, files)
    }

    fun exportMarkdownZip(ctx: Context, repo: Repository, uri: Uri, includePrivate: Boolean): Boolean {
        val files = LinkedHashMap<String, String>()
        repo.db.query("SELECT * FROM journal_entries WHERE record_state != 'TRASHED' ${if (includePrivate) "" else "AND is_private = 0"} ORDER BY local_date", map = { c ->
            val id = c.str("id"); val typeName = repo.db.scalarString("SELECT name FROM journal_entry_types WHERE id = ?", c.str("entry_type_id")) ?: "Daily Journal"
            val tags = repo.tagsForRecord("JOURNAL_ENTRY", id).joinToString(", ") { "\"$it\"" }
            val collection = c.strN("collection_id")?.let { cid -> repo.db.scalarString("SELECT name FROM journal_collections WHERE id = ?", cid) } ?: ""
            val title = c.str("title").replace("\"", "\\\"")
            val fm = "---\nid: ${c.str("id")}\ntype: \"${typeName.replace("\"", "\\\"")}\"\ntitle: \"$title\"\ncreated_at: ${iso(c.lng("created_at_utc"))}\nupdated_at: ${iso(c.lng("updated_at_utc"))}\nlocal_date: ${c.str("local_date")}\ntags: [$tags]\nmood: \"${c.strN("mood_id") ?: ""}\"\nprivate: ${c.boo("is_private")}\ncollection: \"${collection.replace("\"", "\\\"")}\"\nschema_version: 1\n---\n\n"
            val name = "journal/${c.str("local_date")}_${id.take(8)}.md"
            files[name] = fm + c.str("body")
        })
        if (files.isEmpty()) files["journal/README.md"] = "# Raad journal export\n\nNo plaintext entries were included in this export."
        files["README.txt"] = "Raad Markdown journal export\nExported: ${iso(D.now())}\n\nThis export is NOT encrypted. Anyone with access to this file may be able to read it. Encrypted .akos backups are recommended."
        return writeZip(ctx, uri, files)
    }

    fun exportTextFile(ctx: Context, uri: Uri, content: String): Boolean = writeText(ctx, uri, content)

    // ================= Markdown / text import =================
    data class ImportItem(val fileName: String, val title: String, val body: String, val typeName: String?, val tags: List<String>, val localDate: String, val createdAt: Long, val existingId: String?, val duplicate: Boolean, val unknownKeys: List<String>, val include: Boolean = true)
    fun parseMarkdownImport(ctx: Context, repo: Repository, uris: List<Uri>): List<ImportItem> {
        val out = ArrayList<ImportItem>()
        uris.take(500).forEach { uri ->
            val bytes = try { ctx.contentResolver.openInputStream(uri)?.use { input -> val buf = ByteArrayOutputStream(); val tmp = ByteArray(8192); var total = 0; while (true) { val n = input.read(tmp); if (n < 0) break; total += n; if (total > 5 * 1024 * 1024) break; buf.write(tmp, 0, n) }; buf.toByteArray() } } catch (_: Exception) { null } ?: return@forEach
            if (bytes.size > 5 * 1024 * 1024) return@forEach
            var text = String(bytes, Charsets.UTF_8).replace("\r\n", "\n")
            var name = "Untitled"; try { ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: name } } catch (_: Exception) {}
            var meta = HashMap<String, String>(); var unknown = ArrayList<String>()
            if (text.startsWith("---\n")) {
                val end = text.indexOf("\n---", 4)
                if (end > 0) {
                    val head = text.substring(4, end); text = text.substring(end + 4).trimStart('\n')
                    val known = setOf("id", "type", "title", "created_at", "updated_at", "local_date", "tags", "mood", "private", "collection_id", "collection", "schema_version")
                    head.lines().forEach { line ->
                        val i = line.indexOf(':'); if (i <= 0) return@forEach
                        val k = line.substring(0, i).trim(); var v = line.substring(i + 1).trim()
                        if (v.startsWith("\"") && v.endsWith("\"") && v.length >= 2) v = v.substring(1, v.length - 1).replace("\\\"", "\"").replace("\\n", "\n")
                        meta[k] = v; if (k !in known) unknown.add(k)
                    }
                }
            }
            val tags = meta["tags"]?.trim('[', ']')?.split(',')?.map { it.trim().trim('"') }?.filter { it.isNotEmpty() } ?: emptyList()
            val title = meta["title"]?.takeIf { it.isNotBlank() } ?: name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim().ifBlank { "Untitled" }
            val created = meta["created_at"]?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: D.now()
            val date = meta["local_date"]?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: D.dateOf(created)
            val declaredId = meta["id"]?.takeIf { it.matches(Regex("[0-9a-fA-F-]{36}")) }
            val dupById = declaredId?.let { repo.getEntry(it) != null } == true
            val dupByTitleDate = repo.db.scalarLong("SELECT COUNT(*) FROM journal_entries WHERE title = ? AND local_date = ?", title.take(200), date) ?: 0 > 0
            out.add(ImportItem(name, title.take(200), text.take(1_000_000), meta["type"], tags.take(20), date, created, declaredId, dupById || dupByTitleDate, unknown.distinct()))
        }
        return out
    }

    /** Commits previewed imports directly (preserving original timestamps) and writes one IMPORT summary event. */
    fun commitMarkdownImport(repo: Repository, items: List<ImportItem>): Int {
        var n = 0
        val typeByName = repo.entryTypes(true).associateBy { it.name.lowercase() }
        repo.db.transaction {
            items.filter { it.include }.forEach { item ->
                if (item.existingId != null && repo.getEntry(item.existingId) != null) return@forEach
                val typeId = item.typeName?.let { typeByName[it.lowercase()]?.id } ?: repo.db.scalarString("SELECT id FROM journal_entry_types WHERE id = 'type_daily'") ?: "type_daily"
                val id = item.existingId ?: D.uuid(); val now = D.now()
                try {
                    repo.db.insert("journal_entries", mapOf("id" to id, "title" to item.title, "body" to item.body, "body_document_json" to JSONObject().put("plain", item.body).toString(), "plain_text_search" to item.body, "entry_type_id" to typeId, "collection_id" to null, "mood_id" to null, "is_private" to 0, "is_pinned" to 0, "is_favourite" to 0, "local_date" to item.localDate, "timezone_id" to ZoneId.systemDefault().id, "rollover_minutes" to repo.loadSettings().rolloverMinutes, "published_at_utc" to item.createdAt, "version_number" to 1, "word_count" to D.wordCount(item.body), "created_at_utc" to item.createdAt, "updated_at_utc" to item.createdAt, "record_state" to "ACTIVE", "archived_at_utc" to null, "trashed_at_utc" to null))
                    repo.db.insert("journal_versions", mapOf("id" to D.uuid(), "entry_id" to id, "version_number" to 1, "body" to item.body, "title_snapshot" to item.title, "word_count" to D.wordCount(item.body), "saved_at_utc" to now, "change_origin" to "IMPORT"))
                    repo.setRecordTags("JOURNAL_ENTRY", id, item.tags)
                    n++
                } catch (_: Exception) {}
            }
            if (n > 0) repo.logEvent("IMPORT_SUMMARY", "IMPORT", D.uuid().toString(), idempotencyKey = "import:${D.now()}", origin = "IMPORT", newJson = JSONObject().put("count", n).toString())
        }
        return n
    }

    fun feedbackReport(repo: Repository, includeDiagnostics: Boolean, message: String): String {
        val sb = StringBuilder()
        sb.appendLine("Raad feedback report"); sb.appendLine("App: ${Content.APP_VERSION} (build 1)"); sb.appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android API ${android.os.Build.VERSION.SDK_INT}"); sb.appendLine("Date: ${iso(D.now())}"); sb.appendLine(); sb.appendLine("Message:"); sb.appendLine(message.take(4000)); sb.appendLine()
        if (includeDiagnostics) { sb.appendLine("Diagnostics (no journal content, passcodes, keys or coordinates):"); repo.diagnostics().take(50).forEach { (h, m) -> sb.appendLine("• $h: ${m.take(200)}") } }
        return sb.toString()
    }
}
