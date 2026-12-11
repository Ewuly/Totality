import Foundation

// Which websites stay reachable during a session. Pure logic, the same as
// web/src/sites.ts and android/.../Sites.kt (same cases in their tests).
//
// The rule, on every device: during a session a browser only shows the sites in
// allow.domains. An empty list means no web at all. A domain also allows its
// subdomains: "google.com" allows "docs.google.com", not the other way round.
enum Sites {
    /// Reachable in every session, so allowed Google sites can still sign you in.
    static let alwaysAllowed = ["accounts.google.com"]

    private static let domainPattern: NSRegularExpression = {
        let label = "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"
        return try! NSRegularExpression(pattern: "^(?=.{1,253}$)\(label)(?:\\.\(label))+$")
    }()

    /// "https://www.YouTube.com/watch?v=1" → "youtube.com". Accepts what people type
    /// or what a browser shows. Nil if it isn't a domain.
    static func normalizeDomain(_ input: String) -> String? {
        var s = input.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        s = replacing(s, #"^[a-z][a-z0-9+.-]*://"#)              // scheme
        if let cut = s.firstIndex(where: { "/?#".contains($0) }) { // path, query, fragment
            s = String(s[..<cut])
        }
        s = replacing(s, "^[^@]*@")                                // user:password@
        s = replacing(s, #":\d*$"#)                                 // port
        s = replacing(s, #"\.$"#)                                   // trailing dot
        s = replacing(s, #"^\*\."#)
        s = replacing(s, #"^www\."#)
        return matches(domainPattern, s) ? s : nil
    }

    /// True if `host` is one of `domains` or a subdomain of one. Both sides are normalized.
    static func isAllowedHost(_ host: String, _ domains: [String]) -> Bool {
        guard let h = normalizeDomain(host) else { return false }
        return (domains + alwaysAllowed).contains { d in
            guard let n = normalizeDomain(d) else { return false }
            return h == n || h.hasSuffix("." + n)
        }
    }

    private static let webURL = try! NSRegularExpression(
        pattern: "^(https?)://([^/?#]*)", options: [.caseInsensitive])

    /// A full URL from a browser tab. Only web pages are checked: the browser's own
    /// pages (new tab, settings, about:blank, files) always pass.
    static func isAllowedUrl(_ url: String, _ domains: [String]) -> Bool {
        let s = url.trimmingCharacters(in: .whitespacesAndNewlines)
        let ns = s as NSString
        guard let m = webURL.firstMatch(in: s, range: NSRange(location: 0, length: ns.length)) else { return true }
        return isAllowedHost(ns.substring(with: m.range(at: 2)), domains)
    }

    /// Cleans a user-edited list: normalized, no duplicates, sorted, at most 200.
    static func cleanDomains(_ inputs: [String]) -> [String] {
        Array(Set(inputs.compactMap(normalizeDomain)).sorted().prefix(200))
    }

    /// Where a blocked tab is sent: the website's /blocked page.
    static func blockPageUrl(projectID: String, host: String) -> String {
        // Same characters as JavaScript's encodeURIComponent leaves alone.
        let unreserved = CharacterSet(
            charactersIn: "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.!~*'()")
        let site = host.addingPercentEncoding(withAllowedCharacters: unreserved) ?? ""
        return "https://\(projectID).web.app/blocked?site=\(site)"
    }

    /// The block page itself must never be blocked.
    static func blockPageHosts(projectID: String) -> [String] {
        ["\(projectID).web.app", "\(projectID).firebaseapp.com"]
    }

    // MARK: -

    private static func replacing(_ s: String, _ pattern: String) -> String {
        s.replacingOccurrences(of: pattern, with: "", options: .regularExpression)
    }

    private static func matches(_ re: NSRegularExpression, _ s: String) -> Bool {
        re.firstMatch(in: s, range: NSRange(location: 0, length: (s as NSString).length)) != nil
    }
}
