@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*
import com.adnan.akos.R

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.adnan.akos.core.AdhanPrayerEngine
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.Content
import com.adnan.akos.core.D
import com.adnan.akos.core.LocationProfile
import com.adnan.akos.core.PrayerConfig
import com.adnan.akos.core.SecurityManager
import com.adnan.akos.core.Settings
import com.adnan.akos.core.Stage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun PasscodeIndicators(filled: Int, error: Boolean = false, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val shake = remember { Animatable(0f) }
    LaunchedEffect(error) { if (error) { shake.animateTo(1f, tween(60)); shake.animateTo(-1f, tween(60)); shake.animateTo(1f, tween(60)); shake.animateTo(-1f, tween(60)); shake.animateTo(0f, tween(60)) } }
    Row(modifier.offset(x = (shake.value * 8).dp).semantics { contentDescription = "$filled of 8 digits entered" }, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        (0 until 8).forEach { i ->
            Box(Modifier.size(16.dp).clip(CircleShape).background(if (i < filled) c.accent else c.surface2).border(1.5.dp, if (error) c.error else if (i < filled) c.accent else c.divider, CircleShape))
        }
    }
}

@Composable
fun PasscodeKeypad(onDigit: (Char) -> Unit, onDelete: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "del")
    Column(modifier.fillMaxWidth().widthIn(max = 330.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        keys.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(Modifier.weight(1f).height(64.dp))
                        "del" -> Box(
                            Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(16.dp)).background(c.surface)
                                .combinedClickable(role = Role.Button, onClick = onDelete, onLongClick = onClear)
                                .semantics { contentDescription = "Delete last digit. Long press to clear all digits." },
                            contentAlignment = Alignment.Center,
                        ) { AkIcon("arrow-left", null, c.text, 24.dp) }
                        else -> Box(
                            Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button) { onDigit(key[0]) }.semantics { contentDescription = "Digit $key" },
                            contentAlignment = Alignment.Center,
                        ) { Text(key, style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 26.sp), color = c.text) }
                    }
                }
            }
        }
    }
}

