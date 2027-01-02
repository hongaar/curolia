package com.curolia.app.ui.mapsettings

import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** @param status Where the import stands; null until it is known. */
data class PolarstepsState(
    val status: PolarstepsStatus? = null,
    val failed: Boolean = false,
    /** Whether the person asked for the import's fields. */
    val open: Boolean = false,
    val link: String = "",
    val selected: Set<String> = emptySet(),
    val adding: Boolean = false,
    val starting: Boolean = false,
    val notice: String? = null,
    val problem: String? = null,
) {
    /** The trips an import would take now. */
    val chosen get() = status?.trips.orEmpty().filter { it.id in selected && it.id !in status?.imported.orEmpty() }
    val canAdd get() = !adding && isPolarstepsLink(link)
    val canImport get() = chosen.isNotEmpty() && !adding && !starting && status?.running == false
}

/** The import of trips from Polarsteps with its data. */
@Composable
fun PolarstepsRoute(
    mapId: String,
    source: PolarstepsSource,
    /** Called when an import has added pins to the map. */
    onImported: () -> Unit,
) {
    var state by remember(mapId) { mutableStateOf(PolarstepsState()) }
    var attempt by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(mapId, attempt) {
        val status = withContext(Dispatchers.IO) { runCatching { source.status(mapId) }.getOrNull() }
        state = state.copy(
            status = status,
            failed = status == null,
            selected = status?.trips.orEmpty().map { it.id }.toSet() - status?.imported.orEmpty(),
        )
    }

    val running = state.status?.job?.takeIf { it.stage == ImportStage.Running }?.id
    LaunchedEffect(mapId, running) {
        // Asks how far the import is until it has ended; one failed question does not matter.
        while (running != null && state.status?.running == true) {
            delay(POLL_MILLIS)
            val status = withContext(Dispatchers.IO) { runCatching { source.status(mapId) }.getOrNull() } ?: continue
            state = when (status.job?.stage) {
                ImportStage.Done -> state.copy(
                    status = status,
                    selected = state.selected - status.imported,
                    notice = "Import complete: ${(status.job.summary ?: status.last)?.let(::summaryText) ?: "done"}",
                )
                // What went wrong can be Polarsteps' own words, which are not for people here.
                ImportStage.Failed ->
                    state.copy(status = status, problem = "The import failed. Check that the share link still opens, and try again.")
                else -> state.copy(status = status)
            }
            if (!status.running) {
                Log.i("CuroliaMapSettings", "Polarsteps import ended: ${status.job?.stage}")
                // A failed import can have added some pins as well.
                onImported()
            }
        }
    }

    PolarstepsSection(
        state = state,
        onOpen = { state = state.copy(open = true) },
        onLink = { state = state.copy(link = it, problem = null) },
        onAdd = {
            if (state.canAdd) {
                val link = state.link
                state = state.copy(adding = true, notice = null, problem = null)
                scope.launch {
                    val trip = withContext(Dispatchers.IO) { runCatching { source.addTrip(link) }.getOrNull() }
                    state = if (trip == null) {
                        state.copy(adding = false, problem = "Could not load the Polarsteps trip. Check that the link opens.")
                    } else {
                        val status = state.status ?: PolarstepsStatus()
                        state.copy(
                            status = status.copy(trips = listOf(trip) + status.trips.filter { it.id != trip.id }),
                            link = "",
                            selected = state.selected + trip.id,
                            adding = false,
                            notice = "Trip added",
                        )
                    }
                }
            }
        },
        onSelect = { id, on -> state = state.copy(selected = if (on) state.selected + id else state.selected - id) },
        onImport = {
            if (state.canImport) {
                val trips = state.chosen
                state = state.copy(starting = true, notice = null, problem = null)
                scope.launch {
                    val job = withContext(Dispatchers.IO) { runCatching { source.startImport(mapId, trips) }.getOrNull() }
                    state = if (job == null) {
                        state.copy(starting = false, problem = "The import could not be started. Try again.")
                    } else {
                        state.copy(starting = false, status = state.status?.copy(job = job))
                    }
                }
            }
        },
        onRetry = { attempt++ },
    )
}

/** Android's version of the Polarsteps plugin's import wizard, as one form without steps. */
@Composable
fun PolarstepsSection(
    state: PolarstepsState,
    onOpen: () -> Unit,
    onLink: (String) -> Unit,
    onAdd: () -> Unit,
    onSelect: (trip: String, Boolean) -> Unit,
    onImport: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val status = state.status
        if (status == null) {
            Hint(if (state.failed) "The imports could not be loaded." else "Loading…")
            if (state.failed) TextButton(onClick = onRetry) { Text("Try again") }
            return@Column
        }
        if (status.running) {
            ImportProgress(status.job!!, "Downloading photos may take a few minutes for large trips. It goes on when you leave this screen.")
        } else {
            Hint(polarstepsStatusLine(status))
        }
        if (!state.open && !status.running) {
            FormOutlinedButton(onClick = onOpen) {
                Text(if (status.imported.isEmpty()) "Import from Polarsteps" else "Import more trips")
            }
        } else if (!status.running) {
            FormField(
                value = state.link,
                onValueChange = onLink,
                label = { Text("Trip share link") },
                placeholder = { Text("https://www.polarsteps.com/…") },
                supportingText = { Text("In Polarsteps, open your trip, tap Share and copy the link.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                modifier = Modifier.fillMaxWidth(),
            )
            FormOutlinedButton(onClick = onAdd, enabled = state.canAdd) { Text(if (state.adding) "Adding…" else "Add trip") }
            if (status.trips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FieldName("Trips to import")
                    for (trip in status.trips) {
                        val there = trip.id in status.imported
                        ImportRow(
                            label = tripLabel(trip),
                            hint = if (there) "Already on this map" else null,
                            checked = there || trip.id in state.selected,
                            enabled = !there && !state.starting,
                        ) { onSelect(trip.id, it) }
                    }
                }
                Hint("Each step becomes a pin with the trip's name as its tag. Photos are stored in Curolia.")
            }
        }
        state.problem?.let { Problem(it) }
        state.notice?.let { Notice(it) }
        if (state.open && !status.running && status.trips.isNotEmpty()) {
            FormButton(onClick = onImport, enabled = state.canImport) {
                Text(
                    when {
                        state.starting -> "Starting…"
                        state.chosen.isEmpty() -> "Import to map"
                        else -> "Import ${count(state.chosen.size, "trip")}"
                    },
                )
            }
        }
    }
}

/** How far an import is. */
@Composable
internal fun ImportProgress(job: ImportJob, hint: String, counted: Boolean = true) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(job.phase ?: "Importing…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        // Empty until the number of steps is known, as on the web.
        LinearProgressIndicator(
            progress = { if (job.total > 0) job.processed / job.total.toFloat() else 0f },
            modifier = Modifier.fillMaxWidth(),
        )
        if (counted && job.total > 0) Hint("${job.processed} of ${job.total}")
        Hint(hint)
    }
}

/** Something that can be imported, with a box to choose it. */
@Composable
internal fun ImportRow(label: String, hint: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            if (hint != null) Hint(hint)
        }
    }
}

private const val POLL_MILLIS = 2_000L
