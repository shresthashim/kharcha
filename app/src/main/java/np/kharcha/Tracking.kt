package np.kharcha

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormat = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH).withZone(kathmandu)
fun recordedTime(time: Long) = timeFormat.format(Instant.ofEpochMilli(time))

@Composable
fun rememberAccess(): Access {
    val context = LocalContext.current
    var access by remember { mutableStateOf(context.inspectAccess()) }
    LifecycleResumeEffect(Unit) {
        access = context.inspectAccess()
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
fun Tracking(access: Access, connection: Connection) {
    Title(stringResource(R.string.tracking))
    Section("Android")
    Fact("Notification access", if (access.granted) "Granted" else "Off")
    Fact("Listener", if (access.granted && connection.connected) "Connected" else "Disconnected")
    Fact("Background use", if (access.restricted) "Restricted" else "Allowed by Android")
    if (connection.recoveryFailed) Text("Could not check active notifications", color = MaterialTheme.colorScheme.error)
    if (connection.captureFailed) Text("A notification could not be processed", color = MaterialTheme.colorScheme.error)
    for (source in Source.entries) {
        HorizontalDivider(Modifier.padding(top = 8.dp))
        Section(source.label)
        Fact("App status", if (source in access.available) "Installed" else "Unavailable")
        Fact("Last detection", connection.lastSeen[source]?.let(::recordedTime) ?: "None yet")
    }
    Spacer(Modifier.height(16.dp))
    Caption(stringResource(R.string.access_scope))
    Spacer(Modifier.height(12.dp))
    Caption(stringResource(R.string.coverage))
    Spacer(Modifier.height(16.dp))
    AccessButton(access.granted)
}
