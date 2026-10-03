package net.linyeir.bloom.grow

import net.linyeir.bloom.engine.PlannedStep
import net.linyeir.bloom.engine.PoolPicker
import net.linyeir.bloom.engine.SessionEvent
import net.linyeir.bloom.engine.SessionPlan
import net.linyeir.bloom.engine.TimedEvent
import kotlin.random.Random

/**
 * Turns the next Grow session or check-in into a [SessionPlan] for the normal session engine, so Grow
 * gets the background session, lock screen controls, quiet mode and volume handling for free.
 *
 * A session: warm-up, then five rounds of legs, core and arms with a switch countdown between two sets,
 * then the closing line and the gong. The voice only names the exercise (Q89). Sets wait for "Done".
 */
object GrowPlanBuilder {
    const val PROGRAM_ID = "grow"
    const val VARIANT_SESSION = "session"
    const val VARIANT_CHECK_IN = "check_in"

    /** Nominal length of a set, only for the progress bar and the halfway rule. */
    const val SET_NOMINAL_MS = 45_000L
    const val TEST_NOMINAL_MS = 60_000L
    const val INTRO_MS = 14_000L
    const val CLOSING_MS = 8_000L
    const val CLOSING_GONG_MS = 5_000L

    /** The warm-up starts with the gong, its lines follow a moment later. */
    const val WARMUP_LEAD_MS = 2_000L

    fun session(planner: GrowPlanner, state: GrowState, random: Random = Random.Default): SessionPlan {
        val next = planner.next(state)
        require(next is GrowNext.Session) { "No session due: $next" }
        val program = planner.program
        val picker = PoolPicker(program.pools, random)
        val base = GrowStep(GrowStepKind.Warmup, week = next.week, day = next.day, checkIn = false)
        val rounds = planner.rounds
        val targets = Group.entries.associateWith { planner.targets(state, it, next.index) }
        val sets = (1..rounds).flatMap { r -> Group.entries.map { g -> r to g } }
        val switchMs = program.schedule.switchCountdown * 1_000L

        val steps = mutableListOf(warmup(planner, base))
        sets.forEachIndexed { i, (round, g) ->
            val ex = planner.exercise(state, g)
            val events = buildList {
                if (i == 0) picker.pick("start")?.let { add(TimedEvent(0, SessionEvent.Say(it))) }
                if (round == rounds && g == Group.entries.first()) picker.pick("last")?.let { add(TimedEvent(0, SessionEvent.Say(it))) }
                add(TimedEvent(0, SessionEvent.Say(ex.say)))
            }
            steps += PlannedStep(
                id = "set-${i + 1}", type = "set", title = ex.title, hint = ex.hint, pose = ex.pose,
                durationMs = SET_NOMINAL_MS, sides = 1, showTimer = false, sectionTitle = label(next.week, next.day),
                events = events, waitsForUser = true,
                grow = base.copy(
                    kind = GrowStepKind.Set, group = g, timed = ex.timed, round = round, rounds = rounds,
                    number = i + 1, count = sets.size, target = targets.getValue(g)[round - 1], last = round == rounds,
                ),
            )
            val following = sets.getOrNull(i + 1) ?: return@forEachIndexed
            val (nextRound, nextGroup) = following
            val nextEx = planner.exercise(state, nextGroup)
            steps += switch(
                id = "switch-${i + 1}", ms = switchMs, sectionTitle = label(next.week, next.day),
                grow = base.copy(
                    kind = GrowStepKind.Switch, round = nextRound, rounds = rounds, number = i + 1, count = sets.size,
                    nextTitle = nextEx.title, nextTarget = targets.getValue(nextGroup)[nextRound - 1],
                    nextTimed = nextEx.timed, nextHint = nextEx.hint, nextLast = nextRound == rounds,
                ),
            )
        }
        steps += closing(
            sectionTitle = label(next.week, next.day),
            line = picker.pick("closing"),
            grow = base.copy(kind = GrowStepKind.Closing),
        )
        return SessionPlan(PROGRAM_ID, VARIANT_SESSION, steps)
    }

