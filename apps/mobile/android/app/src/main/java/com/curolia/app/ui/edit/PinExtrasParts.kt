package com.curolia.app.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.map.ClockIcon
import com.curolia.app.ui.map.GlobeIcon
import com.curolia.app.ui.map.LeafIcon
import com.curolia.app.ui.map.ListSheet
import com.curolia.app.ui.map.MailIcon
import com.curolia.app.ui.map.PhoneIcon
import com.curolia.app.ui.map.PlusIcon
import com.curolia.app.ui.map.SheetRow
import com.curolia.app.ui.map.TagIcon
import com.curolia.app.ui.pin.PLACE_FACT_NAMES
import com.curolia.app.ui.pin.PinPhoto
import com.curolia.app.ui.pin.PlaceFact
import com.curolia.app.ui.pin.TYPED_BY_HAND
import kotlinx.coroutines.delay

/*
 * How the parts of `PinExtras.kt` look on the pin form. Each stands where the web's form has it:
 * the photo imports under the photos, the place's details and the music after the tags, and
 * moving the pin to another map beside deleting it.
 */

private val PanelShape = RoundedCornerShape(12.dp)

/** A box around a part of the form that is more than one field. */
@Composable
private fun Panel(danger: Boolean = false, content: @Composable () -> Unit) {
    val line = if (danger) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier.fillMaxWidth().clip(PanelShape).border(1.dp, line, PanelShape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun Problem(text: String?) {
    if (text != null) Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun Quiet(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ---- Photo imports ----

/**
 * The buttons of the plugins that bring photos, under "Add photos" (the web's
 * `PinPhotoImportSlot`s), with what the last import came to and the panel of nearby photos.
 */
@Composable
fun PhotoImports(
    state: PinEditState.Editing,
    photo: @Composable (PinPhoto, Modifier) -> Unit,
    actions: ExtraActions,
    commonsChosen: Set<String> = emptySet(),
) {
    val extras = state.extras
    val commons = COMMONS in extras.plugins
    val google = GOOGLE_PHOTOS in extras.plugins
    if (!commons && !google && extras.photoNotice == null) return
    val free = !state.busy && extras.importing == null && extras.commons == null
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (google) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FormOutlinedButton(onClick = actions.onGooglePhotos, enabled = free) { Text(extras.importing ?: "Select from Google Photos") }
                if (extras.importing != null) TextButton(onClick = actions.onStopGooglePhotos) { Text("Cancel") }
            }
        }
        if (commons && extras.commons == null) {
            FormOutlinedButton(onClick = { actions.onCommons(true) }, enabled = free) { Text("Add nearby from Wikimedia Commons") }
        }
        if (extras.photoNotice != null) Quiet(extras.photoNotice)
        if (extras.commons != null) CommonsPanel(extras.commons, photo, commonsChosen, onCancel = { actions.onCommons(false) }, onAdd = actions.onAddCommons)
    }
}

private const val COMMONS_COLUMNS = 3

/** The photos on Wikimedia Commons near the pin, to tap the ones that should be on it. */
@Composable
private fun CommonsPanel(
    commons: CommonsState,
    photo: @Composable (PinPhoto, Modifier) -> Unit,
    chosenAtFirst: Set<String>,
    onCancel: () -> Unit,
    onAdd: (List<CommonsPhoto>) -> Unit,
) {
    var chosen by remember { mutableStateOf(chosenAtFirst) }
    val found = commons.found
    Panel {
        FieldName("Nearby Commons photos")
        Hint("Select openly licensed photos from Wikimedia Commons near this pin. Files stay on Commons.")
        when {
            commons.problem != null -> Problem(commons.problem)
            found == null -> Quiet("Searching Wikimedia Commons…")
            found.isEmpty() -> Quiet("No Commons photos found near this pin. Coverage is best at landmarks and documented places.")
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in found.chunked(COMMONS_COLUMNS)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (item in row) {
                            val picked = item.id in chosen
                            CommonsTile(item, picked, enabled = !commons.adding, photo, Modifier.weight(1f)) {
                                chosen = if (picked) chosen - item.id else chosen + item.id
                            }
                        }
                        repeat(COMMONS_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel, enabled = !commons.adding) { Text("Cancel") }
            val picked = found.orEmpty().filter { it.id in chosen }
            FormButton(onClick = { onAdd(picked) }, enabled = picked.isNotEmpty() && !commons.adding) {
                Text(
                    when {
                        commons.adding -> "Adding…"
                        picked.isEmpty() -> "Add photos"
                        picked.size == 1 -> "Add 1 photo"
                        else -> "Add ${picked.size} photos"
                    },
                )
            }
        }
    }
}

@Composable
private fun CommonsTile(item: CommonsPhoto, picked: Boolean, enabled: Boolean, photo: @Composable (PinPhoto, Modifier) -> Unit, modifier: Modifier, onTap: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val far = commonsDistance(item.distance)
    Box(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .border(if (picked) 3.dp else 1.dp, if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onTap)
            .semantics {
                contentDescription = listOfNotNull(item.title, far).joinToString(", ")
                selected = picked
            },
    ) {
        photo(PinPhoto("commons-${item.id}", item.thumb), Modifier.fillMaxSize())
        Text(
            far,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)).padding(horizontal = 5.dp, vertical = 1.dp),
        )
        if (picked) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(2.dp),
            )
        }
    }
}

