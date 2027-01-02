package com.curolia.app.ui.mapsettings

import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.map.SlidingSheet
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import android.content.Context
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.curolia.app.data.RefusedException
import com.curolia.app.ui.edit.PickedPhoto
import com.curolia.app.ui.edit.fitPicture
import com.curolia.app.ui.edit.readPicked
import com.curolia.app.ui.map.ListSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** @param cover Null until it is known. */
data class MapCoverState(
    val cover: MapCover? = null,
    val working: Boolean = false,
    val notice: String? = null,
    val problem: String? = null,
)

/** The pin photos to choose a cover from. */
sealed interface CoverPhotos {
    data object Loading : CoverPhotos

    data object Failed : CoverPhotos

    data class Ready(val photos: List<CoverPhoto>) : CoverPhotos
}

/** The work behind a map's cover, which is saved at once, apart from the form. */
class MapCoverWork(
    private val mapId: String,
    private val source: MapCoverSource,
    private val scope: CoroutineScope,
    private val context: Context,
    private val onChanged: () -> Unit,
) {
    var state by mutableStateOf(MapCoverState())
        private set

    /** Null while the person is not choosing from the pin photos. */
    var photos by mutableStateOf<CoverPhotos?>(null)
        private set

    suspend fun load() {
        val read = withContext(Dispatchers.IO) { runCatching { source.cover(mapId) }.getOrNull() }
        state = if (read != null) MapCoverState(read) else MapCoverState(problem = "The cover photo could not be loaded.")
    }

    fun choose() {
        photos = CoverPhotos.Loading
        scope.launch {
            val read = withContext(Dispatchers.IO) { runCatching { source.photos(mapId) } }
            // Closed meanwhile.
            if (photos != null) photos = read.fold({ CoverPhotos.Ready(it) }, { CoverPhotos.Failed })
        }
    }

    fun stopChoosing() {
        photos = null
    }

    fun upload(read: () -> PickedPhoto?) = change("Cover photo updated", "Could not upload the cover.") { setFrom(read(), null) }

    fun use(photo: CoverPhoto) {
        photos = null
        if (photo.id == state.cover?.photoId) return
        change("Cover photo updated", "Could not use this photo as the cover.") { setFrom(source.read(photo), photo.id) }
    }

    fun remove() {
        val cover = state.cover ?: return
        change("Cover photo removed", "Could not remove the cover.") {
            source.remove(mapId, cover)
            MapCover()
        }
    }

    private suspend fun setFrom(picture: PickedPhoto?, photoId: String?): MapCover {
        val fitting = picture?.let { fitPicture(context, it, MAX_COVER_SIDE) } ?: throw RefusedException("The photo cannot be read.")
        return source.set(mapId, fitting, photoId)
    }

    private fun change(done: String, failed: String, work: suspend () -> MapCover) {
        if (state.working) return
        state = state.copy(working = true, notice = null, problem = null)
        scope.launch {
            state = withContext(Dispatchers.IO) { runCatching { work() } }.fold(
                onSuccess = {
                    Log.i("CuroliaMapSettings", done)
                    onChanged()
                    MapCoverState(it, notice = done)
                },
                onFailure = {
                    Log.w("CuroliaMapSettings", failed, it)
                    state.copy(working = false, problem = (it as? RefusedException)?.message ?: failed)
                },
            )
        }
    }
}

@Composable
fun rememberMapCoverWork(mapId: String, source: MapCoverSource, onChanged: () -> Unit): MapCoverWork {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val work = remember(mapId) { MapCoverWork(mapId, source, scope, context, onChanged) }
    LaunchedEffect(work) { work.load() }
    return work
}

/** The cover with its buttons, and Android's own photo picker behind "Upload cover". */
@Composable
fun MapCoverSection(work: MapCoverWork, icon: String, enabled: Boolean) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) work.upload { readPicked(context, uri) }
    }
    MapCoverField(
        state = work.state,
        icon = icon,
        enabled = enabled,
        onUpload = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onChoose = work::choose,
        onRemove = work::remove,
        photo = { url, modifier -> StoredPicture(url, modifier) },
    )
}

/** The pin photos to choose from, over the settings while the person is choosing. */
@Composable
fun BoxScope.MapCoverChooser(work: MapCoverWork) {
    BackHandler(enabled = work.photos != null, onBack = work::stopChoosing)
    SlidingSheet(work.photos) { photos ->
        CoverPhotosSheet(
            photos = photos,
            chosen = work.state.cover?.photoId,
            onPick = work::use,
            onClose = work::stopChoosing,
            photo = { url, modifier -> StoredPicture(url, modifier) },
        )
    }
}

@Composable
internal fun StoredPicture(url: String, modifier: Modifier) {
    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapCoverField(
    state: MapCoverState,
    icon: String,
    enabled: Boolean,
    onUpload: () -> Unit,
    onChoose: () -> Unit,
    onRemove: () -> Unit,
    /** Draws a picture; the field itself loads nothing. */
    photo: @Composable (url: String, Modifier) -> Unit,
) {
    val open = enabled && !state.working && state.cover != null
    val url = state.cover?.url
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Cover photo")
        Box(
            Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (url != null) {
                photo(url, Modifier.fillMaxSize().semantics { contentDescription = "The map's cover photo" })
            } else if (state.cover != null) {
                Text(icon.ifBlank { DEFAULT_MAP_ICON }, style = MaterialTheme.typography.displaySmall)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormOutlinedButton(onClick = onUpload, enabled = open) { Text(if (state.working) "Working…" else "Upload cover") }
            FormOutlinedButton(onClick = onChoose, enabled = open) { Text("Choose from pin photos") }
            TextButton(onClick = onRemove, enabled = open && url != null) { Text("Remove cover") }
        }
        state.problem?.let { Problem(it) }
        state.notice?.let { Notice(it) }
        Hint("Optional. Shown on your public profile map card.")
    }
}

/** Three photos in a row; the one that is the cover now is marked. */
@Composable
fun BoxScope.CoverPhotosSheet(
    photos: CoverPhotos,
    chosen: String?,
    onPick: (CoverPhoto) -> Unit,
    onClose: () -> Unit,
    photo: @Composable (url: String, Modifier) -> Unit,
) {
    ListSheet("Choose cover from pin photos", onClose) {
        when (photos) {
            CoverPhotos.Loading -> item { SheetText("Loading photos…") }
            CoverPhotos.Failed -> item { SheetText("The photos could not be loaded.") }
            is CoverPhotos.Ready -> {
                if (photos.photos.isEmpty()) item { SheetText("No pin photos on this map yet.") }
                itemsIndexed(photos.photos.chunked(PHOTOS_IN_ROW), key = { _, row -> row.first().id }) { index, row ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEachIndexed { place, item ->
                            val shape = RoundedCornerShape(8.dp)
                            val now = item.id == chosen
                            val name = "Pin photo ${index * PHOTOS_IN_ROW + place + 1}"
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(shape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .then(if (now) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                                    .clickable(role = Role.Button) { onPick(item) }
                                    .semantics {
                                        contentDescription = name
                                        selected = now
                                    },
                            ) {
                                item.url?.let { photo(it, Modifier.fillMaxSize().padding(if (now) 3.dp else 0.dp)) }
                            }
                        }
                        repeat(PHOTOS_IN_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetText(text: String) {
    Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { Hint(text) }
}

private const val PHOTOS_IN_ROW = 3
