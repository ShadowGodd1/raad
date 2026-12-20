package com.adnan.akos.core

import org.json.JSONObject

/**
 * Pure (Android-free) validation helpers for .akos containers, backup payloads and archive exports.
 * Used by Backup.kt at the boundaries where untrusted backup data is parsed, and exercised directly
 * by the JVM safety/fuzz tests. Every helper is total: hostile input produces an error message (or
 * null when valid), never an exception.
 */
object BackupLimits {
    const val MAGIC = "AKOSBAK1"
    const val FORMAT_VERSION = 1
    const val KDF_ARGON2ID = 1

    /** Archive size limit (2 GiB). */
    const val MAX_ARCHIVE_BYTES: Long = 2L * 1024 * 1024 * 1024
    /** Maximum number of records across all tables in a backup payload. */
    const val MAX_RECORDS: Long = 100_000L
    /** Maximum number of embedded attachments in a backup payload. */
    const val MAX_ATTACHMENTS: Int = 1_000
    /** Maximum uncompressed payload size (4 GiB). */
    const val MAX_UNCOMPRESSED_BYTES: Long = 4L * 1024 * 1024 * 1024
    /** Maximum decoded size of a single attachment (100 MiB). */
    const val MAX_ATTACHMENT_BYTES: Long = 100L * 1024 * 1024
    /** Maximum allowed uncompressed:compressed ratio (100:1). */
    const val MAX_COMPRESSION_RATIO: Long = 100L
    /** Default per-call limit used by AkosCrypto.gunzipLimited (512 MiB). */
    const val DEFAULT_GUNZIP_LIMIT: Int = 512 * 1024 * 1024

    /** Argon2id header bounds. */
    const val MIN_MEMORY_KIB: Int = 1_024
    const val MAX_MEMORY_KIB: Int = 524_288
    const val MIN_ITERATIONS: Int = 1
    const val MAX_ITERATIONS: Int = 10
    const val MIN_PARALLELISM: Int = 1
    const val MAX_PARALLELISM: Int = 8
    /** Salt length bounds. */
    const val MIN_SALT_BYTES: Int = 16
    const val MAX_SALT_BYTES: Int = 64
    /** Maximum accepted archive entry name length. */
    const val MAX_ENTRY_NAME_LENGTH: Int = 255

    // ================= .akos header =================

    /** Returns a user-facing error for an unsupported or out-of-range header, or null when acceptable. */
    fun headerError(version: Int, kdf: Int, memoryKiB: Int, iterations: Int, parallelism: Int): String? = when {
        version != FORMAT_VERSION -> if (version > FORMAT_VERSION) "This backup was created by a newer version of Raad. Update the app to restore it." else "Unsupported backup version."
        kdf != KDF_ARGON2ID -> "Unsupported backup key derivation."
        memoryKiB < MIN_MEMORY_KIB || memoryKiB > MAX_MEMORY_KIB -> "Backup header requests an unsupported memory size and was rejected."
        iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS -> "Backup header requests too many iterations and was rejected."
        parallelism < MIN_PARALLELISM || parallelism > MAX_PARALLELISM -> "Backup header requests invalid parallelism and was rejected."
        else -> null
    }

    fun saltLengthError(saltLen: Int): String? = if (saltLen in MIN_SALT_BYTES..MAX_SALT_BYTES) null else "Backup header is malformed."

    /** Upper-bound work guard used before Argon2id derivation (matches the historical check in AkosCrypto.argon2id). */
    fun argon2WorkError(memoryKiB: Int, iterations: Int, parallelism: Int): String? =
        if (memoryKiB > MAX_MEMORY_KIB || iterations > MAX_ITERATIONS || parallelism > MAX_PARALLELISM) "Backup header requests too much work and was rejected." else null

    // ================= Container / decompression =================

    fun archiveSizeError(sizeBytes: Long): String? =
        if (sizeBytes < 0L || sizeBytes > MAX_ARCHIVE_BYTES) "Backup is larger than the 2 GiB limit." else null

    fun ciphertextLengthError(ciphertextBytes: Long): String? =
        if (ciphertextBytes < 1L || ciphertextBytes > MAX_ARCHIVE_BYTES || ciphertextBytes > Int.MAX_VALUE) "Backup header has an invalid length." else null

    /** Checks cumulative decompressed bytes against [limit] (defaults to the 4 GiB safety ceiling). */
    fun uncompressedSizeError(totalBytes: Long, limit: Long = MAX_UNCOMPRESSED_BYTES): String? =
        if (totalBytes < 0L || limit < 0L || totalBytes > limit) "Backup payload exceeds the safety limit." else null

