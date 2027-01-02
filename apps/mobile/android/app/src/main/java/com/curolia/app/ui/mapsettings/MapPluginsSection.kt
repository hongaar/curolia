package com.curolia.app.ui.mapsettings

import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import android.util.Log
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curolia.app.data.Changes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** @param rows What the map keeps about each plugin; null until it is known. */
data class MapPluginsState(
    val rows: Map<String, MapPluginRow>? = null,
    val failed: Boolean = false,
    /** The plugin that is being changed. */
    val changing: String? = null,
    /** The plugin that [notice] or [problem] is about. */
    val told: String? = null,
    val notice: String? = null,
    val problem: String? = null,
)

/** What each of the person's plugins does on the map, with its data. Every switch is saved at once. */
@Composable
fun MapPluginsRoute(
    mapId: String,
    plugins: List<MapPlugin>?,
    source: MapPluginsSource,
    polarsteps: PolarstepsSource,
    googleMaps: GoogleMapsSource,
    onAsk: (what: String, data: JSONObject, done: (Boolean) -> Unit) -> Unit,
) {
    var state by remember(mapId) { mutableStateOf(MapPluginsState()) }
    var attempt by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(mapId, attempt) {
        val rows = withContext(Dispatchers.IO) { runCatching { source.rows(mapId) }.getOrNull() }
        state = MapPluginsState(rows, failed = rows == null)
    }

    MapPluginsSection(
        plugins = plugins,
        state = state,
        feed = source::feedAddress,
        onTurn = { plugin, switch, on ->
            if (state.changing == null) {
                state = state.copy(changing = plugin, told = plugin, notice = null, problem = null)
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { source.turn(mapId, plugin, switch, on) } }
                    state = result.fold(
                        onSuccess = { row ->
                            Log.i("CuroliaMapSettings", "Plugin $plugin: $switch is now ${if (on) "on" else "off"}")
                            onAsk("mapChanged", JSONObject()) {}
                            // Pins show or hide what the plugin adds to them.
                            Changes.pinsChanged()
                            state.copy(rows = state.rows.orEmpty() + (plugin to row), changing = null)
                        },
                        onFailure = {
                            Log.w("CuroliaMapSettings", "Plugin $plugin was not changed", it)
                            state.copy(changing = null, problem = "That did not work. Try again.")
                        },
                    )
                }
            }
        },
        onCopy = { plugin, text ->
            copyText(context, "Curolia calendar feed", text)
            state = state.copy(told = plugin, notice = "Copied feed URL", problem = null)
        },
        more = { plugin ->
            val imported = {
                onAsk("pinsImported", JSONObject()) {}
                Changes.pinsChanged()
            }
            when (plugin.id) {
                "polarsteps" -> PolarstepsRoute(mapId, polarsteps, imported)
                "google_maps_saved_lists" -> GoogleMapsRoute(mapId, googleMaps, imported)
                // A plugin that is newer than this app.
                else -> Hint("Set this plugin up on the Curolia website.")
            }
        },
        onRetry = { attempt++ },
    )
}

/** Android's version of `apps/web/src/components/map-collection/map-plugins-section.tsx`. */
@Composable
fun MapPluginsSection(
    plugins: List<MapPlugin>?,
    state: MapPluginsState,
    /** The address of the calendar feed a map's row publishes, if it does. */
    feed: (MapPluginRow?) -> String?,
    onTurn: (plugin: String, PluginSwitch, Boolean) -> Unit,
    onCopy: (plugin: String, text: String) -> Unit,
    onRetry: () -> Unit,
    /** What a plugin that is more than switches shows. */
    more: @Composable (MapPlugin) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Plugins")
        if (plugins?.isEmpty() == true) {
            Hint("Turn on plugins under Plugins in the account menu, then choose here what they do on this map.")
            return@Column
        }
        if (state.rows == null || plugins == null) {
            if (state.failed) {
                Hint("The plugins of this map could not be loaded.")
                TextButton(onClick = onRetry) { Text("Try again") }
            } else {
                Hint("Loading plugins…")
            }
            return@Column
        }
        for (plugin in plugins) {
            val row = state.rows[plugin.id]
            val switches = pluginSwitches(plugin.id, row)
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        plugin.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Hint(plugin.description)
                }
                if (switches == null) more(plugin)
                switches?.forEach { SwitchRow(it, state.changing == null) { on -> onTurn(plugin.id, it.switch, on) } }
                val address = if (plugin.id == "ical") feed(row) else null
                if (address != null) {
                    FormField(
                        value = address,
                        onValueChange = {},
                        label = { Text("Feed URL") },
                        readOnly = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FormOutlinedButton(onClick = { onCopy(plugin.id, address) }) { Text("Copy feed URL") }
                }
                if (state.told == plugin.id) {
                    state.problem?.let { Problem(it) }
                    state.notice?.let { Notice(it) }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(look: SwitchLook, idle: Boolean, onTurn: (Boolean) -> Unit) {
    val open = look.open && idle
    Row(
        Modifier.fillMaxWidth().toggleable(look.on, enabled = open, role = Role.Switch, onValueChange = onTurn),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                look.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (look.open) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Hint(look.hint)
        }
        Switch(checked = look.on, onCheckedChange = null, enabled = open)
    }
}
