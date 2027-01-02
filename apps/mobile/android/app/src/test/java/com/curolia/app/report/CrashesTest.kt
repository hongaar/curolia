package com.curolia.app.report

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class CrashesTest {
    private val app = ReportedApp("curolia@1.2.3", "production", "16", "Google Pixel 9")

    @Test
    fun readsWhereReportsGo() {
        assertEquals(ReportAddress("https://errors.example.com/api/7/envelope/", "abc"), reportAddress(" https://abc@errors.example.com/7 "))
        assertEquals(ReportAddress("http://localhost:8000/bugs/api/1/envelope/", "k"), reportAddress("http://k@localhost:8000/bugs/1"))
        assertNull(reportAddress(""))
        assertNull(reportAddress("https://errors.example.com/7"))
    }

    @Test
    fun aCrashNamesItsCauseFirstAndItsOldestCallFirst() {
        val cause = IllegalStateException("No map")
        val error = RuntimeException("Could not open", cause)
        val event = crashEvent("id1", Instant.parse("2027-01-02T10:00:00Z"), error, "main", app)
        assertEquals("curolia@1.2.3", event.getString("release"))
        assertEquals("fatal", event.getString("level"))
        assertEquals("java", event.getString("platform"))
        assertEquals("android", event.getJSONObject("tags").getString("app"))
        val values = event.getJSONObject("exception").getJSONArray("values")
        assertEquals(2, values.length())
        assertEquals("IllegalStateException", values.getJSONObject(0).getString("type"))
        assertFalse(values.getJSONObject(0).has("mechanism"))
        val last = values.getJSONObject(1)
        assertEquals("RuntimeException", last.getString("type"))
        assertEquals("Could not open", last.getString("value"))
        assertEquals("java.lang", last.getString("module"))
        assertFalse(last.getJSONObject("mechanism").getBoolean("handled"))
        val frames = last.getJSONObject("stacktrace").getJSONArray("frames")
        val newest = frames.getJSONObject(frames.length() - 1)
        assertEquals(error.stackTrace[0].methodName, newest.getString("function"))
        assertEquals(javaClass.name, newest.getString("module"))
        assertTrue(newest.getBoolean("in_app"))
        assertFalse(frames.getJSONObject(0).getBoolean("in_app"))
    }

    @Test
    fun longWordsAreCut() {
        val event = crashEvent("id1", Instant.EPOCH, RuntimeException("x".repeat(2000)), "main", app)
        assertEquals(500, event.getJSONObject("exception").getJSONArray("values").getJSONObject(0).getString("value").length)
    }

    @Test
    fun isSentAsThreeLines() {
        val event = crashEvent("id1", Instant.EPOCH, RuntimeException("x"), "main", app)
        val lines = envelope(event, Instant.parse("2027-01-02T10:00:00Z")).trimEnd().split("\n")
        assertEquals(3, lines.size)
        assertEquals("id1", JSONObject(lines[0]).getString("event_id"))
        assertEquals("event", JSONObject(lines[1]).getString("type"))
        assertEquals("id1", JSONObject(lines[2]).getString("event_id"))
    }
}
