package np.kharcha

import android.app.ActivityManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltAndroidApp
class Kharcha : Application()

data class Connection(
    val connected: Boolean = false,
    val recoveryFailed: Boolean = false,
    val captureFailed: Boolean = false,
    val lastSeen: Map<Source, Long> = emptyMap()
)

data class Access(val granted: Boolean, val available: Set<Source>, val restricted: Boolean)

fun Context.inspectAccess(): Access {
    val manager = getSystemService(NotificationManager::class.java)
    val name = ComponentName(this, CaptureService::class.java)
    val installed = Source.providers.filter {
        try {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(it.app, 0).enabled
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
    return Access(
        manager.isNotificationListenerAccessGranted(name),
        installed.toSet(),
        getSystemService(ActivityManager::class.java).isBackgroundRestricted
    )
}

@Singleton
class Capture @Inject constructor(private val ledger: Ledger) {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val status = MutableStateFlow(Connection())
    val connection = status.asStateFlow()

    fun connected(value: Boolean) = status.update { it.copy(connected = value) }
    fun recoveryFailed(value: Boolean) = status.update { it.copy(recoveryFailed = value) }
    fun failed() = status.update { it.copy(captureFailed = true) }

    fun receive(sbn: StatusBarNotification) {
        // Perform this check on the callback thread before accessing any other fields.
        if (Source.approved(sbn.packageName) == null || sbn.user != Process.myUserHandle()) return
        scope.launch {
            try {
                val row = readApproved(sbn.packageName, sbn.postTime) {
                    val notification = sbn.notification
                    if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return@readApproved null
                    val extras = notification.extras ?: return@readApproved null
                    val title = extras.getCharSequence(Notification.EXTRA_TITLE) ?: ""
                    val short = extras.getCharSequence(Notification.EXTRA_TEXT) ?: ""
                    val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ""
                    if (title.length + short.length + big.length > 2000) return@readApproved null
                    val body = big.ifBlank { short }
                    // A shorter preview can carry an OTP warning omitted by the expanded view.
                    if (!Parser.safePreview(short.toString())) return@readApproved null
                    if (title.toString() == body.toString()) body.toString() else "$title $body"
                } ?: return@launch
                ledger.record(row, sbn.key, sbn.postTime)
                status.update {
                    val latest = maxOf(row.time, it.lastSeen[row.source] ?: 0L)
                    it.copy(lastSeen = it.lastSeen + (row.source to latest), captureFailed = false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Malformed extras and storage exceptions must never be logged with their values.
                failed()
            }
        }
    }
}

@AndroidEntryPoint
class CaptureService : NotificationListenerService() {
    @Inject lateinit var capture: Capture

    override fun onListenerConnected() {
        capture.connected(true)
        try {
            val active = activeNotifications
            active?.forEach(capture::receive)
            capture.recoveryFailed(active == null)
        } catch (_: RuntimeException) {
            capture.recoveryFailed(true)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = capture.receive(sbn)

    override fun onListenerDisconnected() {
        capture.connected(false)
        try {
            if (inspectAccess().granted) requestRebind(ComponentName(this, CaptureService::class.java))
        } catch (_: SecurityException) {
            // Access can be revoked between checking permission and requesting the bind.
        }
    }

    override fun onDestroy() {
        capture.connected(false)
        super.onDestroy()
    }
}
