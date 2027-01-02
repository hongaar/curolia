package com.curolia.app.ui.map

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** The map rests this long before results are asked for (`useDebouncedExploreViewport` on the web). */
private const val EXPLORE_PAUSE_MILLIS = 450L

/**
 * What Explore shows on one map, by the rules of the web's `explore-provider.tsx`: one category is
 * on at a time, a tap on its chip turns it off again, and each category keeps its filters.
 */
@Stable
class ExploreModel(val setup: ExploreSetup) {
    /** Whether every chip shows, with its name, in place of the first few. */
    var expanded by mutableStateOf(false)

    /** The id of the category that is on. */
    var active by mutableStateOf<String?>(null)
        private set
    private var chosen by mutableStateOf<Map<String, Map<String, Any>>>(emptyMap())
    var entries by mutableStateOf<List<ExploreEntry>>(emptyList())
    var fetching by mutableStateOf(false)

    /** The result whose details are open. */
    var selected by mutableStateOf<ExploreEntry?>(null)
    var saving by mutableStateOf(false)
    var problem by mutableStateOf<String?>(null)

    /** The part of the world the map shows. */
    var view by mutableStateOf<ExploreView?>(null)

    /** Counts the taps on "Generate routes". */
    var asked by mutableIntStateOf(0)

    /** Tells the newest request from the ones it replaced. */
    internal var run = 0

    val category: ExploreCategory? get() = setup.categories.firstOrNull { it.id == active }

    fun toggle(id: String) {
        active = id.takeIf { it != active }
        entries = emptyList()
        selected = null
        problem = null
    }

    fun values(category: ExploreCategory): Map<String, Any> = category.defaults() + chosen[category.id].orEmpty()

    fun set(category: ExploreCategory, filter: String, value: Any) {
        chosen = chosen + (category.id to (chosen[category.id].orEmpty() + (filter to value)))
    }

    /** What the map draws: nothing while no category is on. */
    fun layer(): ExploreLayer? =
        if (active == null) null else ExploreLayer(entries, selected?.id, setup.categories.associate { it.id to it.color }, setup.look)
}

/** Asks for the results again whenever the category, its filters or the map's view change. */
@Composable
fun ExploreFetching(model: ExploreModel, source: ExploreSource) {
    val category = model.category
    val values = category?.let(model::values)
    val key = model.view?.key()
    LaunchedEffect(category?.id, values, key, model.asked) {
        val mine = ++model.run
        val view = model.view
        if (category == null || values == null || view == null) {
            model.fetching = false
            return@LaunchedEffect
        }
        delay(EXPLORE_PAUSE_MILLIS)
        model.fetching = true
        try {
            // What was there stays on the map until the new results come, as on the web.
            val found = withContext(Dispatchers.IO) {
                runCatching {
                    source.results(category, values, view) { soFar ->
                        if (isActive && model.run == mine) model.entries = soFar
                        isActive
                    }
                }.onFailure { Log.w("CuroliaMap", "Explore not loaded: $it") }.getOrNull()
            }
            if (found != null) {
                model.entries = found
                Log.i("CuroliaMap", "Explore shows ${found.size} results")
            }
        } finally {
            if (model.run == mine) model.fetching = false
        }
    }
}
