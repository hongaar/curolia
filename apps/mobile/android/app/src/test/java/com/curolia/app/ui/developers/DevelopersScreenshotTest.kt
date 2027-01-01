package com.curolia.app.ui.developers

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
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
@Config(qualifiers = "w360dp-h1700dp")
class DevelopersScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val json = """
        [{"name": "Pins", "description": "Places on a map.", "endpoints": [
          {"method": "GET", "path": "/v1/maps/{mapId}/pins", "summary": "List pins", "details": {
            "summary": "List pins", "request": "curl -X GET https://example.test/v1/maps/1/pins", "parameters": [], "body": null,
            "responses": [{"status": "200", "description": "The pins.", "example": null}], "errorExample": "{}"}},
          {"method": "POST", "path": "/v1/maps/{mapId}/pins", "summary": "Create a pin", "details": {
            "summary": "Create a pin — Needs the `write` scope.",
            "request": "curl -X POST https://example.test/v1/maps/1/pins \\\\\n  -H \"Authorization: Bearer ${'$'}CUROLIA_API_KEY\"",
            "parameters": [{"name": "mapId (path)", "type": "string (uuid)", "required": true, "description": "Map id."}],
            "body": {"fields": [{"name": "title", "type": "string", "required": false}], "example": "{\n  \"title\": \"Colosseum\"\n}"},
            "responses": [{"status": "201", "description": "The new pin.", "example": "{\n  \"slug\": \"colosseum\"\n}"},
              {"status": "404", "description": "Not found.", "example": null}],
            "errorExample": "{\n  \"error\": \"not_found\"\n}"}}]}]
    """.trimIndent()
    private val groups = parseApiGroups(json)

    @Test
    fun readsTheWebAppsEndpoints() {
        val (list, create) = groups.single().endpoints
        assertEquals(null, list.bodyExample)
        assertEquals("POST /v1/maps/{mapId}/pins", create.id)
        assertEquals(listOf(ApiField("mapId (path)", "string (uuid)", true, "Map id.")), create.parameters)
        assertEquals(listOf(ApiField("title", "string", false, null)), create.bodyFields)
        assertEquals(listOf("201", "404"), create.responses.map { it.status })
    }

    @Test
    fun light() = page(dark = false)

    @Test
    fun dark() = page(dark = true)

    @Test
    fun endpointLight() = endpoint(dark = false)

    @Test
    fun endpointDark() = endpoint(dark = true)

    private fun page(dark: Boolean) {
        show(dark) { DevelopersScreen("https://example.test", groups, onBack = {}, onLink = {}) }
        compose.onRoot().captureRoboImage()
    }

    private fun endpoint(dark: Boolean) {
        show(dark) { DevelopersScreen("https://example.test", groups, onBack = {}, onLink = {}, openAtStart = groups.single().endpoints[1].id) }
        compose.onRoot().captureRoboImage()
    }

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { CuroliaTheme(dark = dark) { content() } }
    }
}
