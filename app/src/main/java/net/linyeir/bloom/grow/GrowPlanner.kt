package net.linyeir.bloom.grow

import kotlinx.serialization.Serializable
import net.linyeir.bloom.content.GrowBlock
import net.linyeir.bloom.content.GrowExercise
import net.linyeir.bloom.content.GrowProgram
import kotlin.math.roundToInt

/** The three groups Grow trains, in the order of the circuit. */
enum class Group(val key: String) {
    Legs("legs"), Core("core"), Arms("arms");

    companion object {
        fun of(key: String): Group? = entries.firstOrNull { it.key == key }
    }
}

/** The answer to "How did today feel?". */
enum class Feeling(val key: String) { Easy("easy"), Right("right"), Tough("tough") }

/**
 * Saved progress of one six-week cycle. Maps are keyed by [Group.key], so the stored JSON stays
 * readable and survives a renamed enum.
 */
@Serializable
data class GrowState(
    /** Chosen exercise id per group. */
    val picks: Map<String, String>,
    /** Maximum at the start of this cycle, for the before and after at the end. */
    val startMax: Map<String, Int>,
    /** Last tested maximum (reps, or seconds for timed exercises). */
    val max: Map<String, Int>,
    /** Sessions completed in this cycle. */
    val done: Int = 0,
    /** Value of [done] at the last check-in. The starting point counts as a check-in at 0. */
    val checkedAt: Int = 0,
    /** Extra share on top of the progression per group, +5 % per "easy" session, reset at each check-in. */
    val boost: Map<String, Double> = emptyMap(),
    /** Maximum before the last check-in, for "Squats: 18 → 26". */
    val previousMax: Map<String, Int> = emptyMap(),
) {
    fun pick(g: Group): String = picks.getValue(g.key)
    fun max(g: Group): Int = max[g.key] ?: 0
}

/** What comes next in a cycle. */
sealed interface GrowNext {
    /** A training session. [index] counts from 0, [week] and [day] from 1. */
    data class Session(val index: Int, val week: Int, val day: Int) : GrowNext

    /** A check-in after [afterWeek]. The [final] one closes the cycle. */
    data class CheckIn(val afterWeek: Int, val final: Boolean) : GrowNext

    /** The six weeks are done: show before and after, then a new round or new exercises. */
    data object Finished : GrowNext
}

/**
 * The rules of Grow (`PLAN.md`, section 3 and appendix C), free of Android so they can be unit tested.
 *
 * - Sets 1 to 4 are a share of the last tested maximum. Within a block the share rises linearly per session
 *   from `start` to `end`. The last set is "as many as feel clean, at least X", X from `last_start` to `last_end`.
 * - After a session: "tough", or a last set below its minimum, repeats the session. "Easy", or a last set
 *   that beats the minimum by `easy_or_beat_by`, adds `bump` to that exercise for the following sessions.
 * - Check-ins after the weeks in `tests_after_weeks` set a new maximum and reset the extra share.
 */
class GrowPlanner(val program: GrowProgram) {
    private val schedule = program.schedule
    val sessionsPerWeek = schedule.sessionsPerWeek
    val totalSessions = schedule.weeks * schedule.sessionsPerWeek
    val rounds = schedule.rounds
    private val checkPoints = schedule.testsAfterWeeks.map { it * sessionsPerWeek }.toSet()

    fun exercises(g: Group): List<GrowExercise> = program.exercises[g.key].orEmpty()

    fun exercise(id: String): GrowExercise =
        program.exercises.values.flatten().first { it.id == id }

    fun exercise(state: GrowState, g: Group): GrowExercise = exercise(state.pick(g))

    /** A new cycle from the starting point the user entered. */
    fun start(picks: Map<Group, String>, max: Map<Group, Int>): GrowState {
        val m = max.mapKeys { it.key.key }.mapValues { it.value.coerceAtLeast(0) }
        return GrowState(picks = picks.mapKeys { it.key.key }, startMax = m, max = m)
    }

    fun next(state: GrowState): GrowNext = when {
        state.done in checkPoints && state.checkedAt < state.done ->
            GrowNext.CheckIn(afterWeek = state.done / sessionsPerWeek, final = state.done >= totalSessions)
        state.done >= totalSessions -> GrowNext.Finished
        else -> GrowNext.Session(state.done, state.done / sessionsPerWeek + 1, state.done % sessionsPerWeek + 1)
    }

    /**
     * Targets of the next session for one group, one per round. The last entry is the minimum for the
     * last set ("as many as feel clean, at least X").
     */
    fun targets(state: GrowState, g: Group, session: Int = state.done.coerceAtMost(totalSessions - 1)): List<Int> {
        val week = session / sessionsPerWeek + 1
        val block = blockFor(week)
        val firstSession = (block.weeks.min() - 1) * sessionsPerWeek
        val count = block.weeks.size * sessionsPerWeek
        val t = if (count > 1) (session - firstSession).coerceIn(0, count - 1).toDouble() / (count - 1) else 0.0
        val factor = 1.0 + (state.boost[g.key] ?: 0.0)
        val timed = exercise(state, g).timed
        val max = state.max(g)
        val shares = List(rounds - 1) { i ->
            val k = i % block.start.size
            lerp(block.start[k], block.end[k], t)
        } + lerp(block.lastStart, block.lastEnd, t)
        return shares.map { share -> amount(max * share * factor, timed) }
    }

    /** Applies a finished session. [lastSet] is what was done in the last set per group. */
    fun afterSession(state: GrowState, lastSet: Map<Group, Int>, feeling: Feeling): GrowState {
        val rules = program.adaptation
        val minimum = Group.entries.associateWith { targets(state, it).last() }
        val below = Group.entries.any { (lastSet[it] ?: minimum.getValue(it)) < minimum.getValue(it) }
        val repeat = feeling == Feeling.Tough || (rules.repeatIfBelowTarget && below)
        val boost = Group.entries.associate { g ->
            val target = minimum.getValue(g)
            val did = lastSet[g] ?: target
            val up = feeling != Feeling.Tough && did >= target &&
                (feeling == Feeling.Easy || did >= target + rules.easyOrBeatBy)
            g.key to (state.boost[g.key] ?: 0.0) + if (up) rules.bump else 0.0
        }
        return state.copy(done = if (repeat) state.done else (state.done + 1).coerceAtMost(totalSessions), boost = boost)
    }

    /** Applies a check-in: the new maximum replaces the old one, and the extra share starts again from zero. */
    fun afterCheckIn(state: GrowState, newMax: Map<Group, Int>): GrowState = state.copy(
        previousMax = state.max,
        max = state.max + newMax.mapKeys { it.key.key }.mapValues { it.value.coerceAtLeast(0) },
        boost = emptyMap(),
        checkedAt = state.done,
    )

    /** "Another round": the same exercises again, starting from the new maximum. */
    fun anotherRound(state: GrowState): GrowState =
        GrowState(picks = state.picks, startMax = state.max, max = state.max)

    /** Rough length of a session in minutes, for the start screen. */
    fun sessionMinutes(): Int = 20

    private fun blockFor(week: Int): GrowBlock =
        program.progression.firstOrNull { week in it.weeks } ?: program.progression.last()

    private fun lerp(a: Double, b: Double, t: Double) = a + (b - a) * t

    /** Reps are at least 1 (negatives for pull-ups at zero). Seconds are at least 5. */
    private fun amount(value: Double, timed: Boolean): Int =
        value.roundToInt().coerceAtLeast(if (timed) MIN_SECONDS else 1)

    companion object {
        const val MIN_SECONDS = 5
    }
}