    /** A check-in: warm-up, a short explanation, then each exercise once, as many as feel good. */
    fun checkIn(planner: GrowPlanner, state: GrowState): SessionPlan {
        val next = planner.next(state)
        require(next is GrowNext.CheckIn) { "No check-in due: $next" }
        val program = planner.program
        val base = GrowStep(GrowStepKind.Warmup, week = next.afterWeek, day = 0, checkIn = true)
        val title = CHECK_IN_TITLE
        val switchMs = program.schedule.switchCountdown * 1_000L
        val groups = Group.entries

        val steps = mutableListOf(warmup(planner, base))
        steps += PlannedStep(
            id = "intro", type = "guided", title = title, hint = program.tests["intro"]?.let { program.texts[it] }.orEmpty(),
            pose = null, durationMs = INTRO_MS, sides = 1,
            showTimer = false, sectionTitle = title,
            events = listOfNotNull(program.tests["intro"]?.let { TimedEvent(0, SessionEvent.Say(it)) }),
            grow = base.copy(kind = GrowStepKind.Intro),
        )
        groups.forEachIndexed { i, g ->
            val ex = planner.exercise(state, g)
            steps += PlannedStep(
                id = "test-${i + 1}", type = "test", title = ex.title, hint = ex.hint, pose = ex.pose,
                durationMs = TEST_NOMINAL_MS, sides = 1, showTimer = false, sectionTitle = title,
                events = listOf(TimedEvent(0, SessionEvent.Say(ex.say))), waitsForUser = true,
                grow = base.copy(
                    kind = GrowStepKind.Test, group = g, timed = ex.timed, number = i + 1, count = groups.size,
                    target = state.max(g),
                ),
            )
            val nextGroup = groups.getOrNull(i + 1) ?: return@forEachIndexed
            val nextEx = planner.exercise(state, nextGroup)
            steps += switch(
                id = "switch-${i + 1}", ms = switchMs, sectionTitle = title,
                grow = base.copy(
                    kind = GrowStepKind.Switch, number = i + 1, count = groups.size,
                    nextTitle = nextEx.title, nextTarget = state.max(nextGroup), nextTimed = nextEx.timed, nextHint = nextEx.hint,
                ),
            )
        }
        steps += closing(
            sectionTitle = title,
            line = program.tests[if (next.final) "outro_final" else "outro_mid"],
            grow = base.copy(kind = GrowStepKind.Closing),
        )
        return SessionPlan(PROGRAM_ID, VARIANT_CHECK_IN, steps)
    }

    /** "Week 2 · Day 3", also used as the step's section title in the media notification. */
    fun label(week: Int, day: Int) = "Week $week · Day $day"

    const val CHECK_IN_TITLE = "Check-in"

    private fun warmup(planner: GrowPlanner, grow: GrowStep): PlannedStep {
        val w = planner.program.warmup
        return PlannedStep(
            id = w.id, type = w.type, title = w.title, hint = w.hint, pose = w.pose,
            durationMs = w.durationMs + WARMUP_LEAD_MS, sides = 1, showTimer = true,
            sectionTitle = if (grow.checkIn) CHECK_IN_TITLE else label(grow.week, grow.day),
            events = listOf(TimedEvent(0, SessionEvent.Sound("gong"))) + w.cues.mapNotNull { cue ->
                cue.say?.let { TimedEvent(cue.atMs + WARMUP_LEAD_MS, SessionEvent.Say(it)) }
            },
            grow = grow.copy(kind = GrowStepKind.Warmup),
        )
    }

    /** Ten seconds to switch, three soft ticks before the next set. */
    private fun switch(id: String, ms: Long, sectionTitle: String, grow: GrowStep) = PlannedStep(
        id = id, type = "switch", title = "Switch", hint = "", pose = null, durationMs = ms, sides = 1,
        showTimer = true, sectionTitle = sectionTitle,
        events = (3 downTo 1).map { s -> TimedEvent(ms - s * 1_000L, SessionEvent.Sound("tick")) }.filter { it.atMs > 0 },
        grow = grow,
    )

    private fun closing(sectionTitle: String, line: String?, grow: GrowStep) = PlannedStep(
        id = "closing", type = "transition", title = "", hint = "", pose = null, durationMs = CLOSING_MS, sides = 1,
        showTimer = false, sectionTitle = sectionTitle,
        events = listOfNotNull(
            line?.let { TimedEvent(0, SessionEvent.Say(it)) },
            TimedEvent(CLOSING_GONG_MS, SessionEvent.Sound("gong")),
        ),
        grow = grow,
    )
}
