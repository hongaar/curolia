package com.curolia.app.ui.plugins

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.signin.AskForAnswer
import org.json.JSONArray
import org.json.JSONObject

/** A plugin as the web app describes it, and whether the person has it on. */
data class PluginChoice(
    val id: String,
    val name: String,
    val description: String,
    val experimental: Boolean,
    val enabled: Boolean,
    /** The plugin has an account to link or options of its own, which the web's page shows. */
    val hasSetup: Boolean,
)

/** The list the web app passes, as JSON. */
fun parsePluginChoices(json: String): List<PluginChoice> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.map {
        PluginChoice(
            id = it.getString("id"),
            name = it.getString("name"),
            description = it.getString("description"),
            experimental = it.optBoolean("experimental"),
            enabled = it.optBoolean("enabled"),
            hasSetup = it.optBoolean("setup"),
        )
    }
}

/**
 * The plugins screen with its work: the web app knows the plugins and turns one on or off
 * (`setPluginEnabled`), after which it passes the list again.
 *
 * @param fullPath The web's page, for linking an account and a plugin's own options.
 */
@Composable
fun PluginsRoute(
    plugins: List<PluginChoice>,
    fullPath: String,
    onAsk: AskForAnswer,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
) {
    var changing by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    PluginsScreen(
        plugins = plugins,
        changing = changing,
        problem = problem,
        onToggle = { plugin, enabled ->
            changing = plugin.id
            problem = null
            onAsk("setPluginEnabled", JSONObject().put("id", plugin.id).put("enabled", enabled)) { ok, message ->
                changing = null
                if (ok) {
                    Log.i("CuroliaPlugins", "Plugin ${plugin.id} is now ${if (enabled) "on" else "off"}")
                } else {
                    problem = message ?: "That did not work. Try again."
                }
            }
        },
        onSetUp = { onNavigate(fullPath) },
        onBack = onBack,
    )
}

/** Android's version of the list on `apps/web/src/pages/plugins-page.tsx`. */
@Composable
fun PluginsScreen(
    plugins: List<PluginChoice>,
    changing: String?,
    problem: String?,
    onToggle: (PluginChoice, Boolean) -> Unit,
    onSetUp: (PluginChoice) -> Unit,
    onBack: () -> Unit,
    showExperimentalAtStart: Boolean = false,
) {
    var showExperimental by rememberSaveable { mutableStateOf(showExperimentalAtStart) }
    val stable = plugins.filter { !it.experimental }
    val experimental = plugins.filter { it.experimental }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Plugins",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        "Choose which integrations are available for your account. Map-specific settings live in each map's settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (problem != null) {
                        Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            items(stable, key = { it.id }) { PluginCard(it, changing, onToggle, onSetUp) }
            if (experimental.isNotEmpty()) {
                item(key = "experimental") {
                    Row(
                        Modifier.fillMaxWidth().clickable { showExperimental = !showExperimental }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (showExperimental) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Show experimental plugins",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (showExperimental) {
                    items(experimental, key = { it.id }) { PluginCard(it, changing, onToggle, onSetUp) }
                }
            }
        }
    }
}

@Composable
private fun PluginCard(
    plugin: PluginChoice,
    changing: String?,
    onToggle: (PluginChoice, Boolean) -> Unit,
    onSetUp: (PluginChoice) -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    plugin.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(plugin.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = plugin.enabled,
                onCheckedChange = { onToggle(plugin, it) },
                enabled = changing == null,
                modifier = Modifier.semantics { contentDescription = "Enable ${plugin.name}" },
            )
        }
        if (plugin.enabled && plugin.hasSetup) {
            OutlinedButton(onClick = { onSetUp(plugin) }) { Text("Set up ${plugin.name}") }
        }
    }
}
