package com.curolia.app.ui.search

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.map.MARKER_IMAGE_SIDE
import com.curolia.app.ui.map.MapChoice
import com.curolia.app.ui.map.MarkerColors
import com.curolia.app.ui.map.Place
import com.curolia.app.ui.map.SheetRow
import com.curolia.app.ui.map.floating
import com.curolia.app.ui.map.image
import com.curolia.app.ui.map.lucide
import com.curolia.app.ui.map.markerBitmap

/** Lucide's `map`, `book-open`, `layout-grid` and `file-text`, as the web's search shows them. */
private val MapLookIcon = lucide(
    "Map",
    "M14.106 5.553a2 2 0 0 0 1.788 0l3.659-1.83A1 1 0 0 1 21 4.619v12.764a1 1 0 0 1-.553.894l-4.553 2.277a2 2 0 0 1-1.788 0l-4.212-2.106a2 2 0 0 0-1.788 0l-3.659 1.83A1 1 0 0 1 3 19.381V6.618a1 1 0 0 1 .553-.894l4.553-2.277a2 2 0 0 1 1.788 0z",
    "M15 5.764v15",
    "M9 3.236v15",
)
private val BlogIcon = lucide(
    "Blog",
    "M12 5v16",
    "M20.001 19A2 2 0 0 0 22 17V5a2 2 0 0 0-1.999-2L16 3.002A5 5 0 0 0 12 5a5 5 0 0 0-4-2H4a2 2 0 0 0-2 2v12a2 2 0 0 0 1.999 2H8a5 5 0 0 1 4 2 5 5 0 0 1 4-2z",
)
private val GalleryIcon = lucide(
    "Gallery",
    "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z",
    "M15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z",
    "M15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z",
    "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z",
)
private val PageIcon = lucide(
    "Page",
    "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z",
    "M14 2v5a1 1 0 0 0 1 1h5",
    "M10 9H8",
    "M16 13H8",
    "M16 17H8",
)

/** A command's icon: the account menu's for what that menu has too. */
@Composable
private fun SearchCommand.icon(): ImageVector = explore?.image() ?: when (id) {
    "view-map" -> MapLookIcon
    "view-blog" -> BlogIcon
    "view-gallery" -> GalleryIcon
    "new-map" -> Icons.Filled.Add
    "map-settings", "settings" -> Icons.Filled.Settings
    "profile" -> Icons.Filled.Person
    "plugins" -> Icons.Filled.Build
    "notifications" -> Icons.Filled.Notifications
    "about" -> Icons.Filled.Info
    "sign-out" -> Icons.AutoMirrored.Filled.ExitToApp
    "contact" -> Icons.Filled.Email
    else -> PageIcon
}

/**
 * The search, as the web's on a phone (`apps/web/src/components/layout/search.tsx`): a bar over
 * the top and what it finds under it, in the web's order: actions, pages, maps, people, pins and
 * places. A tap beside it closes it.
 */
@Composable
fun BoxScope.SearchPanel(
    search: SearchState,
    colors: MarkerColors,
    /** What is typed, or null to close the search. */
    onSearch: (String?) -> Unit,
    onCommand: (SearchCommand) -> Unit,
    onMap: (MapChoice) -> Unit,
    onPerson: (FoundPerson) -> Unit,
    onPin: (FoundPin) -> Unit,
    onPlace: (Place) -> Unit,
    /** Draws a person's picture; the panel itself loads nothing. */
    photo: @Composable (url: String, Modifier) -> Unit = { _, _ -> },
) {
    val density = LocalDensity.current.density
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null, onClickLabel = "Close search") { onSearch(null) },
    )
    Column(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().floating(RoundedCornerShape(50)).heightIn(min = 48.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onSearch(null) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search", tint = MaterialTheme.colorScheme.onSurface)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (search.query.isEmpty()) {
                    Text(
                        "Search, actions…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = search.query,
                    onValueChange = { onSearch(it) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Search" },
                )
            }
            if (search.query.isNotEmpty()) {
                IconButton(onClick = { onSearch("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxWidth().fillMaxHeight(0.6f).wrapContentHeight(Alignment.Top).floating(RoundedCornerShape(20.dp)),
        ) {
            search.status?.let { words ->
                item {
                    Text(
                        words,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                }
            }
            for ((heading, commands) in listOf("Actions" to search.commands.filter { !it.page }, "Pages" to search.commands.filter { it.page })) {
                if (commands.isEmpty()) continue
                item { SearchHeading(heading) }
                items(commands, key = { "command-${it.id}" }) { command ->
                    SheetRow(command.title, onClick = { onCommand(command) }) { Lead { Icon(command.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
                }
            }
            if (search.maps.isNotEmpty()) {
                item { SearchHeading("Maps") }
                items(search.maps, key = { "map-${it.id}" }) { map ->
                    SheetRow(map.name, onClick = { onMap(map) }) { Lead { Text(map.emoji, style = MaterialTheme.typography.titleMedium) } }
                }
            }
            if (search.people.isNotEmpty()) {
                item { SearchHeading("People") }
                items(search.people, key = { "person-${it.path}" }) { person ->
                    SheetRow(person.name, detail = person.handle, onClick = { onPerson(person) }) {
                        Lead {
                            // Stays in view when the address has no picture: Gravatar knows only some people.
                            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            person.avatar?.let { photo(it, Modifier.size(32.dp).clip(CircleShape)) }
                        }
                    }
                }
            }
            if (search.pins.isNotEmpty()) {
                item { SearchHeading("Pins") }
                items(search.pins, key = { "pin-${it.id}" }) { pin ->
                    SheetRow(pin.name, detail = pin.map, onClick = { onPin(pin) }) {
                        val face = remember(pin.look, colors, density) { markerBitmap(pin.look, colors, density).asImageBitmap() }
                        Image(face, contentDescription = null, modifier = Modifier.requiredSize(MARKER_IMAGE_SIDE.dp).size(40.dp))
                    }
                }
            }
            if (search.places.isNotEmpty()) {
                item { SearchHeading("Places") }
                items(search.places) { place ->
                    SheetRow(place.name, detail = place.detail, onClick = { onPlace(place) }) {
                        Lead { Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

/** What stands in front of a row, as wide as a pin's marker, so that the names line up. */
@Composable
private fun Lead(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.size(MARKER_IMAGE_SIDE.dp, 40.dp), contentAlignment = Alignment.Center, content = content)
}

@Composable
private fun SearchHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
    )
}

/**
 * A place picked from the search, in a card over the top where the search was, as the web's
 * panel for it: its name, where it is, and for people who may change the map a button that
 * puts a pin there.
 */
@Composable
fun BoxScope.FoundPlaceCard(place: Place, onClose: () -> Unit, onAddPin: (() -> Unit)?, adding: Boolean = false, problem: String? = null) {
    Column(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp).floating(RoundedCornerShape(20.dp)).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                place.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close place", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        place.detail?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
        }
        problem?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp, end = 12.dp))
        }
        if (onAddPin != null) {
            FormButton(onClick = onAddPin, enabled = !adding, modifier = Modifier.padding(top = 12.dp, end = 12.dp)) {
                Text(if (adding) "Adding…" else "Add pin")
            }
        }
    }
}
