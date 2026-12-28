package np.kharcha

import android.app.ActivityManager
import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltAndroidApp
class Kharcha : Application()

data class Connection(
    val connected: Boolean = false,
    val recoveryFailed: Boolean = false,
    val captureFailed: Boolean = false,
    val lastSeen: Map<Source, Long> = emptyMap(),
    val lastBankAlert: Long? = null
)

data class Access(
    val granted: Boolean, val available: Set<Source>, val restricted: Boolean,
    val messagingApp: String? = null
)

internal fun Context.defaultMessagingApp(): String? = try {
    Telephony.Sms.getDefaultSmsPackage(this)?.takeIf { it.isNotBlank() && Source.approved(it) == null }
} catch (_: RuntimeException) {
    null
}

internal class AlertAccess(
    val app: String,
    private val enabledApp: suspend () -> String?,
    private val defaultApp: () -> String?
) {
    suspend fun permitted() = app.isNotBlank() && app == enabledApp() && app == defaultApp()
}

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
        getSystemService(ActivityManager::class.java).isBackgroundRestricted,
        defaultMessagingApp()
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

    internal fun receive(sbn: StatusBarNotification, alerts: AlertAccess? = null): Job? {
        // Drop foreign profiles and unrelated packages on the callback thread, before queuing work.
        if (sbn.user != Process.myUserHandle()) return null
        val source = Source.approved(sbn.packageName)
        if (source == Source.BANK && alerts != null) return null
        if (source == null && sbn.packageName != alerts?.app) return null
        if (Build.VERSION.SDK_INT >= 29 && sbn.opPkg != sbn.packageName) return null
        return scope.launch {
            try {
                if (source == null) {
                    // The default app or the opt-in can change between delivery and processing.
                    if (alerts?.permitted() != true) return@launch
                    val movement = sbn.notification.bankPreview(sbn.postTime) ?: return@launch
                    if (!alerts.permitted()) return@launch
                    ledger.recordBankAlert(movement)
                    status.update {
                        it.copy(lastBankAlert = maxOf(movement.time, it.lastBankAlert ?: 0L), captureFailed = false)
                    }
                    return@launch
                }
                val row = sbn.notification.providerPreview(source, sbn.postTime) ?: return@launch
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
    @Inject lateinit var preferences: Preferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var subscription: Job? = null
    private var alerts: AlertAccess? = null
    private var bankReady = false

    override fun onListenerConnected() {
        capture.connected(true)
        stopAlerts()
        subscription = scope.launch {
            preferences.options.map { it.bankAlertApp to it.failed }.distinctUntilChanged().collect { (app, failed) ->
                bankReady = !failed
                alerts = app?.let {
                    AlertAccess(it, { preferences.options.first().bankAlertApp }, { defaultMessagingApp() })
                }
                recover()
            }
        }
    }

    private fun recover() {
        try {
            val active = activeNotifications
            active?.forEach(::onNotificationPosted)
            capture.recoveryFailed(active == null || !bankReady)
        } catch (_: RuntimeException) {
            capture.recoveryFailed(true)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // While DataStore opens, wallet notifications are independent of the bank choice.
        // Recover still-active bank alerts once the selected source is known.
        if (!bankReady && sbn.packageName != Source.WALLET.app) return
        capture.receive(sbn, alerts)
    }

    private fun stopAlerts() {
        subscription?.cancel()
        bankReady = false
        alerts = null
    }

    override fun onListenerDisconnected() {
        stopAlerts()
        capture.connected(false)
        try {
            if (inspectAccess().granted) requestRebind(ComponentName(this, CaptureService::class.java))
        } catch (_: SecurityException) {
            // Access can be revoked between checking permission and requesting the bind.
        }
    }

    override fun onDestroy() {
        stopAlerts()
        scope.cancel()
        capture.connected(false)
        super.onDestroy()
    }
}
