package app.totality

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil

// Pure session logic. Mirrors web/src/session.ts and mac/Totality/Session.swift,
// so the web, the Mac and the phone always agree on whether a session is running.

data class Session(
    val startedAt: Instant,
    val durationMin: Int,
    val startedFrom: String,
    val endedAt: Instant?,
) {
    val endsAt: Instant get() = startedAt.plusSeconds(durationMin * 60L)
}

sealed interface SessionState {
    data object Idle : SessionState

    /** [elapsedFraction] is 0 at the start and 1 at the end. */
    data class Active(val endsAt: Instant, val remainingMs: Long, val elapsedFraction: Double) : SessionState

    companion object {
        fun of(session: Session?, now: Instant = Instant.now()): SessionState {
            if (session == null || session.endedAt != null) return Idle
            val remainingMs = session.endsAt.toEpochMilli() - now.toEpochMilli()
            if (remainingMs <= 0) return Idle
            val totalMs = session.durationMin * 60_000.0
            val fraction = (1 - remainingMs / totalMs).coerceIn(0.0, 1.0)
            return Active(session.endsAt, remainingMs, fraction)
        }
    }
}

object Durations {
    val presets = listOf(25, 50, 90)
    val range = 1..480
    fun isValid(minutes: Int?) = minutes != null && minutes in range
}

object SessionFormat {
    /** 49:05 under an hour, 1:02:05 above. Rounds up so 0:00 only shows at the very end. */
    fun remaining(ms: Long): String {
        val total = ceil(ms.coerceAtLeast(0) / 1000.0).toLong()
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private val clockFormat = DateTimeFormatter.ofPattern("HH:mm")

    /** "15:20", 24-hour, in the phone's time zone. */
    fun clock(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        clockFormat.format(instant.atZone(zone))
}
