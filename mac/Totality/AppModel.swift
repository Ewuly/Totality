import AppKit
import Combine
import ServiceManagement
import SwiftUI

@MainActor
final class AppModel: ObservableObject {
    // Account
    @Published private(set) var uid: String?
    @Published private(set) var email: String?

    // Shared state (from Firestore)
    @Published private(set) var session: Session?
    @Published private(set) var allowedMacApps: [String] = []
    @Published private(set) var allowedDomains: [String] = []

    // Local
    @Published private(set) var now = Date()
    @Published var chosenMinutes = 50
    @Published var errorMessage: String?
    @Published private(set) var signingIn = false

    var state: SessionState { SessionState.of(session, now: now) }
    var isSignedIn: Bool { uid != nil }

    /// False when GoogleService-Info.plist is missing: the app then only shows setup help.
    let isConfigured: Bool

    private let cloud = Cloud()
    private let blocker = Blocker()
    private let overlay = DarkOverlay()
    private let siteGuard = SiteGuard()
    private let mainWindow = MainWindowController()
    private var ticker: AnyCancellable?

    init() {
        isConfigured = Cloud.configure()
        if isConfigured {
            cloud.onAuthChange { [weak self] uid, email in
                Task { @MainActor in self?.authChanged(uid: uid, email: email) }
            }
        } else {
            errorMessage = Cloud.CloudError.missingConfig.localizedDescription
        }
        siteGuard.onProblem = { [weak self] message in self?.errorMessage = message }
        // Every second: refresh the countdown and re-apply the block. The end time is
        // known from the start, so the block lifts on time even with no network.
        ticker = Timer.publish(every: 1, on: .main, in: .common).autoconnect()
            .sink { [weak self] date in
                Task { @MainActor in
                    self?.now = date
                    self?.enforce()
                }
            }
    }

    // MARK: Windows

    func openMainWindow() {
        mainWindow.show(model: self)
    }

    func handleOpenURL(_ url: URL) {
        _ = Cloud.handle(url)
    }

    // MARK: Auth

    func signIn() {
        guard isConfigured else { return }
        let window = mainWindow.show(model: self)
        signingIn = true
        errorMessage = nil
        Task { @MainActor in
            defer { signingIn = false }
            do { try await cloud.signIn(presenting: window) } catch { errorMessage = error.localizedDescription }
        }
    }

    func signOut() {
        guard !state.isActive else { return }
        do { try cloud.signOut() } catch { errorMessage = error.localizedDescription }
    }

    private func authChanged(uid: String?, email: String?) {
        self.uid = uid
        self.email = email
        cloud.stopWatching()
        guard let uid else {
            session = nil
            allowedMacApps = []
            allowedDomains = []
            return enforce()
        }
        cloud.watch(uid: uid, onChange: { [weak self] snap in
            Task { @MainActor in
                self?.session = snap.session
                self?.allowedMacApps = snap.allowedMacApps
                self?.allowedDomains = snap.allowedDomains
                self?.enforce()
            }
        }, onError: { [weak self] error in
            Task { @MainActor in self?.errorMessage = error.localizedDescription }
        })
    }

    // MARK: Session

    func start() {
        guard let uid, Durations.isValid(chosenMinutes), !state.isActive else { return }
        let minutes = chosenMinutes
        write { try await $0.startSession(uid: uid, minutes: minutes) }
    }

    func endEarly() {
        guard let uid, state.isActive else { return }
        write { try await $0.endSessionEarly(uid: uid) }
    }

    /// Menu bar version of "end early": a plain confirmation alert.
    func confirmEndEarly() {
        let alert = NSAlert()
        alert.messageText = "End the session now?"
        alert.informativeText = "Every screen comes back on, on all your devices."
        alert.addButton(withTitle: "Keep going")
        alert.addButton(withTitle: "End now")
        NSApp.activate(ignoringOtherApps: true)
        if alert.runModal() == .alertSecondButtonReturn { endEarly() }
    }

    // MARK: Allow-list (only editable between sessions)

    func allowApp(at url: URL) {
        guard let uid, !state.isActive,
              let id = Bundle(url: url)?.bundleIdentifier,
              !allowedMacApps.contains(id)
        else { return }
        let ids = allowedMacApps + [id]
        write { try await $0.setAllowedMacApps(uid: uid, bundleIDs: ids) }
    }

    func disallowApp(_ id: String) {
        guard let uid, !state.isActive else { return }
        let ids = allowedMacApps.filter { $0 != id }
        write { try await $0.setAllowedMacApps(uid: uid, bundleIDs: ids) }
    }

    /// Adds a site from what the user typed. False if it isn't a website address.
    @discardableResult
    func allowSite(_ input: String) -> Bool {
        guard let uid, !state.isActive, let domain = Sites.normalizeDomain(input) else { return false }
        guard !allowedDomains.contains(domain) else { return true }
        let domains = Sites.cleanDomains(allowedDomains + [domain])
        write { try await $0.setAllowedDomains(uid: uid, domains: domains) }
        return true
    }

    func disallowSite(_ domain: String) {
        guard let uid, !state.isActive else { return }
        let domains = allowedDomains.filter { $0 != domain }
        write { try await $0.setAllowedDomains(uid: uid, domains: domains) }
    }

    // MARK: Enforcement — runs every second and on every change

    /// With no app and no site allowed, the whole Mac goes dark. Otherwise the screen
    /// stays usable for the allowed apps, browsers only show the allowed sites,
    /// and everything else is kept away.
    var coversScreens: Bool { allowedMacApps.isEmpty && allowedDomains.isEmpty }

    private func enforce() {
        if state.isActive {
            blocker.activate(allowing: allowedMacApps, browsers: !allowedDomains.isEmpty)
            if coversScreens {
                overlay.show(model: self)
            } else {
                overlay.hide()
                siteGuard.check(domains: allowedDomains, projectID: Cloud.projectID)
            }
        } else {
            blocker.deactivate()
            overlay.hide()
            siteGuard.reset()
        }
    }

    // MARK: Launch at login

    var launchesAtLogin: Bool {
        get { SMAppService.mainApp.status == .enabled }
        set {
            do {
                if newValue { try SMAppService.mainApp.register() } else { try SMAppService.mainApp.unregister() }
            } catch {
                errorMessage = error.localizedDescription
            }
            objectWillChange.send()
        }
    }

    // MARK: -

    /// Firestore applies writes locally at once (the listener fires immediately);
    /// the await only returns when the server confirms. So the UI never waits on it,
    /// and offline writes still take effect here and sync later. Only errors are shown.
    private func write(_ work: @escaping @MainActor (Cloud) async throws -> Void) {
        errorMessage = nil
        let cloud = cloud
        Task { @MainActor in
            do { try await work(cloud) } catch { errorMessage = error.localizedDescription }
        }
    }
}
