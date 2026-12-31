package com.curolia.app.ui.map

import androidx.compose.runtime.mutableStateMapOf

/**
 * The tags chosen as a filter, by map. The map, the blog and the gallery are screens of their
 * own that share the choice, as the web's views share it through the address. It lasts as long
 * as the app runs.
 */
object TagFilters {
    private val chosen = mutableStateMapOf<String, Set<String>>()

    /** The chosen tags' ids; read in a composable, it follows the choice. */
    fun of(mapId: String): Set<String> = chosen[mapId].orEmpty()

    fun choose(mapId: String, tagIds: Set<String>) {
        if (tagIds.isEmpty()) chosen.remove(mapId) else chosen[mapId] = tagIds
    }
}
