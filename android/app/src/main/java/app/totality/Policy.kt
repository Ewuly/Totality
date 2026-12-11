package app.totality

import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager

/** What stays usable during a session. Everything else, including the home screen, goes dark. */
object Policy {
    /** System surfaces that must keep working: calls, emergencies, keyboards, system dialogs. */
    private val system = setOf(
        "android",
        "com.android.systemui",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.gms", // account and Play services dialogs
    )

    /**
     * Browsers don't follow the app list: with allowed sites, the browsers Totality can
     * check are on (and filtered site by site); every other browser stays off.
     */
    fun allowedPackages(context: Context, userAllowed: Collection<String>, domains: Collection<String>): Set<String> = buildSet {
        val browsers = Browsers.installed(context)
        add(context.packageName)
        addAll(system)
        addAll(userAllowed - browsers)
        if (domains.isNotEmpty()) addAll(browsers.filter(Browsers::isSupported))
        dialerPackage(context)?.let(::add)
        addAll(inputMethods(context))
    }

    /**
     * Windows that float over the app in front (keyboard, notification shade) rather than
     * replacing it. They never count as "the app in front".
     */
    fun isOverlay(context: Context, pkg: String): Boolean =
        pkg == "com.android.systemui" || pkg in inputMethods(context)

    private fun inputMethods(context: Context): List<String> =
        context.getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.map { it.packageName }.orEmpty()

    /** Null on devices without telephony (some tablets). */
    fun dialerPackage(context: Context): String? =
        runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()

    /** Opens the phone app's keypad — always reachable from the dark screen. */
    fun dialIntent(): Intent = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
