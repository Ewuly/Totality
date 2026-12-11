package app.totality

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.SystemClock

/**
 * Browsers whose address bar Totality can read, and so filter site by site.
 * Every other app that opens web links is a browser Totality can't check:
 * it stays blocked during sessions.
 */
object Browsers {
    /** Package → view id of its address bar (as `package:id/<name>`). */
    private val addressBars: Map<String, String> = buildMap {
        // Chromium family
        listOf(
            "com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
            "com.brave.browser", "com.brave.browser_beta", "com.microsoft.emmx",
            "com.vivaldi.browser", "com.kiwibrowser.browser",
        ).forEach { put(it, "url_bar") }
        listOf("com.sec.android.app.sbrowser", "com.sec.android.app.sbrowser.beta")
            .forEach { put(it, "location_bar_edit_text") }
        listOf("org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix")
            .forEach { put(it, "mozac_browser_toolbar_url_view") }
        put("com.duckduckgo.mobile.android", "omnibarTextInput")
        put("com.opera.browser", "url_field")
    }

    fun isSupported(pkg: String) = pkg in addressBars

    fun addressBarId(pkg: String): String? = addressBars[pkg]?.let { "$pkg:id/$it" }

    private var cached: Set<String> = emptySet()
    private var cachedAt = 0L

    /** Every installed app that opens web links (refreshed at most every 30 s). */
    fun installed(context: Context): Set<String> {
        val now = SystemClock.elapsedRealtime()
        if (cachedAt != 0L && now - cachedAt < 30_000) return cached
        val view = Intent(Intent.ACTION_VIEW, "https://example.com/".toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
        cached = context.packageManager.queryIntentActivities(view, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName }
            .toSet()
        cachedAt = now
        return cached
    }

    /** The browser the dark screen opens allowed sites in: the default one if Totality can filter it. */
    fun preferred(context: Context): String? {
        val view = Intent(Intent.ACTION_VIEW, "https://example.com/".toUri())
        val default = context.packageManager.resolveActivity(view, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        if (default != null && isSupported(default)) return default
        return installed(context).firstOrNull(::isSupported)
    }
}
