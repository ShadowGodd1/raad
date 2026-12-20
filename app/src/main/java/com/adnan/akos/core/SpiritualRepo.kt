package com.adnan.akos.core

import android.database.Cursor
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private fun Cursor.toLocation(): LocationProfile = LocationProfile(str("id"), str("name"), str("source"), dbl("latitude"), dbl("longitude"), dblN("elevation_m"), str("timezone_id"), boo("is_active"), str("record_state"))
private fun Cursor.toPrayerRecord(): PrayerRecord {
    val notes = strN("notes_document_json")?.let { try { JSONObject(it).optString("plain", "") } catch (_: Exception) { it } } ?: ""
    return PrayerRecord(str("id"), str("prayer_day_local_date"), str("prayer_type"), str("timezone_id"), strN("timetable_snapshot_id"), str("status"), strN("not_applicable_reason"), lngN("actual_time_utc"), strN("actual_local_datetime"), strN("actual_time_timezone_id"), boo("is_manual_exception"), strN("status_override_reason"), notes, boo("qasr"), strN("combination_type"), lng("created_at_utc"), lng("updated_at_utc"))
}
private fun Cursor.toQada(): QadaRecord = QadaRecord(str("id"), str("original_prayer_record_id"), lng("made_up_at_utc"), str("local_date"), str("timezone_id"), lngN("actual_time_utc"), strN("note_document_json")?.let { try { JSONObject(it).optString("plain", "") } catch (_: Exception) { "" } } ?: "", lngN("removed_at_utc"))
private fun Cursor.toSunnah(): SunnahType = SunnahType(str("id"), strN("system_key"), str("name"), str("category"), str("anchor"), intg("rakah_target"), boo("is_enabled"), boo("counts_toward_streak"), boo("is_system"), intg("sort_order"), strN("notes") ?: "", str("record_state"))
private fun Cursor.toVoluntary(): VoluntaryRecord = VoluntaryRecord(str("id"), str("type_id"), str("prayer_day_local_date"), str("timezone_id"), intg("sequence"), str("state"), lngN("rakahs_performed")?.toInt(), lngN("performed_at_utc"), strN("note_document_json")?.let { try { JSONObject(it).optString("plain", "") } catch (_: Exception) { "" } } ?: "", lng("created_at_utc"), lng("updated_at_utc"))

