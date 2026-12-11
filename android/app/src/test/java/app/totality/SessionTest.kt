package app.totality

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

// Same cases as tests/session.test.ts (web) and SessionTests.swift (Mac).
class SessionTest {
    private val start = Instant.parse("2026-12-11T14:30:00Z")
    private val s50 = Session(start, 50, "web", null)
    private fun at(min: Double): Instant = start.plusMillis((min * 60_000).toLong())

    @Test fun idleWithoutSession() = assertEquals(SessionState.Idle, SessionState.of(null))

    @Test fun activeDuringSession() {
        val st = SessionState.of(s50, at(10.0)) as SessionState.Active
        assertEquals(Instant.parse("2026-12-11T15:20:00Z"), st.endsAt)
        assertEquals(40 * 60_000L, st.remainingMs)
        assertEquals(0.2, st.elapsedFraction, 1e-9)
    }

    @Test fun idleAtAndAfterTheEnd() {
        assertEquals(SessionState.Idle, SessionState.of(s50, at(50.0)))
        assertEquals(SessionState.Idle, SessionState.of(s50, at(51.0)))
    }

    @Test fun idleOnceEndedEarly() =
        assertEquals(SessionState.Idle, SessionState.of(s50.copy(endedAt = at(5.0)), at(10.0)))

    @Test fun formatRemaining() {
        assertEquals("49:05", SessionFormat.remaining(49 * 60_000L + 4_200))
        assertEquals("1:02:05", SessionFormat.remaining(62 * 60_000L + 5_000))
        assertEquals("0:01", SessionFormat.remaining(1))
        assertEquals("0:00", SessionFormat.remaining(0))
    }

    @Test fun formatClock() = assertEquals("15:20", SessionFormat.clock(at(50.0), ZoneOffset.UTC))

    @Test fun durations() {
        assertTrue(Durations.isValid(1))
        assertTrue(Durations.isValid(480))
        assertFalse(Durations.isValid(0))
        assertFalse(Durations.isValid(481))
        assertFalse(Durations.isValid(null))
    }
}
