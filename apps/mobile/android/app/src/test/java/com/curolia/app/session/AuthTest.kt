package com.curolia.app.session

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthTest {
    private val now = 1_000_000_000L
    private val storage = object : SessionStorage {
        var value: String? = null
        override fun read() = value
        override fun write(value: String?) {
            this.value = value
        }
    }
    private val store = SessionStore(storage, { RefreshResult.Unavailable }, { now })
    private val sent = mutableListOf<String>()
    private val bodies = mutableListOf<JSONObject?>()
    private var answer: AuthAnswer? = null
    private val auth = Auth(store, "https://curolia.com") { method, path, body, token ->
        sent += "$method $path ${token ?: ""}".trim()
        bodies += body
        answer
    }

    private fun session() = """{"access_token":"a","refresh_token":"r","expires_at":${now / 1000 + 3600},"user":{"id":"u"}}"""

    private fun answers(status: Int, body: String) {
        answer = AuthAnswer(status, JSONObject(body))
    }

    @Test
    fun `signing in keeps the session`() {
        answers(200, session())
        assertNull(auth.signIn(" anna@example.com ", "secret", captcha = "c1"))
        assertTrue(auth.signedIn())
        assertEquals("POST /token?grant_type=password", sent.single())
        val body = bodies.single()!!
        assertEquals("anna@example.com", body.getString("email"))
        assertEquals("secret", body.getString("password"))
        assertEquals("c1", body.getJSONObject("gotrue_meta_security").getString("captcha_token"))
    }

    @Test
    fun `a refused sign in gives Supabase's words`() {
        answers(400, """{"code":400,"error_code":"invalid_credentials","msg":"Invalid login credentials"}""")
        assertEquals("Invalid login credentials", auth.signIn("anna@example.com", "wrong", null))
        assertFalse(auth.signedIn())
        answer = null
        assertEquals(Auth.NO_ANSWER, auth.signIn("anna@example.com", "secret", null))
    }

    @Test
    fun `signing up signs in only when no confirmation is asked`() {
        answers(200, """{"id":"u","email":"anna@example.com"}""")
        assertNull(auth.signUp("anna@example.com", "secret", null))
        assertFalse(auth.signedIn())
        assertTrue(bodies.single()!!.getJSONObject("data").getString("terms_accepted_at").matches(Regex("""\d{4}-\d{2}-\d{2}T.*Z""")))
        answers(200, session())
        assertNull(auth.signUp("anna@example.com", "secret", null))
        assertTrue(auth.signedIn())
    }

    @Test
    fun `the password email leads to the site`() {
        answers(200, "{}")
        assertNull(auth.resetPassword("anna@example.com", null))
        assertEquals("POST /recover?redirect_to=https%3A%2F%2Fcurolia.com%2Freset-password", sent.single())
        assertEquals("anna@example.com", bodies.single()!!.getString("email"))
        assertFalse(bodies.single()!!.has("gotrue_meta_security"))
    }

    @Test
    fun `signing out forgets the session even without an answer`() {
        storage.value = session()
        answer = null
        auth.signOut()
        assertFalse(auth.signedIn())
        assertEquals("POST /logout a", sent.single())
    }

    @Test
    fun `a new password follows the web's rules and words`() {
        storage.value = session()
        assertEquals("Enter your current password.", auth.changePassword("", "secret1", "secret1"))
        assertEquals("Password must be at least 6 characters.", auth.changePassword("old", "abc", "abc"))
        assertEquals("Passwords do not match.", auth.changePassword("old", "secret1", "secret2"))
        assertEquals(emptyList<String>(), sent)
        answers(400, """{"error_code":"current_password_invalid","msg":"x"}""")
        assertEquals("Your current password is not correct.", auth.changePassword("old", "secret1", "secret1"))
        answers(500, "{}")
        assertEquals("We couldn't change your password. Please try again.", auth.changePassword("old", "secret1", "secret1"))
        answers(200, "{}")
        assertNull(auth.changePassword("old", "secret1", "secret1"))
        assertEquals("PUT /user a", sent.last())
        assertEquals("old", bodies.last()!!.getString("current_password"))
        assertEquals("secret1", bodies.last()!!.getString("password"))
    }
}
