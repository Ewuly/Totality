package app.totality

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Watches which app is in front. During a session, anything that isn't allowed
 * (the home screen included) is covered by [DarkActivity] at once.
 *
 * Android keeps an enabled accessibility service running, which is also what keeps
 * the Firestore listener alive in the background: a session started on the Mac or
 * the web reaches the phone without push notifications.
 */
class BlockerService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var foreground: String? = null

    override fun onServiceConnected() {
        Store.start()
        // A session that starts while an app is open covers it straight away.
        scope.launch {
            Store.state.collectLatest { maybeBlock(foreground) }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // The keyboard or the shade opening over an app doesn't change which app is in front:
        // a session started from another device must still cover that app.
        if (Policy.isOverlay(this, pkg)) return
        foreground = pkg
        maybeBlock(pkg)
    }

    private fun maybeBlock(pkg: String?) {
        if (pkg == null || !Store.isActive()) return
        val allowed = Policy.allowedPackages(this, Store.state.value.allowedPackages)
        if (pkg in allowed) return
        startActivity(
            Intent(this, DarkActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
        )
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
