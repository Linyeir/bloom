package net.linyeir.bloom.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionEngineTest {

    private fun step(id: String, durationMs: Long, vararg events: Pair<Long, String>) = PlannedStep(
        id = id, type = "guided", title = id, hint = "", pose = null, durationMs = durationMs, sides = 1,
        showTimer = true, sectionTitle = "s",
        events = events.map { TimedEvent(it.first, SessionEvent.Say(it.second)) },
    )

    private val plan = SessionPlan(
        "p", "v",
        listOf(
            step("a", 10_000, 0L to "a0", 5_000L to "a5", 10_000L to "a10"),
            step("b", 5_000, 0L to "b0", 2_000L to "b2"),
        ),
    )

    private fun engine(log: MutableList<String>) = SessionEngine(plan) { log += (it as SessionEvent.Say).key }

    @Test
    fun firesEventsInOrderAcrossSteps() {
        val log = mutableListOf<String>()
        val e = engine(log)
        e.start()
        assertEquals(listOf("a0"), log)
        e.advanceBy(4_999)
        assertEquals(listOf("a0"), log)
        e.advanceBy(1)
        assertEquals(listOf("a0", "a5"), log)
        e.advanceBy(5_000) // exactly the end of the step: a10, then step b starts with b0
        assertEquals(listOf("a0", "a5", "a10", "b0"), log)
        assertEquals(1, e.state.value.stepIndex)
    }

    @Test
    fun largeJumpCrossesStepsWithoutLosingEvents() {
        val log = mutableListOf<String>()
        val e = engine(log)
        e.advanceBy(12_500)
        assertEquals(listOf("a0", "a5", "a10", "b0", "b2"), log)
        assertEquals(2_500, e.state.value.stepElapsedMs)
    }

    @Test
    fun finishesAfterLastStep() {
        val e = engine(mutableListOf())
        e.advanceBy(15_000)
        assertTrue(e.state.value.finished)
    }

    @Test
    fun pauseFreezesTimeAndEvents() {
        val log = mutableListOf<String>()
        val e = engine(log)
        e.start()
        e.pause()
        e.advanceBy(8_000)
        assertEquals(0, e.state.value.stepElapsedMs)
        assertEquals(listOf("a0"), log)
        e.resume()
        e.advanceBy(5_000)
        assertEquals(listOf("a0", "a5"), log)
    }

    @Test
    fun skippingWhilePausedStaysQuietUntilResume() {
        val log = mutableListOf<String>()
        val e = engine(log)
        e.start()
        e.pause()
        e.next()
        assertEquals(1, e.state.value.stepIndex)
        assertTrue(e.state.value.paused)
        assertEquals(listOf("a0"), log)
        e.resume()
        assertEquals(listOf("a0", "b0"), log)
        e.pause()
        e.resume() // nothing is said twice
        assertEquals(listOf("a0", "b0"), log)
    }

    @Test
    fun skipAndPrevious() {
        val log = mutableListOf<String>()
        val e = engine(log)
        e.start()
        e.next()
        assertEquals(1, e.state.value.stepIndex)
        assertEquals(listOf("a0", "b0"), log)
        e.previous() // less than 3 s into the step: back to a
        assertEquals(0, e.state.value.stepIndex)
        e.advanceBy(4_000)
        e.previous() // more than 3 s: restart step a
        assertEquals(0, e.state.value.stepIndex)
        assertEquals(0, e.state.value.stepElapsedMs)
        assertFalse(e.state.value.finished)
    }

    @Test
    fun goToJumpsAndFiresTheNewStepsStart() {
        val log = mutableListOf<String>()
        val e = engine(log)
        e.start()
        e.goTo(1)
        assertEquals(1, e.state.value.stepIndex)
        assertEquals(listOf("a0", "b0"), log)
        e.goTo(5)
        assertTrue(e.state.value.finished)
    }
}