// ---------- Locations ----------
fun Repository.locations(): List<LocationProfile> = db.query("SELECT * FROM location_profiles WHERE record_state='ACTIVE' ORDER BY is_active DESC, name") { it.toLocation() }
fun Repository.activeLocation(): LocationProfile? = db.queryOne("SELECT * FROM location_profiles WHERE record_state='ACTIVE' AND is_active = 1 LIMIT 1") { it.toLocation() } ?: db.queryOne("SELECT * FROM location_profiles WHERE record_state='ACTIVE' ORDER BY created_at_utc LIMIT 1") { it.toLocation() }
fun Repository.saveLocation(p: LocationProfile, isNew: Boolean): LocationProfile? {
    if (p.name.isBlank() || p.name.length > 80) return null
    if (p.latitude !in -90.0..90.0 || p.longitude !in -180.0..180.0) return null
    if ((db.scalarLong("SELECT COUNT(*) FROM location_profiles WHERE record_state='ACTIVE'") ?: 0) >= 30) return null
    val now = D.now()
    db.transaction {
        if (p.isActive) db.update("location_profiles", "is_active = 1", emptyArray(), mapOf("is_active" to 0))
        val values = mapOf("id" to p.id, "name" to p.name.trim(), "source" to p.source, "city_db_id" to null, "latitude" to p.latitude, "longitude" to p.longitude, "elevation_m" to p.elevationM, "timezone_id" to p.timezoneId, "is_active" to if (p.isActive) 1 else 0, "record_state" to "ACTIVE", "updated_at_utc" to now)
        if (isNew) db.insert("location_profiles", values + ("created_at_utc" to now)) else db.update("location_profiles", "id = ?", arrayOf(p.id), values)
        if (p.isActive) db.update("prayer_settings", "id = 'singleton'", emptyArray(), mapOf("active_location_profile_id" to p.id, "updated_at_utc" to now))
        if ((db.scalarLong("SELECT COUNT(*) FROM location_profiles WHERE record_state='ACTIVE' AND is_active=1") ?: 0) == 0L) {
            val first = db.scalarString("SELECT id FROM location_profiles WHERE record_state='ACTIVE' ORDER BY created_at_utc LIMIT 1")
            if (first != null) { db.update("location_profiles", "id = ?", arrayOf(first), mapOf("is_active" to 1)); db.update("prayer_settings", "id = 'singleton'", emptyArray(), mapOf("active_location_profile_id" to first)) }
        }
    }
    return locations().firstOrNull { it.id == p.id }
}
fun Repository.setActiveLocation(id: String) {
    val now = D.now()
    db.transaction {
        db.update("location_profiles", "record_state='ACTIVE'", emptyArray(), mapOf("is_active" to 0))
        db.update("location_profiles", "id = ?", arrayOf(id), mapOf("is_active" to 1, "updated_at_utc" to now))
        db.update("prayer_settings", "id = 'singleton'", emptyArray(), mapOf("active_location_profile_id" to id, "updated_at_utc" to now))
    }
}
fun Repository.archiveLocation(id: String) {
    val activeId = activeLocation()?.id
    db.update("location_profiles", "id = ?", arrayOf(id), mapOf("record_state" to "ARCHIVED", "is_active" to 0, "updated_at_utc" to D.now()))
    if (id == activeId) { val next = db.scalarString("SELECT id FROM location_profiles WHERE record_state='ACTIVE' ORDER BY created_at_utc LIMIT 1"); if (next != null) setActiveLocation(next) }
}
fun Repository.cityProfile(city: City): LocationProfile = LocationProfile(D.uuid(), "${city.name}, ${city.country}", "CITY_DB", city.lat, city.lng, city.elevation, city.tz, false)

// ---------- Prayer settings & notifications ----------
fun Repository.prayerConfig(): PrayerConfig {
    val c = db.queryOne("SELECT * FROM prayer_settings WHERE id = 'singleton'") { cur ->
        val offsets = try { JSONObject(cur.str("minute_offsets_json")) } catch (_: Exception) { JSONObject() }
        PrayerConfig(cur.str("method_id"), cur.intg("asr_factor"), cur.str("high_latitude_rule"), cur.str("isha_end_rule"), offsets.optInt("FAJR", 0), offsets.optInt("SUNRISE", 0), offsets.optInt("DHUHR", 0), offsets.optInt("ASR", 0), offsets.optInt("MAGHRIB", 0), offsets.optInt("ISHA", 0), cur.intg("hijri_offset_days"), cur.str("prayer_streak_rule"), cur.boo("precise_alerts_enabled"))
    }
    return c ?: PrayerConfig()
}
fun Repository.savePrayerConfig(c: PrayerConfig) {
    val off = mapOf("FAJR" to c.fajrOffset, "SUNRISE" to c.sunriseOffset, "DHUHR" to c.dhuhrOffset, "ASR" to c.asrOffset, "MAGHRIB" to c.maghribOffset, "ISHA" to c.ishaOffset)
    db.update("prayer_settings", "id = 'singleton'", emptyArray(), mapOf("method_id" to c.methodId, "asr_factor" to c.asrFactor.coerceIn(1, 2), "high_latitude_rule" to c.highLatRule, "isha_end_rule" to c.ishaEndRule, "minute_offsets_json" to JSONObject(off).toString(), "hijri_offset_days" to c.hijriOffset, "prayer_streak_rule" to c.streakRule, "precise_alerts_enabled" to if (c.preciseAlerts) 1 else 0, "updated_at_utc" to D.now()))
}
fun Repository.prayerConfigs(): List<NotificationConfig> = AdhanPrayerEngine.PRAYERS.map { p ->
    db.queryOne("SELECT * FROM prayer_notification_config WHERE prayer_type = ?", p) { NotificationConfig(it.str("prayer_type"), it.boo("at_time_enabled"), it.boo("pre_enabled"), it.intg("pre_offset_minutes"), it.boo("post_enabled"), it.intg("post_offset_minutes"), it.boo("countdown_enabled")) } ?: NotificationConfig(p)
}
fun Repository.savePrayerNotificationConfig(c: NotificationConfig) {
    db.insertOrReplace("prayer_notification_config", mapOf("prayer_type" to c.prayerType, "at_time_enabled" to if (c.atTime) 1 else 0, "pre_enabled" to if (c.preEnabled) 1 else 0, "pre_offset_minutes" to c.preMinutes.coerceIn(5, 60), "post_enabled" to if (c.postEnabled) 1 else 0, "post_offset_minutes" to c.postMinutes.coerceIn(5, 180), "countdown_enabled" to if (c.countdown) 1 else 0, "updated_at_utc" to D.now()))
}

