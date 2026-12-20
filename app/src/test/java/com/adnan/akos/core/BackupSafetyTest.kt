package com.adnan.akos.core

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Deterministic safety and seeded-fuzz tests for the backup container / payload parser limits.
 * Pure JVM tests: no Android framework, no new dependencies, fast (well under 2 s).
 */
class BackupSafetyTest {

    // ================= Header validation =================

    @Test fun headerBoundariesAreAcceptedAndRejectedWithClearMessages() {
        // Valid baseline.
        assertNull(BackupLimits.headerError(version = 1, kdf = 1, memoryKiB = 1024, iterations = 1, parallelism = 1))
        assertNull(BackupLimits.headerError(version = 1, kdf = 1, memoryKiB = 524_288, iterations = 10, parallelism = 8))
        assertNull(BackupLimits.headerError(version = 1, kdf = 1, memoryKiB = 128 * 1024, iterations = 3, parallelism = 1))

        // Memory: 1024 KiB .. 512 MiB inclusive.
        assertTrue(BackupLimits.headerError(1, 1, 1023, 1, 1)!!.contains("memory", ignoreCase = true))
        assertTrue(BackupLimits.headerError(1, 1, 524_289, 1, 1)!!.contains("memory", ignoreCase = true))
        assertEquals(BackupLimits.headerError(1, 1, 524_289, 1, 1), BackupLimits.headerError(1, 1, 524_289, 1, 1))
        assertTrue(BackupLimits.headerError(1, 1, Int.MAX_VALUE, 1, 1)!!.contains("memory", ignoreCase = true))
        assertTrue(BackupLimits.headerError(1, 1, Int.MIN_VALUE, 1, 1)!!.contains("memory", ignoreCase = true))

        // Iterations: 1 .. 10 inclusive.
        assertTrue(BackupLimits.headerError(1, 1, 1024, 0, 1)!!.contains("iterations", ignoreCase = true))
        assertTrue(BackupLimits.headerError(1, 1, 1024, 11, 1)!!.contains("iterations", ignoreCase = true))
        assertTrue(BackupLimits.headerError(1, 1, 1024, -1, 1)!!.contains("iterations", ignoreCase = true))

        // Parallelism: 1 .. 8 inclusive.
        assertTrue(BackupLimits.headerError(1, 1, 1024, 1, 0)!!.contains("parallelism", ignoreCase = true))
        assertTrue(BackupLimits.headerError(1, 1, 1024, 1, 9)!!.contains("parallelism", ignoreCase = true))
        assertTrue(BackupLimits.headerError(1, 1, 1024, 1, -3)!!.contains("parallelism", ignoreCase = true))

        // Version and KDF.
        val newer = BackupLimits.headerError(2, 1, 1024, 1, 1)
        assertNotNull(newer)
        assertTrue(newer!!.contains("newer version", ignoreCase = true))
        val older = BackupLimits.headerError(0, 1, 1024, 1, 1)
        assertNotNull(older)
        assertTrue(older!!.contains("Unsupported backup version", ignoreCase = true))
        assertTrue(BackupLimits.headerError(-1, 1, 1024, 1, 1)!!.contains("Unsupported backup version", ignoreCase = true))
        val badKdf = BackupLimits.headerError(1, 2, 1024, 1, 1)
        assertNotNull(badKdf)
        assertTrue(badKdf!!.contains("key derivation", ignoreCase = true))
        assertNotNull(BackupLimits.headerError(1, 0, 1024, 1, 1))

        // Salt length: 16 .. 64 bytes inclusive.
        assertNull(BackupLimits.saltLengthError(16))
        assertNull(BackupLimits.saltLengthError(64))
        for (bad in listOf(-1, 0, 15, 65, 1024, Int.MAX_VALUE, Int.MIN_VALUE)) {
            assertEquals("Backup header is malformed.", BackupLimits.saltLengthError(bad))
        }

        // Argon2id work guard used in AkosCrypto.argon2id keeps the upper bounds.
        assertNull(BackupLimits.argon2WorkError(1024, 1, 1))
        assertNull(BackupLimits.argon2WorkError(524_288, 10, 8))
        assertNull(BackupLimits.argon2WorkError(128 * 1024, 3, 1))
        for ((mem, iter, par) in listOf(
            Triple(524_289, 1, 1), Triple(1_000_000, 1, 1),
            Triple(1024, 11, 1), Triple(1024, 100, 1),
            Triple(1024, 1, 9), Triple(1024, 1, 64),
        )) {
            val err = BackupLimits.argon2WorkError(mem, iter, par)
            assertEquals("Backup header requests too much work and was rejected.", err)
        }
    }

