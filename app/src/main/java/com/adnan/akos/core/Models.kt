package com.adnan.akos.core

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

/** Generation and date helpers shared by the whole app. */
object D {
    fun uuid(): String = UUID.randomUUID().toString().lowercase()
    fun now(): Long = System.currentTimeMillis()
    fun zone(): ZoneId = ZoneId.systemDefault()
    fun today(rollover: Int = 0): String = logicalDate(LocalDateTime.now(), rollover)
    fun logicalDate(dt: LocalDateTime, rolloverMinutes: Int): String {
        var d = dt.toLocalDate()
        if (rolloverMinutes > 0 && dt.toLocalTime().toSecondOfDay() < rolloverMinutes * 60) d = d.minusDays(1)
        return d.toString()
    }
    fun parse(s: String): LocalDate = try { LocalDate.parse(s.take(10)) } catch (_: Exception) { LocalDate.now() }
    fun parseDateTime(s: String): LocalDateTime? = try { LocalDateTime.parse(s.take(19)) } catch (_: Exception) { null }
    fun fmt(iso: String?, pattern: String = "d MMM yyyy"): String = if (iso.isNullOrBlank()) "" else try {
        LocalDate.parse(iso.take(10)).format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    } catch (_: Exception) { iso ?: "" }
    fun fmtLong(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
    fun fmtMillis(ms: Long, pattern: String = "d MMM yyyy, HH:mm"): String =
        Instant.ofEpochMilli(ms).atZone(zone()).format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    fun fmtTime(ms: Long, use24: Boolean = true): String =
        Instant.ofEpochMilli(ms).atZone(zone()).format(DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm a", Locale.ENGLISH))
    fun fmtLocalTime(t: LocalTime): String = t.format(DateTimeFormatter.ofPattern("HH:mm"))
    fun startOfDay(date: LocalDate, z: ZoneId = zone()): Long = date.atStartOfDay(z).toInstant().toEpochMilli()
    fun endOfDay(date: LocalDate, z: ZoneId = zone()): Long = date.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli() - 1
    fun millisAt(date: String, time: String, z: ZoneId = zone()): Long? = try {
        LocalDate.parse(date).atTime(LocalTime.parse(time.take(5))).atZone(z).toInstant().toEpochMilli()
    } catch (_: Exception) { null }
    fun dateOf(ms: Long, z: ZoneId = zone()): String = Instant.ofEpochMilli(ms).atZone(z).toLocalDate().toString()
    fun timeOf(ms: Long, z: ZoneId = zone()): String = Instant.ofEpochMilli(ms).atZone(z).toLocalTime().withSecond(0).withNano(0).toString().take(5)
    fun daysBetween(a: String, b: String): Long = ChronoUnit.DAYS.between(parse(a), parse(b))
    fun relativeDay(iso: String, today: String): String {
        val d = daysBetween(today, iso)
        return when (d) { 0L -> "Today"; 1L -> "Tomorrow"; -1L -> "Yesterday"; else -> fmt(iso, "EEE, d MMM") }
    }
    fun weekdayShort(iso: String): String = parse(iso).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    fun isoWeekStart(date: LocalDate, weekStart: String): LocalDate {
        val target = when (weekStart) { "SUNDAY" -> java.time.DayOfWeek.SUNDAY; "SATURDAY" -> java.time.DayOfWeek.SATURDAY; else -> java.time.DayOfWeek.MONDAY }
        var d = date
        while (d.dayOfWeek != target) d = d.minusDays(1)
        return d
    }
    fun wordCount(text: String): Int = Regex("[\\p{L}\\p{N}]+(?:['’][\\p{L}]+)?").findAll(text).count()
    fun timeAgo(ms: Long): String {
        val diff = System.currentTimeMillis() - ms
        return when {
            diff < 60_000 -> "just now"
            diff < 3_600_000 -> "${diff / 60_000}m ago"
            diff < 86_400_000 -> "${diff / 3_600_000}h ago"
            diff < 604_800_000 -> "${diff / 86_400_000}d ago"
            else -> fmtMillis(ms, "d MMM yyyy")
        }
    }
    fun greeting(now: LocalTime = LocalTime.now()): String = when (now.hour) {
        in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..20 -> "Good evening"; else -> "Welcome back"
    }
}

/** Non-secret user preferences. Persisted as JSON in app_settings. */
data class Settings(
    val theme: String = "system",
    val accent: String = "orange",
    val appLanguage: String = "en",
    val appFont: String = "geist",
    val startTab: String = "home",
    val density: String = "comfortable",
    val journalFontSize: Int = 17,
    val use24h: Boolean = false,
    val weekStart: String = "MONDAY",
    val rolloverMinutes: Int = 0,
    val defaultEntryTypeId: String = "",
    val defaultCollectionId: String = "",
    val journalDefaultPrivate: Boolean = false,
    val privateReauthMinutes: Int = 5,
    val versionRetention: Int = 20,
    val trashRetentionDays: Int = 30,
    val recentSearchEnabled: Boolean = true,
    val preferredName: String = "",
    val motivationalEnabled: Boolean = true,
    val heatmapView: String = "absolute",
    val pauseStreaksWhenAway: Boolean = false,
    val habitBackfillDays: Int = 7,
    val actionableTaskNotifications: Boolean = false,
    val preciseTaskReminders: Boolean = false,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val screenshotProtection: Boolean = true,
    val haptics: Boolean = true,
    val widgetPrivacy: String = "hide_when_locked",
    val notificationPrivacy: Boolean = false,
    val catchUpSummary: Boolean = true,
    val backupReminderDays: Int = 30,
    val lockTimeoutSeconds: Int = 0,
    val lockOnScreenOff: Boolean = false,
    val biometricEnabled: Boolean = false,
    val biometricEnvelopePresent: Boolean = false,
    val deviceCredentialFallback: Boolean = false,
    val appLockEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStart: String = "22:00",
    val quietHoursEnd: String = "06:00",
    val prayerAlertsInQuietHours: Boolean = true,
    val journalReminderEnabled: Boolean = false,
    val journalReminderTime: String = "21:00",
    val weeklyReviewDay: String = "FRIDAY",
    val weeklyReviewReminder: Boolean = false,
    val monthlyReviewReminder: Boolean = false,
    val achievementNotifications: Boolean = false,
    val defaultTaskSort: String = "due",
    val defaultProjectId: String = "",
    val lastBackupAt: Long = 0L,
    val lastMotivationDate: String = "",
    val lastMotivationId: Int = -1,
    val onboardingComplete: Boolean = false,
    val pendingRecoveryPrompt: Boolean = true,
    val lastReviewPromptAt: Long = 0L,
    val lastDeviceZone: String = "",
    val travelDismissedZone: String = "",
) {
    fun json(): String = JSONObject().apply {
        put("theme", theme); put("accent", accent); put("appLanguage", appLanguage); put("appFont", appFont); put("startTab", startTab); put("density", density)
        put("journalFontSize", journalFontSize); put("use24h", use24h); put("weekStart", weekStart)
        put("rolloverMinutes", rolloverMinutes); put("defaultEntryTypeId", defaultEntryTypeId)
        put("defaultCollectionId", defaultCollectionId); put("journalDefaultPrivate", journalDefaultPrivate)
        put("privateReauthMinutes", privateReauthMinutes); put("versionRetention", versionRetention)
        put("trashRetentionDays", trashRetentionDays); put("recentSearchEnabled", recentSearchEnabled)
        put("preferredName", preferredName); put("motivationalEnabled", motivationalEnabled)
        put("heatmapView", heatmapView); put("pauseStreaksWhenAway", pauseStreaksWhenAway)
        put("habitBackfillDays", habitBackfillDays); put("actionableTaskNotifications", actionableTaskNotifications)
        put("preciseTaskReminders", preciseTaskReminders); put("reducedMotion", reducedMotion)
        put("highContrast", highContrast); put("screenshotProtection", screenshotProtection)
        put("haptics", haptics); put("widgetPrivacy", widgetPrivacy); put("notificationPrivacy", notificationPrivacy)
        put("catchUpSummary", catchUpSummary); put("backupReminderDays", backupReminderDays)
        put("lockTimeoutSeconds", lockTimeoutSeconds); put("lockOnScreenOff", lockOnScreenOff)
        put("biometricEnabled", biometricEnabled); put("biometricEnvelopePresent", biometricEnvelopePresent)
        put("deviceCredentialFallback", deviceCredentialFallback); put("appLockEnabled", appLockEnabled)
        put("quietHoursEnabled", quietHoursEnabled); put("quietHoursStart", quietHoursStart)
        put("quietHoursEnd", quietHoursEnd); put("prayerAlertsInQuietHours", prayerAlertsInQuietHours)
        put("journalReminderEnabled", journalReminderEnabled); put("journalReminderTime", journalReminderTime)
        put("weeklyReviewDay", weeklyReviewDay); put("weeklyReviewReminder", weeklyReviewReminder)
        put("monthlyReviewReminder", monthlyReviewReminder); put("achievementNotifications", achievementNotifications)
        put("defaultTaskSort", defaultTaskSort); put("defaultProjectId", defaultProjectId)
        put("lastBackupAt", lastBackupAt); put("lastMotivationDate", lastMotivationDate)
        put("lastMotivationId", lastMotivationId); put("onboardingComplete", onboardingComplete)
        put("pendingRecoveryPrompt", pendingRecoveryPrompt); put("lastReviewPromptAt", lastReviewPromptAt)
        put("lastDeviceZone", lastDeviceZone); put("travelDismissedZone", travelDismissedZone)
    }.toString()

    companion object {
        fun from(o: JSONObject?): Settings {
            if (o == null) return Settings()
            val d = Settings()
            fun s(k: String, def: String) = o.optString(k, def)
            fun b(k: String, def: Boolean) = o.optBoolean(k, def)
            fun i(k: String, def: Int) = o.optInt(k, def)
            fun l(k: String, def: Long) = o.optLong(k, def)
            return Settings(
                theme = s("theme", d.theme), accent = s("accent", d.accent), appLanguage = s("appLanguage", d.appLanguage), appFont = s("appFont", d.appFont), startTab = s("startTab", d.startTab),
                density = s("density", d.density), journalFontSize = i("journalFontSize", d.journalFontSize),
                use24h = b("use24h", d.use24h), weekStart = s("weekStart", d.weekStart),
                rolloverMinutes = i("rolloverMinutes", d.rolloverMinutes), defaultEntryTypeId = s("defaultEntryTypeId", d.defaultEntryTypeId),
                defaultCollectionId = s("defaultCollectionId", d.defaultCollectionId),
                journalDefaultPrivate = b("journalDefaultPrivate", d.journalDefaultPrivate),
                privateReauthMinutes = i("privateReauthMinutes", d.privateReauthMinutes),
                versionRetention = i("versionRetention", d.versionRetention), trashRetentionDays = i("trashRetentionDays", d.trashRetentionDays),
                recentSearchEnabled = b("recentSearchEnabled", d.recentSearchEnabled), preferredName = s("preferredName", d.preferredName),
                motivationalEnabled = b("motivationalEnabled", d.motivationalEnabled), heatmapView = s("heatmapView", d.heatmapView),
                pauseStreaksWhenAway = b("pauseStreaksWhenAway", d.pauseStreaksWhenAway), habitBackfillDays = i("habitBackfillDays", d.habitBackfillDays),
                actionableTaskNotifications = b("actionableTaskNotifications", d.actionableTaskNotifications),
                preciseTaskReminders = b("preciseTaskReminders", d.preciseTaskReminders), reducedMotion = b("reducedMotion", d.reducedMotion),
                highContrast = b("highContrast", d.highContrast), screenshotProtection = b("screenshotProtection", d.screenshotProtection),
                haptics = b("haptics", d.haptics), widgetPrivacy = s("widgetPrivacy", d.widgetPrivacy),
                notificationPrivacy = b("notificationPrivacy", d.notificationPrivacy), catchUpSummary = b("catchUpSummary", d.catchUpSummary),
                backupReminderDays = i("backupReminderDays", d.backupReminderDays), lockTimeoutSeconds = i("lockTimeoutSeconds", d.lockTimeoutSeconds),
                lockOnScreenOff = b("lockOnScreenOff", d.lockOnScreenOff), biometricEnabled = b("biometricEnabled", d.biometricEnabled),
                biometricEnvelopePresent = b("biometricEnvelopePresent", d.biometricEnvelopePresent),
                deviceCredentialFallback = b("deviceCredentialFallback", d.deviceCredentialFallback),
                appLockEnabled = b("appLockEnabled", d.appLockEnabled), quietHoursEnabled = b("quietHoursEnabled", d.quietHoursEnabled),
                quietHoursStart = s("quietHoursStart", d.quietHoursStart), quietHoursEnd = s("quietHoursEnd", d.quietHoursEnd),
                prayerAlertsInQuietHours = b("prayerAlertsInQuietHours", d.prayerAlertsInQuietHours),
                journalReminderEnabled = b("journalReminderEnabled", d.journalReminderEnabled),
                journalReminderTime = s("journalReminderTime", d.journalReminderTime), weeklyReviewDay = s("weeklyReviewDay", d.weeklyReviewDay),
                weeklyReviewReminder = b("weeklyReviewReminder", d.weeklyReviewReminder),
                monthlyReviewReminder = b("monthlyReviewReminder", d.monthlyReviewReminder),
                achievementNotifications = b("achievementNotifications", d.achievementNotifications),
                defaultTaskSort = s("defaultTaskSort", d.defaultTaskSort), defaultProjectId = s("defaultProjectId", d.defaultProjectId),
                lastBackupAt = l("lastBackupAt", d.lastBackupAt), lastMotivationDate = s("lastMotivationDate", d.lastMotivationDate),
                lastMotivationId = i("lastMotivationId", d.lastMotivationId), onboardingComplete = b("onboardingComplete", d.onboardingComplete),
                pendingRecoveryPrompt = b("pendingRecoveryPrompt", d.pendingRecoveryPrompt),
                lastReviewPromptAt = l("lastReviewPromptAt", d.lastReviewPromptAt),
                lastDeviceZone = s("lastDeviceZone", d.lastDeviceZone),
                travelDismissedZone = s("travelDismissedZone", d.travelDismissedZone),
            )
        }
    }
}

data class EntryType(val id: String, val name: String, val iconKey: String = "book-open", val sortOrder: Int = 0, val isSystem: Boolean = false, val systemKey: String? = null, val recordState: String = "ACTIVE")
data class Collection(val id: String, val name: String, val description: String = "", val colourKey: String = "orange", val isHidden: Boolean = false, val sortOrder: Int = 0, val recordState: String = "ACTIVE")
data class Tag(val id: String, val name: String, val normalisedName: String, val colourKey: String = "orange", val recordState: String = "ACTIVE")
data class Mood(val id: String, val label: String, val iconKey: String = "sun", val sortOrder: Int = 0, val recordState: String = "ACTIVE")
data class Template(val id: String, val name: String, val description: String = "", val entryTypeId: String? = null, val body: String = "", val isSystem: Boolean = false, val systemKey: String? = null, val recordState: String = "ACTIVE")
data class Prompt(val id: String, val text: String, val category: String = "Reflection", val isSystem: Boolean = false, val systemKey: String? = null, val recordState: String = "ACTIVE")

data class Attachment(val id: String, val parentType: String, val parentId: String, val relativePath: String, val displayName: String, val description: String = "", val mimeType: String, val byteSize: Long, val sha256: String, val createdAt: Long, val recordState: String = "ACTIVE")

data class JournalEntry(
    val id: String, val title: String, val body: String, val entryTypeId: String, val collectionId: String? = null,
    val moodId: String? = null, val isPrivate: Boolean = false, val isPinned: Boolean = false, val isFavourite: Boolean = false,
    val locationLabel: String? = null, val localDate: String, val timezoneId: String = ZoneId.systemDefault().id, val rolloverMinutes: Int = 0,
    val publishedAt: Long? = null, val versionNumber: Int = 1, val wordCount: Int = D.wordCount(body),
    val createdAt: Long = D.now(), val updatedAt: Long = D.now(), val recordState: String = "ACTIVE",
    val archivedAt: Long? = null, val trashedAt: Long? = null,
)
data class Fragment(
    val id: String, val title: String = "", val body: String, val isFavourite: Boolean = false, val collectionId: String? = null,
    val localDate: String, val convertedEntryId: String? = null, val versionNumber: Int = 1,
    val createdAt: Long = D.now(), val updatedAt: Long = D.now(), val recordState: String = "ACTIVE",
    val archivedAt: Long? = null, val trashedAt: Long? = null,
)

data class Project(val id: String, val name: String, val description: String = "", val iconKey: String = "folder", val status: String = "ACTIVE", val colourKey: String = "orange", val startDate: String? = null, val targetDate: String? = null, val completedAt: Long? = null, val createdAt: Long = D.now(), val updatedAt: Long = D.now(), val recordState: String = "ACTIVE", val archivedAt: Long? = null, val trashedAt: Long? = null)
data class Task(
    val id: String, val parentTaskId: String? = null, val projectId: String? = null, val title: String, val description: String = "",
    val status: String = "TODO", val priority: String = "NORMAL", val startDate: String? = null, val dueDate: String? = null,
    val dueTime: String? = null, val dueAtUtc: Long? = null, val recurrenceType: String? = null, val recurrenceConfig: String = "{}",
    val sourceRuleId: String? = null, val occurrenceDate: String? = null, val isPinned: Boolean = false, val pinnedOrder: Int? = null,
    val sortOrder: Int = 0, val depth: Int = 0, val completedAt: Long? = null, val completedFrom: String? = null,
    val cancelledAt: Long? = null, val reminderAtUtc: Long? = null, val createdAt: Long = D.now(), val updatedAt: Long = D.now(),
    val recordState: String = "ACTIVE", val archivedAt: Long? = null, val trashedAt: Long? = null,
    val categoryIds: List<String> = emptyList(), val tags: List<String> = emptyList(),
)
data class TaskCategory(val id: String, val name: String, val colourKey: String = "orange", val iconKey: String = "tag", val sortOrder: Int = 0, val recordState: String = "ACTIVE")
data class SavedFilter(val id: String, val name: String, val filterType: String = "TASK", val filterConfig: String = "{}", val sortConfig: String = "due", val isPinned: Boolean = false)

data class HabitVersion(val id: String, val habitId: String, val versionNumber: Int, val effectiveFrom: String, val frequencyType: String, val frequencyConfig: String = "{}", val measurementType: String = "BOOLEAN", val targetValue: Double? = null, val unitLabel: String? = null)
data class Habit(val id: String, val name: String, val description: String = "", val iconKey: String = "repeat", val lifecycleState: String = "ACTIVE", val streakEligible: Boolean = true, val startDate: String, val endDate: String? = null, val currentVersionId: String, val createdAt: Long = D.now(), val updatedAt: Long = D.now(), val recordState: String = "ACTIVE", val archivedAt: Long? = null, val trashedAt: Long? = null, val version: HabitVersion? = null)
data class HabitOccurrence(val id: String, val habitId: String, val versionId: String, val scheduledDate: String, val slot: Int = 0, val outcome: String, val valueTotal: Double? = null, val unitLabel: String? = null, val completedAt: Long? = null, val origin: String = "APP", val isBackfilled: Boolean = false, val createdAt: Long = D.now(), val updatedAt: Long = D.now())
data class HabitIncrement(val id: String, val occurrenceId: String, val value: Double, val recordedAt: Long = D.now(), val voidedAt: Long? = null)

data class RoutineStep(val id: String, val routineId: String, val title: String, val sortOrder: Int = 0, val linkedRecordType: String? = null, val linkedRecordId: String? = null, val alsoRecordHabit: Boolean = false)
data class Routine(val id: String, val name: String, val description: String = "", val estimatedMinutes: Int? = null, val lifecycleState: String = "ACTIVE", val streakEligible: Boolean = true, val createdAt: Long = D.now(), val updatedAt: Long = D.now(), val recordState: String = "ACTIVE", val archivedAt: Long? = null, val trashedAt: Long? = null, val steps: List<RoutineStep> = emptyList())
data class RoutineSession(val id: String, val routineId: String, val scheduledDate: String, val state: String = "NOT_STARTED", val startedAt: Long? = null, val endedAt: Long? = null, val currentStepId: String? = null, val pausedTotalMs: Long = 0, val runningSinceElapsedMs: Long? = null, val createdAt: Long = D.now(), val updatedAt: Long = D.now(), val steps: List<RoutineSessionStep> = emptyList())
data class RoutineSessionStep(val id: String, val sessionId: String, val routineStepId: String, val state: String = "PENDING", val completedAt: Long? = null)

data class Milestone(val id: String, val goalId: String, val title: String, val targetValue: Double? = null, val dueDate: String? = null, val completedAt: Long? = null, val sortOrder: Int = 0)
data class Goal(val id: String, val title: String, val description: String = "", val category: String = "", val lifecycleState: String = "DRAFT", val progressType: String = "CHECKLIST", val targetValue: Double? = null, val currentValue: Double? = null, val unitLabel: String? = null, val startDate: String? = null, val targetDate: String? = null, val achievedAt: Long? = null, val createdAt: Long = D.now(), val updatedAt: Long = D.now(), val recordState: String = "ACTIVE", val archivedAt: Long? = null, val trashedAt: Long? = null, val milestones: List<Milestone> = emptyList(), val recurringTarget: RecurringTarget? = null)

data class PrayerRecord(val id: String, val prayerDay: String, val prayerType: String, val timezoneId: String, val snapshotId: String? = null, val status: String, val naReason: String? = null, val actualTimeUtc: Long? = null, val actualLocalTime: String? = null, val actualTimeTimezoneId: String? = null, val isManualException: Boolean = false, val overrideReason: String? = null, val notes: String = "", val qasr: Boolean = false, val combinationType: String? = null, val createdAt: Long = D.now(), val updatedAt: Long = D.now())
data class QadaRecord(val id: String, val originalId: String, val madeUpAt: Long, val localDate: String, val timezoneId: String, val actualTimeUtc: Long? = null, val note: String = "", val removedAt: Long? = null)
data class PrayerHistory(val id: String, val prayerRecordId: String?, val prayerDay: String, val prayerType: String, val changeType: String, val beforeJson: String?, val afterJson: String?, val changedAt: Long, val changedVia: String = "APP")
data class LocationProfile(val id: String, val name: String, val source: String = "CITY_DB", val latitude: Double, val longitude: Double, val elevationM: Double? = null, val timezoneId: String, val isActive: Boolean, val recordState: String = "ACTIVE")
data class PrayerConfig(val methodId: String = "MWL", val asrFactor: Int = 1, val highLatRule: String = "MIDDLE_OF_THE_NIGHT", val ishaEndRule: String = "FAJR", val fajrOffset: Int = 0, val sunriseOffset: Int = 0, val dhuhrOffset: Int = 0, val asrOffset: Int = 0, val maghribOffset: Int = 0, val ishaOffset: Int = 0, val hijriOffset: Int = 0, val streakRule: String = "ON_TIME_OR_LATE", val preciseAlerts: Boolean = true)
data class NotificationConfig(val prayerType: String, val atTime: Boolean = true, val preEnabled: Boolean = true, val preMinutes: Int = 15, val postEnabled: Boolean = false, val postMinutes: Int = 30, val countdown: Boolean = false)
data class SunnahType(val id: String, val systemKey: String?, val name: String, val category: String = "SUNNAH", val anchor: String = "AFTER_ISHA", val rakahTarget: Int = 2, val enabled: Boolean = true, val countsTowardStreak: Boolean = true, val isSystem: Boolean = false, val sortOrder: Int = 0, val notes: String = "", val recordState: String = "ACTIVE")
data class VoluntaryRecord(val id: String, val typeId: String, val prayerDay: String, val timezoneId: String, val sequence: Int = 0, val state: String, val rakahs: Int? = null, val performedAt: Long? = null, val note: String = "", val createdAt: Long = D.now(), val updatedAt: Long = D.now())
data class JumuahRecord(val id: String, val prayerDay: String, val timezoneId: String, val performedAt: Long? = null, val note: String = "", val linkedDhuhrId: String? = null)

data class ActivityEvent(val id: String, val eventType: String, val sourceType: String, val sourceId: String, val occurredAt: Long, val localDate: String, val timezoneId: String, val rolloverMinutes: Int, val origin: String = "APP", val originId: String? = null, val idempotencyKey: String, val previousJson: String? = null, val newJson: String? = null, val reversedByEventId: String? = null)
data class Achievement(val key: String, val name: String, val description: String, val iconKey: String, val sortOrder: Int, val unlockedAt: Long? = null)
data class Review(val id: String, val periodType: String, val periodStart: String, val periodEnd: String, val metricsJson: String = "{}", val reflectionJson: String = "{}", val status: String = "DRAFT", val createdAt: Long = D.now(), val updatedAt: Long = D.now())
data class RecordLink(val id: String, val sourceType: String, val sourceId: String, val targetType: String, val targetId: String, val linkType: String = "RELATED_TO", val note: String = "", val createdAt: Long = D.now())
data class NotificationEvent(val id: String, val channelId: String, val eventType: String, val titlePrivate: String, val bodyPrivate: String, val titleGeneric: String, val bodyGeneric: String, val createdAt: Long, val readAt: Long? = null, val actionTaken: String? = null, val sourceType: String? = null, val sourceId: String? = null)
data class TrashItem(val id: String, val recordType: String, val recordId: String, val title: String, val trashedAt: Long, val purgeAt: Long)

/** Structured search hit. */
data class SearchHit(val type: String, val id: String, val title: String, val snippet: String, val date: String?, val isPrivate: Boolean = false)
