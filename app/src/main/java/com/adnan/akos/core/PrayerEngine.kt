package com.adnan.akos.core

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

/** Result of one local day's prayer-time calculation. */
data class PrayerDayTimes(
    val localDate: String,
    val timezoneId: String,
    val times: Map<String, Long>,        // FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA (epoch ms)
    val windows: Map<String, Pair<Long, Long>>, // canonical five prayer windows
    val fajrNextDay: Long,
    val configHash: String,
    val methodId: String,
    val locationName: String,
    val locationProfileId: String,
)

interface PrayerCalculationEngine {
    fun calculate(date: LocalDate, profile: LocationProfile, config: PrayerConfig): PrayerDayTimes
    val engineName: String
    val engineVersion: String
}

/** Adhan (MIT) local calculation engine wrapped behind PrayerCalculationEngine. */
class AdhanPrayerEngine : PrayerCalculationEngine {
    override val engineName = "Adhan"
    override val engineVersion = "1.2.1"

    companion object {
        val PRAYERS = listOf("FAJR", "DHUHR", "ASR", "MAGHRIB", "ISHA")
        val ALL_TIMES = listOf("FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA")
        fun label(p: String) = when (p) { "FAJR" -> "Fajr"; "SUNRISE" -> "Sunrise"; "DHUHR" -> "Dhuhr"; "ASR" -> "Asr"; "MAGHRIB" -> "Maghrib"; "ISHA" -> "Isha"; else -> p.lowercase().replaceFirstChar { it.uppercase() } }
        fun icon(p: String) = when (p) { "FAJR" -> "sunrise"; "DHUHR" -> "sun"; "ASR" -> "sun-medium"; "MAGHRIB" -> "sunset"; "ISHA" -> "moon"; else -> "sun" }
        fun statusLabel(s: String?) = when (s) { "ON_TIME" -> "On time"; "LATE" -> "Late"; "MISSED" -> "Missed"; "EXCUSED" -> "Excused"; "NOT_APPLICABLE" -> "Not applicable"; else -> "Unrecorded" }
        fun statusIcon(s: String?) = when (s) { "ON_TIME" -> "circle-check"; "LATE" -> "clock"; "MISSED" -> "circle-x"; "EXCUSED" -> "shield-check"; "NOT_APPLICABLE" -> "circle-minus"; else -> "circle-dashed" }
        val STATUSES = listOf("ON_TIME", "LATE", "MISSED", "EXCUSED", "NOT_APPLICABLE")
        val METHODS = listOf(
            "MWL" to "Muslim World League", "EGYPTIAN" to "Egyptian General Authority", "UMM_AL_QURA" to "Umm al-Qura",
            "KARACHI" to "University of Islamic Sciences, Karachi", "ISNA" to "Islamic Society of North America",
            "MOONSIGHTING" to "Moonsighting Committee", "MANUAL" to "Manual parameters (18° / 17°)"
        )
        val HIGH_LAT = listOf("MIDDLE_OF_THE_NIGHT" to "Middle of the night", "ANGLE_BASED" to "Angle based", "ONE_SEVENTH" to "One seventh of the night")
    }

    private fun params(config: PrayerConfig): CalculationParameters {
        val base: CalculationParameters = when (config.methodId) {
            "EGYPTIAN" -> CalculationMethod.EGYPTIAN.getParameters()
            "UMM_AL_QURA" -> CalculationMethod.UMM_AL_QURA.getParameters()
            "KARACHI" -> CalculationMethod.KARACHI.getParameters()
            "ISNA" -> CalculationMethod.NORTH_AMERICA.getParameters()
            "MOONSIGHTING" -> CalculationMethod.MOON_SIGHTING_COMMITTEE.getParameters()
            "MANUAL" -> CalculationParameters(18.0, 17.0)
            else -> CalculationMethod.MUSLIM_WORLD_LEAGUE.getParameters()
        }
        base.madhab = if (config.asrFactor == 2) Madhab.HANAFI else Madhab.SHAFI
        base.highLatitudeRule = when (config.highLatRule) {
            "ANGLE_BASED" -> HighLatitudeRule.TWILIGHT_ANGLE
            "ONE_SEVENTH" -> HighLatitudeRule.SEVENTH_OF_THE_NIGHT
            else -> HighLatitudeRule.MIDDLE_OF_THE_NIGHT
        }
        base.adjustments.fajr = config.fajrOffset
        base.adjustments.sunrise = config.sunriseOffset
        base.adjustments.dhuhr = config.dhuhrOffset
        base.adjustments.asr = config.asrOffset
        base.adjustments.maghrib = config.maghribOffset
        base.adjustments.isha = config.ishaOffset
        return base
    }

    private fun raw(date: LocalDate, profile: LocationProfile, config: PrayerConfig): Map<String, Long> {
        val p = params(config)
        val coords = Coordinates(profile.latitude, profile.longitude)
        val dc = DateComponents(date.year, date.monthValue, date.dayOfMonth)
        val oldTz = TimeZone.getDefault()
        return try {
            TimeZone.setDefault(TimeZone.getTimeZone(profile.timezoneId))
            val pt = PrayerTimes(coords, dc, p)
            // Adhan 1.2.x rounds to the minute but leaves the host clock's millisecond field in the Date;
            // strip sub-second noise so identical inputs always produce identical stored instants.
            fun clean(ms: Long): Long = ms - Math.floorMod(ms, 1000L)
            mapOf(
                "FAJR" to clean(pt.fajr.time), "SUNRISE" to clean(pt.sunrise.time), "DHUHR" to clean(pt.dhuhr.time),
                "ASR" to clean(pt.asr.time), "MAGHRIB" to clean(pt.maghrib.time), "ISHA" to clean(pt.isha.time),
            )
        } finally {
            TimeZone.setDefault(oldTz)
        }
    }