// ---------- Timetable snapshots ----------
fun Repository.prayerTimes(date: LocalDate, profile: LocationProfile = activeLocation() ?: LocationProfile("default", "Nairobi, Kenya", latitude = -1.2864, longitude = 36.8172, timezoneId = "Africa/Nairobi", isActive = true), config: PrayerConfig = prayerConfig()): PrayerDayTimes = prayerEngine.calculate(date, profile, config)

fun Repository.snapshotPrayerDay(times: PrayerDayTimes, profile: LocationProfile, config: PrayerConfig): String {
    val hash = times.configHash
    val existing = db.scalarString("SELECT id FROM prayer_time_cache WHERE local_date = ? AND location_profile_id = ? AND configuration_hash = ?", times.localDate, profile.id, hash)
    val timesJson = JSONObject(times.times as Map<*, *>).toString()
    val windowsJson = JSONObject().apply { times.windows.forEach { (k, v) -> put(k, JSONObject().put("start", v.first).put("end", v.second)) } }.toString()
    val offsets = JSONObject(mapOf("FAJR" to config.fajrOffset, "SUNRISE" to config.sunriseOffset, "DHUHR" to config.dhuhrOffset, "ASR" to config.asrOffset, "MAGHRIB" to config.maghribOffset, "ISHA" to config.ishaOffset)).toString()
    val utcOffset = ZoneId.of(profile.timezoneId).rules.getOffset(java.time.Instant.ofEpochMilli(times.times["FAJR"] ?: D.now())).totalSeconds
    if (existing != null) {
        db.update("prayer_time_cache", "id = ?", arrayOf(existing), mapOf("times_utc_json" to timesJson, "windows_utc_json" to windowsJson, "calculated_at_utc" to D.now()))
        return existing
    }
    val id = D.uuid()
    db.insert("prayer_time_cache", mapOf("id" to id, "local_date" to times.localDate, "location_profile_id" to profile.id, "latitude_snapshot" to profile.latitude, "longitude_snapshot" to profile.longitude, "elevation_m_snapshot" to profile.elevationM, "timezone_id" to profile.timezoneId, "utc_offset_seconds" to utcOffset, "method_id" to config.methodId, "method_parameters_json" to "{}", "asr_factor" to config.asrFactor, "high_latitude_rule" to config.highLatRule, "isha_end_rule" to config.ishaEndRule, "minute_offsets_json" to offsets, "engine_name" to prayerEngine.engineName, "engine_version" to prayerEngine.engineVersion, "configuration_hash" to hash, "calculated_at_utc" to D.now(), "times_utc_json" to timesJson, "windows_utc_json" to windowsJson))
    return id
}
fun Repository.snapshotWindow(snapshotId: String?, prayerType: String): Pair<Long, Long>? {
    if (snapshotId == null) return null
    return db.queryOne("SELECT windows_utc_json FROM prayer_time_cache WHERE id = ?", snapshotId) { it.str("windows_utc_json") }?.let { s -> try { val o = JSONObject(s).getJSONObject(prayerType); o.getLong("start") to o.getLong("end") } catch (_: Exception) { null } }
}
fun Repository.snapshotInfo(snapshotId: String?): String? {
    if (snapshotId == null) return null
    return db.queryOne("SELECT c.method_id, c.engine_name, c.engine_version, c.location_profile_id, (SELECT name FROM location_profiles l WHERE l.id = c.location_profile_id) AS loc FROM prayer_time_cache c WHERE c.id = ?", snapshotId) {
        val loc = it.strN("loc") ?: "Saved location"
        val method = AdhanPrayerEngine.METHODS.firstOrNull { m -> m.first == it.str("method_id") }?.second ?: it.str("method_id")
        "$loc · $method · ${it.str("engine_name")} ${it.str("engine_version")}"
    }
}

