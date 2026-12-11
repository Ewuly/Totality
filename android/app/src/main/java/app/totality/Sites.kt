package app.totality

import java.net.URLEncoder

/**
 * Which websites stay reachable during a session. Mirrors web/src/sites.ts and
 * mac/Totality/Sites.swift (same cases in the tests).
 *
 * During a session a browser only shows the sites in allow.domains; an empty list
 * means no web at all. A domain also allows its subdomains.
 */
object Sites {
    /** Reachable in every session, so allowed Google sites can still sign you in. */
    val alwaysAllowed = listOf("accounts.google.com")

    private const val LABEL = "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"
    private val domain = Regex("^(?=.{1,253}$)$LABEL(?:\\.$LABEL)+$")

    /** "https://www.YouTube.com/watch?v=1" → "youtube.com". Null if it isn't a domain. */
    fun normalizeDomain(input: String): String? {
        var s = input.trim().lowercase()
        s = s.replace(Regex("^[a-z][a-z0-9+.-]*://"), "")
        s = s.split('/', '?', '#', limit = 2)[0]
        s = s.replace(Regex("^[^@]*@"), "")
        s = s.replace(Regex(":\\d*$"), "")
        s = s.removeSuffix(".")
        s = s.removePrefix("*.").removePrefix("www.")
        return if (domain.matches(s)) s else null
    }

    fun isAllowedHost(host: String, domains: Collection<String>): Boolean {
        val h = normalizeDomain(host) ?: return false
        return (domains + alwaysAllowed).any { d ->
            val n = normalizeDomain(d)
            n != null && (h == n || h.endsWith(".$n"))
        }
    }

    /** Full URLs: only web pages are checked; the browser's own pages always pass. */
    fun isAllowedUrl(url: String, domains: Collection<String>): Boolean {
        val m = Regex("^(https?)://([^/?#]*)", RegexOption.IGNORE_CASE).find(url.trim()) ?: return true
        return isAllowedHost(m.groupValues[2], domains)
    }

    /**
     * What a browser's address bar shows ("youtube.com/watch?v=1", "https://…", "chrome://…",
     * or search words). Returns the site to check, or null when there is nothing to check.
     */
    fun addressBarHost(text: String): String? {
        val t = text.trim()
        if (t.isEmpty() || t.any(Char::isWhitespace)) return null
        val scheme = Regex("^([a-z][a-z0-9+.-]*):", RegexOption.IGNORE_CASE).find(t)?.groupValues?.get(1)?.lowercase()
        if (scheme != null && scheme != "http" && scheme != "https" && t.contains("://")) return null
        return normalizeDomain(t)
    }

    fun cleanDomains(inputs: Collection<String>): List<String> =
        inputs.mapNotNull(::normalizeDomain).distinct().sorted().take(200)

    fun blockPageUrl(projectId: String, host: String): String =
        "https://$projectId.web.app/blocked?site=${URLEncoder.encode(host, "UTF-8")}"

    fun blockPageHosts(projectId: String): List<String> = listOf("$projectId.web.app", "$projectId.firebaseapp.com")
}
