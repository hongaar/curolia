package com.curolia.app.ui.pin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.map.TagChip
import com.curolia.app.ui.map.pinDates

/** The cover is this much wider than high, on the page and on the sheet. */
private const val COVER_SHAPE = 1.9f

/** The room left and right of everything but the cover. */
private val SIDE = 20.dp

/**
 * A pin's details as the pin's page and the map's sheet both show them (`PinDetailBody` on the
 * web): the cover photo edge to edge with only the number of photos on it, the title with
 * previous and next beside it, the trip, the place as a badge, the day as a muted line above the
 * text, the tags below the text, then the other photos, the links and who made the pin.
 * The buttons float on the cover, or stand in a row above the title when the pin has no photo.
 * It does not scroll by itself.
 */
@Composable
internal fun PinDetails(
    pin: PinDetail,
    /** The page's way back; the sheet has none. */
    onBack: (() -> Unit)?,
    /** The sheet's close button; the page has none. */
    onClose: (() -> Unit)?,
    /** Null when the person may not change the pin. */
    onEdit: (() -> Unit)?,
    /** Opens another pin of the map, by its slug. */
    onPin: (String) -> Unit,
    onLink: (String) -> Unit,
    /** Draws a photo, whole or cut to fill its place. */
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    /** A tapped photo, by its place in the pin's photos. */
    onPhoto: (Int) -> Unit,
    /** The color behind the details, which the trip's dots are cut out of. */
    ground: Color = MaterialTheme.colorScheme.background,
    /** A tapped reaction, by its emoji; null where reactions cannot be changed. */
    onReact: ((String) -> Unit)? = null,
    /** Writes a comment; null where the pin is only read, as on the map's sheet. */
    onComment: ((String) -> Unit)? = null,
    /** Removes a comment, by its id. */
    onRemoveComment: ((String) -> Unit)? = null,
    /** Whether the details start at the screen's top edge, so the buttons keep clear of the status bar. */
    underStatusBar: Boolean = false,
) {
    val top = if (underStatusBar) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier
    val cover = pin.cover
    Column {
        if (cover != null) {
            Box(Modifier.fillMaxWidth().aspectRatio(COVER_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant)) {
                photo(
                    cover,
                    Modifier.matchParentSize().clickable(onClickLabel = "Open photo") { onPhoto(pin.photos.indexOf(cover)) },
                    false,
                )
                Row(top.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onBack != null) FloatingButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
                    Spacer(Modifier.weight(1f))
                    if (onEdit != null) FloatingEdit(onEdit)
                    if (onClose != null) FloatingButton(Icons.Filled.Close, "Close", onClose)
                }
                if (pin.photos.size > 1) {
                    Text(
                        "${pin.photos.size} photos",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        } else {
            Row(
                top.fillMaxWidth().padding(start = if (onBack != null) 8.dp else SIDE, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) PlainButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
                Spacer(Modifier.weight(1f))
                if (onEdit != null) {
                    // Plain, so that it does not crowd previous and next just below it.
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(role = Role.Button, onClick = onEdit)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(18.dp))
                        Text("Edit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
                if (onClose != null) PlainButton(Icons.Filled.Close, "Close", onClose)
            }
        }
        Column(
            Modifier.padding(horizontal = SIDE).padding(top = if (cover != null) 16.dp else 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    pin.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (pin.trip != null) {
                    NeighborButton(pin.trip.previous, "Previous pin", Icons.AutoMirrored.Filled.KeyboardArrowLeft, onPin)
                    NeighborButton(pin.trip.next, "Next pin", Icons.AutoMirrored.Filled.KeyboardArrowRight, onPin)
                }
            }
            if (pin.trip != null) TripTimeline(pin.trip.stops, pin.trip.number - 1, onPin, ground = ground)
            if (pin.place != null || pin.weather != null) {
                // Place and weather side by side; a long place gives way to the weather.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pin.place != null) {
                        Badge(pin.place, Modifier.weight(1f, fill = false)) {
                            Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (pin.weather != null) {
                        Badge(pin.weather.temperature, Modifier.semantics { contentDescription = "${pin.weather.label}, ${pin.weather.temperature}" }) {
                            Text(pin.weather.emoji, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            val dates = pinDates(pin.date, pin.endDate)
            if (dates != null || pin.description != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (dates != null) {
                        Text(dates, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (pin.description != null) MarkdownText(pin.description, onLink)
                }
            }
            if (pin.tags.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (tag in pin.tags) TagChip(tag)
                }
            }
            val others = pin.photos.filter { it.id != cover?.id }
            if (others.isNotEmpty()) OtherPhotos(others, photo) { onPhoto(pin.photos.indexOf(it)) }
            if (pin.links.isNotEmpty()) LinkList(pin.links, onLink, photo)
            if (pin.music != null) MusicCard(pin.music, onLink, photo)
            if (pin.article != null) ArticleCard(pin.article, onLink, photo)
            if (pin.route != null) RouteCard(pin.route)
            if (pin.reactions != null && (pin.reactions.canReact || pin.reactions.shown.isNotEmpty())) {
                ReactionBar(pin.reactions, onReact)
            }
            if (pin.comments != null && (pin.comments.shown.isNotEmpty() || (onComment != null && pin.comments.canComment))) {
                CommentList(pin.comments, onComment, onRemoveComment)
            }
            if (pin.footer != null) {
                Text(pin.footer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A fact about the pin in a rounded shape, with a small picture in front. */
@Composable
private fun Badge(text: String, modifier: Modifier = Modifier, picture: @Composable () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        picture()
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A round button that floats on the cover photo. */
@Composable
private fun FloatingButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun FloatingEdit(onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        Text("Edit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** A button without a shape of its own, for the row above the title of a pin without a photo. */
@Composable
private fun PlainButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(22.dp))
    }
}

/** Previous or next beside the title; faded at either end of the trip. */
@Composable
private fun NeighborButton(stop: TripStop?, label: String, icon: ImageVector, onPin: (String) -> Unit) {
    val shape = CircleShape
    Box(
        Modifier
            .size(36.dp)
            .alpha(if (stop == null) 0.4f else 1f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(enabled = stop != null, role = Role.Button) { stop?.let { onPin(it.slug) } },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            // Named after where it leads, so that it can be told which pin comes next.
            contentDescription = if (stop == null) label else "$label: ${stop.name}",
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** The photos after the cover: two in the first row, then three in each. */
@Composable
private fun OtherPhotos(
    photos: List<PinPhoto>,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    onPhoto: (PinPhoto) -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val waiting = MaterialTheme.colorScheme.surfaceVariant
    val rows = listOf(photos.take(2)) + photos.drop(2).chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((index, row) in rows.withIndex()) {
            val inRow = if (index == 0) 2 else 3
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (item in row) {
                    photo(
                        item,
                        Modifier
                            .weight(1f)
                            .aspectRatio(if (index == 0) 4f / 3f else 1f)
                            .clip(shape)
                            .background(waiting)
                            .clickable(onClickLabel = "Open photo") { onPhoto(item) },
                        false,
                    )
                }
                repeat(inRow - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** The pin's links: name, site and, when the page gave one, a short description. */
@Composable
private fun LinkList(links: List<PinLink>, onLink: (String) -> Unit, photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    ) {
        for ((index, link) in links.withIndex()) {
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Open link") { onLink(link.url) }.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // The linked page's own picture, as the web shows it beside the text.
                link.picture?.let { picture ->
                    photo(
                        picture,
                        Modifier.size(LINK_PICTURE_SIZE).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                        false,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        link.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(link.domain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    if (link.description != null) {
                        Text(
                            link.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The side of a link's picture, as on the web. */
private val LINK_PICTURE_SIZE = 80.dp