    @Test fun malformedContainerHeadersFailWithBackupExceptionAndClearMessage() {
        fun headerBytes(
            magic: String = BackupLimits.MAGIC,
            version: Int = 1, kdf: Int = 1, mem: Int = 1024, iter: Int = 1, par: Int = 1,
            saltLen: Int = 16, salt: ByteArray = ByteArray(16) { 1 },
        ): ByteArray {
            val bos = java.io.ByteArrayOutputStream()
            val dos = java.io.DataOutputStream(bos)
            dos.write(magic.toByteArray(Charsets.US_ASCII))
            dos.writeInt(version); dos.writeInt(kdf); dos.writeInt(mem); dos.writeInt(iter); dos.writeInt(par)
            dos.writeInt(saltLen); dos.write(salt); dos.flush()
            return bos.toByteArray()
        }

        // A well-formed prefix parses, even without the nonce/ciphertext that follow.
        val ok = AkosCrypto.readHeader(headerBytes())
        assertEquals(BackupHeader(1, 1, 1024, 1, 1), ok.first)
        assertEquals(16, ok.second.size)

        // Wrong magic, wrong version, bad KDF, oversized parameters and bad salt length each fail clearly.
        val cases = listOf(
            headerBytes(magic = "NOPEBAK1") to "not a Raad encrypted backup",
            headerBytes(version = 2) to "newer version",
            headerBytes(version = 0) to "Unsupported backup version",
            headerBytes(kdf = 9) to "Unsupported backup key derivation",
            headerBytes(mem = 524_289) to "memory",
            headerBytes(mem = 1023) to "memory",
            headerBytes(iter = 11) to "iterations",
            headerBytes(iter = 0) to "iterations",
            headerBytes(par = 9) to "parallelism",
            headerBytes(par = 0) to "parallelism",
            headerBytes(saltLen = 4, salt = ByteArray(4)) to "not a Raad backup",   // shorter than a minimal header
            headerBytes(saltLen = 65, salt = ByteArray(65)) to "malformed",
            headerBytes(saltLen = -1, salt = ByteArray(0)) to "not a Raad backup",   // shorter than a minimal header
            headerBytes(saltLen = 32, salt = ByteArray(4)) to "not a Raad backup",   // shorter than a minimal header
            headerBytes().copyOf(44) to "malformed",                          // truncated before salt
            ByteArray(0) to "not a Raad backup",
            "not a backup".toByteArray() to "not a Raad backup",
        )
        for ((bytes, expectedFragment) in cases) {
            val err = assertThrows(BackupException::class.java) { AkosCrypto.readHeader(bytes) }
            val msg = err.message ?: ""
            assertTrue("expected message containing '$expectedFragment' but was '$msg'", msg.contains(expectedFragment, ignoreCase = true))
        }

        // decryptContainer with a valid header but no nonce/ciphertext must also fail as a clean BackupException.
        val truncatedErr = assertThrows(BackupException::class.java) { AkosCrypto.decryptContainer(headerBytes(), "amber forest quiet river 2026") }
        assertTrue(truncatedErr.message!!.contains("malformed", ignoreCase = true))
        // Trailing/truncated ciphertext structures fail before any key derivation when lengths are impossible.
        val fullPrefix = headerBytes() + ByteArray(4) { 0 } // nonce length 0 (invalid)
        val badNonce = assertThrows(BackupException::class.java) { AkosCrypto.decryptContainer(fullPrefix, "amber forest quiet river 2026") }
        assertTrue(badNonce.message!!.contains("malformed", ignoreCase = true))
    }

