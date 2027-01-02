package com.curolia.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LiveNotificationsTest {
    @Test
    fun listensAtTheProjectsOwnAddress() {
        assertEquals("wss://abc.supabase.co/realtime/v1/websocket?apikey=key&vsn=1.0.0", liveAddress("https://abc.supabase.co/", "key"))
        assertEquals("ws://127.0.0.1:54321/realtime/v1/websocket?apikey=key&vsn=1.0.0", liveAddress("http://127.0.0.1:54321", "key"))
    }

    @Test
    fun asksForThePersonsOwnNotifications() {
        val join = JSONObject(joinMessage("anna-id", "token"))
        assertEquals("realtime:notifications:anna-id", join.getString("topic"))
        assertEquals("phx_join", join.getString("event"))
        val payload = join.getJSONObject("payload")
        assertEquals("token", payload.getString("access_token"))
        val changes = payload.getJSONObject("config").getJSONArray("postgres_changes").getJSONObject(0)
        assertEquals("*", changes.getString("event"))
        assertEquals("public", changes.getString("schema"))
        assertEquals("notifications", changes.getString("table"))
        assertEquals("user_id=eq.anna-id", changes.getString("filter"))
    }

    @Test
    fun keepsTheConnectionOpen() {
        val beat = JSONObject(heartbeatMessage(7))
        assertEquals("phoenix", beat.getString("topic"))
        assertEquals("heartbeat", beat.getString("event"))
        assertEquals("7", beat.getString("ref"))
    }

    @Test
    fun knowsAChangeFromTheOtherLines() {
        assertTrue(saysChange("""{"topic":"realtime:notifications:anna-id","event":"postgres_changes","payload":{"data":{"type":"INSERT"},"ids":[1]},"ref":null}"""))
        assertFalse(saysChange("""{"topic":"phoenix","event":"phx_reply","payload":{"status":"ok","response":{}},"ref":"2"}"""))
        assertFalse(saysChange("""{"event":"system","payload":{"status":"ok","message":"Subscribed to PostgreSQL"}}"""))
        assertFalse(saysChange("not json"))
    }

    @Test
    fun knowsWhenTheChannelIsGone() {
        assertTrue(saysClosed("""{"event":"phx_error","payload":{},"ref":"1"}"""))
        assertTrue(saysClosed("""{"event":"phx_close","payload":{}}"""))
        assertTrue(saysClosed("""{"event":"phx_reply","payload":{"status":"error","response":{"reason":"Token has expired"}},"ref":"1"}"""))
        assertTrue(saysClosed("""{"event":"system","payload":{"status":"error","message":"Token expired"}}"""))
        assertFalse(saysClosed("""{"event":"phx_reply","payload":{"status":"ok"},"ref":"1"}"""))
        assertTrue(saysJoined("""{"event":"phx_reply","payload":{"status":"ok"},"ref":"1"}"""))
        assertFalse(saysJoined("""{"event":"phx_reply","payload":{"status":"ok"},"ref":"3"}"""))
        // A refused heartbeat is not the channel.
        assertFalse(saysClosed("""{"event":"phx_reply","payload":{"status":"error"},"ref":"4"}"""))
        assertFalse(saysClosed("""{"event":"postgres_changes","payload":{}}"""))
    }

    @Test
    fun waitsLongerAfterEveryFailure() {
        assertEquals(listOf(2_000L, 4_000L, 8_000L, 16_000L, 32_000L, 60_000L, 60_000L), (0..6).map(::retryMillis))
    }
}
