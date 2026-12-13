package com.vanta.live.streaming

/**
 * Windowed send-rate accounting used by the session and engine health loops.
 *
 * Counters are cumulative for drops/total frames; bitrate and FPS are measured
 * over the interval since the previous [snapshot] call. This avoids the
 * cumulative-average lie where a stalled stream keeps reporting the bitrate it
 * averaged ten minutes ago.
 *
 * Thread-safety: all methods are synchronised; snapshots are cheap.
 */
class RateAccumulator {
    private var windowStartMs = -1L
    private var videoBytes = 0L
    private var audioBytes = 0L
    private var videoFrames = 0L
    private var droppedFrames = 0L
    private var totalFrames = 0L

    @Synchronized
    fun recordVideo(bytes: Int, nowMs: Long) {
        if (windowStartMs < 0L) windowStartMs = nowMs
        videoBytes += bytes.coerceAtLeast(0).toLong()
        videoFrames++
        totalFrames++
    }

    @Synchronized
    fun recordAudio(bytes: Int, nowMs: Long) {
        if (windowStartMs < 0L) windowStartMs = nowMs
        audioBytes += bytes.coerceAtLeast(0).toLong()
        totalFrames++
    }

    @Synchronized
    fun recordDrop() {
        droppedFrames++
    }

    @Synchronized
    fun recordDrops(count: Long) {
        if (count > 0) droppedFrames += count
    }

    @Synchronized
    fun totalDropped(): Long = droppedFrames

    @Synchronized
    fun totalFrames(): Long = totalFrames

    @Synchronized
    fun snapshot(nowMs: Long): RateSnapshot {
        if (windowStartMs < 0L) windowStartMs = nowMs
        val elapsedMs = (nowMs - windowStartMs).coerceAtLeast(1L)
        val videoKbps = (videoBytes * 8L / elapsedMs).toInt()
        val audioKbps = (audioBytes * 8L / elapsedMs).toInt()
        val fps = (videoFrames * 1000L / elapsedMs).toInt()
        val snapshot = RateSnapshot(
            videoBitrateKbps = videoKbps,
            audioBitrateKbps = audioKbps,
            fps = fps,
            droppedFrames = droppedFrames,
            totalFrames = totalFrames,
        )
        videoBytes = 0L
        audioBytes = 0L
        videoFrames = 0L
        windowStartMs = nowMs
        return snapshot
    }

    @Synchronized
    fun reset() {
        windowStartMs = -1L
        videoBytes = 0L
        audioBytes = 0L
        videoFrames = 0L
        droppedFrames = 0L
        totalFrames = 0L
    }
}

data class RateSnapshot(
    val videoBitrateKbps: Int,
    val audioBitrateKbps: Int,
    val fps: Int,
    val droppedFrames: Long,
    val totalFrames: Long,
)

/**
 * Exponential reconnect backoff with a hard attempt cap.
 *
 * Attempt 0 waits [baseDelayMs], attempt 1 waits 2x, and so on, clamped to
 * [maxDelayMs]. Deliberately pure so the policy is testable without sleeping.
 */
class ExponentialBackoff(
    private val baseDelayMs: Long = 1_000L,
    private val maxDelayMs: Long = 30_000L,
    val maxAttempts: Int = 10,
) {
    init {
        require(baseDelayMs > 0) { "baseDelayMs must be positive" }
        require(maxDelayMs >= baseDelayMs) { "maxDelayMs must be >= baseDelayMs" }
        require(maxAttempts > 0) { "maxAttempts must be positive" }
    }

    fun canRetry(attempt: Int): Boolean = attempt < maxAttempts

    fun delayFor(attempt: Int): Long {
        if (attempt <= 0) return baseDelayMs
        var delay = baseDelayMs
        var remaining = attempt.coerceAtMost(30)
        while (remaining > 0 && delay < maxDelayMs) {
            delay *= 2
            remaining--
        }
        return delay.coerceAtMost(maxDelayMs)
    }
}

/**
 * Allowed streaming-session state transitions.
 *
 * Keeping the table here (instead of scattering assignments) means illegal
 * transitions like CONNECTED -> IDLE cannot silently happen, and the policy is
 * unit-tested. A no-op transition to the current state is allowed.
 */
class SessionStateMachine(initial: SessionState = SessionState.IDLE) {

    @Volatile
    var state: SessionState = initial
        private set

    @Synchronized
    fun transitionTo(next: SessionState): Boolean {
        if (next == state) return true
        val allowed = TRANSITIONS[state] ?: emptySet()
        if (next !in allowed) return false
        state = next
        return true
    }

    @Synchronized
    fun reset() {
        state = SessionState.IDLE
    }

    companion object {
        val TRANSITIONS: Map<SessionState, Set<SessionState>> = mapOf(
            SessionState.IDLE to setOf(
                SessionState.PREPARING,
                SessionState.ERROR,
            ),
            SessionState.PREPARING to setOf(
                SessionState.CONNECTING,
                SessionState.ERROR,
                SessionState.IDLE,
            ),
            SessionState.CONNECTING to setOf(
                SessionState.HANDSHAKING,
                SessionState.CONNECTED,
                SessionState.RECONNECTING,
                SessionState.ERROR,
                SessionState.DISCONNECTING,
            ),
            SessionState.HANDSHAKING to setOf(
                SessionState.CONNECTED,
                SessionState.RECONNECTING,
                SessionState.ERROR,
                SessionState.DISCONNECTING,
            ),
            SessionState.CONNECTED to setOf(
                SessionState.RECONNECTING,
                SessionState.DISCONNECTING,
                SessionState.ERROR,
            ),
            SessionState.RECONNECTING to setOf(
                SessionState.CONNECTING,
                SessionState.IDLE,
                SessionState.ERROR,
                SessionState.DISCONNECTING,
            ),
            SessionState.DISCONNECTING to setOf(
                SessionState.IDLE,
                SessionState.ERROR,
            ),
            SessionState.ERROR to setOf(
                SessionState.IDLE,
                SessionState.CONNECTING,
            ),
        )
    }
}
