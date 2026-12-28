package com.litapp.listen

import com.litapp.data.Chapter

// Pure Listen lifecycle policy for LS-04 and LS-08..LS-10. No Android imports.

enum class ListenPlaybackStatus {
    Idle, Preparing, Playing, Paused, PausedForPrivacy, PausedForFocus, Gap, Exhausted, Completed, Failed,
}

enum class ListenPauseReason {
    User, FocusLost, FocusDenied, ConsentRevoked, HeadphonesLost, RouteUncertain, Timer,
    ContentInvalidated, RevisionChanged, AccessLost, Gap, EngineExhausted, NetworkLost,
}

data class ListenPlaybackState(
    val status: ListenPlaybackStatus = ListenPlaybackStatus.Idle,
    val pauseReason: ListenPauseReason? = null,
    val workId: String? = null,
    val revisionId: Long = 0L,
    val segmentIndex: Int? = null,
    val segmentOrdinal: Long? = null,
    val segmentOffset: Int = 0,
    val confirmedSegmentIndex: Int? = null,
    val routeKey: String? = null,
    val attemptedRouteKeys: Set<String> = emptySet(),
    val excludedRouteKeys: Set<String> = emptySet(),
    val lastFallbackReason: String? = null,
    val message: String? = null,
    val follow: Boolean = true,
    val headphonesOnly: Boolean = false,
) {
    val isActive: Boolean
        get() = status == ListenPlaybackStatus.Preparing || status == ListenPlaybackStatus.Playing

    val isPaused: Boolean
        get() = status == ListenPlaybackStatus.Paused ||
            status == ListenPlaybackStatus.PausedForPrivacy ||
            status == ListenPlaybackStatus.PausedForFocus ||
            status == ListenPlaybackStatus.Gap ||
            status == ListenPlaybackStatus.Exhausted ||
            status == ListenPlaybackStatus.Failed
}

enum class ListenTimerOption(val label: String) {
    Off("Off"),
    Minutes5("5 min"),
    Minutes10("10 min"),
    Minutes15("15 min"),
    Minutes30("30 min"),
    Minutes45("45 min"),
    Minutes60("60 min"),
    EndOfParagraph("End of paragraph"),
    EndOfPage("End of page"),
    EndOfChapter("End of chapter"),
}

// Null means no clock deadline: Off and boundary options.
fun timerDurationMillis(option: ListenTimerOption): Long? = when (option) {
    ListenTimerOption.Minutes5 -> 5 * 60_000L
    ListenTimerOption.Minutes10 -> 10 * 60_000L
    ListenTimerOption.Minutes15 -> 15 * 60_000L
    ListenTimerOption.Minutes30 -> 30 * 60_000L
    ListenTimerOption.Minutes45 -> 45 * 60_000L
    ListenTimerOption.Minutes60 -> 60 * 60_000L
    else -> null
}

fun timerLabel(option: ListenTimerOption): String = option.label

