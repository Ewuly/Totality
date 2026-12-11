import AppKit
import SwiftUI

/// "Every screen goes dark": a black window over every display, above every app,
/// with the eclipse and the time left. Used when nothing is allowed on the Mac.
@MainActor
final class DarkOverlay {
    private var windows: [NSWindow] = []
    private var screenObserver: NSObjectProtocol?
    private weak var model: AppModel?
    private(set) var isShown = false

    func show(model: AppModel) {
        self.model = model
        guard !isShown else { return }
        isShown = true
        build()
        if let screenObserver { NotificationCenter.default.removeObserver(screenObserver) }
        screenObserver = NotificationCenter.default.addObserver(
            forName: NSApplication.didChangeScreenParametersNotification, object: nil, queue: .main
        ) { [weak self] _ in
            Task { @MainActor in self?.rebuild() }
        }
        // Best effort: since macOS 14 the system may refuse to bring a background app
        // forward. The black windows still cover every screen either way.
        NSApp.activate(ignoringOtherApps: true)
        // Hide the Dock and menu bar and disable Cmd-Tab while Totality is in front.
        // Force Quit (⌥⌘⎋, or hold ⌥⇧⌘⎋) stays available on purpose.
        NSApp.presentationOptions = [.hideDock, .hideMenuBar, .disableProcessSwitching, .disableHideApplication]
    }

    func hide() {
        guard isShown else { return }
        isShown = false
        if let screenObserver { NotificationCenter.default.removeObserver(screenObserver) }
        screenObserver = nil
        windows.forEach { $0.orderOut(nil) }
        windows = []
        NSApp.presentationOptions = []
    }

    private func rebuild() {
        guard isShown else { return }
        windows.forEach { $0.orderOut(nil) }
        windows = []
        build()
    }

    private func build() {
        guard let model else { return }
        for (index, screen) in NSScreen.screens.enumerated() {
            let w = OverlayWindow(contentRect: screen.frame, styleMask: .borderless, backing: .buffered, defer: false)
            w.setFrame(screen.frame, display: true)
            w.level = .screenSaver
            w.collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary, .stationary, .ignoresCycle]
            w.backgroundColor = NSColor(Brand.umbra)
            w.isOpaque = true
            w.hasShadow = false
            w.isReleasedWhenClosed = false
            // Every screen gets the timer and the hold button, so there is always a way
            // to end early whatever display is unplugged or rearranged.
            w.contentView = NSHostingView(rootView: OverlayView(model: model))
            w.orderFrontRegardless()
            if index == 0 { w.makeKey() }
            windows.append(w)
        }
    }
}

/// Borderless windows can't become key by default; the hold button needs it.
private final class OverlayWindow: NSWindow {
    override var canBecomeKey: Bool { true }
    override var canBecomeMain: Bool { true }
}

struct OverlayView: View {
    @ObservedObject var model: AppModel

    var body: some View {
        ZStack {
            Brand.umbra.ignoresSafeArea()
            if case let .active(endsAt, remaining, fraction) = model.state {
                VStack(spacing: 28) {
                    LiveEclipse(fraction: fraction)
                        .frame(width: 280, height: 280)
                    Text(SessionFormat.remaining(remaining))
                        .font(.system(size: 96, weight: .medium, design: .monospaced))
                        .monospacedDigit()
                        .foregroundStyle(Brand.corona)
                    Text("Everything off. Back at \(SessionFormat.clock(endsAt)).")
                        .font(.system(size: 18))
                        .foregroundStyle(Brand.halflight)
                    HoldToEndButton { model.endEarly() }
                        .padding(.top, 36)
                    if let error = model.errorMessage {
                        Text(error)
                            .font(.system(size: 13))
                            .foregroundStyle(Brand.corona)
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: 420)
                    }
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

/// Ending early takes a deliberate 3-second press: friction, not a wall.
struct HoldToEndButton: View {
    var action: () -> Void
    @State private var holding = false

    var body: some View {
        Text("Hold to end early")
            .font(.system(size: 14))
            .foregroundStyle(holding ? Brand.corona : Brand.halflight)
            .padding(.horizontal, 22)
            .padding(.vertical, 11)
            .background(alignment: .leading) {
                GeometryReader { geo in
                    Brand.penumbra
                        .frame(width: holding ? geo.size.width : 0)
                        .animation(holding ? .linear(duration: 3) : .easeOut(duration: 0.2), value: holding)
                }
            }
            .clipShape(Capsule())
            .overlay(Capsule().stroke(Brand.penumbra, lineWidth: 1))
            .contentShape(Capsule())
            .onLongPressGesture(minimumDuration: 3, maximumDistance: 40, perform: {
                holding = false
                action()
            }, onPressingChanged: { pressing in
                holding = pressing
            })
            .accessibilityLabel("Hold for three seconds to end the session early")
    }
}
