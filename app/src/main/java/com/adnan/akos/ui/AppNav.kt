@file:OptIn(ExperimentalMaterial3Api::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*

import android.app.Activity
import android.net.Uri
import android.view.WindowManager
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.Content
import com.adnan.akos.core.D
import com.adnan.akos.core.Stage
import kotlinx.coroutines.launch

object PendingNav { val routes = mutableStateListOf<String>(); fun add(route: String) { routes.add(route) } }

private val PRIMARY_TABS = listOf("home" to "Home", "journal" to "Journal", "spiritual" to "Spiritual", "tasks" to "Tasks", "progress" to "Progress")
private val TAB_ICONS = mapOf("home" to "house", "journal" to "notebook-pen", "spiritual" to "sunrise", "tasks" to "circle-check", "progress" to "trending-up")

@Composable
fun AKOSRoot(vm: AppViewModel) {
    val stage by vm.stage.collectAsState()
    val s by vm.settings.collectAsState()
    val previewTheme by vm.previewTheme.collectAsState()
    val previewAccent by vm.previewAccent.collectAsState()
    val previewLanguage by vm.previewLanguage.collectAsState()
    val toast by vm.toast.collectAsState()
    val travel by vm.travelPrompt.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activity = androidx.activity.compose.LocalActivity.current
    val theme = if (stage == Stage.READY) s.theme else previewTheme
    val accent = if (stage == Stage.READY) s.accent else previewAccent
    val reduce = stage == Stage.READY && s.reducedMotion
    val highContrast = stage == Stage.READY && s.highContrast
    val appLanguage = if (stage == Stage.READY) com.adnan.akos.core.AppLanguage.from(s.appLanguage) else previewLanguage
    val appFont = if (stage == Stage.READY) s.appFont else "geist"
    // Keep non-composable call sites (toasts, descriptions, reminders) in sync with the root language.
    LaunchedEffect(appLanguage) { com.adnan.akos.core.L10n.setLanguage(appLanguage) }
    // FLAG_SECURE is on by default for every screen, including lock and private views.
    LaunchedEffect(stage, s.screenshotProtection) {
        val secure = s.screenshotProtection || stage != Stage.READY
        activity?.window?.let { w -> if (secure) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    LaunchedEffect(toast) { toast?.let { msg -> vm.clearToast(); snackbar.showSnackbar(com.adnan.akos.core.L10n.t(msg, appLanguage), duration = androidx.compose.material3.SnackbarDuration.Short) } }
    AkTheme(theme = theme, accent = accent, reducedMotion = reduce, highContrast = highContrast, compact = stage == Stage.READY && s.density == "compact", font = appFont) {
        CompositionLocalProvider(LocalAppLanguage provides appLanguage, LocalSnack provides { msg -> scope.launch { snackbar.showSnackbar(com.adnan.akos.core.L10n.t(msg, appLanguage), duration = androidx.compose.material3.SnackbarDuration.Short) } }) {
            Box(Modifier.fillMaxSize().background(LocalAk.current.colors.bg)) {
                when (stage) {
                    Stage.LOADING -> SplashScreen()
                    Stage.ONBOARDING -> OnboardingScreen(vm)
                    Stage.LOCKED -> LockScreen(vm)
                    Stage.READY -> MainShell(vm)
                }
                RootSnackbar(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 84.dp))
            }
            if (stage == Stage.READY && travel != null) TravelPromptDialog(vm, travel!!)
        }
    }
}

@Composable
private fun TravelPromptDialog(vm: AppViewModel, tp: TravelPrompt) {
    val c = LocalAk.current.colors
    AlertDialog(
        onDismissRequest = { vm.dismissTravelPrompt() },
        containerColor = c.surface,
        titleContentColor = c.text,
        textContentColor = c.text,
        title = { Text("Have you travelled?", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = c.text) },
        text = {
            Column {
                Text("Your device time zone is now ${tp.deviceZone}, but your active prayer profile “${tp.profileName}” uses ${tp.profileZone}. Update your location? Saved coordinates, prayer records and snapshots stay unchanged until you choose.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                Spacer(Modifier.height(12.dp))
                AkButton("Update active profile", { vm.acceptTravelUpdate() }, icon = "check", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                AkButton("New profile…", { vm.openLocationsForTravel() }, variant = "secondary", icon = "map-pin", modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                AkButton("Keep current", { vm.dismissTravelPrompt() }, variant = "tertiary", icon = "x", modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun SplashScreen() {
    val p = LocalAk.current; val c = p.colors
    Box(Modifier.fillMaxSize().background(c.bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Wordmark()
            Spacer(Modifier.height(10.dp))
            Text("Your life. Your space. Your OS.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = LoraFamily), color = c.text2)
        }
    }
}

@Composable
private fun MainShell(vm: AppViewModel) {
    val p = LocalAk.current; val c = p.colors
    val s by vm.settings.collectAsState()
    val start = remember { s.startTab.takeIf { tab -> PRIMARY_TABS.any { it.first == tab } } ?: "home" }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val isPrimary = route in PRIMARY_TABS.map { it.first }
    var showQuick by remember { mutableStateOf(false) }
    val version by vm.version.collectAsState()

    // Pending destinations from notifications, shortcuts, widgets and shares are consumed only after the lock gate is open.
    LaunchedEffect(PendingNav.routes.size, route) {
        while (PendingNav.routes.isNotEmpty()) {
            val r = PendingNav.routes.removeAt(0)
            runCatching { nav.navigate(r) }
        }
    }

    Scaffold(
        containerColor = c.bg, contentColor = c.text, contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { if (isPrimary) BottomBar(nav, route ?: start) },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).then(if (!isPrimary) Modifier.navigationBarsPadding() else Modifier)) {
            NavHost(
                navController = nav, startDestination = start, modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(tween(if (p.reduceMotion) 0 else 220)) + androidx.compose.animation.slideInHorizontally(tween(if (p.reduceMotion) 0 else 220)) { it / 16 } },
                exitTransition = { fadeOut(tween(if (p.reduceMotion) 0 else 160)) },
                popEnterTransition = { fadeIn(tween(if (p.reduceMotion) 0 else 200)) },
                popExitTransition = { fadeOut(tween(if (p.reduceMotion) 0 else 160)) + androidx.compose.animation.slideOutHorizontally(tween(if (p.reduceMotion) 0 else 200)) { it / 16 } },
            ) {
                composable("home") { HomeScreen(vm, { r -> nav.go(r) }, { showQuick = true }, Modifier.fillMaxSize()) }
                composable("journal") { JournalScreen(vm, { r -> nav.go(r) }, { showQuick = true }, Modifier.fillMaxSize()) }
                composable("spiritual") { SpiritualScreen(vm, { r -> nav.go(r) }, { showQuick = true }, Modifier.fillMaxSize()) }
                composable("tasks") { TasksScreen(vm, { r -> nav.go(r) }, onCreate = { showQuick = true }, modifier = Modifier.fillMaxSize()) }
                composable("tasks/filters") { TasksScreen(vm, { r -> nav.go(r) }, openFilters = true, onCreate = { showQuick = true }, modifier = Modifier.fillMaxSize()) }
                composable("progress") { ProgressScreen(vm, { r -> nav.go(r) }, { showQuick = true }, Modifier.fillMaxSize()) }

                composable("journal/edit?entryId={entryId}&draftId={draftId}&type={type}&prompt={prompt}", arguments = listOf(navArgument("entryId") { defaultValue = "" }, navArgument("draftId") { defaultValue = "" }, navArgument("type") { defaultValue = "" }, navArgument("prompt") { defaultValue = "" })) { e ->
                    EntryEditorScreen(vm, e.arguments?.getString("entryId")?.ifBlank { null }, e.arguments?.getString("draftId")?.ifBlank { null }, e.arguments?.getString("type")?.ifBlank { null }, e.arguments?.getString("prompt")?.ifBlank { null }?.let { dec(it) }, { nav.popBackStack() }, { id -> nav.navigate("journal/versions/$id") })
                }
                composable("journal/versions/{entryId}", arguments = listOf(navArgument("entryId") { type = NavType.StringType })) { e -> EntryVersionsScreen(vm, e.arguments?.getString("entryId") ?: "", { nav.popBackStack() }) }
                composable("journal/fragment?fragmentId={fragmentId}", arguments = listOf(navArgument("fragmentId") { defaultValue = "" })) { e -> FragmentEditorScreen(vm, e.arguments?.getString("fragmentId")?.ifBlank { null }, { nav.popBackStack() }, { id -> nav.navigate("journal/edit?entryId=$id") }) }
                composable("journal/manage?tab={tab}", arguments = listOf(navArgument("tab") { defaultValue = "COLLECTIONS" })) { e -> JournalManageScreen(vm, e.arguments?.getString("tab") ?: "COLLECTIONS", { nav.popBackStack() }) }

                composable("spiritual/timetable") { PrayerTimetableScreen(vm, { nav.popBackStack() }, { nav.navigate("spiritual/settings") }) }
                composable("spiritual/history") { PrayerHistoryScreen(vm, { nav.popBackStack() }) }
                composable("spiritual/locations") { LocationsScreen(vm, { nav.popBackStack() }) }
                composable("spiritual/settings?section={section}", arguments = listOf(navArgument("section") { defaultValue = "" })) { e -> PrayerSettingsScreen(vm, { nav.popBackStack() }, e.arguments?.getString("section")?.ifBlank { null }) }

                composable("tasks/detail?taskId={taskId}&parentId={parentId}&projectId={projectId}", arguments = listOf(navArgument("taskId") { defaultValue = "" }, navArgument("parentId") { defaultValue = "" }, navArgument("projectId") { defaultValue = "" })) { e ->
                    TaskEditorScreen(vm, e.arguments?.getString("taskId")?.ifBlank { null }, e.arguments?.getString("parentId")?.ifBlank { null }, e.arguments?.getString("projectId")?.ifBlank { null }, { nav.popBackStack() }, { id -> nav.navigate("tasks/detail/$id") })
                }
                composable("tasks/detail/{taskId}", arguments = listOf(navArgument("taskId") { type = NavType.StringType })) { e -> TaskEditorScreen(vm, e.arguments?.getString("taskId"), null, null, { nav.popBackStack() }, { id -> nav.navigate("tasks/detail/$id") }) }
                composable("tasks/projects") { ProjectsScreen(vm, { nav.popBackStack() }, { r -> nav.go(r) }) }
                composable("tasks/project?projectId={projectId}", arguments = listOf(navArgument("projectId") { defaultValue = "" })) { e -> ProjectDetailScreen(vm, e.arguments?.getString("projectId")?.ifBlank { null }, { nav.popBackStack() }, { r -> nav.go(r) }) }
                composable("tasks/project/{projectId}", arguments = listOf(navArgument("projectId") { type = NavType.StringType })) { e -> ProjectDetailScreen(vm, e.arguments?.getString("projectId"), { nav.popBackStack() }, { r -> nav.go(r) }) }
                composable("tasks/habits") { HabitsScreen(vm, { nav.popBackStack() }, { r -> nav.go(r) }) }
                composable("tasks/habit?habitId={habitId}", arguments = listOf(navArgument("habitId") { defaultValue = "" })) { e -> HabitDetailScreen(vm, e.arguments?.getString("habitId")?.ifBlank { null }, { nav.popBackStack() }) }
                composable("tasks/habit/{habitId}", arguments = listOf(navArgument("habitId") { type = NavType.StringType })) { e -> HabitDetailScreen(vm, e.arguments?.getString("habitId"), { nav.popBackStack() }) }
                composable("tasks/routines") { RoutinesScreen(vm, { nav.popBackStack() }, { r -> nav.go(r) }) }
                composable("tasks/routine?routineId={routineId}", arguments = listOf(navArgument("routineId") { defaultValue = "" })) { e -> RoutineDetailScreen(vm, e.arguments?.getString("routineId")?.ifBlank { null }, { nav.popBackStack() }, { sid -> nav.navigate("tasks/routine/run/$sid") }) }
                composable("tasks/routine/{routineId}", arguments = listOf(navArgument("routineId") { type = NavType.StringType })) { e -> RoutineDetailScreen(vm, e.arguments?.getString("routineId"), { nav.popBackStack() }, { sid -> nav.navigate("tasks/routine/run/$sid") }) }
                composable("tasks/routine/run/{sessionId}", arguments = listOf(navArgument("sessionId") { type = NavType.StringType })) { e -> RoutineRunnerScreen(vm, e.arguments?.getString("sessionId") ?: "", { nav.popBackStack() }) }
                composable("tasks/goals") { GoalsScreen(vm, { nav.popBackStack() }, { r -> nav.go(r) }) }
                composable("tasks/goal?goalId={goalId}", arguments = listOf(navArgument("goalId") { defaultValue = "" })) { e -> GoalDetailScreen(vm, e.arguments?.getString("goalId")?.ifBlank { null }, { nav.popBackStack() }) }
                composable("tasks/goal/{goalId}", arguments = listOf(navArgument("goalId") { type = NavType.StringType })) { e -> GoalDetailScreen(vm, e.arguments?.getString("goalId"), { nav.popBackStack() }) }
                composable("tasks/calendar") { CalendarScreen(vm, { r -> nav.go(r) }, { nav.popBackStack() }) }
                composable("tasks/categories") { TaskCategoriesScreen(vm, { nav.popBackStack() }) }

                composable("progress/review?type={type}&start={start}&id={id}", arguments = listOf(navArgument("type") { defaultValue = "WEEK" }, navArgument("start") { defaultValue = "" }, navArgument("id") { defaultValue = "" })) { e -> ReviewEditorScreen(vm, e.arguments?.getString("type") ?: "WEEK", e.arguments?.getString("start")?.ifBlank { null }, e.arguments?.getString("id")?.ifBlank { null }, { nav.popBackStack() }) }

                composable("more/archive") { ArchiveScreen(vm, { r -> nav.go(r) }, { nav.popBackStack() }) }
                composable("more/trash") { TrashScreen(vm, { nav.popBackStack() }) }
                composable("more/notifications") { NotificationCentreScreen(vm, { r -> nav.go(r) }, { nav.popBackStack() }) }
                composable("more/settings") { SettingsScreen(vm, { r -> nav.go(r) }, { nav.popBackStack() }) }
                composable("more/help") { HelpScreen(vm, { nav.popBackStack() }) }
                composable("more/about") { AboutScreen(vm, { nav.popBackStack() }) }
                composable("search") { SearchScreen(vm, { r -> nav.go(r) }, { nav.popBackStack() }) }
                composable("settings/appearance") { AppearanceSettingsScreen(vm, { nav.popBackStack() }) }
                composable("settings/journal") { JournalSettingsScreen(vm, { r -> nav.go(r) }, { nav.popBackStack() }) }
                composable("settings/tasks") { TaskHabitSettingsScreen(vm, { nav.popBackStack() }) }
                composable("settings/progress") { ProgressSettingsScreen(vm, { nav.popBackStack() }) }
                composable("settings/notifications") { NotificationSettingsScreen(vm, { nav.popBackStack() }) }
                composable("settings/security") { SecuritySettingsScreen(vm, { r -> nav.go(r) }, { nav.popBackStack() }) }
                composable("settings/backup") { BackupSettingsScreen(vm, { nav.popBackStack() }) }
                composable("settings/integrations") { IntegrationSettingsScreen(vm, { nav.popBackStack() }) }
                composable("settings/accessibility") { AccessibilitySettingsScreen(vm, { nav.popBackStack() }) }
                composable("security/passcode") { PasscodeChangeScreen(vm, { nav.popBackStack() }) }
                composable("security/status") { SecurityStatusScreen(vm, { nav.popBackStack() }) }
                composable("intake") { ShareIntakeScreen(vm, onDone = { nav.popBackStack(); if (PendingNav.routes.isEmpty()) PendingNav.add("journal") }) }
            }
        }
    }

    if (showQuick) {
        AkSheet("Create something", { showQuick = false }) {
            val actions = listOf(
                Triple("notebook-pen", "New journal entry", "Long-form writing, poetry, notes or reflection") to "journal/edit?type=${s.defaultEntryTypeId.ifBlank { "type_daily" }}",
                Triple("feather", "New fragment", "A passing thought, saved and preserved as written") to "journal/fragment",
                Triple("circle-check", "New task", "Capture or plan something to do") to "tasks/detail",
                Triple("repeat", "New habit", "A repeated behaviour with a schedule and target") to "tasks/habit",
                Triple("folder", "New project", "A group of tasks moving toward an outcome") to "tasks/project",
                Triple("list-checks", "New routine", "An ordered checklist with a session runner") to "tasks/routine",
                Triple("target", "New goal", "A draft direction with milestones or a numeric target") to "tasks/goal",
            )
            actions.forEach { (item, route) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showQuick = false; nav.go(route) }.padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(item.first, null, c.accentText, 18.dp) }
                    Spacer(Modifier.width(10.dp)); Column { Text(item.second, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text); Text(item.third, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

private fun dec(s: String): String = runCatching { Uri.decode(s) }.getOrDefault(s)

private fun NavHostController.go(route: String) {
    try { navigate(route) } catch (_: Exception) { }
}

@Composable
private fun BottomBar(nav: NavHostController, current: String) {
    val c = LocalAk.current.colors
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        // Padding is applied before the fixed content height so the system gesture inset never clips the labels.
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
            PRIMARY_TABS.forEach { (route, label) ->
                val active = current == route
                Column(
                    Modifier.weight(1f).fillMaxSize().clickable(role = Role.Tab) {
                        // Keep a single flat primary back stack. Saved-state restoration caused Home to restore a
                        // previously saved tab stack on some Navigation Compose versions.
                        if (route == nav.graph.findStartDestination().route) {
                            nav.popBackStack(route, inclusive = false)
                        } else {
                            nav.navigate(route) {
                                popUpTo(nav.graph.findStartDestination().id) { inclusive = false; saveState = false }
                                launchSingleTop = true
                                restoreState = false
                            }
                        }
                    }.semantics { selected = active; role = Role.Tab },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.width(22.dp).height(2.5.dp).clip(RoundedCornerShape(50)).background(if (active) c.accentGraphic else Color.Transparent))
                    Spacer(Modifier.height(7.dp))
                    AkIcon(TAB_ICONS[route] ?: "circle", null, if (active) c.accentGraphic else c.text2, 23.dp)
                    Spacer(Modifier.height(3.dp))
                    Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = if (active) FontWeight.Medium else FontWeight.Normal), color = if (active) c.accentText else c.text2, maxLines = 1)
                }
            }
        }
    }
}