    // ================= Container, payload, decompression =================

    @Test fun archiveAndCiphertextLengthBoundaries() {
        val twoGiB = BackupLimits.MAX_ARCHIVE_BYTES
        assertEquals(2L * 1024 * 1024 * 1024, twoGiB)
        assertNull(BackupLimits.archiveSizeError(0))
        assertNull(BackupLimits.archiveSizeError(1))
        assertNull(BackupLimits.archiveSizeError(twoGiB))
        assertEquals("Backup is larger than the 2 GiB limit.", BackupLimits.archiveSizeError(twoGiB + 1))
        assertEquals("Backup is larger than the 2 GiB limit.", BackupLimits.archiveSizeError(Long.MAX_VALUE))
        assertEquals("Backup is larger than the 2 GiB limit.", BackupLimits.archiveSizeError(-1))

        assertNull(BackupLimits.ciphertextLengthError(1))
        // Ciphertext is held in one ByteArray, so the usable maximum is Int.MAX_VALUE bytes.
        assertNull(BackupLimits.ciphertextLengthError(Int.MAX_VALUE.toLong()))
        assertEquals("Backup header has an invalid length.", BackupLimits.ciphertextLengthError(0))
        assertEquals("Backup header has an invalid length.", BackupLimits.ciphertextLengthError(-1))
        assertEquals("Backup header has an invalid length.", BackupLimits.ciphertextLengthError(Int.MAX_VALUE.toLong() + 1))
        assertEquals("Backup header has an invalid length.", BackupLimits.ciphertextLengthError(twoGiB))
        assertEquals("Backup header has an invalid length.", BackupLimits.ciphertextLengthError(twoGiB + 1))
        assertEquals("Backup header has an invalid length.", BackupLimits.ciphertextLengthError(Long.MAX_VALUE))
    }

    @Test fun payloadRecordAttachmentAndUncompressedLimits() {
        // Records: 100,000 accepted, 100,001 rejected.
        assertEquals(100_000L, BackupLimits.MAX_RECORDS)
        assertNull(BackupLimits.recordCountError(0))
        assertNull(BackupLimits.recordCountError(100_000))
        assertEquals("The backup contains more than 100,000 records and was rejected.", BackupLimits.recordCountError(100_001))
        assertEquals("The backup contains more than 100,000 records and was rejected.", BackupLimits.recordCountError(-1))
        // Counter addition saturates instead of overflowing.
        assertEquals(100L, BackupLimits.addRecordCount(90, 10))
        assertEquals(100L, BackupLimits.addRecordCount(100, 0))
        assertEquals(100L, BackupLimits.addRecordCount(100, -5))
        assertEquals(Long.MAX_VALUE, BackupLimits.addRecordCount(Long.MAX_VALUE - 5, 10))
        assertEquals(Long.MAX_VALUE, BackupLimits.addRecordCount(Long.MAX_VALUE, 10))
        assertEquals(Long.MAX_VALUE, BackupLimits.addRecordCount(Long.MAX_VALUE, Int.MAX_VALUE))

        // Attachments: 1,000 accepted, 1,001 rejected.
        assertNull(BackupLimits.attachmentCountError(0))
        assertNull(BackupLimits.attachmentCountError(1000))
        assertEquals("The backup contains more than 1,000 attachments and was rejected.", BackupLimits.attachmentCountError(1001))
        assertEquals("The backup contains more than 1,000 attachments and was rejected.", BackupLimits.attachmentCountError(-1))

        // Per-attachment size: 100 MiB accepted, one byte more rejected.
        assertNull(BackupLimits.attachmentSizeError(0))
        assertNull(BackupLimits.attachmentSizeError(100L * 1024 * 1024))
        assertNotNull(BackupLimits.attachmentSizeError(100L * 1024 * 1024 + 1))
        assertNotNull(BackupLimits.attachmentSizeError(-1))

        // Uncompressed total: 4 GiB accepted by default, one byte more rejected.
        val fourGiB = 4L * 1024 * 1024 * 1024
        assertEquals(fourGiB, BackupLimits.MAX_UNCOMPRESSED_BYTES)
        assertNull(BackupLimits.uncompressedSizeError(0))
        assertNull(BackupLimits.uncompressedSizeError(fourGiB))
        assertEquals("Backup payload exceeds the safety limit.", BackupLimits.uncompressedSizeError(fourGiB + 1))
        assertNull(BackupLimits.uncompressedSizeError(100, 100))
        assertNotNull(BackupLimits.uncompressedSizeError(101, 100))
        assertNotNull(BackupLimits.uncompressedSizeError(1, 0))
        assertNotNull(BackupLimits.uncompressedSizeError(-1))

        // Compression ratio: exactly 100:1 is allowed, 101:1 is rejected, zero/overflow cases are safe.
        assertNull(BackupLimits.compressionRatioError(0, 0))
        assertNull(BackupLimits.compressionRatioError(1_000, 100_000))
        assertEquals("Backup exceeds the 100:1 compression ratio safety limit.", BackupLimits.compressionRatioError(1_000, 100_001))
        assertNotNull(BackupLimits.compressionRatioError(0, 1))
        assertNotNull(BackupLimits.compressionRatioError(-1, 10))
        assertNotNull(BackupLimits.compressionRatioError(10, -1))
        // No Long overflow in the ratio multiplication.
        assertNull(BackupLimits.compressionRatioError(Long.MAX_VALUE / 2, Long.MAX_VALUE))
        assertNotNull(BackupLimits.compressionRatioError(Long.MAX_VALUE / 200, Long.MAX_VALUE))
    }

