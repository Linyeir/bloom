package net.linyeir.bloom.session

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.linyeir.bloom.audio.ToneSynth
import net.linyeir.bloom.audio.VoicePlayer
import net.linyeir.bloom.content.ContentRepository
import net.linyeir.bloom.engine.PlanBuilder
import net.linyeir.bloom.engine.PlanOptions
import net.linyeir.bloom.engine.PlannedStep
import net.linyeir.bloom.engine.SessionEngine
import net.linyeir.bloom.engine.SessionEvent
import net.linyeir.bloom.engine.SessionPlan
import net.linyeir.bloom.grow.Group
import net.linyeir.bloom.grow.GrowStepKind
import net.linyeir.bloom.settings.SettingsRepository
import java.time.LocalDate

data class SessionUi(
    val programId: String,
    val programTitle: String,
    val step: PlannedStep,
    val nextTitle: String?,
    val index: Int,
    val count: Int,
    val elapsedInStepMs: Long,
    val remainingMs: Long,
    val stepProgress: Float,
    val totalProgress: Float,
    val paused: Boolean,
    val finished: Boolean,
    /** Grow: the reps (or seconds) shown on a set or test step, changed with + and −. */
    val reps: Int? = null,
    /** Settle: number of formula marks at the top (0 = none) and the current one (-1 = before the first). */
    val marks: Int = 0,
    val mark: Int = -1,
)

/** What a finished Grow session or check-in produced. Only [complete] runs change the plan. */
data class GrowOutcome(
    val checkIn: Boolean,
    /** Every set (or test) was confirmed with "Done". */
    val complete: Boolean,
    /** Reps or seconds of the last set per group (sessions). */
    val lastSet: Map<Group, Int>,
    /** Entered maximum per group (check-ins). */
    val tested: Map<Group, Int>,
)

/**
 * Holds the running session independently of the UI (Q63). The activity shows [ui], the
 * [SessionService] keeps the process in the foreground and mirrors the state into the media session
 * (lock screen, notification, headphone buttons).
 */
