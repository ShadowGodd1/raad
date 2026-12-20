@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adnan.akos.core.AdhanPrayerEngine
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.City
import com.adnan.akos.core.Content
import com.adnan.akos.core.D
import com.adnan.akos.core.Hijri
import com.adnan.akos.core.LocationProfile
import com.adnan.akos.core.NotificationConfig
import com.adnan.akos.core.PrayerConfig
import com.adnan.akos.core.PrayerDayTimes
import com.adnan.akos.core.PrayerRecord
import com.adnan.akos.core.Repository
import com.adnan.akos.core.SunnahType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val statusChoices = listOf("ON_TIME" to "On time", "LATE" to "Late", "MISSED" to "Missed", "EXCUSED" to "Excused", "NOT_APPLICABLE" to "Not applicable")

@Composable
fun SpiritualScreen(vm: AppViewModel, onNavigate: (String) -> Unit, onCreate: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState()
    val s by vm.settings.collectAsState()
    val repo = vm.repo
    val profile = remember(version) { repo.activeLocation() }
    val config = remember(version) { repo.prayerConfig() }
    val zone = remember(profile) { profile?.let { runCatching { ZoneId.of(it.timezoneId) }.getOrNull() } ?: ZoneId.systemDefault() }
    val day = remember(profile, version) { LocalDate.now(zone).toString() }
    val times = remember(version, profile, config, day) { try { profile?.let { repo.prayerService.forDate(LocalDate.parse(day), it, config) } } catch (_: Exception) { null } }
    val records = remember(version, day) { repo.prayerRecords(day, day).entries.filter { it.key.first == day }.associate { it.key.second to it.value } }
    val next = remember(version, profile, config) { try { profile?.let { repo.prayerService.nextPrayer(it, config) } } catch (_: Exception) { null } }
    val current = remember(version, profile, config) { try { profile?.let { repo.prayerService.currentPeriod(it, config) } } catch (_: Exception) { null } }
    val sunnahTypes = remember(version) { repo.sunnahTypes().filter { it.enabled } }
    val voluntary = remember(version, day) { repo.voluntaryForDay(day) }
    val jumuah = remember(version, day) { repo.jumuahFor(day) }
    val streak = remember(version) { repo.prayerStreak() }
    val deviceZoneNow = ZoneId.systemDefault().id
    var selectedPrayer by remember { mutableStateOf<String?>(null) }
    var selectedSunnah by remember { mutableStateOf<SunnahType?>(null) }
    var undoMsg by remember { mutableStateOf<String?>(null) }; var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var clock by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(15_000); clock = System.currentTimeMillis() } }
    LaunchedEffect(undoMsg) { if (undoMsg != null) { delay(5000); undoMsg = null; undoAction = null } }

    AkScaffold("Spiritual", actions = {
        AkIconButton("calendar-days", "Prayer timetable", { onNavigate("spiritual/timetable") })
        AkIconButton("bar-chart-3", "Prayer history and statistics", { onNavigate("spiritual/history") })
        AkIconButton("settings", "Prayer settings", { onNavigate("spiritual/settings") })
        AkIconButton("plus", "Create new", onCreate, tint = c.accentGraphic)
    }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            if (undoMsg != null) { UndoBar(undoMsg, { undoAction?.invoke(); undoMsg = null; undoAction = null }); Spacer(Modifier.height(8.dp)) }
            if (profile == null || times == null) {
                EmptyState("map-pin", "Prayer times cannot be calculated", "Add an active location profile with valid coordinates and a time zone, then try again.", actionLabel = "Locations", onAction = { onNavigate("spiritual/locations") })
            } else {
                // Date + Hijri
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(D.fmtLong(LocalDate.parse(day)), style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText)
                        Spacer(Modifier.height(3.dp))
                        Text("Estimated Hijri date: ${Hijri.format(LocalDate.parse(day), config.hijriOffset)}", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                    }
                    Column(horizontalAlignment = Alignment.End) { Text(profile.name, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("${profile.timezoneId} · ${profile.latitude.toString().take(6)}, ${profile.longitude.toString().take(6)}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                }
                if (!profile.timezoneId.equals(deviceZoneNow, true)) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.warning.copy(alpha = 0.14f)).border(1.dp, c.warning.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AkIcon("triangle-alert", null, c.warning, 16.dp); Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) { Text("Location may be outdated", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text); Text("This device is in $deviceZoneNow, but ${profile.name} uses ${profile.timezoneId}. Prayer times still follow the saved profile.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                        Text("Fix", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onNavigate("spiritual/locations") }.padding(6.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Next prayer hero
                AkCard(containerColor = c.text, borderColor = c.text, contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Current period", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentOnInverse)
                            Spacer(Modifier.height(4.dp))
                            Text(current?.let { "${AdhanPrayerEngine.label(it.second)} until ${D.fmtTime(it.third.second, s.use24h)}" } ?: "—", style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFamily), color = c.bg)
                            Spacer(Modifier.height(10.dp))
                            if (next != null) {
                                Text("Next prayer", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentOnInverse)
                                Spacer(Modifier.height(4.dp))
                                val rem = (next.third - clock).coerceAtLeast(0); val h = rem / 3_600_000; val m = (rem % 3_600_000) / 60_000
                                Row(verticalAlignment = Alignment.Bottom) { Text(AdhanPrayerEngine.label(next.second), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 26.sp), color = c.bg); Spacer(Modifier.width(8.dp)); Text(D.fmtTime(next.third, s.use24h), style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.bg.copy(alpha = 0.78f), modifier = Modifier.padding(bottom = 3.dp)) }
                                Text("in ${if (h > 0) "${h}h " else ""}${m}m", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily), color = c.bg.copy(alpha = 0.78f))
                            }
                        }
                        Box(Modifier.size(64.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) { AkIcon(next?.second?.let { AdhanPrayerEngine.icon(it) } ?: "sunrise", null, c.onAccent, 30.dp) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (config.preciseAlerts && !vm.scheduler.canExact()) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.accentSoft).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AkIcon("triangle-alert", null, c.accentText, 16.dp); Spacer(Modifier.width(8.dp)); Text("Prayer alerts may arrive a few minutes late. Precise alarm access is not granted.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f)); Text("Fix", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText, modifier = Modifier.clickable { onNavigate("spiritual/settings") }.padding(6.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))

                // Obligatory prayers
                SectionTitle("Today's obligatory prayers", icon = "sunrise")
                Spacer(Modifier.height(4.dp))
                Text("Tap a prayer to record your own decision. Unrecorded is not missed, and nothing is marked automatically.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(8.dp))
                AkCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    AdhanPrayerEngine.PRAYERS.forEachIndexed { idx, prayer ->
                        val rec = records[prayer]; val w = times.windows[prayer]!!
                        Row(Modifier.fillMaxWidth().clickable { selectedPrayer = prayer }.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(if (rec?.status in setOf("ON_TIME", "LATE")) c.success.copy(alpha = 0.16f) else c.surface2), contentAlignment = Alignment.Center) { AkIcon(AdhanPrayerEngine.icon(prayer), null, if (rec?.status in setOf("ON_TIME", "LATE")) c.success else c.text2, 19.dp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Text(AdhanPrayerEngine.label(prayer), style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.width(8.dp)); Text(D.fmtTime(w.first, s.use24h), style = androidx.compose.material3.MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                                Spacer(Modifier.height(2.dp))
                                val recForDay = rec
                                Text(if (recForDay == null) "Window ${D.fmtTime(w.first, s.use24h)} – ${D.fmtTime(w.second, s.use24h)}" else AdhanPrayerEngine.statusLabel(recForDay.status) + (if (recForDay.status == "MISSED" && repo.qadaFor(recForDay.id).isNotEmpty()) " · made up" else "") + " · ${D.fmtTime(w.first, s.use24h)}–${D.fmtTime(w.second, s.use24h)}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                            }
                            Box(Modifier.clip(RoundedCornerShape(50)).background(if (rec?.status == "ON_TIME") c.success.copy(alpha = 0.14f) else if (rec?.status == "MISSED") c.error.copy(alpha = 0.12f) else c.surface2).padding(horizontal = 9.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                                Row(verticalAlignment = Alignment.CenterVertically) { AkIcon(AdhanPrayerEngine.statusIcon(rec?.status), null, if (rec?.status == "ON_TIME") c.success else if (rec?.status == "MISSED") c.error else c.text2, 15.dp); Spacer(Modifier.width(5.dp)); Text(AdhanPrayerEngine.statusLabel(rec?.status), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text) }
                            }
                        }
                        if (idx < 4) AkDivider(Modifier.padding(horizontal = 14.dp))
                    }
                }
                Spacer(Modifier.height(18.dp))

                // Jumu'ah on Friday
                if (LocalDate.parse(day).dayOfWeek == DayOfWeek.FRIDAY) {
                    SectionTitle("Jumu'ah", icon = "moon")
                    Spacer(Modifier.height(8.dp))
                    AkCard { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(if (jumuah?.performedAt != null) "Jumu'ah recorded" else "Jumu'ah not recorded", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text("A separate optional Friday record. It is never assumed to replace Dhuhr.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; AkButton(if (jumuah?.performedAt != null) "Recorded" else "I attended", { val was = jumuah?.performedAt != null; repo.setJumuah(day, !was, jumuah?.note ?: ""); vm.refresh(); undoMsg = if (!was) "Jumu'ah recorded" else "Jumu'ah cleared"; undoAction = { repo.setJumuah(day, was, jumuah?.note ?: ""); vm.refresh() } }, variant = if (jumuah?.performedAt != null) "secondary" else "primary", icon = if (jumuah?.performedAt != null) "check" else "plus", small = true) } }
                    Spacer(Modifier.height(18.dp))
                }

                // Sunnah & voluntary
                SectionTitle("Sunnah, voluntary & special", icon = "sparkles", actionLabel = "Configure", onAction = { onNavigate("spiritual/settings?section=sunnah") })
                Spacer(Modifier.height(4.dp))
                Text("Configurable checklists, defaults are editable and are not religious rulings. Absence of a record means unrecorded.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(8.dp))
                AkCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    if (sunnahTypes.isEmpty()) Text("No Sunnah or voluntary types are enabled. Enable or add types in Prayer settings.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, modifier = Modifier.padding(14.dp))
                    sunnahTypes.forEachIndexed { idx, type ->
                        val rec = voluntary.firstOrNull { it.typeId == type.id }
                        val state = rec?.state
                        Row(Modifier.fillMaxWidth().clickable { selectedSunnah = type }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(30.dp).clip(CircleShape).background(if (state == "COMPLETED") c.success else c.surface2).border(1.5.dp, if (state == "COMPLETED") c.success else if (state == "NOT_PERFORMED") c.error else c.divider, CircleShape), contentAlignment = Alignment.Center) { if (state == "COMPLETED") AkIcon("check", null, if (p.isDark) Color(0xFF171716) else Color.White, 16.dp) else if (state == "NOT_PERFORMED") AkIcon("x", null, c.error, 15.dp) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) { Text(type.name, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text); Text("${type.rakahTarget} rak'ah" + (if (type.rakahTarget == 1) "" else "s") + " · ${type.category.lowercase().replaceFirstChar { it.uppercase() }}" + (if (type.countsTowardStreak) " · counts toward Sunnah streak" else ""), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                            Text(when (state) { "COMPLETED" -> "Done"; "NOT_PERFORMED" -> "Not performed"; else -> "Unrecorded" }, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2)
                        }
                        if (idx < sunnahTypes.lastIndex) AkDivider(Modifier.padding(horizontal = 14.dp))
                    }
                }
                Spacer(Modifier.height(18.dp))

                // Weekly consistency
                SectionTitle("Prayer consistency", icon = "trending-up", actionLabel = "History", onAction = { onNavigate("spiritual/history") })
                Spacer(Modifier.height(8.dp))
                AkCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("${streak.current} ${if (streak.current == 1) "day" else "days"} current", style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontFamily = LoraFamily), color = c.text); Text("Longest ${streak.longest} · ${streak.total} qualifying days", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2) }
                        Column(horizontalAlignment = Alignment.End) { Text("${streak.weekRate}%", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium), color = c.accentText); Text("last 7 days", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
                    }
                    Spacer(Modifier.height(8.dp)); AkDivider(); Spacer(Modifier.height(8.dp))
                    Text("Consecutive days with all applicable prayers recorded as performed (on time or late). Qada never retroactively completes a day. Metric rule: ${if (config.streakRule == "ON_TIME_ONLY") "on time only" else "on time or late"}.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val last7 = (6 downTo 0).map { LocalDate.parse(day).minusDays(it.toLong()).toString() }
                        val weekRecs = remember(version, day) { repo.prayerRecords(last7.first(), last7.last()) }
                        last7.forEach { d ->
                            val dayRecs = weekRecs.entries.filter { it.key.first == d }.associate { it.key.second to it.value }
                            val applicable = AdhanPrayerEngine.PRAYERS.filter { dayRecs[it]?.status !in setOf("EXCUSED", "NOT_APPLICABLE") }
                            val done = applicable.isNotEmpty() && applicable.all { dayRecs[it]?.status == "ON_TIME" || (config.streakRule == "ON_TIME_OR_LATE" && dayRecs[it]?.status == "LATE") }
                            val anyRecorded = dayRecs.isNotEmpty()
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(if (done) c.success else if (anyRecorded) c.surface2 else c.surface2.copy(alpha = 0.5f)).border(1.dp, if (done) c.success else c.divider, CircleShape), contentAlignment = Alignment.Center) { if (done) AkIcon("check", null, if (p.isDark) Color(0xFF171716) else Color.White, 15.dp) else if (anyRecorded) AkIcon("circle-dashed", null, c.text2, 14.dp) }
                                Spacer(Modifier.height(3.dp)); Text(D.weekdayShort(d).take(1), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AkButton("Timetable", { onNavigate("spiritual/timetable") }, variant = "secondary", icon = "calendar-days", modifier = Modifier.weight(1f), small = true)
                    AkButton("Locations", { onNavigate("spiritual/locations") }, variant = "secondary", icon = "map-pin", modifier = Modifier.weight(1f), small = true)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Prayer times are calculated estimates based on your selected method and location. Local mosque and authority timetables may differ; confirm locally. Raad records your declarations and does not issue religious rulings.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp))
        }
    }

    selectedPrayer?.let { prayer ->
        if (profile != null && times != null) {
            PrayerDetailSheet(vm, day, prayer, profile, config, times, records[prayer], onDismiss = { selectedPrayer = null }) { undoMsg = it.first; undoAction = it.second }
        }
    }
    selectedSunnah?.let { type ->
        var rakahs by remember(type.id) { mutableStateOf((repo.voluntaryFor(day, type.id)?.rakahs ?: type.rakahTarget).toString()) }
        var note by remember(type.id) { mutableStateOf(repo.voluntaryFor(day, type.id)?.note ?: "") }
        val rec = voluntary.firstOrNull { it.typeId == type.id }
        AkSheet(type.name, { selectedSunnah = null }) {
            Text("Recorded for prayer day $day. Absence of a record means unrecorded; 'Not performed' is an explicit declaration.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AkButton(if (rec?.state == "COMPLETED") "Completed ✓" else "Mark completed", { repo.setVoluntary(type.id, day, "COMPLETED", rakahs.toIntOrNull() ?: type.rakahTarget, note); selectedSunnah = null; vm.refreshAndSchedule() }, icon = "check")
                AkButton(if (rec?.state == "NOT_PERFORMED") "Not performed ✓" else "Not performed", { repo.setVoluntary(type.id, day, "NOT_PERFORMED", null, note); selectedSunnah = null; vm.refreshAndSchedule() }, variant = "secondary", icon = "x")
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Rak'ahs", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); StepButton("-") { rakahs = ((rakahs.toIntOrNull() ?: 1) - 1).coerceAtLeast(1).toString() }; Text(rakahs, style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text); StepButton("+") { rakahs = ((rakahs.toIntOrNull() ?: 0) + 1).coerceAtMost(100).toString() } }
            Spacer(Modifier.height(8.dp)); AkTextField(note, { note = it.take(2000) }, label = "Note (optional)", singleLine = false, maxLines = 3)
            if (type.notes.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(type.notes, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
            if (rec != null) { Spacer(Modifier.height(10.dp)); AkButton("Clear record (mark unrecorded)", { repo.clearVoluntary(day, type.id); selectedSunnah = null; vm.refreshAndSchedule() }, variant = "tertiary", icon = "rotate-ccw", small = true) }
        }
    }
}

@Composable private fun StepButton(label: String, onClick: () -> Unit) {
    val c = LocalAk.current.colors
    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.surface2).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = if (label == "+") "Increase" else "Decrease" }, contentAlignment = Alignment.Center) { Text(label, style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text) }
}

@Composable
private fun PrayerDetailSheet(vm: AppViewModel, day: String, prayer: String, profile: LocationProfile, config: PrayerConfig, times: PrayerDayTimes, existing: PrayerRecord?, onDismiss: () -> Unit, onUndoable: (Pair<String, () -> Unit>) -> Unit) {
    val p = LocalAk.current; val c = p.colors
    val repo = vm.repo
    val s by vm.settings.collectAsState()
    val zone = remember(profile) { runCatching { ZoneId.of(profile.timezoneId) }.getOrDefault(ZoneId.systemDefault()) }
    val window = times.windows[prayer]!!
    var status by remember(day, prayer, existing?.updatedAt) { mutableStateOf(existing?.status) }
    var actual by remember(day, prayer, existing?.updatedAt) { mutableStateOf(existing?.actualLocalTime ?: "") }
    var note by remember(day, prayer, existing?.updatedAt) { mutableStateOf(existing?.notes ?: "") }
    var overrideReason by remember(day, prayer, existing?.updatedAt) { mutableStateOf(existing?.overrideReason ?: "") }
    var manualException by remember(day, prayer, existing?.updatedAt) { mutableStateOf(existing?.isManualException ?: false) }
    var qasr by remember(day, prayer, existing?.updatedAt) { mutableStateOf(existing?.qasr ?: false) }
    var combination by remember(day, prayer, existing?.updatedAt) { mutableStateOf(existing?.combinationType) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmQada by remember { mutableStateOf(false) }
    var pendingStatus by remember { mutableStateOf<String?>(null) }
    var pendingQada by remember { mutableStateOf(false) }
    val history = remember(day, prayer, existing?.updatedAt, pendingStatus, pendingQada) { repo.prayerHistory(day, prayer) }
    val qadas = remember(day, prayer, existing?.updatedAt, pendingStatus, pendingQada) { existing?.let { repo.qadaFor(it.id) } ?: emptyList() }
    val parsedActual = if (actual.isBlank()) null else D.millisAt(day, actual, zone)
    val suggested = parsedActual?.let { if (it < window.first) null else if (it < window.second) "ON_TIME" else "LATE" }
    val friday = LocalDate.parse(day).dayOfWeek == DayOfWeek.FRIDAY
    val isFridayDhuhr = friday && prayer == "DHUHR"
    val isPastDay = day < D.dateOf(System.currentTimeMillis(), zone) || (day == D.dateOf(System.currentTimeMillis(), zone) && System.currentTimeMillis() >= window.second)

    fun doSave() {
        val st = status ?: return
        error = null
        if (note.length > 2000) { error = "Notes are limited to 2,000 characters."; return }
        if (overrideReason.length > 200) { error = "Override reason is limited to 200 characters."; return }
        if (st !in setOf("MISSED", "EXCUSED", "NOT_APPLICABLE")) {
            if (actual.isNotBlank() && parsedActual == null) { error = "Enter the actual time as HH:mm (24-hour), or leave it blank."; return }
            if (parsedActual != null && parsedActual < window.first && !manualException) { error = "This time is before the stored window opened (${D.fmtTime(window.first, s.use24h)}). Correct the time, or mark it as a manual exception so the record is visibly labelled."; return }
            if (parsedActual != null && suggested != null && st != suggested && overrideReason.isBlank()) { error = "The actual time suggests ${AdhanPrayerEngine.statusLabel(suggested)}, but you selected ${AdhanPrayerEngine.statusLabel(st)}. Add a short override reason or change the status. Raad never changes your status automatically."; return }
        }
        val rec = existing
        val snap = repo.snapshotPrayerDay(times, profile, config)
        val na = if (st == "NOT_APPLICABLE") "JUMUAH" else null
        // Keep the stored snapshot unchanged on edits.
        val saved = repo.setPrayerRecord(day, prayer, st, snapshotId = rec?.snapshotId ?: snap, actualTimeUtc = if (st in setOf("MISSED", "EXCUSED", "NOT_APPLICABLE")) null else parsedActual, actualLocalTime = if (st in setOf("MISSED", "EXCUSED", "NOT_APPLICABLE")) null else actual.takeIf { it.isNotBlank() }, note = note, overrideReason = overrideReason.ifBlank { null }, manualException = manualException, qasr = qasr, combinationType = combination, naReason = na)
        if (saved == null) { error = "The record could not be saved. Nothing was changed."; return }
        vm.refreshAndSchedule()
        onUndoable("Prayer ${AdhanPrayerEngine.label(prayer)} recorded as ${AdhanPrayerEngine.statusLabel(st)}" to {
            if (rec == null) repo.removePrayerRecord(saved.id) else repo.setPrayerRecord(day, prayer, rec.status, rec.snapshotId, rec.actualTimeUtc, rec.actualLocalTime, rec.notes, rec.overrideReason, rec.isManualException, rec.qasr, rec.combinationType, rec.naReason)
            vm.refreshAndSchedule()
        })
        pendingStatus = null
        onDismiss()
    }

    AkSheet("${AdhanPrayerEngine.label(prayer)} · ${D.fmt(day, "EEEE d MMMM")}", { pendingStatus = null; onDismiss() }) {
        // Window info
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2).padding(12.dp)) {
            Text("Stored window: ${D.fmtTime(window.first, s.use24h)} – ${D.fmtTime(window.second, s.use24h)} (${profile.timezoneId})", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily), color = c.text)
            Spacer(Modifier.height(4.dp)); Text(repo.snapshotInfo(existing?.snapshotId) ?: "${profile.name} · ${AdhanPrayerEngine.METHODS.firstOrNull { it.first == config.methodId }?.second ?: config.methodId}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(4.dp)); Text("The boundary instant belongs to the next window. Later settings changes never alter a stored snapshot.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        }
        Spacer(Modifier.height(12.dp))
        if (pendingStatus != null || (status != null && pendingStatus == null && false)) {
            ConfirmDialog("Change prayer status?", "${AdhanPrayerEngine.label(prayer)} was recorded as ${AdhanPrayerEngine.statusLabel(existing?.status)}. Change it to ${AdhanPrayerEngine.statusLabel(pendingStatus)}? The previous state is preserved in history. Dates before today require an explicit edit.", { status = pendingStatus; pendingStatus = null; doSave() }, { pendingStatus = null }, confirmLabel = "Change status")
        }
        // Status choices
        Text("Your decision", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            statusChoices.filter { it.first != "NOT_APPLICABLE" || isFridayDhuhr }.forEach { (k, label) ->
                AkChip(label, selected = status == k, onClick = {
                    error = null
                    if (existing != null && existing.status != k && day < D.dateOf(System.currentTimeMillis(), zone)) pendingStatus = k else status = k
                }, icon = AdhanPrayerEngine.statusIcon(if (k == "NOT_APPLICABLE") null else k))
            }
        }
        if (isFridayDhuhr) { Spacer(Modifier.height(4.dp)); Text("Friday Dhuhr can be recorded Not applicable with the reason “Jumu'ah recorded”. Jumu'ah itself is a separate record and is never assumed to replace Dhuhr.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
        Spacer(Modifier.height(12.dp))

        // Actual time + suggestion
        AkTextField(actual, { v -> actual = v.filter { it.isDigit() || it == ':' }.take(5); error = null }, label = "Actual time (optional, HH:mm)", placeholder = "e.g. 13:10", singleLine = true, keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, isError = actual.isNotBlank() && parsedActual == null, supportingText = when { actual.isBlank() -> "Leave blank to keep this as a self-report with no invented timestamp."; parsedActual == null -> "Use 24-hour HH:mm, for example 05:42."; parsedActual < window.first -> "Before the stored window opened."; else -> "Suggested status from stored window: ${AdhanPrayerEngine.statusLabel(suggested)}" })
        if (actual.isNotBlank() && parsedActual != null && parsedActual < window.first) AkSwitchRow("Manual exception", "Label this record as an exceptional manual entry because the time is before the stored window.", manualException) { manualException = it }
        if (parsedActual != null && suggested != null && status != null && status in setOf("ON_TIME", "LATE") && status != suggested) {
            Spacer(Modifier.height(4.dp)); AkTextField(overrideReason, { overrideReason = it.take(200) }, label = "Override reason (required)", placeholder = "Why does the chosen status differ from the time?", singleLine = false, maxLines = 3)
        }
        Spacer(Modifier.height(8.dp))
        AkTextField(note, { note = it.take(2001) }, label = "Note (optional)", singleLine = false, maxLines = 4, supportingText = "${note.length}/2000")
        Spacer(Modifier.height(6.dp))
        AkSwitchRow("Qasr (travel shortening)", "Optional annotation only; it does not change the five-prayer list or create extra completions.", qasr) { qasr = it }
        Spacer(Modifier.height(4.dp))
        Text("Jam' annotation", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = c.text)
        Spacer(Modifier.height(4.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("None", selected = combination == null, onClick = { combination = null }); AkChip("Combined (advanced)", selected = combination == "JAM_TAQDEEM", onClick = { combination = "JAM_TAQDEEM" }); AkChip("Combined (delayed)", selected = combination == "JAM_TAKHEER", onClick = { combination = "JAM_TAKHEER" }) }
        if (error != null) { Spacer(Modifier.height(8.dp)); Text(error!!, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.error) }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AkButton(if (existing == null) "Save record" else "Update record", { doSave() }, enabled = status != null, icon = "check")
            if (existing != null && existing.status != "MISSED" && isPastDay) AkButton("Record as Qada", { confirmQada = true }, variant = "secondary", icon = "rotate-ccw", small = true)
            if (existing != null) AkButton("Remove", { confirmRemove = true }, variant = "tertiary", small = true)
        }
        if (existing?.status == "MISSED" && existing != null) {
            Spacer(Modifier.height(8.dp))
            AkButton("Add Qada (made up)", { repo.addQada(existing.id, D.now(), ""); vm.refreshAndSchedule(); onUndoable("Qada recorded" to { repo.qadaFor(existing.id).lastOrNull()?.let { repo.removeQada(it.id) }; vm.refreshAndSchedule() }) }, variant = "secondary", icon = "rotate-ccw", small = true)
            Spacer(Modifier.height(4.dp)); Text("Qada is a separate linked record. The original stays Missed permanently and is never erased or retroactively changed.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        }
        if (qadas.isNotEmpty()) {
            Spacer(Modifier.height(8.dp)); qadas.forEach { q -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(c.success.copy(alpha = 0.12f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon("rotate-ccw", null, c.success, 16.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text("Missed · made up on ${D.fmt(q.localDate)}", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text); Text("Qada is not compared with the original window.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }; AkIconButton("x", "Remove Qada record", { repo.removeQada(q.id); vm.refreshAndSchedule() }, iconSize = 16.dp) } }
        }
        // History
        Spacer(Modifier.height(12.dp)); AkDivider(); Spacer(Modifier.height(8.dp)); Text("Change history", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
        if (history.isEmpty()) Text("No history yet. Every create, edit and removal writes an immutable history row.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.padding(top = 4.dp))
        history.take(8).forEach { h ->
            val after = h.afterJson?.let { runCatching { org.json.JSONObject(it).optString("status") }.getOrNull() }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(7.dp).clip(CircleShape).background(if (h.changeType == "REMOVE") c.error else c.accentGraphic)); Spacer(Modifier.width(8.dp)); Text("${h.changeType.lowercase().replaceFirstChar { it.uppercase() }}${if (after != null) " → ${AdhanPrayerEngine.statusLabel(after)}" else ""}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text, modifier = Modifier.weight(1f)); Text(D.fmtMillis(h.changedAt, "d MMM, HH:mm"), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
        }
        Spacer(Modifier.height(4.dp))
    }
    if (confirmRemove) ConfirmDialog("Remove this prayer record?", "The record is removed from the daily tracker, but an immutable history row preserves the audit trail. Records that still have a Qada cannot be removed until the Qada is removed. Prayer records never go to Trash.", { if (repo.removePrayerRecord(existing?.id ?: "")) { onUndoable("Prayer record removed" to { if (existing != null) repo.setPrayerRecord(day, prayer, existing.status, existing.snapshotId, existing.actualTimeUtc, existing.actualLocalTime, existing.notes, existing.overrideReason, existing.isManualException, existing.qasr, existing.combinationType, existing.naReason); vm.refreshAndSchedule() }) } else vm.postToast("Remove the linked Qada first."); confirmRemove = false; vm.refreshAndSchedule(); pendingStatus = null; confirmQada = false; onDismiss() }, { confirmRemove = false }, confirmLabel = "Remove record", destructive = true)
    if (confirmQada) ConfirmDialog("Record a Qada for this prayer?", "The prayer will first be recorded as Missed, then a linked Qada record dated today will be added. The original Missed record stays permanently. Both actions are written together.", {
        val r = existing ?: repo.setPrayerRecord(day, prayer, "MISSED", snapshotId = repo.snapshotPrayerDay(times, profile, config), changedVia = "APP")
        if (r != null) { repo.addQada(r.id, D.now(), ""); onUndoable("Recorded as Missed and Qada made up today" to { repo.qadaFor(r.id).lastOrNull()?.let { repo.removeQada(it.id) }; if (existing == null) repo.removePrayerRecord(r.id); vm.refreshAndSchedule() }); vm.refreshAndSchedule() }
        confirmQada = false; status = "MISSED"; pendingStatus = null
    }, { confirmQada = false }, confirmLabel = "Record Missed + Qada")
}

// ================= Timetable =================
@Composable
fun PrayerTimetableScreen(vm: AppViewModel, onBack: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    val profile = remember(version) { repo.activeLocation() }; val cfg = remember(version) { repo.prayerConfig() }
    val zone = remember(profile) { profile?.let { runCatching { ZoneId.of(it.timezoneId) }.getOrNull() } ?: ZoneId.systemDefault() }
    var weekView by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf(LocalDate.now(zone)) }
    val weekStart = remember(anchor, s.weekStart) { D.isoWeekStart(anchor, s.weekStart) }
    val days = if (weekView) (0..6).map { weekStart.plusDays(it.toLong()) } else listOf(anchor)
    AkScaffold("Prayer timetable", onBack, actions = { AkIconButton("settings", "Prayer settings", onOpenSettings) }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AkChip("Day", selected = !weekView, onClick = { weekView = false }); Spacer(Modifier.width(8.dp)); AkChip("Week", selected = weekView, onClick = { weekView = true; anchor = weekStart })
                Spacer(Modifier.weight(1f)); AkIconButton("chevron-left", "Previous ${if (weekView) "week" else "day"}", { anchor = if (weekView) anchor.minusWeeks(1) else anchor.minusDays(1) }, filled = true); Text(if (weekView) "${D.fmt(weekStart.toString(), "d MMM")} – ${D.fmt(weekStart.plusDays(6).toString(), "d MMM")}" else D.fmt(anchor.toString(), "EEE d MMM"), style = androidx.compose.material3.MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFamily), color = c.text); AkIconButton("chevron-right", "Next ${if (weekView) "week" else "day"}", { anchor = if (weekView) anchor.plusWeeks(1) else anchor.plusDays(1) }, filled = true)
            }
            Spacer(Modifier.height(10.dp))
            if (profile == null) { EmptyState("map-pin", "No active location", "Add a location profile to calculate prayer times.", actionLabel = "Prayer settings", onAction = onOpenSettings) }
            else {
                AkCard(containerColor = c.surface2, borderColor = c.surface2) {
                    Text(profile.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
                    Spacer(Modifier.height(3.dp)); Text("${AdhanPrayerEngine.METHODS.firstOrNull { it.first == cfg.methodId }?.second ?: cfg.methodId} · Asr ${if (cfg.asrFactor == 2) "Hanafi (2)" else "Standard (1)"} · ${AdhanPrayerEngine.HIGH_LAT.firstOrNull { it.first == cfg.highLatRule }?.second ?: cfg.highLatRule} · Isha ends at ${if (cfg.ishaEndRule == "ISLAMIC_MIDNIGHT") "Islamic midnight" else "Fajr of the next prayer day"}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(3.dp)); Text("${profile.timezoneId} · ${D.fmt(profile.latitude.toString(), "0.0000")}, ${D.fmt(profile.longitude.toString(), "0.0000")} · elevation ${profile.elevationM ?: 0.0} m", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                    Spacer(Modifier.height(6.dp)); AkButton("Change method or location", onOpenSettings, variant = "secondary", small = true, icon = "sliders-horizontal")
                }
                Spacer(Modifier.height(12.dp))
                if (!weekView) {
                    val date = anchor
                    val times = remember(version, date, profile, cfg) { runCatching { repo.prayerService.forDate(date, profile, cfg) }.getOrNull() }
                    if (times == null) AkCard { Text("Prayer times cannot be calculated with the current location settings.", color = c.error) }
                    else {
                        AkCard { AdhanPrayerEngine.ALL_TIMES.forEachIndexed { i, t -> Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(32.dp).clip(CircleShape).background(c.surface2), contentAlignment = Alignment.Center) { AkIcon(AdhanPrayerEngine.icon(t), null, c.text2, 16.dp) }; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(AdhanPrayerEngine.label(t), style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text); if (t != "SUNRISE") { val cn = AdhanPrayerEngine.PRAYERS.firstOrNull { AdhanPrayerEngine.label(it) == AdhanPrayerEngine.label(t) } ?: t; val w = times.windows[cn]; if (w != null) Text("Window closes ${D.fmtTime(w.second, s.use24h)}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) } }; Text(D.fmtTime(times.times[t] ?: 0, s.use24h), style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text) }; if (i < AdhanPrayerEngine.ALL_TIMES.lastIndex) AkDivider() } }
                        Spacer(Modifier.height(8.dp))
                        Text("Minute offsets: Fajr ${signed(cfg.fajrOffset)}, Sunrise ${signed(cfg.sunriseOffset)}, Dhuhr ${signed(cfg.dhuhrOffset)}, Asr ${signed(cfg.asrOffset)}, Maghrib ${signed(cfg.maghribOffset)}, Isha ${signed(cfg.ishaOffset)}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2)
                        Spacer(Modifier.height(4.dp)); Text("Engine: ${repo.prayerEngine.engineName} ${repo.prayerEngine.engineVersion} (MIT), calculated locally. Estimated Hijri date: ${Hijri.format(date, cfg.hijriOffset)}.", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2)
                    }
                } else {
                    val weekTimes = remember(version, weekStart, profile, cfg) { days.map { d -> d to runCatching { repo.prayerService.forDate(d, profile, cfg) }.getOrNull() } }
                    AkCard(contentPadding = PaddingValues(10.dp)) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.width(92.dp)) { Text("Date", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2); Spacer(Modifier.height(8.dp)); weekTimes.forEach { (d, _) -> Text(D.fmt(d.toString(), "EEE d MMM"), style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily, fontWeight = if (d == LocalDate.now(zone)) FontWeight.Bold else FontWeight.Normal), color = c.text, modifier = Modifier.padding(vertical = 9.dp)) } }
                            AdhanPrayerEngine.ALL_TIMES.forEach { t ->
                                Column(Modifier.width(66.dp), horizontalAlignment = Alignment.End) { Text(if (t == "SUNRISE") "Sunrise" else AdhanPrayerEngine.label(t), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2); Spacer(Modifier.height(8.dp)); weekTimes.forEach { (_, times) -> Text(times?.times?.get(t)?.let { D.fmtTime(it, s.use24h) } ?: "—", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text, modifier = Modifier.padding(vertical = 9.dp)) } }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                AkCard(containerColor = c.accentSoft, borderColor = c.accentSoft) { Text("Disclaimer", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); Text("Prayer times are calculated estimates based on your selected method and location. Local mosque and authority timetables may differ; confirm locally. Displayed windows are informational guidance, not rulings.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text) }
            }
        }
    }
}
private fun signed(n: Int): String = if (n > 0) "+$n" else "$n"

// ================= History & statistics =================
@Composable
fun PrayerHistoryScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val s by vm.settings.collectAsState(); val repo = vm.repo
    val zone = remember { runCatching { ZoneId.of(repo.activeLocation()?.timezoneId ?: ZoneId.systemDefault().id) }.getOrDefault(ZoneId.systemDefault()) }
    val today = LocalDate.now(zone)
    var range by remember { mutableStateOf("30") }
    var showTable by remember { mutableStateOf(false) }
    val (from, to) = remember(range, version) { when (range) { "7" -> today.minusDays(6).toString() to today.toString(); "month" -> today.withDayOfMonth(1).toString() to today.toString(); "year" -> today.withDayOfYear(1).toString() to today.toString(); else -> today.minusDays(29).toString() to today.toString() } }
    val stats = remember(version, range) { repo.prayerStats(from, to) }
    val recs = remember(version, range) { repo.prayerRecords(from, to) }
    val last7 = remember(version, today) { (6 downTo 0).map { d -> d to repo.prayerRecords(d.toString(), d.toString()).entries.filter { it.key.first == d.toString() }.associate { it.key.second to it.value } } }
    AkScaffold("Prayer history", onBack, subtitle = "${D.fmt(from)} – ${D.fmt(to)}") { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            ChipRow(listOf("7" to "7 days", "30" to "30 days", "month" to "This month", "year" to "This year"), range, { range = it })
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AkCard(Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) { Text("On time", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentText); Text("${stats.onTimePct}%", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium), color = c.text); Text(stats.onTimeSummary, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                AkCard(Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) { Text("Recorded", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentText); Text("${stats.recordedPct}%", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium), color = c.text); Text("${stats.recorded} of ${stats.applicable} applicable slots", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
            }
            Spacer(Modifier.height(10.dp))
            AkCard {
                Text("Counts shown separately", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
                listOf("On time" to stats.onTime, "Late" to stats.late, "Missed" to stats.missed, "Excused" to stats.excused, "Not applicable" to stats.notApplicable, "Unrecorded" to stats.unrecorded, "Qada made up" to stats.qada, "Sunnah / voluntary completed" to stats.sunnahCompleted, "Jumu'ah recorded" to stats.jumuahCount).forEach { (label, n) -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, modifier = Modifier.weight(1f)); Text(n.toString(), style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text) }; AkDivider() }
                Spacer(Modifier.height(6.dp)); Text("Unrecorded prayers are never treated as missed. Qada never changes the original on-time, late or missed counts. These statistics are records, not a spiritual score.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            }
            Spacer(Modifier.height(12.dp))
            SectionTitle("Last 7 days · prayers recorded as performed", icon = "bar-chart-3", actionLabel = if (showTable) "Chart" else "Table", onAction = { showTable = !showTable })
            Spacer(Modifier.height(6.dp))
            val sevenData = last7.map { (d, map) -> D.weekdayShort(d.toString()) to map.values.count { it.status in setOf("ON_TIME", "LATE") }.toFloat() }
            AkCard {
                val summary = last7.joinToString("; ") { (d, map) -> "${D.weekdayShort(d.toString())}: ${map.values.count { it.status in setOf("ON_TIME", "LATE") }} of 5 recorded as performed" }
                Text("Text summary: $summary.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Spacer(Modifier.height(8.dp))
                if (!showTable) AkBarChart(sevenData, color = c.success)
                else sevenData.forEach { (label, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Text(label, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.width(52.dp)); Text("${v.toInt()} of 5", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text) } }
            }
            Spacer(Modifier.height(12.dp))
            SectionTitle("History by day", icon = "history")
            Spacer(Modifier.height(6.dp))
            val daysList = (0..(if (range == "7") 6 else 29)).map { today.minusDays(it.toLong()).toString() }
            if (recs.isEmpty()) EmptyState("history", "No prayer records in this period", "Unrecorded prayers stay unknown and are never shown as missed. Record a prayer from the Spiritual tab to begin your history.")
            daysList.forEach { d ->
                val dayRecs = recs.entries.filter { it.key.first == d }.associate { it.key.second to it.value }
                if (dayRecs.isNotEmpty()) {
                    AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text(D.fmt(d, "EEE d MMM yyyy"), style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f)); val performed = dayRecs.values.count { it.status in setOf("ON_TIME", "LATE") }; Text("$performed performed", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AdhanPrayerEngine.PRAYERS.forEach { pr -> val r = dayRecs[pr]; if (r != null) Row(Modifier.clip(RoundedCornerShape(50)).background(c.surface2).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon(AdhanPrayerEngine.statusIcon(r.status), null, if (r.status == "ON_TIME") c.success else if (r.status == "MISSED") c.error else c.text2, 13.dp); Spacer(Modifier.width(4.dp)); Text("${AdhanPrayerEngine.label(pr)} ${AdhanPrayerEngine.statusLabel(r.status)}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text) } }
                        }
                    }
                }
            }
        }
    }
}

// ================= Locations =================
@Composable
fun LocationsScreen(vm: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val version by vm.version.collectAsState(); val repo = vm.repo
    val locations = remember(version) { repo.locations() }
    var editing by remember { mutableStateOf<LocationProfile?>(null) }
    var addOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    AkScaffold("Location profiles", onBack, actions = { AkIconButton("plus", "Add location profile", { addOpen = true }, tint = c.accentText) }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Text("Manual by default. No continuous or background location tracking, and coordinates are never uploaded. Up to 30 profiles; exactly one is active. Deleting or archiving a profile never removes timetable snapshots referenced by prayer records.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(10.dp))
            locations.forEach { loc ->
                AkCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), containerColor = if (loc.isActive) c.accentSoft else c.surface, borderColor = if (loc.isActive) c.accentGraphic else c.divider, onClick = { editing = loc }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(if (loc.isActive) c.accent else c.surface2), contentAlignment = Alignment.Center) { AkIcon("map-pin", null, if (loc.isActive) c.onAccent else c.text2, 18.dp) }
                        Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically) { Text(loc.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)); if (loc.isActive) { Spacer(Modifier.width(6.dp)); AkTag("Active") } }; Text("${loc.latitude}, ${loc.longitude} · ${loc.timezoneId}${loc.elevationM?.let { " · ${it} m" } ?: ""}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = c.text2); Text(loc.source.lowercase().replace('_', ' '), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
                        AkIcon("chevron-right", null, c.muted, 18.dp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp)); AkButton("Add location profile", { addOpen = true }, icon = "plus", modifier = Modifier.fillMaxWidth())
        }
    }
    if (addOpen) {
        var manual by remember { mutableStateOf(false) }
        var name by remember { mutableStateOf("") }; var lat by remember { mutableStateOf("") }; var lng by remember { mutableStateOf("") }; var tz by remember { mutableStateOf(java.time.ZoneId.systemDefault().id) }; var elev by remember { mutableStateOf("0") }
        var err by remember { mutableStateOf<String?>(null) }
        AkSheet("Add location profile", { addOpen = false }) {
            AkSwitchRow("Enter coordinates manually", "Or pick a bundled city from the offline list below.", manual) { manual = it }
            if (!manual) {
                AkTextField(query, { query = it }, placeholder = "Search cities offline", leadingIcon = "search", singleLine = true)
                Spacer(Modifier.height(6.dp))
                Content.CITIES.filter { query.isBlank() || it.name.contains(query.trim(), true) || it.country.contains(query.trim(), true) }.take(10).forEach { city ->
                    Row(Modifier.fillMaxWidth().clickable { val prof = repo.cityProfile(city).copy(isActive = locations.isEmpty()); val saved = repo.saveLocation(prof, true); if (saved != null) { addOpen = false; vm.refreshAndSchedule(); vm.postToast("${city.name} added as your active location.") } else vm.postToast("Limit of 30 active profiles reached.") }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { AkIcon("map-pin", null, c.accentText, 17.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text("${city.name}, ${city.country}", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text); Text("${city.tz} · ${city.lat}, ${city.lng} · elev ${city.elevation} m", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2) }; AkIcon("plus", null, c.accentText, 17.dp) }
                }
            } else {
                AkTextField(name, { name = it.take(80) }, label = "Profile name", placeholder = "e.g. Home, Nairobi", singleLine = true)
                Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(lat, { lat = it }, Modifier.weight(1f), label = "Latitude", placeholder = "-1.2864", keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal); AkTextField(lng, { lng = it }, Modifier.weight(1f), label = "Longitude", placeholder = "36.8172", keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal) }
                Spacer(Modifier.height(8.dp)); AkTextField(tz, { tz = it }, label = "IANA time zone", placeholder = "Africa/Nairobi", singleLine = true)
                Spacer(Modifier.height(8.dp)); AkTextField(elev, { elev = it }, label = "Elevation in metres (optional)", placeholder = "0", keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, supportingText = "Elevation is included when provided; otherwise 0 m is used.")
                if (err != null) { Spacer(Modifier.height(6.dp)); Text(err!!, color = c.error, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(10.dp)); AkButton("Save profile", { val la = lat.toDoubleOrNull(); val ln = lng.toDoubleOrNull(); if (name.isBlank()) err = "Enter a profile name (up to 80 characters)." else if (la == null || la !in -90.0..90.0) err = "Latitude must be a number between -90 and 90." else if (ln == null || ln !in -180.0..180.0) err = "Longitude must be a number between -180 and 180." else if (runCatching { ZoneId.of(tz.trim()) }.isFailure) err = "Enter a valid IANA time zone, for example Africa/Nairobi." else { val saved = repo.saveLocation(LocationProfile(D.uuid(), name.trim(), "MANUAL", la, ln, elev.toDoubleOrNull(), tz.trim(), locations.isEmpty()), true); if (saved == null) err = "This profile could not be saved. Check the limits and try again." else { addOpen = false; vm.refreshAndSchedule(); vm.postToast("Location profile saved.") } } }, icon = "check")
                Spacer(Modifier.height(6.dp)); Text("Time zone must be chosen manually here; no network or reverse geocoding is used. Coordinates are validated in the domain layer.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            }
        }
    }
    editing?.let { loc ->
        val isActive = loc.isActive; val activeCount = locations.size
        AkSheet(loc.name, { editing = null }) {
            LabelValue("Coordinates", "${loc.latitude}, ${loc.longitude}")
            LabelValue("Elevation", "${loc.elevationM ?: 0.0} m"); LabelValue("Time zone", loc.timezoneId); LabelValue("Source", loc.source.lowercase().replace('_', ' '))
            Spacer(Modifier.height(10.dp))
            if (!loc.isActive) { AkButton("Set as active", { repo.setActiveLocation(loc.id); editing = null; vm.refreshAndSchedule(); vm.postToast("${loc.name} is now active.") }, icon = "check", modifier = Modifier.fillMaxWidth()); Spacer(Modifier.height(8.dp)) }
            if (!loc.isActive || activeCount > 1) AkButton("Archive this profile", { repo.archiveLocation(loc.id); editing = null; vm.refreshAndSchedule(); vm.postToast("Profile archived. Existing prayer snapshots are kept.") }, variant = "destructive", icon = "archive", modifier = Modifier.fillMaxWidth())
            else { Text("At least one active profile is required for prayer times.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
            Spacer(Modifier.height(8.dp)); AkButton("Close", { editing = null }, variant = "tertiary")
        }
    }
}

// ================= Prayer settings =================
@Composable
fun PrayerSettingsScreen(vm: AppViewModel, backTo: () -> Unit, initialSection: String? = null, modifier: Modifier = Modifier) {
    val p = LocalAk.current; val c = p.colors
    val version by vm.version.collectAsState(); val repo = vm.repo
    val context = LocalContext.current
    var cfg by remember(version) { mutableStateOf(repo.prayerConfig()) }
    var cfgDirty by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var recalcConfirm by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf(initialSection ?: "calc") }
    val sunnah = remember(version) { repo.sunnahTypes() }
    val notifConfigs = remember(version) { repo.prayerConfigs() }
    var selectedNotif by remember { mutableStateOf("FAJR") }
    var editSunnah by remember { mutableStateOf<SunnahType?>(null) }
    var newSunnah by remember { mutableStateOf(false) }
    val profile = remember(version) { repo.activeLocation() }
    fun saveCfg(new: PrayerConfig, toast: String? = null) { repo.savePrayerConfig(new); cfg = new; cfgDirty = false; vm.refreshAndSchedule(); if (toast != null) vm.postToast(toast) }
    AkScaffold("Prayer settings", backTo, actions = { if (cfgDirty) AkButton("Save", { saveCfg(cfg, "Prayer settings saved. Future calculations use the new settings; historical snapshots are unchanged.") }, small = true, icon = "check") }) { pad ->
        Column(modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            ChipRow(listOf("calc" to "Calculation", "alerts" to "Alerts", "sunnah" to "Sunnah & voluntary", "history" to "History"), section, { section = it }, Modifier.padding(bottom = 6.dp))
            when (section) {
                "calc" -> {
                    val activeLoc = profile
                    AkCard { Text("Location & method", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); Text(activeLoc?.name ?: "No active location", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text); Text("Manage profiles in Spiritual → Locations. Up to 30 profiles; exactly one active.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                    Spacer(Modifier.height(10.dp))
                    Text("Calculation method", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { AdhanPrayerEngine.METHODS.forEach { (id, label) -> AkChip(label, selected = cfg.methodId == id, onClick = { cfg = cfg.copy(methodId = id); cfgDirty = true }) } }
                    Spacer(Modifier.height(4.dp)); Text("The configuration stores the selected method and exact parameters; manual parameters use 18° Fajr and 17° Isha angles with the offsets below. Calculation runs on-device.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(12.dp))
                    Text("Asr method", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Standard (factor 1)", selected = cfg.asrFactor == 1, onClick = { cfg = cfg.copy(asrFactor = 1); cfgDirty = true }); AkChip("Hanafi (factor 2)", selected = cfg.asrFactor == 2, onClick = { cfg = cfg.copy(asrFactor = 2); cfgDirty = true }) }
                    Spacer(Modifier.height(12.dp))
                    Text("High-latitude rule", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { AdhanPrayerEngine.HIGH_LAT.forEach { (id, label) -> AkChip(label, selected = cfg.highLatRule == id, onClick = { cfg = cfg.copy(highLatRule = id); cfgDirty = true }) } }
                    Spacer(Modifier.height(12.dp))
                    Text("Isha window closes at", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("Fajr of next prayer day", selected = cfg.ishaEndRule == "FAJR", onClick = { cfg = cfg.copy(ishaEndRule = "FAJR"); cfgDirty = true }); AkChip("Islamic midnight", selected = cfg.ishaEndRule == "ISLAMIC_MIDNIGHT", onClick = { cfg = cfg.copy(ishaEndRule = "ISLAMIC_MIDNIGHT"); cfgDirty = true }) }
                    Spacer(Modifier.height(4.dp)); Text("Islamic midnight is the midpoint between that day's Maghrib and the following day's Fajr from the stored timetable, never civil 00:00.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(12.dp))
                    Text("Minute offsets (−30 to +30)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp))
                    listOf(Triple("Fajr", cfg.fajrOffset) { v: Int -> cfg = cfg.copy(fajrOffset = v); cfgDirty = true }, Triple("Sunrise", cfg.sunriseOffset) { v: Int -> cfg = cfg.copy(sunriseOffset = v); cfgDirty = true }, Triple("Dhuhr", cfg.dhuhrOffset) { v: Int -> cfg = cfg.copy(dhuhrOffset = v); cfgDirty = true }, Triple("Asr", cfg.asrOffset) { v: Int -> cfg = cfg.copy(asrOffset = v); cfgDirty = true }, Triple("Maghrib", cfg.maghribOffset) { v: Int -> cfg = cfg.copy(maghribOffset = v); cfgDirty = true }, Triple("Isha", cfg.ishaOffset) { v: Int -> cfg = cfg.copy(ishaOffset = v); cfgDirty = true }).forEach { item ->
                        val label = item.first; val current = item.second; val update = item.third
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f)); StepButton("−") { update((current - 1).coerceIn(-30, 30)) }; Text(signed(current), style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text, textAlign = TextAlign.Center, modifier = Modifier.width(52.dp)); StepButton("+") { update((current + 1).coerceIn(-30, 30)) } }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Hijri display offset (estimated date)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(-2, -1, 0, 1, 2).forEach { off -> AkChip(if (off > 0) "+$off" else "$off", selected = cfg.hijriOffset == off, onClick = { cfg = cfg.copy(hijriOffset = off); cfgDirty = true }) } }
                    Spacer(Modifier.height(4.dp)); Text("Hijri dates are estimates from a bundled tabular calculation and are never a moon-sighting declaration.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(12.dp))
                    Text("Prayer streak rule", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkChip("On time or late count", selected = cfg.streakRule == "ON_TIME_OR_LATE", onClick = { cfg = cfg.copy(streakRule = "ON_TIME_OR_LATE"); cfgDirty = true }); AkChip("On time only", selected = cfg.streakRule == "ON_TIME_ONLY", onClick = { cfg = cfg.copy(streakRule = "ON_TIME_ONLY"); cfgDirty = true }) }
                    Spacer(Modifier.height(12.dp))
                    AkButton(if (cfgDirty) "Save prayer settings" else "Settings saved", { saveCfg(cfg, "Prayer settings saved. Future calculations updated.") }, enabled = cfgDirty, icon = "check", modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("Prayer times are calculated estimates based on your selected method and location. Local mosque and authority timetables may differ; confirm locally.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                }
                "alerts" -> {
                    val exact = vm.scheduler.canExact()
                    AkCard(containerColor = if (!exact) c.accentSoft else c.surface, borderColor = c.divider) { Text("Precise prayer alerts", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); Text(if (exact) "Exact alarms are available on this device. Prayer alerts use setExactAndAllowWhileIdle when enabled." else "Exact-alarm access is not granted. Prayer alerts fall back to setAndAllowWhileIdle and may arrive a few minutes late. The default 15-minute pre-prayer reminder reduces the impact.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2); Spacer(Modifier.height(8.dp)); if (!exact) AkButton("Open precise alert access", { vm.expectExternalAction(); runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) } }, variant = "secondary", small = true, icon = "alarm-clock"); Spacer(Modifier.height(6.dp)); AkSwitchRow("Precise prayer alerts enabled", "Requested at setup; fallback if declined or revoked. The app remains fully functional without exact-alarm access.", cfg.preciseAlerts) { saveCfg(cfg.copy(preciseAlerts = it), "Precise alert preference saved.") } }
                    Spacer(Modifier.height(10.dp))
                    Text("Per-prayer alerts", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp))
                    ChipRow(AdhanPrayerEngine.PRAYERS.map { it to AdhanPrayerEngine.label(it) }, selectedNotif, { selectedNotif = it })
                    val nc = notifConfigs.firstOrNull { it.prayerType == selectedNotif } ?: NotificationConfig(selectedNotif)
                    fun saveN(new: NotificationConfig) { repo.savePrayerNotificationConfig(new); vm.refreshAndSchedule() }
                    Spacer(Modifier.height(6.dp))
                    AkCard {
                        Text(AdhanPrayerEngine.label(selectedNotif), style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text)
                        AkSwitchRow("At-time alert", "Notify at the calculated start time.", nc.atTime) { saveN(nc.copy(atTime = it)) }
                        AkSwitchRow("Pre-prayer reminder", "Offset ${nc.preMinutes} minutes before (5–60).", nc.preEnabled) { saveN(nc.copy(preEnabled = it)) }
                        if (nc.preEnabled) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Minutes before", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.weight(1f)); StepButton("−") { saveN(nc.copy(preMinutes = (nc.preMinutes - 5).coerceIn(5, 60))) }; Text("${nc.preMinutes}", style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text); StepButton("+") { saveN(nc.copy(preMinutes = (nc.preMinutes + 5).coerceIn(5, 60))) } }
                        AkSwitchRow("Ongoing countdown notification", "While this prayer is next, keep a silent ongoing countdown on the Prayer countdown channel. It refreshes at every prayer boundary.", nc.countdown) { saveN(nc.copy(countdown = it)) }
                        AkSwitchRow("Post-prayer reminder", "Offset ${nc.postMinutes} minutes after the prayer time. Skipped if a record already exists. Opens Spiritual only, no notification action can record a prayer.", nc.postEnabled) { saveN(nc.copy(postEnabled = it)) }
                        if (nc.postEnabled) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Minutes after", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.weight(1f)); StepButton("−") { saveN(nc.copy(postMinutes = (nc.postMinutes - 5).coerceIn(5, 180))) }; Text("${nc.postMinutes}", style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text); StepButton("+") { saveN(nc.copy(postMinutes = (nc.postMinutes + 5).coerceIn(5, 180))) } }
                    }
                    Spacer(Modifier.height(8.dp)); Text("Alerts are scheduled locally for a rolling 30-day horizon. Dismissing an alert never records a prayer. Quiet hours and DND are respected according to your notification settings. No adhan audio is bundled.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                }
                "sunnah" -> {
                    Text("Defaults are editable and are not religious rulings. Users can add, reorder, disable and archive custom types. Each completed record contributes to the heatmap and to the Sunnah streak only when it counts toward the streak.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                    Spacer(Modifier.height(8.dp)); AkButton("Add custom type", { newSunnah = true; editSunnah = null }, icon = "plus", small = true)
                    Spacer(Modifier.height(8.dp))
                    sunnah.forEach { t ->
                        AkCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).clickable { editSunnah = t }) { Text(t.name + if (!t.isSystem) " · custom" else "", style = androidx.compose.material3.MaterialTheme.typography.titleSmall, color = c.text); Text("${t.category.lowercase().replaceFirstChar { it.uppercase() }} · ${t.rakahTarget} rak'ah · ${t.anchor.lowercase().replace('_', ' ')}", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2) }
                                androidx.compose.material3.Switch(checked = t.enabled, onCheckedChange = { repo.saveSunnahType(t.copy(enabled = it), false); vm.refreshAndSchedule() }, colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, uncheckedThumbColor = c.text2, uncheckedTrackColor = c.surface2))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) { Text("Counts toward Sunnah streak", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2, modifier = Modifier.weight(1f)); androidx.compose.material3.Switch(checked = t.countsTowardStreak, onCheckedChange = { repo.saveSunnahType(t.copy(countsTowardStreak = it), false); vm.refreshAndSchedule() }, colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, uncheckedThumbColor = c.text2, uncheckedTrackColor = c.surface2)) }
                        }
                    }
                }
                else -> {
                    Text("Timetable snapshots are durable historical evidence. Changing method, location, offsets, time zone or engine affects future calculations only. Recalculating historical times is an explicit action and never changes your recorded statuses.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                    Spacer(Modifier.height(12.dp))
                    AkButton("Recalculate historical prayer times", { recalcConfirm = true }, variant = "secondary", icon = "rotate-ccw")
                    Spacer(Modifier.height(8.dp)); Text("You will see a before/after confirmation. Snapshots referenced by prayer records are otherwise never purged, even if a location profile is archived.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                }
            }
        }
    }
    if (recalcConfirm) ConfirmDialog("Recalculate historical prayer times?", "This recalculates the stored windows for all timetable snapshots referenced by existing prayer records using your current location and method. Recorded statuses, times and notes stay unchanged. History will show that the snapshots changed.", { val n = repo.recalculateHistoricalPrayerTimes(); recalcConfirm = false; vm.refreshAndSchedule(); vm.postToast("Recalculated $n timetable snapshots.") }, { recalcConfirm = false }, confirmLabel = "Recalculate")
    if (newSunnah || editSunnah != null) {
        val base = editSunnah ?: SunnahType(D.uuid(), null, "", "SUNNAH", "AFTER_ISHA", 2, true, true, false, sunnah.size)
        val isNew = editSunnah == null
        var name by remember(base.id) { mutableStateOf(base.name) }; var cat by remember(base.id) { mutableStateOf(base.category) }; var anchor by remember(base.id) { mutableStateOf(base.anchor) }; var rakahs by remember(base.id) { mutableIntStateOf(base.rakahTarget) }; var counts by remember(base.id) { mutableStateOf(base.countsTowardStreak) }; var notes by remember(base.id) { mutableStateOf(base.notes) }; var enabled by remember(base.id) { mutableStateOf(base.enabled) }
        AkSheet(if (isNew) "Custom prayer type" else base.name, { newSunnah = false; editSunnah = null }) {
            AkTextField(name, { name = it.take(60) }, label = "Name", singleLine = true, supportingText = "${name.length}/60")
            Spacer(Modifier.height(8.dp)); Text("Category", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("SUNNAH", "VOLUNTARY", "SPECIAL").forEach { k -> AkChip(k.lowercase().replaceFirstChar { it.uppercase() }, selected = cat == k, onClick = { cat = k }) } }
            Spacer(Modifier.height(8.dp)); Text("Anchor", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(6.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("BEFORE_FAJR", "BEFORE_DHUHR", "AFTER_DHUHR", "AFTER_MAGHRIB", "AFTER_ISHA", "MORNING", "NIGHT", "SPECIAL").forEach { a -> AkChip(a.lowercase().replace('_', ' '), selected = anchor == a, onClick = { anchor = a }) } }
            Spacer(Modifier.height(8.dp)); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("Rak'ah target", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f)); StepButton("−") { rakahs = (rakahs - 1).coerceAtLeast(1) }; Text("$rakahs", style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily), color = c.text, textAlign = TextAlign.Center, modifier = Modifier.width(34.dp)); StepButton("+") { rakahs = (rakahs + 1).coerceAtMost(100) } }
            Spacer(Modifier.height(4.dp)); AkSwitchRow("Enabled", "Show on the Spiritual checklist.", enabled) { enabled = it }
            AkSwitchRow("Counts toward Sunnah streak", "At least one completed type with this flag qualifies the prayer day.", counts) { counts = it }
            Spacer(Modifier.height(6.dp)); AkTextField(notes, { notes = it.take(500) }, label = "Notes (optional)", singleLine = false, maxLines = 3)
            Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AkButton("Save", { if (name.isNotBlank()) { repo.saveSunnahType(base.copy(name = name.trim(), category = cat, anchor = anchor, rakahTarget = rakahs, enabled = enabled, countsTowardStreak = counts, notes = notes), isNew); newSunnah = false; editSunnah = null; vm.refreshAndSchedule() } }, enabled = name.isNotBlank(), icon = "check")
                if (!isNew) AkButton(if (base.isSystem) "Disable" else "Archive", { repo.archiveSunnahType(base); newSunnah = false; editSunnah = null; vm.refreshAndSchedule() }, variant = "destructive", small = true)
            }
        }
    }
}