@Composable
fun PasscodeEntry(value: String, onChange: (String) -> Unit, title: String, subtitle: String? = null, error: Boolean = false, errorMessage: String? = null, onComplete: (String) -> Unit) {
    val c = LocalAk.current.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        if (subtitle != null) { Spacer(Modifier.height(6.dp)); Text(subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(22.dp))
        PasscodeIndicators(value.length, error)
        if (errorMessage != null) { Spacer(Modifier.height(10.dp)); Text(errorMessage, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.error, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(22.dp))
        PasscodeKeypad(onDigit = { ch -> if (value.length < 8) { val nv = value + ch; onChange(nv); if (nv.length == 8) onComplete(nv) } }, onDelete = { if (value.isNotEmpty()) onChange(value.dropLast(1)) }, onClear = { onChange("") })
    }
}

// ================= Lock screen =================
private enum class LockMode { PASSCODE, FORGOT, RECOVERY_KEY, RECOVERY_PIN, RECOVERY_CONFIRM }

@Composable
fun LockScreen(vm: AppViewModel) {
    val p = LocalAk.current; val c = p.colors
    val activity = androidx.activity.compose.LocalActivity.current as? FragmentActivity
    val lock by vm.lock.collectAsState()
    val initialMode = if (lock.keystoreInvalid) LockMode.FORGOT else LockMode.PASSCODE
    var mode by remember(lock.keystoreInvalid) { mutableStateOf(initialMode) }
    var pin by remember { mutableStateOf("") }
    var recoveryKey by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var stepPin by remember { mutableStateOf("") }
    var flowError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val now = remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now.value = LocalDateTime.now() } }
    LaunchedEffect(lock.error, lock.attempts) { if (lock.error && mode == LockMode.PASSCODE) { delay(350); pin = "" } }
    LaunchedEffect(Unit) { if (lock.biometricEnabled && lock.biometricAvailable && lock.lockoutMs == 0L && activity != null && mode == LockMode.PASSCODE) vm.unlockBiometric(activity) }

    Box(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        when (mode) {
            LockMode.PASSCODE -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(18.dp))
                Wordmark()
                Spacer(Modifier.height(14.dp))
                Text(now.value.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)), style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text2)
                Spacer(Modifier.height(4.dp))
                Text(now.value.format(DateTimeFormatter.ofPattern("HH:mm")), style = androidx.compose.material3.MaterialTheme.typography.displayMedium.copy(fontFamily = MonoFamily, fontWeight = FontWeight.Medium, fontSize = 38.sp), color = c.text)
                Spacer(Modifier.height(26.dp))
                PasscodeEntry(
                    value = pin, onChange = { pin = it }, title = "Welcome back.", subtitle = "Enter your 8-digit passcode.",
                    error = lock.error || lock.lockoutMs > 0,
                    errorMessage = if (lock.lockoutMs > 0) "Too many attempts. Try again in ${formatLockout(lock.lockoutMs)}." else lock.message,
                    onComplete = { vm.submitPasscode(it) },
                )
                Spacer(Modifier.height(18.dp))
                if (lock.biometricEnabled && lock.biometricAvailable) {
                    AkButton("Unlock with biometrics", { activity?.let { vm.unlockBiometric(it) } }, variant = "secondary", icon = "fingerprint", enabled = lock.lockoutMs == 0L)
                    Spacer(Modifier.height(8.dp))
                }
                if (lock.checking) Text("Verifying…", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
                Text("Forgot passcode", style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { flowError = null; mode = LockMode.FORGOT }.padding(horizontal = 12.dp, vertical = 12.dp))
                Spacer(Modifier.height(8.dp))
                Text("Raad is offline and private. Your data stays on this device.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text("Built by Adnan Mohamud", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, fontWeight = FontWeight.SemiBold), color = c.accentText, textAlign = TextAlign.Center)
            }
            LockMode.FORGOT -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { AkIconButton("arrow-left", "Back to passcode", { mode = LockMode.PASSCODE; flowError = null }); Spacer(Modifier.width(4.dp)); Text("Forgot passcode", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = c.text) }
                Spacer(Modifier.height(18.dp))
                AkCard { Text("There is no online reset", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(8.dp)); Text("Raad cannot see or recover your passcode. Your data is encrypted on this device and only your recovery key or an encrypted .akos backup can restore access.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) }
                Spacer(Modifier.height(16.dp))
                if (lock.recoveryPresent) { AkButton("Use recovery key", { flowError = null; mode = LockMode.RECOVERY_KEY }, icon = "key-round", modifier = Modifier.fillMaxWidth()) ; Spacer(Modifier.height(10.dp)) }
                else Text("No recovery key is stored on this device. If you saved one elsewhere, it cannot be used because no recovery envelope was created.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                Spacer(Modifier.height(8.dp))
                Text("Restore an encrypted backup", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text, modifier = Modifier.padding(top = 10.dp))
                Text("If you have an encrypted backup, starting fresh lets you set up Raad and restore it from Settings → Backup & storage. The old encrypted database is preserved until you choose to erase it; without the recovery key or backup, it is unreadable.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(18.dp))
                AkButton("Start fresh…", { flowError = "fresh"; mode = LockMode.FORGOT }, variant = "secondary", icon = "trash-2", modifier = Modifier.fillMaxWidth())
                if (flowError == "fresh") {
                    Spacer(Modifier.height(14.dp))
                    StartFreshPanel(vm, onCancel = { flowError = null })
                }
            }
            LockMode.RECOVERY_KEY -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { AkIconButton("arrow-left", "Back", { mode = LockMode.FORGOT; flowError = null }); Spacer(Modifier.width(4.dp)); Text("Enter recovery key", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = c.text) }
                Spacer(Modifier.height(14.dp))
                Text("Type the 14 groups of four characters, separated by dashes or spaces. The recovery key is not stored on this device.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                Spacer(Modifier.height(16.dp))
                AkTextField(recoveryKey, { recoveryKey = it.uppercase() }, label = "Recovery key", placeholder = "XXXX-XXXX-XXXX-…", singleLine = false, maxLines = 4, isError = flowError != null, supportingText = flowError)
                Spacer(Modifier.height(16.dp))
                AkButton("Continue", {
                    if (!vm.isValidRecoveryKey(recoveryKey)) flowError = "The recovery key format or checksum is not valid." else { flowError = null; mode = LockMode.RECOVERY_PIN; stepPin = ""; newPin = ""; confirmPin = "" }
                }, icon = "arrow-right", modifier = Modifier.fillMaxWidth(), enabled = recoveryKey.isNotBlank())
            }
            LockMode.RECOVERY_PIN -> RecoveryPinStep(stepPin, newPin, { stepPin = it }, {
                if (SecurityManager.isWeakPasscode(it)) { flowError = "Avoid repeated digits, 12345678 and 87654321."; stepPin = "" } else { newPin = it; stepPin = ""; flowError = null; mode = LockMode.RECOVERY_CONFIRM }
            }, flowError, onBack = { mode = LockMode.RECOVERY_KEY; flowError = null; stepPin = "" }, title = "Set a new passcode", subtitle = "Choose a new eight-digit passcode for this device.")
            LockMode.RECOVERY_CONFIRM -> {
                val mismatch = confirmPin.length == 8 && confirmPin != newPin
                LaunchedEffect(confirmPin) {
                    if (confirmPin.length == 8) {
                        if (confirmPin == newPin) { busy = true; delay(120); val err = vm.recoverWithKey(recoveryKey, newPin); busy = false; if (err != null) { flowError = err; confirmPin = ""; mode = LockMode.RECOVERY_PIN; stepPin = "" } }
                        else { flowError = "The passcodes did not match. Try again."; confirmPin = "" }
                    }
                }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PasscodeEntry(confirmPin, { confirmPin = it }, title = "Confirm new passcode", subtitle = "Enter the same eight digits again.", error = mismatch || flowError != null, errorMessage = flowError ?: if (mismatch) "The passcodes do not match." else null, onComplete = {})
                    if (busy) { Spacer(Modifier.height(14.dp)); Text("Restoring access…", color = c.text2) }
                    Spacer(Modifier.height(10.dp)); AkButton("Start over", { mode = LockMode.RECOVERY_PIN; stepPin = ""; confirmPin = ""; flowError = null }, variant = "tertiary")
                }
            }
        }
    }
}

@Composable
private fun RecoveryPinStep(pin: String, _unused: String, onChange: (String) -> Unit, onComplete: (String) -> Unit, error: String?, onBack: () -> Unit, title: String, subtitle: String) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PasscodeEntry(pin, onChange, title = title, subtitle = subtitle, error = error != null, errorMessage = error, onComplete = onComplete)
        Spacer(Modifier.height(12.dp)); AkButton("Back", onBack, variant = "tertiary", small = true)
    }
}