// ---- Place details ----

private val FACT_ICONS: Map<String, ImageVector> = mapOf(
    "place_type" to TagIcon,
    "cuisine" to TagIcon,
    "dietary_options" to LeafIcon,
    "opening_hours" to ClockIcon,
    "phone" to PhoneIcon,
    "website" to GlobeIcon,
    "email" to MailIcon,
)

/**
 * The web's "Details" on the pin form (`PinMetadataEditor`): what is stored about the place,
 * where a fact typed by hand can be changed or removed and one a plugin found cannot.
 * [draft] is the fact that is being typed, and [onAdd] opens the list of facts to add.
 */
@Composable
fun PlaceFactsEditor(
    state: PinEditState.Editing,
    draft: FactDraft?,
    onDraft: (FactDraft?) -> Unit,
    onAdd: () -> Unit,
    actions: ExtraActions,
) {
    val facts = state.extras.facts
    val free = !state.busy && !facts.working
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Details")
        for (fact in facts.shown) {
            if (draft != null && !draft.isNew && draft.key == fact.key) {
                FactForm(draft, free, onDraft, actions.onSaveFact)
            } else {
                FactRow(fact, state.extras.pluginNames, free && draft == null, onEdit = { onDraft(factDraft(fact.key, fact.value)) }, onRemove = { actions.onRemoveFact(fact.key) })
            }
        }
        if (draft != null && draft.isNew) FactForm(draft, free, onDraft, actions.onSaveFact)
        Problem(facts.problem)
        if (draft == null && factsToAdd(facts).isNotEmpty()) {
            FormOutlinedButton(onClick = onAdd, enabled = free) {
                Icon(PlusIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Add detail", Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** The facts that can still be added, under the web's headings; one that is stored already is left out. */
fun factsToAdd(facts: FactsState): List<Pair<String, List<String>>> {
    val there = facts.shown.map { it.key }.toSet()
    return FACT_GROUPS.map { (name, keys) -> name to keys.filter { it !in there } }.filter { it.second.isNotEmpty() }
}

@Composable
private fun FactRow(fact: PlaceFact, pluginNames: Map<String, String>, enabled: Boolean, onEdit: () -> Unit, onRemove: () -> Unit) {
    val name = PLACE_FACT_NAMES[fact.key] ?: fact.key
    val byHand = fact.source == TYPED_BY_HAND
    Row(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, PanelShape)
            .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = if (byHand) 0.dp else 14.dp)
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(factSummary(fact.key, fact.value), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (!byHand) Quiet("via ${pluginNames[fact.source] ?: fact.source}")
        }
        if (byHand) {
            IconButton(onClick = onEdit, enabled = enabled) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit $name", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onRemove, enabled = enabled) {
                Icon(Icons.Filled.Close, contentDescription = "Remove $name", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The fields for one fact: a choice for the ones with fixed answers, else what is typed. */
@Composable
private fun FactForm(draft: FactDraft, enabled: Boolean, onDraft: (FactDraft?) -> Unit, onSave: (String, org.json.JSONObject) -> Unit) {
    val name = PLACE_FACT_NAMES[draft.key] ?: draft.key
    val levels = FACT_LEVELS[draft.key]
    val value = factValue(draft)
    val problem = if (draft.touched) factProblem(draft) else null
    Panel {
        if (levels != null) {
            FieldName(name)
            Column {
                for ((level, words) in levels) {
                    val picked = draft.first == level
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = enabled, role = Role.RadioButton) { onDraft(draft.copy(first = level)) }
                            .semantics { selected = picked }
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(words, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        if (picked) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        } else {
            val hours = draft.key == "opening_hours"
            FormField(
                value = draft.first,
                onValueChange = { onDraft(draft.copy(first = it, touched = true)) },
                label = { Text(name) },
                placeholder = { Text(FACT_EXAMPLES[draft.key].orEmpty()) },
                supportingText = problem?.let { { Text(it) } },
                isError = problem != null,
                singleLine = !hours,
                minLines = if (hours) 3 else 1,
                enabled = enabled,
                keyboardOptions = when (draft.key) {
                    "phone" -> KeyboardOptions(keyboardType = KeyboardType.Phone)
                    "website" -> KeyboardOptions(keyboardType = KeyboardType.Uri)
                    "email" -> KeyboardOptions(keyboardType = KeyboardType.Email)
                    "opening_hours" -> KeyboardOptions.Default
                    else -> KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (draft.key == "website") {
                FormField(
                    value = draft.second,
                    onValueChange = { onDraft(draft.copy(second = it)) },
                    label = { Text("Label (optional)") },
                    singleLine = true,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onDraft(null) }) { Text("Cancel") }
            FormButton(
                onClick = {
                    if (value != null) {
                        onSave(draft.key, value)
                        onDraft(null)
                    }
                },
                enabled = enabled && value != null,
            ) { Text(if (draft.isNew) "Add" else "Save") }
        }
    }
}

/** The facts that can be added, as a sheet from the bottom (the web's "Add detail" menu). */
@Composable
fun BoxScope.AddDetailSheet(facts: FactsState, onPick: (String) -> Unit, onClose: () -> Unit) {
    ListSheet("Add detail", onClose, maxHeight = 0.7f) {
        for ((group, keys) in factsToAdd(facts)) {
            item(key = "group $group") {
                Text(
                    group,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 2.dp),
                )
            }
            for (key in keys) {
                item(key = key) {
                    SheetRow(PLACE_FACT_NAMES[key] ?: key, onClick = { onPick(key) }) {
                        val icon = FACT_ICONS[key]
                        if (icon != null) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        } else {
                            Spacer(Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---- Spotify ----

/**
 * The Spotify plugin's part of the form (`SpotifyPinMusicEditor`): the pin's track or playlist,
 * or a search through the person's library and Spotify's catalog to choose one.
 */
@Composable
fun MusicEditor(state: PinEditState.Editing, photo: @Composable (PinPhoto, Modifier) -> Unit, actions: ExtraActions, queryAtFirst: String = "") {
    val music = state.extras.music
    val free = !state.busy && !music.working
    var query by remember { mutableStateOf(queryAtFirst) }
    val chosen = music.chosen
    // The field waits a moment after the last letter, so that not every letter is a search.
    LaunchedEffect(query, chosen == null) {
        if (chosen != null || query == queryAtFirst && music.results != null) return@LaunchedEffect
        if (query.trim().length < MUSIC_SEARCH_LETTERS) {
            actions.onSearchMusic("")
        } else {
            delay(MUSIC_SEARCH_WAIT_MILLIS)
            actions.onSearchMusic(query.trim())
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Spotify")
        if (chosen != null) {
            MusicRow(chosen.title, (if (chosen.playlist) "Playlist" else "Track") + (chosen.subtitle?.let { " · $it" } ?: ""), chosen.cover, photo) {
                IconButton(onClick = { query = ""; actions.onClearMusic() }, enabled = free) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove Spotify track or playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Hint("One track or playlist per pin. Remove to search for another.")
        } else {
            Hint("Search your Spotify library and the full catalog. Results appear in two groups.")
            FormField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search tracks and playlists…") },
                singleLine = true,
                enabled = free,
                modifier = Modifier.fillMaxWidth(),
            )
            val results = music.results
            when {
                music.searching -> Quiet("Searching…")
                results == null -> Unit
                results.library.isEmpty() && results.catalog.isEmpty() && !results.linkNeeded -> Quiet("No matching tracks or playlists")
                else -> {
                    MusicGroup(
                        "Your library",
                        results.library,
                        if (results.linkNeeded) "Link Spotify in Settings → Plugins to search your playlists and saved tracks." else "No matches in your library",
                        free, photo, actions.onChooseMusic,
                    )
                    MusicGroup("Spotify", results.catalog, "No catalog matches", free, photo, actions.onChooseMusic)
                }
            }
        }
        Problem(music.problem)
    }
}

@Composable
private fun MusicGroup(name: String, hits: List<MusicHit>, none: String, enabled: Boolean, photo: @Composable (PinPhoto, Modifier) -> Unit, onChoose: (MusicHit) -> Unit) {
    Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (hits.isEmpty()) Quiet(none)
    for (hit in hits) {
        MusicRow(hit.title, hit.about, hit.imageUrl, photo, Modifier.clickable(enabled = enabled, role = Role.Button) { onChoose(hit) })
    }
}

/** A track or playlist with its cover; [end] is what stands behind it. */
@Composable
private fun MusicRow(
    title: String,
    about: String,
    cover: String?,
    photo: @Composable (PinPhoto, Modifier) -> Unit,
    modifier: Modifier = Modifier,
    end: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, PanelShape)
            .then(modifier)
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = if (end == null) 12.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val art = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        if (cover != null) photo(PinPhoto("music-$cover", cover), art) else Box(art)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        end?.invoke()
    }
}

// ---- Another map ----

/**
 * The end of the form, as on the web: moving the pin to another map, for which [onMove] opens
 * the list of maps, and deleting it.
 */
@Composable
fun DangerZone(state: PinEditState.Editing, onMove: () -> Unit, onDelete: () -> Unit) {
    val extras = state.extras
    Panel(danger = true) {
        FieldName("Danger zone")
        Hint("Move this pin to another map or delete it permanently.")
        FormOutlinedButton(onClick = onMove, enabled = !state.busy && extras.maps.isNotEmpty()) {
            Text(if (extras.movingToMap) "Moving…" else "Move to another map…")
        }
        if (extras.maps.isEmpty()) Quiet("No other maps to move to.")
        FormOutlinedButton(onClick = onDelete, enabled = !state.busy) {
            Text(if (state.deleting) "Deleting…" else "Delete pin", color = if (state.busy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
        }
    }
}

/** The person's other maps, as a sheet from the bottom. */
@Composable
fun BoxScope.MapChoiceSheet(maps: List<MapChoice>, onPick: (MapChoice) -> Unit, onClose: () -> Unit) {
    ListSheet("Move pin to another map", onClose, maxHeight = 0.7f) {
        for (map in maps) {
            item(key = map.id) {
                SheetRow(map.name, onClick = { onPick(map) }) { Text(map.icon ?: "🗺️", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/** Asks before the pin goes to [map], with what the web's dialog warns about. */
@Composable
fun MoveQuestion(map: MapChoice, onDismiss: () -> Unit, onMove: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move pin to ${map.name}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("All tags will be removed from this pin. Tags belong to a map and do not carry over.")
                Text("This map may be shared with others. Members who can access it may be able to see this pin.")
            }
        },
        confirmButton = {
            TextButton(onClick = onMove, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Move pin") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
