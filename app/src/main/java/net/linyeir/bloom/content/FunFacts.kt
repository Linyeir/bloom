package net.linyeir.bloom.content

import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Compiled from content/funfacts.yaml: the texts per program id. */
@Serializable
data class FunFactList(val facts: Map<String, List<String>> = emptyMap())

/**
 * Picks a fun fact for the done screen that fits the program (`PLAN.md`, section 5).
 * The same fact does not come back until the others of that program were shown.
 */
class FunFactPicker(private val list: FunFactList, private val random: Random = Random.Default) {
    private val shown = mutableMapOf<String, MutableSet<String>>()

    fun pick(programId: String): String? {
        val all = list.facts[programId].orEmpty()
        if (all.isEmpty()) return null
        val seen = shown.getOrPut(programId) { mutableSetOf() }
        if (seen.size >= all.size) seen.clear()
        val fresh = all.filter { it !in seen }
        return fresh[random.nextInt(fresh.size)].also { seen += it }
    }
}

/** Loads the fun facts lazily from the assets. Without the file there are simply none. */
class FunFacts(private val content: ContentRepository) {
    private val picker by lazy { FunFactPicker(content.funFacts()) }

    fun pick(programId: String): String? = runCatching { picker.pick(programId) }.getOrNull()
}
