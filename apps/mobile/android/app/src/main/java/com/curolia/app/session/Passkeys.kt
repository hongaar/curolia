package com.curolia.app.session

import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

/** A passkey of the signed-in person, as their settings list it. */
data class Passkey(val id: String, val name: String, val added: Instant, val lastUsed: Instant?)

/** How the phone answered when it was asked to make or use a passkey. */
sealed interface PasskeyAnswer {
    /** [json] is what the sign-in service wants to see. */
    data class Given(val json: String) : PasskeyAnswer

    /** The person closed the phone's window. */
    data object Cancelled : PasskeyAnswer

    /** @param code `none` when the phone knows no passkey, `exists` when it has one for this account. */
    data class Failed(val code: String?) : PasskeyAnswer
}

/** Shows the phone's own passkey window and waits for the person; [PhonePasskeys] on a phone. */
interface PasskeyPrompt {
    fun create(options: String): PasskeyAnswer

    fun use(options: String): PasskeyAnswer
}

/** What came of trying to sign in with a passkey or to add one. */
sealed interface PasskeyResult {
    data object Done : PasskeyResult

    data object Cancelled : PasskeyResult

    data class Refused(val words: String) : PasskeyResult
}

/**
 * Passkeys at Supabase's sign-in service, as supabase-js does them for the web, in the words of
 * `apps/web/src/lib/passkeys.ts`, so change them together. Calls wait for the service and the
 * person: run them off the main thread.
 */
class Passkeys(private val store: SessionStore, private val prompt: PasskeyPrompt, private val send: AuthSend) {
    /** [captcha] is the token of a passed check, where the project asks for one. */
    fun signIn(captcha: String?): PasskeyResult {
        val body = JSONObject().apply { if (captcha != null) put("gotrue_meta_security", JSONObject().put("captcha_token", captcha)) }
        return ceremony("authentication", body, null, SIGN_IN_FAILED, prompt::use) { store.set(it.toString()) }
    }

    /** Makes a passkey for the signed-in person. */
    fun add(): PasskeyResult {
        val token = token() ?: return PasskeyResult.Refused(ADD_FAILED)
        return ceremony("registration", JSONObject(), token, ADD_FAILED, prompt::create) {}
    }

    /** The person's passkeys, or null when they could not be read. */
    fun list(): List<Passkey>? {
        val answer = send("GET", "/passkeys", null, token() ?: return null)?.takeIf { it.ok } ?: return null
        return runCatching { parsePasskeys(answer.text) }.getOrNull()
    }

    fun remove(id: String): Boolean {
        val token = token() ?: return false
        return send("DELETE", "/passkeys/$id", null, token)?.ok == true
    }

    /** Asks the service for a challenge, the phone for its answer, and the service whether that is right. */
    private fun ceremony(
        kind: String,
        body: JSONObject,
        token: String?,
        failed: String,
        ask: (String) -> PasskeyAnswer,
        done: (JSONObject) -> Unit,
    ): PasskeyResult {
        val start = send("POST", "/passkeys/$kind/options", body, token) ?: return PasskeyResult.Refused(Auth.NO_ANSWER)
        val options = start.body.optJSONObject("options")
        if (!start.ok || options == null) return refused(start.code, failed)
        val given = when (val answer = ask(options.toString())) {
            is PasskeyAnswer.Given -> answer.json
            PasskeyAnswer.Cancelled -> return PasskeyResult.Cancelled
            is PasskeyAnswer.Failed -> return refused(answer.code, failed)
        }
        val verify = JSONObject().put("challenge_id", start.body.getString("challenge_id")).put("credential", JSONObject(given))
        val verified = send("POST", "/passkeys/$kind/verify", verify, token) ?: return PasskeyResult.Refused(Auth.NO_ANSWER)
        if (!verified.ok) return refused(verified.code, failed)
        done(verified.body)
        return PasskeyResult.Done
    }

    private fun refused(code: String?, otherwise: String) = PasskeyResult.Refused(WORDS[code] ?: otherwise)

    /** The id of the person who is signed in. */
    fun person(): String? = store.fresh()?.let { JSONObject(it).optJSONObject("user")?.optString("id")?.ifEmpty { null } }

    private fun token(): String? = store.fresh()?.let { JSONObject(it).optString("access_token").ifEmpty { null } }

    private companion object {
        const val SIGN_IN_FAILED = "We couldn't sign you in with a passkey. Try again or use your password."
        const val ADD_FAILED = "We couldn't add a passkey. Please try again."
        const val EXISTS = "This device already has a passkey for your account."

        val WORDS = mapOf(
            // Only here: a browser shows its own window for this.
            "none" to "There is no passkey for Curolia on this phone yet. Sign in with your password, then add one in Settings.",
            "exists" to EXISTS,
            "webauthn_credential_exists" to EXISTS,
            "webauthn_credential_not_found" to "This passkey no longer belongs to a Curolia account. Sign in with your password instead.",
            "too_many_passkeys" to "You have reached the maximum number of passkeys. Remove one first.",
            "email_not_confirmed" to "Confirm your email address first.",
        )
    }
}

fun parsePasskeys(json: String): List<Passkey> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.map { row ->
        Passkey(
            id = row.getString("id"),
            name = row.optString("friendly_name").ifEmpty { "Passkey" },
            added = Instant.parse(row.getString("created_at")),
            lastUsed = if (row.isNull("last_used_at")) null else Instant.parse(row.getString("last_used_at")),
        )
    }
}
