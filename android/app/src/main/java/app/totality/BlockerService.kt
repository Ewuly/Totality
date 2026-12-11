package app.totality

import android.accessibilityservice.AccessibilityService
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import android.os.SystemClock
import android.provider.Browser
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Watches which app is in front. During a session, anything that isn't allowed
 * (the home screen included) is covered by [DarkActivity] at once. In the browsers
 * it can read, it also checks the address bar and sends sites that are off to the
 * block page.
 *
 * Android keeps an enabled accessibility service running, which is also what keeps
 * the Firestore listener alive in the background: a session started on the Mac or
 * the web reaches the phone without push notifications.
 */
class BlockerService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var foreground: String? = null
    private var pendingCheck: Job? = null
    private var lastRedirect: Pair<String, Long>? = null

    override fun onServiceConnected() {
        Store.start()
        // A session that starts while an app is open covers it straight away.
        scope.launch {
            Store.state.collectLatest { enforce(foreground) }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                // The keyboard or the shade opening over an app doesn't change which app is in front:
                // a session started from another device must still cover that app.
                if (Policy.isOverlay(this, pkg)) return
                foreground = pkg
                enforce(pkg)
            }
            // A page loading or the address bar changing in the browser in front.
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ->
                if (pkg == foreground && Browsers.isSupported(pkg)) scheduleSiteCheck(pkg)
            else -> Unit
        }
    }

    private fun enforce(pkg: String?) {
        if (pkg == null || !Store.isActive()) return
        val snap = Store.state.value
        if (pkg !in Policy.allowedPackages(this, snap.allowedPackages, snap.domains)) {
            startActivity(
                Intent(this, DarkActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
            )
        } else if (Browsers.isSupported(pkg)) {
            scheduleSiteCheck(pkg)
        }
    }

    // Content changes arrive in bursts while a page loads: check once things settle.
    private fun scheduleSiteCheck(pkg: String) {
        if (pendingCheck?.isActive == true) return
        pendingCheck = scope.launch {
            delay(250)
            checkSite(pkg)
        }
    }

    private fun checkSite(pkg: String) {
        if (!Store.isActive() || foreground != pkg) return
        val host = addressBarText(pkg)?.let(Sites::addressBarHost) ?: return
        val project = Store.projectId
        val allowed = Store.state.value.domains + project?.let(Sites::blockPageHosts).orEmpty()
        if (Sites.isAllowedHost(host, allowed)) return

        // The browser keeps showing the old address for a moment after the redirect.
        val now = SystemClock.elapsedRealtime()
        lastRedirect?.let { (h, t) -> if (h == host && now - t < 3_000) return }
        lastRedirect = host to now

        val target = project?.let { Sites.blockPageUrl(it, host) } ?: "about:blank"
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, target.toUri())
                    .setPackage(pkg)
                    // Same app id each time: the browser reuses one tab instead of opening new ones.
                    .putExtra(Browser.EXTRA_APPLICATION_ID, packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: ActivityNotFoundException) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    /** The address bar's text, unless the user is typing in it. */
    private fun addressBarText(pkg: String): String? {
        val id = Browsers.addressBarId(pkg) ?: return null
        val root = rootInActiveWindow ?: return null
        if (root.packageName?.toString() != pkg) return null
        val bar: AccessibilityNodeInfo = root.findAccessibilityNodeInfosByViewId(id).firstOrNull() ?: return null
        if (bar.isFocused || bar.isShowingHintText) return null
        return bar.text?.toString()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