@Composable
private fun StartFreshPanel(vm: AppViewModel, onCancel: () -> Unit) {
    val c = LocalAk.current.colors
    var typed by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface2).padding(16.dp)) {
        Text("Start fresh", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
        Spacer(Modifier.height(6.dp))
        Text("This permanently removes the encrypted database, attachments, key files and preferences from Raad. Exported backups are not affected. This cannot be undone.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
        Spacer(Modifier.height(10.dp))
        AkTextField(typed, { typed = it }, label = "Type ERASE to confirm", singleLine = true)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { AkButton("Start fresh", { vm.startFresh() }, variant = "destructive", enabled = typed.trim() == "ERASE", small = true); AkButton("Cancel", onCancel, variant = "tertiary", small = true) }
    }
}

private fun formatLockout(ms: Long): String { val s = (ms + 999) / 1000; return "%d:%02d".format(s / 60, s % 60) }

// ================= Onboarding =================
@Composable
fun OnboardingScreen(vm: AppViewModel) {
    val p = LocalAk.current; val c = p.colors
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    val uiLanguage by vm.previewLanguage.collectAsState()
    var theme by remember { mutableStateOf(vm.previewTheme.value) }
    var accent by remember { mutableStateOf(vm.previewAccent.value) }
    // App Lock is optional. The passcode and recovery-key flow only runs when the user turns it on.
    var appLock by remember { mutableStateOf(false) }
    var passcode by remember { mutableStateOf<String?>(null) }
    var secStage by remember { mutableStateOf("intro") } // intro, set, confirm, recovery, recoveryConfirm, done
    var entry by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf("") }
    var secError by remember { mutableStateOf<String?>(null) }
    var recoveryKey by remember { mutableStateOf<String?>(null) }
    var recoveryInputs by remember { mutableStateOf(listOf("", "", "")) }
    var recoveryQuiz by remember { mutableStateOf(listOf(0, 5, 11)) }
    var quizError by remember { mutableStateOf<String?>(null) }
    var cityQuery by remember { mutableStateOf("") }
    var selectedCity by remember { mutableStateOf(Content.CITIES.first()) }
    var method by remember { mutableStateOf("MWL") }
    var manualLat by remember { mutableStateOf("") }
    var manualLng by remember { mutableStateOf("") }
    var manualTz by remember { mutableStateOf("Africa/Nairobi") }
    var useManual by remember { mutableStateOf(false) }
    var alertsEnabled by remember { mutableStateOf(false) }
    var preciseAlerts by remember { mutableStateOf(true) }
    var journalReminder by remember { mutableStateOf(false) }
    var journalTime by remember { mutableStateOf("21:00") }
    var name by remember { mutableStateOf("") }
    var backupDays by remember { mutableIntStateOf(30) }
    var busy by remember { mutableStateOf(false) }
    var finishError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val totalSteps = 10
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val saveKeyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri -> vm.cancelExpectedExternalAction(); if (uri != null) recoveryKey?.let { vm.security.saveTextToUri(uri, "Raad recovery key\n\n$it\n\nKeep this key private. Anyone with this key and access to your device's Raad data may be able to decrypt it. Raad does not store this key.") } }
    fun go(next: Int) { secError = null; step = next.coerceIn(0, totalSteps - 1) }
    fun chooseTheme(t: String) { theme = t; vm.previewTheme(t, accent) }
    fun chooseAccent(a: String) { accent = a; vm.previewTheme(theme, a) }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Wordmark(compact = true, modifier = Modifier.weight(1f))
                Text("${step + 1} / $totalSteps", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text2)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until totalSteps).forEach { i -> Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50)).background(if (i <= step) c.accent else c.divider)) }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp)) {
                when (step) {
                    0 -> LanguageStep(uiLanguage, { vm.chooseLanguage(it) })
                    1 -> WelcomeStep()
                    2 -> PersonalisationStep(theme, accent, ::chooseTheme, ::chooseAccent)
                    3 -> PrivacyStep()
                    4 -> ModulesStep()
                    5 -> SecurityStep(
                        appLock, { appLock = it; if (!it) { secStage = "done"; passcode = null; recoveryKey = null } else if (secStage == "done" || secStage == "intro") { secStage = "intro"; passcode = null; recoveryKey = null } },
                        secStage, entry, firstPin, secError, recoveryKey, recoveryInputs, recoveryQuiz, quizError,
                        onStartSet = { entry = ""; secError = null; secStage = "set" },
                        onEntryChange = { s -> entry = s; if (secError != null) secError = null },
                        onSetComplete = { pin ->
                            if (SecurityManager.isWeakPasscode(pin)) { secError = "Choose a less predictable passcode. Avoid repeated digits, 12345678 and 87654321."; entry = "" }
                            else { firstPin = pin; entry = ""; secError = null; secStage = "confirm" }
                        },
                        onConfirmComplete = { pin ->
                            if (pin != firstPin) { secError = "The passcodes did not match. Set your passcode again."; entry = ""; secStage = "set"; firstPin = "" }
                            else { passcode = pin; entry = ""; secError = null; val key = vm.generateRecoveryKeyPreview(); recoveryKey = key; recoveryQuiz = listOf(1, 6, 11); recoveryInputs = listOf("", "", ""); secStage = "recovery" }
                        },
                        onSaveKey = { recoveryKey?.let { vm.expectExternalAction(); saveKeyLauncher.launch("AKOS_Recovery_Key.txt") } },
                        onRecoveryContinue = { quizError = null; secStage = "recoveryConfirm" },
                        onRecoveryInput = { i, v -> recoveryInputs = recoveryInputs.toMutableList().also { it[i] = v.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(4) }; quizError = null },
                        onConfirmRecovery = {
                            val groups = recoveryKey?.split("-") ?: emptyList()
                            if (recoveryQuiz.indices.all { recoveryInputs[it].length == 4 && recoveryInputs[it] == groups.getOrNull(recoveryQuiz[it]) }) { secStage = "done"; quizError = null; entry = "" }
                            else { quizError = "One or more groups do not match. Check your saved key and try again, or skip for now." }
                        },
                        onSkipRecovery = { secStage = "done"; quizError = null; entry = "" },
                        onBackToSet = { secStage = "set"; entry = ""; firstPin = ""; secError = null },
                        onBackToRecovery = { secStage = "recovery"; quizError = null },
                    )
                    6 -> PrayerSetupStep(cityQuery, { cityQuery = it }, selectedCity, { selectedCity = it; useManual = false }, useManual, { useManual = it }, method, { method = it }, manualLat, { manualLat = it }, manualLng, { manualLng = it }, manualTz, { manualTz = it })
                    7 -> NotificationsStep(alertsEnabled, { alertsEnabled = it; if (it && Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) }, preciseAlerts, { preciseAlerts = it }, journalReminder, { journalReminder = it }, journalTime, { journalTime = it })
                    8 -> PersonalStep(name, { name = it.take(40) }, journalReminder, { journalReminder = it }, journalTime, { journalTime = it })
                    else -> BackupStep(backupDays, { backupDays = it })
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > 0) AkButton("Back", {
                    if (step == 5 && appLock && secStage != "intro" && secStage != "done") {
                        secError = null; entry = ""; firstPin = ""
                        when (secStage) {
                            "confirm" -> secStage = "set"
                            "recovery" -> { secStage = "confirm"; recoveryKey = null }
                            "recoveryConfirm" -> secStage = "recovery"
                            else -> secStage = "intro"
                        }
                    } else go(step - 1)
                }, variant = "tertiary")
                Spacer(Modifier.weight(1f))
                if (step in listOf(6, 7, 8)) AkButton("Skip", { go(step + 1) }, variant = "tertiary")
                if (step < totalSteps - 1) {
                    val enabled = when (step) { 5 -> !appLock || secStage == "done" || secStage == "intro" ; else -> true }
                    AkButton(if (step == 5 && appLock && secStage == "intro") "Set up security" else "Continue", {
                        if (step == 5 && appLock && secStage == "intro") secStage = "set" else go(step + 1)
                    }, icon = "arrow-right", enabled = enabled)
                } else {
                    AkButton(if (busy) "Setting up…" else "Enter Raad", {
                        if (!busy) {
                            busy = true; finishError = null
                            scope.launch {
                                val settings = Settings(theme = theme, accent = accent, appLanguage = uiLanguage.code, appFont = "geist", preferredName = name.trim(), journalReminderEnabled = journalReminder, journalReminderTime = journalTime, backupReminderDays = backupDays, defaultEntryTypeId = "type_daily")
                                val err = vm.completeOnboarding(settings, if (appLock) passcode else null, appLock, if (appLock) recoveryKey else null)
                                if (err != null) { finishError = err; busy = false; return@launch }
                                runCatching {
                                    val repo = vm.repo
                                    if (useManual) {
                                        val lat = manualLat.toDoubleOrNull(); val lng = manualLng.toDoubleOrNull()
                                        if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) repo.saveLocation(LocationProfile(com.adnan.akos.core.D.uuid(), "Manual location", "MANUAL", lat, lng, 0.0, manualTz.ifBlank { "UTC" }, true), true)
                                    } else if (selectedCity.name != "Nairobi") {
                                        repo.saveLocation(repo.cityProfile(selectedCity).copy(isActive = true), true)
                                    }
                                    repo.savePrayerConfig(PrayerConfig(methodId = method, preciseAlerts = preciseAlerts))
                                    if (alertsEnabled) repo.prayerConfigs().forEach { repo.savePrayerNotificationConfig(it.copy(atTime = true, preEnabled = true, preMinutes = 15)) }
                                    if (journalReminder) repo.setSimpleReminder("JOURNAL_DAILY", null, journalTime, "journal_reminders")
                                }
                                vm.refreshAndSchedule(); busy = false
                            }
                        }
                    }, icon = "check")
                }
            }
            if (finishError != null) Text(finishError!!, color = c.error, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }
    }
}

