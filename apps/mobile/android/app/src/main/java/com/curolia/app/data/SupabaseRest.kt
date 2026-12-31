package com.curolia.app.data

import com.curolia.app.session.SessionStore
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** The signed-in person has to sign in again before this can work. */
class SignedOutException : IOException("Signed out")

/**
 * Supabase's REST API as the signed-in person, so the database's own access rules apply as they
 * do on the web. Calls block: run them off the main thread.
 */
class SupabaseRest(
    private val supabaseUrl: String,
    private val publishableKey: String,
    private val session: SessionStore,
) {
    /** The signed-in person's id, or null when signed out. */
    fun userId(): String? =
        session.fresh()?.let { JSONObject(it).optJSONObject("user")?.optString("id") }?.ifEmpty { null }

    /** Reads rows, for example `get("notifications?select=*&limit=100")`; the answer is a JSON array. */
    fun get(pathAndQuery: String): String = request("GET", "/rest/v1/$pathAndQuery", null)

    /** Calls a database function with named arguments. */
    fun rpc(name: String, arguments: JSONObject): String =
        request("POST", "/rest/v1/rpc/$name", arguments.toString())

    private fun request(method: String, path: String, body: String?): String {
        val stored = session.fresh() ?: throw SignedOutException()
        val token = JSONObject(stored).getString("access_token")
        val connection = URL(supabaseUrl + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("apikey", publishableKey)
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("Supabase answered $status to $method $path")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 15_000
    }
}
