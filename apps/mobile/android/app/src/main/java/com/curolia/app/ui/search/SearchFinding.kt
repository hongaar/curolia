package com.curolia.app.ui.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.curolia.app.ui.map.MapChoice
import com.curolia.app.ui.map.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

/** How long the typing must stop before pins, people and places are looked up (`DEBOUNCE_MS` on the web). */
private const val SEARCH_PAUSE_MILLIS = 320L

/**
 * Looks for what is typed in the search of the map, blog or gallery. What the phone knows is found
 * at once; the rest is asked for once the typing stops, as on the web.
 */
@Composable
fun SearchFinding(
    /** What is typed, or null while the search is closed. */
    query: String?,
    /** The open map and where the search was opened from. */
    openId: String,
    at: SearchPlace,
    maps: List<MapChoice>,
    /** The open map's pins: a new list looks again. */
    pins: List<PinText>,
    mapName: String,
    commands: List<SearchCommand> = SEARCH_COMMANDS,
    source: SearchSource?,
    /** Finds places by name, or null where a place has no map to open on. */
    places: ((String) -> List<Place>)?,
    /** Changes the open search; one that was closed meanwhile stays closed. */
    onFound: ((SearchState) -> SearchState) -> Unit,
) {
    LaunchedEffect(query, pins, maps) {
        if (query == null) return@LaunchedEffect
        val here = pinsHere(pins, query, openId, mapName, at.path)
        val wait = query.trim().isNotEmpty()
        onFound {
            it.copy(commands = searchCommands(at, query, commands), maps = searchMaps(maps, query, openId), pins = here, looking = wait, withPlaces = places != null)
        }
        if (!wait) return@LaunchedEffect
        delay(SEARCH_PAUSE_MILLIS)
        coroutineScope {
            val others = maps.filter { it.id != openId }
            val people = async(Dispatchers.IO) { runCatching { source?.people(query) }.getOrNull().orEmpty() }
            val elsewhere = async(Dispatchers.IO) { runCatching { source?.pins(others, query, openId) }.getOrNull().orEmpty() }
            val found = async(Dispatchers.IO) { runCatching { places?.invoke(query) }.getOrNull().orEmpty() }
            val (who, more, where) = Triple(people.await(), elsewhere.await(), found.await())
            onFound { it.copy(people = who, pins = here + more, places = where, looking = false) }
        }
    }
}
