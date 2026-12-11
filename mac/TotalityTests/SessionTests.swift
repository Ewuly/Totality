import XCTest

// Same cases as tests/session.test.ts on the web side.
final class SessionTests: XCTestCase {
    let start = ISO8601DateFormatter().date(from: "2026-12-11T14:30:00Z")!
    var s50: Session { Session(startedAt: start, durationMin: 50, startedFrom: "web", endedAt: nil) }
    func at(_ minutes: Double) -> Date { start.addingTimeInterval(minutes * 60) }

    func testIdleWithoutSession() {
        XCTAssertEqual(SessionState.of(nil), .idle)
    }

    func testActiveDuringSession() {
        guard case let .active(endsAt, remaining, fraction) = SessionState.of(s50, now: at(10)) else {
            return XCTFail("expected active")
        }
        XCTAssertEqual(endsAt, at(50))
        XCTAssertEqual(remaining, 40 * 60, accuracy: 0.001)
        XCTAssertEqual(fraction, 0.2, accuracy: 0.0001)
    }

    func testIdleAtAndAfterTheEnd() {
        XCTAssertEqual(SessionState.of(s50, now: at(50)), .idle)
        XCTAssertEqual(SessionState.of(s50, now: at(51)), .idle)
    }

    func testIdleOnceEndedEarly() {
        var s = s50
        s.endedAt = at(5)
        XCTAssertEqual(SessionState.of(s, now: at(10)), .idle)
    }

    func testFormatRemaining() {
        XCTAssertEqual(SessionFormat.remaining(49 * 60 + 4.2), "49:05")
        XCTAssertEqual(SessionFormat.remaining(62 * 60 + 5), "1:02:05")
        XCTAssertEqual(SessionFormat.remaining(0.001), "0:01")
        XCTAssertEqual(SessionFormat.remaining(0), "0:00")
    }

    func testDurations() {
        XCTAssertTrue(Durations.isValid(1))
        XCTAssertTrue(Durations.isValid(480))
        XCTAssertFalse(Durations.isValid(0))
        XCTAssertFalse(Durations.isValid(481))
    }
}
