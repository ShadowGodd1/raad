package com.adnan.akos.core

import android.app.Application
import android.os.SystemClock
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.adnan.akos.WidgetUpdater
import com.adnan.akos.ui.PendingNav
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit

enum class Stage { LOADING, ONBOARDING, LOCKED, READY }

data class TravelPrompt(val deviceZone: String, val profileId: String, val profileName: String, val profileZone: String)

data class LockState(
    val message: String? = null, val error: Boolean = false, val attempts: Int = 0, val lockoutMs: Long = 0L,
    val biometricAvailable: Boolean = false, val biometricEnabled: Boolean = false, val recoveryPresent: Boolean = false,
    val keystoreInvalid: Boolean = false, val integrityOk: Boolean = true, val keyLevel: String = "TEE", val checking: Boolean = false,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val security = SecurityManager(app)
    val scheduler = NotificationScheduler(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val stage = MutableStateFlow(Stage.LOADING)
    val settings = MutableStateFlow(Settings())
    val version = MutableStateFlow(0)
    val lock = MutableStateFlow(LockState())
    val privateUnlockedUntil = MutableStateFlow(0L)
    val privateRevealWithoutAuth = MutableStateFlow(false)
    val toast = MutableStateFlow<String?>(null)
    val travelPrompt = MutableStateFlow<TravelPrompt?>(null)
    // Initialised in init{} from the DataStore-backed AppPrefs so the first frame sees the saved values.
    val previewTheme: MutableStateFlow<String>
    val previewAccent: MutableStateFlow<String>
    val previewLanguage: MutableStateFlow<AppLanguage>

    lateinit var repo: Repository
        private set
    private var currentDek: ByteArray? = null
    private var backgroundAtElapsed: Long? = null
    private var expectExternalCount = 0
    private var privateTimer: Job? = null
    private var lockoutTimer: Job? = null
    private var scheduleJob: Job? = null

    init {
        // One-time synchronous read of the tiny local DataStore file so previewTheme/previewAccent are
        // ready before the first frame. DataStore performs the actual file I/O on its own dispatcher.
        val uiPrefs = runCatching { runBlocking { AppPrefs.load(app) } }.getOrDefault(UiPrefs())
        previewTheme = MutableStateFlow(uiPrefs.theme)
        previewAccent = MutableStateFlow(uiPrefs.accent)
        previewLanguage = MutableStateFlow(AppLanguage.from(uiPrefs.language))
        L10n.setLanguage(AppLanguage.from(uiPrefs.language))
        NotificationHelper.createChannels(app)
        scheduleDailyMaintenance()
        boot()
    }

    /**
     * Enqueues the unique daily device-protected maintenance worker. KEEP leaves an existing schedule
     * untouched across launches. The worker never opens the encrypted database because the DEK is not
     * available while locked; DB-dependent cleanup still runs on app open/unlock.
     */
    private fun scheduleDailyMaintenance() {
        runCatching {
            val request = PeriodicWorkRequestBuilder<MaintenanceWorker>(24, TimeUnit.HOURS, 6, TimeUnit.HOURS).build()
            WorkManager.getInstance(getApplication<Application>())
                .enqueueUniquePeriodicWork(MaintenanceWorker.UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }.onFailure { android.util.Log.w("AKOS", "Unable to schedule daily maintenance", it) }
    }

    /** Persists theme, accent and language to DataStore without blocking the caller; AppPrefs.save never throws. */
    private fun persistUiPrefs(theme: String, accent: String) {
        val app = getApplication<Application>()
        val language = previewLanguage.value.code
        scope.launch { AppPrefs.save(app, theme, accent, language) }
    }

    /** Updates the live language for non-composable call sites and the root composition. */
    private fun applyLanguage(code: String) {
        val lang = AppLanguage.from(code)
        L10n.setLanguage(lang)
        if (previewLanguage.value != lang) previewLanguage.value = lang
    }

    private fun boot() {
        val insp = security.inspect()
        if (!insp.hasBootstrap) {
            stage.value = Stage.ONBOARDING
            return
        }
        if (insp.keystoreInvalid || !insp.integrityOk) {
            lock.value = LockState(message = insp.lastError ?: "The security file could not be verified. Use your recovery key or restore a backup.", error = true, recoveryPresent = insp.recoveryPresent, keystoreInvalid = insp.keystoreInvalid, integrityOk = insp.integrityOk, keyLevel = insp.keySecurityLevel, biometricAvailable = security.biometricAvailable(), biometricEnabled = insp.biometricEnabled)
            stage.value = Stage.LOCKED
            return
        }
        if (insp.appLockEnabled) {
            lock.value = LockState(biometricAvailable = security.biometricAvailable(), biometricEnabled = insp.biometricEnabled, recoveryPresent = insp.recoveryPresent, attempts = insp.failedAttempts, lockoutMs = insp.lockoutRemainingMs, keyLevel = insp.keySecurityLevel, integrityOk = insp.integrityOk)
            if (insp.lockoutRemainingMs > 0) startLockoutTicker()
            stage.value = Stage.LOCKED
        } else {
            val dek = security.unlockWithoutAppLock()
            if (dek != null) {
                val ok = openRepo(dek)
                if (!ok) {
                    lock.value = LockState(message = "Android's local security key is unavailable. Restore an encrypted backup or start fresh.", error = true, keystoreInvalid = true)
                    stage.value = Stage.LOCKED
                }
            } else {
                lock.value = LockState(message = "Android's local security key is unavailable. Restore an encrypted backup or start fresh.", error = true, keystoreInvalid = true)
                stage.value = Stage.LOCKED
            }
        }
    }

    private fun openRepo(dek: ByteArray): Boolean {
        return try {
            val db = AKDatabase(getApplication(), dek.joinToString("") { "%02x".format(it) })
            val r = Repository(db, getApplication(), dek)
            r.seedIfNeeded()
            r.logDiagnostic("APP_OPEN", "lifecycle", "Database opened")
            repo = r; currentDek = dek
            var s = r.loadSettings()
            if (!s.onboardingComplete) { s = s.copy(onboardingComplete = true); r.saveSettings(s) }
            settings.value = s
            applyLanguage(s.appLanguage)
            persistUiPrefs(s.theme, s.accent)
            previewTheme.value = s.theme; previewAccent.value = s.accent
            drainPending()
            runCatching { r.purgeExpiredTrash() }
            stage.value = Stage.READY
            version.value++
            scheduleRebuild()
            bootstrapTimer()
            checkTravelZone()
            true
        } catch (e: NewerSchemaException) {
            lock.value = LockState(message = e.message, error = true)
            stage.value = Stage.LOCKED
            false
        } catch (e: Exception) {
            r_log("OPEN", "Unable to open database: ${e.javaClass.simpleName}")
            lock.value = LockState(message = "Raad could not open its encrypted database. Your data has not been changed. Try again, or restore an encrypted backup.", error = true)
            false
        }
    }

    private fun r_log(code: String, message: String) { try { if (::repo.isInitialized) repo.logDiagnostic(code, "lifecycle", message) } catch (_: Exception) {} }

    fun submitPasscode(pin: String) {
        if (pin.length != 8 || lock.value.lockoutMs > 0) return
        lock.value = lock.value.copy(message = null, error = false, checking = true)
        scope.launch(Dispatchers.Default) {
            val res = security.unlockWithPasscode(pin)
            launch(Dispatchers.Main.immediate) {
                when (res) {
                    is UnlockResult.Success -> { lock.value = lock.value.copy(checking = false, message = null, error = false); openRepo(res.dbKey); if (stage.value == Stage.LOCKED) lock.value = lock.value.copy(checking = false) }
                    is UnlockResult.WrongPasscode -> {
                        lock.value = lock.value.copy(checking = false, error = true, attempts = res.attempts, lockoutMs = res.lockoutRemainingMs, message = if (res.lockoutRemainingMs > 0) "Too many attempts. Try again when the timer ends." else "Incorrect passcode. ${remainingAttempts(res.attempts)}")
                        if (res.lockoutRemainingMs > 0) startLockoutTicker()
                    }
                    is UnlockResult.LockedOut -> { lock.value = lock.value.copy(checking = false, error = true, lockoutMs = res.remainingMs, message = "Too many attempts. Try again when the timer ends."); startLockoutTicker() }
                    is UnlockResult.KeystoreInvalid -> { lock.value = lock.value.copy(checking = false, error = true, keystoreInvalid = true, message = res.message) }
                    is UnlockResult.Error -> lock.value = lock.value.copy(checking = false, error = true, message = res.message)
                }
            }
        }
    }
    private fun remainingAttempts(attempts: Int): String = if (attempts < 5) "${5 - attempts} attempts remaining before a delay." else ""

    private fun startLockoutTicker() {
        lockoutTimer?.cancel()
        lockoutTimer = scope.launch {
            while (lock.value.lockoutMs > 0) {
                delay(1000); val rem = (lock.value.lockoutMs - 1000).coerceAtLeast(0)
                lock.value = lock.value.copy(lockoutMs = rem, message = if (rem > 0) "Too many attempts. Try again when the timer ends." else null, error = rem > 0)
            }
        }
    }

    fun unlockBiometric(activity: FragmentActivity) {
        if (lock.value.lockoutMs > 0) return
        security.unlockWithBiometric(activity) { dek ->
            if (dek != null) {
                scope.launch(Dispatchers.Main.immediate) {
                    if (openRepo(dek)) lock.value = lock.value.copy(message = null, error = false, keystoreInvalid = false)
                }
            } else {
                lock.value = lock.value.copy(biometricEnabled = security.biometricEnabled(), biometricAvailable = security.biometricAvailable(), message = "Biometric unlock was cancelled or is unavailable. Enter your passcode.", error = true)
            }
        }
    }

    /** Recovers access with a recovery key and sets a new passcode. Returns null on success or an error message. */
    fun recoverWithKey(recoveryKey: String, newPasscode: String): String? {
        if (!security.isValidRecoveryKey(recoveryKey)) return "That recovery key is not valid. Check the 14 groups and try again."
        if (!SecurityManager.passcodeValid(newPasscode)) return "Choose a different eight-digit passcode. Avoid repeated digits and simple sequences."
        val dek = security.recover(recoveryKey) ?: return "The recovery key did not match this device's data."
        if (!security.resetPasscodeWithRecovery(recoveryKey, newPasscode, dek)) return "Raad could not create the new passcode envelope."
        return if (openRepo(dek)) null else "Access was restored, but the database could not be opened."
    }

    fun startFresh() {
        try { if (::repo.isInitialized) repo.db.close() } catch (_: Exception) {}
        security.wipeEverything(); currentDek = null; privateUnlockedUntil.value = 0
        settings.value = Settings(); lock.value = LockState(); stage.value = Stage.ONBOARDING; previewTheme.value = UiPrefs.DEFAULT_THEME; previewAccent.value = UiPrefs.DEFAULT_ACCENT
        applyLanguage(AppLanguage.ENGLISH.code)
        // security.wipeEverything() only clears the legacy SharedPreferences file, so reset DataStore too.
        persistUiPrefs(UiPrefs.DEFAULT_THEME, UiPrefs.DEFAULT_ACCENT)
    }

    fun previewTheme(theme: String, accent: String) {
        previewTheme.value = theme; previewAccent.value = accent
        persistUiPrefs(theme, accent)
    }

    /** Language chosen during onboarding (before the encrypted database exists). Applies immediately. */
    fun chooseLanguage(lang: AppLanguage) {
        applyLanguage(lang.code)
        persistUiPrefs(previewTheme.value, previewAccent.value)
    }

    /** Changes the app language from Settings. Persisted in both the encrypted settings and device prefs. */
    fun setLanguage(lang: AppLanguage) {
        if (::repo.isInitialized) updateSettings { it.copy(appLanguage = lang.code) } else chooseLanguage(lang)
    }

    fun generateRecoveryKeyPreview(): String = security.generateRecoveryKey()
    fun isValidRecoveryKey(key: String): Boolean = security.isValidRecoveryKey(key)

    /** Completes onboarding: creates the key envelopes and opens the encrypted database. */
    fun completeOnboarding(newSettings: Settings, passcode: String?, appLock: Boolean, recoveryKey: String?): String? {
        return try {
            // initialize() generates the random DEK and wraps it in the passcode/device/recovery envelopes;
            // the same returned key must be used to create and open the database.
            val dek = security.initialize(passcode, appLock, recoveryKey)
            applyLanguage(newSettings.appLanguage)
            persistUiPrefs(newSettings.theme, newSettings.accent)
            val db = AKDatabase(getApplication(), dek.joinToString("") { "%02x".format(it) })
            val r = Repository(db, getApplication(), dek)
            r.seedIfNeeded()
            var s = newSettings.copy(onboardingComplete = true, appLockEnabled = appLock, biometricEnabled = false, biometricEnvelopePresent = false)
            val firstType = s.defaultEntryTypeId.ifBlank { "type_daily" }
            s = s.copy(defaultEntryTypeId = firstType)
            r.saveSettings(s)
            repo = r; currentDek = dek; settings.value = r.loadSettings()
            previewTheme.value = s.theme; previewAccent.value = s.accent; applyLanguage(s.appLanguage)
            drainPending(); stage.value = Stage.READY; version.value++; bootstrapTimer(); scheduleRebuild(); checkTravelZone()
            null
        } catch (e: Exception) {
            // Roll back a partial first setup so the user can retry cleanly.
            android.util.Log.e("AKOS", "Onboarding setup failed", e)
            runCatching { security.wipeEverything() }
            // Match the wipe: the legacy prefs are cleared by wipeEverything(), so reset DataStore as well.
            applyLanguage(AppLanguage.ENGLISH.code)
            persistUiPrefs(UiPrefs.DEFAULT_THEME, UiPrefs.DEFAULT_ACCENT)
            "Raad could not finish setup: ${e.message ?: "unknown error"}"
        }
    }

    private fun bootstrapTimer() {
        // no periodic ticker required globally; screens use their own clocks
    }

    fun refresh() {
        if (::repo.isInitialized) runCatching { val loaded = repo.loadSettings(); settings.value = loaded; applyLanguage(loaded.appLanguage) }
        version.value++
    }
    /**
     * The bootstrap file holds the real App Lock and biometric state and never travels inside a backup.
     * After a restore or merge replaces app_settings, bring those flags back in line with the device.
     */
    fun reconcileSecuritySettingsAfterRestore() {
        if (!::repo.isInitialized) return
        val insp = runCatching { security.inspect() }.getOrNull() ?: return
        repo.updateSettings { it.copy(appLockEnabled = insp.appLockEnabled, biometricEnabled = insp.biometricEnabled) }
        refresh()
    }
    fun refreshAndSchedule() { refresh(); scheduleRebuild() }

    fun scheduleRebuild() {
        if (!::repo.isInitialized) return
        scheduleJob?.cancel()
        scheduleJob = scope.launch {
            delay(900)
            // Rebuilding the alert cache, querying SQLCipher and updating widgets must never run on the main thread.
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching { scheduler.rebuild(repo) }
                runCatching { WidgetUpdater.updateAll(getApplication(), repo) }
            }
        }
    }

    fun updateSettings(block: (Settings) -> Settings): Settings {
        val s = repo.updateSettings(block); settings.value = s
        applyLanguage(s.appLanguage)
        persistUiPrefs(s.theme, s.accent)
        refresh(); scheduleRebuild()
        return s
    }

    private fun drainPending() {
        if (!::repo.isInitialized) return
        runCatching {
            val s = settings.value
            NotificationHelper.drainPendingNotifications(getApplication()).forEach { a ->
                repo.insertNotification(a.channelId, "DELIVERED", a.title, a.body, a.genericTitle, a.genericBody, a.sourceType, a.sourceId, genericOnly = a.privacyMode)
            }
            NotificationHelper.drainPendingActions(getApplication()).forEach { (action, id) ->
                if (action == "COMPLETE_TASK") { repo.completeTask(id, from = "NOTIFICATION") }
            }
        }
    }

    // ---------- lock lifecycle ----------
    fun expectExternalAction() { expectExternalCount++ }
    fun cancelExpectedExternalAction() { if (expectExternalCount > 0) expectExternalCount-- }

    fun onAppBackground() {
        // Leaving for a system picker or settings screen is not leaving Raad: do not lock and do not count it as time away.
        if (expectExternalCount > 0) { expectExternalCount--; backgroundAtElapsed = null; return }
        backgroundAtElapsed = SystemClock.elapsedRealtime()
        if (stage.value != Stage.READY) return
        val s = settings.value
        if (s.appLockEnabled && s.lockTimeoutSeconds == 0) lockNow()
        else { privateUnlockedUntil.value = 0; privateRevealWithoutAuth.value = false }
    }
    fun onAppForeground() {
        if (stage.value != Stage.READY) return
        // Pick up reminders that fired and notification actions that ran while Raad was in the background.
        runCatching { drainPending(); refresh() }
        val s = settings.value
        val away = backgroundAtElapsed?.let { SystemClock.elapsedRealtime() - it }
        backgroundAtElapsed = null
        if (s.appLockEnabled && away != null && s.lockTimeoutSeconds > 0 && away >= s.lockTimeoutSeconds * 1000L) lockNow()
        if (!s.appLockEnabled) { /* no-op */ }
        if (stage.value == Stage.READY) checkTravelZone()
    }

    // ---------- travel and time zones (Spec 7.13) ----------
    /** Compares the device time zone with the active prayer profile. A zone change alone never changes saved coordinates. */
    fun checkTravelZone() {
        if (stage.value != Stage.READY || !::repo.isInitialized) return
        val deviceZone = runCatching { java.time.ZoneId.systemDefault().id }.getOrDefault("")
        if (deviceZone.isBlank()) return
        val current = settings.value
        val last = current.lastDeviceZone
        if (last.isBlank()) {
            runCatching { repo.updateSettings { it.copy(lastDeviceZone = deviceZone) } }
            settings.value = runCatching { repo.loadSettings() }.getOrDefault(current)
            return
        }
        if (last == deviceZone) return
        runCatching { repo.updateSettings { it.copy(lastDeviceZone = deviceZone) } }
        val updated = runCatching { repo.loadSettings() }.getOrDefault(current)
        settings.value = updated
        val profile = runCatching { repo.activeLocation() }.getOrNull() ?: return
        if (profile.timezoneId.equals(deviceZone, true)) return
        if (updated.travelDismissedZone == deviceZone) return
        travelPrompt.value = TravelPrompt(deviceZone, profile.id, profile.name, profile.timezoneId)
    }

    fun onTimezoneChanged() { checkTravelZone() }

    /** Confirm travel: update the active profile's time zone, keeping its saved coordinates. */
    fun acceptTravelUpdate() {
        val tp = travelPrompt.value ?: return
        val profile = runCatching { repo.activeLocation() }.getOrNull()
        if (profile != null) {
            runCatching { repo.saveLocation(profile.copy(timezoneId = tp.deviceZone), false) }
            runCatching { repo.updateSettings { it.copy(lastDeviceZone = tp.deviceZone, travelDismissedZone = "") } }
        }
        travelPrompt.value = null
        refreshAndSchedule()
        postToast("Location time zone updated to ${tp.deviceZone}. Saved coordinates were not changed.")
    }

    /** Decline or ignore travel: keep the profile and show the persistent outdated-location notice on Spiritual. */
    fun dismissTravelPrompt() {
        val tp = travelPrompt.value ?: return
        runCatching { repo.updateSettings { it.copy(travelDismissedZone = tp.deviceZone) } }
        travelPrompt.value = null
        refresh()
        postToast("Location kept. Spiritual shows a notice while the device time zone differs.")
    }

    /** Defer to location management so the user can create a new profile; the notice stays until a profile matches the device zone. */
    fun openLocationsForTravel() {
        travelPrompt.value = null
        PendingNav.add("spiritual/locations")
    }
    fun onScreenOff() { if (stage.value == Stage.READY && settings.value.appLockEnabled && settings.value.lockOnScreenOff) lockNow() }

    fun lockNow() {
        if (!settings.value.appLockEnabled) return
        privateUnlockedUntil.value = 0; privateRevealWithoutAuth.value = false
        privateTimer?.cancel()
        val insp = security.inspect()
        lock.value = LockState(biometricAvailable = security.biometricAvailable(), biometricEnabled = insp.biometricEnabled, recoveryPresent = insp.recoveryPresent, keyLevel = insp.keySecurityLevel)
        stage.value = Stage.LOCKED
    }

    // ---------- private-entry access window ----------
    fun privateAccessOpen(): Boolean = System.currentTimeMillis() < privateUnlockedUntil.value
    fun grantPrivateAccess() {
        if (!settings.value.appLockEnabled) { privateRevealWithoutAuth.value = true; return }
        privateUnlockedUntil.value = System.currentTimeMillis() + settings.value.privateReauthMinutes * 60_000L
        privateTimer?.cancel()
        privateTimer = scope.launch {
            delay(settings.value.privateReauthMinutes * 60_000L + 50)
            privateUnlockedUntil.value = 0
            version.value++
        }
    }
    fun revokePrivateAccess() { privateUnlockedUntil.value = 0; privateRevealWithoutAuth.value = false; version.value++ }
    fun verifyCurrentPasscode(pin: String): Boolean {
        val r = security.unlockWithPasscode(pin)
        return r is UnlockResult.Success
    }

    // ---------- security management ----------
    fun enableBiometric(activity: FragmentActivity, onDone: (Boolean) -> Unit) {
        val dek = currentDek ?: return onDone(false)
        security.createBiometricEnvelope(activity, dek) { ok ->
            if (ok) updateSettings { it.copy(biometricEnabled = true, biometricEnvelopePresent = true) }
            onDone(ok)
        }
    }
    fun disableBiometric() { security.disableBiometric(); updateSettings { it.copy(biometricEnabled = false, biometricEnvelopePresent = false) } }

    fun regenerateRecoveryKey(): String? {
        val dek = currentDek ?: return null
        val key = security.installNewRecoveryKey(dek) ?: return null
        updateSettings { it.copy(pendingRecoveryPrompt = false) }
        return key
    }

    fun changePasscode(currentPin: String, newPin: String): Boolean {
        if (!SecurityManager.passcodeValid(newPin)) return false
        val res = security.unlockWithPasscode(currentPin); if (res !is UnlockResult.Success) return false
        val dek = currentDek ?: res.dbKey
        return security.changePasscode(dek, newPin)
    }

    fun disableAppLock(currentPin: String): Boolean {
        val res = security.unlockWithPasscode(currentPin); if (res !is UnlockResult.Success) return false
        val dek = currentDek ?: res.dbKey
        if (!security.disableAppLock(dek)) return false
        updateSettings { it.copy(appLockEnabled = false, biometricEnabled = false, biometricEnvelopePresent = false, pendingRecoveryPrompt = false) }
        return true
    }

    fun enableAppLock(newPin: String): Boolean {
        val dek = currentDek ?: return false
        if (!SecurityManager.passcodeValid(newPin)) return false
        if (!security.enableAppLock(dek, newPin)) return false
        updateSettings { it.copy(appLockEnabled = true) }
        return true
    }

    fun inspectSecurity(): SecurityInspection = security.inspect()

    fun wipeAllData() {
        try { if (::repo.isInitialized) repo.db.close() } catch (_: Exception) {}
        security.wipeEverything(); currentDek = null; stage.value = Stage.ONBOARDING; lock.value = LockState(); settings.value = Settings(); previewTheme.value = UiPrefs.DEFAULT_THEME; previewAccent.value = UiPrefs.DEFAULT_ACCENT
        applyLanguage(AppLanguage.ENGLISH.code)
        // security.wipeEverything() only clears the legacy SharedPreferences file, so reset DataStore too.
        persistUiPrefs(UiPrefs.DEFAULT_THEME, UiPrefs.DEFAULT_ACCENT)
    }

    fun postToast(msg: String) { toast.value = msg }
    fun clearToast() { toast.value = null }

    override fun onCleared() {
        try { repo.db.close() } catch (_: Exception) {}
        scope.cancel(); super.onCleared()
    }
}