class SessionController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val content: ContentRepository,
    private val voice: VoicePlayer,
    private val tones: ToneSynth,
    private val settings: SettingsRepository,
) {
    val environment = SessionEnvironment(context)

    private val _ui = MutableStateFlow<SessionUi?>(null)
    val ui: StateFlow<SessionUi?> = _ui.asStateFlow()

    var plan: SessionPlan? = null
        private set
    private var programTitle = ""
    private var engine: SessionEngine? = null
    private var job: Job? = null
    private var starts = LongArray(0)
    private var pausedByFocus = false
    private var released = true

    /** Grow: reps per step, starting at the target. */
    private var reps = IntArray(0)

    /** Index up to which steps were passed (for [growOutcome]). */
    private var passed = 0

    /** The session was ended with "end" after the halfway point rather than running to its end. */
    private var endedEarly = false

    init {
        environment.recover()
    }

    fun start(programId: String, variantId: String) {
        val s = settings.current
        val program = content.program(programId)
        val newPlan = PlanBuilder.build(
            program, variantId,
            options = PlanOptions(holdSeconds = s.holdSeconds, skippedSteps = s.skippedSteps),
        )
        run(newPlan, program.title)
    }

    /** Starts a Grow session or check-in, built by [net.linyeir.bloom.grow.GrowPlanBuilder]. */
    fun startGrow(growPlan: SessionPlan, title: String) = run(growPlan, title)

    private fun run(newPlan: SessionPlan, title: String) {
        stop()
        val s = settings.current
        if (newPlan.steps.isEmpty()) return
        plan = newPlan
        programTitle = title
        reps = IntArray(newPlan.steps.size) { newPlan.steps[it].grow?.target ?: 0 }
        passed = 0
        endedEarly = false
        pausedByFocus = false
        starts = LongArray(newPlan.steps.size).also { arr ->
            var acc = 0L
            newPlan.steps.forEachIndexed { i, step -> arr[i] = acc; acc += step.durationMs }
        }

        // Volumes: the media channel follows the louder of the two sliders, and voice and gong are
        // lowered relative to it. That way both can be set independently.
        val loudest = maxOf(s.voiceVolume, s.gongVolume, 0.05f)
        voice.voice = s.voice
        voice.gain = s.voiceVolume / loudest
        tones.gain = s.gongVolume / loudest
        environment.applyVolume(loudest)
        if (s.quietMode) environment.quietOn()
        environment.requestFocus(
            onLoss = { transient ->
                if (_ui.value?.paused == false) {
                    pausedByFocus = transient
                    pause()
                }
            },
            onGain = { if (pausedByFocus) resume() },
        )
        // Grow sets wait for "Done", so such a session can take longer than its nominal length.
        val open = if (newPlan.steps.any { it.waitsForUser }) OPEN_STEPS_EXTRA_MS else 0L
        environment.holdAwake(newPlan.totalMs + open + WAKE_MARGIN_MS)
        released = false

        val e = SessionEngine(newPlan) { ev ->
            when (ev) {
                is SessionEvent.Say -> voice.say(ev.key)
                is SessionEvent.Sound -> {
                    tones.play(ev.name)
                    if (s.vibration && ev.name == "gong") buzz()
                }
            }
        }
        engine = e
        e.start()
        publish(e) // right away, so the UI never sees an empty state
        context.startService(Intent(context, SessionService::class.java))

        job = scope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(TICK_MS)
                val now = SystemClock.elapsedRealtime()
                e.advanceBy(now - last)
                last = now
                publish(e)
                if (e.state.value.finished) {
                    onFinished()
                    break
                }
            }
        }
    }

    /** Quiet mode ends while paused, so a forgotten session never holds back calls or messages. */
    fun pause() = engine?.let {
        if (it.state.value.paused) return@let
        it.pause()
        voice.pause()
        environment.quietOff()
        environment.releaseAwake()
        publish(it)
    }

    fun resume() = engine?.let {
        if (it.state.value.paused && !it.state.value.finished && !environment.regainFocus()) return@let
        pausedByFocus = false
        if (!it.state.value.paused || it.state.value.finished) return@let
        if (settings.current.quietMode) environment.quietOn()
        it.resume()
        voice.resume()
        _ui.value?.let { u -> environment.holdAwake(remainingTotalMs(u) + WAKE_MARGIN_MS) }
        publish(it)
    }

    fun togglePause() {
        if (_ui.value?.paused == true) resume() else pause()
    }

    fun next() = engine?.let { voice.clear(); it.next(); publish(it) }

    /**
     * "Finish early" in a meditation: jumps to the last section of the plan (Settle's coming back,
     * Wake's closing), so a session never ends in the middle of stillness. In the last section it is "next".
     */
    fun finishEarly() = engine?.let {
        voice.clear()
        val steps = it.plan.steps
        val lastSection = steps.last().sectionTitle
        val target = steps.indexOfFirst { s -> s.sectionTitle == lastSection }
        if (target > it.state.value.stepIndex) it.goTo(target) else it.next()
        publish(it)
    }

    /** Grow: one rep (or second) more or less on the current set or test. */
    fun adjustReps(delta: Int) {
        val current = _ui.value?.reps ?: return
        setReps(current + delta)
    }

    /** Grow: sets the reps (or seconds) of the current set or test, for example from the plank timer. */
    fun setReps(value: Int) {
        val e = engine ?: return
        val i = e.state.value.stepIndex
        if (i !in reps.indices || e.plan.steps[i].grow == null) return
        reps[i] = value.coerceIn(0, MAX_REPS)
        publish(e)
    }

    /** Grow: what the session produced, or null if the running plan is not Grow. */
    fun growOutcome(): GrowOutcome? {
        val p = plan ?: return null
        val steps = p.steps
        val counted = steps.indices.filter { steps[it].grow?.kind == GrowStepKind.Set || steps[it].grow?.kind == GrowStepKind.Test }
        if (counted.isEmpty()) return null
        val checkIn = steps.any { it.grow?.checkIn == true }
        fun valuesOf(kind: GrowStepKind, onlyLast: Boolean) = counted
            .filter { steps[it].grow?.kind == kind && (!onlyLast || steps[it].grow?.last == true) }
            .mapNotNull { i -> steps[i].grow?.group?.let { g -> g to reps[i] } }
            .toMap()
        return GrowOutcome(
            checkIn = checkIn,
            complete = counted.all { it < passed },
            lastSet = valuesOf(GrowStepKind.Set, onlyLast = true),
            tested = valuesOf(GrowStepKind.Test, onlyLast = false),
        )
    }

    fun previous() = engine?.let { voice.clear(); it.previous(); publish(it) }

    /**
     * "End" during a session. From the halfway point the day still counts and the done screen follows
     * (kind rather than strict), before that it goes back to the start.
     * Returns true when the done screen follows.
     */
    fun end(): Boolean {
        val u = _ui.value ?: return false
        if (u.finished) return true
        if (u.totalProgress >= COUNTS_FROM) {
            endedEarly = true
            voice.fadeOut()
            engine?.stop()
            engine?.let { publish(it) }
            onFinished()
            return true
        }
        stop(fade = true)
        return false
    }

    /** Closes the session completely (also after the done screen). With [fade] a running line fades out. */
    fun stop(fade: Boolean = false) {
        job?.cancel()
        job = null
        engine?.stop()
        engine = null
        plan = null
        if (fade) voice.fadeOut() else voice.clear()
        releaseEnvironment()
        _ui.value = null
    }

    private fun onFinished() {
        job?.cancel()
        job = null
        settings.markDone(LocalDate.now())
        // Let the closing line finish, then restore everything.
        scope.launch {
            delay(FINISH_GRACE_MS)
            if (_ui.value?.finished == true) releaseEnvironment()
        }
    }

    private fun releaseEnvironment() {
        if (released) return
        released = true
        environment.abandonFocus()
        environment.quietOff()
        environment.restoreVolume()?.let { adjusted -> settings.update { it.withLoudestVolume(adjusted) } }
        environment.releaseAwake()
    }

    /** Optional short vibration with the gong (Q56, off by default). */
    private fun buzz() {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        vibrator.vibrate(VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun remainingTotalMs(u: SessionUi): Long {
        val p = plan ?: return 0
        val open = if (p.steps.any { it.waitsForUser }) OPEN_STEPS_EXTRA_MS else 0L
        return (p.totalMs - (starts[u.index] + u.elapsedInStepMs)).coerceAtLeast(0) + open
    }

    private fun publish(e: SessionEngine) {
        val s = e.state.value
        val plan = e.plan
        val index = s.stepIndex.coerceAtMost(plan.steps.lastIndex)
        val step = plan.steps[index]
        // Steps behind the current one count as passed. A plan that ran to its end has passed them all.
        passed = maxOf(passed, if (s.finished && !endedEarly) plan.steps.size else index)
        // Open steps (Grow sets) keep counting past their nominal length, the progress does not.
        val elapsed = s.stepElapsedMs.coerceAtMost(step.durationMs)
        val done = starts[index] + elapsed
        // Settle shows one mark per formula, from "Calm" to "Rest" (every stillness step after arriving)
        val formulas = if (plan.programId == SETTLE_ID) stillnessAfterFirst(plan) else emptyList()
        _ui.value = SessionUi(
            programId = plan.programId,
            programTitle = programTitle,
            step = step,
            nextTitle = plan.steps.getOrNull(index + 1)?.title,
            index = index,
            count = plan.steps.size,
            elapsedInStepMs = s.stepElapsedMs,
            remainingMs = (step.durationMs - s.stepElapsedMs).coerceAtLeast(0),
            stepProgress = if (step.durationMs > 0) elapsed.toFloat() / step.durationMs else 1f,
            totalProgress = if (plan.totalMs > 0) done.toFloat() / plan.totalMs else 1f,
            paused = s.paused,
            finished = s.finished,
            reps = if (step.grow?.kind == GrowStepKind.Set || step.grow?.kind == GrowStepKind.Test) reps.getOrNull(index) else null,
            marks = formulas.size,
            mark = formulas.indexOf(index),
        )
    }

    private var formulaCache: Pair<SessionPlan, List<Int>>? = null

    private fun stillnessAfterFirst(p: SessionPlan): List<Int> =
        formulaCache?.takeIf { it.first === p }?.second
            ?: p.steps.indices.filter { p.steps[it].type == "stillness" }.drop(1).also { formulaCache = p to it }

    private companion object {
        const val SETTLE_ID = "autogenic"
        const val TICK_MS = 100L
        const val WAKE_MARGIN_MS = 10 * 60_000L
        const val FINISH_GRACE_MS = 8_000L
        const val COUNTS_FROM = 0.5f
        const val MAX_REPS = 999
        const val OPEN_STEPS_EXTRA_MS = 30 * 60_000L
    }
}
