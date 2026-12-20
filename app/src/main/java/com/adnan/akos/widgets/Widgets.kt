package com.adnan.akos
import com.adnan.akos.core.*

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import com.adnan.akos.core.AdhanPrayerEngine
import com.adnan.akos.core.D
import com.adnan.akos.core.Repository
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Writes an aggregate, privacy-limited widget snapshot. Widgets never open the database. */
object WidgetUpdater {
    private const val FILE = "widget_snapshot.json"
    fun snapshotFile(ctx: Context) = File(ctx.filesDir, FILE)

    fun updateAll(ctx: Context, repo: Repository) {
        try {
            val s = repo.loadSettings(); val today = D.today(s.rolloverMinutes)
            val tasks = repo.allTasksRaw()
            val completedToday = tasks.count { it.status == "COMPLETED" && it.completedAt != null && D.dateOf(it.completedAt) == today }
            val openDue = tasks.count { it.status in setOf("TODO", "IN_PROGRESS") && it.dueDate == today }
            val profile = repo.activeLocation(); val cfg = repo.prayerConfig()
            val recs = repo.prayerRecords(today, today).entries.filter { it.key.first == today }.associate { it.key.second to it.value }
            val applicable = AdhanPrayerEngine.PRAYERS.count { recs[it]?.status !in setOf("EXCUSED", "NOT_APPLICABLE") }
            val performed = AdhanPrayerEngine.PRAYERS.count { recs[it]?.status in setOf("ON_TIME", "LATE") }
            val habits = repo.allHabitsRaw().filter { it.lifecycleState == "ACTIVE" && repo.expectedOn(it, today) }
            val habitsDone = habits.count { repo.habitSatisfiedOn(it, today) }
            val next = try { profile?.let { repo.prayerService.nextPrayer(it, cfg) } } catch (_: Exception) { null }
            val lockEnabled = s.appLockEnabled
            val hide = s.widgetPrivacy == "never" || (s.widgetPrivacy == "hide_when_locked" && lockEnabled)
            val prayerHideAll = s.widgetPrivacy == "never"
            val statuses = AdhanPrayerEngine.PRAYERS.joinToString("  ") { p -> AdhanPrayerEngine.label(p).take(3) + " " + when (recs[p]?.status) { "ON_TIME" -> "✓"; "LATE" -> "◷"; "MISSED" -> "✕"; "EXCUSED" -> "◇"; "NOT_APPLICABLE" -> "–"; else -> "○" } }
            val snap = JSONObject().apply {
                put("date", D.fmtLong(LocalDate.now())); put("lockEnabled", lockEnabled); put("hideDetails", hide); put("prayerHideAll", prayerHideAll)
                put("overview", "$completedToday of ${completedToday + openDue} tasks\n$performed of $applicable prayers\n$habitsDone of ${habits.size} habits")
                put("lockedText", if (s.widgetPrivacy == "never") "Raad" else "Raad · Locked")
                put("nextName", next?.second?.let { AdhanPrayerEngine.label(it) } ?: "—"); put("nextTime", next?.let { D.fmtTime(it.third, s.use24h) } ?: "")
                put("nextCountdown", next?.let { val rem = (it.third - System.currentTimeMillis()).coerceAtLeast(0); val h = rem / 3_600_000; val m = (rem % 3_600_000) / 60_000; "in ${if (h > 0) "${h}h " else ""}${m}m" } ?: "")
                put("statuses", statuses); put("updatedAt", D.now()); put("themeDark", false)
            }
            snapshotFile(ctx).writeText(snap.toString())
            listOf(OverviewWidgetProvider::class.java, PrayerWidgetProvider::class.java, QuickCaptureWidgetProvider::class.java).forEach { cls ->
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
                if (ids.isNotEmpty()) {
                    val intent = Intent(ctx, cls).apply { action = AppWidgetManager.ACTION_APPWIDGET_UPDATE; putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids) }
                    ctx.sendBroadcast(intent)
                }
            }
        } catch (_: Exception) {}
    }
    fun readSnapshot(ctx: Context): JSONObject? = try { val f = snapshotFile(ctx); if (f.exists()) JSONObject(f.readText()) else null } catch (_: Exception) { null }
    fun openApp(ctx: Context, route: String, requestCode: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply { action = "com.adnan.akos.OPEN_ROUTE"; putExtra("route", route); flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        return PendingIntent.getActivity(ctx, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class OverviewWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snap = WidgetUpdater.readSnapshot(context)
        appWidgetIds.forEach { id ->
            val v = RemoteViews(context.packageName, R.layout.widget_overview)
            if (snap == null) { v.setTextViewText(R.id.tv_date, "Raad"); v.setTextViewText(R.id.tv_overview, "Open Raad to prepare your overview."); v.setViewVisibility(R.id.tv_lock, android.view.View.GONE) }
            else {
                v.setTextViewText(R.id.tv_date, snap.optString("date"))
                if (snap.optBoolean("hideDetails")) { v.setTextViewText(R.id.tv_overview, ""); v.setTextViewText(R.id.tv_lock, snap.optString("lockedText")); v.setViewVisibility(R.id.tv_lock, android.view.View.VISIBLE) }
                else { v.setTextViewText(R.id.tv_overview, snap.optString("overview")); v.setViewVisibility(R.id.tv_lock, android.view.View.GONE) }
            }
            v.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.openApp(context, "home", 1001))
            appWidgetManager.updateAppWidget(id, v)
        }
    }
}

class PrayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snap = WidgetUpdater.readSnapshot(context)
        appWidgetIds.forEach { id ->
            val v = RemoteViews(context.packageName, R.layout.widget_prayer)
            if (snap == null) { v.setTextViewText(R.id.tv_next_name, "Raad"); v.setTextViewText(R.id.tv_next_time, ""); v.setTextViewText(R.id.tv_next_count, "Open Raad to calculate prayer times."); v.setTextViewText(R.id.tv_prayers, ""); v.setViewVisibility(R.id.tv_prayers, android.view.View.GONE) }
            else if (snap.optBoolean("prayerHideAll")) { v.setTextViewText(R.id.tv_next_name, "Raad"); v.setTextViewText(R.id.tv_next_time, ""); v.setTextViewText(R.id.tv_next_count, "Details hidden by widget privacy setting."); v.setTextViewText(R.id.tv_prayers, ""); v.setViewVisibility(R.id.tv_prayers, android.view.View.GONE) }
            else {
                v.setTextViewText(R.id.tv_next_name, "Next · " + snap.optString("nextName")); v.setTextViewText(R.id.tv_next_time, snap.optString("nextTime")); v.setTextViewText(R.id.tv_next_count, snap.optString("nextCountdown"))
                if (snap.optBoolean("hideDetails")) { v.setViewVisibility(R.id.tv_prayers, android.view.View.GONE) } else { v.setTextViewText(R.id.tv_prayers, snap.optString("statuses")); v.setViewVisibility(R.id.tv_prayers, android.view.View.VISIBLE) }
            }
            v.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.openApp(context, "spiritual", 1002))
            appWidgetManager.updateAppWidget(id, v)
        }
    }
}

class QuickCaptureWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            val v = RemoteViews(context.packageName, R.layout.widget_quick)
            v.setOnClickPendingIntent(R.id.btn_fragment, WidgetUpdater.openApp(context, "journal/fragment", 1003))
            v.setOnClickPendingIntent(R.id.btn_journal, WidgetUpdater.openApp(context, "journal/edit?type=type_daily", 1004))
            appWidgetManager.updateAppWidget(id, v)
        }
    }
}

/** Quick Settings tile "Capture": tap opens fragment capture through the lock gate; long-press opens Raad. */
class CaptureTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply { label = "Capture"; state = Tile.STATE_INACTIVE; subtitle = "Raad fragment"; updateTile() }
    }
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(WidgetUpdater.openApp(this, "journal/fragment", 1005))
        } else {
            val intent = Intent(this, MainActivity::class.java).apply { action = "com.adnan.akos.OPEN_ROUTE"; putExtra("route", "journal/fragment"); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            @Suppress("DEPRECATION") startActivityAndCollapse(intent)
        }
    }
}
