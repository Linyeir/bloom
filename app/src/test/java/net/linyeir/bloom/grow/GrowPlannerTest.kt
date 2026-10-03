package net.linyeir.bloom.grow

import kotlinx.serialization.json.Json
import net.linyeir.bloom.content.Cue
import net.linyeir.bloom.content.GrowAdaptation
import net.linyeir.bloom.content.GrowBlock
import net.linyeir.bloom.content.GrowExercise
import net.linyeir.bloom.content.GrowProgram
import net.linyeir.bloom.content.GrowSchedule
import net.linyeir.bloom.content.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The same numbers as content/programs/grow.yaml. */
internal fun testProgram() = GrowProgram(
    id = "grow", title = "Grow",
    pools = mapOf("start" to listOf("s1", "s2"), "last" to listOf("l1", "l2"), "closing" to listOf("c1", "c2")),
    warmup = Step(
        id = "grow_warmup", type = "guided", title = "Warm-up", durationMs = 120_000,
        cues = listOf(Cue(0, say = "w0"), Cue(105_000, say = "w105")),
    ),
    exercises = mapOf(
        "legs" to listOf(GrowExercise("squats", "Squats", "say_squats"), GrowExercise("wall_sit", "Wall sit", "say_wall", timed = true)),
        "core" to listOf(GrowExercise("crunches", "Crunches", "say_crunches"), GrowExercise("plank", "Plank", "say_plank", timed = true)),
        "arms" to listOf(GrowExercise("push_ups", "Push-ups", "say_push"), GrowExercise("pull_ups", "Pull-ups", "say_pull", needs = "bar")),
    ),
    schedule = GrowSchedule(weeks = 6, sessionsPerWeek = 3, rounds = 5, switchCountdown = 10, testsAfterWeeks = listOf(2, 4, 6)),
    progression = listOf(
        GrowBlock(1, listOf(1, 2), listOf(0.50, 0.55, 0.50, 0.45), listOf(0.60, 0.65, 0.60, 0.55), 0.55, 0.65),
        GrowBlock(2, listOf(3, 4), listOf(0.55, 0.60, 0.55, 0.50), listOf(0.65, 0.70, 0.65, 0.60), 0.60, 0.70),
        GrowBlock(3, listOf(5, 6), listOf(0.60, 0.65, 0.60, 0.55), listOf(0.70, 0.75, 0.70, 0.65), 0.70, 0.80),
    ),
    adaptation = GrowAdaptation(easyOrBeatBy = 3, bump = 0.05, repeatIfBelowTarget = true),
    feedback = mapOf("easy" to "Next time a little more.", "right" to "Keep the pace.", "tough" to "Next time we repeat this one."),
    tests = mapOf("intro" to "t_intro", "outro_mid" to "t_mid", "outro_final" to "t_final"),
)

class GrowPlannerTest {
    private val planner = GrowPlanner(testProgram())
    private val picks = mapOf(Group.Legs to "squats", Group.Core to "crunches", Group.Arms to "push_ups")
    private val start = planner.start(picks, mapOf(Group.Legs to 20, Group.Core to 30, Group.Arms to 10))

    @Test
    fun firstSessionUsesTheStartOfBlockOne() {
        assertEquals(GrowNext.Session(index = 0, week = 1, day = 1), planner.next(start))
        // 20 × 50/55/50/45 % and at least 55 %
        assertEquals(listOf(10, 11, 10, 9, 11), planner.targets(start, Group.Legs))
        assertEquals(listOf(15, 17, 15, 14, 17), planner.targets(start, Group.Core))
    }

    @Test
    fun targetsRiseThroughTheBlock() {
        // Sixth session (week 2, day 3) is the end of block 1: 60/65/60/55 %, at least 65 %
        assertEquals(listOf(12, 13, 12, 11, 13), planner.targets(start.copy(done = 5), Group.Legs))
        assertEquals(GrowNext.Session(index = 5, week = 2, day = 3), planner.next(start.copy(done = 5)))
    }

    @Test
    fun justRightAdvancesWithoutBoost() {
        val s = planner.afterSession(start, lastSet(start), Feeling.Right)
        assertEquals(1, s.done)
        assertEquals(0.0, s.boost.getValue("legs"), 1e-9)
    }

    @Test
    fun easyAddsFivePercentToEveryExercise() {
        val s = planner.afterSession(start, lastSet(start), Feeling.Easy)
        assertEquals(1, s.done)
        Group.entries.forEach { assertEquals(0.05, s.boost.getValue(it.key), 1e-9) }
        // Session 2 at 20 reps: share × 1.05
        val plain = planner.targets(start.copy(done = 1), Group.Legs)
        val boosted = planner.targets(s, Group.Legs)
        assertTrue(boosted.zip(plain).all { (b, p) -> b >= p })
        assertTrue(boosted.zip(plain).any { (b, p) -> b > p })
    }

