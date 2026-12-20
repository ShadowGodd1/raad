package com.adnan.akos.core

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import java.util.concurrent.Executor
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class SecurityInspection(
    val hasBootstrap: Boolean,
    val appLockEnabled: Boolean,
    val biometricEnabled: Boolean,
    val biometricEnvelopePresent: Boolean,
    val recoveryPresent: Boolean,
    val integrityOk: Boolean,
    val keystoreInvalid: Boolean,
    val failedAttempts: Int,
    val lockoutRemainingMs: Long,
    val keySecurityLevel: String,
    val argon2Profile: String,
    val lastError: String? = null,
)

sealed class UnlockResult {
    data class Success(val dbKey: ByteArray) : UnlockResult()
    data class WrongPasscode(val attempts: Int, val lockoutRemainingMs: Long) : UnlockResult()
    data class LockedOut(val remainingMs: Long) : UnlockResult()
    data class KeystoreInvalid(val message: String) : UnlockResult()
    data class Error(val message: String) : UnlockResult()
}

/**
 * Owns the pre-database bootstrap file (in noBackupFilesDir) and the key hierarchy.
 * Envelope P = Keystore(PasscodeWrap(DEK)); D = Keystore(DEK); R = RecoveryKey(DEK);
 * B = auth-bound Keystore(DEK). No passcode, recovery key or DEK is written in plaintext.
 */
class SecurityManager(private val ctx: Context) {
    private val file = File(ctx.noBackupFilesDir, "akos_bootstrap.json")
    private val rnd = SecureRandom()
    private val prefs = ctx.getSharedPreferences("akos_ui", Context.MODE_PRIVATE)

    companion object {
        const val ALIAS_P = "AKOS_KWK_P"
        const val ALIAS_D = "AKOS_KWK_D"
        const val ALIAS_B = "AKOS_KWK_B"
        const val ALIAS_HMAC = "AKOS_BOOT_HMAC"
        const val PBKDF2_ITER = 120_000
        private const val CROCKFORD = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        private val WEAK = setOf("00000000", "11111111", "22222222", "33333333", "44444444", "55555555", "66666666", "77777777", "88888888", "99999999", "12345678", "87654321")
        fun isWeakPasscode(p: String): Boolean = p in WEAK || p.toSet().size == 1
        fun passcodeValid(p: String): Boolean = p.length == 8 && p.all { it.isDigit() } && !isWeakPasscode(p)
    }

    // ---------- public inspection / lifecycle ----------
    fun inspect(): SecurityInspection {
        if (!file.exists()) return SecurityInspection(false, false, false, false, false, true, false, 0, 0, "TEE", "Argon2id passcode (64 MiB \u00d7 3 or fallback 32 MiB \u00d7 4) \u00b7 Argon2id backup (128 MiB)")
        val data = readData()
        if (data == null) return SecurityInspection(true, true, false, false, false, false, false, 0, 0, keyLevel(), "PBKDF2-SHA256 (120k)", "Security file integrity check failed")
        return SecurityInspection(
            hasBootstrap = true,
            appLockEnabled = data.optBoolean("appLockEnabled", true),
            biometricEnabled = data.optBoolean("biometricEnabled", false),
            biometricEnvelopePresent = data.optString("envelopeB").isNotEmpty(),
            recoveryPresent = data.optString("envelopeR").isNotEmpty(),
            integrityOk = true,
            keystoreInvalid = false,
            failedAttempts = data.optInt("failedAttempts", 0),
            lockoutRemainingMs = remainingLockout(data),
            keySecurityLevel = keyLevel(),
            argon2Profile = passcodeProfileDescription(data),
        )
    }