    override fun calculate(date: LocalDate, profile: LocationProfile, config: PrayerConfig): PrayerDayTimes {
        return synchronized(this) {
            val today = raw(date, profile, config)
            val tomorrow = raw(date.plusDays(1), profile, config)
            val midnight = today["MAGHRIB"]!! + ((tomorrow["FAJR"]!! - today["MAGHRIB"]!!) / 2.0).roundToLong()
            val ishaEnd = if (config.ishaEndRule == "ISLAMIC_MIDNIGHT") midnight else tomorrow["FAJR"]!!
            val windows = mapOf(
                "FAJR" to (today["FAJR"]!! to today["SUNRISE"]!!),
                "DHUHR" to (today["DHUHR"]!! to today["ASR"]!!),
                "ASR" to (today["ASR"]!! to today["MAGHRIB"]!!),
                "MAGHRIB" to (today["MAGHRIB"]!! to today["ISHA"]!!),
                "ISHA" to (today["ISHA"]!! to ishaEnd),
            )
            val hash = configHash(profile, config)
            PrayerDayTimes(date.toString(), profile.timezoneId, today, windows, tomorrow["FAJR"]!!, hash, config.methodId, profile.name, profile.id)
        }
    }

    fun configHash(profile: LocationProfile, config: PrayerConfig): String {
        val s = "${profile.id}|${profile.latitude}|${profile.longitude}|${profile.elevationM}|${profile.timezoneId}|${config.methodId}|${config.asrFactor}|${config.highLatRule}|${config.ishaEndRule}|${config.fajrOffset}|${config.sunriseOffset}|${config.dhuhrOffset}|${config.asrOffset}|${config.maghribOffset}|${config.ishaOffset}"
        return MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(32)
    }
}

/** Estimated Hijri date using the Umm al-Qura chronology with a user offset (never a moon-sighting declaration). */
object Hijri {
    private val fmt = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)
    fun format(date: LocalDate, offsetDays: Int = 0): String = try {
        val h = java.time.chrono.HijrahDate.from(date.plusDays(offsetDays.toLong()))
        "${h.format(fmt)} AH"
    } catch (_: Exception) { "— AH" }
}

/** Snapshot resolver for prayer times used by UI, notifications and records. */
class PrayerService(private val repo: Repository) {
    private val engine: PrayerCalculationEngine = AdhanPrayerEngine()

    fun today(profile: LocationProfile, config: PrayerConfig): PrayerDayTimes = engine.calculate(LocalDate.now(ZoneId.of(profile.timezoneId)), profile, config)
    fun forDate(date: LocalDate, profile: LocationProfile, config: PrayerConfig): PrayerDayTimes = engine.calculate(date, profile, config)

    /** Next prayer as (dayKey, prayerType, instant) using today's timetable and tomorrow's Fajr. */
    fun nextPrayer(profile: LocationProfile, config: PrayerConfig, now: Long = D.now()): Triple<String, String, Long> {
        val zone = ZoneId.of(profile.timezoneId)
        val today = LocalDate.now(zone)
        val t = engine.calculate(today, profile, config)
        val tomorrow = engine.calculate(today.plusDays(1), profile, config)
        val candidates = listOf(
            Triple(today.toString(), "FAJR", t.times["FAJR"]!!),
            Triple(today.toString(), "DHUHR", t.times["DHUHR"]!!),
            Triple(today.toString(), "ASR", t.times["ASR"]!!),
            Triple(today.toString(), "MAGHRIB", t.times["MAGHRIB"]!!),
            Triple(today.toString(), "ISHA", t.times["ISHA"]!!),
            Triple(today.plusDays(1).toString(), "FAJR", tomorrow.times["FAJR"]!!),
        )
        return candidates.firstOrNull { it.third > now } ?: candidates.last()
    }

    /** Current prayer period: the most recently opened canonical window (may be yesterday's Isha before dawn). */
    fun currentPeriod(profile: LocationProfile, config: PrayerConfig, now: Long = D.now()): Triple<String, String, Pair<Long, Long>> {
        val zone = ZoneId.of(profile.timezoneId)
        val today = LocalDate.now(zone)
        val t = engine.calculate(today, profile, config)
        for (p in listOf("ISHA", "MAGHRIB", "ASR", "DHUHR", "FAJR")) {
            val w = t.windows[p]!!
            if (now >= w.first && now < w.second) return Triple(today.toString(), p, w)
        }
        val y = engine.calculate(today.minusDays(1), profile, config)
        return Triple(today.minusDays(1).toString(), "ISHA", y.windows["ISHA"]!!)
    }

    /** Classifies an actual time against the stored window per Appendix C.1. Returns suggested status or null if invalid. */
    fun classify(prayerType: String, actualTime: Long, window: Pair<Long, Long>, manualException: Boolean): Pair<String?, String?> {
        if (actualTime < window.first && !manualException) return null to "This time is before the stored prayer window opened. Mark it as a manual exception or change the time."
        val suggested = if (actualTime < window.second) "ON_TIME" else "LATE"
        return suggested to null
    }
}

class PrayerConfigHelper