    @Test
    fun beatingTheLastSetBoostsOnlyThatExercise() {
        val did = lastSet(start) + (Group.Arms to planner.targets(start, Group.Arms).last() + 3)
        val s = planner.afterSession(start, did, Feeling.Right)
        assertEquals(0.05, s.boost.getValue("arms"), 1e-9)
        assertEquals(0.0, s.boost.getValue("legs"), 1e-9)
    }

    @Test
    fun toughRepeatsTheSessionWithoutBoost() {
        val did = lastSet(start).mapValues { it.value + 10 }
        val s = planner.afterSession(start, did, Feeling.Tough)
        assertEquals(0, s.done)
        Group.entries.forEach { assertEquals(0.0, s.boost.getValue(it.key), 1e-9) }
    }

    @Test
    fun fallingShortRepeatsTheSession() {
        val did = lastSet(start) + (Group.Core to planner.targets(start, Group.Core).last() - 1)
        val s = planner.afterSession(start, did, Feeling.Easy)
        assertEquals(0, s.done)
        assertEquals(0.0, s.boost.getValue("core"), 1e-9)
        assertEquals(0.05, s.boost.getValue("legs"), 1e-9)
    }

    @Test
    fun checkInsComeAfterWeeksTwoFourAndSix() {
        var s = start.copy(done = 6)
        assertEquals(GrowNext.CheckIn(afterWeek = 2, final = false), planner.next(s))
        s = planner.afterCheckIn(s.copy(boost = mapOf("legs" to 0.1)), mapOf(Group.Legs to 26, Group.Core to 34, Group.Arms to 12))
        assertEquals(26, s.max(Group.Legs))
        assertEquals(20, s.previousMax.getValue("legs"))
        assertTrue(s.boost.isEmpty())
        assertEquals(GrowNext.Session(index = 6, week = 3, day = 1), planner.next(s))
        // Block 2 starts at 55 % of the new maximum
        assertEquals(14, planner.targets(s, Group.Legs).first())

        s = s.copy(done = 12)
        assertEquals(GrowNext.CheckIn(afterWeek = 4, final = false), planner.next(s))
        s = planner.afterCheckIn(s, emptyMap())
        s = s.copy(done = 18)
        assertEquals(GrowNext.CheckIn(afterWeek = 6, final = true), planner.next(s))
        s = planner.afterCheckIn(s, mapOf(Group.Legs to 40))
        assertEquals(GrowNext.Finished, planner.next(s))
        assertEquals(20, s.startMax.getValue("legs"))
        assertEquals(40, s.max(Group.Legs))
    }

    @Test
    fun theLastSessionDoesNotRunPastTheEnd() {
        val s = planner.afterSession(start.copy(done = 17, checkedAt = 12), lastSet(start.copy(done = 17)), Feeling.Right)
        assertEquals(18, s.done)
        assertEquals(GrowNext.CheckIn(afterWeek = 6, final = true), planner.next(s))
    }

    @Test
    fun anotherRoundStartsFromTheNewMaximum() {
        val done = start.copy(done = 18, checkedAt = 18, max = mapOf("legs" to 40, "core" to 50, "arms" to 20))
        val again = planner.anotherRound(done)
        assertEquals(GrowNext.Session(0, 1, 1), planner.next(again))
        assertEquals(40, again.startMax.getValue("legs"))
        assertEquals(picks.mapKeys { it.key.key }, again.picks)
    }

    @Test
    fun zeroPullUpsStillGiveOneNegative() {
        val s = planner.start(picks + (Group.Arms to "pull_ups"), mapOf(Group.Legs to 20, Group.Core to 30, Group.Arms to 0))
        assertEquals(listOf(1, 1, 1, 1, 1), planner.targets(s, Group.Arms))
    }

    @Test
    fun timedExercisesCountSecondsWithAFloor() {
        val s = planner.start(picks + (Group.Core to "plank"), mapOf(Group.Legs to 20, Group.Core to 60, Group.Arms to 2))
        assertEquals(listOf(30, 33, 30, 27, 33), planner.targets(s, Group.Core))
        val short = planner.start(picks + (Group.Core to "plank"), mapOf(Group.Legs to 20, Group.Core to 4, Group.Arms to 2))
        assertTrue(planner.targets(short, Group.Core).all { it == GrowPlanner.MIN_SECONDS })
    }

    @Test
    fun theRealGrowJsonParses() {
        val file = listOf("src/main/assets/content/grow.json", "app/src/main/assets/content/grow.json").map(::File).firstOrNull { it.exists() }
            ?: return
        val program = Json { ignoreUnknownKeys = true }.decodeFromString(GrowProgram.serializer(), file.readText())
        val real = GrowPlanner(program)
        assertEquals(18, real.totalSessions)
        assertEquals(5, real.rounds)
        assertEquals(setOf("legs", "core", "arms"), program.exercises.keys)
        val s = real.start(
            Group.entries.associateWith { real.exercises(it).first().id },
            Group.entries.associateWith { 20 },
        )
        assertEquals(5, real.targets(s, Group.Legs).size)
    }

    private fun lastSet(s: GrowState) = Group.entries.associateWith { planner.targets(s, it).last() }
}
