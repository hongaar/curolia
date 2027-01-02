package com.curolia.app.ui.mapsettings

import com.curolia.app.ui.map.SlidingSheet
import com.curolia.app.ui.emoji.EmojiSheet
import com.curolia.app.ui.emoji.EmojiGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.activity.compose.BackHandler
import com.curolia.app.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.annotation.DrawableRes
import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.form.askBeforeLeaving
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface MapSettingsState {
    data object Loading : MapSettingsState

    data object Failed : MapSettingsState

    /** @param notice What the last save came to, shown above the button. */
    data class Editing(
        val saved: MapSettings,
        val draft: MapSettings = saved,
        val saving: Boolean = false,
        val notice: String? = null,
        val problem: String? = null,
    ) : MapSettingsState {
        val unsaved get() = draft.tidy() != saved.tidy()
        val canSave get() = !saving && draft.name.isNotBlank() && unsaved
    }
}

/**
 * A map's settings with their data. The form saves straight to the database and then tells the
 * web app ([onAsk] `mapChanged`), which reads its maps again and follows the map to its new
 * address when the name changed. The cover photo ([MapCoverWork]), sharing ([MapSharingRoute])
 * and the plugins ([MapPluginsRoute]) are saved at once, apart from the form.
 */
@Composable
fun MapSettingsRoute(
    mapId: String,
    owner: Boolean,
    link: String,
    /** The person's plugins with settings for a map; null until the web app knows them. */
    plugins: List<MapPlugin>?,
    source: MapSettingsSource,
    coverSource: MapCoverSource,
    sharingSource: MapSharingSource,
    pluginsSource: MapPluginsSource,
    polarsteps: PolarstepsSource,
    googleMaps: GoogleMapsSource,
    onAsk: (what: String, data: JSONObject, done: (Boolean) -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    var state by remember(mapId) { mutableStateOf<MapSettingsState>(MapSettingsState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(mapId, attempt) {
        state = MapSettingsState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { source.settings(mapId)?.let { MapSettingsState.Editing(it) } ?: MapSettingsState.Failed }
                .getOrDefault(MapSettingsState.Failed)
        }
    }

    fun editing() = state as? MapSettingsState.Editing

    val cover = rememberMapCoverWork(mapId, coverSource) { onAsk("mapChanged", JSONObject()) {} }

    Box(Modifier.fillMaxSize()) {
        MapSettingsScreen(
            state = state,
            owner = owner,
            onDraft = { draft -> editing()?.let { state = it.copy(draft = draft, notice = null, problem = null) } },
            onSave = {
                val now = editing()
                if (now != null && now.canSave) {
                    state = now.copy(saving = true, notice = null, problem = null)
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) { runCatching { source.save(mapId, now.draft) }.isSuccess }
                        editing()?.let {
                            state = if (saved) {
                                Log.i("CuroliaMapSettings", "Map settings saved")
                                onAsk("mapChanged", JSONObject()) {}
                                it.copy(saved = now.draft.tidy(), draft = it.draft.tidy(), saving = false, notice = "Map settings saved")
                            } else {
                                it.copy(saving = false, problem = "Could not save the map settings.")
                            }
                        }
                    }
                }
            },
            onRetry = { attempt++ },
            onBack = onBack,
            cover = { icon -> MapCoverSection(cover, icon, owner) },
            sharing = { MapSharingRoute(mapId, owner, link, sharingSource, onAsk) },
            plugins = { MapPluginsRoute(mapId, plugins, pluginsSource, polarsteps, googleMaps, onAsk) },
        )
        MapCoverChooser(cover)
    }
}

@Composable
fun MapSettingsScreen(
    state: MapSettingsState,
    owner: Boolean,
    onDraft: (MapSettings) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    /** The cover photo's field, which is saved apart from the form; it gets the icon to show without one. */
    cover: @Composable (icon: String) -> Unit,
    /** Who the map is shared with. */
    sharing: @Composable () -> Unit,
    /** What the person's plugins do on the map, for its owner. */
    plugins: @Composable () -> Unit,
    /** Whether the picker for the map's icon is open at first. */
    pickingIcon: Boolean = false,
    /** The emoji of that picker; null reads the app's own. */
    emoji: List<EmojiGroup>? = null,
) {
    var picking by rememberSaveable { mutableStateOf(pickingIcon) }
    val leave = askBeforeLeaving((state as? MapSettingsState.Editing)?.unsaved == true, onBack)
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
    ) {
        IconButton(onClick = { leave(onBack) }, modifier = Modifier.padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
        }
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Map settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Hint("Manage your map settings.")
            }
            when (state) {
                MapSettingsState.Loading -> Hint("Loading…")
                MapSettingsState.Failed -> {
                    Hint("The map's settings could not be loaded.")
                    TextButton(onClick = onRetry) { Text("Try again") }
                }
                is MapSettingsState.Editing -> MapSettingsForm(state, owner, onDraft, onSave, cover, sharing, plugins) { picking = true }
            }
        }
    }
        // The map's icon is chosen from every emoji, as on the web, in a sheet like the app's menus.
        val draft = (state as? MapSettingsState.Editing)?.draft
        BackHandler(enabled = picking) { picking = false }
        SlidingSheet(if (picking && draft != null) draft else null) { now ->
            val pick: (String) -> Unit = {
                picking = false
                onDraft(now.copy(icon = it))
            }
            if (emoji != null) {
                EmojiSheet(pick, onClose = { picking = false }, title = "Map icon", groups = emoji)
            } else {
                EmojiSheet(pick, onClose = { picking = false }, title = "Map icon")
            }
        }
    }
}

