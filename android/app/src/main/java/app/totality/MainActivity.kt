package app.totality

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.totality.ui.AllowListScreen
import app.totality.ui.DarkScreen
import app.totality.ui.IdleScreen
import app.totality.ui.SetupScreen
import app.totality.ui.SignInScreen
import app.totality.ui.TotalityTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App(this) }
    }
}

@Composable
private fun App(activity: ComponentActivity) {
    val snap by Store.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(1000)
        }
    }

    // Re-checked every time the user comes back from system settings.
    val context = LocalContext.current
    var serviceOn by remember { mutableStateOf(isBlockerEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        serviceOn = isBlockerEnabled(context)
        onPauseOrDispose { }
    }

    var editingAllowList by remember { mutableStateOf(false) }
    var signingIn by remember { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }

    val state = SessionState.of(snap.session, now)
    val dark = state is SessionState.Active
    LaunchedEffect(dark) {
        val bars = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        activity.enableEdgeToEdge(bars, bars)
    }

    TotalityTheme(dark = dark) {
        when {
            snap.uid == null -> SignInScreen(
                busy = signingIn,
                error = signInError,
                onSignIn = {
                    signingIn = true
                    signInError = null
                    scope.launch {
                        runCatching { Store.signIn(activity) }.onFailure { e ->
                            signInError = when (e) {
                                // Closing the account picker is not an error worth showing.
                                is GetCredentialCancellationException -> null
                                is NoCredentialException -> "No Google account on this phone. Add one in Settings, then try again."
                                else -> e.localizedMessage ?: "Sign-in failed."
                            }
                        }
                        signingIn = false
                    }
                },
            )

            state is SessionState.Active -> DarkScreen(state, snap.allowedPackages, snap.domains, snap.error, onEndEarly = Store::endEarly)

            !serviceOn -> SetupScreen(
                onOpenAccessibility = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                onOpenAppInfo = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                },
                showRestrictedHint = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            )

            editingAllowList -> {
                BackHandler { editingAllowList = false }
                AllowListScreen(
                    initialApps = snap.allowedPackages.toSet(),
                    initialDomains = snap.domains,
                    onSave = { apps, domains ->
                        Store.setAllowed(apps.sorted())
                        Store.setDomains(domains)
                        editingAllowList = false
                    },
                    onCancel = { editingAllowList = false },
                )
            }

            else -> IdleScreen(
                email = snap.email,
                allowedCount = snap.allowedPackages.size,
                siteCount = snap.domains.size,
                error = snap.error,
                onStart = Store::start,
                onEditAllowList = { editingAllowList = true },
                onSignOut = Store::signOut,
                onDismissError = Store::clearError,
            )
        }
    }
}

/** True when the user has switched Totality on in Settings › Accessibility. */
fun isBlockerEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?: return false
    val me = ComponentName(context, BlockerService::class.java)
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
}