    /** Rejects payloads whose uncompressed size exceeds [MAX_COMPRESSION_RATIO] times the compressed size (exactly 100:1 is allowed). */
    fun compressionRatioError(compressedBytes: Long, uncompressedBytes: Long): String? {
        if (compressedBytes < 0L || uncompressedBytes < 0L) return "Backup header has an invalid length."
        if (uncompressedBytes == 0L) return null
        val allowed = if (compressedBytes > Long.MAX_VALUE / MAX_COMPRESSION_RATIO) Long.MAX_VALUE else compressedBytes * MAX_COMPRESSION_RATIO
        return if (uncompressedBytes > allowed) "Backup exceeds the 100:1 compression ratio safety limit." else null
    }

    // ================= Payload limits =================

    fun attachmentCountError(count: Int): String? =
        if (count < 0 || count > MAX_ATTACHMENTS) "The backup contains more than 1,000 attachments and was rejected." else null

    fun attachmentSizeError(byteSize: Long): String? =
        if (byteSize < 0L || byteSize > MAX_ATTACHMENT_BYTES) "The backup contains an attachment larger than the 100 MiB limit and was rejected." else null

    fun recordCountError(totalRecords: Long): String? =
        if (totalRecords < 0L || totalRecords > MAX_RECORDS) "The backup contains more than 100,000 records and was rejected." else null

    /** Adds a table's record count without integer overflow. */
    fun addRecordCount(current: Long, adding: Int): Long {
        if (adding <= 0) return if (current < 0L) 0L else current
        val base = if (current < 0L) 0L else current
        return if (base > Long.MAX_VALUE - adding) Long.MAX_VALUE else base + adding
    }

    /**
     * Validates the parsed "tables" and "attachments" objects of a backup payload.
     * Returns the same user-facing error messages previously thrown by readBackup, or null when valid.
     */
    fun payloadError(tables: JSONObject?, attachments: JSONObject?): String? {
        if (tables == null) return "The backup contains no data tables."
        attachments?.let { a -> attachmentCountError(a.length())?.let { return it } }
        var count = 0L
        val keys = tables.keys()
        while (keys.hasNext()) {
            val table = keys.next()
            val arr = tables.optJSONArray(table) ?: return "The backup contains a malformed table."
            count = addRecordCount(count, arr.length())
            recordCountError(count)?.let { return it }
        }
        return null
    }

    // ================= Archive entry names =================

    data class ZipEntryMeta(val name: String, val isSymlink: Boolean = false, val uncompressedSize: Long = 0L)

    /**
     * Validates a single archive entry name. Accepts relative forward-slash paths such as
     * "journal/2026-12-20_abcd1234.md" and "journal/", rejects empty names, NUL/control characters,
     * backslashes, absolute paths, drive letters, "." / ".." segments and empty segments.
     */
    fun safeEntryNameError(name: String): String? {
        if (name.isEmpty()) return "Backup archive contains an empty entry name."
        if (name.length > MAX_ENTRY_NAME_LENGTH) return "Backup archive contains an entry name that is too long."
        if (name.any { it == '\u0000' || it.code < 0x20 || it.code == 0x7f }) return "Backup archive contains an entry name with control characters."
        if (name.indexOf('\\') >= 0) return "Backup archive contains an entry name with a backslash."
        if (name.startsWith("/")) return "Backup archive contains an absolute path and was rejected."
        if (name.length >= 2 && name[1] == ':' && name[0].isLetter()) return "Backup archive contains an absolute path and was rejected."
        val trimmed = if (name.endsWith("/")) name.dropLast(1) else name
        if (trimmed.isEmpty()) return "Backup archive contains an empty entry name."
        for (segment in trimmed.split('/')) {
            if (segment.isEmpty() || segment == "." || segment == "..") return "Backup archive contains an unsafe path and was rejected."
        }
        return null
    }

    /** Canonical form used for duplicate detection; trailing directory slash is ignored. */
    fun canonicalEntryName(name: String): String = if (name.endsWith("/")) name.dropLast(1) else name

    /** Validates a set of entry names (duplicates rejected). */
    fun safeZipEntryNamesError(names: kotlin.collections.Collection<String>): String? = zipEntriesError(names.map { ZipEntryMeta(name = it) })

    /** Validates archive entries for safe names, symlinks, invalid sizes and duplicate canonical paths. */
    fun zipEntriesError(entries: List<ZipEntryMeta>): String? {
        val seen = HashSet<String>()
        for (entry in entries) {
            if (entry.isSymlink) return "Backup archive contains a symbolic link and was rejected."
            safeEntryNameError(entry.name)?.let { return it }
            if (entry.uncompressedSize < 0L) return "Backup archive contains an entry with an invalid size."
            if (!seen.add(canonicalEntryName(entry.name))) return "Backup archive contains a duplicate entry path and was rejected."
        }
        return null
    }
}
