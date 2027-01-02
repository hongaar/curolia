package com.curolia.app.session

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasskeysTest {
    private val now = 1_000_000_000L
    private val storage = object : SessionStorage {
        var value: String? = null
        override fun read() = value
        override fun write(value: String?) {
            this.value = value
        }
    }
    private val store = SessionStore(storage, { RefreshResult.Unavailable }, { now })
    private val sent = mutableListOf<Pair<String, JSONObject?>>()
    private val answers = ArrayDeque<AuthAnswer?>()
    private val asked = mutableListOf<String>()
    private var phone: PasskeyAnswer = PasskeyAnswer.Given("""{"id":"key"}""")
    private val prompt = object : PasskeyPrompt {
        override fun create(options: String) = phone.also { asked += "create $options" }
        override fun use(options: String) = phone.also { asked += "use $options" }
    }
    private val passkeys = Passkeys(store, prompt) { method, path, body, token ->
        sent += "$method $path ${token ?: ""}".trim() to body
        answers.removeFirst()
    }

    private val session = """{"access_token":"a","refresh_token":"r","expires_at":${now / 1000 + 3600},"user":{"id":"u"}}"""
    private val options = AuthAnswer(200, JSONObject("""{"challenge_id":"c","options":{"rpId":"curolia.com"}}"""))

    private fun refused(code: String) = AuthAnswer(400, JSONObject().put("error_code", code))

    @Test
    fun `signing in hands the phone's answer over and keeps the session`() {
        answers += listOf(options, AuthAnswer(200, JSONObject(session)))
        assertEquals(PasskeyResult.Done, passkeys.signIn("t"))
        assertEquals("""use {"rpId":"curolia.com"}""", asked.single())
        assertEquals(listOf("POST /passkeys/authentication/options", "POST /passkeys/authentication/verify"), sent.map { it.first })
        assertEquals("t", sent[0].second!!.getJSONObject("gotrue_meta_security").getString("captcha_token"))
        assertEquals("c", sent[1].second!!.getString("challenge_id"))
        assertEquals("key", sent[1].second!!.getJSONObject("credential").getString("id"))
        assertEquals("a", JSONObject(store.fresh()!!).getString("access_token"))
        assertEquals("u", passkeys.person())
    }

    @Test
    fun `closing the phone's window is no error`() {
        answers += options
        phone = PasskeyAnswer.Cancelled
        assertEquals(PasskeyResult.Cancelled, passkeys.signIn(null))
        assertEquals(1, sent.size)
        assertNull(store.fresh())
    }

    @Test
    fun `what went wrong is told in our own words`() {
        answers += listOf(options, refused("webauthn_credential_not_found"))
        assertEquals(
            PasskeyResult.Refused("This passkey no longer belongs to a Curolia account. Sign in with your password instead."),
            passkeys.signIn(null),
        )
        answers += refused("something_else")
        assertEquals(
            PasskeyResult.Refused("We couldn't sign you in with a passkey. Try again or use your password."),
            passkeys.signIn(null),
        )
        answers += null
        assertEquals(PasskeyResult.Refused(Auth.NO_ANSWER), passkeys.signIn(null))
    }

    @Test
    fun `adding is done as the signed-in person`() {
        storage.value = session
        answers += listOf(options, AuthAnswer(200, JSONObject()))
        assertEquals(PasskeyResult.Done, passkeys.add())
        assertTrue(asked.single().startsWith("create "))
        assertEquals(listOf("POST /passkeys/registration/options a", "POST /passkeys/registration/verify a"), sent.map { it.first })
        answers += options
        phone = PasskeyAnswer.Failed("exists")
        assertEquals(PasskeyResult.Refused("This device already has a passkey for your account."), passkeys.add())
    }

    @Test
    fun `the list is read and a passkey removed`() {
        storage.value = session
        val rows = """[{"id":"1","friendly_name":"Phone","created_at":"2027-01-01T12:00:00.5Z","last_used_at":"2027-01-02T12:00:00+00:00"},{"id":"2","created_at":"2027-01-01T12:00:00Z"}]"""
        answers += AuthAnswer(200, JSONObject(), rows)
        val list = passkeys.list()!!
        assertEquals(listOf("Phone", "Passkey"), list.map { it.name })
        assertNull(list[1].lastUsed)
        answers += AuthAnswer(500, JSONObject())
        assertNull(passkeys.list())
        answers += AuthAnswer(204, JSONObject())
        assertTrue(passkeys.remove("1"))
        assertEquals("DELETE /passkeys/1 a", sent.last().first)
    }
}
