package np.kharcha

import android.content.Context
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class Dashboard(val data: LedgerState, val summary: Overview)

@HiltViewModel
class KharchaModel @Inject constructor(
    private val ledger: Ledger,
    private val preferences: Preferences,
    @ApplicationContext context: Context,
    capture: Capture
) : ViewModel() {
    private val visible = SharingStarted.WhileSubscribed(5_000)
    private val reloadSettings = MutableStateFlow(0)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val options = reloadSettings.flatMapLatest { preferences.options }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val connection = capture.connection
    val actions = LedgerActions.from(ledger)
    internal val documents = DocumentModel(ledger, viewModelScope, DeviceStreams(context.contentResolver), Report(context))
    private val refresh = MutableStateFlow(0)
    private val warning = MutableStateFlow<String?>(null)
    val message = warning.asStateFlow()
    private val today = flow {
        while (true) {
            emit(LocalDate.now(kathmandu))
            delay(30_000)
        }
    }.distinctUntilChanged()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val dashboard = combine(refresh.flatMapLatest { ledger.observe() }, today) { state, date ->
        Dashboard(state, state.rows.overview(date))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, visible, null)

    var session by mutableStateOf(Session())
        private set
    private var challenge: Challenge? = null
    private var requestedDelay: LockDelay? = null

    fun leave() {
        session = session.leave(options.value?.lock ?: LockDelay.IMMEDIATE, SystemClock.elapsedRealtime())
    }

    fun resume() {
        session = session.resume(options.value?.lock ?: LockDelay.IMMEDIATE, SystemClock.elapsedRealtime())
    }

    fun lockNow() { session = Session() }

    fun begin(action: Challenge, delay: LockDelay?, prompt: SystemPrompt) {
        if (challenge != null) return
        challenge = action
        requestedDelay = delay
        try {
            prompt.request(action)
        } catch (_: IllegalStateException) {
            authenticated(false) {}
        }
    }

    fun authenticated(success: Boolean, erase: () -> Unit) {
        val action = challenge ?: return
        val delay = requestedDelay
        challenge = null
        requestedDelay = null
        if (!success) {
            warning.value = "Verification was cancelled or unavailable. Try again when Android authentication is available."
            return
        }
        when (action) {
            Challenge.ERASE -> erase()
            Challenge.UNLOCK -> session = Session.verified()
            Challenge.CHANGE_LOCK -> if (delay != null) {
                session = Session.verified()
                save { preferences.lock(delay) }
            }
        }
    }

    fun resetFailed() { warning.value = "Could not clear data. Check notification access and Android app settings." }

    fun retrySettings() { reloadSettings.update { it + 1 } }
    fun retry() { refresh.update { it + 1 } }
    fun acknowledge() { warning.value = null }
    fun finishSetup() = save { preferences.finishSetup() }
    fun theme(choice: ThemeChoice) = save { preferences.theme(choice) }
    fun bankAlerts(app: String?) = save { preferences.bankAlerts(app) }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                warning.value = "Could not save. Check device storage and try again."
            }
        }
    }
}
