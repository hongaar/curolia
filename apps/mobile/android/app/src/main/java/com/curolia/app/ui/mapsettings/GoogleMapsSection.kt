package com.curolia.app.ui.mapsettings

import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** @param status Where the import stands; null until it is known. */
data class GoogleMapsState(
    val status: GoogleMapsStatus? = null,
    val failed: Boolean = false,
    /** Whether the person asked for the import's fields. */
    val open: Boolean = false,
    /** The downloaded lists; null until they are read. */
    val lists: List<GoogleList>? = null,
    val listsFailed: Boolean = false,
    val selected: Set<String> = emptySet(),
    val starting: Boolean = false,
    val notice: String? = null,
    val problem: String? = null,
) {
    /** The lists an import would take now. */
    val chosen get() = lists.orEmpty().filter { it.id in selected && it.id !in status?.imported.orEmpty() }
    val canImport get() = chosen.isNotEmpty() && !starting && status?.importing == false && !status.downloading
}

/** The import of saved lists from Google Maps with its data. */
@Composable
fun GoogleMapsRoute(
    mapId: String,
    source: GoogleMapsSource,
    /** Called when an import has added pins to the map. */
    onImported: () -> Unit,
) {
    var state by remember(mapId) { mutableStateOf(GoogleMapsState()) }
    var attempt by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    suspend fun status() = withContext(Dispatchers.IO) { runCatching { source.status(mapId) }.getOrNull() }

    LaunchedEffect(mapId, attempt) {
        val status = status()
        state = state.copy(status = status, failed = status == null, listsFailed = false)
    }

    val working = state.status?.run { importing || downloading } == true
    LaunchedEffect(mapId, working) {
        // Asks how far the work is until it has ended; one failed question does not matter.
        while (state.status?.run { importing || downloading } == true) {
            delay(GOOGLE_POLL_MILLIS)
            val before = state.status ?: break
            val now = status() ?: continue
            val imported = before.importing && !now.importing
            state = state.copy(status = now)
            if (before.downloading && !now.downloading) {
                Log.i("CuroliaMapSettings", "Google Maps download ended: ${now.download?.stage}")
                // The lists that were read before the download are old.
                state = state.copy(lists = null, listsFailed = false, open = true)
            }
            if (imported) {
                Log.i("CuroliaMapSettings", "Google Maps import ended: ${now.job?.stage}")
                state = if (now.job?.stage == ImportStage.Done) {
                    state.copy(
                        selected = state.selected - now.imported,
                        notice = "Import complete: ${now.job.summary?.let(::summaryText) ?: "done"}",
                    )
                } else {
                    state.copy(problem = "The import failed. Try again.")
                }
                // A failed import can have added some pins as well.
                onImported()
            }
        }
    }

    val wantsLists = state.open && state.lists == null && !state.listsFailed && state.status?.run { linked && downloaded && !downloading } == true
    LaunchedEffect(mapId, wantsLists, attempt) {
        if (!wantsLists) return@LaunchedEffect
        val lists = withContext(Dispatchers.IO) { runCatching { source.lists() }.getOrNull() }
        state = state.copy(lists = lists, listsFailed = lists == null)
    }

    /** Starts a download, or an import, of which [work] gives the job; the effect above then follows it. */
    fun start(problem: String, work: () -> ImportJob?) {
        if (state.starting) return
        state = state.copy(starting = true, notice = null, problem = null)
        scope.launch {
            val started = withContext(Dispatchers.IO) { runCatching(work) }
            val job = started.getOrNull()
            val status = if (started.isSuccess && job == null) status() else state.status?.copy(job = job ?: state.status?.job)
            state = state.copy(
                starting = false,
                status = status ?: state.status,
                problem = if (started.isSuccess) null else problem,
            )
        }
    }

    GoogleMapsSection(
        state = state,
        onOpen = { state = state.copy(open = true) },
        onDownload = {
            start("The download could not be started. Try again, or link Google Maps again under Plugins.") {
                source.startDownload()
                null
            }
        },
        onSelect = { id, on -> state = state.copy(selected = if (on) state.selected + id else state.selected - id) },
        onImport = {
            val lists = state.chosen
            if (state.canImport) start("The import could not be started. Try again.") { source.startImport(mapId, lists) }
        },
        onRetry = { attempt++ },
    )
}