// ---------- Obligatory prayer records ----------
fun Repository.prayerRecords(from: String, to: String): Map<Pair<String, String>, PrayerRecord> = db.query("SELECT * FROM prayer_records WHERE prayer_day_local_date BETWEEN ? AND ?", from, to) { it.toPrayerRecord() }.associateBy { it.prayerDay to it.prayerType }
fun Repository.prayerRecord(day: String, type: String): PrayerRecord? = db.queryOne("SELECT * FROM prayer_records WHERE prayer_day_local_date = ? AND prayer_type = ?", day, type) { it.toPrayerRecord() }
fun Repository.prayerRecordById(id: String): PrayerRecord? = db.queryOne("SELECT * FROM prayer_records WHERE id = ?", id) { it.toPrayerRecord() }

private fun prayerJson(r: PrayerRecord?): String? = r?.let { JSONObject().put("status", it.status).put("actual_time_utc", it.actualTimeUtc).put("note", it.notes).put("qasr", it.qasr).put("combination", it.combinationType).toString() }

/** Creates or updates an obligatory prayer record with an immutable history row in one transaction. */
fun Repository.setPrayerRecord(day: String, type: String, status: String, snapshotId: String? = null, actualTimeUtc: Long? = null, actualLocalTime: String? = null, note: String = "", overrideReason: String? = null, manualException: Boolean = false, qasr: Boolean = false, combinationType: String? = null, naReason: String? = null, changedVia: String = "APP"): PrayerRecord? {
    if (status !in AdhanPrayerEngine.STATUSES) return null
    if (note.length > 2000 || (overrideReason?.length ?: 0) > 200) return null
    val existing = prayerRecord(day, type); val now = D.now(); val id = existing?.id ?: D.uuid()
    val zone = activeLocation()?.timezoneId ?: ZoneId.systemDefault().id
    val rec = PrayerRecord(id, day, type, existing?.timezoneId ?: zone, snapshotId ?: existing?.snapshotId, status, if (status == "NOT_APPLICABLE") naReason else null, actualTimeUtc, actualLocalTime, if (actualTimeUtc != null) ZoneId.systemDefault().id else null, manualException, overrideReason, note.take(2000), qasr, combinationType, existing?.createdAt ?: now, now)
    db.transaction {
        val values = mapOf("id" to rec.id, "prayer_day_local_date" to day, "prayer_type" to type, "timezone_id" to rec.timezoneId, "timetable_snapshot_id" to rec.snapshotId, "status" to status, "not_applicable_reason" to rec.naReason, "actual_time_utc" to rec.actualTimeUtc, "actual_local_datetime" to rec.actualLocalTime, "actual_time_timezone_id" to rec.actualTimeTimezoneId, "is_manual_exception" to if (manualException) 1 else 0, "status_override_reason" to rec.overrideReason, "notes_document_json" to JSONObject().put("plain", rec.notes).toString(), "qasr" to if (qasr) 1 else 0, "combined_with_prayer_record_id" to null, "combination_type" to combinationType, "created_at_utc" to rec.createdAt, "updated_at_utc" to now)
        if (existing == null) db.insert("prayer_records", values) else db.update("prayer_records", "id = ?", arrayOf(id), values)
        db.insert("prayer_record_history", mapOf("id" to D.uuid(), "prayer_record_id" to id, "prayer_day_local_date" to day, "prayer_type" to type, "change_type" to if (existing == null) "CREATE" else "UPDATE", "before_json" to prayerJson(existing), "after_json" to prayerJson(rec), "changed_at_utc" to now, "changed_via" to changedVia))
        val evType = when (status) { "ON_TIME", "LATE" -> "OBLIGATORY_PRAYER_RECORDED"; "MISSED" -> "PRAYER_MISSED"; "EXCUSED" -> "PRAYER_EXCUSED"; else -> "PRAYER_NOT_APPLICABLE" }
        logEvent(evType, "PRAYER_RECORD", id, idempotencyKey = "prayer:${day}:${type}:${status}:${D.uuid()}", origin = "APP", localDate = null, newJson = JSONObject().put("status", status).toString())
        indexSearchRecord("PRAYER_RECORD", id)
    }
    return prayerRecord(day, type)
}

