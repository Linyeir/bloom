package net.linyeir.bloom.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SessionState(
    val stepIndex: Int = 0,
    val stepElapsedMs: Long = 0,
    val paused: Boolean = false,
    val finished: Boolean = false,
)

/**
 * Time-driven state machine of a session. It has no clock of its own: the caller reports the time
 * that passed through [advanceBy], which makes the engine fully testable. Events (lines, sounds)
 * go out through [onEvent] as soon as their time is reached.
 */
class SessionEngine(
    val plan: SessionPlan,
    private val onEvent: (SessionEvent) -> Unit,
) {
    private val _state = MutableStateFlow(SessionState(finished = plan.steps.isEmpty()))
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private var nextEvent = 0
    private var started = false

    fun start() {
        if (started) return
        started = true
        fireDue(0)
    }

    fun advanceBy(deltaMs: Long) {
        if (!started) start()
        var remaining = deltaMs
        while (remaining > 0) {
            val s = _state.value
            if (s.paused || s.finished) return
            val step = plan.steps[s.stepIndex]
            val left = step.durationMs - s.stepElapsedMs
            if (step.waitsForUser || remaining < left) {
                val t = s.stepElapsedMs + remaining
                _state.value = s.copy(stepElapsedMs = t)
                fireDue(t)
                remaining = 0
            } else {
                remaining -= left
                _state.value = s.copy(stepElapsedMs = step.durationMs)
                fireDue(step.durationMs)
                moveTo(s.stepIndex + 1)
            }
        }
    }

    fun pause() {
        _state.value = _state.value.copy(paused = true)
    }

    /** Continues, and sends what became due while paused (the first line of a step that was skipped to). */
    fun resume() {
        _state.value = _state.value.copy(paused = false)
        if (started) fireDue(_state.value.stepElapsedMs)
    }

    fun togglePause() = if (_state.value.paused) resume() else pause()

    fun next() {
        if (!_state.value.finished) moveTo(_state.value.stepIndex + 1)
    }

    /** After more than 3 s in a step: restart the step, otherwise go to the previous one. */
    fun previous() {
        val s = _state.value
        if (s.finished) return
        moveTo(if (s.stepElapsedMs > 3_000) s.stepIndex else maxOf(0, s.stepIndex - 1))
    }

    /** Jumps to step [index] (counting from 0). Past the last step the session finishes. */
    fun goTo(index: Int) {
        if (!_state.value.finished) moveTo(index.coerceAtLeast(0))
    }

    fun stop() {
        _state.value = _state.value.copy(finished = true)
    }

    private fun moveTo(index: Int) {
        val paused = _state.value.paused
        nextEvent = 0
        if (index >= plan.steps.size) {
            _state.value = _state.value.copy(finished = true)
            return
        }
        _state.value = SessionState(stepIndex = index, stepElapsedMs = 0, paused = paused)
        if (started) fireDue(0)
    }

    private fun fireDue(t: Long) {
        val s = _state.value
        if (s.finished || s.paused) return
        val events = plan.steps[s.stepIndex].events
        while (nextEvent < events.size && events[nextEvent].atMs <= t) {
            onEvent(events[nextEvent].event)
            nextEvent++
        }
    }
}