/** Android's version of the Google Maps plugin's import wizard, as one form without steps. */
@Composable
fun GoogleMapsSection(
    state: GoogleMapsState,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onSelect: (list: String, Boolean) -> Unit,
    onImport: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val status = state.status
        val leave = "It goes on when you leave this screen."
        when {
            status == null -> {
                Hint(if (state.failed) "The imports could not be loaded." else "Loading…")
                if (state.failed) TextButton(onClick = onRetry) { Text("Try again") }
            }
            status.importing -> ImportProgress(status.job!!, "Each list becomes a tag on its pins. $leave")
            status.downloading -> {
                val download = status.download!!
                ImportProgress(
                    ImportJob("", ImportStage.Running, download.phase ?: "Starting the download from Google…", download.percent, 100),
                    "Google puts your data together, which usually takes a few minutes. $leave",
                    counted = false,
                )
            }
            else -> {
                Hint(googleMapsStatusLine(status))
                if (status.linked && !state.open) FormOutlinedButton(onClick = onOpen) { Text(openLabel(status)) }
                if (status.linked && state.open) GoogleMapsForm(state, status, onDownload, onSelect, onRetry)
            }
        }
        state.problem?.let { Problem(it) }
        state.notice?.let { Notice(it) }
        if (state.open && status?.run { linked && !importing && !downloading } == true && state.lists != null) {
            val places = state.chosen.sumOf { it.places }
            FormButton(onClick = onImport, enabled = state.canImport) {
                Text(
                    when {
                        state.starting -> "Starting…"
                        state.chosen.isEmpty() -> "Add to map"
                        else -> "Add ${count(state.chosen.size, "list")} (${count(places, "place")})"
                    },
                )
            }
        }
    }
}

private fun openLabel(status: GoogleMapsStatus) = when {
    status.download?.stage == ImportStage.Failed -> "Try the download again"
    status.imported.isNotEmpty() -> "Import more lists"
    status.downloaded -> "Choose lists to import"
    else -> "Import from Google Maps"
}

@Composable
private fun GoogleMapsForm(
    state: GoogleMapsState,
    status: GoogleMapsStatus,
    onDownload: () -> Unit,
    onSelect: (list: String, Boolean) -> Unit,
    onRetry: () -> Unit,
) {
    if (!status.downloaded || status.download?.stage == ImportStage.Failed) {
        Hint(
            "Curolia copies places from your Google Maps saved lists and My Maps into pins on this map. Download your Google " +
                "data once, then import one or more lists to any map.",
        )
        FormOutlinedButton(onClick = onDownload, enabled = !state.starting) { Text(if (state.starting) "Starting…" else "Start download") }
    }
    if (!status.downloaded) return
    val lists = state.lists
    if (lists == null) {
        Hint(if (state.listsFailed) "Your lists could not be loaded." else "Loading your lists…")
        if (state.listsFailed) TextButton(onClick = onRetry) { Text("Try again") }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldName("Your Google Maps lists")
        for (list in lists) {
            val there = list.id in status.imported
            ImportRow(
                label = "${list.name} · ${count(list.places, "place")}",
                hint = if (there) "Already on this map" else list.kind.hint,
                checked = there || list.id in state.selected,
                enabled = !there && !state.starting,
            ) { onSelect(list.id, it) }
        }
    }
    Hint("Each list becomes a tag. Places that are on the map already get the tag instead of a second pin.")
    if (status.once) Hint("Google granted access for one download. To download again later, link Google Maps again under Plugins.")
}

private const val GOOGLE_POLL_MILLIS = 2_000L
