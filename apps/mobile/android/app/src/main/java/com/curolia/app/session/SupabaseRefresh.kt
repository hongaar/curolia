package com.curolia.app.session

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** Asks Supabase for a new session in exchange for a refresh token. */
class SupabaseRefresh(private val supabaseUrl: String, private val publishableKey: String) :
    (String) -> RefreshResult {

    override fun invoke(refreshToken: String): RefreshResult {
        val connection = try {
            URL("$supabaseUrl/auth/v1/token?grant_type=refresh_token").openConnection() as HttpURLConnection
        } catch (error: IOException) {
            return RefreshResult.Unavailable
        }
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.doOutput = true
            connection.setRequestProperty("apikey", publishableKey)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use {
                it.write(JSONObject().put("refresh_token", refreshToken).toString().toByteArray())
            }
            when (connection.responseCode) {
                200 -> RefreshResult.Refreshed(connection.inputStream.bufferedReader().use { it.readText() })
                // What Supabase answers to a token that is unknown, used or revoked.
                400, 401, 403 -> RefreshResult.Rejected
                else -> RefreshResult.Unavailable
            }
        } catch (error: IOException) {
            RefreshResult.Unavailable
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000
    }
}
