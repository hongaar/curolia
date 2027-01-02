package com.curolia.app.ui.developers

import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curolia.app.nav.LocalScreenInFront
import com.curolia.app.ui.about.Page
import com.curolia.app.ui.about.Section
import com.curolia.app.ui.pin.MarkdownText
import org.json.JSONArray
import org.json.JSONObject

data class ApiField(val name: String, val type: String, val required: Boolean, val description: String?)

data class ApiResponse(val status: String, val description: String, val example: String?)

/** One endpoint of the public API, worked out by the web app (`describeEndpoint` in `packages/site`). */
data class ApiEndpoint(
    val method: String,
    val path: String,
    val summary: String,
    val details: String,
    val request: String,
    val parameters: List<ApiField>,
    val bodyFields: List<ApiField>,
    val bodyExample: String?,
    val responses: List<ApiResponse>,
    val errorExample: String,
) {
    val id get() = "$method $path"
}

data class ApiGroup(val name: String, val description: String, val endpoints: List<ApiEndpoint>)

private fun <T> JSONArray.each(read: (JSONObject) -> T): List<T> = (0 until length()).map { read(getJSONObject(it)) }

private fun JSONObject.textOrNull(name: String): String? = if (isNull(name)) null else getString(name)

private fun parseFields(rows: JSONArray): List<ApiField> = rows.each {
    ApiField(it.getString("name"), it.getString("type"), it.optBoolean("required"), it.textOrNull("description"))
}

/** The endpoints the web app passes, as JSON. */
fun parseApiGroups(json: String): List<ApiGroup> = JSONArray(json).each { group ->
    ApiGroup(
        name = group.getString("name"),
        description = group.getString("description"),
        endpoints = group.getJSONArray("endpoints").each { endpoint ->
            val details = endpoint.getJSONObject("details")
            val body = details.optJSONObject("body")
            ApiEndpoint(
                method = endpoint.getString("method"),
                path = endpoint.getString("path"),
                summary = endpoint.getString("summary"),
                details = details.getString("summary"),
                request = details.getString("request"),
                parameters = parseFields(details.getJSONArray("parameters")),
                bodyFields = body?.let { parseFields(it.getJSONArray("fields")) }.orEmpty(),
                bodyExample = body?.getString("example"),
                responses = details.getJSONArray("responses").each {
                    ApiResponse(it.getString("status"), it.getString("description"), it.textOrNull("example"))
                },
                errorExample = details.getString("errorExample"),
            )
        },
    )
}

private const val INTRO =
    "The Curolia REST API lets you read and manage your profile, maps and pins from your own scripts and integrations. " +
        "Plugin data can be included on maps and pins."

private fun gettingStarted(base: String) =
    """
    - Create an API key on the [API keys](/developers/keys) page (you need to be signed in). Keys with the `read` scope can only use `GET`; `write` is required for everything else.
    - Send it as a bearer token: `Authorization: Bearer cur_live_…`. A key acts as your account, with exactly the access you have in the app.
    - Base URL: `$base`
    """.trimIndent()

private val CONVENTIONS =
    """
    - JSON request and response bodies with camelCase fields.
    - Lists return `{ data, nextCursor }`. Pass `cursor` (and optionally `limit`, 1–200) to page through results.
    - Errors return `{ error: { code, message } }` with status 400, 401, 403, 404, 405 or 409. Resources you cannot see return 404.
    - Add `?include=plugins` to map and pin requests to include data from enabled plugins that expose it, keyed by plugin id.
    """.trimIndent()

/**
 * Android's version of the web's developers page (`packages/site/src/pages/developers-page.tsx`),
 * with the same words. A tapped endpoint opens over the page, where the web shows a dialog.
 */
