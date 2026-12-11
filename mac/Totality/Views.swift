import AppKit
import SwiftUI
import UniformTypeIdentifiers

// MARK: - Menu bar panel

struct MenuContent: View {
    @ObservedObject var model: AppModel

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Wordmark()

            if !model.isConfigured {
                Text("Setup needed: add GoogleService-Info.plist. See mac/README.md.")
                    .foregroundStyle(.secondary)
            } else if !model.isSignedIn {
                Text("Sign in to link this Mac to your phone and the web.")
                    .foregroundStyle(.secondary)
                Button("Sign in with Google…") { model.openMainWindow() }
                    .buttonStyle(PrimaryButton())
            } else if case let .active(endsAt, remaining, _) = model.state {
                Text(SessionFormat.remaining(remaining))
                    .font(.system(size: 40, weight: .medium, design: .monospaced))
                    .monospacedDigit()
                Text("Everything off. Back at \(SessionFormat.clock(endsAt)).")
                    .foregroundStyle(.secondary)
                Button("End early…") { model.confirmEndEarly() }
                    .buttonStyle(.link)
            } else {
                DurationPicker(model: model)
                Button(startTitle) { model.start() }
                    .buttonStyle(PrimaryButton())
                    .disabled(!Durations.isValid(model.chosenMinutes))
                Text(scopeNote)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            if let error = model.errorMessage {
                Text(error).font(.footnote).foregroundStyle(.red).fixedSize(horizontal: false, vertical: true)
            }

            Divider()

            HStack {
                if model.isSignedIn {
                    Button("Settings…") { model.openMainWindow() }.buttonStyle(.link)
                }
                Spacer()
                Button("Quit") { NSApp.terminate(nil) }
                    .buttonStyle(.link)
                    .disabled(model.state.isActive)
                    .help(model.state.isActive ? "Totality can't be quit during a session." : "")
            }
        }
        .padding(18)
        .frame(width: 300)
    }

    private var startTitle: String {
        Durations.isValid(model.chosenMinutes) ? "Start · \(model.chosenMinutes) min" : "Pick 1 to 480 min"
    }

    private var scopeNote: String {
        let n = model.allowedMacApps.count
        let plural = n == 1 ? "" : "s"
        return model.coversScreens ? "This Mac goes fully dark." : "Only your \(n) allowed app\(plural) stay usable."
    }
}

struct DurationPicker: View {
    @ObservedObject var model: AppModel
    @State private var custom = ""

    var body: some View {
        HStack(spacing: 6) {
            ForEach(Durations.presets, id: \.self) { m in
                Button("\(m)") {
                    model.chosenMinutes = m
                    custom = ""
                }
                .buttonStyle(ChipButton(selected: model.chosenMinutes == m && custom.isEmpty))
            }
            TextField("Other", text: $custom)
                .textFieldStyle(.roundedBorder)
                .frame(width: 58)
                .onChange(of: custom) { value in
                    if let m = Int(value) { model.chosenMinutes = m }
                }
            Text("min").foregroundStyle(.secondary)
        }
    }
}

// MARK: - Main window: sign-in and settings

struct MainWindow: View {
    @ObservedObject var model: AppModel

    var body: some View {
        Group {
            if model.isSignedIn {
                SettingsView(model: model)
            } else {
                SignInView(model: model)
            }
        }
        .frame(width: 440)
        .padding(28)
    }
}

struct SignInView: View {
    @ObservedObject var model: AppModel

    var body: some View {
        VStack(spacing: 18) {
            EclipseMark(color: Brand.umbra).frame(width: 64, height: 64)
            Text("Everything off, everywhere, for a set time.")
                .font(.system(size: 26, weight: .heavy))
                .multilineTextAlignment(.center)
            Text("Sign in with the same Google account as on your phone and the web.")
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            Button(model.signingIn ? "Finish in your browser…" : "Sign in with Google") { model.signIn() }
                .buttonStyle(PrimaryButton())
                .disabled(model.signingIn || !model.isConfigured)
            if let error = model.errorMessage {
                Text(error).font(.footnote).foregroundStyle(.red).multilineTextAlignment(.center)
            }
        }
    }
}

struct SettingsView: View {
    @ObservedObject var model: AppModel

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack {
                Wordmark()
                Spacer()
                Text(model.email ?? "").foregroundStyle(.secondary).lineLimit(1)
            }

            VStack(alignment: .leading, spacing: 8) {
                Text("Allowed on this Mac during a session").font(.headline)
                Text(model.coversScreens
                     ? "Nothing yet: the whole Mac goes dark. Add an app to keep it usable instead."
                     : "Everything else is hidden or quit. Finder and FaceTime always stay.")
                    .font(.callout)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)

                ForEach(model.allowedMacApps, id: \.self) { id in
                    HStack {
                        AppLabel(bundleID: id)
                        Spacer()
                        Button("Remove") { model.disallowApp(id) }
                            .buttonStyle(.link)
                            .disabled(model.state.isActive)
                    }
                }
                Button("Add an app…") { pickApp() }
                    .disabled(model.state.isActive)
                if model.state.isActive {
                    Text("Locked until the session ends.").font(.footnote).foregroundStyle(.secondary)
                }
            }

            Toggle("Open Totality at login", isOn: Binding(
                get: { model.launchesAtLogin },
                set: { model.launchesAtLogin = $0 }
            ))

            if let error = model.errorMessage {
                Text(error).font(.footnote).foregroundStyle(.red)
            }

            HStack {
                Spacer()
                Button("Sign out") { model.signOut() }
                    .disabled(model.state.isActive)
            }
        }
    }

    private func pickApp() {
        let panel = NSOpenPanel()
        panel.directoryURL = URL(fileURLWithPath: "/Applications")
        panel.allowedContentTypes = [.application]
        panel.allowsMultipleSelection = false
        panel.prompt = "Allow"
        if panel.runModal() == .OK, let url = panel.url {
            model.allowApp(at: url)
        }
    }
}

/// App icon + name from a bundle identifier.
struct AppLabel: View {
    let bundleID: String

    var body: some View {
        let url = NSWorkspace.shared.urlForApplication(withBundleIdentifier: bundleID)
        HStack(spacing: 8) {
            if let url {
                Image(nsImage: NSWorkspace.shared.icon(forFile: url.path))
                    .resizable().frame(width: 20, height: 20)
            }
            Text(url.map { FileManager.default.displayName(atPath: $0.path) } ?? bundleID)
        }
    }
}

// MARK: - Brand bits

struct Wordmark: View {
    var body: some View {
        HStack(spacing: 6) {
            EclipseMark().frame(width: 18, height: 18)
            Text("totality").font(.system(size: 17, weight: .heavy)).kerning(-0.4)
        }
    }
}

struct PrimaryButton: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 14, weight: .semibold))
            .foregroundStyle(Brand.corona)
            .padding(.horizontal, 18)
            .padding(.vertical, 9)
            .frame(maxWidth: .infinity)
            .background(Capsule().fill(Brand.umbra.opacity(configuration.isPressed ? 0.8 : 1)))
            .contentShape(Capsule())
    }
}

struct ChipButton: ButtonStyle {
    var selected: Bool

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 13, weight: .semibold))
            .foregroundStyle(selected ? Brand.corona : Color.primary)
            .padding(.horizontal, 12)
            .padding(.vertical, 5)
            .background(Capsule().fill(selected ? Brand.umbra : Color.clear))
            .overlay(Capsule().stroke(Color.primary, lineWidth: 1.5))
            .contentShape(Capsule())
    }
}