    @Test fun malformedPayloadMapsFailWithClearMessages() {
        // Missing tables object.
        assertEquals("The backup contains no data tables.", BackupLimits.payloadError(null, JSONObject()))
        // Table value that is not an array.
        val malformed = JSONObject().put("tables", JSONObject()).put("tasks", "not-an-array")
        val tablesMalformed = JSONObject().put("tasks", "not-an-array").put("goals", JSONArray())
        assertEquals("The backup contains a malformed table.", BackupLimits.payloadError(tablesMalformed, JSONObject()))
        assertEquals("The backup contains a malformed table.", BackupLimits.payloadError(JSONObject().put("tasks", JSONObject()), JSONObject()))
        assertNotNull(malformed)

        // Valid empty payload.
        assertNull(BackupLimits.payloadError(JSONObject(), JSONObject()))
        // Attachment object with 1,001 keys is rejected before tables are examined.
        val tooManyAttachments = JSONObject()
        for (i in 0..1000) tooManyAttachments.put("attachment-$i", "AAAA")
        assertEquals("The backup contains more than 1,000 attachments and was rejected.", BackupLimits.payloadError(JSONObject(), tooManyAttachments))
        // Exactly 1,000 attachments is accepted.
        val maxAttachments = JSONObject()
        for (i in 0 until 1000) maxAttachments.put("attachment-$i", "AAAA")
        assertNull(BackupLimits.payloadError(JSONObject(), maxAttachments))

        // Record counts accumulate across tables: 60,000 + 40,000 accepted; one more rejected.
        val sixtyK = JSONArray(); repeat(60_000) { sixtyK.put(JSONObject.NULL) }
        val fortyK = JSONArray(); repeat(40_000) { fortyK.put(JSONObject.NULL) }
        val oneMore = JSONArray().put(JSONObject.NULL)
        assertNull(BackupLimits.payloadError(JSONObject().put("tasks", sixtyK).put("goals", fortyK), JSONObject()))
        assertEquals(
            "The backup contains more than 100,000 records and was rejected.",
            BackupLimits.payloadError(JSONObject().put("tasks", sixtyK).put("goals", fortyK).put("tags", oneMore), JSONObject()),
        )
        // Single oversized table.
        val hundredKPlus = JSONArray(); repeat(100_001) { hundredKPlus.put(JSONObject.NULL) }
        assertEquals(
            "The backup contains more than 100,000 records and was rejected.",
            BackupLimits.payloadError(JSONObject().put("tasks", hundredKPlus), JSONObject()),
        )
    }

