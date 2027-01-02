package com.curolia.app.ui.search

import com.curolia.app.ui.map.ExploreCategory
import com.curolia.app.ui.map.MapChoice
import com.curolia.app.ui.map.MapView
import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cases of `apps/web/src/lib/global-search-commands.test.ts` and `profile-text-search.test.ts` that the app has. */
class SearchDataTest {
    private val onMap = SearchPlace(MapView.Map, MapView.entries.toSet(), "/anna/italy", member = true, signedIn = true)

    private val maps = listOf(
        MapChoice("1", "Italy 2026", "🍝", "/anna/italy/map"),
        MapChoice("2", "Scandinavia", "🚐", "/anna/scandinavia/gallery"),
        MapChoice("3", "italian lakes", "📔", "/anna/lakes/map"),
    )

    @Test
    fun startsWithTheActionsButNotSignOutOrPages() {
        val ids = searchCommands(onMap, "").map { it.id }
        assertEquals(listOf("view-blog", "view-gallery", "new-map", "map-settings", "profile", "settings", "plugins", "notifications", "about"), ids)
    }

    @Test
    fun offersOnlyTheOtherLooksThatAreOn() {
        val onBlog = onMap.copy(view = MapView.Blog, views = setOf(MapView.Map, MapView.Blog))
        assertEquals(listOf("view-map"), searchCommands(onBlog, "view").map { it.id })
    }

    @Test
    fun findsCommandsByTitleKeywordAndSeveralWords() {
        assertEquals(listOf("sign-out"), searchCommands(onMap, "logout").map { it.id })
        assertEquals(listOf("map-settings"), searchCommands(onMap, "settings map").map { it.id })
        assertEquals(listOf("privacy", "terms"), searchCommands(onMap, "legal").map { it.id })
        assertEquals(emptyList<String>(), searchCommands(onMap, "pizza").map { it.id })
    }

    @Test
    fun aVisitorGetsNoAccountActions() {
        val visitor = onMap.copy(member = false, signedIn = false)
        assertEquals(listOf("view-blog", "view-gallery", "about"), searchCommands(visitor, "").map { it.id })
        assertEquals(emptyList<String>(), searchCommands(visitor, "sign out").map { it.id })
        assertEquals(emptyList<String>(), searchCommands(onMap.copy(member = false), "map settings").map { it.id })
    }

    /** `apps/web/src/lib/explore-search-commands.test.ts`: one command a category, also before anything is typed. */
    @Test
    fun exploresACategory() {
        val cafes = ExploreCategory("cafe", "Cafes", "#fff", "osm", routes = false, icon = emptyList(), filters = emptyList())
        val commands = SEARCH_COMMANDS + exploreCommands(listOf(cafes, cafes.copy(id = "hiking", label = "Hiking", routes = true)))
        assertEquals(listOf("Explore cafes", "Explore hiking"), searchCommands(onMap, "explore", commands).map { it.title })
        assertEquals(listOf("explore:hiking"), searchCommands(onMap, "route", commands).map { it.id })
        assertEquals("explore:hiking", searchCommands(onMap, "", commands).last().id)
    }

    @Test
    fun commandsLeadToTheirAddress() {
        fun address(id: String) = SEARCH_COMMANDS.first { it.id == id }.address(onMap)
        assertEquals("/anna/italy/gallery", address("view-gallery"))
        assertEquals("/anna/italy/settings", address("map-settings"))
        assertEquals("/licenses", address("licenses"))
        assertNull(address("about"))
        assertNull(address("new-map"))
        assertNull(address("sign-out"))
    }

    @Test
    fun findsMapsByNameWithTheOpenOneFirst() {
        assertEquals(listOf("3", "1"), searchMaps(maps, "ITAL", "3").map { it.id })
        assertEquals(listOf("1", "3"), searchMaps(maps, "ital", "1").map { it.id })
        assertEquals(emptyList<MapChoice>(), searchMaps(maps, " ", "1"))
    }

    @Test
    fun cleansWhatWasTyped() {
        assertEquals("50 off a b", searchFragment("  50%_off,  a\\b "))
        assertEquals("rome or id.eq.1", searchFragment("rome) or (id.eq.1"))
        assertEquals(120, searchFragment("a".repeat(200)).length)
        assertEquals("anna", personFragment(" @anna "))
    }

