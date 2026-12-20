package com.adnan.akos.core

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.adnan.akos.MainActivity
import com.adnan.akos.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class ScheduledAlert(
    val id: String, val fireAt: Long, val channelId: String, val title: String, val body: String,
    val genericTitle: String = "Raad reminder", val genericBody: String = "Open Raad to view this reminder.",
    val route: String = "home", val groupKey: String = "akos", val privacyMode: Boolean = false,
    val sourceType: String? = null, val sourceId: String? = null, val actionableTaskId: String? = null,
    val exact: Boolean = false, val time: Long = D.now(),
) {
    fun json(): JSONObject = JSONObject().apply {
        put("id", id); put("fireAt", fireAt); put("channelId", channelId); put("title", title); put("body", body)
        put("genericTitle", genericTitle); put("genericBody", genericBody); put("route", route); put("groupKey", groupKey)
        put("privacyMode", privacyMode); put("sourceType", sourceType); put("sourceId", sourceId)
        put("actionableTaskId", actionableTaskId); put("exact", exact); put("time", time)
    }
    companion object {
        private fun JSONObject.optId(key: String): String? = optString(key).takeIf { it.isNotEmpty() && it != "null" }
        fun from(o: JSONObject) = ScheduledAlert(o.optString("id"), o.optLong("fireAt"), o.optString("channelId"), o.optString("title"), o.optString("body"), o.optString("genericTitle", "Raad reminder"), o.optString("genericBody", "Open Raad to view this reminder."), o.optString("route", "home"), o.optString("groupKey", "akos"), o.optBoolean("privacyMode", false), o.optId("sourceType"), o.optId("sourceId"), o.optId("actionableTaskId"), o.optBoolean("exact", false), o.optLong("time", D.now()))
    }
}

data class CountdownEntry(val at: Long, val name: String, val label: String, val privacy: Boolean) {
    fun json(): JSONObject = JSONObject().put("at", at).put("name", name).put("label", label).put("privacy", privacy)
    companion object { fun from(o: JSONObject) = CountdownEntry(o.optLong("at"), o.optString("name"), o.optString("label"), o.optBoolean("privacy", false)) }
}

object NotificationHelper {
    const val CATCHUP_NOTIFICATION_ID = 0x414b02
    const val COUNTDOWN_NOTIFICATION_ID = 0x414b01
    val CHANNELS = listOf(
        "prayer_reminders" to "Prayer reminders", "prayer_countdown" to "Prayer countdown", "task_reminders" to "Task reminders",
        "habit_reminders" to "Habit reminders", "routine_reminders" to "Routine reminders", "journal_reminders" to "Journal reminders",
        "review_reminders" to "Review reminders", "achievements" to "Achievements", "general_updates" to "General updates",
        "backup_reminders" to "Backup reminders", "diagnostics" to "Diagnostics"
    )
    fun dp(ctx: Context): Context = if (Build.VERSION.SDK_INT >= 24) ctx.createDeviceProtectedStorageContext() else ctx
    private fun cacheFile(ctx: Context): File = File(dp(ctx).noBackupFilesDir, "schedule_cache.json")
    private fun pendingFile(ctx: Context): File = File(dp(ctx).noBackupFilesDir, "notif_pending.json")
    private fun actionFile(ctx: Context): File = File(dp(ctx).noBackupFilesDir, "pending_actions.json")
    private fun snoozeFile(ctx: Context): File = File(dp(ctx).noBackupFilesDir, "snooze_alerts.json")
    private fun countdownFile(ctx: Context): File = File(dp(ctx).noBackupFilesDir, "prayer_countdown.json")
    private fun flags(ctx: Context) = dp(ctx).getSharedPreferences("akos_flags", Context.MODE_PRIVATE)
    fun setCatchUpSummary(ctx: Context, enabled: Boolean) { try { flags(ctx).edit().putBoolean("catchUpSummary", enabled).apply() } catch (_: Exception) {} }
    fun catchUpSummaryEnabled(ctx: Context): Boolean = try { flags(ctx).getBoolean("catchUpSummary", true) } catch (_: Exception) { true }
    fun saveCountdown(ctx: Context, entries: List<CountdownEntry>) {
        val arr = JSONArray(); entries.forEach { arr.put(it.json()) }
        try { countdownFile(ctx).writeText(arr.toString()) } catch (_: Exception) {}
    }
    fun loadCountdown(ctx: Context): List<CountdownEntry> = try {
        val f = countdownFile(ctx); if (!f.exists()) emptyList() else { val a = JSONArray(f.readText()); (0 until a.length()).map { CountdownEntry.from(a.getJSONObject(it)) } }
    } catch (_: Exception) { emptyList() }

