package com.curolia.app.session

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import org.json.JSONObject

/** What Supabase's sign-in service answered: its status and its JSON, or null for no answer at all. */
class AuthAnswer(val status: Int, val body: JSONObject, /** The answer as it came, for one that is a list. */ val text: String = body.toString()) {
    val ok: Boolean get() = status in 200..299

    /** The service's short name for what went wrong, such as `invalid_credentials`. */
    val code: String? get() = body.optString("error_code").ifEmpty { null }

    /** The service's own words, as supabase-js shows them. */
    val words: String? get() = listOf("msg", "message", "error_description", "error").firstNotNullOfOrNull { body.optString(it).ifEmpty { null } }
}

/** Sends one request to Supabase's sign-in service; tests answer in its place. */
typealias AuthSend = (method: String, path: String, body: JSONObject?, token: String?) -> AuthAnswer?

/**
 * Signing in and out, straight with Supabase's sign-in service, as supabase-js does for the web
 * (`auth-provider.tsx`, `password.ts`). Every call gives what to tell the person when it did not
 * work, or null. It waits for the answer, so call it off the main thread.
 */
class Auth(
    private val store: SessionStore,
    /** The site the link in a password email leads to, such as `https://curolia.com`. */
    private val siteOrigin: String,
    private val send: AuthSend,
) {
    /** The time, which tests set. */
    internal var now: () -> Instant = Instant::now

    /** [captcha] is the token of a passed check, where the project asks for one. */
    fun signIn(email: String, password: String, captcha: String?): String? {
        val answer = send("POST", "/token?grant_type=password", credentials(email, password, captcha), null) ?: return NO_ANSWER
        if (!answer.ok) return answer.words ?: "Could not sign in. Please try again."
        store.set(answer.body.toString())
        return null
    }

    /**
     * Signs up. Where the project asks people to confirm their address first, nobody is signed in yet: see [signedIn].
     * The sign up form only asks for this once the terms are agreed to; the account keeps when, as on the web.
     */
    fun signUp(email: String, password: String, captcha: String?): String? {
        val body = credentials(email, password, captcha).put("data", JSONObject().put("terms_accepted_at", now().toString()))
        val answer = send("POST", "/signup", body, null) ?: return NO_ANSWER
        if (!answer.ok) return answer.words ?: "Could not sign up. Please try again."
        if (answer.body.has("access_token")) store.set(answer.body.toString())
        return null
    }

    fun signedIn(): Boolean = store.fresh() != null

    /** Sends the email with a link to choose a new password, which opens the site in the browser. */
    fun resetPassword(email: String, captcha: String?): String? {
        val back = URLEncoder.encode("$siteOrigin/reset-password", "UTF-8")
        val answer = send("POST", "/recover?redirect_to=$back", withCaptcha(JSONObject().put("email", email.trim()), captcha), null) ?: return NO_ANSWER
        return if (answer.ok) null else answer.words ?: "Could not send the email. Please try again."
    }

    /** Signs out everywhere, as the web does, and forgets the session even when Supabase does not answer. */
    fun signOut() {
        token()?.let { runCatching { send("POST", "/logout", null, it) } }
        store.set(null)
    }

    /** Changes the password, by the rules and in the words of `changePassword` on the web. */
    fun changePassword(current: String, new: String, again: String): String? {
        if (current.isEmpty()) return PASSWORD_WORDS.getValue("current_password_required")
        if (new.length < MIN_PASSWORD) return "Password must be at least $MIN_PASSWORD characters."
        if (new != again) return "Passwords do not match."
        val token = token() ?: return "Signed out"
        val answer = send("PUT", "/user", JSONObject().put("password", new).put("current_password", current), token)
        if (answer?.ok == true) return null
        return PASSWORD_WORDS[answer?.code] ?: "We couldn't change your password. Please try again."
    }

    private fun token(): String? = store.fresh()?.let { JSONObject(it).optString("access_token").ifEmpty { null } }

    private fun credentials(email: String, password: String, captcha: String?) =
        withCaptcha(JSONObject().put("email", email.trim()).put("password", password), captcha)

    private fun withCaptcha(body: JSONObject, captcha: String?) =
        body.apply { if (captcha != null) put("gotrue_meta_security", JSONObject().put("captcha_token", captcha)) }

    companion object {
        /** Supabase's own minimum. */
        const val MIN_PASSWORD = 6
        const val NO_ANSWER = "Could not reach Curolia. Check your connection and try again."

        private val PASSWORD_WORDS = mapOf(
            "current_password_invalid" to "Your current password is not correct.",
            "current_password_required" to "Enter your current password.",
            "same_password" to "Choose a password that differs from your current one.",
            "weak_password" to "This password is too easy to guess. Choose a longer one.",
            "over_request_rate_limit" to "Too many attempts. Please try again in a few minutes.",
        )
    }
}

/** Reaches Supabase's sign-in service over the network. */
class SupabaseAuthSend(private val supabaseUrl: String, private val publishableKey: String) : AuthSend {
    override fun invoke(method: String, path: String, body: JSONObject?, token: String?): AuthAnswer? {
        val connection = try {
            URL("$supabaseUrl/auth/v1$path").openConnection() as HttpURLConnection
        } catch (error: IOException) {
            return null
        }
        return try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("apikey", publishableKey)
            connection.setRequestProperty("Authorization", "Bearer ${token ?: publishableKey}")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = connection.responseCode
            val text = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            AuthAnswer(status, runCatching { JSONObject(text) }.getOrDefault(JSONObject()), text)
        } catch (error: IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 15_000
    }
}