@Composable private fun StepTitle(kicker: String, title: String, body: String? = null) {
    val c = LocalAk.current.colors
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Spacer(Modifier.height(6.dp))
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text, modifier = Modifier.semantics { heading() })
        if (body != null) { Spacer(Modifier.height(8.dp)); Text(body, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text2) }
    }
}

@Composable private fun LanguageStep(current: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    val c = LocalAk.current.colors
    StepTitle("Language", "Choose your language.", "Pick the language Raad uses for its screens. You can change it at any time in Settings → Appearance.")
    AppLanguage.entries.forEach { lang ->
        val selected = current == lang
        AkCard(
            Modifier.fillMaxWidth().padding(bottom = 10.dp),
            onClick = { onSelect(lang) },
            containerColor = if (selected) c.accentSoft else c.surface,
            borderColor = if (selected) c.accentGraphic else c.divider,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(lang.nativeName, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = if (selected) c.accentText else c.text)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (lang == AppLanguage.ENGLISH) "English" else "Somali",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2,
                    )
                }
                if (selected) AkIcon("circle-check", null, c.accentGraphic, 22.dp)
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Text(
        "AF-Soomaali · English",
        style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = c.text2,
    )
}

@Composable private fun WelcomeStep() {
    val c = LocalAk.current.colors
    Spacer(Modifier.height(18.dp))
    Image(painter = painterResource(R.drawable.raad_mark), contentDescription = "Raad logo", modifier = Modifier.size(64.dp))
    Spacer(Modifier.height(22.dp))
    Text("Your life. Your space. Your OS.", style = androidx.compose.material3.MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, lineHeight = 39.sp), color = c.text)
    Spacer(Modifier.height(14.dp))
    Text("A private, offline home for your mind, spirit, ambition and growth. Everything you write and record stays on this device.", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text2)
    Spacer(Modifier.height(26.dp))
    listOf("notebook-pen" to "The mind, journal, poetry, ideas and fragments", "sunrise" to "The spirit, prayer tracking, times and consistency", "target" to "The ambition, tasks, projects, habits, routines, goals", "trending-up" to "The growth, heatmap, streaks, achievements and reviews").forEach { (icon, text) ->
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(38.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(icon, null, c.accentText, 19.dp) }; Spacer(Modifier.width(12.dp)); Text(text, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text) }
    }
    Spacer(Modifier.height(14.dp))
    Text("There is no account, no cloud, no ads and no telemetry. The app does not even request the INTERNET permission.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
    Spacer(Modifier.height(18.dp))
    Text("Built by Adnan Mohamud", style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily, fontWeight = FontWeight.SemiBold), color = c.accentText)
}

