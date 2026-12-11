package app.totality

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.totality.ui.DarkScreen
import app.totality.ui.TotalityTheme
import kotlinx.coroutines.delay
import java.time.Instant

/**
 * The dark screen shown over any blocked app during a session.
 * Back does nothing; it closes itself the second the session ends.
 */
class DarkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        setContent {
            val snap by Store.state.collectAsStateWithLifecycle()
            var now by remember { mutableStateOf(Instant.now()) }
            LaunchedEffect(Unit) {
                while (true) {
                    now = Instant.now()
                    delay(1000)
                }
            }
            val state = SessionState.of(snap.session, now)
            if (state is SessionState.Active) {
                TotalityTheme(dark = true) {
                    DarkScreen(state, snap.allowedPackages, snap.domains, snap.error, onEndEarly = Store::endEarly)
                }
            } else {
                LaunchedEffect(Unit) { finish() }
            }
        }
    }
}
