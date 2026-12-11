import XCTest

// Same cases as tests/sites.test.ts on the web side. Change them together.
final class SitesTests: XCTestCase {
    func testNormalizeDomain() {
        let cases: [(String, String)] = [
            ("youtube.com", "youtube.com"),
            ("  YouTube.COM ", "youtube.com"),
            ("https://www.youtube.com/watch?v=1", "youtube.com"),
            ("http://docs.google.com:443/document/d/x", "docs.google.com"),
            ("m.youtube.com/", "m.youtube.com"),
            ("*.reddit.com", "reddit.com"),
            ("example.com.", "example.com"),
            ("user:pw@example.com", "example.com"),
            ("news.ycombinator.com#top", "news.ycombinator.com"),
        ]
        for (input, out) in cases {
            XCTAssertEqual(Sites.normalizeDomain(input), out, input)
        }
    }

    func testNormalizeDomainRejects() {
        for input in ["", "localhost", "cats and dogs", "search terms", "chrome://newtab", "-bad-.com", "a..b"] {
            XCTAssertNil(Sites.normalizeDomain(input), input)
        }
    }

    let list = ["google.com", "notion.so", "docs.github.com"]

    func testAllowsListedDomainAndSubdomains() {
        XCTAssertTrue(Sites.isAllowedHost("google.com", list))
        XCTAssertTrue(Sites.isAllowedHost("www.google.com", list))
        XCTAssertTrue(Sites.isAllowedHost("docs.google.com", list))
        XCTAssertTrue(Sites.isAllowedHost("www.notion.so", list))
    }

    func testDoesNotAllowParentOrLookAlike() {
        XCTAssertFalse(Sites.isAllowedHost("github.com", list))
        XCTAssertFalse(Sites.isAllowedHost("notgoogle.com", list))
        XCTAssertFalse(Sites.isAllowedHost("google.com.evil.io", list))
    }

    func testEmptyListBlocksAllButGoogleSignIn() {
        XCTAssertFalse(Sites.isAllowedHost("youtube.com", []))
        XCTAssertTrue(Sites.isAllowedHost("accounts.google.com", []))
    }

    func testRejectsNonHosts() {
        XCTAssertFalse(Sites.isAllowedHost("cats", list))
    }

    func testIsAllowedUrlChecksWebPages() {
        XCTAssertTrue(Sites.isAllowedUrl("https://docs.google.com/x", ["google.com"]))
        XCTAssertFalse(Sites.isAllowedUrl("https://www.youtube.com/", ["google.com"]))
        XCTAssertFalse(Sites.isAllowedUrl("HTTP://YOUTUBE.COM", []))
    }

    func testIsAllowedUrlLetsBrowserPagesThrough() {
        for u in ["about:blank", "chrome://newtab/", "favorites://", "file:///Users/me/a.html", ""] {
            XCTAssertTrue(Sites.isAllowedUrl(u, []), u)
        }
    }

    func testCleanDomains() {
        XCTAssertEqual(
            Sites.cleanDomains(["https://www.Notion.so/x", "notion.so", "cats", "docs.google.com"]),
            ["docs.google.com", "notion.so"]
        )
    }

    func testBlockPage() {
        XCTAssertEqual(Sites.blockPageUrl(projectID: "my-proj", host: "youtube.com"),
                       "https://my-proj.web.app/blocked?site=youtube.com")
        XCTAssertTrue(Sites.isAllowedHost("my-proj.web.app", Sites.blockPageHosts(projectID: "my-proj")))
    }
}
