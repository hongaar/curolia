package com.curolia.app.ui.developers

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// High enough for a whole page.
@Config(qualifiers = "w360dp-h900dp")
class ApiKeysScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val keys = listOf(
        ApiKey("1", "Home Assistant", "cur_live_ab12cd34", write = true, Instant.parse("2027-01-01T10:00:00Z"), Instant.parse("2027-01-02T10:00:00Z")),
        ApiKey("2", "Backup", "cur_live_ef56ab78", write = false, Instant.parse("2026-12-24T10:00:00Z"), null),
    )

    @Test
    fun readsTheKeys() = assertEquals(
        keys,
        parseApiKeys(
            """[{"id":"1","name":"Home Assistant","prefix":"cur_live_ab12cd34","scopes":["read","write"],"created_at":"2027-01-01T10:00:00+00:00","last_used_at":"2027-01-02T10:00:00+00:00"},
                {"id":"2","name":"Backup","prefix":"cur_live_ef56ab78","scopes":["read"],"created_at":"2026-12-24T10:00:00+00:00","last_used_at":null}]""",
        ),
    )

    @Test
    fun saysWhenAKeyWasMadeAndUsed() {
        assertEquals("cur_live_ab12cd34… · created 1 Jan 2027 · last used 2 Jan 2027", apiKeyLine(keys[0], Locale.UK, ZoneOffset.UTC))
        assertEquals("cur_live_ef56ab78… · created 24 Dec 2026 · never used", apiKeyLine(keys[1], Locale.UK, ZoneOffset.UTC))
    }

    @Test
    fun alwaysAsksForReadAccess() {
        assertEquals("""["read"]""", newKeyArguments(" Backup ", write = false).getJSONArray("p_scopes").toString())
        assertEquals("""["read","write"]""", newKeyArguments("Backup", write = true).getJSONArray("p_scopes").toString())
        assertEquals("Backup", newKeyArguments(" Backup ", write = false).getString("p_name"))
    }

    @Test
    fun light() = capture(ApiKeysState(keys))

    @Test
    fun dark() = capture(ApiKeysState(keys), dark = true)

    @Test
    fun newKey() = capture(ApiKeysState(keys, newKey = "cur_live_" + "0123456789abcdef".repeat(3)))

    @Test
    fun none() = capture(ApiKeysState(emptyList(), problem = "Could not create the key. Try again."))

    private fun capture(state: ApiKeysState, dark: Boolean = false) {
        show(dark) {
            ApiKeysScreen(state, onCreate = { _, _, _ -> }, onCopy = {}, onDone = {}, onRevoke = {}, onRetry = {}, onBack = {}, onLink = {})
        }
        compose.onRoot().captureRoboImage()
    }

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { CuroliaTheme(dark = dark) { content() } }
    }
}