    @Test fun gzipLimitBoundaryMatchesHelper() {
        val data = ByteArray(70_000) { (it * 31).toByte() }
        val gz = AkosCrypto.gzip(data)
        assertEquals(data.size, AkosCrypto.gunzipLimited(gz, limit = data.size).size)
        val err = assertThrows(BackupException::class.java) { AkosCrypto.gunzipLimited(gz, limit = data.size - 1) }
        assertEquals("Backup payload exceeds the safety limit.", err.message)
        // Default limit (512 MiB) still accepts a normal payload.
        assertEquals(data.size, AkosCrypto.gunzipLimited(gz).size)
    }

    // ================= Archive entry names =================

    @Test fun zipEntryNamesRejectTraversalAbsoluteBackslashNulAndDuplicates() {
        // Safe relative names, including nested directories used by the export writers.
        for (safe in listOf(
            "README.txt", "manifest.json", "tasks.csv", "journal/",
            "journal/2026-12-20_abcd1234.md", "a/b/c.txt", "folder name/file.txt",
        )) {
            assertNull("expected safe entry name '$safe'", BackupLimits.safeEntryNameError(safe))
        }
        assertEquals("journal/2026-12-20_abcd1234.md", BackupLimits.canonicalEntryName("journal/2026-12-20_abcd1234.md"))
        assertEquals("journal", BackupLimits.canonicalEntryName("journal/"))

        // Malicious names must all be rejected.
        val malicious = listOf(
            "", "/", "/abs", "/abs/file.txt", "../x", "..", ".", "./x", "a/./b",
            "a/../b", "a/../../b", "a/..", "a\\b", "..\\x", "C:\\evil", "C:/evil", "c:evil",
            "a//b", "a/b//", "a\u0000b", "\u0000", "a\nb", "a\rb", "a\tb", "a\u007fb",
            "x".repeat(BackupLimits.MAX_ENTRY_NAME_LENGTH + 1),
        )
        for (bad in malicious) {
            assertNotNull("expected malicious entry name to be rejected: '${bad.replace("\u0000", "\\0")}'", BackupLimits.safeEntryNameError(bad))
        }

        // Entry list validation: symlinks, duplicates (including canonical directory duplicates) and bad sizes.
        assertNull(BackupLimits.zipEntriesError(listOf(
            BackupLimits.ZipEntryMeta("journal/"),
            BackupLimits.ZipEntryMeta("journal/2026-12-20_abcd1234.md", uncompressedSize = 123),
            BackupLimits.ZipEntryMeta("README.txt", uncompressedSize = 456),
        )))
        val symlinkErr = BackupLimits.zipEntriesError(listOf(BackupLimits.ZipEntryMeta("journal/ok.md"), BackupLimits.ZipEntryMeta("link", isSymlink = true)))
        assertNotNull(symlinkErr)
        assertTrue(symlinkErr!!.contains("symbolic link", ignoreCase = true))
        val dupErr = BackupLimits.zipEntriesError(listOf(BackupLimits.ZipEntryMeta("a/b.txt"), BackupLimits.ZipEntryMeta("a/b.txt")))
        assertEquals("Backup archive contains a duplicate entry path and was rejected.", dupErr)
        assertNotNull(BackupLimits.zipEntriesError(listOf(BackupLimits.ZipEntryMeta("journal"), BackupLimits.ZipEntryMeta("journal/"))))
        assertNotNull(BackupLimits.zipEntriesError(listOf(BackupLimits.ZipEntryMeta("a.txt", uncompressedSize = -1))))
        assertNotNull(BackupLimits.zipEntriesError(listOf(BackupLimits.ZipEntryMeta("ok.txt"), BackupLimits.ZipEntryMeta("../escape.txt"))))
        assertNull(BackupLimits.safeZipEntryNamesError(listOf("manifest.json", "journal/2026-12-20_abcd1234.md")))
        assertNotNull(BackupLimits.safeZipEntryNamesError(listOf("manifest.json", "../manifest.json")))
        assertNotNull(BackupLimits.safeZipEntryNamesError(listOf("a.txt", "a.txt")))
    }