@Composable private fun PersonalisationStep(theme: String, accent: String, onTheme: (String) -> Unit, onAccent: (String) -> Unit) {
    val p = LocalAk.current; val c = p.colors
    StepTitle("Personalisation", "Make Raad yours.", "Pick a reading atmosphere. You can change this any time in Settings → Appearance.")
    Text("Theme", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (k, label) ->
            val sel = theme == k
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (sel) c.accentSoft else c.surface).border(1.5.dp, if (sel) c.accentGraphic else c.divider, RoundedCornerShape(14.dp)).clickable { onTheme(k) }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AkIcon(when (k) { "light" -> "sun"; "dark" -> "moon"; else -> "smartphone" }, null, if (sel) c.accentText else c.text2, 22.dp)
                Spacer(Modifier.height(6.dp)); Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = if (sel) c.accentText else c.text)
            }
        }
    }
    Spacer(Modifier.height(24.dp))
    Text("Accent", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
    Text("Five earth tones. Colour never carries meaning alone.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ACCENTS.forEach { a ->
            val fill = if (p.isDark) a.darkFill else a.lightFill; val sel = accent == a.key
            Column(Modifier.width(88.dp).clip(RoundedCornerShape(14.dp)).background(if (sel) c.accentSoft else c.surface).border(1.5.dp, if (sel) c.accentGraphic else c.divider, RoundedCornerShape(14.dp)).clickable { onAccent(a.key) }.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(9.dp)).background(fill), contentAlignment = Alignment.Center) { if (sel) AkIcon("check", null, if (a.key == "orange") Color(0xFF242321) else if (p.isDark) Color(0xFF171716) else Color(0xFFFAF7F1), 20.dp) }
                Spacer(Modifier.height(6.dp)); Text(a.label, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = if (sel) c.accentText else c.text2, textAlign = TextAlign.Center)
            }
        }
    }
    Spacer(Modifier.height(24.dp))
    AkCard { Text("Calm layout, clear type", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text); Spacer(Modifier.height(6.dp)); Text("Geist sets the headings and interface text, IBM Plex Mono handles numbers, and Arabic script is supported. Every font is bundled locally, so nothing is downloaded.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) }
}

@Composable private fun PrivacyStep() {
    val c = LocalAk.current.colors
    StepTitle("Privacy and local storage", "Your data never leaves this phone.", "Raad is local-only by design. There is no account to create and no server to trust.")
    listOf("hard-drive" to "Your journal, tasks, prayer records, reviews, settings and encrypted attachments live in app-private storage, protected by an encrypted database.", "wifi-off" to "Raad never connects to the internet, sends analytics, shows ads, loads remote images or uses remote AI. The INTERNET permission is not requested at all.", "lock-keyhole" to "The database key is wrapped by your passcode and Android Keystore, and each attachment is encrypted on its own.", "share" to "Data leaves the device only when you export, back up or share it yourself. Encrypted .akos backups are safer than plaintext exports.").forEach { (icon, text) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) { Box(Modifier.padding(top = 2.dp).size(36.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(icon, null, c.accentText, 18.dp) }; Spacer(Modifier.width(12.dp)); Text(text, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = c.text) }
    }
    Spacer(Modifier.height(14.dp))
    AkCard(containerColor = c.surface2) { Text("A calm limit", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(5.dp)); Text("Private entries are hidden behind re-authentication, not a separate vault. They live in the same encrypted database. Raad is a personal record-keeping tool, not a religious authority or medical service.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) }
}

@Composable private fun ModulesStep() {
    val c = LocalAk.current.colors
    StepTitle("Modules", "One app, four connected areas.", "Each module has a clear job. Progress is woven through all of them using only what you actually record.")
    listOf(Triple("notebook-pen", "Journal", "Entries, poems, ideas, fragments, collections, tags, moods, templates, prompts and private entries."), Triple("sunrise", "Spiritual", "Five obligatory prayers, Sunnah and voluntary prayers, Jumu'ah, calculated prayer times, Qada and history."), Triple("target", "Tasks", "Tasks, projects, habits, routines with persistent sessions, goals and a shared calendar."), Triple("trending-up", "Progress", "Contribution heatmap, separate streaks, local achievements, personal records and written reviews.")).forEach { (icon, title, body) ->
        AkCard(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Row(verticalAlignment = Alignment.Top) { Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(icon, null, c.accentText, 21.dp) }; Spacer(Modifier.width(12.dp)); Column { Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text); Spacer(Modifier.height(3.dp)); Text(body, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) } } }
    }
    Spacer(Modifier.height(10.dp))
    Text("Explicitly not included: Qur'an tracker, dhikr counter, fasting tracker, charity ledger, reading room, cloud sync, voice recording or any remote AI.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
}

@Composable
private fun SecurityStep(
    appLock: Boolean, onAppLock: (Boolean) -> Unit, secStage: String, entry: String, firstPin: String, secError: String?, recoveryKey: String?, recoveryInputs: List<String>, quiz: List<Int>, quizError: String?,
    onStartSet: () -> Unit, onEntryChange: (String) -> Unit, onSetComplete: (String) -> Unit, onConfirmComplete: (String) -> Unit, onSaveKey: () -> Unit,
    onRecoveryContinue: () -> Unit, onRecoveryInput: (Int, String) -> Unit, onConfirmRecovery: () -> Unit, onSkipRecovery: () -> Unit, onBackToSet: () -> Unit, onBackToRecovery: () -> Unit,
) {
    val c = LocalAk.current.colors
    when {
        !appLock || secStage == "intro" || secStage == "done" -> {
            StepTitle("Security", "A lock that stays offline.", "An eight-digit passcode protects the database key together with Android Keystore. It is optional but strongly recommended.")
            AkCard { AkSwitchRow("Enable App Lock", "Ask for your passcode when Raad opens. Recommended.", appLock, onAppLock) }
            Spacer(Modifier.height(12.dp))
            if (!appLock) {
                AkCard(containerColor = c.surface2) { Text("Without App Lock", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(5.dp)); Text("Database encryption protects files at rest, but anyone using your unlocked phone can open Raad. Private entries then only hide until you tap Reveal.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) }
            } else if (secStage == "done") {
                AkCard(containerColor = c.surface2) { Row(verticalAlignment = Alignment.CenterVertically) { AkIcon("shield-check", null, c.success, 22.dp); Spacer(Modifier.width(8.dp)); Column { Text("Security is set up", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Text(if (recoveryKey != null) "Passcode and recovery key are ready. Keep your recovery key somewhere safe." else "Passcode is set. You skipped the recovery key; you can generate one later in Settings → Security.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) } } }
                Spacer(Modifier.height(10.dp)); AkButton("Change passcode", onStartSet, variant = "secondary", icon = "pencil", small = true)
            }
            Spacer(Modifier.height(16.dp))
            listOf("lock-keyhole" to "Eight digits, no trivial repeats. Your passcode is never stored; it is part of the encryption key derivation.", "fingerprint" to "Biometric unlock is optional and uses a separate authentication-bound Keystore key. It can be enabled after setup.", "key-round" to "Recovery key: 256 random bits shown once. It is the only offline way to regain access if you forget your passcode.", "archive-restore" to "Encrypted backups matter: a password-protected .akos backup lets you move to a new phone. Raad cannot recover a lost passcode or key by itself.").forEach { (icon, text) -> Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) { AkIcon(icon, null, c.accentText, 18.dp, Modifier.padding(top = 2.dp)); Spacer(Modifier.width(10.dp)); Text(text, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) } }
        }
        secStage == "set" -> {
            StepTitle("Security · Passcode", "Choose your 8-digit passcode.", "Avoid 00000000, 11111111, 12345678, 87654321 and simple repeated digits. Leading zeros are allowed.")
            PasscodeEntry(entry, onEntryChange, title = "Set passcode", subtitle = "Tap the keypad; validation happens after the eighth digit.", error = secError != null, errorMessage = secError, onComplete = onSetComplete)
            Spacer(Modifier.height(10.dp)); AkButton("Cancel", onBackToSet, variant = "tertiary", small = true)
        }
        secStage == "confirm" -> {
            StepTitle("Security · Confirm", "Enter the same passcode again.", "This confirms you know the eight digits before the key envelope is created.")
            PasscodeEntry(entry, onEntryChange, title = "Confirm passcode", subtitle = "Enter the eight digits a second time.", error = secError != null, errorMessage = secError, onComplete = onConfirmComplete)
        }
        secStage == "recovery" -> {
            StepTitle("Security · Recovery key", "Save your recovery key now.", "This key is shown once and is never stored on the device. Anyone who has it and access to your data can decrypt it, so keep it private.")
            val groups = recoveryKey?.split("-") ?: emptyList()
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.divider, RoundedCornerShape(16.dp)).padding(14.dp)) {
                groups.chunked(4).forEach { row -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { g -> Text(g, modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(c.surface2).padding(vertical = 8.dp), style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily, letterSpacing = 1.2.sp), color = c.text, textAlign = TextAlign.Center) } } }
                Spacer(Modifier.height(6.dp)); Text("14 groups · 4 characters each · last group is a checksum", style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily), color = c.text2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(12.dp))
            Text("Write it on paper or save it to a file you control. Copy is disabled by default. If you lose this key and forget your passcode, your encrypted data cannot be recovered.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { AkButton("Save to file", onSaveKey, variant = "secondary", icon = "download", small = true); AkButton("I have saved it", onRecoveryContinue, icon = "arrow-right", small = true) }
        }
        secStage == "recoveryConfirm" -> {
            StepTitle("Security · Confirm recovery key", "Confirm three groups.", "Type the requested groups from your recovery key to show you saved it correctly.")
            val groups = recoveryKey?.split("-") ?: emptyList()
            quiz.forEachIndexed { idx, groupIndex ->
                AkTextField(recoveryInputs.getOrElse(idx) { "" }, { onRecoveryInput(idx, it) }, label = "Group ${groupIndex + 1} of 14", placeholder = "4 characters", singleLine = true)
                Spacer(Modifier.height(8.dp))
            }
            if (quizError != null) { Text(quizError, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.error); Spacer(Modifier.height(8.dp)) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { AkButton("Confirm", onConfirmRecovery, icon = "check"); AkButton("Skip for now", onSkipRecovery, variant = "tertiary") }
            Spacer(Modifier.height(10.dp))
            Text("Skipping is allowed. Raad will gently remind you at the first backup reminder; you can generate a key later in Settings → Security.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
            Spacer(Modifier.height(8.dp)); AkButton("Back to recovery key", onBackToRecovery, variant = "tertiary", small = true)
        }
    }
}

@Composable
private fun PrayerSetupStep(cityQuery: String, onQuery: (String) -> Unit, selected: com.adnan.akos.core.City, onSelect: (com.adnan.akos.core.City) -> Unit, useManual: Boolean, onUseManual: (Boolean) -> Unit, method: String, onMethod: (String) -> Unit, lat: String, onLat: (String) -> Unit, lng: String, onLng: (String) -> Unit, tz: String, onTz: (String) -> Unit) {
    val c = LocalAk.current.colors
    StepTitle("Prayer setup (optional)", "Set your place and method.", "Prayer times are calculated entirely on this device from your chosen city and method. No location permission is required.")
    AkSwitchRow("Enter coordinates manually", "Use latitude, longitude and a time zone instead of the city list.", useManual, onUseManual)
    Spacer(Modifier.height(6.dp))
    if (!useManual) {
        AkTextField(cityQuery, onQuery, label = "Search offline city list", placeholder = "Nairobi, London, Dubai…", leadingIcon = "search", singleLine = true)
        Spacer(Modifier.height(8.dp))
        val matches = if (cityQuery.isBlank()) Content.CITIES.take(4) else Content.CITIES.filter { it.name.contains(cityQuery.trim(), true) || it.country.contains(cityQuery.trim(), true) }.take(8)
        matches.forEach { city ->
            val sel = city.name == selected.name
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp)).background(if (sel) c.accentSoft else c.surface).border(1.dp, if (sel) c.accentGraphic else c.divider, RoundedCornerShape(10.dp)).clickable { onSelect(city) }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                AkIcon("map-pin", null, if (sel) c.accentText else c.text2, 18.dp); Spacer(Modifier.width(8.dp)); Column(Modifier.weight(1f)) { Text(city.name, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = c.text); Text("${city.country} · ${city.tz} · ${city.lat}, ${city.lng}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }; if (sel) AkIcon("check", null, c.accentText, 18.dp)
            }
        }
        if (matches.isEmpty()) Text("No bundled city matched. Try a nearby city or enter coordinates manually.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
        Spacer(Modifier.height(6.dp)); Text("Selected: ${selected.name}, ${selected.country} · ${selected.tz}", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = c.accentText)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AkTextField(lat, onLat, Modifier.weight(1f), label = "Latitude", placeholder = "-1.2864", keyboardType = KeyboardType.Decimal); AkTextField(lng, onLng, Modifier.weight(1f), label = "Longitude", placeholder = "36.8172", keyboardType = KeyboardType.Decimal) }
        Spacer(Modifier.height(8.dp)); AkTextField(tz, onTz, label = "IANA time zone", placeholder = "Africa/Nairobi", singleLine = true)
        Spacer(Modifier.height(6.dp)); Text("Coordinates are validated: latitude -90 to 90, longitude -180 to 180. No network lookup or reverse geocoding is used.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
    }
    Spacer(Modifier.height(16.dp))
    Text("Calculation method", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
    Spacer(Modifier.height(6.dp))
    FlowChips(AdhanPrayerEngine.METHODS.map { it.second }, modifier = Modifier.heightIn(max = 400.dp)) { }
    Spacer(Modifier.height(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { AdhanPrayerEngine.METHODS.forEach { (id, label) -> AkChip(label, selected = method == id, onClick = { onMethod(id) }) } }
    Spacer(Modifier.height(10.dp))
    AkCard(containerColor = c.surface2) { Text("Disclaimer", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(4.dp)); Text("Prayer times are calculated estimates based on your selected method and location. Local mosque and authority timetables may differ; confirm locally.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) }
    Spacer(Modifier.height(8.dp)); Text("Reminder: prayer tracking records your own declarations. Unrecorded is never treated as missed, and Raad does not issue religious rulings.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
}

@Composable
private fun NotificationsStep(alertsEnabled: Boolean, onAlerts: (Boolean) -> Unit, precise: Boolean, onPrecise: (Boolean) -> Unit, journal: Boolean, onJournal: (Boolean) -> Unit, journalTime: String, onJournalTime: (String) -> Unit) {
    val c = LocalAk.current.colors
    StepTitle("Notifications (optional)", "Gentle local reminders, never guilt.", "Notifications are created on this device. Android may delay alerts because of battery optimisation; Raad cannot guarantee exact delivery.")
    AkCard { AkSwitchRow("Prayer alerts", "At-time and 15-minute pre-prayer alerts for the five prayers. No adhan audio.", alertsEnabled, onAlerts) }
    Spacer(Modifier.height(8.dp))
    AkCard { AkSwitchRow("Precise prayer alerts", "Uses exact alarms when Android allows it. If access is unavailable, alerts fall back to inexact alarms and may arrive a few minutes late.", precise, onPrecise, enabled = alertsEnabled) }
    Spacer(Modifier.height(8.dp))
    AkCard { AkSwitchRow("Daily journal reminder", "A quiet reminder at your chosen time. Skipped on days you have already written.", journal, onJournal); if (journal) { Spacer(Modifier.height(6.dp)); AkTextField(journalTime, onJournalTime, label = "Reminder time (24h)", placeholder = "21:00", singleLine = true) } }
    Spacer(Modifier.height(12.dp))
    Text("Android 13 and later ask for notification permission. If you skip or deny it, Raad keeps working and you can enable it later in Settings → Notifications. Notifications never record a prayer, and dismissing one never cancels a task or habit.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2)
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) { AkIcon("bell-ring", null, c.accentText, 18.dp); Spacer(Modifier.width(8.dp)); Text("Quiet hours are off by default and can be configured in Settings.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2) }
}

@Composable
private fun PersonalStep(name: String, onName: (String) -> Unit, journal: Boolean, onJournal: (Boolean) -> Unit, journalTime: String, onJournalTime: (String) -> Unit) {
    val c = LocalAk.current.colors
    StepTitle("Personal setup (optional)", "A small personal touch.", "Everything here can be skipped and changed later. Raad never infers how you feel.")
    AkTextField(name, onName, label = "Preferred name (optional)", placeholder = "How should the greeting address you?", singleLine = true, supportingText = "${name.length}/40 characters")
    Spacer(Modifier.height(12.dp))
    AkCard { AkSwitchRow("Daily journal reminder", "Skipped automatically if you have written an entry or fragment that day.", journal, onJournal); if (journal) { Spacer(Modifier.height(6.dp)); AkTextField(journalTime, onJournalTime, label = "Reminder time (24h)", placeholder = "21:00", singleLine = true) } }
    Spacer(Modifier.height(12.dp))
    Text("Raad ships with 60 original writing prompts, 8 templates and a local library of short reflections shown at most once a day. You can disable motivational messages in Settings.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
}

@Composable
private fun BackupStep(days: Int, onDays: (Int) -> Unit) {
    val c = LocalAk.current.colors
    StepTitle("Encrypted backups", "Prepare for the day you change phones.", "An encrypted .akos backup is the full-fidelity way to move Raad. It contains your database and attachments, protected by a separate backup password.")
    listOf("lock-keyhole" to "Create: Settings → Backup & storage → Create encrypted backup. Choose a passphrase of four random words or more. It must be at least 12 characters and rated Strong; it is never stored and cannot be recovered.", "shield-check" to "Verify: after writing, Raad reopens the file and verifies its header, authentication and payload. Only then is the backup marked verified.", "archive-restore" to "Restore or merge: on this phone or a new one, pick the .akos file, enter the backup password, review the summary and choose Replace or Merge. A failed import leaves current data untouched.", "download" to "Plaintext exports (JSON, CSV, Markdown) are readable by anyone. Raad warns you on every export and offers encrypted backup as the recommended option.").forEach { (icon, text) -> Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) { Box(Modifier.size(34.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(icon, null, c.accentText, 17.dp) }; Spacer(Modifier.width(10.dp)); Text(text, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text) } }
    Spacer(Modifier.height(12.dp))
    Text("Backup reminder", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text)
    Spacer(Modifier.height(6.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(7 to "Every 7 days", 30 to "Every 30 days", 60 to "Every 60 days", 90 to "Every 90 days", 0 to "Off").forEach { (d, label) -> AkChip(label, selected = days == d, onClick = { onDays(d) }) } }
    Spacer(Modifier.height(12.dp))
    AkCard(containerColor = c.surface2) { Text("Before you begin", style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = c.text); Spacer(Modifier.height(5.dp)); Text("Raad cannot recover a forgotten passcode or lost recovery key without your recovery key or a backup. Android device-level backup is disabled for Raad; the supported path is an encrypted .akos file that you keep.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2) }
}
