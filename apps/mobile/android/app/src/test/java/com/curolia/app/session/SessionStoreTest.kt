package com.curolia.app.session

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionStoreTest {
    private val now = 1_000_000_000L
    private val storage = object : SessionStorage {
        var value: String? = null
        override fun read() = value
        override fun write(value: String?) {
            this.value = value
        }
    }
    private val asked = mutableListOf<String>()
    private var answer: RefreshResult = RefreshResult.Unavailable
    private val store = SessionStore(storage, { asked += it; answer }, { now })

    private fun session(endsInSeconds: Long, refreshToken: String = "r1") =
        """{"access_token":"a","refresh_token":"$refreshToken","expires_at":${now / 1000 + endsInSeconds}}"""

    @Test
    fun `signed out gives nothing`() {
        assertNull(store.fresh())
    }

    @Test
    fun `a session that lasts is returned as it is`() {
        storage.value = session(endsInSeconds = 600)
        assertEquals(storage.value, store.fresh())
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun `a session about to end is refreshed and kept`() {
        storage.value = session(endsInSeconds = 200)
        answer = RefreshResult.Refreshed(session(endsInSeconds = 3600, refreshToken = "r2"))
        val fresh = JSONObject(store.fresh()!!)
        assertEquals(listOf("r1"), asked)
        assertEquals("r2", fresh.getString("refresh_token"))
        assertEquals("r2", JSONObject(storage.value!!).getString("refresh_token"))
    }

    @Test
    fun `a refreshed session without an end time gets one`() {
        storage.value = session(endsInSeconds = -10)
        answer = RefreshResult.Refreshed("""{"access_token":"b","refresh_token":"r2","expires_in":3600}""")
        assertEquals(now / 1000 + 3600, JSONObject(store.fresh()!!).getLong("expires_at"))
    }

    @Test
    fun `a rejected refresh signs out`() {
        storage.value = session(endsInSeconds = 0)
        answer = RefreshResult.Rejected
        assertNull(store.fresh())
        assertNull(storage.value)
    }

    @Test
    fun `without a connection the old session stays`() {
        storage.value = session(endsInSeconds = 0)
        answer = RefreshResult.Unavailable
        assertEquals(storage.value, store.fresh())
    }

    @Test
    fun `something that is not a session is dropped`() {
        storage.value = "not json"
        assertNull(store.fresh())
        assertNull(storage.value)
    }
}
