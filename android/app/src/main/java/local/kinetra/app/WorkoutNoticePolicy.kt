package local.kinetra.app

/** UI-only derived counters. Unknown legacy active time must remain unknown. */
internal fun noticePausedMs(elapsedMs: Long, activeMs: Long?): Long? =
    activeMs?.takeIf { it >= 0 && elapsedMs >= 0 }?.let { (elapsedMs - it).coerceAtLeast(0) }

/** RemoteViews Chronometer base; may be negative after a reboot with a restored session. */
internal fun noticeClockBase(nowMs: Long, activeMs: Long?): Long? =
    activeMs?.takeIf { it >= 0 && nowMs >= 0 }?.let { nowMs - it }

/** Correlates Android PendingIntents, never decides the core session's phase.
 * Timer refreshes keep the same token. A pause/resume round trip invalidates old buttons,
 * even when the phase happens to match again. Main-thread confined.
 */
internal class WorkoutNoticeActionGate(private val instanceId: String = java.util.UUID.randomUUID().toString()) {
    private var session: String? = null
    private var paused: Boolean? = null
    private var generation = 0L
    private var consumed = false
    private var token: String? = null

    fun update(sessionId: String, isPaused: Boolean): String {
        if (session != sessionId || paused != isPaused || token == null) {
            session = sessionId
            paused = isPaused
            generation++
            consumed = false
            token = "notice-$instanceId-$sessionId-$generation-${if (isPaused) "resume" else "pause"}"
        }
        return checkNotNull(token)
    }

    fun consume(sessionId: String, candidate: String): Boolean {
        if (session != sessionId || candidate != token || consumed) return false
        consumed = true
        return true
    }

    fun retry(candidate: String) { if (candidate == token) consumed = false }

    fun clear() { session = null; paused = null; token = null; consumed = false }
}