fun formatTimerRemaining(remainingMillis: Long): String {
    if (remainingMillis <= 0L) return "0:00"
    val totalSeconds = remainingMillis / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

fun timerStopBoundary(
    option: ListenTimerOption,
    isLastSegmentOfParagraph: Boolean,
    isLastSegmentOfPage: Boolean,
    isLastSegmentOfChapter: Boolean,
): Boolean = when (option) {
    ListenTimerOption.EndOfParagraph -> isLastSegmentOfParagraph
    ListenTimerOption.EndOfPage -> isLastSegmentOfPage
    ListenTimerOption.EndOfChapter -> isLastSegmentOfChapter
    else -> false
}

data class ListenTimerState(
    val option: ListenTimerOption = ListenTimerOption.Off,
    val deadlineElapsedMs: Long? = null,
    val running: Boolean = false,
)

// Only an explicit user choice starts a timer; failover never calls this, so a running timer survives engine switches.
fun startTimer(option: ListenTimerOption, nowElapsedMs: Long): ListenTimerState {
    if (option == ListenTimerOption.Off) return ListenTimerState()
    val duration = timerDurationMillis(option)
    return ListenTimerState(
        option = option,
        deadlineElapsedMs = duration?.let { nowElapsedMs + it },
        running = true,
    )
}

fun remainingTimerMillis(timer: ListenTimerState, nowElapsedMs: Long): Long? {
    val deadline = timer.deadlineElapsedMs
    if (!timer.running || deadline == null) return null
    return (deadline - nowElapsedMs).coerceAtLeast(0L)
}

fun timerExpired(timer: ListenTimerState, nowElapsedMs: Long): Boolean {
    val deadline = timer.deadlineElapsedMs
    return timer.running && deadline != null && nowElapsedMs >= deadline
}

fun stopTimer(timer: ListenTimerState): ListenTimerState = ListenTimerState()

// Only a recoverable live narration session may run a timer countdown. Terminal or cleared states
// keep a pre-start timer choice without ticking until the next narration session starts.
fun timerCanTick(status: ListenPlaybackStatus): Boolean = when (status) {
    ListenPlaybackStatus.Preparing,
    ListenPlaybackStatus.Playing,
    ListenPlaybackStatus.Paused,
    ListenPlaybackStatus.PausedForPrivacy,
    ListenPlaybackStatus.PausedForFocus,
    ListenPlaybackStatus.Gap,
    ListenPlaybackStatus.Exhausted,
    ListenPlaybackStatus.Failed,
    -> true
    ListenPlaybackStatus.Idle,
    ListenPlaybackStatus.Completed,
    -> false
}

// ReaderTimeline.pageNumberForOrdinal maps chapters to pages one-to-one, so Listen treats the end
// of a page and the end of a chapter as the same chapter boundary. Only the last segment of the
// chapter's final block ends that boundary.
fun isLastSegmentOfChapterOrPage(segment: SpeechSegment, chapters: List<Chapter>): Boolean {
    val chapter = chapters.lastOrNull { it.firstOrdinal <= segment.ordinal } ?: return false
    if (chapter.blockCount <= 0L) return false
    val lastOrdinal = chapter.firstOrdinal + chapter.blockCount - 1
    return segment.ordinal == lastOrdinal && segment.isParagraphEnd
}

const val ENGINE_INIT_TIMEOUT_MS = 8_000L
const val FIRST_AUDIO_TIMEOUT_MS = 12_000L
const val MIN_SEGMENT_TIMEOUT_MS = 6_000L

// 4 s fixed overhead plus 12 characters per second of speech at rate 1, scaled by rate and clamped.
// Returns null only to keep the nullable contract callers expect; a value is always computed.
fun segmentTimeoutMs(textLength: Int, rate: Float): Long? {
    val chars = textLength.coerceAtLeast(0)
    val safeRate = if (rate.isFinite()) rate.coerceIn(0.5f, 2.5f) else 1f
    val estimate = 4_000.0 + (chars / 12.0) * 1_000.0 / safeRate
    return estimate.coerceIn(MIN_SEGMENT_TIMEOUT_MS.toDouble(), 60_000.0).toLong()
}

data class FailoverDecision(
    val nextRouteKey: String?,
    val exhausted: Boolean,
    val shouldPause: Boolean,
    val reason: String?,
)

// One attempt per candidate per failure episode. The failed route joins the exclusions and the
// caller records nextRouteKey in attemptedRouteKeys when it starts that attempt. Exclusions are never cleared here.
fun planFailover(
    orderedUsableRouteKeys: List<String>,
    attemptedRouteKeys: Set<String>,
    excludedRouteKeys: Set<String>,
    failedRouteKey: String,
): FailoverDecision {
    val excluded = excludedRouteKeys + failedRouteKey
    val next = orderedUsableRouteKeys.firstOrNull { key ->
        key.isNotBlank() && key !in attemptedRouteKeys && key !in excluded
    }
    return if (next != null) {
        FailoverDecision(
            nextRouteKey = next,
            exhausted = false,
            shouldPause = false,
            reason = "Switched voice after engine failure.",
        )
    } else {
        FailoverDecision(
            nextRouteKey = null,
            exhausted = true,
            shouldPause = true,
            reason = "No approved voice remains available.",
        )
    }
}

// Explicit user Retry starts a fresh failure episode.
fun resetFailoverForUserRetry(): Set<String> = emptySet()

data class AudioOutputState(
    val hasProtectedHeadset: Boolean,
    val hasSpeaker: Boolean,
    val uncertain: Boolean,
)

enum class HeadphonePolicyResult { Allowed, BlockedNoHeadset, BlockedUncertain, NotRequired }

// A destroyed foreground service must stop active speech only; paused/Gap/Completed state keeps its anchor and recovery UI.
fun serviceDestroyShouldStopPlayback(state: ListenPlaybackState): Boolean = state.isActive

// Pure token gate for the foreground-service start handshake. No Android imports.
// Each platform start issues a new token; ready/failure/destroy/actions for any older token are ignored.
class ListenServiceSignalGate {
    enum class Phase { Idle, Starting, Ready, Failed }

    private val lock = Any()
    private var issued = 0L
    private var current = 0L
    private var phase = Phase.Idle
    private var onReady: (() -> Unit)? = null
    private var onFailed: ((String?) -> Unit)? = null
    private var onGone: (() -> Unit)? = null

    val currentToken: Long
        get() = synchronized(lock) { current }

    val currentPhase: Phase
        get() = synchronized(lock) { phase }

    fun beginStart(ready: () -> Unit, failed: (String?) -> Unit): Long = synchronized(lock) {
        issued += 1
        current = issued
        phase = Phase.Starting
        onReady = ready
        onFailed = failed
        current
    }

    fun isCurrent(token: Long): Boolean = synchronized(lock) {
        token != 0L && token == current
    }

    fun acceptsAction(token: Long): Boolean = synchronized(lock) {
        token != 0L && token == current && (phase == Phase.Starting || phase == Phase.Ready)
    }

    fun ready(token: Long): Boolean {
        val callback = synchronized(lock) {
            if (token != current || phase != Phase.Starting) return false
            phase = Phase.Ready
            val cb = onReady
            onReady = null
            cb
        }
        callback?.invoke()
        return true
    }

    // Failure stays active after ready so a later foreground-promotion failure still reaches the controller.
    fun failed(token: Long, message: String?): Boolean = fail(token, message, allowReady = true)

    // A timeout only fails a start that has not reached foreground promotion; late ready/failure is ignored.
    fun timedOut(token: Long, message: String?): Boolean = fail(token, message, allowReady = false)

    fun setGoneListener(listener: (() -> Unit)?) {
        synchronized(lock) { onGone = listener }
    }

    // Destroy fails an unpromoted start; a ready token is invalidated and reports service-gone so paused resume restarts the service.
    fun destroyed(token: Long, message: String?): Boolean {
        var failure: ((String?) -> Unit)? = null
        var gone: (() -> Unit)? = null
        val accepted = synchronized(lock) {
            if (token != current) return false
            when (phase) {
                Phase.Starting -> {
                    phase = Phase.Failed
                    current = 0L
                    onReady = null
                    failure = onFailed
                    onFailed = null
                    true
                }
                Phase.Ready -> {
                    phase = Phase.Idle
                    current = 0L
                    onReady = null
                    onFailed = null
                    gone = onGone
                    true
                }
                Phase.Idle, Phase.Failed -> false
            }
        }
        val callback = failure
        if (accepted && callback != null) callback.invoke(message)
        if (accepted && gone != null) gone.invoke()
        return accepted
    }

    // A stale token never cancels a newer start; null cancels whatever is current.
    fun cancel(token: Long? = null): Boolean = synchronized(lock) {
        if (token != null && (token == 0L || token != current)) return false
        current = 0L
        phase = Phase.Idle
        onReady = null
        onFailed = null
        true
    }

    private fun fail(token: Long, message: String?, allowReady: Boolean): Boolean {
        val callback = synchronized(lock) {
            if (token != current) return false
            if (phase != Phase.Starting && !(allowReady && phase == Phase.Ready)) return false
            phase = Phase.Failed
            current = 0L
            onReady = null
            val cb = onFailed
            onFailed = null
            cb
        }
        callback?.invoke(message)
        return true
    }
}

// Never auto-resumes on reconnect; this only decides whether playback may run on the current route.
fun evaluateHeadphonesOnly(enabled: Boolean, output: AudioOutputState): HeadphonePolicyResult = when {
    !enabled -> HeadphonePolicyResult.NotRequired
    output.uncertain -> HeadphonePolicyResult.BlockedUncertain
    !output.hasProtectedHeadset -> HeadphonePolicyResult.BlockedNoHeadset
    else -> HeadphonePolicyResult.Allowed
}

fun routeLossRequiresPause(headphonesOnly: Boolean, output: AudioOutputState): Boolean =
    headphonesOnly && (output.uncertain || !output.hasProtectedHeadset)

enum class FocusLoss { None, Transient, Permanent, Denied }

fun shouldPauseForFocus(loss: FocusLoss): Boolean = loss != FocusLoss.None

enum class FocusEvent { None, TransientLoss, PermanentLoss, Denial, Gain }

enum class FocusAction { None, Pause, DoNotStart, Ignore }

// Gain is always ignored so focus coming back never auto-resumes; the user restarts playback.
fun focusAction(event: FocusEvent, currentlyPlaying: Boolean): FocusAction = when (event) {
    FocusEvent.Gain -> FocusAction.Ignore
    FocusEvent.None -> FocusAction.None
    FocusEvent.TransientLoss -> if (currentlyPlaying) FocusAction.Pause else FocusAction.None
    FocusEvent.PermanentLoss -> if (currentlyPlaying) FocusAction.Pause else FocusAction.DoNotStart
    FocusEvent.Denial -> if (currentlyPlaying) FocusAction.Pause else FocusAction.DoNotStart
}

// Bounded step within 0 until count; no wrap. A null current with +1 starts at 0, with -1 stays null.
fun nextControlSegment(current: Int?, direction: Int, count: Int): Int? {
    if (count <= 0 || (direction != -1 && direction != 1)) return null
    if (current == null) return if (direction == 1) 0 else null
    val target = current + direction
    return if (target in 0 until count) target else null
}

// Only a callback for the current utterance, current playback generation and matching segment may advance.
fun shouldAdvanceAfterConfirmed(
    state: ListenPlaybackState,
    segmentIndex: Int,
    utteranceCurrent: Boolean,
    generationCurrent: Boolean,
): Boolean = utteranceCurrent &&
    generationCurrent &&
    state.status == ListenPlaybackStatus.Playing &&
    state.segmentIndex == segmentIndex

// Repeat the unconfirmed segment rather than skipping it; only fall forward when no segment is in flight.
fun safeResumeSegmentIndex(confirmedSegmentIndex: Int?, currentSegmentIndex: Int?): Int? {
    val current = currentSegmentIndex?.takeIf { it >= 0 }
    if (current != null) return current
    val confirmed = confirmedSegmentIndex?.takeIf { it >= 0 }
    return confirmed?.plus(1)
}

// Pause-like reasons keep work, route and anchor so resume repeats the interrupted sentence.
// ConsentRevoked goes Idle (no active utterance) but keeps the confirmed anchor.
// ContentInvalidated goes Idle and clears all work-scoped fields; user preferences survive.
// Failed is reserved for direct coordinator construction and is not selected by any reason here.
fun stateAfterStop(
    state: ListenPlaybackState,
    reason: ListenPauseReason,
    message: String? = null,
): ListenPlaybackState {
    val safeMessage = message ?: privacyMessage(reason)
    return when (reason) {
        ListenPauseReason.ContentInvalidated -> ListenPlaybackState(
            status = ListenPlaybackStatus.Idle,
            pauseReason = reason,
            message = safeMessage,
            follow = state.follow,
            headphonesOnly = state.headphonesOnly,
        )
        ListenPauseReason.ConsentRevoked -> state.copy(
            status = ListenPlaybackStatus.Idle,
            pauseReason = reason,
            segmentIndex = null,
            segmentOrdinal = null,
            segmentOffset = 0,
            message = safeMessage,
        )
        ListenPauseReason.HeadphonesLost,
        ListenPauseReason.RouteUncertain -> state.copy(
            status = ListenPlaybackStatus.PausedForPrivacy,
            pauseReason = reason,
            message = safeMessage,
        )
        ListenPauseReason.FocusLost,
        ListenPauseReason.FocusDenied -> state.copy(
            status = ListenPlaybackStatus.PausedForFocus,
            pauseReason = reason,
            message = safeMessage,
        )
        ListenPauseReason.Gap -> state.copy(
            status = ListenPlaybackStatus.Gap,
            pauseReason = reason,
            message = safeMessage,
        )
        ListenPauseReason.EngineExhausted -> state.copy(
            status = ListenPlaybackStatus.Exhausted,
            pauseReason = reason,
            message = safeMessage,
        )
        ListenPauseReason.User,
        ListenPauseReason.Timer,
        ListenPauseReason.RevisionChanged,
        ListenPauseReason.NetworkLost,
        ListenPauseReason.AccessLost -> state.copy(
            status = ListenPlaybackStatus.Paused,
            pauseReason = reason,
            message = safeMessage,
        )
    }
}

// Generic UI copy only; never includes story text, titles or voice details.
fun privacyMessage(reason: ListenPauseReason): String? = when (reason) {
    ListenPauseReason.User -> null
    ListenPauseReason.FocusLost -> "Paused because another app took audio focus."
    ListenPauseReason.FocusDenied -> "Playback could not start because audio focus was denied."
    ListenPauseReason.ConsentRevoked -> "Playback stopped because speech consent was withdrawn."
    ListenPauseReason.HeadphonesLost -> "Paused because headphones were disconnected."
    ListenPauseReason.RouteUncertain -> "Paused because the audio route could not be confirmed."
    ListenPauseReason.Timer -> "Playback stopped by timer."
    ListenPauseReason.ContentInvalidated -> "Playback stopped because the content is no longer available."
    ListenPauseReason.RevisionChanged -> "Paused because the story was updated."
    ListenPauseReason.AccessLost -> "Paused because access is no longer available."
    ListenPauseReason.Gap -> "Paused while the next passage loads."
    ListenPauseReason.EngineExhausted -> "Paused because no approved voice could play."
    ListenPauseReason.NetworkLost -> "Paused because the network connection was lost."
}
