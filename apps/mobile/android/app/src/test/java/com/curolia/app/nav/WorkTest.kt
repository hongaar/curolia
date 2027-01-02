package com.curolia.app.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkTest {
    @Test
    fun linksAreKeptAsTheWebKeepsThem() {
        assertEquals("https://example.com/", normalLink(" example.com "))
        assertEquals("http://example.com/a?b=1", normalLink("http://example.com/a?b=1"))
        assertNull(normalLink(""))
        assertNull(normalLink("ftp://example.com"))
        assertNull(normalLink("localhost"))
        assertNull(normalLink("not a link"))
    }

    @Test
    fun aRefusedProfileGetsTheWebsWords() {
        val taken = "That profile URL is already taken. Try a different one."
        assertEquals(taken, profileProblem("23505", "duplicate key value violates unique constraint \"profiles_slug_key\""))
        assertEquals(taken, profileProblem("42501", "new row violates row-level security policy for table \"profile_slug_redirects\""))
        assertEquals(
            "Use only lowercase letters, numbers, and hyphens in your profile URL.",
            profileProblem("23514", "violates check constraint \"profiles_slug_format\""),
        )
        assertEquals("Could not save profile.", profileProblem(null, ""))
    }

    @Test
    fun aNewMapIsMadeAsTheWebMakesIt() {
        val row = newMapRow(" Summer in Sweden ", "🚐", "u1")
        assertEquals("Summer in Sweden", row.getString("name"))
        assertEquals("u1", row.getString("created_by_user_id"))
        assertEquals("🚐", row.getString("icon_emoji"))
        assertEquals("street", row.getString("style"))
        assertEquals(false, row.getBoolean("show_pin_route"))
        // The default icon is not kept, so it can change for every map at once.
        assertTrue(newMapRow("Home", "📔", "u1").isNull("icon_emoji"))
        assertTrue(newMapRow("Home", " ", "u1").isNull("icon_emoji"))
    }

    @Test
    fun readsAFunctionsOneText() {
        assertEquals("anna", scalar("\"anna\""))
        assertNull(scalar("null"))
        assertNull(scalar(""))
    }

    @Test
    fun knowsWhichMapAScreenIsOf() {
        assertEquals("anna" to "rome", mapIn(org.json.JSONObject().put("path", "/anna/rome")))
        assertEquals("anna" to "rome", mapIn(org.json.JSONObject().put("pins", "/anna/rome/pin/")))
        assertEquals(null, mapIn(org.json.JSONObject().put("profile", "{}")))
    }
}
