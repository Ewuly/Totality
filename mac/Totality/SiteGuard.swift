import AppKit

/// Keeps browsers on the allowed sites during a session.
///
/// About once a second, it asks each running browser (by AppleScript) for the
/// address of every tab, and sends any tab on a site that isn't allowed to the
/// website's /blocked page. Only browsers that are already running are asked:
/// nothing is ever launched. The first time, macOS asks for permission to control
/// each browser (System Settings › Privacy & Security › Automation).
///
/// Browsers that can't be asked (Firefox and others) are kept closed by `Blocker`.
@MainActor
final class SiteGuard {
    /// Which AppleScript dictionary the browser speaks (both name tabs and URLs the same way).
    enum Kind {
        case safari, chromium
    }

    /// Browsers whose tabs Totality can read and redirect.
    static let supported: [String: Kind] = [
        "com.apple.Safari": .safari,
        "com.apple.SafariTechnologyPreview": .safari,
        "com.google.Chrome": .chromium,
        "com.google.Chrome.beta": .chromium,
        "com.google.Chrome.dev": .chromium,
        "com.google.Chrome.canary": .chromium,
        "com.brave.Browser": .chromium,
        "com.microsoft.edgemac": .chromium,
        "com.vivaldi.Vivaldi": .chromium,
        "company.thebrowser.Browser": .chromium, // Arc
    ]

    /// Short, user-facing problems (e.g. a browser we aren't allowed to control).
    var onProblem: (@MainActor (String) -> Void)?

    // Scripts run one batch at a time on this queue, never on the main thread:
    // a busy browser can take a while to answer an Apple Event.
    private let queue = DispatchQueue(label: "app.totality.siteguard")
    private var running = false
    private var reported: Set<String> = []

    /// Called every second while a session runs and the Mac isn't fully dark.
    func check(domains: [String], projectID: String?) {
        guard !running, let projectID else { return }
        let targets: [Target] = NSWorkspace.shared.runningApplications.compactMap { app in
            guard !app.isTerminated, let id = app.bundleIdentifier, let kind = Self.supported[id] else { return nil }
            return Target(bundleID: id, name: app.localizedName ?? id, kind: kind)
        }
        guard !targets.isEmpty else { return }

        let allowed = domains + Sites.blockPageHosts(projectID: projectID)
        running = true
        queue.async { [weak self] in
            var denied: [Target] = []
            for target in targets {
                if let error = Self.enforce(target, allowed: allowed, projectID: projectID), Self.notPermitted.contains(error) {
                    denied.append(target)
                }
            }
            Task { @MainActor in self?.finished(denied: denied) }
        }
    }

    /// Between sessions: forget which problems were already shown.
    func reset() {
        reported = []
    }

    private func finished(denied: [Target]) {
        running = false
        for target in denied where !reported.contains(target.bundleID) {
            reported.insert(target.bundleID)
            onProblem?("Allow Totality to control \(target.name) in System Settings › Privacy & Security › Automation.")
        }
    }

    // MARK: - Off the main thread

    struct Target: Sendable {
        let bundleID: String
        let name: String
        let kind: Kind
    }

    /// errAEEventNotPermitted / errAEEventWouldRequireUserConsent: no Automation permission.
    nonisolated private static let notPermitted: Set<Int> = [-1743, -1744]

    /// Checks one browser. Returns the AppleScript error number, or nil if all went well.
    nonisolated private static func enforce(_ target: Target, allowed: [String], projectID: String) -> Int? {
        let (urls, error) = run(readScript(target))
        if let error { return error }
        guard let windows = urls else { return nil }

        // Collect the blocked tabs, then redirect them all in one script. Each change
        // first re-checks the tab's address, in case tabs moved in between.
        var lines: [String] = []
        for w in 0..<windows.numberOfItems {
            guard let tabs = windows.atIndex(w + 1) else { continue } // 0 items unless it's a list
            for t in 0..<tabs.numberOfItems {
                guard let url = tabs.atIndex(t + 1)?.stringValue, !Sites.isAllowedUrl(url, allowed) else { continue }
                let host = Self.host(of: url)
                let block = Sites.blockPageUrl(projectID: projectID, host: host)
                let tab = "tab \(t + 1) of window \(w + 1)"
                lines.append("""
                    try
                        if (URL of \(tab)) is "\(escape(url))" then set URL of \(tab) to "\(escape(block))"
                    end try
                """)
            }
        }
        guard !lines.isEmpty else { return nil }
        let script = wrap(target.bundleID, lines.joined(separator: "\n"))
        return run(script).1
    }

    /// Returns a list (one item per window) of lists of tab URLs.
    nonisolated private static func readScript(_ target: Target) -> String {
        // Both dictionaries name it the same way; windows without tabs give an empty list.
        wrap(target.bundleID, """
                set out to {}
                repeat with w in windows
                    try
                        set end of out to (URL of every tab of w)
                    on error
                        set end of out to {}
                    end try
                end repeat
                return out
        """)
    }

    /// `tell application id` resolves the browser by bundle ID, whatever its name.
    nonisolated private static func wrap(_ bundleID: String, _ body: String) -> String {
        """
        with timeout of 2 seconds
            tell application id "\(escape(bundleID))"
        \(body)
            end tell
        end timeout
        """
    }

    nonisolated private static func run(_ source: String) -> (NSAppleEventDescriptor?, Int?) {
        guard let script = NSAppleScript(source: source) else { return (nil, nil) }
        var info: NSDictionary?
        let result = script.executeAndReturnError(&info)
        if let info {
            return (nil, (info[NSAppleScript.errorNumber] as? NSNumber)?.intValue ?? -1)
        }
        return (result, nil)
    }

    nonisolated private static func host(of url: String) -> String {
        URL(string: url)?.host ?? Sites.normalizeDomain(url) ?? ""
    }

    nonisolated private static func escape(_ s: String) -> String {
        s.replacingOccurrences(of: "\\", with: "\\\\").replacingOccurrences(of: "\"", with: "\\\"")
    }
}