    @Test
    fun asksForPinsByTitleTextAndPlace() {
        val request = URLDecoder.decode(foundPinsRequest(listOf("a", "b"), "san remo"), "UTF-8")
        assertTrue(request, request.startsWith("pins?select=id,map_id,slug,"))
        assertTrue(request, "&map_id=in.(a,b)&" in request)
        assertTrue(request, "or=(title.ilike.*san remo*,description.ilike.*san remo*,geocode->properties->>city.ilike.*san remo*," in request)
        assertTrue(request, request.endsWith("geocode->properties->>village.ilike.*san remo*)&order=date.desc.nullslast&limit=40"))
    }

    @Test
    fun readsPinsWithTheOpenMapFirstAndThenTheNewest() {
        val pins = parseFoundPins(
            """[
              {"id":"p1","map_id":"2","slug":"fjord","title":"Fjord","description":null,"geocode":null,"location_label_detail":"","date":"2026-07-01",
               "pin_tags":[{"tags":{"color":"#6366f1","icon_emoji":"⛰️"}}]},
              {"id":"p2","map_id":"1","slug":"older","title":null,"description":null,"date":"2026-03-01","pin_tags":[],
               "geocode":{"properties":{"street":"Via della Scala","city":"Rome","country":"Italy"}},"location_label_detail":"city_country"},
              {"id":"p3","map_id":"1","slug":"newer","title":" ","description":"${"word ".repeat(20)}","geocode":null,"location_label_detail":"","date":"2026-03-05","pin_tags":[]},
              {"id":"p4","map_id":"9","slug":"","title":null,"description":null,"geocode":null,"location_label_detail":"","date":null,"pin_tags":[]}
            ]""",
            maps,
            openId = "1",
        )
        assertEquals(listOf("p3", "p2", "p1", "p4"), pins.map { it.id })
        assertEquals(listOf("word ".repeat(20).trim().take(72) + "…", "Rome, Italy", "Fjord", "Untitled pin"), pins.map { it.name })
        assertEquals(listOf("Italy 2026", "Italy 2026", "Scandinavia", "Map"), pins.map { it.map })
        assertEquals(listOf("/anna/italy", "/anna/italy", "/anna/scandinavia", null), pins.map { it.mapPath })
        assertEquals("⛰️", pins[2].look.emoji)
        assertEquals(0xFF6366F1.toInt(), pins[2].look.fill)
        assertEquals("p4", pins[3].slug)
    }

    @Test
    fun asksForAndReadsPeople() {
        val request = URLDecoder.decode(foundPeopleRequest("ann"), "UTF-8")
        assertTrue(request, "visibility=eq.public&or=(display_name.ilike.*ann*,slug.ilike.*ann*)&order=display_name.asc.nullslast&limit=12" in request)
        val people = parseFoundPeople(
            """[
              {"id":"1","slug":"anna","display_name":"Anna Jansen","avatar_url":"https://example.com/a.jpg","gravatar_hash":"abc"},
              {"id":"2","slug":"hanna","display_name":null,"avatar_url":null,"gravatar_hash":"abc"},
              {"id":"3","slug":"joanna","display_name":"joanna","avatar_url":null,"gravatar_hash":null},
              {"id":"4","slug":" ","display_name":"No address","avatar_url":null,"gravatar_hash":null}
            ]""",
        )
        assertEquals(listOf("Anna Jansen", "hanna", "joanna"), people.map { it.name })
        assertEquals(listOf("@anna", null, null), people.map { it.handle })
        assertEquals(listOf("/anna", "/hanna", "/joanna"), people.map { it.path })
        assertEquals(listOf("https://example.com/a.jpg", "https://www.gravatar.com/avatar/abc?s=64&d=404&r=g", null), people.map { it.avatar })
    }

    @Test
    fun saysWhatTheSearchIsForAndWhenNothingWasFound() {
        assertEquals("Search for maps, places, pins and people", SearchState().status)
        assertEquals("Search for maps, pins and people", SearchState(withPlaces = false).status)
        assertEquals("Searching…", SearchState("ro", looking = true).status)
        assertEquals("No maps or people match. Add another letter to search pins and places.", SearchState("r").status)
        assertEquals("No results match your search.", SearchState("rome").status)
        assertNull(SearchState("rome", maps = maps.take(1)).status)
    }
}
