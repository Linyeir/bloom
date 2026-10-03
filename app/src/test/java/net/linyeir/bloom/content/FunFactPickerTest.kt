package net.linyeir.bloom.content

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class FunFactPickerTest {
    private val list = FunFactList(mapOf("move" to listOf("a", "b", "c"), "morning" to listOf("x")))

    @Test
    fun noFactRepeatsBeforeAllWereShown() {
        val picker = FunFactPicker(list, Random(3))
        val first = List(3) { picker.pick("move") }
        assertEquals(setOf("a", "b", "c"), first.toSet())
        assertTrue(picker.pick("move") in setOf("a", "b", "c"))
    }

    @Test
    fun aSingleFactKeepsComing() {
        val picker = FunFactPicker(list)
        assertEquals("x", picker.pick("morning"))
        assertEquals("x", picker.pick("morning"))
    }

    @Test
    fun programsWithoutFactsGetNone() {
        assertNull(FunFactPicker(list).pick("grow"))
    }

    @Test
    fun theRealFunFactsParse() {
        val file = listOf("src/main/assets/content/funfacts.json", "app/src/main/assets/content/funfacts.json").map(::File).firstOrNull { it.exists() }
            ?: return
        val real = Json { ignoreUnknownKeys = true }.decodeFromString(FunFactList.serializer(), file.readText())
        listOf("morning", "move", "grow", "autogenic").forEach { assertTrue(it, real.facts[it].orEmpty().isNotEmpty()) }
    }
}