fun Repository.removePrayerRecord(id: String): Boolean {
    val rec = prayerRecordById(id) ?: return false
    if ((db.scalarLong("SELECT COUNT(*) FROM qada_records WHERE original_prayer_record_id = ? AND removed_at_utc IS NULL", id) ?: 0) > 0) return false
    val now = D.now()
    db.transaction {
        db.insert("prayer_record_history", mapOf("id" to D.uuid(), "prayer_record_id" to id, "prayer_day_local_date" to rec.prayerDay, "prayer_type" to rec.prayerType, "change_type" to "REMOVE", "before_json" to prayerJson(rec), "after_json" to null, "changed_at_utc" to now, "changed_via" to "APP"))
        db.delete("prayer_records", "id = ?", id)
        deleteSearchIndex("PRAYER_RECORD", id)
    }
    return true
}
fun Repository.prayerHistory(day: String, type: String): List<PrayerHistory> = db.query("SELECT * FROM prayer_record_history WHERE prayer_day_local_date = ? AND prayer_type = ? ORDER BY changed_at_utc DESC", day, type) { PrayerHistory(it.str("id"), it.strN("prayer_record_id"), it.str("prayer_day_local_date"), it.str("prayer_type"), it.str("change_type"), it.strN("before_json"), it.strN("after_json"), it.lng("changed_at_utc"), it.str("changed_via")) }

// ---------- Qada ----------
fun Repository.qadaFor(recordId: String): List<QadaRecord> = db.query("SELECT * FROM qada_records WHERE original_prayer_record_id = ? AND removed_at_utc IS NULL ORDER BY made_up_at_utc", recordId) { it.toQada() }
fun Repository.addQada(recordId: String, madeUpAt: Long, note: String = "", actualTimeUtc: Long? = null): QadaRecord? {
    val rec = prayerRecordById(recordId) ?: return null
    if (rec.status != "MISSED") return null
    val id = D.uuid(); val now = D.now(); val s = loadSettings(); val zone = rec.timezoneId
    val localDate = D.dateOf(madeUpAt, ZoneId.of(zone))
    db.insert("qada_records", mapOf("id" to id, "original_prayer_record_id" to recordId, "made_up_at_utc" to madeUpAt, "local_date" to localDate, "timezone_id" to zone, "actual_time_utc" to actualTimeUtc, "note_document_json" to JSONObject().put("plain", note.take(2000)).toString(), "removed_at_utc" to null, "created_at_utc" to now, "updated_at_utc" to now))
    return qadaFor(recordId).firstOrNull { it.id == id }
}
fun Repository.removeQada(id: String) { db.update("qada_records", "id = ?", arrayOf(id), mapOf("removed_at_utc" to D.now(), "updated_at_utc" to D.now())) }

