import AppKit
import SwiftUI

/// The sign-in / settings window, managed by hand rather than as a SwiftUI `Window`
/// scene, so it never opens by itself at launch and always gives Google Sign-In
/// a real window to attach to.
@MainActor
final class MainWindowController {
    private var window: NSWindow?

    @discardableResult
    func show(model: AppModel) -> NSWindow {
        let w = window ?? makeWindow(model: model)
        window = w
        NSApp.activate(ignoringOtherApps: true)
        w.makeKeyAndOrderFront(nil)
        return w
    }

    private func makeWindow(model: AppModel) -> NSWindow {
        let w = NSWindow(contentViewController: NSHostingController(rootView: MainWindow(model: model)))
        w.title = "Totality"
        w.styleMask = [.titled, .closable]
        w.isReleasedWhenClosed = false
        w.center()
        return w
    }
}

/// Owns the model, blocks ⌘Q during a session, and forwards Google sign-in URLs.
@MainActor
final class AppDelegate: NSObject, NSApplicationDelegate, ObservableObject {
    let model = AppModel()

    /// Set when macOS is logging out, restarting or shutting down: never block that.
    nonisolated(unsafe) private var systemIsPoweringOff = false
    private var powerObserver: NSObjectProtocol?

    func applicationDidFinishLaunching(_ notification: Notification) {
        powerObserver = NSWorkspace.shared.notificationCenter.addObserver(
            forName: NSWorkspace.willPowerOffNotification, object: nil, queue: .main
        ) { [weak self] _ in
            self?.systemIsPoweringOff = true
        }
    }

    /// ⌘Q and "Quit" can't end Totality mid-session (the session itself can be ended
    /// early with the 3-second hold). Logout, restart and shutdown always go through.
    func applicationShouldTerminate(_ sender: NSApplication) -> NSApplication.TerminateReply {
        if model.state.isActive && !systemIsPoweringOff { return .terminateCancel }
        return .terminateNow
    }

    func application(_ application: NSApplication, open urls: [URL]) {
        urls.forEach { model.handleOpenURL($0) }
    }
}