@Composable
fun DevelopersScreen(
    /** The address in front of `/v1`; null, and no groups, until the web app has passed them. */
    base: String?,
    groups: List<ApiGroup>,
    onBack: () -> Unit,
    onLink: (String) -> Unit,
    openAtStart: String? = null,
) {
    var open by rememberSaveable { mutableStateOf(openAtStart) }
    // Kept here, so that closing an endpoint finds the list where it was left.
    val list = rememberLazyListState()
    val endpoint = remember(groups, open) { groups.firstNotNullOfOrNull { group -> group.endpoints.find { it.id == open } } }
    if (endpoint != null) {
        BackHandler(enabled = LocalScreenInFront.current) { open = null }
        EndpointPage(endpoint, onBack = { open = null })
        return
    }
    Page("Curolia API", onBack, list) {
        item {
            Notice(
                "Alpha",
                "The v1 API is an early alpha. Endpoints, fields and behaviour may change or disappear at any time, without " +
                    "backwards compatibility or prior notice. Responses carry an X-API-Status: alpha header.",
            )
        }
        item { MarkdownText(INTRO, onLink) }
        if (base == null) return@Page
        item {
            Section("Getting started") {
                MarkdownText(gettingStarted(base), onLink)
                Code("curl $base/v1/maps \\\n  -H \"Authorization: Bearer \$CUROLIA_API_KEY\"")
                FormOutlinedButton(onClick = { onLink("/developers/keys") }) { Text("Manage API keys") }
            }
        }
        item { Section("Conventions") { MarkdownText(CONVENTIONS, onLink) } }
        item {
            Section("Endpoints") { MarkdownText("Select an endpoint for its parameters, request body and example responses.", onLink) }
        }
        for (group in groups) {
            item(key = group.name) { MarkdownText("**${group.name}** — ${group.description}", onLink) }
            items(group.endpoints, key = { it.id }) { EndpointRow(it) { open = it.id } }
        }
        item {
            Section("OpenAPI") {
                MarkdownText(
                    "The full schema, including request and response fields, is available as OpenAPI 3.1 at " +
                        "[$base/v1/openapi.json]($base/v1/openapi.json). No API key is required for it.",
                    onLink,
                )
            }
        }
    }
}

@Composable
private fun EndpointRow(endpoint: ApiEndpoint, onOpen: () -> Unit) = Card(Modifier.clickable(onClick = onOpen)) {
    MethodAndPath(endpoint)
    Hint(endpoint.summary)
}

@Composable
private fun MethodAndPath(endpoint: ApiEndpoint) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Text(
            endpoint.method,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            endpoint.path,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
private fun EndpointPage(endpoint: ApiEndpoint, onBack: () -> Unit) {
    Page(endpoint.summary, onBack) {
        item { MethodAndPath(endpoint) }
        if (endpoint.details != endpoint.summary) item { MarkdownText(endpoint.details, onLink = {}) }
        item { Section("Example request") { Code(endpoint.request) } }
        if (endpoint.parameters.isNotEmpty()) item { Section("Parameters") { Fields(endpoint.parameters) } }
        if (endpoint.bodyExample != null) {
            item {
                Section("Request body") {
                    Fields(endpoint.bodyFields)
                    Code(endpoint.bodyExample)
                }
            }
        }
        item {
            Section("Responses") {
                for (response in endpoint.responses) {
                    MarkdownText("`${response.status}` ${response.description}", onLink = {})
                    if (response.example != null) Code(response.example)
                }
                Code(endpoint.errorExample)
            }
        }
    }
}

@Composable
private fun Fields(fields: List<ApiField>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (field in fields) {
            Column {
                Text(field.name, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onBackground)
                Hint(listOfNotNull(field.type, if (field.required) "required" else null).joinToString(" · "))
                field.description?.let { MarkdownText(it, onLink = {}, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

/** Code with its own line breaks; a line that is too long scrolls sideways. */
@Composable
private fun Code(text: String) {
    SelectionContainer {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface,
            softWrap = false,
            modifier = Modifier.fillMaxWidth().codeBox().horizontalScroll(rememberScrollState()).padding(12.dp),
        )
    }
}
