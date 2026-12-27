package np.kharcha

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect

enum class Challenge { UNLOCK, CHANGE_LOCK, ERASE }

class SystemPrompt(private val host: FragmentActivity, private val result: (Boolean) -> Unit) {
    private val methods = if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_STRONG or DEVICE_CREDENTIAL else BIOMETRIC_STRONG
    private val prompt = BiometricPrompt(
        host, ContextCompat.getMainExecutor(host), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(authentication: BiometricPrompt.AuthenticationResult) = result(true)
            override fun onAuthenticationError(code: Int, text: CharSequence) = result(false)
        }
    )

    fun available() = BiometricManager.from(host).canAuthenticate(methods) == BiometricManager.BIOMETRIC_SUCCESS

    fun request(action: Challenge) {
        if (!available()) return result(false)
        val title = when (action) {
            Challenge.UNLOCK -> R.string.unlock_title
            Challenge.CHANGE_LOCK -> R.string.change_lock
            Challenge.ERASE -> R.string.erase_title
        }
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(host.getString(title)).setAllowedAuthenticators(methods)
        if (Build.VERSION.SDK_INT < 30) info.setNegativeButtonText(host.getString(android.R.string.cancel))
        prompt.authenticate(info.build())
    }
}

class PrivacyActions(
    val available: () -> Boolean,
    val change: (LockDelay) -> Unit,
    val lock: () -> Unit,
    val unlock: () -> Unit,
    val erase: () -> Unit
)

@Composable
private fun rememberAvailable(actions: PrivacyActions): Boolean {
    var available by remember { mutableStateOf(actions.available()) }
    LifecycleResumeEffect(actions) {
        available = actions.available()
        onPauseOrDispose { }
    }
    return available
}

@Composable
fun Locked(actions: PrivacyActions) {
    val available = rememberAvailable(actions)
    Box(Modifier.safeDrawingPadding()) {
        Page {
            Spacer(Modifier.height(48.dp))
            Brand()
            Spacer(Modifier.height(48.dp))
            Emblem(R.drawable.ic_fingerprint to Accent.MINT, 64.dp)
            Spacer(Modifier.height(18.dp))
            Title(stringResource(R.string.locked))
            Caption(stringResource(if (available) R.string.verify_identity else R.string.unlock_unavailable))
            Spacer(Modifier.height(24.dp))
            Primary(stringResource(R.string.unlock), action = actions.unlock)
        }
    }
}

@Composable
fun Privacy(options: Options, access: Access, actions: PrivacyActions) {
    val available = rememberAvailable(actions)
    var deleting by remember { mutableStateOf(false) }
    if (deleting) {
        Confirm(
            "Erase all Kharcha data?",
            "Kharcha will close. Entries, limits, learned categories, replay markers and settings will be lost permanently. Exported files will remain.",
            "Erase data", { deleting = false }
        ) {
            deleting = false
            actions.erase()
        }
    }
    Page {
        Emblem(R.drawable.ic_shield_check to Accent.MINT, 52.dp)
        Spacer(Modifier.height(12.dp))
        Title("Privacy and security")
        Section("App lock")
        Caption(if (Build.VERSION.SDK_INT >= 30)
            "Use a strong biometric or your device screen lock. Android verifies your identity."
        else "Use a strong biometric enrolled in Android settings. Keep it available so you can reopen the app.")
        if (!available) Caption(stringResource(R.string.unlock_unavailable))
        if (available || options.lock != LockDelay.OFF) {
            Choice("Lock after leaving Kharcha", options.lock, LockDelay.entries, { it.label }) {
                if (it != options.lock) actions.change(it)
            }
            if (options.lock != LockDelay.OFF) Link("Lock now", actions.lock)
        }
        Caption("Locking hides the ledger. The listener can still save new payments. Save unfinished edits before leaving.")
        Section("Notification access")
        Caption("To stop detection, open Android notification access, choose Kharcha and turn access off.")
        if (access.granted) {
            Spacer(Modifier.height(12.dp))
            AccessButton(true)
        } else Caption("Access is off.")
        Section("Delete local data")
        Caption("Turn off notification access first to prevent active notifications from being recorded again. Delete any exported documents separately.")
        TextButton(onClick = { deleting = true }, enabled = !access.granted,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
            Text("Erase all data")
        }
    }
}
