package com.curolia.app.session

import org.json.JSONObject

/** Where the session is kept between app starts. */
interface SessionStorage {
    fun read(): String?
    fun write(value: String?)
}

sealed interface RefreshResult {
    /** The server's new session, as JSON. */
    data class Refreshed(val session: String) : RefreshResult

    /** The server no longer accepts the refresh token: the person has to sign in again. */
    data object Rejected : RefreshResult

    /** No answer, for example without a connection. The session may still be good. */
    data object Unavailable : RefreshResult
}

/**
 * The one Supabase session that web and native screens share, as the JSON supabase-js stores.
 *
 * Refresh tokens can be used once, so only this class refreshes. The web view reads its session
 * from here on every request and always gets one that is good for a while, so it never refreshes
 * by itself.
 */
class SessionStore(
    private val storage: SessionStorage,
    private val refresh: (refreshToken: String) -> RefreshResult,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    /** The session, refreshed first when it ends within [FRESH_FOR_MILLIS]; null when signed out. */
    @Synchronized
    fun fresh(): String? {
        val stored = storage.read() ?: return null
        val session = runCatching { JSONObject(stored) }.getOrNull()
        val refreshToken = session?.optString("refresh_token").orEmpty()
        if (session == null || refreshToken.isEmpty()) {
            storage.write(null)
            return null
        }
        val endsAt = session.optLong("expires_at") * 1000
        if (endsAt - nowMillis() > FRESH_FOR_MILLIS) return stored

        return when (val result = refresh(refreshToken)) {
            is RefreshResult.Refreshed -> withEnd(result.session).also(storage::write)
            RefreshResult.Rejected -> null.also { storage.write(null) }
            RefreshResult.Unavailable -> stored
        }
    }

    @Synchronized
    fun set(session: String?) = storage.write(session)

    /** The server sends how long a session lasts; supabase-js reads when it ends. */
    private fun withEnd(session: String): String {
        val json = JSONObject(session)
        if (!json.has("expires_at")) {
            json.put("expires_at", nowMillis() / 1000 + json.optLong("expires_in"))
        }
        return json.toString()
    }

    companion object {
        /** Longer than the 90 seconds within which supabase-js refreshes by itself. */
        const val FRESH_FOR_MILLIS = 5 * 60 * 1000L
    }
}
