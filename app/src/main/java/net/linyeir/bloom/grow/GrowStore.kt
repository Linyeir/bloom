package net.linyeir.bloom.grow

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import net.linyeir.bloom.content.ContentRepository

private val Context.growStore by preferencesDataStore(name = "grow")

/** What the store holds once it is loaded. [state] is null until three exercises are picked. */
data class GrowSaved(val state: GrowState?)

/**
 * Keeps the Grow cycle on the device (DataStore, no cloud backup), next to the settings.
 * The state is stored as one JSON string so new fields can be added later with defaults.
 */
class GrowStore(context: Context, private val scope: CoroutineScope, content: ContentRepository) {
    private val store = context.applicationContext.growStore
    private val json = Json { ignoreUnknownKeys = true }

    val planner: GrowPlanner by lazy { GrowPlanner(content.grow()) }

    /** null while loading. A stored state whose exercises no longer exist counts as no state. */
    val saved: StateFlow<GrowSaved?> = store.data
        .map { prefs -> GrowSaved(prefs[STATE]?.let(::decode)) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    val current: GrowState? get() = saved.value?.state

    fun save(state: GrowState?) {
        scope.launch {
            store.edit { prefs ->
                if (state == null) prefs.remove(STATE) else prefs[STATE] = json.encodeToString(GrowState.serializer(), state)
            }
        }
    }

    private fun decode(text: String): GrowState? = runCatching {
        json.decodeFromString(GrowState.serializer(), text).takeIf { s ->
            Group.entries.all { g -> s.picks[g.key]?.let { id -> planner.exercises(g).any { it.id == id } } == true }
        }
    }.getOrNull()

    private companion object {
        val STATE = stringPreferencesKey("state")
    }
}
