package net.linyeir.bloom.content

import android.content.res.AssetManager
import kotlinx.serialization.json.Json

class ContentRepository(private val assets: AssetManager) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = mutableMapOf<String, Program>()

    /** Programs in the menu, in this order. Grow runs on its own planner (see GrowPlanner). */
    val programIds = listOf("morning", "move", "grow", "autogenic")

    private var growCache: GrowProgram? = null

    fun program(id: String): Program = cache.getOrPut(id) {
        assets.open("content/$id.json").bufferedReader().use { json.decodeFromString(Program.serializer(), it.readText()) }
    }

    fun grow(): GrowProgram = growCache ?: assets.open("content/grow.json").bufferedReader().use {
        json.decodeFromString(GrowProgram.serializer(), it.readText())
    }.also { growCache = it }

    fun funFacts(): FunFactList = runCatching {
        assets.open("content/funfacts.json").bufferedReader().use { json.decodeFromString(FunFactList.serializer(), it.readText()) }
    }.getOrDefault(FunFactList())

    fun appLines(): AppLines =
        assets.open("content/app.json").bufferedReader().use { json.decodeFromString(AppLines.serializer(), it.readText()) }
}
