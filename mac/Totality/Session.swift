import Foundation

// Pure session logic. Mirrors web/src/session.ts line for line, so the web,
// the Mac and Android always agree on whether a session is running.

struct Session: Equatable {
    var startedAt: Date
    var durationMin: Int
    var startedFrom: String
    var endedAt: Date?

    var endsAt: Date { startedAt.addingTimeInterval(TimeInterval(durationMin) * 60) }
}

enum SessionState: Equatable {
    case idle
    /// `elapsedFraction` is 0 at the start and 1 at the end.
    case active(endsAt: Date, remaining: TimeInterval, elapsedFraction: Double)

    static func of(_ session: Session?, now: Date = Date()) -> SessionState {
        guard let s = session, s.endedAt == nil else { return .idle }
        let remaining = s.endsAt.timeIntervalSince(now)
        guard remaining > 0 else { return .idle }
        let total = TimeInterval(s.durationMin) * 60
        let elapsed = min(1, max(0, 1 - remaining / total))
        return .active(endsAt: s.endsAt, remaining: remaining, elapsedFraction: elapsed)
    }

    var isActive: Bool {
        if case .active = self { return true }
        return false
    }
}

enum Durations {
    static let presets = [25, 50, 90]
    static let range = 1...480
    static func isValid(_ minutes: Int) -> Bool { range.contains(minutes) }
}

enum SessionFormat {
    /// 49:05 under an hour, 1:02:05 above. Rounds up so 0:00 only shows at the very end.
    static func remaining(_ t: TimeInterval) -> String {
        let total = max(0, Int(t.rounded(.up)))
        let h = total / 3600, m = (total % 3600) / 60, s = total % 60
        return h > 0
            ? String(format: "%d:%02d:%02d", h, m, s)
            : String(format: "%d:%02d", m, s)
    }

    /// "15:20", 24-hour.
    static func clock(_ date: Date) -> String {
        let f = DateFormatter()
        f.dateFormat = "HH:mm"
        return f.string(from: date)
    }
}
