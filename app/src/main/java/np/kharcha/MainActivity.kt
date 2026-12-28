package np.kharcha

import android.app.ActivityManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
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

    private val chooseDocument = registerForActivityResult(LocalDocument()) { model.documents.returned(it) }
    private lateinit var prompt: SystemPrompt

    private fun erase() {
        if (inspectAccess().granted) {
            model.resetFailed()
            return
        }
        try {
            if (!getSystemService(ActivityManager::class.java).clearApplicationUserData()) model.resetFailed()
        } catch (_: SecurityException) {
            model.resetFailed()
        }
    }

    override fun onStart() {
        super.onStart()
        model.resume()
    }

    override fun onStop() {
        if (!isChangingConfigurations) model.leave()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        prompt = SystemPrompt(this) { verified -> model.authenticated(verified, ::erase) }
        val privacy = PrivacyActions(
            prompt::available, { model.begin(Challenge.CHANGE_LOCK, it, prompt) }, model::lockNow,
            { model.begin(Challenge.UNLOCK, null, prompt) },
            {
                if (model.options.value?.lock == LockDelay.OFF) erase()
                else model.begin(Challenge.ERASE, null, prompt)
            }
        )
        setContent {
            val options by model.options.collectAsStateWithLifecycle()
            val dark = when (options?.theme) {
                ThemeChoice.DARK -> true
                ThemeChoice.LIGHT -> false
                else -> isSystemInDarkTheme()
            }
            LaunchedEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(clear, clear) { dark },
                    navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.WHITE, 0xFF19211E.toInt()) { dark }
                )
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
                        settings.failed -> Failure("Settings unavailable", model::retrySettings)
                        !model.session.canShow(settings.lock) -> Locked(privacy)
                        !settings.onboarded -> Box(Modifier.safeDrawingPadding()) {
                            Welcome(rememberAccess().current, model::finishSetup)
                        }
                        else -> LedgerContent(model, settings, privacy) { chooseDocument.launch(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerContent(
    model: KharchaModel, options: Options, privacy: PrivacyActions, pick: (DocumentTask) -> Unit
) {
    val state by model.dashboard.collectAsStateWithLifecycle()
    val status by model.connection.collectAsStateWithLifecycle()
    val access = rememberAccess()
    val view = state
    when {
        view == null -> Loading()
        view.data.failed -> Failure("Encrypted ledger unavailable", model::retry)
        else -> LedgerApp(
            view, access.current, status.copy(lastSeen = view.data.lastSeen), options, model.actions,
            privacy, model.documents, pick, model::bankAlerts, access::recheck, model::theme
        )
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