// ---------- Sunnah / voluntary / Jumu'ah ----------
fun Repository.sunnahTypes(includeDisabled: Boolean = true): List<SunnahType> {
    val state = if (includeDisabled) "record_state = 'ACTIVE'" else "record_state = 'ACTIVE' AND is_enabled = 1"
    return db.query("SELECT * FROM sunnah_prayer_types WHERE $state ORDER BY sort_order, name") { it.toSunnah() }
}
fun Repository.saveSunnahType(t: SunnahType, isNew: Boolean) {
    val now = D.now()
    if (isNew) {
        if (t.name.isBlank() || t.name.length > 60) return
        db.insert("sunnah_prayer_types", mapOf("id" to t.id, "system_key" to null, "name" to t.name.trim(), "category" to t.category, "anchor" to t.anchor, "rakah_target" to t.rakahTarget.coerceIn(1, 100), "is_enabled" to if (t.enabled) 1 else 0, "counts_toward_streak" to if (t.countsTowardStreak) 1 else 0, "is_system" to 0, "sort_order" to t.sortOrder, "notes" to t.notes.take(500), "record_state" to "ACTIVE", "created_at_utc" to now, "updated_at_utc" to now))
    } else db.update("sunnah_prayer_types", "id = ?", arrayOf(t.id), mapOf("name" to t.name.trim().take(60), "category" to t.category, "anchor" to t.anchor, "rakah_target" to t.rakahTarget.coerceIn(1, 100), "is_enabled" to if (t.enabled) 1 else 0, "counts_toward_streak" to if (t.countsTowardStreak) 1 else 0, "sort_order" to t.sortOrder, "notes" to t.notes.take(500), "updated_at_utc" to now))
}
fun Repository.archiveSunnahType(t: SunnahType) {
    if (t.isSystem) db.update("sunnah_prayer_types", "id = ?", arrayOf(t.id), mapOf("is_enabled" to 0, "updated_at_utc" to D.now()))
    else db.update("sunnah_prayer_types", "id = ?", arrayOf(t.id), mapOf("record_state" to "ARCHIVED", "updated_at_utc" to D.now()))
}
fun Repository.voluntaryForDay(day: String): List<VoluntaryRecord> = db.query("SELECT * FROM voluntary_prayer_records WHERE prayer_day_local_date = ? ORDER BY sequence", day) { it.toVoluntary() }
fun Repository.voluntaryFor(day: String, typeId: String): VoluntaryRecord? = db.queryOne("SELECT * FROM voluntary_prayer_records WHERE prayer_day_local_date = ? AND type_id = ? AND sequence = 0", day, typeId) { it.toVoluntary() }
fun Repository.setVoluntary(typeId: String, day: String, state: String, rakahs: Int? = null, note: String = ""): VoluntaryRecord? {
    val existing = voluntaryFor(day, typeId); val now = D.now(); val id = existing?.id ?: D.uuid(); val zone = activeLocation()?.timezoneId ?: ZoneId.systemDefault().id
    db.transaction {
        val vals = mapOf("id" to id, "type_id" to typeId, "prayer_day_local_date" to day, "timezone_id" to zone, "sequence" to 0, "state" to state, "rakahs_performed" to rakahs, "performed_at_utc" to if (state == "COMPLETED") now else null, "note_document_json" to JSONObject().put("plain", note.take(2000)).toString(), "timetable_snapshot_id" to null, "updated_at_utc" to now)
        if (existing == null) db.insert("voluntary_prayer_records", vals + ("created_at_utc" to now)) else db.update("voluntary_prayer_records", "id = ?", arrayOf(id), vals)
        if (state == "COMPLETED" && existing?.state != "COMPLETED") logEvent("VOLUNTARY_PRAYER_RECORDED", "VOLUNTARY", typeId, idempotencyKey = "voluntary:$typeId:$day:${D.uuid()}", localDate = day, newJson = JSONObject().put("state", "COMPLETED").toString())
        if (state != "COMPLETED" && existing?.state == "COMPLETED") {
            val comp = D.uuid()
            db.insert("activity_events", mapOf("id" to comp, "event_type" to "VOLUNTARY_PRAYER_REVERSED", "source_type" to "VOLUNTARY", "source_id" to typeId, "occurred_at_utc" to now, "local_date" to day, "timezone_id" to zone, "rollover_minutes" to loadSettings().rolloverMinutes, "origin" to "APP", "origin_id" to null, "idempotency_key" to "voluntary_rev:$typeId:$day:$comp", "previous_state_json" to null, "new_state_json" to null, "reversed_by_event_id" to null))
            db.exec("UPDATE activity_events SET reversed_by_event_id = ? WHERE source_id = ? AND local_date = ? AND event_type = 'VOLUNTARY_PRAYER_RECORDED' AND reversed_by_event_id IS NULL", comp, typeId, day)
        }
    }
    return voluntaryFor(day, typeId)
}
fun Repository.clearVoluntary(day: String, typeId: String) {
    val existing = voluntaryFor(day, typeId) ?: return
    val now = D.now()
    db.transaction {
        if (existing.state == "COMPLETED") {
            val comp = D.uuid(); val zone = existing.timezoneId
            db.insert("activity_events", mapOf("id" to comp, "event_type" to "VOLUNTARY_PRAYER_REVERSED", "source_type" to "VOLUNTARY", "source_id" to typeId, "occurred_at_utc" to now, "local_date" to day, "timezone_id" to zone, "rollover_minutes" to loadSettings().rolloverMinutes, "origin" to "APP", "origin_id" to null, "idempotency_key" to "voluntary_rev:$typeId:$day:$comp", "previous_state_json" to null, "new_state_json" to null, "reversed_by_event_id" to null))
            db.exec("UPDATE activity_events SET reversed_by_event_id = ? WHERE source_id = ? AND local_date = ? AND event_type = 'VOLUNTARY_PRAYER_RECORDED' AND reversed_by_event_id IS NULL", comp, typeId, day)
        }
        db.delete("voluntary_prayer_records", "id = ?", existing.id)
    }
}

