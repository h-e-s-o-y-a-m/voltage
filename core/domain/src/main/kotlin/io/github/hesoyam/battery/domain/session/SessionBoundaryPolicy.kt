package io.github.hesoyam.battery.domain.session

import io.github.hesoyam.battery.model.PowerSource

/**
 * Decides where charging sessions begin and end.
 *
 * Every connection of a power source starts a session. A brief disconnect (cable wiggle, charger
 * renegotiation, which on some phones briefly reports "unplugged") shorter than [mergeWindowMs]
 * followed by a reconnect to the same source type continues the previous session instead of
 * creating a fragment.
 */
class SessionBoundaryPolicy(private val mergeWindowMs: Long = DEFAULT_MERGE_WINDOW_MS) {

    sealed interface Decision {
        data object StartNew : Decision
        data class Resume(val sessionId: Long) : Decision
    }

    data class LastSession(val id: Long, val endTime: Long?, val source: PowerSource)

    fun onPlugged(now: Long, source: PowerSource, last: LastSession?): Decision {
        if (last == null) return Decision.StartNew
        if (last.endTime == null) return Decision.Resume(last.id) // still open (e.g. process restarted)
        val gap = now - last.endTime
        return if (gap in 0..mergeWindowMs && last.source == source) Decision.Resume(last.id) else Decision.StartNew
    }

    /** Sessions shorter than this with no level change are kept but hidden from analytics. */
    fun isTrivial(durationMs: Long, levelDelta: Int): Boolean = durationMs < MIN_MEANINGFUL_MS && levelDelta <= 0

    companion object {
        const val DEFAULT_MERGE_WINDOW_MS = 30_000L
        const val MIN_MEANINGFUL_MS = 120_000L
    }
}
