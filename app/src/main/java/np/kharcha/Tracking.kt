package np.kharcha

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH).withZone(kathmandu)
fun recordedTime(time: Long) = timeFormat.format(Instant.ofEpochMilli(time))

internal class AccessState(private val inspect: () -> Access) {
    var current by mutableStateOf(inspect())
        private set

    fun recheck(): Access = inspect().also { current = it }
}

@Composable
internal fun rememberAccess(): AccessState {
    val context = LocalContext.current
    val access = remember(context) { AccessState(context::inspectAccess) }
    LifecycleResumeEffect(access) {
        access.recheck()
        onPauseOrDispose { }
    }
    return access
}

@Composable
fun AccessButton(granted: Boolean) {
    val context = LocalContext.current
    var unavailable by remember { mutableStateOf(false) }
    Button(
        onClick = {
            try {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                unavailable = true
            } catch (_: SecurityException) {
                unavailable = true
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = controlShape
    ) {
        Text(stringResource(if (granted) R.string.manage_access else R.string.grant_access))
    }
    if (unavailable) Caption(stringResource(R.string.manual_access))
}

@Composable
fun Tracking(
    access: Access, connection: Connection, bankAlertApp: String? = null,
    recheckAccess: () -> Access = { access },
    changeBankAlerts: (String?) -> Unit = {}
) {
    Emblem(R.drawable.ic_activity to Accent.MINT, 52.dp)
    Spacer(Modifier.height(12.dp))
    Title(stringResource(R.string.tracking))
    Section("Android")
    Fact("Access", if (access.granted) "Granted" else "Off")
    Fact("Listener", if (access.granted && connection.connected) "Connected" else "Disconnected")
    Fact("Background use", if (access.restricted) "Restricted" else "Unrestricted")
    if (connection.recoveryFailed) Text("Could not check active notifications", color = MaterialTheme.colorScheme.error)
    if (connection.captureFailed) Text("A notification could not be processed", color = MaterialTheme.colorScheme.error)
    for (source in Source.providers) {
        if (source == Source.BANK && (bankAlertApp != null || source !in access.available)) continue
        Spacer(Modifier.height(12.dp))
        SurfaceGroup {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceMark(source, 28.dp)
                    Text(if (source == Source.BANK) "NIC ASIA MoBank" else source.label,
                        Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (source in access.available) NotificationSettings(source.app, source.label, compact = true)
                }
                Fact("App status", if (source in access.available) "Installed" else "Unavailable")
                Fact("Last detection", connection.lastSeen[source]?.let(::recordedTime) ?: "None yet")
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    BankAlerts(access, connection, bankAlertApp, recheckAccess, changeBankAlerts)
    Spacer(Modifier.height(16.dp))
    Caption(stringResource(R.string.access_scope))
    Spacer(Modifier.height(12.dp))
    Caption(stringResource(R.string.coverage))
    Spacer(Modifier.height(16.dp))
    AccessButton(access.granted)
}

@Composable
private fun NotificationSettings(app: String, label: String, compact: Boolean = false) {
    val context = LocalContext.current
    var unavailable by remember(app) { mutableStateOf(false) }
    val title = stringResource(R.string.provider_settings, label)
    val open: () -> Unit = {
        try {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, app))
        } catch (_: ActivityNotFoundException) {
            unavailable = true
        } catch (_: SecurityException) {
            unavailable = true
        }
    }
    if (compact) {
        IconButton(onClick = open) {
            Symbol(R.drawable.ic_settings_2, 20.dp, MaterialTheme.colorScheme.onSurfaceVariant, title)
        }
    } else Link(title, open)
    if (unavailable) AlertDialog(
        onDismissRequest = { unavailable = false },
        text = { Text(stringResource(R.string.provider_unavailable, label)) },
        confirmButton = { Link("OK") { unavailable = false } }
    )
}

@Composable
private fun BankAlerts(
    access: Access, connection: Connection, approved: String?,
    recheck: () -> Access, change: (String?) -> Unit
) {
    val app = access.messagingApp
    val enabled = approved != null
    val available = app != null && access.granted
    var confirming by remember(app, access.granted, approved) { mutableStateOf(false) }
    var changed by remember(approved) { mutableStateOf(false) }
    SurfaceGroup {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = enabled, role = Role.Switch, enabled = enabled || available,
                    onValueChange = {
                        changed = false
                        if (it) confirming = true else change(null)
                    }
                ),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (enabled || Source.BANK !in access.available) SourceMark(Source.BANK, 28.dp)
                Text(stringResource(R.string.alert_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(checked = enabled, onCheckedChange = null, enabled = enabled || available)
            }
            Caption(stringResource(R.string.alert_summary))
            val hint = when {
                !access.granted -> R.string.alert_access
                app == null -> if (enabled) R.string.alert_unverified_paused else R.string.alert_unavailable
                enabled && approved != app -> R.string.alert_paused
                changed -> R.string.alert_changed
                !enabled -> null
                !connection.connected -> R.string.alert_disconnected
                connection.lastBankAlert == null -> R.string.alert_waiting
                else -> null
            }
            if (hint != null) {
                Spacer(Modifier.height(8.dp))
                Caption(stringResource(hint))
            }
            if (access.granted && app == null) MessagingAppCheck(recheck)
            if (enabled && approved == app) {
                connection.lastBankAlert?.let { Fact(stringResource(R.string.alert_detected), recordedTime(it)) }
                NotificationSettings(app, "Messaging app")
            }
        }
    }
    if (confirming && app != null && available) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.alert_confirm)) },
            text = { Text(stringResource(R.string.alert_consent, app), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                Link(stringResource(R.string.alert_enable)) {
                    confirming = false
                    val latest = recheck()
                    if (latest.granted && latest.messagingApp == app) change(app)
                    else changed = latest.messagingApp != null && latest.messagingApp != app
                }
            },
            dismissButton = { Link("Cancel") { confirming = false } }
        )
    }
}

@Composable
private fun MessagingAppCheck(recheck: () -> Access) {
    val context = LocalContext.current
    var showHelp by remember { mutableStateOf(false) }
    if (showHelp) Caption(stringResource(R.string.alert_default_help))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Link(stringResource(R.string.alert_retry)) {
            showHelp = recheck().messagingApp == null
        }
        Link(stringResource(R.string.alert_defaults)) {
            try {
                context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                showHelp = true
            } catch (_: SecurityException) {
                showHelp = true
            }
        }
    }
}
