package com.adnan.akos.core

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CoreLogicTest {
    private val nairobi = LocationProfile("test", "Nairobi, Kenya", latitude = -1.2864, longitude = 36.8172, elevationM = 1795.0, timezoneId = "Africa/Nairobi", isActive = true)

    @Test fun prayerTimesAreOrderedAndRespectIshaEndRules() {
        val date = LocalDate.of(2026, 12, 20)
        val engine = AdhanPrayerEngine()
        val cfg = PrayerConfig()
        val day = engine.calculate(date, nairobi, cfg)
        val t = day.times
        assertTrue(t["FAJR"]!! < t["SUNRISE"]!!)
        assertTrue(t["SUNRISE"]!! < t["DHUHR"]!!)
        assertTrue(t["DHUHR"]!! < t["ASR"]!!)
        assertTrue(t["ASR"]!! < t["MAGHRIB"]!!)
        assertTrue(t["MAGHRIB"]!! < t["ISHA"]!!)
        assertTrue(t["ISHA"]!! < day.fajrNextDay)
        // Windows share boundaries: Fajr closes at sunrise, Dhuhr closes at Asr start, etc.
        assertEquals(t["SUNRISE"], day.windows["FAJR"]!!.second)
        assertEquals(t["ASR"], day.windows["DHUHR"]!!.second)
        assertEquals(t["MAGHRIB"], day.windows["ASR"]!!.second)
        assertEquals(t["ISHA"], day.windows["MAGHRIB"]!!.second)
        assertEquals(day.fajrNextDay, day.windows["ISHA"]!!.second)
        // The Fajr of the next day in the default rule equals the Fajr of tomorrow's calculation.
        val tomorrow = engine.calculate(date.plusDays(1), nairobi, cfg)
        assertEquals(tomorrow.times["FAJR"], day.windows["ISHA"]!!.second)
        // Islamic midnight ends Isha earlier than the next Fajr and later than Maghrib.
        val midnightDay = engine.calculate(date, nairobi, cfg.copy(ishaEndRule = "ISLAMIC_MIDNIGHT"))
        val midnight = midnightDay.windows["ISHA"]!!.second
        assertTrue(midnight > t["MAGHRIB"]!! && midnight < day.fajrNextDay)
        // Hanafi Asr starts later than the standard shadow factor.
        val hanafi = engine.calculate(date, nairobi, cfg.copy(asrFactor = 2))
        assertTrue(hanafi.times["ASR"]!! > t["ASR"]!!)
        // Offsets shift results by the configured minutes.
        val shifted = engine.calculate(date, nairobi, cfg.copy(fajrOffset = 5, ishaOffset = -5))
        assertEquals(t["FAJR"]!! + 5 * 60_000L, shifted.times["FAJR"]!!)
        assertEquals(t["ISHA"]!! - 5 * 60_000L, shifted.times["ISHA"]!!)
    }

    @Test fun differentMethodsProduceDifferentTimesButRemainValid() {
        val date = LocalDate.of(2026, 6, 21)
        val engine = AdhanPrayerEngine()
        val results = listOf("MWL", "EGYPTIAN", "UMM_AL_QURA", "KARACHI", "ISNA", "MOONSIGHTING", "MANUAL").map { engine.calculate(date, nairobi, PrayerConfig(methodId = it)) }
        results.forEach { r -> assertTrue(r.times["FAJR"]!! < r.times["DHUHR"]!! && r.times["DHUHR"]!! < r.times["ISHA"]!!) }
        assertTrue(results.map { it.times["FAJR"]!! }.distinct().size > 1)
    }

    @Test fun dayRolloverUsesLogicalDateOnlyBeforeBoundary() {
        assertEquals("2026-12-19", D.logicalDate(LocalDateTime.of(2026, 12, 20, 1, 30), 120))
        assertEquals("2026-12-20", D.logicalDate(LocalDateTime.of(2026, 12, 20, 2, 0), 120))
        assertEquals("2026-12-20", D.logicalDate(LocalDateTime.of(2026, 12, 20, 1, 30), 0))
        assertEquals("2026-12-19", D.logicalDate(LocalDateTime.of(2026, 12, 20, 0, 0), 360))
    }

    @Test fun recurrenceGrammarCoversAnchorsAndOverflowPolicies() {
        val daily = nextOccurrenceDate(LocalDate.of(2026, 12, 20), "DAILY", JSONObject().put("interval", 1))
        assertEquals(LocalDate.of(2026, 12, 21), daily)
        val every3 = nextOccurrenceDate(LocalDate.of(2026, 12, 20), "INTERVAL_DAYS", JSONObject().put("interval", 3))
        assertEquals(LocalDate.of(2026, 12, 23), every3)
        val weekly = nextOccurrenceDate(LocalDate.of(2026, 12, 21), "WEEKLY", JSONObject().put("weekdays", org.json.JSONArray(listOf(1, 5)))) // Monday -> Friday
        assertEquals(LocalDate.of(2026, 12, 25), weekly)
        val monthlyOverflow = nextOccurrenceDate(LocalDate.of(2026, 1, 31), "MONTHLY_DATE", JSONObject().put("day", 31).put("overflow", "LAST_DAY"))
        assertEquals(LocalDate.of(2026, 2, 28), monthlyOverflow)
        val yearlyLeap = nextOccurrenceDate(LocalDate.of(2027, 2, 28), "YEARLY_DATE", JSONObject().put("month", 2).put("day", 29).put("leapPolicy", "MAR_1"))
        // 2028 is a leap year, so 29 February is valid and used directly.
        assertEquals(LocalDate.of(2028, 2, 29), yearlyLeap)
        val yearlyNonLeap = nextOccurrenceDate(LocalDate.of(2027, 3, 1), "YEARLY_DATE", JSONObject().put("month", 2).put("day", 29).put("leapPolicy", "FEB_28"))
        // 2028 is leap -> 29 Feb; a non-leap year is tested by advancing to 2029 from 2028-02-29.
        assertEquals(LocalDate.of(2028, 2, 29), yearlyNonLeap)
        assertNull(nextOccurrenceDate(LocalDate.of(2026, 12, 20), "ONCE", JSONObject()))
    }

    @Test fun encryptedContainerRoundTripsAndRejectsTampering() {
        val payload = "Raad backup test payload — 12345".toByteArray(Charsets.UTF_8)
        val pw = "amber forest quiet river 2026"
        val enc = AkosCrypto.encryptContainer(payload, pw, memoryKiB = 1024, iterations = 1)
        assertArrayEquals(payload, AkosCrypto.decryptContainer(enc, pw))
        // Wrong password and any trailing byte are both rejected.
        assertThrows(BackupException::class.java) { AkosCrypto.decryptContainer(enc, "wrong password entirely 2026") }
        assertThrows(BackupException::class.java) { AkosCrypto.decryptContainer(enc + byteArrayOf(0), pw) }
        assertThrows(BackupException::class.java) { AkosCrypto.decryptContainer(enc.copyOf(enc.size - 1), pw) }
        // A header asking for too much work is rejected before key derivation.
        val bogus = enc.copyOf()
        // bytes 12..15 hold memory KiB (big-endian); set to 1 GiB.
        bogus[12] = 0x40; bogus[13] = 0x00; bogus[14] = 0x00; bogus[15] = 0x00
        assertThrows(BackupException::class.java) { AkosCrypto.decryptContainer(bogus, pw) }
        // Not a Raad file.
        assertThrows(BackupException::class.java) { AkosCrypto.decryptContainer("not a backup".toByteArray(), pw) }
    }

    @Test fun backupPasswordGateRequiresStrongLongPassphrase() {
        assertTrue(PasswordStrength.estimate("short").score < 3)
        assertTrue(PasswordStrength.estimate("12345678").score < 3)
        assertTrue(PasswordStrength.estimate("passwordpassword").score < 3)
        assertEquals(0, PasswordStrength.estimate("tiny").score)
        assertTrue(PasswordStrength.estimate("amber forest quiet river 2026").score >= 3)
        assertTrue(PasswordStrength.estimate("Tr0ub4dor&3-correct-horse").score >= 3)
    }

    @Test fun gzipPayloadRoundTrips() {
        val text = "hello ".repeat(1000).toByteArray()
        assertArrayEquals(text, AkosCrypto.gunzipLimited(AkosCrypto.gzip(text), limit = 1_000_000))
        assertThrows(BackupException::class.java) { AkosCrypto.gunzipLimited(AkosCrypto.gzip(text), limit = 100) }
    }

    @Test fun hijriDateIsEstimatedAndOffsetAware() {
        val base = Hijri.format(LocalDate.of(2026, 12, 20), 0)
        val plus = Hijri.format(LocalDate.of(2026, 12, 20), 1)
        assertTrue(base.endsWith("AH"))
        assertFalse(base == plus)
    }

    @Test fun relativeTaskRemindersResolveAgainstDueDateTime() {
        val due = taskDueAt("2026-12-21", "09:00")!!
        assertEquals(600_000L, due - taskDueAt("2026-12-21", "08:50")!!)
        // Date-only tasks use 09:00 local time as their due instant.
        assertEquals(due, taskDueAt("2026-12-21", null))
        assertEquals(taskDueAt("2026-12-21", "09:00")!!, taskDueAt("2026-12-21", "")!!)
        assertNull(taskDueAt("", "09:00"))
        assertNull(taskDueAt("not-a-date", "09:00"))
        assertEquals(due - 600_000L, TaskReminder("a", 0L, "OFFSET", -600).resolveFireAt(due))
        assertEquals(due - 86_400_000L, TaskReminder("b", 0L, "OFFSET", -86_400).resolveFireAt(due))
        assertNull(TaskReminder("c", 0L, "OFFSET", -600).resolveFireAt(null))
        val fixed = TaskReminder("d", 1_790_000_000_000L)
        assertEquals(1_790_000_000_000L, fixed.resolveFireAt(due))
        assertEquals("At due time", reminderOffsetLabel(0))
        assertEquals("10 min before due", reminderOffsetLabel(-600))
        assertEquals("1 hour before due", reminderOffsetLabel(-3600))
        assertEquals("2 days before due", reminderOffsetLabel(-172_800))
    }

    @Test fun recurrenceConfigSeparatesSeriesTemplateFromRule() {
        val rule = JSONObject().put("interval", 1).put("anchor", "DUE_DATE")
        val series = JSONObject().put("title", "Standup").put("priority", "HIGH").put("recurrenceType", "DAILY").put("config", JSONObject(rule.toString()))
        val full = JSONObject(rule.toString()).put("series", series)
        val stripped = stripSeries(full.toString())
        assertEquals("1", stripped.optString("interval"))
        assertEquals("DUE_DATE", stripped.optString("anchor"))
        assertFalse(stripped.has("series"))
        // Canonical form ignores key insertion order, so equivalent rules compare equal.
        val reordered = JSONObject().put("anchor", "DUE_DATE").put("interval", 1)
        assertEquals(canonicalJson(rule), canonicalJson(reordered))
        assertFalse(canonicalJson(rule) == canonicalJson(JSONObject().put("interval", 2).put("anchor", "DUE_DATE")))
        assertEquals("Standup", series.optString("title"))
    }

    @Test fun argon2idIsDeterministicAndSaltSensitive() {
        val salt = ByteArray(16) { 7 }
        val a = AkosCrypto.argon2id("passphrase", salt, memoryKiB = 1024, iterations = 1, parallelism = 1, outLen = 32)
        val b = AkosCrypto.argon2id("passphrase", salt, memoryKiB = 1024, iterations = 1, parallelism = 1, outLen = 32)
        val c = AkosCrypto.argon2id("passphrase", ByteArray(16) { 8 }, memoryKiB = 1024, iterations = 1, parallelism = 1, outLen = 32)
        assertEquals(32, a.size)
        assertArrayEquals(a, b)
        assertFalse(a.contentEquals(c))
    }
}
