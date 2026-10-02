package net.linyeir.bloom.engine

import net.linyeir.bloom.content.Program
import net.linyeir.bloom.content.Step
import kotlin.random.Random

sealed interface SessionEvent {
    /** Eine Ansage, [key] ist der Audio-Schlüssel. */
    data class Say(val key: String) : SessionEvent

    /** Ein erzeugter Klang: "gong" oder "tick". */
    data class Sound(val name: String) : SessionEvent
}

data class TimedEvent(val atMs: Long, val event: SessionEvent)

data class PlannedStep(
    val id: String,
    val type: String,
    val title: String,
    val hint: String,
    val pose: String?,
    val durationMs: Long,
    val sides: Int,
    val showTimer: Boolean,
    val sectionTitle: String,
    val events: List<TimedEvent>,
)

data class SessionPlan(
    val programId: String,
    val variantId: String,
    val steps: List<PlannedStep>,
) {
    val totalMs: Long = steps.sumOf { it.durationMs }
}

/** Wählt Sätze aus Pools zufällig, aber nie zweimal hintereinander denselben. */
class PoolPicker(private val pools: Map<String, List<String>>, private val random: Random) {
    private val last = mutableMapOf<String, String>()

    fun pick(pool: String): String? {
        val items = pools[pool].orEmpty()
        if (items.isEmpty()) return null
        val candidates = if (items.size > 1) items.filter { it != last[pool] } else items
        val choice = candidates[random.nextInt(candidates.size)]
        last[pool] = choice
        return choice
    }
}

/** Nutzereinstellungen, die den Ablauf verändern. */
data class PlanOptions(
    /** Haltedauer pro Seite für Dehnungen (Q46). Betrifft Halte-Schritte mit 30 s pro Seite. */
    val holdSeconds: Int = 30,
    /** Abgeschaltete Schritte als "programm/schritt". */
    val skippedSteps: Set<String> = emptySet(),
)

object PlanBuilder {
    /** Halte-Schritte mit genau dieser Dauer pro Seite folgen der Einstellung „Haltedauer“. */
    const val ADJUSTABLE_HOLD_MS = 30_000L

    fun build(
        program: Program,
        variantId: String,
        random: Random = Random.Default,
        options: PlanOptions = PlanOptions(),
    ): SessionPlan {
        val variant = program.variants.first { it.id == variantId }
        val picker = PoolPicker(program.pools, random)
        val steps = variant.sectionIds.flatMap { sectionId ->
            val section = program.sections.first { it.id == sectionId }
            section.steps
                .filter { "${program.id}/${it.id}" !in options.skippedSteps }
                .map { it.scaled(options.holdSeconds * 1_000L).toPlanned(section.title, picker) }
        }
        return SessionPlan(program.id, variantId, steps)
    }

    /**
     * Streckt oder staucht einen Halte-Schritt auf die gewünschte Dauer pro Seite. Ansagen bleiben
     * auf ihrer Seite und behalten ihren relativen Zeitpunkt, der Seitenwechsel fällt genau auf die neue Grenze.
     */
    internal fun Step.scaled(sideMs: Long): Step {
        if (type != "hold" || sides < 1) return this
        val oldSide = durationMs / sides
        if (oldSide != ADJUSTABLE_HOLD_MS || sideMs == oldSide) return this
        return copy(
            durationMs = sideMs * sides,
            cues = cues.map { cue ->
                val side = (cue.atMs / oldSide).coerceAtMost(sides - 1L)
                val offset = cue.atMs - side * oldSide
                cue.copy(atMs = side * sideMs + offset * sideMs / oldSide)
            },
        )
    }

    private fun Step.toPlanned(sectionTitle: String, picker: PoolPicker) = PlannedStep(
        id = id,
        type = type,
        title = title,
        hint = hint,
        pose = pose,
        durationMs = durationMs,
        sides = sides,
        showTimer = showTimer,
        sectionTitle = sectionTitle,
        events = cues.mapNotNull { cue ->
            when {
                cue.say != null -> TimedEvent(cue.atMs, SessionEvent.Say(cue.say))
                cue.pool != null -> picker.pick(cue.pool)?.let { TimedEvent(cue.atMs, SessionEvent.Say(it)) }
                cue.sound != null -> TimedEvent(cue.atMs, SessionEvent.Sound(cue.sound))
                else -> null
            }
        }.sortedBy { it.atMs },
    )
}