fun Repository.jumuahFor(day: String): JumuahRecord? = db.queryOne("SELECT * FROM jumuah_records WHERE prayer_day_local_date = ?", day) { JumuahRecord(it.str("id"), it.str("prayer_day_local_date"), it.str("timezone_id"), it.lngN("performed_at_utc"), it.strN("note_document_json")?.let { n -> try { JSONObject(n).optString("plain", "") } catch (_: Exception) { "" } } ?: "", it.strN("linked_dhuhr_prayer_record_id")) }
fun Repository.setJumuah(day: String, performed: Boolean, note: String = "", linkedDhuhrId: String? = null): JumuahRecord? {
    val existing = jumuahFor(day); val now = D.now(); val id = existing?.id ?: D.uuid(); val zone = activeLocation()?.timezoneId ?: ZoneId.systemDefault().id
    val vals = mapOf("id" to id, "prayer_day_local_date" to day, "timezone_id" to zone, "performed_at_utc" to if (performed) (existing?.performedAt ?: now) else null, "note_document_json" to JSONObject().put("plain", note.take(2000)).toString(), "linked_dhuhr_prayer_record_id" to linkedDhuhrId, "updated_at_utc" to now)
    if (existing == null) db.insert("jumuah_records", vals + ("created_at_utc" to now)) else db.update("jumuah_records", "id = ?", arrayOf(id), vals)
    if (performed) logEvent("JUMUAH_RECORDED", "JUMUAH", id, idempotencyKey = "jumuah:$day:${D.uuid()}", localDate = day)
    return jumuahFor(day)
}

