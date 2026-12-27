package np.kharcha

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
    capture: Capture
) : ViewModel() {
    private val visible = SharingStarted.WhileSubscribed(5_000)
    val options = preferences.options.stateIn(viewModelScope, visible, null)
    val connection = capture.connection
    val actions = LedgerActions.from(ledger)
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

    fun retry() { refresh.update { it + 1 } }
    fun acknowledge() { warning.value = null }
    fun finishSetup() = save { preferences.finishSetup() }
    fun theme(choice: ThemeChoice) = save { preferences.theme(choice) }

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
