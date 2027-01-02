package com.curolia.app.nav

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ResolverTest {
    /** What the map's settings have turned on, and its style. */
    private var overlays = """"style":"satellite""""
    private var plugins = """[{"plugin_type_id":"comments","enabled":true},{"plugin_type_id":"spotify","enabled":false}]"""

    private fun map(id: String, slug: String, owner: String) =
        """{"id":"$id","name":"Map $id","slug":"$slug","created_by_user_id":"$owner","icon_emoji":"🍝",$overlays,"description":"About $slug","default_map_view":"map","enabled_map_views":{"gallery":false},"visibility":"public"}"""

    /** Anna owns Rome, with the pin "tram" that was once "bus"; Ben's Lima is public. */
    private inner class Rows(private val user: String? = "anna-id", private val blocked: String = "[]", private val toured: Boolean = true) : MapRows {
        override fun userId() = user

        override fun userEmail() = user?.let { " Anna@Example.com" }

        override fun get(pathAndQuery: String): String = when {
            pathAndQuery.startsWith("map_members?select=map_id") -> """[{"map_id":"1","role":"editor","maps":${map("1", "rome", "anna-id")}}]"""
            pathAndQuery.startsWith("map_members?select=role") -> if ("map_id=eq.1" in pathAndQuery) """[{"role":"editor"}]""" else "[]"
            pathAndQuery.startsWith("maps?select=id&") -> if ("slug=eq.lima" in pathAndQuery) """[{"id":"3"}]""" else "[]"
            pathAndQuery.startsWith("map_slug_redirects") -> "[]"
            pathAndQuery.startsWith("maps?select=id,name,slug,created_by") -> "[${map("3", "lima", "ben-id")}]"
            pathAndQuery.startsWith("profiles?select=default_map_id") -> "[]"
            pathAndQuery.startsWith("profiles?select=display_name") -> """[{"display_name":"Anna","avatar_url":null,"onboarding_completed":$toured}]"""
            pathAndQuery.startsWith("notifications?") -> """[{"id":"n1"},{"id":"n2"}]"""
            pathAndQuery.startsWith("pins?select=id,slug&map_id=eq.1&slug=eq.tram") -> """[{"id":"p1","slug":"tram"}]"""
            pathAndQuery.startsWith("pins?select=id,slug&map_id=eq.1&id=eq.0a1b2c3d-") -> """[{"id":"p1","slug":"tram"}]"""
            pathAndQuery.startsWith("pins?select=id,slug&id=eq.p1") -> """[{"id":"p1","slug":"tram"}]"""
            pathAndQuery.startsWith("pins?select=id,slug") -> "[]"
            pathAndQuery.startsWith("user_plugins?") -> plugins
            pathAndQuery.startsWith("profiles?select=id,slug") -> if ("id=eq.ben-id" in pathAndQuery) """[{"id":"ben-id","slug":"ben","display_name":"Ben","bio":null,"avatar_url":null,"gravatar_hash":null,"visibility":"public"}]""" else "[]"
            pathAndQuery.startsWith("maps?select=id,name,slug,description,cover_url") -> """[{"id":"3","name":"Lima","slug":"lima","description":null,"cover_url":null,"icon_emoji":null,"updated_at":"2026-03-04T10:00:00+00:00","pins":[{"count":7}]}]"""
            pathAndQuery.startsWith("pin_slug_redirects") -> if ("slug=eq.bus" in pathAndQuery) """[{"pin_id":"p1"}]""" else "[]"
            else -> error("Not expected: $pathAndQuery")
        }

        override fun rpc(name: String, arguments: JSONObject): String = when (name) {
            "profile_slugs" -> """[{"id":"anna-id","slug":"anna"}]"""
            "resolve_profile_slug" -> when (arguments.getString("p_slug")) {
                "ben" -> """[{"profile_id":"ben-id","canonical_slug":"ben","visibility":"public"}]"""
                "cleo" -> """[{"profile_id":"cleo-id","canonical_slug":"cleo","visibility":"restricted"}]"""
                "dan" -> """[{"profile_id":"dan-id","canonical_slug":"dan","visibility":"private"}]"""
                else -> "[]"
            }
            "list_blocked_profiles" -> blocked
            "profile_follow_status" -> "\"approved\""
            "profile_follower_count" -> "3"
            "profile_following_count" -> "1"
            "list_profile_map_ids" -> """["3"]"""
            "get_restricted_profile_card" -> """[{"id":"cleo-id","slug":"cleo","display_name":null,"avatar_url":null,"gravatar_hash":null,"follow_status":"pending"}]"""
            "mark_notification_read_by_token" -> "null"
            "get_map_owner_card" -> """[{"slug":"ben","display_name":null,"bio":"Travels","avatar_url":null,"gravatar_hash":"abc"}]"""
            else -> error("Not expected: $name")
        }
    }

    private class Last : LastMap {
        var id: String? = null
        override fun read() = id
        override fun write(id: String) {
            this.id = id
        }
    }

    private val content = BuiltContent {
        """{"texts":{"privacy":{"title":"Privacy","body":"Words"}},"developers":{"base":"https://api","groups":"[]"},"plugins":[
            {"id":"comments","name":"Comments","description":"Talk","experimental":false,"mapSettings":{"title":"Comments","description":"Talk"}},
            {"id":"spotify","name":"Spotify","description":"Music","experimental":true,"mapSettings":null}],
            "map":{"satelliteLabels":{"version":8},"terrain":{"source":{"tiles":["https://hills/{z}/{x}/{y}.webp"]}},"route":{"light":{"line-color":"#e0662a"}}},
            "explore":{"teaser":3,"look":{},"categories":[{"id":"poi:coffee","plugin":"poi"},{"id":"route:hiking","plugin":"route"}]}}"""
    }

    private fun resolver(user: String? = "anna-id", rows: Rows = Rows(user)) = Resolver(rows, MapDirectory(rows, Last()), "https://curolia.com", content)

    private fun shown(resolved: Resolved) = (resolved as Resolved.Show).let { it.screen to it.params }

    @Test
    fun theStartDependsOnWhoIsThere() {
        assertEquals(Resolved.Show("welcome").screen, shown(resolver(user = null).resolve("/")).first)
        assertEquals(Resolved.Redirect("/anna/rome/map"), resolver().resolve("/"))
        assertEquals(Resolved.Redirect("/"), resolver().resolve("/login"))
        assertEquals("signup", shown(resolver(user = null).resolve("/signup")).second.getString("tab"))
        assertEquals(Resolved.Redirect("/login?next=%2Fsettings"), resolver(user = null).resolve("/settings"))
    }

    @Test
    fun aMapOpensWithWhatItsScreenNeeds() {
        val (screen, params) = shown(resolver().resolve("/anna/rome/map"))
        assertEquals("map", screen)
        assertEquals("1", params.getString("id"))
        assertEquals("/anna/rome", params.getString("path"))
        assertEquals("map,blog", params.getString("views"))
        assertEquals("satellite", params.getString("style"))
        assertEquals("1", params.getString("canAdd"))
        assertEquals("Anna", params.getString("person"))
        assertEquals("2", params.getString("unread"))
        assertTrue(params.getString("avatar").startsWith("https://www.gravatar.com/avatar/"))
        assertTrue(params.getString("maps").contains("Map 1"))
    }

    @Test
    fun aMapDrawsWhatItsSettingsTurnedOn() {
        val plain = shown(resolver().resolve("/anna/rome/map")).second
        assertEquals(listOf(null, null, null), listOf("route", "terrain", "labels").map { plain.optString(it, null) })

        overlays = """"style":"satellite","show_pin_route":true,"style_hillshades":true,"style_satellite_labels":true"""
        val satellite = shown(resolver().resolve("/anna/rome/map")).second
        assertTrue(satellite.getString("route").contains("#e0662a"))
        assertEquals("""{"version":8}""", satellite.getString("labels"))
        // Terrain is for the street map, and place names are for the satellite one.
        assertFalse(satellite.has("terrain"))

        overlays = """"style":"street","style_hillshades":true,"style_satellite_labels":true"""
        val street = shown(resolver().resolve("/anna/rome/map")).second
        assertTrue(street.getString("terrain").contains("hills"))
        assertFalse(street.has("labels"))
        assertFalse(street.has("route"))
    }

    @Test
    fun aMapOffersTheExploreChipsOfThePluginsThatAreOn() {
        assertFalse(shown(resolver().resolve("/anna/rome/map")).second.has("explore"))

        plugins = """[{"plugin_type_id":"route","enabled":true},{"plugin_type_id":"poi","enabled":false}]"""
        val explore = JSONObject(shown(resolver().resolve("/anna/rome/map")).second.getString("explore"))
        assertEquals(1, explore.getJSONArray("categories").length())
        assertEquals("route:hiking", explore.getJSONArray("categories").getJSONObject(0).getString("id"))
        assertEquals(3, explore.getInt("teaser"))
        // A visitor has no plugins on.
        assertFalse(shown(resolver(user = null).resolve("/ben/lima/map")).second.has("explore"))
    }

    @Test
    fun aMapsAddressWithAnOpenPinLeadsToThePin() {
        assertEquals(Resolved.Redirect("/anna/rome/pin/tram"), resolver().resolve("/anna/rome/map?pin=tram&bbox=1,2,3,4"))
        assertEquals(Resolved.Redirect("/anna/rome/pin/tram"), resolver().resolve("/anna/rome/map?pin=0a1b2c3d-0000-4000-8000-000000000001"))
        assertEquals("map", shown(resolver().resolve("/anna/rome/map?pin=gone")).first)
    }

    @Test
    fun aNewPersonGetsTheTourOnTheirMap() {
        assertFalse(shown(resolver().resolve("/anna/rome/map")).second.has("tour"))
        val params = shown(resolver(rows = Rows(toured = false)).resolve("/anna/rome/map")).second
        assertEquals("anna-id", params.getString("tour"))
        // Plugins that are still experiments are not named.
        assertEquals("""[{"name":"Comments","description":"Talk"}]""", params.getString("tourPlugins"))
    }

    @Test
    fun addressesFollowTheMap() {
        assertEquals(Resolved.Redirect("/anna/rome/map?tags=food"), resolver().resolve("/anna/rome?tags=food"))
        assertEquals(Resolved.Redirect("/anna/rome/map"), resolver().resolve("/anna/rome/gallery"))
        assertEquals(Resolved.Redirect("/anna/rome/blog"), resolver().resolve("/Anna/Rome/blog"))
        assertTrue(resolver().resolve("/anna/nowhere/map") is Resolved.Missing)
        assertEquals(Resolved.Redirect("/login?next=%2Fanna%2Fnowhere"), resolver(user = null).resolve("/anna/nowhere/map"))
    }

    @Test
    fun someoneElsesBlogNamesItsOwner() {
        val (screen, params) = shown(resolver(user = null).resolve("/ben/lima/blog"))
        assertEquals("blog", screen)
        assertEquals("About lima", params.getString("description"))
        val owner = JSONObject(params.getString("owner"))
        assertEquals("ben", owner.getString("name"))
        assertEquals("/ben", owner.getString("path"))
        assertEquals("https://www.gravatar.com/avatar/abc?s=128&d=404&r=g", owner.getString("avatar"))
        assertFalse(params.has("signedIn"))
        // To report the map or block who made it, from there and from the map itself.
        assertEquals("ben-id", owner.getString("id"))
        assertEquals("ben-id", JSONObject(shown(resolver().resolve("/ben/lima/map")).second.getString("owner")).getString("id"))
        assertFalse(shown(resolver().resolve("/anna/rome/blog")).second.has("owner"))
        // Who may change the map gets the tag forms in the blog too; a visitor does not.
        assertEquals("1", shown(resolver().resolve("/anna/rome/blog")).second.getString("canAdd"))
        assertFalse(params.has("canAdd"))
    }

    /** The blog and the gallery have the map's account button and its menu. */
    @Test
    fun aBlogKnowsWhoIsSignedIn() {
        val (_, params) = shown(resolver().resolve("/anna/rome/blog"))
        assertEquals("1", params.getString("signedIn"))
        assertEquals("Anna", params.getString("person"))
        assertEquals("2", params.getString("unread"))
        assertFalse(shown(resolver().resolve("/anna/rome/map")).second.has("owner"))
    }

    @Test
    fun aPinOpensUnderItsAddressOfToday() {
        val (screen, params) = shown(resolver().resolve("/anna/rome/pin/tram"))
        assertEquals("pin", screen)
        assertEquals("p1", params.getString("id"))
        assertEquals("/anna/rome/pin/", params.getString("pins"))
        assertEquals("/anna/rome/pin/tram/edit", params.getString("edit"))
        assertEquals(Resolved.Redirect("/anna/rome/pin/tram"), resolver().resolve("/anna/rome/pin/bus"))
        assertTrue(resolver().resolve("/anna/rome/pin/ferry") is Resolved.Missing)
        val form = shown(resolver().resolve("/anna/rome/pin/tram/edit")).second
        // An editor, who can change the pin but not the map's cover.
        assertEquals("0", form.getString("owner"))
        assertEquals("/anna/rome/map", form.getString("map"))
    }

    @Test
    fun onlyMembersChange() {
        val settings = shown(resolver().resolve("/anna/rome/settings")).second
        assertEquals("0", settings.getString("owner"))
        assertEquals("https://curolia.com/anna/rome", settings.getString("link"))
        assertEquals("curolia.com", shown(resolver().resolve("/profile")).second.getString("host"))
        assertNull(gravatarOfEmail("  "))
    }

    @Test
    fun pagesFromTheRepository() {
        assertEquals("Privacy", shown(resolver(user = null).resolve("/privacy")).second.getString("title"))
        assertEquals("https://api", shown(resolver(user = null).resolve("/developers")).second.getString("base"))
        assertEquals("licenses", shown(resolver(user = null).resolve("/licenses")).first)
        assertTrue(resolver().resolve("/plugins-overview") is Resolved.Outside)
    }

    @Test
    fun pluginsCarryThePersonsChoice() {
        val plugins = org.json.JSONArray(shown(resolver().resolve("/plugins")).second.getString("plugins"))
        assertEquals(2, plugins.length())
        assertTrue(plugins.getJSONObject(0).getBoolean("enabled"))
        assertFalse(plugins.getJSONObject(1).getBoolean("enabled"))
        assertTrue(plugins.getJSONObject(1).getBoolean("experimental"))
        // Anna is an editor of Rome, and only owners get the plugins' parts.
        assertFalse(shown(resolver().resolve("/anna/rome/settings")).second.has("plugins"))
    }

    @Test
    fun anInvitationKeepsItsToken() {
        val params = shown(resolver().resolve("/invitations?token=t1")).second
        assertEquals("1", params.getString("token"))
        assertEquals("t1", params.getString("invitation"))
        assertEquals("0", shown(resolver().resolve("/invitations")).second.getString("token"))
    }

    @Test
    fun aPersonsPageShowsWhatTheViewerMaySee() {
        fun profile(address: String, user: String? = "anna-id") = JSONObject(shown(resolver(user).resolve(address)).second.getString("profile"))
        val ben = profile("/ben")
        assertEquals("ok", ben.getString("kind"))
        assertEquals("Ben", ben.getString("name"))
        assertEquals(3, ben.getInt("followers"))
        assertEquals("approved", ben.getString("follow"))
        assertTrue(ben.getBoolean("canFollow"))
        assertEquals("/ben/lima", ben.getJSONArray("maps").getJSONObject(0).getString("path"))
        assertEquals(7, ben.getJSONArray("maps").getJSONObject(0).getInt("pins"))
        assertFalse(profile("/ben", user = null).getBoolean("canFollow"))
        assertEquals("/login?next=%2Fben", profile("/ben", user = null).getString("login"))
        val cleo = profile("/cleo")
        assertEquals("restricted", cleo.getString("kind"))
        assertEquals("cleo", cleo.getString("name"))
        assertEquals("pending", cleo.getString("follow"))
        assertEquals("restricted_signed_out", profile("/cleo", user = null).getString("kind"))
        assertEquals("private", profile("/dan").getString("kind"))
        assertEquals("missing", profile("/nobody").getString("kind"))
        // The link in a notification about a follow request opens the owner's list, and nobody else's.
        assertFalse(ben.getBoolean("openRequests"))
        assertFalse(profile("/ben?followers=requests").getBoolean("openRequests"))
        assertTrue(profile("/ben?followers=requests", user = "ben-id").getBoolean("openRequests"))
        assertFalse(profile("/ben", user = "ben-id").getBoolean("removeFollowers"))
    }

    @Test
    fun aBlockedPersonsPageOnlySaysSo() {
        val rows = Rows(blocked = """[{"id":"ben-id","slug":"ben","display_name":"Ben","avatar_url":null,"gravatar_hash":null}]""")
        val ben = JSONObject(shown(resolver(rows = rows).resolve("/ben")).second.getString("profile"))
        assertEquals("blocked", ben.getString("kind"))
        assertEquals("Ben", ben.getString("name"))
        assertEquals("ben-id", ben.getString("id"))
        assertFalse(ben.has("maps"))
    }
}
