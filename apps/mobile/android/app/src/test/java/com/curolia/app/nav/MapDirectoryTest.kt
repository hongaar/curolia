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
class MapDirectoryTest {
    private fun map(id: String, slug: String, owner: String, extra: String = "") =
        """{"id":"$id","name":"Map $id","slug":"$slug","created_by_user_id":"$owner","icon_emoji":null,"style":"street","description":null,"default_map_view":"gallery","enabled_map_views":{"blog":false},"visibility":"private"$extra}"""

    /** Anna is a member of her own Rome and of Ben's Oslo; Ben's Lima is public and was once called "peru". */
    private inner class Rows(private val user: String? = "anna-id", private val default: String? = null) : MapRows {
        val asked = mutableListOf<String>()

        override fun userId() = user

        override fun userEmail() = user?.let { "anna@example.com" }

        override fun get(pathAndQuery: String): String {
            asked += pathAndQuery
            return when {
                pathAndQuery.startsWith("map_members?select=map_id") ->
                    """[{"map_id":"1","role":"owner","maps":${map("1", "rome", "anna-id")}},{"map_id":"2","maps":${map("2", "oslo", "ben-id")}}]"""
                pathAndQuery.startsWith("map_members?select=role") -> if ("map_id=eq.1" in pathAndQuery) """[{"role":"owner"}]""" else "[]"
                pathAndQuery.startsWith("maps?select=id&created_by_user_id=eq.ben-id&slug=eq.lima") -> """[{"id":"3"}]"""
                pathAndQuery.startsWith("maps?select=id&") -> "[]"
                pathAndQuery.startsWith("map_slug_redirects") -> if ("slug=eq.peru" in pathAndQuery) """[{"map_id":"3"}]""" else "[]"
                pathAndQuery.startsWith("maps?select=id,name") -> if ("id=eq.3" in pathAndQuery) "[${map("3", "lima", "ben-id")}]" else "[]"
                pathAndQuery.startsWith("profiles?select=default_map_id") -> """[{"default_map_id":${default?.let { "\"$it\"" }}}]"""
                else -> error("Not expected: $pathAndQuery")
            }
        }

        override fun rpc(name: String, arguments: JSONObject): String = when (name) {
            "profile_slugs" -> """[{"id":"anna-id","slug":"anna"},{"id":"ben-id","slug":"ben"}]"""
            "resolve_profile_slug" -> when (arguments.getString("p_slug")) {
                "ben", "benny" -> """[{"profile_id":"ben-id","canonical_slug":"ben","redirected":false,"visibility":"public"}]"""
                "anna" -> """[{"profile_id":"anna-id","canonical_slug":"anna","redirected":false,"visibility":"public"}]"""
                else -> "[]"
            }
            else -> error("Not expected: $name")
        }
    }

    private class Last(var id: String? = null) : LastMap {
        override fun read() = id
        override fun write(id: String) {
            this.id = id
        }
    }

    @Test
    fun findsOwnMapsWithoutAskingAgain() {
        val rows = Rows()
        val last = Last()
        val directory = MapDirectory(rows, last)
        val rome = directory.find("Anna", "ROME")!!
        assertEquals("/anna/rome", rome.path)
        assertEquals("/anna/rome/gallery", rome.homePath)
        assertTrue(rome.member)
        assertEquals("map,gallery", mapViews(rome))
        assertEquals("1", last.id)
        directory.find("ben", "oslo")
        assertEquals(1, rows.asked.count { it.startsWith("map_members?select=map_id") })
    }

    @Test
    fun findsSomeoneElsesPublicMapAlsoUnderAnOldAddress() {
        val last = Last()
        val directory = MapDirectory(Rows(), last)
        val lima = directory.find("benny", "peru")!!
        assertEquals("/ben/lima", lima.path)
        assertFalse(lima.member)
        assertNull(last.id)
        assertNull(directory.find("ben", "nowhere"))
        assertNull(directory.find("nobody", "rome"))
    }

    @Test
    fun signedOutPeopleSeePublicMaps() {
        val directory = MapDirectory(Rows(user = null), Last())
        assertEquals(emptyList<KnownMap>(), directory.memberMaps())
        assertEquals("3", directory.find("ben", "lima")?.id)
        assertNull(directory.home())
    }

    @Test
    fun opensTheLastMapThenTheDefaultThenTheFirst() {
        assertEquals("2", MapDirectory(Rows(), Last("2")).home()?.id)
        assertEquals("2", MapDirectory(Rows(default = "2"), Last("gone")).home()?.id)
        val last = Last()
        assertEquals("1", MapDirectory(Rows(), last).home()?.id)
        assertEquals("1", last.id)
    }

    @Test
    fun knowsTheRoleAndTheChoices() {
        val directory = MapDirectory(Rows(), Last())
        assertEquals("owner", directory.role("1"))
        assertNull(directory.role("3"))
        assertEquals(
            """[{"id":"1","name":"Map 1","emoji":"📔","path":"/anna/rome/gallery"},{"id":"2","name":"Map 2","emoji":"📔","path":"/ben/oslo/gallery"}]""",
            mapChoices(directory.memberMaps()).replace("\\/", "/"),
        )
    }
}
