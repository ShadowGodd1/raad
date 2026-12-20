package com.adnan.akos.ui
import com.adnan.akos.core.*

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.adnan.akos.core.AppViewModel
import com.adnan.akos.core.SecurityManager

/**
 * Hosts the re-authentication dialog for private-entry access.
 * When [pending] is non-null the action runs if the private-access window is already open.
 */
/** Re-authentication dialog for destructive or sensitive actions (Trash permanent delete, app-lock changes, data wipe). */
@Composable
fun ReauthDialog(vm: AppViewModel, title: String, message: String, confirmLabel: String, destructive: Boolean = true, onConfirmed: () -> Unit, onDismiss: () -> Unit) {
    val c = LocalAk.current.colors
    val s by vm.settings.collectAsState()
    val activity = androidx.activity.compose.LocalActivity.current as? FragmentActivity
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val needAuth = s.appLockEnabled
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface, shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        title = { Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column {
                Text(message, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                if (needAuth) {
                    Spacer(Modifier.height(12.dp))
                    Text("Confirm your identity to continue.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = c.text)
                    Spacer(Modifier.height(6.dp))
                    if (s.biometricEnabled && vm.security.biometricAvailable() && activity != null) {
                        AkButton("Use biometrics", { vm.security.unlockWithBiometric(activity) { dek -> if (dek != null) { onDismiss(); onConfirmed() } else err = "Biometric unlock was cancelled or unavailable. Use your passcode." } }, variant = "secondary", icon = "fingerprint", modifier = Modifier.width(220.dp))
                        Spacer(Modifier.height(8.dp))
                    }
                    AkTextField(pin, { pin = it.filter { ch -> ch.isDigit() }.take(8); err = null }, label = "8-digit passcode", singleLine = true, keyboardType = KeyboardType.NumberPassword, isError = err != null, supportingText = err)
                }
            }
        },
        confirmButton = {
            if (needAuth) AkButton(confirmLabel, { if (vm.verifyCurrentPasscode(pin)) { onDismiss(); onConfirmed() } else { err = "Incorrect passcode."; pin = "" } }, variant = if (destructive) "destructive" else "primary", enabled = pin.length == 8)
            else AkButton(confirmLabel, { onDismiss(); onConfirmed() }, variant = if (destructive) "destructive" else "primary")
        },
        dismissButton = { AkButton("Cancel", onDismiss, variant = "tertiary") },
    )
}

@Composable
fun PrivateGateHost(vm: AppViewModel, pending: (() -> Unit)?, onDismiss: () -> Unit) {
    val c = LocalAk.current.colors
    val s by vm.settings.collectAsState()
    val activity = androidx.activity.compose.LocalActivity.current as? FragmentActivity
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val reveal by vm.privateRevealWithoutAuth.collectAsState()
    val open = vm.privateAccessOpen() || (!s.appLockEnabled && reveal)
    LaunchedEffect(pending, open) {
        if (pending != null && open) { val a = pending; onDismiss(); a() }
    }
    if (pending == null || open) return
    AlertDialog(
        onDismissRequest = { error = null; pin = ""; onDismiss() }, containerColor = c.surface, shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        title = { Text(if (!s.appLockEnabled) "Reveal private entry" else "Private entry", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column {
                if (!s.appLockEnabled) {
                    Text("App Lock is off on this device, so this is not authentication. Tapping Reveal only hides the private content until you ask to see it.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                } else {
                    Text("Authenticate to open private content. Access stays open for ${s.privateReauthMinutes} ${if (s.privateReauthMinutes == 1) "minute" else "minutes"}, or until Raad locks or leaves the background past the lock timeout. Private entries are UI-gated, not a separate vault.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                    Spacer(Modifier.height(12.dp))
                    if (s.biometricEnabled && vm.security.biometricAvailable() && activity != null) {
                        AkButton("Use biometrics", { vm.security.unlockWithBiometric(activity) { dek -> if (dek != null) { vm.grantPrivateAccess(); val a = pending; onDismiss(); a() } else error = "Biometric unlock was cancelled or unavailable. Use your passcode." } }, variant = "secondary", icon = "fingerprint", modifier = Modifier.width(220.dp))
                        Spacer(Modifier.height(8.dp))
                    }
                    AkTextField(pin, { pin = it.filter { ch -> ch.isDigit() }.take(8); error = null }, label = "8-digit passcode", singleLine = true, keyboardType = KeyboardType.NumberPassword, isError = error != null, supportingText = error)
                }
            }
        },
        confirmButton = {
            if (!s.appLockEnabled) AkButton("Reveal", { vm.grantPrivateAccess(); val a = pending; onDismiss(); a() }, icon = "eye")
            else AkButton("Unlock", { if (vm.verifyCurrentPasscode(pin)) { vm.grantPrivateAccess(); val a = pending; onDismiss(); a() } else { error = "Incorrect passcode."; pin = "" } }, enabled = pin.length == 8 && SecurityManager.passcodeValid(pin) || pin.length == 8)
        },
        dismissButton = { AkButton("Cancel", { error = null; pin = ""; onDismiss() }, variant = "tertiary") },
    )
}
