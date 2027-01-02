package com.curolia.app.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