    /** Creates the initial bootstrap file with a random database key. Returns the key. */
    fun initialize(passcode: String?, appLockEnabled: Boolean, recoveryKey: String? = null): ByteArray {
        val dek = ByteArray(32).also { rnd.nextBytes(it) }
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val o = JSONObject()
        o.put("version", 1)
        o.put("salt", b64(salt))
        o.put("saltR", b64(salt))
        o.put("keyVersion", 1)
        o.put("failedAttempts", 0)
        o.put("lockoutUntilWall", 0L)
        o.put("lockoutRemainingMs", 0L)
        o.put("lockoutSetElapsed", 0L)
        o.put("appLockEnabled", appLockEnabled && passcode != null)
        o.put("biometricEnabled", false)
        o.put("recoveryKeyPresent", false)
        o.put("envelopeP", "")
        o.put("envelopeB", "")
        o.put("envelopeR", "")
        o.put("envelopeD", "")
        o.put("createdAt", D.now())
        if (appLockEnabled && passcode != null) {
            val inner = wrapForBootstrap(dek, passcode, salt, o)
            o.put("envelopeP", b64(keystoreEncrypt(ALIAS_P, inner, false)))
        } else {
            o.put("appLockEnabled", false)
            o.put("envelopeD", b64(keystoreEncrypt(ALIAS_D, dek, false)))
        }
        if (recoveryKey != null && appLockEnabled) {
            val saltR = ByteArray(16).also { rnd.nextBytes(it) }
            val kek = deriveRecoveryKeyHkdf(recoveryKey, saltR)
            o.put("saltR", b64(saltR))
            o.put("envelopeR", b64(aesGcmEncrypt(dek, kek)))
            o.put("recoveryKdf", "hkdf-sha256")
            o.put("recoveryKeyPresent", true)
        }
        writeData(o)
        return dek
    }

    fun appLockEnabled(): Boolean = inspect().appLockEnabled

    fun unlockWithPasscode(passcode: String): UnlockResult {
        val data = readData() ?: return UnlockResult.Error("The security file could not be read. Use your recovery key or restore a backup.")
        val remaining = remainingLockout(data)
        if (remaining > 0) return UnlockResult.LockedOut(remaining)
        val outer = b64d(data.optString("envelopeP"))
        if (outer == null || outer.isEmpty()) return UnlockResult.Error("App Lock is not configured.")
        val inner = try { keystoreDecrypt(ALIAS_P, outer) } catch (e: KeyPermanentlyInvalidatedException) {
            return UnlockResult.KeystoreInvalid("Android invalidated the local security key.")
        } catch (e: UnrecoverableKeyException) {
            return UnlockResult.KeystoreInvalid("Android invalidated the local security key.")
        } catch (e: Exception) {
            return UnlockResult.KeystoreInvalid("The local security key is unavailable. Use your recovery key or restore a backup.")
        }
        val salt = b64d(data.optString("salt")) ?: ByteArray(16)
        val stored = storedProfile(data)
        val dek = try { aesGcmDecrypt(inner, profileKey(passcode, salt, stored)) } catch (e: Exception) { null }
        if (dek == null) {
            val attempts = data.optInt("failedAttempts", 0) + 1
            val delay = lockoutDelayMs(attempts)
            data.put("failedAttempts", attempts)
            if (delay > 0) {
                data.put("lockoutUntilWall", D.now() + delay)
                data.put("lockoutRemainingMs", delay)
                data.put("lockoutSetElapsed", SystemClock.elapsedRealtime())
            }
            writeData(data)
            return UnlockResult.WrongPasscode(attempts, delay)
        }
        // Successful unlock. Upgrade a legacy PBKDF2 envelope to Argon2id once, at this unlock (spec 14.3).
        if (stored.name != "argon2id") {
            try {
                val preferred = preferredProfile(passcode, salt)
                if (preferred.name == "argon2id") {
                    val tmp = JSONObject(data.toString())
                    val upgraded = wrapForBootstrap(dek, passcode, salt, tmp)
                    tmp.put("envelopeP", b64(keystoreEncrypt(ALIAS_P, upgraded, false)))
                    resetFailures(tmp)
                    return UnlockResult.Success(dek)
                }
            } catch (_: Throwable) { /* keep the existing envelope untouched */ }
        }
        resetFailures(data)
        return UnlockResult.Success(dek)
    }