    // ================= Seeded fuzz =================

    @Test fun seededFuzzValidationNeverThrows() {
        val rnd = Random(20261220L)
        val boundaryInts = intArrayOf(Int.MIN_VALUE, -2, -1, 0, 1, 8, 9, 10, 11, 15, 16, 64, 65, 1023, 1024, 1025, 524_287, 524_288, 524_289, 100_000, 1_000, Int.MAX_VALUE)
        val boundaryLongs = longArrayOf(Long.MIN_VALUE, -1L, 0L, 1L, 100L, 1_000L, 100_000L, 100_001L, 100L * 1024 * 1024, 100L * 1024 * 1024 + 1, 2L * 1024 * 1024 * 1024, 2L * 1024 * 1024 * 1024 + 1, 4L * 1024 * 1024 * 1024, Long.MAX_VALUE, Long.MAX_VALUE / 2, Long.MAX_VALUE / 200)
        val alphabet = charArrayOf('a', 'b', 'Z', '0', '.', '/', '\\', ':', ' ', '\u0000', '\n', '\t', '-', '_', '\u00e9', '\u007f')
        fun pickInt(): Int = if (rnd.nextBoolean()) boundaryInts[rnd.nextInt(boundaryInts.size)] else rnd.nextInt()
        fun pickLong(): Long = when (rnd.nextInt(4)) {
            0 -> boundaryLongs[rnd.nextInt(boundaryLongs.size)]
            1 -> rnd.nextLong()
            2 -> rnd.nextInt(200_000).toLong()
            else -> (rnd.nextDouble() * 5_000_000_000L).toLong()
        }
        fun randomName(): String {
            val len = rnd.nextInt(24)
            val sb = StringBuilder(len)
            repeat(len) { sb.append(alphabet[rnd.nextInt(alphabet.size)]) }
            return sb.toString()
        }

        repeat(2_000) { iteration ->
            // Header bounds and invariants.
            val version = pickInt(); val kdf = pickInt(); val mem = pickInt(); val iter = pickInt(); val par = pickInt()
            val headerErr = BackupLimits.headerError(version, kdf, mem, iter, par)
            val headerOk = version == 1 && kdf == 1 && mem in 1024..524_288 && iter in 1..10 && par in 1..8
            assertEquals("header invariant failed at iteration $iteration", headerOk, headerErr == null)
            if (headerErr != null) assertTrue(headerErr.isNotBlank())
            val workErr = BackupLimits.argon2WorkError(mem, iter, par)
            assertEquals(mem > 524_288 || iter > 10 || par > 8, workErr != null)
            assertEquals(BackupLimits.saltLengthError(mem) == null, mem in 16..64)

            // Numeric size limits.
            val size = pickLong()
            assertEquals(size < 0 || size > BackupLimits.MAX_ARCHIVE_BYTES, BackupLimits.archiveSizeError(size) != null)
            assertEquals(size < 1 || size > BackupLimits.MAX_ARCHIVE_BYTES || size > Int.MAX_VALUE, BackupLimits.ciphertextLengthError(size) != null)
            assertEquals(size < 0 || size > BackupLimits.MAX_ATTACHMENT_BYTES, BackupLimits.attachmentSizeError(size) != null)
            assertEquals(size < 0 || size > BackupLimits.MAX_RECORDS, BackupLimits.recordCountError(size) != null)
            assertEquals(size < 0 || size > BackupLimits.MAX_UNCOMPRESSED_BYTES, BackupLimits.uncompressedSizeError(size) != null)
            val other = pickLong()
            val ratioErr = BackupLimits.compressionRatioError(size, other)
            if (size < 0 || other < 0) assertNotNull(ratioErr)

            // Attachment count.
            val count = pickInt()
            assertEquals(count < 0 || count > 1000, BackupLimits.attachmentCountError(count) != null)

            // Entry names: anything accepted must be a clean relative path.
            val name = randomName()
            val nameErr = BackupLimits.safeEntryNameError(name)
            if (nameErr == null) {
                assertTrue(name.isNotEmpty())
                assertFalse(name.startsWith("/"))
                assertFalse(name.contains('\\'))
                assertFalse(name.contains('\u0000'))
                for (seg in name.trimEnd('/').split('/')) assertTrue(seg.isNotEmpty() && seg != "." && seg != "..")
            } else {
                assertTrue(nameErr.isNotBlank())
            }

            // Random entry lists never throw.
            val entries = ArrayList<BackupLimits.ZipEntryMeta>()
            repeat(rnd.nextInt(6)) {
                entries.add(BackupLimits.ZipEntryMeta(name = randomName(), isSymlink = rnd.nextInt(10) == 0, uncompressedSize = pickLong()))
            }
            val listErr = BackupLimits.zipEntriesError(entries)
            if (listErr != null) assertTrue(listErr.isNotBlank())

            // Random JSON payload maps (sampled to keep the test fast).
            if (iteration % 5 == 0) {
                val tables = if (rnd.nextInt(10) == 0) null else JSONObject()
                if (tables != null) {
                    repeat(rnd.nextInt(4)) { t ->
                        val key = listOf("tasks", "goals", "tags", "journal_entries", "", "bad key", "t$t")[rnd.nextInt(7)]
                        when (rnd.nextInt(4)) {
                            0 -> tables.put(key, "not-an-array")
                            1 -> tables.put(key, JSONObject())
                            2 -> tables.put(key, JSONArray())
                            else -> {
                                val arr = JSONArray()
                                repeat(rnd.nextInt(20)) { arr.put(JSONObject.NULL) }
                                tables.put(key, arr)
                            }
                        }
                    }
                }
                val attachments = if (rnd.nextInt(8) == 0) null else JSONObject()
                if (attachments != null) {
                    repeat(rnd.nextInt(5)) { attachments.put("att$it", "AAAA") }
                }
                val payloadErr = BackupLimits.payloadError(tables, attachments)
                if (payloadErr != null) assertTrue(payloadErr.isNotBlank())
                if (tables == null) assertEquals("The backup contains no data tables.", payloadErr)
            }

            // Container header fuzzing: arbitrary bytes, sometimes prefixed with the real magic and
            // carrying random fields, must yield BackupException or a bounded header; never anything else.
            if (iteration % 2 == 0) {
                val len = rnd.nextInt(130)
                val bytes = ByteArray(len) { rnd.nextInt(256).toByte() }
                if (len >= 8 && rnd.nextInt(3) == 0) {
                    val magic = BackupLimits.MAGIC.toByteArray(Charsets.US_ASCII)
                    System.arraycopy(magic, 0, bytes, 0, 8)
                }
                try {
                    val (h, salt, off) = AkosCrypto.readHeader(bytes)
                    assertTrue(h.memoryKiB in 1024..524_288)
                    assertTrue(h.iterations in 1..10)
                    assertTrue(h.parallelism in 1..8)
                    assertTrue(salt.size in 16..64)
                    assertEquals(0, off)
                } catch (e: BackupException) {
                    assertNotNull(e.message)
                    assertTrue(e.message!!.isNotBlank())
                }
            }
        }

        // Determinism: the same seed produces the same verdicts.
        fun sequence(seed: Long): List<String?> {
            val r = Random(seed)
            return (0 until 50).map { BackupLimits.safeEntryNameError(String(CharArray(r.nextInt(12)) { alphabet[r.nextInt(alphabet.size)] })) }
        }
        assertEquals(sequence(99L), sequence(99L))
    }
}
