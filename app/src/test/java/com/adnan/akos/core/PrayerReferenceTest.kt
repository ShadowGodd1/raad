package com.adnan.akos.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/**
 * Reference-vector tests comparing Adhan 1.2.1 (via [AdhanPrayerEngine]) with published
 * prayer timetables. Sources, coordinates, dates and caveats are recorded in
 * docs/PRAYER_REFERENCE_VECTORS.md.
 *
 * Each reference is converted to an instant in the location's own zone before comparison, so these
 * tests are deterministic and do not depend on the host machine's default timezone.
 */
class PrayerReferenceTest {
    private data class ReferenceVector(
        val id: String,
        val name: String,
        val date: LocalDate,
        val latitude: Double,
        val longitude: Double,
        val timezoneId: String,
        val methodId: String,
        val reference: Map<String, String>,
        val source: String,
    )

    private val engine = AdhanPrayerEngine()
    private val toleranceSeconds = 3 * 60L

    private fun assertMatchesReference(v: ReferenceVector) {
        val profile = LocationProfile(
            id = v.id,
            name = v.name,
            latitude = v.latitude,
            longitude = v.longitude,
            timezoneId = v.timezoneId,
            isActive = true,
        )
        val config = PrayerConfig(methodId = v.methodId)
        val day = engine.calculate(v.date, profile, config)
        val zone = ZoneId.of(v.timezoneId)
        val failures = mutableListOf<String>()

        // Fixed order so a failed assertion lists every mismatching prayer, not just the first.
        for (prayer in AdhanPrayerEngine.ALL_TIMES) {
            val expectedText = v.reference[prayer] ?: error("Missing reference time for $prayer in ${v.id}")
            val expected = LocalTime.parse(expectedText)
            val actualInstant = Instant.ofEpochMilli(day.times[prayer] ?: error("Missing engine time for $prayer in ${v.id}"))
            val actual = actualInstant.atZone(zone).toLocalTime()
            val deltaSeconds = abs(actual.toSecondOfDay().toLong() - expected.toSecondOfDay().toLong())
            println("REFERENCE ${v.id} $prayer expected=$expected actual=$actual delta=${deltaSeconds}s source=${v.source}")
            if (deltaSeconds > toleranceSeconds) {
                failures += "$prayer expected $expected ($expectedText) but Raad computed $actual " +
                    "(delta ${deltaSeconds}s, tolerance ${toleranceSeconds}s)"
            }
        }

        assertTrue(
            "${v.name} ${v.date} [${v.methodId}] differs from published reference ${v.source}: " +
                failures.joinToString("; "),
            failures.isEmpty(),
        )
    }

    @Test fun nairobiMwlMatchesPublishedTimetable() {
        // 20 Dec 2026, Nairobi (-1.2864, 36.8172), Africa/Nairobi, Muslim World League (18 deg / 17 deg), Shafi Asr.
        assertMatchesReference(
            ReferenceVector(
                id = "ref-nairobi-mwl-20261220",
                name = "Nairobi, Kenya",
                date = LocalDate.of(2026, 12, 20),
                latitude = -1.2864,
                longitude = 36.8172,
                timezoneId = "Africa/Nairobi",
                methodId = "MWL",
                reference = mapOf(
                    "FAJR" to "05:09",
                    "SUNRISE" to "06:24",
                    "DHUHR" to "12:30",
                    "ASR" to "15:56",
                    "MAGHRIB" to "18:36",
                    "ISHA" to "19:47",
                ),
                source = "https://api.aladhan.com/v1/timings/20-12-2026?latitude=-1.2864&longitude=36.8172&method=3&timezonestring=Africa/Nairobi",
            ),
        )
    }

    @Test fun makkahUmmAlQuraMatchesPublishedTimetable() {
        // 20 Dec 2026, Makkah (21.4225, 39.8262), Asia/Riyadh, Umm al-Qura (18.5 deg Fajr, Isha 90 min after Maghrib), Shafi Asr.
        assertMatchesReference(
            ReferenceVector(
                id = "ref-makkah-umm-al-qura-20261220",
                name = "Makkah, Saudi Arabia",
                date = LocalDate.of(2026, 12, 20),
                latitude = 21.4225,
                longitude = 39.8262,
                timezoneId = "Asia/Riyadh",
                methodId = "UMM_AL_QURA",
                reference = mapOf(
                    "FAJR" to "05:32",
                    "SUNRISE" to "06:53",
                    "DHUHR" to "12:18",
                    "ASR" to "15:22",
                    "MAGHRIB" to "17:43",
                    "ISHA" to "19:13",
                ),
                source = "https://timesprayer.com/en/prayer-times-in-makkah.html",
            ),
        )
    }

    @Test fun londonMwlMatchesPublishedTimetable() {
        // 20 Dec 2026, London (51.5074, -0.1278), Europe/London, Muslim World League (18 deg / 17 deg), Shafi Asr.
        // A winter date is used on purpose: the default MIDDLE_OF_THE_NIGHT high-latitude rule is not triggered,
        // so the plain MWL angles are compared directly.
        assertMatchesReference(
            ReferenceVector(
                id = "ref-london-mwl-20261220",
                name = "London, United Kingdom",
                date = LocalDate.of(2026, 12, 20),
                latitude = 51.5074,
                longitude = -0.1278,
                timezoneId = "Europe/London",
                methodId = "MWL",
                reference = mapOf(
                    "FAJR" to "05:59",
                    "SUNRISE" to "08:03",
                    "DHUHR" to "11:58",
                    "ASR" to "13:37",
                    "MAGHRIB" to "15:53",
                    "ISHA" to "17:51",
                ),
                source = "https://dailynamaz.com/city/london/",
            ),
        )
    }

    @Test fun newYorkIsnaMatchesPublishedTimetable() {
        // 21 Jun 2026 (summer solstice), New York (40.7128, -74.0060), America/New_York, ISNA (15 deg / 15 deg), Shafi Asr.
        assertMatchesReference(
            ReferenceVector(
                id = "ref-new-york-isna-20260621",
                name = "New York, NY, USA",
                date = LocalDate.of(2026, 6, 21),
                latitude = 40.7128,
                longitude = -74.0060,
                timezoneId = "America/New_York",
                methodId = "ISNA",
                reference = mapOf(
                    "FAJR" to "03:45",
                    "SUNRISE" to "05:25",
                    "DHUHR" to "12:58",
                    "ASR" to "16:58",
                    "MAGHRIB" to "20:31",
                    "ISHA" to "22:11",
                ),
                source = "https://api.aladhan.com/v1/timings/21-06-2026?latitude=40.7128&longitude=-74.0060&method=2&timezonestring=America/New_York",
            ),
        )
    }
}
