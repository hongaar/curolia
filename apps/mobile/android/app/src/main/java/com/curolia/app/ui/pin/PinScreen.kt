package com.curolia.app.ui.pin

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.curolia.app.ui.map.TagChip
import com.curolia.app.ui.map.pinDates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LOG_TAG = "CuroliaPin"

sealed interface PinState {
    data object Loading : PinState
    data object Failed : PinState
    data class Loaded(val pin: PinDetail) : PinState
}

/** The pin's page with its data. */
@Composable
fun PinRoute(
    id: String,
    /** The address of the web screen that changes this pin, or null when the person may not. */
    editPath: String?,
    source: PinSource,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
) {
    var state by remember(id) { mutableStateOf<PinState>(PinState.Loading) }
    var attempt by remember(id) { mutableIntStateOf(0) }
    val context = LocalContext.current

    LaunchedEffect(id, attempt) {
        state = PinState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { source.pin(id)?.let(PinState::Loaded) ?: PinState.Failed }.getOrDefault(PinState.Failed)
        }
    }

    PinScreen(
        state = state,
        onBack = onBack,
        onEdit = editPath?.let { path -> { onNavigate(path) } },
        onRetry = { attempt++ },
        onLink = { address ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
        },
        photo = { photo, modifier ->
            AsyncImage(
                model = photo.url,
                contentDescription = "Photo",
                contentScale = ContentScale.Crop,
                modifier = modifier,
                // The Android check reads these lines to see that a photo arrived.
                onSuccess = { Log.i(LOG_TAG, "Photo shown") },
                onError = { Log.w(LOG_TAG, "Photo not shown: ${it.result.throwable.message}") },
            )
        },
    )
}

/** Android's version of `apps/web/src/pages/pin-detail-page.tsx`. */
@Composable
fun PinScreen(
    state: PinState,
    onBack: () -> Unit,
    /** Null when the person may not change the pin. */
    onEdit: (() -> Unit)?,
    onRetry: () -> Unit,
    onLink: (String) -> Unit,
    /** Draws a photo; the screen itself loads nothing. */
    photo: @Composable (PinPhoto, Modifier) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Spacer(Modifier.weight(1f))
            if (onEdit != null && state is PinState.Loaded) {
                TextButton(onClick = onEdit) { Text("Edit") }
            }
        }
        when (state) {
            PinState.Loading -> Message("Loading…")
            PinState.Failed -> Column {
                Message("This pin could not be loaded.")
                TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Try again") }
            }
            is PinState.Loaded -> PinBody(state.pin, onLink, photo)
        }
    }
}

@Composable
private fun PinBody(pin: PinDetail, onLink: (String) -> Unit, photo: @Composable (PinPhoto, Modifier) -> Unit) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                pin.name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            for (line in listOfNotNull(pinDates(pin.date, pin.endDate), pin.place)) {
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (pin.tags.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (tag in pin.tags) TagChip(tag)
            }
        }
        if (pin.description != null) MarkdownText(pin.description, onLink)
        if (pin.photos.isNotEmpty()) PhotoGrid(pin.photos, photo)
    }
}

private const val PHOTOS_IN_A_ROW = 3

/** The first photo large, in its own shape, and the others as squares, three in a row. */
@Composable
private fun PhotoGrid(photos: List<PinPhoto>, photo: @Composable (PinPhoto, Modifier) -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val waiting = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val first = photos.first()
        photo(
            first,
            // A very tall photo would push everything else off the screen.
            Modifier.fillMaxWidth().aspectRatio(first.shape.coerceIn(0.8f, 2.2f)).clip(shape).background(waiting),
        )
        for (row in photos.drop(1).chunked(PHOTOS_IN_A_ROW)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (item in row) photo(item, Modifier.weight(1f).aspectRatio(1f).clip(shape).background(waiting))
                repeat(PHOTOS_IN_A_ROW - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}
