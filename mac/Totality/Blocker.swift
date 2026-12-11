import AppKit

/// Keeps every app except the allowed ones out of reach while a session runs.
///
/// - Apps already open when the session starts are hidden, not quit:
///   nothing unsaved is lost.
/// - Apps launched during the session are quit straight away (they had no open work).
/// - Any blocked app that comes to the front is hidden again.
///
/// Only regular apps (with a Dock icon) are touched. Menu bar utilities,
/// background agents and system processes are left alone.
///
/// Browsers: the ones `SiteGuard` can keep on the allowed sites are usable when the
/// user allowed them, or allowed any site. Browsers it can't check (Firefox and
/// others) are always blocked during a session, even if the user allowed them.
@MainActor
final class Blocker {
    /// Always usable: Totality itself, the Finder, and FaceTime (calls on a Mac go through it).
    static let alwaysAllowed: Set<String> = [
        Bundle.main.bundleIdentifier ?? "",
        "com.apple.finder",
        "com.apple.FaceTime",
    ]

    private(set) var isActive = false
    private var allowed: Set<String> = []
    private var unfilterable: Set<String> = []
    private var observers: [NSObjectProtocol] = []

    func activate(allowing userAllowed: [String], browsers allowBrowsers: Bool) {
        var next = Self.alwaysAllowed.union(userAllowed)
        if allowBrowsers { next.formUnion(SiteGuard.supported.keys) }
        if !isActive { unfilterable = Self.unfilterableBrowsers() } // looked up once per session
        allowed = next.subtracting(unfilterable)
        guard !isActive else { return sweep() }
        isActive = true

        let center = NSWorkspace.shared.notificationCenter
        observers = [
            center.addObserver(forName: NSWorkspace.didLaunchApplicationNotification, object: nil, queue: .main) {
                [weak self] note in
                guard let app = note.userInfo?[NSWorkspace.applicationUserInfoKey] as? NSRunningApplication else { return }
                Task { @MainActor in self?.handleLaunch(app) }
            },
            center.addObserver(forName: NSWorkspace.didActivateApplicationNotification, object: nil, queue: .main) {
                [weak self] note in
                guard let app = note.userInfo?[NSWorkspace.applicationUserInfoKey] as? NSRunningApplication else { return }
                Task { @MainActor in self?.handleActivate(app) }
            },
        ]
        sweep()
    }

    func deactivate() {
        guard isActive else { return }
        isActive = false
        observers.forEach { NSWorkspace.shared.notificationCenter.removeObserver($0) }
        observers = []
    }

    // MARK: -

    /// Every app that opens web pages, minus those SiteGuard can check.
    private static func unfilterableBrowsers() -> Set<String> {
        guard let probe = URL(string: "https://example.com") else { return [] }
        let ids = NSWorkspace.shared.urlsForApplications(toOpen: probe).compactMap { Bundle(url: $0)?.bundleIdentifier }
        return Set(ids).subtracting(SiteGuard.supported.keys).subtracting(alwaysAllowed)
    }

    private func isBlocked(_ app: NSRunningApplication) -> Bool {
        guard app.activationPolicy == .regular,
              app.processIdentifier != ProcessInfo.processInfo.processIdentifier,
              let id = app.bundleIdentifier
        else { return false }
        return !allowed.contains(id)
    }

    /// Hide everything blocked that is already open.
    private func sweep() {
        for app in NSWorkspace.shared.runningApplications where isBlocked(app) && !app.isHidden {
            app.hide()
        }
    }

    private func handleLaunch(_ app: NSRunningApplication) {
        guard isActive, isBlocked(app) else { return }
        app.hide()
        app.terminate()
    }

    private func handleActivate(_ app: NSRunningApplication) {
        guard isActive, isBlocked(app) else { return }
        app.hide()
    }
}