    /** Posts or cancels the silent ongoing countdown to the next prayer using the cached timetable. Never opens the database. */
    fun refreshPrayerCountdown(ctx: Context) {
        createChannels(ctx)
        val nm = NotificationManagerCompat.from(ctx)
        val now = D.now()
        val next = loadCountdown(ctx).filter { it.at > now }.minByOrNull { it.at }
        if (next == null) { try { nm.cancel(COUNTDOWN_NOTIFICATION_ID) } catch (_: Exception) {}; return }
        val open = Intent(ctx, MainActivity::class.java).apply {
            action = "com.adnan.akos.OPEN_ROUTE"; putExtra("route", "spiritual")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(ctx, COUNTDOWN_NOTIFICATION_ID, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = if (next.privacy) "Prayer countdown" else "Next prayer: ${next.name}"
        val body = if (next.privacy) "Open Raad to view prayer times." else "${next.label} · counts down to ${next.name}"
        val builder = NotificationCompat.Builder(ctx, "prayer_countdown")
            .setSmallIcon(R.drawable.ic_stat_akos)
            .setContentTitle(title).setContentText(body)
            .setWhen(next.at).setUsesChronometer(true).setChronometerCountDown(true)
            .setOngoing(true).setAutoCancel(false).setOnlyAlertOnce(true).setSilent(true)
            .setContentIntent(pi).setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        try { nm.notify(COUNTDOWN_NOTIFICATION_ID, builder.build()) } catch (_: SecurityException) {} catch (_: Exception) {}
    }

    /**
     * Catch-up after device-off: removes reminders that expired while the device was off from the cache and,
     * if the user allows catch-up summaries, posts ONE grouped notification instead of a burst of stale alerts.
     * Expired reminders are silently discarded when the setting is off. A summary row is also queued for the
     * in-app Notification Centre.
     */
    fun runCatchUp(ctx: Context) {
        createChannels(ctx)
        val now = D.now(); val grace = 5_000L
        val alerts = loadAlerts(ctx)
        val expired = alerts.filter { it.fireAt <= now - grace }
        if (expired.isNotEmpty()) saveAlerts(ctx, alerts.filter { it.fireAt > now - grace })
        val snoozes = loadSnoozes(ctx)
        val expiredSnoozes = snoozes.filter { it.fireAt <= now - grace }
        if (expiredSnoozes.isNotEmpty()) saveSnoozes(ctx, snoozes.filter { it.fireAt > now - grace })
        val all = (expired + expiredSnoozes).distinctBy { it.id }
        if (all.isEmpty()) return
        if (!catchUpSummaryEnabled(ctx)) return
        val count = all.size
        val anyPrivacy = all.any { it.privacyMode }
        val titles = all.sortedBy { it.fireAt }.map { it.title }.filter { it.isNotBlank() }
        val title = if (anyPrivacy) "Raad reminders" else "Reminders while Raad was off"
        val summary = if (anyPrivacy) "$count ${if (count == 1) "reminder was" else "reminders were"} due while your device was off. Open Raad to view them."
        else "$count ${if (count == 1) "reminder was" else "reminders were"} due while your device was off: " + titles.take(4).joinToString(", ") + (if (titles.size > 4) " and ${titles.size - 4} more." else ".")
        val genericTitle = "Raad reminders"; val genericBody = "Open Raad to view reminders from while your device was off."
        val open = Intent(ctx, MainActivity::class.java).apply {
            action = "com.adnan.akos.OPEN_ROUTE"; putExtra("route", "home")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(ctx, CATCHUP_NOTIFICATION_ID, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val big = if (anyPrivacy) summary else all.sortedBy { it.fireAt }.take(8).joinToString("\n") { a -> "- ${a.title}: ${a.body}" } + (if (count > 8) "\n+ ${count - 8} more" else "")
        val builder = NotificationCompat.Builder(ctx, "general_updates")
            .setSmallIcon(R.drawable.ic_stat_akos)
            .setContentTitle(title).setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setAutoCancel(true).setContentIntent(pi).setOnlyAlertOnce(true).setSilent(true)
            .setGroup("akos_catchup").setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(ctx, "general_updates").setSmallIcon(R.drawable.ic_stat_akos).setContentTitle(genericTitle).setContentText(genericBody).build())
        try { NotificationManagerCompat.from(ctx).notify(CATCHUP_NOTIFICATION_ID, builder.build()); android.util.Log.i("AKOS", "Catch-up summary posted") } catch (e: SecurityException) { android.util.Log.w("AKOS", "Catch-up notification not permitted", e) } catch (e: Exception) { android.util.Log.w("AKOS", "Catch-up notification failed", e) }
        appendPendingNotification(ctx, ScheduledAlert("catchup:${now}", now, "general_updates", if (anyPrivacy) genericTitle else title, summary, genericTitle = genericTitle, genericBody = genericBody, route = "home", groupKey = "catchup", privacyMode = false, sourceType = "CATCHUP"))
    }

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        fun make(id: String, name: String, importance: Int, sound: Boolean, vibrate: Boolean, silent: Boolean = false) {
            if (nm.getNotificationChannel(id) != null) return
            val ch = NotificationChannel(id, name, importance)
            if (silent || !sound) { ch.setSound(null, null); ch.enableVibration(vibrate) }
            else { ch.setSound(defaultSound, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()); ch.enableVibration(vibrate); if (vibrate) ch.vibrationPattern = longArrayOf(0, 180, 100, 180) }
            if (id == "prayer_countdown") ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
        make("prayer_reminders", "Prayer reminders", NotificationManager.IMPORTANCE_HIGH, true, true)
        make("prayer_countdown", "Prayer countdown", NotificationManager.IMPORTANCE_LOW, false, false, silent = true)
        make("task_reminders", "Task reminders", NotificationManager.IMPORTANCE_DEFAULT, true, false)
        make("habit_reminders", "Habit reminders", NotificationManager.IMPORTANCE_DEFAULT, false, false, silent = true)
        make("routine_reminders", "Routine reminders", NotificationManager.IMPORTANCE_DEFAULT, false, false, silent = true)
        make("journal_reminders", "Journal reminders", NotificationManager.IMPORTANCE_DEFAULT, false, false, silent = true)
        make("review_reminders", "Review reminders", NotificationManager.IMPORTANCE_LOW, false, false, silent = true)
        make("achievements", "Achievements", NotificationManager.IMPORTANCE_LOW, false, false, silent = true)
        make("general_updates", "General updates", NotificationManager.IMPORTANCE_LOW, false, false, silent = true)
        make("backup_reminders", "Backup reminders", NotificationManager.IMPORTANCE_LOW, false, false, silent = true)
        make("diagnostics", "Diagnostics", NotificationManager.IMPORTANCE_LOW, false, false, silent = true)
    }

    fun saveAlerts(ctx: Context, alerts: List<ScheduledAlert>) {
        val arr = JSONArray(); alerts.forEach { arr.put(it.json()) }
        try { cacheFile(ctx).writeText(arr.toString()) } catch (_: Exception) {}
    }
    fun loadAlerts(ctx: Context): List<ScheduledAlert> = try {
        val f = cacheFile(ctx); if (!f.exists()) emptyList() else { val a = JSONArray(f.readText()); (0 until a.length()).map { ScheduledAlert.from(a.getJSONObject(it)) } }
    } catch (_: Exception) { emptyList() }
    fun removeAlert(ctx: Context, id: String) { saveAlerts(ctx, loadAlerts(ctx).filter { it.id != id }) }
    fun appendPendingNotification(ctx: Context, a: ScheduledAlert) {
        try { val f = pendingFile(ctx); val arr = if (f.exists()) JSONArray(f.readText()) else JSONArray(); arr.put(a.json().put("deliveredAt", D.now())); f.writeText(arr.toString()) } catch (_: Exception) {}
    }
    fun drainPendingNotifications(ctx: Context): List<ScheduledAlert> = try {
        val f = pendingFile(ctx); if (!f.exists()) emptyList() else { val arr = JSONArray(f.readText()); f.delete(); (0 until arr.length()).map { ScheduledAlert.from(arr.getJSONObject(it)) } }
    } catch (_: Exception) { emptyList() }
    fun appendPendingAction(ctx: Context, action: String, id: String) {
        try { val f = actionFile(ctx); val arr = if (f.exists()) JSONArray(f.readText()) else JSONArray(); arr.put(JSONObject().put("action", action).put("id", id)); f.writeText(arr.toString()) } catch (_: Exception) {}
    }
    fun drainPendingActions(ctx: Context): List<Pair<String, String>> = try {
        val f = actionFile(ctx); if (!f.exists()) emptyList() else { val arr = JSONArray(f.readText()); f.delete(); (0 until arr.length()).map { arr.getJSONObject(it).getString("action") to arr.getJSONObject(it).getString("id") } }
    } catch (_: Exception) { emptyList() }

    /** Active snoozed instances live in their own device-protected file so a schedule rebuild never drops them. */
    fun loadSnoozes(ctx: Context): List<ScheduledAlert> = try {
        val f = snoozeFile(ctx); if (!f.exists()) emptyList() else { val a = JSONArray(f.readText()); (0 until a.length()).map { ScheduledAlert.from(a.getJSONObject(it)) } }
    } catch (_: Exception) { emptyList() }
    fun saveSnoozes(ctx: Context, alerts: List<ScheduledAlert>) {
        val arr = JSONArray(); alerts.forEach { arr.put(it.json()) }
        try { snoozeFile(ctx).writeText(arr.toString()) } catch (_: Exception) {}
    }
    fun removeSnooze(ctx: Context, id: String) { saveSnoozes(ctx, loadSnoozes(ctx).filter { it.id != id }) }

    /** Schedules a fresh alert instance at now + minutes (1..1440) without changing the source record or its due date. */
    fun snoozeAlert(ctx: Context, a: ScheduledAlert, minutes: Int): Long {
        val mins = minutes.coerceIn(1, 1440)
        val now = D.now()
        val fireAt = now + mins * 60_000L
        val snoozed = a.copy(id = "snooze:${a.id}:$fireAt", fireAt = fireAt, time = now)
        saveSnoozes(ctx, (loadSnoozes(ctx).filter { it.fireAt > now } + snoozed).distinctBy { it.id })
        val alerts = (loadAlerts(ctx).filter { it.fireAt > now - 5_000 } + snoozed).distinctBy { it.id }.sortedBy { it.fireAt }
        saveAlerts(ctx, alerts)
        try { NotificationScheduler(ctx.applicationContext).rearm(ctx.applicationContext) } catch (_: Exception) {}
        return fireAt
    }

    fun postNotification(ctx: Context, a: ScheduledAlert) {
        createChannels(ctx)
        val nm = NotificationManagerCompat.from(ctx)
        val open = Intent(ctx, MainActivity::class.java).apply {
            action = "com.adnan.akos.OPEN_ROUTE"
            putExtra("route", a.route)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(ctx, a.id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val generic = JSONObject().put("t", a.genericTitle).put("b", a.genericBody)
        val builder = NotificationCompat.Builder(ctx, a.channelId)
            .setSmallIcon(R.drawable.ic_stat_akos)
            .setContentTitle(if (a.privacyMode) a.genericTitle else a.title)
            .setContentText(if (a.privacyMode) a.genericBody else a.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(if (a.privacyMode) a.genericBody else a.body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setGroup(a.groupKey)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(ctx, a.channelId).setSmallIcon(R.drawable.ic_stat_akos).setContentTitle(a.genericTitle).setContentText(a.genericBody).build())
            .setCategory(if (a.channelId == "prayer_reminders") NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_STATUS)
        if (a.actionableTaskId != null) {
            val act = Intent(ctx, ActionReceiver::class.java).apply { action = "com.adnan.akos.MARK_TASK_COMPLETE"; putExtra("taskId", a.actionableTaskId); putExtra("notificationId", a.id.hashCode()) }
            val api = PendingIntent.getBroadcast(ctx, a.id.hashCode() + 7, act, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            builder.addAction(R.drawable.ic_lucide_circle_check, "Mark complete", api)
        }
        if (a.channelId != "prayer_countdown") {
            val sn = Intent(ctx, ActionReceiver::class.java).apply { action = "com.adnan.akos.SNOOZE_ALERT"; putExtra("alertJson", a.json().toString()); putExtra("minutes", 10); putExtra("notificationId", a.id.hashCode()) }
            val spi = PendingIntent.getBroadcast(ctx, a.id.hashCode() + 13, sn, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            builder.addAction(R.drawable.ic_lucide_alarm_clock_plus, "Snooze 10 min", spi)
        }
        try { nm.notify(a.id.hashCode(), builder.build()) } catch (_: SecurityException) { /* POST_NOTIFICATIONS not granted */ } catch (_: Exception) {}
    }
}

private data class RawTaskReminder(val rid: String, val tid: String, val rtype: String, val ldt: String?, val offs: Int)

class NotificationScheduler(private val ctx: Context) {
    private val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canExact(): Boolean = if (Build.VERSION.SDK_INT >= 31) am.canScheduleExactAlarms() else true

    private fun pendingIntent(a: ScheduledAlert): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).apply { action = "com.adnan.akos.FIRE_ALERT"; putExtra("alertId", a.id) }
        return PendingIntent.getBroadcast(ctx, a.id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun cancelAll(ctx: Context = this.ctx) {
        NotificationHelper.loadAlerts(ctx).forEach { a -> try { am.cancel(pendingIntent(a)) } catch (_: Exception) {} }
    }

    fun rearm(ctx: Context = this.ctx) {
        val alerts = NotificationHelper.loadAlerts(ctx).filter { it.fireAt > D.now() - 5_000 }.sortedBy { it.fireAt }.take(128)
        alerts.forEach { a ->
            try {
                val pi = pendingIntent(a)
                val exact = a.exact && canExact()
                when {
                    exact -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.fireAt, pi)
                    else -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.fireAt, pi)
                }
            } catch (_: SecurityException) {
                try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.fireAt, pendingIntent(a)) } catch (_: Exception) {}
            } catch (_: Exception) {}
        }
    }

    /** Rebuilds the 30-day schedule cache from the database and re-arms OS alarms. */
    fun rebuild(repo: Repository) {
        runCatching {
            val s = repo.loadSettings(); val now = D.now(); val zone = ZoneId.systemDefault(); val today = LocalDate.now(zone)
            NotificationHelper.setCatchUpSummary(ctx, s.catchUpSummary)
            val alerts = ArrayList<ScheduledAlert>()
            fun quietSuppressed(fireAt: Long, isPrayer: Boolean): Boolean {
                if (!s.quietHoursEnabled) return false
                if (isPrayer && s.prayerAlertsInQuietHours) return false
                val t = java.time.Instant.ofEpochMilli(fireAt).atZone(zone).toLocalTime(); val a = LocalTime.parse(s.quietHoursStart.take(5)); val b = LocalTime.parse(s.quietHoursEnd.take(5))
                return if (a <= b) !t.isBefore(a) && t.isBefore(b) else !t.isBefore(a) || t.isBefore(b)
            }
            val channelCache = HashMap<String, Boolean>()
            fun channelEnabled(id: String): Boolean = channelCache.getOrPut(id) { repo.notificationChannelEnabled(id) }
            fun add(a: ScheduledAlert) {
                if (!channelEnabled(a.channelId)) return
                if (a.fireAt in (now + 1000)..(now + 30L * 86_400_000L) && !quietSuppressed(a.fireAt, a.channelId == "prayer_reminders")) alerts.add(a)
            }
            // Prayer alerts and ongoing countdown entries share one calculation per day.
            val profile = repo.activeLocation(); val cfg = repo.prayerConfig(); val configs = repo.prayerConfigs().filter { it.atTime || it.preEnabled || it.postEnabled || it.countdown }
            val countdownAllowed = channelEnabled("prayer_countdown")
            val countdownEntries = ArrayList<CountdownEntry>()
            if (profile != null && configs.isNotEmpty()) {
                for (dayOffset in 0..8) {
                    val date = today.plusDays(dayOffset.toLong())
                    val t = repo.prayerEngine.calculate(date, profile, cfg)
                    configs.forEach { c ->
                        val base = t.times[c.prayerType] ?: return@forEach; val name = AdhanPrayerEngine.label(c.prayerType)
                        if (c.countdown && countdownAllowed) countdownEntries.add(CountdownEntry(base, name, D.fmtTime(base, s.use24h), s.notificationPrivacy))
                        if (c.preEnabled) add(ScheduledAlert("prayer:${date}:${c.prayerType}:pre", base - c.preMinutes * 60_000L, "prayer_reminders", "$name in ${c.preMinutes} minutes", "Your $name prayer window opens at ${D.fmtTime(base, s.use24h)}. Open Raad to view today's prayers.", route = "spiritual", groupKey = "prayer_${date}_${c.prayerType}", privacyMode = s.notificationPrivacy, sourceType = "PRAYER", sourceId = "${date}:${c.prayerType}", exact = true))
                        if (c.atTime) add(ScheduledAlert("prayer:${date}:${c.prayerType}:at", base, "prayer_reminders", "$name time", "It is time for $name (${D.fmtTime(base, s.use24h)}). Tap to open Raad. Recording a prayer is always your choice.", route = "spiritual", groupKey = "prayer_${date}_${c.prayerType}", privacyMode = s.notificationPrivacy, sourceType = "PRAYER", sourceId = "${date}:${c.prayerType}", exact = true))
                        if (c.postEnabled) add(ScheduledAlert("prayer:${date}:${c.prayerType}:post", base + c.postMinutes * 60_000L, "prayer_reminders", "Did you pray $name?", "If you have prayed, you can record it in Raad. Nothing is recorded automatically.", route = "spiritual", groupKey = "prayer_${date}_${c.prayerType}_post", privacyMode = s.notificationPrivacy, sourceType = "PRAYER", sourceId = "${date}:${c.prayerType}", exact = true))
                    }
                }
            }
            // Task reminders
            repo.allTasksRaw().filter { it.reminderAtUtc != null && it.reminderAtUtc > now && it.status in setOf("INBOX", "TODO", "IN_PROGRESS") }.forEach { t ->
                add(ScheduledAlert("task:${t.id}:${t.reminderAtUtc}", t.reminderAtUtc!!, "task_reminders", "Task reminder", t.title, route = "tasks/detail/${t.id}", groupKey = "tasks_${D.dateOf(t.reminderAtUtc!!)}", privacyMode = s.notificationPrivacy, sourceType = "TASK", sourceId = t.id, actionableTaskId = if (s.actionableTaskNotifications) t.id else null, exact = s.preciseTaskReminders))
            }
            // Task reminders from the generic reminders table: fixed date-times and offsets relative to the due date-time.
            repo.db.query("SELECT r.id AS rid, r.owner_id AS tid, r.reminder_type AS rtype, r.local_datetime AS ldt, r.offset_seconds AS offs FROM reminders r JOIN tasks t ON t.id = r.owner_id WHERE r.owner_type = 'TASK' AND r.reminder_type IN ('FIXED_DATETIME','RELATIVE_OFFSET') AND r.is_enabled = 1") { c ->
                RawTaskReminder(c.str("rid"), c.str("tid"), c.str("rtype"), c.strN("ldt"), c.intg("offs"))
            }.forEach { rr ->
                val task = repo.getTask(rr.tid) ?: return@forEach
                if (task.status !in setOf("INBOX", "TODO", "IN_PROGRESS")) return@forEach
                val fire: Long? = if (rr.rtype == "RELATIVE_OFFSET") taskDueAt(task.dueDate, task.dueTime)?.let { it + rr.offs * 1000L } else try { rr.ldt?.let { LocalDateTime.parse(it).atZone(zone).toInstant().toEpochMilli() } } catch (_: Exception) { null }
                if (fire == null) return@forEach
                add(ScheduledAlert("taskrem:${rr.rid}:${rr.rtype}:$fire", fire, "task_reminders", "Task reminder", task.title, route = "tasks/detail/${task.id}", groupKey = "tasks_${D.dateOf(fire, zone)}", privacyMode = s.notificationPrivacy, sourceType = "TASK", sourceId = task.id, actionableTaskId = if (s.actionableTaskNotifications) task.id else null, exact = s.preciseTaskReminders))
            }
            // Simple repeating reminders: habits, routines, journal, reviews
            repo.db.query("SELECT * FROM reminders WHERE is_enabled = 1") { Triple(it.str("owner_type"), it.strN("owner_id"), it.strN("local_time")) }.forEach { (ownerType, ownerId, time) ->
                if (time.isNullOrBlank()) return@forEach
                val lt = try { LocalTime.parse(time.take(5)) } catch (_: Exception) { return@forEach }
                val title: String; val body: String; val route: String; val channel: String; val srcType: String?
                when (ownerType) {
                    "HABIT" -> { val h = ownerId?.let { repo.getHabit(it) } ?: return@forEach; if (h.lifecycleState != "ACTIVE") return@forEach; title = "Habit reminder"; body = h.name; route = "tasks/habit/$ownerId"; channel = "habit_reminders"; srcType = "HABIT" }
                    "ROUTINE" -> { val r = ownerId?.let { repo.getRoutine(it) } ?: return@forEach; if (r.lifecycleState != "ACTIVE") return@forEach; title = "Routine reminder"; body = r.name; route = "tasks/routine/$ownerId"; channel = "routine_reminders"; srcType = "ROUTINE" }
                    "JOURNAL_DAILY" -> { title = "A few minutes for your journal"; body = "Write one honest sentence about today."; route = "journal/edit?type=daily"; channel = "journal_reminders"; srcType = "JOURNAL" }
                    else -> return@forEach
                }
                for (i in 0..8) {
                    val date = today.plusDays(i.toLong()); val fire = date.atTime(lt).atZone(zone).toInstant().toEpochMilli()
                    if (ownerType == "JOURNAL_DAILY" && (repo.db.scalarLong("SELECT (SELECT COUNT(*) FROM journal_entries WHERE local_date = ?) + (SELECT COUNT(*) FROM fragments WHERE local_date = ?)", date.toString(), date.toString()) ?: 0) > 0) continue
                    if (ownerType == "HABIT" && ownerId != null) { val h = repo.getHabit(ownerId) ?: continue; if (!repo.expectedOn(h, date.toString()) || repo.habitSatisfiedOn(h, date.toString())) continue; if (repo.occurrenceFor(ownerId, date.toString())?.outcome == "SKIPPED") continue }
                    if (ownerType == "ROUTINE" && ownerId != null && repo.routineCompletedOn(ownerId, date.toString())) continue
                    add(ScheduledAlert("reminder:$ownerType:${ownerId ?: "all"}:$date", fire, channel, title, body, route = route, groupKey = channel, privacyMode = s.notificationPrivacy, sourceType = srcType, sourceId = ownerId))
                }
            }
            // Backup reminder
            if (s.backupReminderDays > 0 && s.lastBackupAt > 0) {
                val due = s.lastBackupAt + s.backupReminderDays * 86_400_000L
                if (due > now && due <= now + 30L * 86_400_000L) add(ScheduledAlert("backup:${D.dateOf(due)}", due, "backup_reminders", "Time to back up Raad", "Create and verify an encrypted .akos backup.", route = "settings/backup", groupKey = "backup", privacyMode = s.notificationPrivacy, sourceType = "BACKUP"))
            }
            // Weekly review reminder
            if (s.weeklyReviewReminder) {
                val targetDay = try { java.time.DayOfWeek.valueOf(s.weeklyReviewDay) } catch (_: Exception) { java.time.DayOfWeek.FRIDAY }
                var d = today; while (d.dayOfWeek != targetDay) d = d.plusDays(1)
                val fire = d.atTime(17, 0).atZone(zone).toInstant().toEpochMilli()
                add(ScheduledAlert("review:weekly:$d", fire, "review_reminders", "Weekly review", "A quiet moment to look back on the week. Nothing is generated for you.", route = "progress/review?type=WEEK", groupKey = "review", privacyMode = s.notificationPrivacy, sourceType = "REVIEW"))
            }
            // Ongoing prayer countdown: upcoming boundaries were collected above with the prayer alerts.
            // Cache them for the silent chronometer notification and add one refresh marker per boundary.
            val futureCountdown = countdownEntries.filter { it.at > now }.sortedBy { it.at }
            NotificationHelper.saveCountdown(ctx, futureCountdown)
            futureCountdown.forEach { e ->
                if (e.at in (now + 500)..(now + 30L * 86_400_000L)) alerts.add(ScheduledAlert("prayer_countdown:${e.at}:${e.name}", e.at, "prayer_countdown", "Prayer countdown", e.name, route = "spiritual", groupKey = "prayer_countdown", privacyMode = s.notificationPrivacy, sourceType = "PRAYER"))
            }
            // Re-attach active snoozed instances stored outside the database, so rebuilds (app open, unlock,
            // data changes) never drop a snooze. Expired snoozes are pruned here.
            val activeSnoozes = NotificationHelper.loadSnoozes(ctx).filter { it.fireAt > now && channelEnabled(it.channelId) && !quietSuppressed(it.fireAt, it.channelId == "prayer_reminders") }
            NotificationHelper.saveSnoozes(ctx, activeSnoozes)
            activeSnoozes.forEach { sn -> if (alerts.none { it.id == sn.id }) alerts.add(sn) }
            // Persist 30-day cache, then re-arm nearest OS alarms.
            cancelAll()
            NotificationHelper.saveAlerts(ctx, alerts.sortedBy { it.fireAt })
            rearm()
            try { NotificationHelper.refreshPrayerCountdown(ctx) } catch (_: Exception) {}
            logScheduleState(repo, alerts.size)
        }.onFailure { repo.logDiagnostic("SCHEDULE_FAIL", "notifications", (it.javaClass.simpleName + ": " + (it.message ?: "")).take(200)) }
    }
    private fun logScheduleState(repo: Repository, count: Int) { repo.logDiagnostic("SCHEDULE_REBUILT", "notifications", "Scheduled cache rebuilt with $count alerts") }
}

/** Persists a simple daily local-time reminder for an owner. Pass null time to disable. */
fun Repository.setSimpleReminder(ownerType: String, ownerId: String?, localTime: String?, ownerChannel: String) {
    db.delete("reminders", "owner_type = ? AND COALESCE(owner_id, '') = ? AND reminder_type = 'REPEAT_DAILY'", ownerType, ownerId ?: "")
    if (localTime == null) return
    val now = D.now()
    db.insert("reminders", mapOf("id" to D.uuid(), "owner_type" to ownerType, "owner_id" to ownerId, "reminder_type" to "REPEAT_DAILY", "offset_seconds" to null, "local_datetime" to null, "local_time" to localTime.take(5), "repeat_config_json" to "{}", "timezone_id" to ZoneId.systemDefault().id, "is_enabled" to 1, "default_snooze_minutes" to 10, "created_at_utc" to now, "updated_at_utc" to now))
}

/** A task reminder: either a fixed local date-time or an offset relative to the task's due date-time. */
data class TaskReminder(val id: String, val fireAt: Long, val kind: String = "FIXED", val offsetSeconds: Int = 0)

/** Resolves the local due instant of a task. Date-only tasks resolve to 09:00 local time. */
fun taskDueAt(dueDate: String?, dueTime: String?): Long? {
    if (dueDate.isNullOrBlank()) return null
    return try {
        val d = LocalDate.parse(dueDate)
        val t = if (!dueTime.isNullOrBlank()) LocalTime.parse(dueTime.take(5)) else LocalTime.of(9, 0)
        d.atTime(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    } catch (_: Exception) { null }
}

/** Fire instant for display and validation; relative reminders follow the task due date-time. */
fun TaskReminder.resolveFireAt(dueAt: Long?): Long? = if (kind == "OFFSET") dueAt?.let { it + offsetSeconds * 1000L } else fireAt

fun reminderOffsetLabel(offsetSeconds: Int): String {
    val before = -offsetSeconds
    if (before <= 0) return "At due time"
    return when {
        before % 86_400 == 0 -> "${before / 86_400} ${if (before / 86_400 == 1) "day" else "days"} before due"
        before % 3600 == 0 -> "${before / 3600} ${if (before / 3600 == 1) "hour" else "hours"} before due"
        else -> "${before / 60} min before due"
    }
}

/** Task reminders stored in the generic reminders table: fixed date-times (up to 5 per task) and due-date offsets. */
fun Repository.taskReminders(taskId: String): List<TaskReminder> = db.query("SELECT id, reminder_type, local_datetime, offset_seconds FROM reminders WHERE owner_type = 'TASK' AND owner_id = ? AND reminder_type IN ('FIXED_DATETIME','RELATIVE_OFFSET') AND is_enabled = 1 ORDER BY created_at_utc", taskId) { c ->
    val type = c.str("reminder_type")
    if (type == "RELATIVE_OFFSET") TaskReminder(c.str("id"), 0L, "OFFSET", c.intg("offset_seconds"))
    else {
        val fire = try { LocalDateTime.parse(c.str("local_datetime")).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() } catch (_: Exception) { 0L }
        TaskReminder(c.str("id"), fire)
    }
}

/** Inserts one RELATIVE_OFFSET reminder row for a task (used when a recurring series creates its next occurrence). */
fun Repository.addOffsetTaskReminderRow(taskId: String, offsetSeconds: Int) {
    val now = D.now()
    db.insert("reminders", mapOf("id" to D.uuid(), "owner_type" to "TASK", "owner_id" to taskId, "reminder_type" to "RELATIVE_OFFSET", "offset_seconds" to offsetSeconds, "local_datetime" to null, "local_time" to null, "repeat_config_json" to "{}", "timezone_id" to ZoneId.systemDefault().id, "is_enabled" to 1, "default_snooze_minutes" to 10, "created_at_utc" to now, "updated_at_utc" to now))
}

fun Repository.replaceTaskReminders(taskId: String, items: List<TaskReminder>): Boolean {
    if (items.size > 5) return false
    val now = D.now()
    db.transaction {
        db.delete("reminders", "owner_type = 'TASK' AND owner_id = ? AND reminder_type IN ('FIXED_DATETIME','RELATIVE_OFFSET')", taskId)
        items.forEach { rem ->
            if (rem.kind == "OFFSET") {
                db.insert("reminders", mapOf("id" to D.uuid(), "owner_type" to "TASK", "owner_id" to taskId, "reminder_type" to "RELATIVE_OFFSET", "offset_seconds" to rem.offsetSeconds, "local_datetime" to null, "local_time" to null, "repeat_config_json" to "{}", "timezone_id" to ZoneId.systemDefault().id, "is_enabled" to 1, "default_snooze_minutes" to 10, "created_at_utc" to now, "updated_at_utc" to now))
            } else if (rem.fireAt > 0) {
                val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(rem.fireAt), ZoneId.systemDefault()).withSecond(0).withNano(0)
                db.insert("reminders", mapOf("id" to D.uuid(), "owner_type" to "TASK", "owner_id" to taskId, "reminder_type" to "FIXED_DATETIME", "offset_seconds" to null, "local_datetime" to ldt.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")), "local_time" to null, "repeat_config_json" to "{}", "timezone_id" to ZoneId.systemDefault().id, "is_enabled" to 1, "default_snooze_minutes" to 10, "created_at_utc" to now, "updated_at_utc" to now))
            }
        }
    }
    return true
}

fun Repository.simpleReminder(ownerType: String, ownerId: String?): String? = db.scalarString("SELECT local_time FROM reminders WHERE owner_type = ? AND COALESCE(owner_id, '') = ? AND reminder_type = 'REPEAT_DAILY' AND is_enabled = 1 LIMIT 1", ownerType, ownerId ?: "")
fun Repository.notificationChannelEnabled(channelId: String): Boolean = (db.scalarLong("SELECT is_enabled FROM notification_preferences WHERE channel_id = ?", channelId) ?: 1L) != 0L
fun Repository.setNotificationChannelEnabled(channelId: String, enabled: Boolean) {
    val exists = db.scalarLong("SELECT COUNT(*) FROM notification_preferences WHERE channel_id = ?", channelId) ?: 0
    if (exists == 0L) db.insert("notification_preferences", mapOf("id" to D.uuid(), "channel_id" to channelId, "is_enabled" to if (enabled) 1 else 0, "updated_at_utc" to D.now()))
    else db.update("notification_preferences", "channel_id = ?", arrayOf(channelId), mapOf("is_enabled" to if (enabled) 1 else 0, "updated_at_utc" to D.now()))
}

/** Rebuilds a snoozable alert from a delivered NotificationEvent (used by the in-app Notification Centre). */
fun notificationEventAlert(e: NotificationEvent, privacyMode: Boolean): ScheduledAlert {
    val route = when (e.sourceType) {
        "TASK" -> "tasks/detail/${e.sourceId ?: ""}"
        "HABIT" -> "tasks/habit/${e.sourceId ?: ""}"
        "ROUTINE" -> "tasks/routine/${e.sourceId ?: ""}"
        "JOURNAL" -> "journal/edit?type=type_daily"
        "PRAYER" -> "spiritual"
        "REVIEW" -> "progress/review?type=WEEK"
        "BACKUP" -> "settings/backup"
        else -> "home"
    }
    return ScheduledAlert("event:${e.id}", D.now(), e.channelId, e.titlePrivate, e.bodyPrivate, e.titleGeneric, e.bodyGeneric, route = route, groupKey = e.channelId, privacyMode = privacyMode, sourceType = e.sourceType, sourceId = e.sourceId)
}

/** Fires a cached alert. Never opens the database; builds from cache and appends to the in-app Notification Centre queue. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra("alertId") ?: return
        if (id.startsWith("prayer_countdown:")) {
            NotificationHelper.removeAlert(ctx, id)
            NotificationHelper.refreshPrayerCountdown(ctx)
            try { NotificationScheduler(ctx.applicationContext).rearm(ctx.applicationContext) } catch (_: Exception) {}
            return
        }
        val alert = NotificationHelper.loadAlerts(ctx).firstOrNull { it.id == id } ?: return
        NotificationHelper.postNotification(ctx, alert)
        NotificationHelper.appendPendingNotification(ctx, alert)
        NotificationHelper.removeAlert(ctx, id)
        if (id.startsWith("snooze:")) NotificationHelper.removeSnooze(ctx, id)
        try { NotificationScheduler(ctx.applicationContext).rearm(ctx.applicationContext) } catch (_: Exception) {}
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = ctx.applicationContext
        if (action in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) {
            try { NotificationHelper.runCatchUp(app) } catch (_: Exception) {}
        }
        if (action in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")) {
            try { NotificationScheduler(app).rearm(app) } catch (_: Exception) {}
            try { NotificationHelper.refreshPrayerCountdown(app) } catch (_: Exception) {}
        }
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == "com.adnan.akos.SNOOZE_ALERT") {
            val raw = intent.getStringExtra("alertJson") ?: return
            val mins = intent.getIntExtra("minutes", 10)
            val nid = intent.getIntExtra("notificationId", 0)
            val orig = try { ScheduledAlert.from(JSONObject(raw)) } catch (_: Exception) { return }
            try { NotificationHelper.snoozeAlert(ctx.applicationContext, orig, mins) } catch (_: Exception) {}
            try { NotificationManagerCompat.from(ctx).cancel(nid) } catch (_: Exception) {}
        } else if (intent.action == "com.adnan.akos.MARK_TASK_COMPLETE") {
            val id = intent.getStringExtra("taskId") ?: return
            NotificationHelper.appendPendingAction(ctx, "COMPLETE_TASK", id)
            val nid = intent.getIntExtra("notificationId", 0)
            try { NotificationManagerCompat.from(ctx).cancel(nid) } catch (_: Exception) {}
            NotificationHelper.appendPendingNotification(ctx, ScheduledAlert("action:$id:${D.now()}", D.now(), "task_reminders", "Task marked complete", "Open Raad to undo this completion within 10 seconds.", genericTitle = "Task updated", genericBody = "Open Raad to view this change.", route = "tasks", sourceType = "TASK", sourceId = id))
        }
    }
}
