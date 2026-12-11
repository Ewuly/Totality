package app.totality

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Same cases as tests/sites.test.ts (web) and mac/TotalityTests/SitesTests.swift.
class SitesTest {
    @Test fun normalizes() {
        mapOf(
            "youtube.com" to "youtube.com",
            "  YouTube.COM " to "youtube.com",
            "https://www.youtube.com/watch?v=1" to "youtube.com",
            "http://docs.google.com:443/document/d/x" to "docs.google.com",
            "m.youtube.com/" to "m.youtube.com",
            "*.reddit.com" to "reddit.com",
            "example.com." to "example.com",
            "user:pw@example.com" to "example.com",
            "news.ycombinator.com#top" to "news.ycombinator.com",
        ).forEach { (input, out) -> assertEquals(input, out, Sites.normalizeDomain(input)) }
    }

    @Test fun rejectsNonDomains() {
        listOf("", "localhost", "cats and dogs", "search terms", "chrome://newtab", "-bad-.com", "a..b")
            .forEach { assertNull(it, Sites.normalizeDomain(it)) }
    }

    private val list = listOf("google.com", "notion.so", "docs.github.com")

    @Test fun allowsDomainAndSubdomains() {
        assertTrue(Sites.isAllowedHost("google.com", list))
        assertTrue(Sites.isAllowedHost("www.google.com", list))
        assertTrue(Sites.isAllowedHost("docs.google.com", list))
        assertTrue(Sites.isAllowedHost("www.notion.so", list))
    }

    @Test fun refusesParentsAndLookAlikes() {
        assertFalse(Sites.isAllowedHost("github.com", list))
        assertFalse(Sites.isAllowedHost("notgoogle.com", list))
        assertFalse(Sites.isAllowedHost("google.com.evil.io", list))
        assertFalse(Sites.isAllowedHost("cats", list))
    }

    @Test fun emptyListBlocksAllButGoogleSignIn() {
        assertFalse(Sites.isAllowedHost("youtube.com", emptyList()))
        assertTrue(Sites.isAllowedHost("accounts.google.com", emptyList()))
    }

    @Test fun checksUrls() {
        assertTrue(Sites.isAllowedUrl("https://docs.google.com/x", listOf("google.com")))
        assertFalse(Sites.isAllowedUrl("https://www.youtube.com/", listOf("google.com")))
        assertFalse(Sites.isAllowedUrl("HTTP://YOUTUBE.COM", emptyList()))
        listOf("about:blank", "chrome://newtab/", "favorites://", "file:///Users/me/a.html", "")
            .forEach { assertTrue(it, Sites.isAllowedUrl(it, emptyList())) }
    }

    @Test fun cleans() {
        assertEquals(
            listOf("docs.google.com", "notion.so"),
            Sites.cleanDomains(listOf("https://www.Notion.so/x", "notion.so", "cats", "docs.google.com")),
        )
    }

    @Test fun blockPage() {
        assertEquals("https://my-proj.web.app/blocked?site=youtube.com", Sites.blockPageUrl("my-proj", "youtube.com"))
        assertTrue(Sites.isAllowedHost("my-proj.web.app", Sites.blockPageHosts("my-proj")))
    }

    // Android only: what browsers show in their address bar.
    @Test fun readsAddressBars() {
        assertEquals("m.youtube.com", Sites.addressBarHost("m.youtube.com/watch?v=1"))
        assertEquals("docs.google.com", Sites.addressBarHost("https://docs.google.com/document"))
        assertEquals("reddit.com", Sites.addressBarHost("reddit.com"))
        assertNull(Sites.addressBarHost(""))
        assertNull(Sites.addressBarHost("chrome://settings"))
        assertNull(Sites.addressBarHost("cute cats"))
        assertNull(Sites.addressBarHost("Search or type URL"))
    }
}
