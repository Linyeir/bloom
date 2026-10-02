package net.linyeir.bloom.engine

import net.linyeir.bloom.content.Cue
import net.linyeir.bloom.content.Program
import net.linyeir.bloom.content.Section
import net.linyeir.bloom.content.Step
import net.linyeir.bloom.content.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.random.Random

class PlanBuilderTest {

    private val program = Program(
        id = "p", title = "P",
        variants = listOf(Variant("short", "Short", listOf("s1")), Variant("long", "Long", listOf("s1", "s2"))),
        sections = listOf(
            Section("s1", "One", listOf(
                Step("x", "guided", "X", durationMs = 1_000, cues = listOf(Cue(0, pool = "praise"), Cue(500, sound = "gong"))),
                Step("y", "guided", "Y", durationMs = 1_000, cues = listOf(Cue(0, pool = "praise"))),
            )),
            Section("s2", "Two", listOf(Step("z", "guided", "Z", durationMs = 2_000))),
        ),
        pools = mapOf("praise" to listOf("k1", "k2", "k3")),
    )

    @Test
    fun variantSelectsSections() {
        assertEquals(2, PlanBuilder.build(program, "short").steps.size)
        assertEquals(3, PlanBuilder.build(program, "long").steps.size)
        assertEquals(4_000, PlanBuilder.build(program, "long").totalMs)
    }

    @Test
    fun poolNeverRepeatsBackToBack() {
        repeat(50) { seed ->
            val plan = PlanBuilder.build(program, "short", Random(seed))
            val a = (plan.steps[0].events[0].event as SessionEvent.Say).key
            val b = (plan.steps[1].events[0].event as SessionEvent.Say).key
            assertNotEquals(a, b)
        }
    }

    @Test
    fun soundsBecomeSoundEvents() {
        val plan = PlanBuilder.build(program, "short", Random(1))
        assertEquals(SessionEvent.Sound("gong"), plan.steps[0].events[1].event)
    }

    private val stretch = Program(
        id = "m", title = "M",
        variants = listOf(Variant("v", "V", listOf("s"))),
        sections = listOf(
            Section("s", "S", listOf(
                Step("hold", "hold", "Hold", durationMs = 60_000, sides = 2,
                    cues = listOf(Cue(0, say = "a"), Cue(8_000, say = "b"), Cue(30_000, say = "switch"), Cue(50_000, say = "c"))),
                Step("yoga", "hold", "Yoga", durationMs = 50_000, sides = 2, cues = listOf(Cue(25_000, say = "sw"))),
                Step("g", "guided", "G", durationMs = 10_000),
            )),
        ),
    )

    @Test
    fun holdSecondsStretchOnlyThirtySecondHolds() {
        val plan = PlanBuilder.build(stretch, "v", Random(0), PlanOptions(holdSeconds = 45))
        val hold = plan.steps[0]
        assertEquals(90_000, hold.durationMs)
        assertEquals(listOf(0L, 12_000L, 45_000L, 75_000L), hold.events.map { it.atMs })
        assertEquals(50_000, plan.steps[1].durationMs)
        assertEquals(10_000, plan.steps[2].durationMs)
    }

    @Test
    fun skippedStepsAreLeftOut() {
        val plan = PlanBuilder.build(stretch, "v", Random(0), PlanOptions(skippedSteps = setOf("m/yoga", "other/g")))
        assertEquals(listOf("hold", "g"), plan.steps.map { it.id })
    }
}
