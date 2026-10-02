package net.linyeir.bloom.content

import kotlinx.serialization.Serializable

/** Kompiliertes Programm, erzeugt von tools/build_content.py aus den YAML-Dateien in content/programs. */
@Serializable
data class Program(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val variants: List<Variant> = emptyList(),
    val sections: List<Section> = emptyList(),
    val pools: Map<String, List<String>> = emptyMap(),
    val texts: Map<String, String> = emptyMap(),
)

@Serializable
data class Variant(
    val id: String,
    val title: String,
    val sectionIds: List<String>,
    val durationMin: Int = 0,
)

@Serializable
data class Section(
    val id: String,
    val title: String,
    val steps: List<Step>,
)

@Serializable
data class Step(
    val id: String,
    val type: String,
    val title: String,
    val hint: String = "",
    val pose: String? = null,
    val durationMs: Long,
    val sides: Int = 1,
    val showTimer: Boolean = true,
    val cues: List<Cue> = emptyList(),
)

/** Genau eines von [say] (Audio-Schlüssel), [pool] (Poolname) oder [sound] ist gesetzt. */
@Serializable
data class Cue(
    val atMs: Long,
    val say: String? = null,
    val pool: String? = null,
    val sound: String? = null,
)

@Serializable
data class AppLines(val lines: Map<String, String> = emptyMap())
