package net.linyeir.bloom.grow

import net.linyeir.bloom.engine.SessionEngine
import net.linyeir.bloom.engine.SessionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GrowPlanBuilderTest {
    private val planner = GrowPlanner(testProgram())
    private val state = planner.start(
        mapOf(Group.Legs to "squats", Group.Core to "crunches", Group.Arms to "push_ups"),
        mapOf(Group.Legs to 20, Group.Core to 30, Group.Arms to 10),
    )

    @Test
    fun aSessionIsWarmUpFifteenSetsWithSwitchesAndClosing() {
        val plan = GrowPlanBuilder.session(planner, state, Random(1))
        val kinds = plan.steps.map { it.grow!!.kind }
        assertEquals(GrowStepKind.Warmup, kinds.first())
        assertEquals(GrowStepKind.Closing, kinds.last())
        assertEquals(15, kinds.count { it == GrowStepKind.Set })
        assertEquals(14, kinds.count { it == GrowStepKind.Switch })
        // Legs, core, arms in every round
        val sets = plan.steps.filter { it.grow!!.kind == GrowStepKind.Set }
        assertEquals(listOf("Squats", "Crunches", "Push-ups"), sets.take(3).map { it.title })
        assertTrue(sets.all { it.waitsForUser })
        assertEquals(listOf(10, 15, 5), sets.take(3).map { it.grow!!.target })
        assertEquals(listOf(true, true, true), sets.takeLast(3).map { it.grow!!.last })
        assertEquals(listOf(11, 17, 6), sets.takeLast(3).map { it.grow!!.target })
    }

    @Test
    fun theVoiceOnlyNamesTheExercisePlusStartAndLastRound() {
        val plan = GrowPlanBuilder.session(planner, state, Random(1))
        val sets = plan.steps.filter { it.grow!!.kind == GrowStepKind.Set }
        val says = sets.map { s -> s.events.map { (it.event as SessionEvent.Say).key } }
        assertTrue(says[0].size == 2 && says[0][0] in listOf("s1", "s2") && says[0][1] == "say_squats")
        assertEquals(listOf("say_crunches"), says[1])
        assertTrue(says[12].size == 2 && says[12][0] in listOf("l1", "l2"))
        assertEquals(listOf("say_crunches"), says[13])
    }

    @Test
    fun switchesShowWhatComesNextAndTickAtTheEnd() {
        val plan = GrowPlanBuilder.session(planner, state, Random(1))
        val switch = plan.steps.first { it.grow!!.kind == GrowStepKind.Switch }
        assertEquals("Crunches", switch.grow!!.nextTitle)
        assertEquals(15, switch.grow!!.nextTarget)
        assertEquals(10_000L, switch.durationMs)
        assertEquals(listOf(7_000L, 8_000L, 9_000L), switch.events.map { it.atMs })
        assertFalse(switch.waitsForUser)
    }

    @Test
    fun theWarmUpStartsWithTheGong() {
        val warmup = GrowPlanBuilder.session(planner, state, Random(1)).steps.first()
        assertEquals(SessionEvent.Sound("gong"), warmup.events.first().event)
        assertEquals(GrowPlanBuilder.WARMUP_LEAD_MS, warmup.events[1].atMs)
        assertEquals(122_000L, warmup.durationMs)
    }

    @Test
    fun aSetWaitsForDone() {
        val plan = GrowPlanBuilder.session(planner, state, Random(1))
        val said = mutableListOf<SessionEvent>()
        val engine = SessionEngine(plan) { said += it }
        engine.start()
        engine.advanceBy(122_000)
        assertEquals(1, engine.state.value.stepIndex)
        engine.advanceBy(10 * 60_000)
        assertEquals("still on the first set", 1, engine.state.value.stepIndex)
        engine.next()
        assertEquals(GrowStepKind.Switch, plan.steps[engine.state.value.stepIndex].grow!!.kind)
        engine.advanceBy(10_000)
        assertEquals(3, engine.state.value.stepIndex)
    }

    @Test
    fun aCheckInTestsEachExerciseOnce() {
        val due = state.copy(done = 6)
        val plan = GrowPlanBuilder.checkIn(planner, due)
        val tests = plan.steps.filter { it.grow!!.kind == GrowStepKind.Test }
        assertEquals(3, tests.size)
        assertEquals(listOf(20, 30, 10), tests.map { it.grow!!.target })
        assertTrue(tests.all { it.waitsForUser && it.grow!!.checkIn })
        assertEquals(GrowStepKind.Intro, plan.steps[1].grow!!.kind)
        assertEquals("t_intro", (plan.steps[1].events.single().event as SessionEvent.Say).key)
        val closing = plan.steps.last()
        assertEquals("t_mid", (closing.events.first().event as SessionEvent.Say).key)
        val final = GrowPlanBuilder.checkIn(planner, state.copy(done = 18, checkedAt = 12)).steps.last()
        assertEquals("t_final", (final.events.first().event as SessionEvent.Say).key)
    }
}
