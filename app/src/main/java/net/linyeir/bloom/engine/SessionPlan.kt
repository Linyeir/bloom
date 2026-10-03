package net.linyeir.bloom.engine

import net.linyeir.bloom.content.Program
import net.linyeir.bloom.content.Step
import net.linyeir.bloom.grow.GrowStep
import kotlin.random.Random

sealed interface SessionEvent {
    /** A spoken line, [key] is its audio key. */
    data class Say(val key: String) : SessionEvent

    /** A synthesised sound: "gong" or "tick". */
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
    /**
     * The step only ends when the user moves on (Grow: a set ends with "Done"). [durationMs] is then
     * only a nominal length for the progress and the halfway rule.
     */
    val waitsForUser: Boolean = false,
    /** Extra data of a Grow step (target, round, next exercise). */
    val grow: GrowStep? = null,
)

data class SessionPlan(
    val programId: String,
    val variantId: String,
    val steps: List<PlannedStep>,
) {
    val totalMs: Long = steps.sumOf { it.durationMs }
}

/** Picks lines from pools at random, never the same one twice in a row. */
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

/** User settings that change the sequence. */
data class PlanOptions(
    /** Hold length per side for stretches (Q46). Applies to hold steps of 30 s per side. */
    val holdSeconds: Int = 30,
    /** Steps switched off, as "program/step". */
    val skippedSteps: Set<String> = emptySet(),
)

object PlanBuilder {
    /** Hold steps of exactly this length per side follow the "hold each stretch" setting. */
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
     * Stretches or shrinks a hold step to the wanted length per side. Cues stay on their side and keep
     * their relative time, and the side switch lands exactly on the new boundary.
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
