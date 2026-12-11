import SwiftUI

@main
struct TotalityApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) private var delegate

    var body: some Scene {
        MenuBarExtra {
            MenuContent(model: delegate.model)
        } label: {
            MenuBarLabel(model: delegate.model)
        }
        .menuBarExtraStyle(.window)
    }
}

/// Eclipse in the menu bar; the countdown next to it during a session.
struct MenuBarLabel: View {
    @ObservedObject var model: AppModel

    var body: some View {
        switch model.state {
        case let .active(_, remaining, fraction):
            HStack(spacing: 4) {
                Image(nsImage: Eclipse.menuBarImage(fraction: fraction))
                Text(SessionFormat.remaining(remaining)).monospacedDigit()
            }
        case .idle:
            Image(nsImage: Eclipse.menuBarImage(fraction: Eclipse.logoFraction))
        }
    }
}