    fun unlockWithoutAppLock(): ByteArray? {
        val data = readData() ?: return null
        val blob = b64d(data.optString("envelopeD")) ?: return null
        return try { keystoreDecrypt(ALIAS_D, blob) } catch (e: Exception) { null }
    }

    fun recoveryPresent(): Boolean = readData()?.optString("envelopeR")?.isNotEmpty() == true

    /** Verifies a recovery key and returns the database key without changing the bootstrap yet. */
    fun recover(passcodeInput: String): ByteArray? {
        val data = readData() ?: return null
        val blob = b64d(data.optString("envelopeR")) ?: return null
        if (blob.isEmpty()) return null
        val salt = b64d(data.optString("saltR")) ?: ByteArray(16)
        return try {
            // New keys use HKDF-SHA256; envelopes from older builds used PBKDF2 and keep working.
            val kek = if (data.optString("recoveryKdf") == "hkdf-sha256") deriveRecoveryKeyHkdf(passcodeInput, salt) else deriveRecoveryKey(passcodeInput, salt)
            aesGcmDecrypt(blob, kek)
        } catch (e: Exception) { null }
    }

    /** After a successful recovery, replaces Envelope P with a new passcode and resets lockout. */
    fun resetPasscodeWithRecovery(recoveryKey: String, newPasscode: String, dek: ByteArray): Boolean {
        val data = readData() ?: return false
        return try {
            val inner = wrapForBootstrap(dek, newPasscode, b64d(data.optString("salt")) ?: ByteArray(16), data)
            data.put("envelopeP", b64(keystoreEncrypt(ALIAS_P, inner, false)))
            data.put("appLockEnabled", true)
            resetFailures(data)
            true
        } catch (e: Throwable) { false }
    }

    fun changePasscode(dek: ByteArray, newPasscode: String): Boolean {
        val data = readData() ?: return false
        return try {
            val inner = wrapForBootstrap(dek, newPasscode, b64d(data.optString("salt")) ?: ByteArray(16), data)
            data.put("envelopeP", b64(keystoreEncrypt(ALIAS_P, inner, false)))
            resetFailures(data); true
        } catch (e: Throwable) { false }
    }

    fun disableAppLock(dek: ByteArray): Boolean {
        val data = readData() ?: return false
        return try {
            data.put("envelopeD", b64(keystoreEncrypt(ALIAS_D, dek, false)))
            data.put("appLockEnabled", false)
            data.put("envelopeP", "")
            data.put("envelopeB", "")
            data.put("biometricEnabled", false)
            data.put("envelopeR", "")
            data.put("recoveryKeyPresent", false)
            resetFailures(data); writeData(data); true
        } catch (e: Exception) { false }
    }

    fun enableAppLock(dek: ByteArray, passcode: String): Boolean {
        val data = readData() ?: return false
        return try {
            val inner = wrapForBootstrap(dek, passcode, b64d(data.optString("salt")) ?: ByteArray(16), data)
            data.put("envelopeP", b64(keystoreEncrypt(ALIAS_P, inner, false)))
            data.put("appLockEnabled", true)
            data.put("envelopeD", "")
            resetFailures(data); true
        } catch (e: Throwable) { false }
    }

    /** Generates and installs Envelope R. Returns the formatted key, shown once and never stored. */
    fun installRecoveryKey(dek: ByteArray, key: String): Boolean {
        val data = readData() ?: return false
        return try {
            val salt = ByteArray(16).also { rnd.nextBytes(it) }
            val kek = deriveRecoveryKeyHkdf(key, salt)
            val blob = aesGcmEncrypt(dek, kek)
            data.put("saltR", b64(salt))
            data.put("envelopeR", b64(blob))
            data.put("recoveryKdf", "hkdf-sha256")
            data.put("recoveryKeyPresent", true)
            writeData(data)
            true
        } catch (e: Exception) { false }
    }

