package np.kharcha

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var capture: Capture

    @Inject lateinit var ledger: Ledger

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            KharchaTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(edge)) {
                        val status by capture.connection.collectAsStateWithLifecycle()
                        val data by androidx.compose.runtime.remember { ledger.observe() }
                            .collectAsStateWithLifecycle(LedgerState(loading = true))
                        Tracking(rememberAccess(), status.copy(lastSeen = data.lastSeen))
                        if (data.failed) Caption("Encrypted ledger unavailable")
                        if (!data.loading && !data.failed) {
                            Fact("Recorded entries", data.rows.size.toString())
                            Fact("Awaiting review", data.rows.count { it.state == State.REVIEW }.toString())
                        }
                    }
                }
            }
        }
    }
}
