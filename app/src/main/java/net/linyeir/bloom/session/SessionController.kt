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
)

/**
 * Hält die laufende Session unabhängig von der Oberfläche (Q63). Die Activity zeigt [ui] an,
 * der [SessionService] hält den Prozess im Vordergrund und spiegelt den Zustand in die MediaSession
 * (Sperrbildschirm, Benachrichtigung, Kopfhörertasten).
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

    init {
        environment.recover()
    }

    fun start(programId: String, variantId: String) {
        stop()
        val s = settings.current
        val program = content.program(programId)
        val newPlan = PlanBuilder.build(
            program, variantId,
            options = PlanOptions(holdSeconds = s.holdSeconds, skippedSteps = s.skippedSteps),
        )
        if (newPlan.steps.isEmpty()) return
        plan = newPlan
        programTitle = program.title
        starts = LongArray(newPlan.steps.size).also { arr ->
            var acc = 0L
            newPlan.steps.forEachIndexed { i, step -> arr[i] = acc; acc += step.durationMs }
        }

        // Lautstärken: Der Medienkanal steht auf dem lauteren der beiden Regler,
        // Stimme und Gong werden relativ dazu abgesenkt. So sind beide unabhängig einstellbar.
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
        environment.holdAwake(newPlan.totalMs + WAKE_MARGIN_MS)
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
        publish(e) // sofort, damit die Oberfläche nie einen leeren Zustand sieht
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

    fun pause() = engine?.let {
        if (it.state.value.paused) return@let
        it.pause()
        voice.pause()
        environment.releaseAwake()
        publish(it)
    }

    fun resume() = engine?.let {
        pausedByFocus = false
        if (!it.state.value.paused || it.state.value.finished) return@let
        it.resume()
        voice.resume()
        _ui.value?.let { u -> environment.holdAwake(remainingTotalMs(u) + WAKE_MARGIN_MS) }
        publish(it)
    }

    fun togglePause() {
        if (_ui.value?.paused == true) resume() else pause()
    }

    fun next() = engine?.let { voice.clear(); it.next(); publish(it) }

    fun previous() = engine?.let { voice.clear(); it.previous(); publish(it) }

    /**
     * „Beenden“ während der Session. Ab der Hälfte zählt der Tag trotzdem und es geht zum
     * Abschlussbildschirm (freundlich statt streng), davor zurück zum Start.
     * Gibt true zurück, wenn der Abschlussbildschirm folgt.
     */
    fun end(): Boolean {
        val u = _ui.value ?: return false
        if (u.finished) return true
        if (u.totalProgress >= COUNTS_FROM) {
            voice.clear()
            engine?.stop()
            engine?.let { publish(it) }
            onFinished()
            return true
        }
        stop()
        return false
    }

    /** Session vollständig schließen (auch nach dem Abschlussbildschirm). */
    fun stop() {
        job?.cancel()
        job = null
        engine?.stop()
        engine = null
        plan = null
        voice.clear()
        releaseEnvironment()
        _ui.value = null
    }

    private fun onFinished() {
        job?.cancel()
        job = null
        settings.markDone(LocalDate.now())
        // Die Abschlussansage darf ausklingen, danach wird alles zurückgestellt.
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
        environment.restoreVolume()?.let { adjusted -> settings.update { it.copy(voiceVolume = adjusted) } }
        environment.releaseAwake()
    }

    /** Optionales kurzes Vibrieren beim Gong (Q56, standardmäßig aus). */
    private fun buzz() {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        vibrator.vibrate(VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun remainingTotalMs(u: SessionUi): Long {
        val p = plan ?: return 0
        return p.totalMs - (starts[u.index] + u.elapsedInStepMs)
    }

    private fun publish(e: SessionEngine) {
        val s = e.state.value
        val plan = e.plan
        val index = s.stepIndex.coerceAtMost(plan.steps.lastIndex)
        val step = plan.steps[index]
        val done = starts[index] + s.stepElapsedMs
        _ui.value = SessionUi(
            programId = plan.programId,
            programTitle = programTitle,
            step = step,
            nextTitle = plan.steps.getOrNull(index + 1)?.title,
            index = index,
            count = plan.steps.size,
            elapsedInStepMs = s.stepElapsedMs,
            remainingMs = (step.durationMs - s.stepElapsedMs).coerceAtLeast(0),
            stepProgress = if (step.durationMs > 0) s.stepElapsedMs.toFloat() / step.durationMs else 1f,
            totalProgress = if (plan.totalMs > 0) done.toFloat() / plan.totalMs else 1f,
            paused = s.paused,
            finished = s.finished,
        )
    }

    private companion object {
        const val TICK_MS = 100L
        const val WAKE_MARGIN_MS = 10 * 60_000L
        const val FINISH_GRACE_MS = 8_000L
        const val COUNTS_FROM = 0.5f
    }
}