    fun installNewRecoveryKey(dek: ByteArray): String? {
        val key = generateRecoveryKey()
        return if (installRecoveryKey(dek, key)) key else null
    }

    fun recoveryKeyExistsInBootstrap(): Boolean = readData()?.optBoolean("recoveryKeyPresent", false) == true

    // ---------- biometric envelope ----------
    fun biometricAvailable(): Boolean =
        BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    fun biometricEnabled(): Boolean = readData()?.optBoolean("biometricEnabled", false) == true
    fun biometricEnvelopePresent(): Boolean = readData()?.optString("envelopeB")?.isNotEmpty() == true

    fun createBiometricEnvelope(activity: FragmentActivity, dek: ByteArray, onDone: (Boolean) -> Unit) {
        try {
            // Always start from a fresh authentication-bound key. A previous key may have been
            // permanently invalidated by a biometric enrolment change, or left over from a cancelled
            // attempt; reusing it would make cipher.init fail before the prompt is ever shown.
            val keyStore = ks()
            try { keyStore.deleteEntry(ALIAS_B) } catch (_: Exception) {}
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            try {
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey(ALIAS_B, authBound = true, invalidateOnEnrollment = true))
            } catch (_: Exception) {
                try { keyStore.deleteEntry(ALIAS_B) } catch (_: Exception) {}
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey(ALIAS_B, authBound = true, invalidateOnEnrollment = true))
            }
            promptBiometric(activity, cipher, "Enable biometric unlock", "Authenticate to protect your database key") { success, c ->
                if (!success || c == null) { onDone(false); return@promptBiometric }
                try {
                    val ct = c.doFinal(dek)
                    val blob = c.iv + ct
                    val data = readData()
                    if (data != null) {
                        data.put("envelopeB", b64(blob)); data.put("biometricEnabled", true); writeData(data)
                        onDone(true)
                    } else onDone(false)
                } catch (e: Exception) { onDone(false) }
            }
        } catch (e: Exception) { onDone(false) }
    }

    fun disableBiometric() {
        val data = readData() ?: return
        data.put("envelopeB", ""); data.put("biometricEnabled", false); writeData(data)
        try { ks().deleteEntry(ALIAS_B) } catch (_: Exception) {}
    }

    fun unlockWithBiometric(activity: FragmentActivity, onDone: (ByteArray?) -> Unit) {
        val data = readData()
        val blob = data?.let { b64d(it.optString("envelopeB")) }
        if (blob == null || blob.size < 13) { onDone(null); return }
        try {
            val key = ks().getKey(ALIAS_B, null) as? SecretKey ?: run { onDone(null); return }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob.copyOfRange(0, 12)))
            promptBiometric(activity, cipher, "Unlock Raad", "Use your fingerprint or face") { success, c ->
                if (!success || c == null) { onDone(null); return@promptBiometric }
                try {
                    val dek = c.doFinal(blob, 12, blob.size - 12)
                    data?.let { resetFailures(it) }
                    onDone(dek)
                } catch (e: Exception) {
                    // Key was invalidated (e.g. biometric enrolment changed).
                    try { disableBiometric() } catch (_: Exception) {}
                    onDone(null)
                }
            }
        } catch (e: Exception) {
            try { disableBiometric() } catch (_: Exception) {}
            onDone(null)
        }
    }

    private fun promptBiometric(activity: FragmentActivity, cipher: Cipher, title: String, subtitle: String, cb: (Boolean, Cipher?) -> Unit) {
        val executor: Executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                cb(true, result.cryptoObject?.cipher)
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { cb(false, null) }
            override fun onAuthenticationFailed() { /* keep prompt open */ }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(L10n.t(title)).setSubtitle(L10n.t(subtitle))
            .setNegativeButtonText(L10n.t("Cancel"))
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setConfirmationRequired(false)
            .build()
        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }

    // ---------- bootstrap file ----------
    private fun writeData(o: JSONObject) {
        val body = o.toString()
        val mac = hmac(body)
        val wrapper = JSONObject().put("data", body).put("mac", b64(mac)).toString()
        file.writeText(wrapper, Charsets.UTF_8)
    }

    private fun readData(): JSONObject? {
        if (!file.exists()) return null
        return try {
            val wrapper = JSONObject(file.readText(Charsets.UTF_8))
            val body = wrapper.getString("data")
            val mac = b64d(wrapper.getString("mac"))
            if (mac == null || !MessageDigest.isEqual(mac, hmac(body))) return null
            JSONObject(body)
        } catch (e: Exception) { null }
    }

    private fun hmac(body: String): ByteArray {
        val key = getOrCreateHmacKey()
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(key)
        return mac.doFinal(body.toByteArray(Charsets.UTF_8))
    }

    private fun getOrCreateHmacKey(): SecretKey {
        val ks = ks()
        (ks.getKey(ALIAS_HMAC, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ALIAS_HMAC, KeyProperties.PURPOSE_SIGN).setKeySize(256).build())
        return gen.generateKey()
    }

    private fun resetFailures(data: JSONObject) {
        data.put("failedAttempts", 0)
        data.put("lockoutUntilWall", 0L)
        data.put("lockoutRemainingMs", 0L)
        data.put("lockoutSetElapsed", 0L)
        writeData(data)
    }

    private fun remainingLockout(data: JSONObject): Long {
        val wall = data.optLong("lockoutUntilWall", 0L)
        val wallRem = (wall - D.now()).coerceAtLeast(0L)
        val stored = data.optLong("lockoutRemainingMs", 0L)
        val setElapsed = data.optLong("lockoutSetElapsed", 0L)
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedRem = if (nowElapsed >= setElapsed) (stored - (nowElapsed - setElapsed)).coerceAtLeast(0L) else stored
        return maxOf(wallRem, elapsedRem)
    }

    private fun lockoutDelayMs(attempts: Int): Long = when {
        attempts < 5 -> 0L
        attempts == 5 -> 30_000L
        attempts == 6 -> 60_000L
        attempts == 7 -> 120_000L
        attempts == 8 -> 300_000L
        attempts == 9 -> 600_000L
        else -> 1_800_000L
    }

    private fun ks(): KeyStore = KeyStore.getInstance("AndroidKeyStore").also { it.load(null) }

    private fun getOrCreateAesKey(alias: String, authBound: Boolean = false, invalidateOnEnrollment: Boolean = false): SecretKey {
        val keyStore = ks()
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        fun build(strongBox: Boolean): SecretKey {
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val b = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
            if (authBound) {
                if (Build.VERSION.SDK_INT >= 30) b.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                else @Suppress("DEPRECATION") b.setUserAuthenticationValidityDurationSeconds(-1)
                b.setUserAuthenticationRequired(true)
                if (invalidateOnEnrollment) b.setInvalidatedByBiometricEnrollment(true)
            }
            if (strongBox && Build.VERSION.SDK_INT >= 28) try { b.setIsStrongBoxBacked(true) } catch (_: Exception) {}
            gen.init(b.build())
            return gen.generateKey()
        }
        return try { build(true) } catch (e: Exception) { build(false) }
    }

    private fun keystoreEncrypt(alias: String, plain: ByteArray, authBound: Boolean): ByteArray {
        val key = getOrCreateAesKey(alias, authBound)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key)
        return c.iv + c.doFinal(plain)
    }

    private fun keystoreDecrypt(alias: String, blob: ByteArray): ByteArray {
        val key = ks().getKey(alias, null) as? SecretKey ?: throw UnrecoverableKeyException("Key missing")
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob.copyOfRange(0, 12)))
        return c.doFinal(blob, 12, blob.size - 12)
    }

    private fun keyLevel(): String {
        return try {
            if (Build.VERSION.SDK_INT >= 31) {
                val k = (ks().getKey(ALIAS_P, null) as? SecretKey) ?: (ks().getKey(ALIAS_D, null) as? SecretKey) ?: return "TEE / Keystore"
                val kf = SecretKeyFactory.getInstance(k.algorithm, "AndroidKeyStore")
                val ki = kf.getKeySpec(k, KeyInfo::class.java) as KeyInfo
                when (ki.securityLevel) {
                    3 -> "StrongBox"
                    1, 2 -> "TEE (hardware-backed)"
                    else -> "Software-backed Keystore"
                }
            } else "TEE / Keystore"
        } catch (e: Exception) { "Keystore (unable to classify)" }
    }

    // ---------- passcode KDF profiles ----------
    private data class KdfProfile(val name: String, val m: Int, val t: Int, val p: Int)

    private fun argonKey(passcode: String, salt: ByteArray, mKiB: Int, t: Int, p: Int): SecretKey =
        SecretKeySpec(AkosCrypto.argon2id(passcode, salt, mKiB, t, p, 32), "AES")

    /**
     * Benchmarks the preferred passcode profile (spec 14.3): Argon2id 64 MiB x 3 when the median of three
     * derivations stays within 700 ms, otherwise the fallback Argon2id 32 MiB x 4. PBKDF2 is used only if
     * Argon2id cannot run at all on the device.
     */
    private fun preferredProfile(passcode: String, salt: ByteArray): KdfProfile {
        val fallback = KdfProfile("argon2id", 32 * 1024, 4, 1)
        return try {
            val times = LongArray(3)
            for (i in 0..2) { val t0 = System.nanoTime(); argonKey(passcode, salt, 64 * 1024, 3, 1); times[i] = System.nanoTime() - t0 }
            times.sort()
            if (times[1] <= 700_000_000L) KdfProfile("argon2id", 64 * 1024, 3, 1) else fallback
        } catch (_: OutOfMemoryError) { fallback } catch (_: Throwable) { KdfProfile("pbkdf2", 0, PBKDF2_ITER, 1) }
    }

    private fun storedProfile(data: JSONObject): KdfProfile {
        val name = data.optString("kdf", "pbkdf2").ifBlank { "pbkdf2" }
        return if (name == "argon2id") KdfProfile("argon2id", data.optInt("kdfM", 32 * 1024).coerceIn(8 * 1024, 512 * 1024), data.optInt("kdfT", 4).coerceIn(1, 10), data.optInt("kdfP", 1).coerceIn(1, 4)) else KdfProfile("pbkdf2", 0, PBKDF2_ITER, 1)
    }

    private fun profileKey(passcode: String, salt: ByteArray, profile: KdfProfile): SecretKey = when (profile.name) {
        "argon2id" -> argonKey(passcode, salt, profile.m, profile.t, profile.p)
        else -> derivePasscodeKey(passcode, salt)
    }

    private fun applyProfile(o: JSONObject, profile: KdfProfile) {
        o.put("kdf", profile.name); o.put("kdfM", profile.m); o.put("kdfT", profile.t); o.put("kdfP", profile.p)
    }

    private fun passcodeProfileDescription(data: JSONObject): String {
        val profile = storedProfile(data)
        val pass = if (profile.name == "argon2id") "Argon2id ${profile.m / 1024} MiB \u00d7 ${profile.t}" else "PBKDF2-SHA256 (120k)"
        return "$pass passcode \u00b7 Argon2id backup (128 MiB)"
    }

    /** Wraps the DEK with the benchmarked preferred profile and records the chosen parameters in the bootstrap. */
    private fun wrapForBootstrap(dek: ByteArray, passcode: String, salt: ByteArray, o: JSONObject): ByteArray {
        var profile = preferredProfile(passcode, salt)
        return try { aesGcmEncrypt(dek, profileKey(passcode, salt, profile)).also { applyProfile(o, profile) } }
        catch (_: OutOfMemoryError) { profile = KdfProfile("argon2id", 32 * 1024, 4, 1); aesGcmEncrypt(dek, profileKey(passcode, salt, profile)).also { applyProfile(o, profile) } }
    }

    // ---------- primitives ----------
    private fun derivePasscodeKey(passcode: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(passcode.toCharArray(), salt, PBKDF2_ITER, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    /** HKDF-SHA256 for recovery envelopes (spec 14.2): extract with the stored salt, expand with a fixed info label. */
    private fun deriveRecoveryKeyHkdf(key: String, salt: ByteArray): SecretKey {
        val ikm = normalizeRecoveryKey(key).toByteArray(Charsets.US_ASCII)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val okm = mac.doFinal("akos-recovery-hkdf-v1".toByteArray(Charsets.UTF_8) + byteArrayOf(1))
        return SecretKeySpec(okm.copyOf(32), "AES")
    }

    /** Legacy PBKDF2 derivation, kept only to open recovery envelopes created before HKDF was introduced. */
    private fun deriveRecoveryKey(key: String, salt: ByteArray): SecretKey {
        val norm = normalizeRecoveryKey(key)
        val spec = PBEKeySpec(norm.toCharArray(), salt + "akos-recovery".toByteArray(), 150_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    private fun aesGcmEncrypt(plain: ByteArray, key: SecretKey): ByteArray {
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return iv + c.doFinal(plain)
    }

    private fun aesGcmDecrypt(blob: ByteArray, key: SecretKey): ByteArray {
        if (blob.size < 13) throw IllegalArgumentException("bad envelope")
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob.copyOfRange(0, 12)))
        return c.doFinal(blob, 12, blob.size - 12)
    }

    private fun b64(b: ByteArray): String = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun b64d(s: String?): ByteArray? = try { if (s.isNullOrEmpty()) null else Base64.decode(s, Base64.NO_WRAP) } catch (_: Exception) { null }

    // ---------- recovery key helpers ----------
    fun generateRecoveryKey(): String {
        val raw = ByteArray(52)
        val chars = CharArray(52) { CROCKFORD[rnd.nextInt(CROCKFORD.length)] }
        val checksum = recoveryChecksum(String(chars))
        return (String(chars) + checksum).chunked(4).joinToString("-")
    }

    fun normalizeRecoveryKey(key: String): String = key.uppercase().filter { it in CROCKFORD }

    fun isValidRecoveryKey(key: String): Boolean {
        val n = normalizeRecoveryKey(key)
        if (n.length != 56) return false
        return n.takeLast(4) == recoveryChecksum(n.dropLast(4))
    }

    private fun recoveryChecksum(data: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder()
        for (i in 0 until 4) sb.append(CROCKFORD[((digest[i].toInt() and 0xFF) % 32)])
        return sb.toString()
    }

    /** Saves a recovery key to a user-chosen SAF URI (plaintext warning is shown by the UI). */
    fun saveTextToUri(uri: android.net.Uri, text: String): Boolean = try {
        ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        true
    } catch (e: Exception) { false }

    /** Removes all app data including keys, database, attachments and preferences. */
    fun wipeEverything() {
        try { file.delete() } catch (_: Exception) {}
        listOf(ALIAS_P, ALIAS_D, ALIAS_B, ALIAS_HMAC).forEach { a -> try { ks().deleteEntry(a) } catch (_: Exception) {} }
        try { ctx.deleteDatabase("akos.db") } catch (_: Exception) {}
        try { ctx.noBackupFilesDir.listFiles()?.forEach { if (it.name.startsWith("akos")) it.deleteRecursively() } } catch (_: Exception) {}
        try { File(ctx.filesDir, "attachments").deleteRecursively() } catch (_: Exception) {}
        try { File(ctx.noBackupFilesDir, "schedule_cache.json").delete() } catch (_: Exception) {}
        try { File(ctx.noBackupFilesDir, "notif_pending.json").delete() } catch (_: Exception) {}
        try { ctx.getSharedPreferences("akos_ui", Context.MODE_PRIVATE).edit().clear().commit() } catch (_: Exception) {}
    }
}