data class PrayerStats(
    val totalSlots: Int, val onTime: Int, val late: Int, val missed: Int, val excused: Int, val notApplicable: Int, val unrecorded: Int,
    val recorded: Int, val performed: Int, val applicable: Int, val qada: Int, val sunnahCompleted: Int, val jumuahCount: Int, val onTimePct: Int, val recordedPct: Int,
) { val onTimeSummary: String get() = "$onTime of ${onTime + late + missed} recorded as on time" }

fun Repository.prayerStats(from: String, to: String): PrayerStats {
    val recs = prayerRecords(from, to).values
    val days = (ChronoUnit.DAYS.between(D.parse(from), D.parse(to)) + 1).coerceAtLeast(0).toInt()
    val totalSlots = days * 5
    val onTime = recs.count { it.status == "ON_TIME" }; val late = recs.count { it.status == "LATE" }; val missed = recs.count { it.status == "MISSED" }
    val excused = recs.count { it.status == "EXCUSED" }; val na = recs.count { it.status == "NOT_APPLICABLE" }
    val applicable = totalSlots - excused - na
    val recordedApplicable = onTime + late + missed
    val unrecorded = (applicable - recordedApplicable).coerceAtLeast(0)
    val qada = (db.scalarLong("SELECT COUNT(*) FROM qada_records q WHERE q.removed_at_utc IS NULL AND q.local_date BETWEEN ? AND ?", from, to) ?: 0L).toInt()
    val sunnah = (db.scalarLong("SELECT COUNT(*) FROM voluntary_prayer_records WHERE state='COMPLETED' AND prayer_day_local_date BETWEEN ? AND ?", from, to) ?: 0L).toInt()
    val jum = (db.scalarLong("SELECT COUNT(*) FROM jumuah_records WHERE performed_at_utc IS NOT NULL AND prayer_day_local_date BETWEEN ? AND ?", from, to) ?: 0L).toInt()
    val onPct = if (onTime + late + missed == 0) 0 else onTime * 100 / (onTime + late + missed)
    val recPct = if (applicable <= 0) 0 else recordedApplicable * 100 / applicable
    return PrayerStats(totalSlots, onTime, late, missed, excused, na, unrecorded, onTime + late + missed, onTime + late, applicable, qada, sunnah, jum, onPct, recPct)
}

/** Recalculates stored timetable snapshots referenced by historical records (explicit user action only). */
fun Repository.recalculateHistoricalPrayerTimes(): Int {
    val profile = activeLocation() ?: return 0; val cfg = prayerConfig()
    val ids = db.query("SELECT DISTINCT timetable_snapshot_id AS sid FROM prayer_records WHERE timetable_snapshot_id IS NOT NULL") { it.str("sid") }
    var n = 0
    ids.forEach { sid ->
        val row = db.queryOne("SELECT local_date FROM prayer_time_cache WHERE id = ?", sid) { it.str("local_date") } ?: return@forEach
        val t = prayerEngine.calculate(D.parse(row), profile, cfg)
        val windowsJson = JSONObject().apply { t.windows.forEach { (k, v) -> put(k, JSONObject().put("start", v.first).put("end", v.second)) } }.toString()
        db.update("prayer_time_cache", "id = ?", arrayOf(sid), mapOf("times_utc_json" to JSONObject(t.times as Map<*, *>).toString(), "windows_utc_json" to windowsJson, "calculated_at_utc" to D.now()))
        n++
    }
    logDiagnostic("PRAYER_RECALC", "spiritual", "Recalculated $n historical timetable snapshots")
    return n
}
