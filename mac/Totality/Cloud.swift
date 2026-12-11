import AppKit
import FirebaseAuth
import FirebaseCore
import FirebaseFirestore
import GoogleSignIn

/// Everything that talks to Firebase. Same document and fields as the website:
/// users/{uid} { session: {...}, allow: { macBundleIds: [...], domains: [...] } }  — see firestore.rules.
@MainActor
final class Cloud {
    struct Snapshot {
        var session: Session?
        var allowedMacApps: [String]
        var allowedDomains: [String]
    }

    enum CloudError: LocalizedError {
        case missingConfig, noWindow, noIdToken
        var errorDescription: String? {
            switch self {
            case .missingConfig:
                return "GoogleService-Info.plist is missing or has no CLIENT_ID. See mac/README.md."
            case .noWindow: return "No window to show the Google sign-in."
            case .noIdToken: return "Google didn't return an ID token."
            }
        }
    }

    private var db: Firestore { Firestore.firestore() }
    private var listener: ListenerRegistration?
    private var authHandle: AuthStateDidChangeListenerHandle?

    /// Returns false (instead of crashing, as FirebaseApp.configure() would)
    /// when GoogleService-Info.plist isn't in the app bundle.
    static func configure() -> Bool {
        guard Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil else { return false }
        if FirebaseApp.app() == nil { FirebaseApp.configure() }
        return FirebaseApp.app()?.options.clientID != nil
    }

    /// The Firebase project, which also names the website: https://<projectID>.web.app
    static var projectID: String? { FirebaseApp.app()?.options.projectID }

    // MARK: Auth

    func onAuthChange(_ handler: @escaping (_ uid: String?, _ email: String?) -> Void) {
        authHandle = Auth.auth().addStateDidChangeListener { _, user in
            handler(user?.uid, user?.email)
        }
    }

    func signIn(presenting window: NSWindow) async throws {
        guard let clientID = FirebaseApp.app()?.options.clientID else { throw CloudError.missingConfig }
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
        let result = try await GIDSignIn.sharedInstance.signIn(withPresenting: window)
        guard let idToken = result.user.idToken?.tokenString else { throw CloudError.noIdToken }
        let credential = GoogleAuthProvider.credential(
            withIDToken: idToken,
            accessToken: result.user.accessToken.tokenString
        )
        _ = try await Auth.auth().signIn(with: credential)
    }

    /// Google sign-in callback URLs (reversed client ID scheme).
    static func handle(_ url: URL) -> Bool {
        GIDSignIn.sharedInstance.handle(url)
    }

    func signOut() throws {
        GIDSignIn.sharedInstance.signOut()
        try Auth.auth().signOut()
    }

    // MARK: Session

    private func userDoc(_ uid: String) -> DocumentReference {
        db.collection("users").document(uid)
    }

    /// Live updates. Firestore keeps a local cache, so this also works offline
    /// and after a restart: a running session keeps blocking without network.
    func watch(uid: String, onChange: @escaping (Snapshot) -> Void, onError: @escaping (Error) -> Void) {
        listener?.remove()
        listener = userDoc(uid).addSnapshotListener { snap, error in
            if let error { return onError(error) }
            // .estimate fills a pending serverTimestamp() with the local clock,
            // so a session started here shows up instantly.
            let data = snap?.data(with: .estimate) ?? [:]
            let allow = data["allow"] as? [String: Any] ?? [:]
            onChange(Snapshot(session: Self.parseSession(data["session"]),
                              allowedMacApps: allow["macBundleIds"] as? [String] ?? [],
                              allowedDomains: allow["domains"] as? [String] ?? []))
        }
    }

    func stopWatching() {
        listener?.remove()
        listener = nil
    }

    func startSession(uid: String, minutes: Int) async throws {
        try await userDoc(uid).setData([
            "session": [
                "startedAt": FieldValue.serverTimestamp(),
                "durationMin": minutes,
                "startedFrom": "mac",
                "endedAt": NSNull(),
            ],
        ], merge: true)
    }

    func endSessionEarly(uid: String) async throws {
        try await userDoc(uid).updateData(["session.endedAt": FieldValue.serverTimestamp()])
    }

    /// Only accepted between sessions (the rules lock the allow-list during one).
    func setAllowedMacApps(uid: String, bundleIDs: [String]) async throws {
        try await userDoc(uid).setData(["allow": ["macBundleIds": bundleIDs]], merge: true)
    }

    /// Same: only between sessions.
    func setAllowedDomains(uid: String, domains: [String]) async throws {
        try await userDoc(uid).setData(["allow": ["domains": domains]], merge: true)
    }

    // MARK: Parsing

    private static func parseSession(_ raw: Any?) -> Session? {
        guard let m = raw as? [String: Any],
              let startedAt = (m["startedAt"] as? Timestamp)?.dateValue(),
              let duration = (m["durationMin"] as? NSNumber)?.intValue
        else { return nil }
        return Session(
            startedAt: startedAt,
            durationMin: duration,
            startedFrom: m["startedFrom"] as? String ?? "web",
            endedAt: (m["endedAt"] as? Timestamp)?.dateValue()
        )
    }
}
