package net.linyeir.bloom.content

import android.content.res.AssetManager
import kotlinx.serialization.json.Json

class ContentRepository(private val assets: AssetManager) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = mutableMapOf<String, Program>()

    /** Programme, die in v1 über die Engine laufen. Grow kommt mit eigenem Planer dazu. */
    val programIds = listOf("morning", "move", "autogenic")

    fun program(id: String): Program = cache.getOrPut(id) {
        assets.open("content/$id.json").bufferedReader().use { json.decodeFromString(Program.serializer(), it.readText()) }
    }

    fun appLines(): AppLines =
        assets.open("content/app.json").bufferedReader().use { json.decodeFromString(AppLines.serializer(), it.readText()) }
}