@Composable
private fun MapSettingsForm(
    state: MapSettingsState.Editing,
    owner: Boolean,
    onDraft: (MapSettings) -> Unit,
    onSave: () -> Unit,
    cover: @Composable (icon: String) -> Unit,
    sharing: @Composable () -> Unit,
    plugins: @Composable () -> Unit,
    onPickIcon: () -> Unit,
) {
    val draft = state.draft
    val open = owner && !state.saving
    if (!owner) Hint("Only owners can change map settings.")

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Not typed: a tap anywhere on it opens the emoji to choose from.
        val taps = remember { MutableInteractionSource() }
        val pick by rememberUpdatedState(onPickIcon)
        LaunchedEffect(taps) {
            taps.interactions.collect { if (it is PressInteraction.Release) pick() }
        }
        FormField(
            value = draft.icon,
            onValueChange = {},
            label = { Text("Icon") },
            readOnly = true,
            singleLine = true,
            enabled = open,
            interactionSource = taps,
            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
            modifier = Modifier.width(76.dp).semantics { contentDescription = "Map icon: ${draft.icon}. Choose another" },
        )
        FormField(
            value = draft.name,
            onValueChange = { onDraft(draft.copy(name = it)) },
            label = { Text("Map name") },
            singleLine = true,
            enabled = open,
            isError = draft.name.isBlank(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Map style")
        for (style in MapStyle.entries) {
            val chosen = style == draft.style
            ChoiceCard(style.label, style.hint, chosen, open, onChoose = { onDraft(draft.copy(style = style)) }, picture = style.picture) {
                when (style) {
                    MapStyle.Street -> Option("Terrain", draft.terrain, open && chosen) { onDraft(draft.copy(terrain = it)) }
                    MapStyle.Satellite ->
                        Option("Labels", draft.satelliteLabels, open && chosen) { onDraft(draft.copy(satelliteLabels = it)) }
                    MapStyle.Minimal -> Unit
                }
            }
        }
    }

    FormField(
        value = draft.description,
        onValueChange = { onDraft(draft.copy(description = it.take(MAX_MAP_DESCRIPTION_LENGTH))) },
        label = { Text("Description") },
        placeholder = { Text("A short intro to this map") },
        supportingText = { Text("Optional. Shown on blog and gallery views and on your profile.") },
        enabled = open,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
    )

    cover(draft.icon)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Views")
        for (view in ViewKind.entries) {
            val on = view in draft.views.enabled
            ChoiceCard(
                view.label,
                view.hint,
                chosen = view == draft.views.default,
                enabled = open,
                onChoose = { onDraft(draft.copy(views = draft.views.withDefault(view))) },
            ) {
                // The last view that is on cannot be turned off.
                Option("Enabled", on, open && !(on && draft.views.enabled.size == 1)) {
                    onDraft(draft.copy(views = draft.views.toggled(view, it)))
                }
            }
        }
        Hint("Choose the default view and turn individual views on or off. At least one view must stay enabled.")
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldName("Route lines")
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(draft.route, enabled = open, role = Role.Checkbox) { onDraft(draft.copy(route = it)) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = draft.route, onCheckedChange = null, enabled = open, modifier = Modifier.padding(end = 12.dp))
            Text(
                "Connect dated pins in chronological order on the map",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }

    // Above the button, which is at the screen's end on most phones.
    state.problem?.let { Problem(it) }
    state.notice?.let { Notice(it) }
    FormButton(onClick = onSave, enabled = owner && state.canSave) { Text(if (state.saving) "Saving…" else "Save") }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    sharing()

    if (owner) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        plugins()
    }
}

/** The web's picture of a map style (`MAP_STYLE_PREVIEW_SRC`), copied by `generate:art`. */
private val MapStyle.picture: Int
    @DrawableRes get() = when (this) {
        MapStyle.Street -> R.drawable.map_style_street
        MapStyle.Minimal -> R.drawable.map_style_auto
        MapStyle.Satellite -> R.drawable.map_style_satellite
    }

/** One choice of several, with an option of its own at the end, as the web's choice cards. */
@Composable
internal fun ChoiceCard(
    label: String,
    hint: String,
    chosen: Boolean,
    enabled: Boolean,
    onChoose: () -> Unit,
    /** A small picture of what is chosen, as the web's `previewSrc`. */
    @DrawableRes picture: Int? = null,
    option: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onChoose)
            .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = chosen, onClick = null, enabled = enabled, modifier = Modifier.padding(8.dp))
        if (picture != null) {
            Image(
                painterResource(picture),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.padding(end = 12.dp).size(64.dp, 48.dp).clip(RoundedCornerShape(8.dp)),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Hint(hint)
        }
        option()
    }
}

@Composable
internal fun Option(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}



@Composable
internal fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
}

/** What the last change came to. */
@Composable
internal fun Notice(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
}

@Composable
internal fun Problem(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

/** Room for one emoji, which can be several characters long. */
internal const val MAX_ICON_LENGTH = 16
