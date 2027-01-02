package com.curolia.app.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormOutlinedButton
import kotlin.math.roundToInt

/*
 * Explore on the native map, with the words of the web's `explore-categories.tsx`,
 * `explore-panel-card.tsx` and `explore-detail-side-sheet.tsx`, so change them together.
 */

/** Part of the screen's height the open category's card takes at most. */
internal const val EXPLORE_PANEL_PART = 0.46f

@Composable
internal fun ExploreCategory.image(): ImageVector = remember(id) { lucide(label, *icon.toTypedArray()) }

/**
 * The chips under the top bar: the first few as icons, as on the web's phone map, and "more" for
 * all of them with their names.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExploreChips(model: ExploreModel, modifier: Modifier = Modifier) {
    val categories = model.setup.categories
    if (categories.isEmpty()) return
    if (model.expanded) {
        FlowRow(
            modifier.semantics { contentDescription = "Explore categories" },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (category in categories) {
                Chip(category.image(), category.label, on = category.id == model.active, showName = true) { model.toggle(category.id) }
            }
            Chip(Icons.Filled.Close, "Fewer categories", on = false) { model.expanded = false }
        }
    } else {
        Row(modifier.semantics { contentDescription = "Explore categories" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The category that is on stays in view, also when it is not one of the first.
            val first = categories.take(model.setup.teaser)
            val shown = if (model.category == null || model.category in first) first else first.dropLast(1) + model.category!!
            for (category in shown) {
                Chip(category.image(), category.label, on = category.id == model.active) { model.toggle(category.id) }
            }
            if (categories.size > shown.size) Chip(EllipsisIcon, "More categories", on = false) { model.expanded = true }
        }
    }
}

@Composable
private fun Chip(icon: ImageVector, name: String, on: Boolean, showName: Boolean = false, onClick: () -> Unit) {
    val ink = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val shape = CircleShape
    val face = if (on) Modifier.shadow(6.dp, shape).clip(shape).background(MaterialTheme.colorScheme.primary) else Modifier.floating(shape)
    Row(
        face
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = on }
            .heightIn(min = EXPLORE_CHIP)
            .then(if (showName) Modifier.padding(start = 12.dp, end = 14.dp) else Modifier.size(EXPLORE_CHIP)),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = if (showName) null else name, tint = ink, modifier = Modifier.size(18.dp))
        if (showName) Text(name, style = MaterialTheme.typography.labelLarge, color = ink)
    }
}

internal val EXPLORE_CHIP = 36.dp

/**
 * The card of the category that is on: its filters and its results for the part of the world the
 * map shows. It stands above the view switch and leaves the map free to move.
 */
@Composable
internal fun BoxScope.ExplorePanel(
    model: ExploreModel,
    category: ExploreCategory,
    /** How tall the card may get, and what to leave free below it. */
    most: Dp,
    below: Dp,
    onEntry: (ExploreEntry) -> Unit,
) {
    val entries = model.entries.filter { it.categoryId == category.id }
    val values = model.values(category)
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 12.dp, end = 12.dp, bottom = below)
            .fillMaxWidth()
            .heightIn(max = most)
            .floating(shape),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(category.image(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(
                category.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(start = 10.dp),
            )
            IconButton(onClick = { model.toggle(category.id) }) {
                Icon(Icons.Filled.Close, contentDescription = "Close ${category.label}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        for (filter in category.filters) {
            when (filter) {
                is ExploreFilter.Choice -> Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(filter.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for ((id, name) in filter.options) {
                        FilterChoice(name, on = values[filter.id] == id) { model.set(category, filter.id, id) }
                    }
                }
                is ExploreFilter.Distance -> {
                    val meters = (values[filter.id] as? Number)?.toDouble() ?: filter.default
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text(
                            "${filter.label}: ${exploreDistance(meters)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = meters.toFloat(),
                            onValueChange = { model.set(category, filter.id, ((it / filter.step).roundToInt() * filter.step)) },
                            valueRange = filter.min.toFloat()..filter.max.toFloat(),
                            modifier = Modifier.semantics { contentDescription = filter.label },
                        )
                    }
                }
            }
        }
        if (category.routes) {
            FormOutlinedButton(
                onClick = { model.asked++ },
                enabled = !model.fetching && model.view != null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
            ) { Text(if (model.fetching) "Generating…" else "Generate routes") }
        }
        if (entries.isEmpty()) {
            Text(
                if (model.fetching) "Loading…" else "No matches for this area.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        } else {
            LazyColumn(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onEntry(entry) }.heightIn(min = 44.dp).padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (entry.subtitle != null) {
                                Text(
                                    entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (entry.distanceMeters != null) {
                            Text(exploreDistance(entry.distanceMeters), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChoice(name: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        name,
        style = MaterialTheme.typography.labelLarge,
        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(shape)
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = on }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** The details of one result, in a sheet over the lower part. A tap beside it closes it. */
@Composable
internal fun BoxScope.ExploreDetail(
    entry: ExploreEntry,
    /** Whether the person may add pins to the map. */
    canSave: Boolean,
    saving: Boolean,
    problem: String?,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Close", onClick = onClose))
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .wrapContentHeight(Alignment.Bottom)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            // So that a tap on the sheet itself does not close it.
            .clickable(interactionSource = null, indication = null, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(entry.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            if (entry.subtitle != null) Text(entry.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val facts = exploreFacts(entry)
        if (facts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                for ((name, value) in facts) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (entry.shared) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("From the world map", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "This place is part of Curolia's shared dataset and updates as more travelers explore it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (problem != null) Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canSave) FormButton(onClick = onSave, enabled = !saving) { Text(if (saving) "Saving…" else "Save pin") }
            FormOutlinedButton(onClick = onClose) { Text("Close") }
        }
    }
}
