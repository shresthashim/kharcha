package np.kharcha

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val model: KharchaModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val options by model.options.collectAsStateWithLifecycle()
            val dark = when (options?.theme) {
                ThemeChoice.DARK -> true
                ThemeChoice.LIGHT -> false
                else -> isSystemInDarkTheme()
            }
            KharchaTheme(dark) {
                Surface(Modifier.fillMaxSize()) {
                    val settings = options
                    val notice by model.message.collectAsStateWithLifecycle()
                    notice?.let { message ->
                        AlertDialog(onDismissRequest = model::acknowledge, text = { Text(message) },
                            confirmButton = { Link("OK", model::acknowledge) })
                    }
                    when {
                        settings == null -> Loading()
                        settings.failed -> Failure("Settings unavailable") { recreate() }
                        !settings.onboarded -> Box(Modifier.safeDrawingPadding()) {
                            Welcome(rememberAccess(), model::finishSetup)
                        }
                        else -> LedgerContent(model, settings)
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerContent(model: KharchaModel, options: Options) {
    val state by model.dashboard.collectAsStateWithLifecycle()
    val status by model.connection.collectAsStateWithLifecycle()
    val view = state
    when {
        view == null -> Loading()
        view.data.failed -> Failure("Encrypted ledger unavailable", model::retry)
        else -> LedgerApp(view, rememberAccess(), status.copy(lastSeen = view.data.lastSeen), options, model.actions, model::theme)
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun Failure(label: String, retry: () -> Unit) {
    Box(Modifier.safeDrawingPadding()) {
        Page {
            Empty(label, "Kharcha could not open local storage. Your records have not been reset.")
            Primary("Try again", action = retry)
        }
    }
}
