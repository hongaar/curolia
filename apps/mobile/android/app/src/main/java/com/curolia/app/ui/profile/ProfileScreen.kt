package com.curolia.app.ui.profile

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.curolia.app.ui.edit.readPicked
import com.curolia.app.ui.edit.smallerJpeg
import com.curolia.app.ui.signin.AskForAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface ProfileState {
    data object Loading : ProfileState

    data object Failed : ProfileState

    /**
     * @param slugProblem Why the profile URL cannot be saved, shown under its field.
     * @param notice What the last save came to, shown above the button.
     * @param photoWork What is being done with the photo, while it is.
     */
    data class Editing(
        val profile: OwnProfile,
        val draft: ProfileDraft = profile.draft,
        val saving: Boolean = false,
        val slugProblem: String? = null,
        val notice: String? = null,
        val photoWork: String? = null,
        val photoProblem: String? = null,
        val visibilityBusy: Boolean = false,
        val visibilityProblem: String? = null,
    ) : ProfileState
}

/**
 * The person's own profile with its data. Saving the form is left to the web app ([onAsk]), which
 * has the rules for a profile URL; the photo and the visibility are changed from here, and the
 * web app is told to read the profile again.
 */
@Composable
fun ProfileRoute(host: String, source: ProfileSource, onAsk: AskForAnswer, onBack: () -> Unit) {
    var state by remember { mutableStateOf<ProfileState>(ProfileState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf<String?>(null) }
    // The photo keeps its address when it is replaced, so its picture is asked for anew by number.
    var photoVersion by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val changed = { onAsk("profileChanged", JSONObject()) { _, _ -> } }

    LaunchedEffect(attempt) {
        state = ProfileState.Loading
        state = withContext(Dispatchers.IO) {
            email = runCatching { source.email() }.getOrNull()
            runCatching { source.profile()?.let { ProfileState.Editing(it) } ?: ProfileState.Failed }
                .getOrDefault(ProfileState.Failed)
        }
    }

    fun editing() = state as? ProfileState.Editing

    // Android's own photo picker, which needs no permission to read the photo that is chosen.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null || editing() == null) return@rememberLauncherForActivityResult
        editing()?.let { state = it.copy(photoWork = "Working…", photoProblem = null) }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val picked = readPicked(context, uri) ?: return@withContext Result.failure(Exception("The photo cannot be read."))
                val photo = if (fitsAsAvatar(picked)) picked else smallerJpeg(context, picked, MAX_AVATAR_SIDE)
                if (photo == null) return@withContext Result.failure(Exception("The photo cannot be read."))
                runCatching { source.uploadAvatar(photo) }.recoverCatching { throw Exception("Could not upload the photo.") }
            }
            editing()?.let { now ->
                state = result.fold(
                    onSuccess = { url ->
                        Log.i("CuroliaProfile", "Photo updated")
                        photoVersion++
                        changed()
                        now.copy(profile = now.profile.copy(avatarUrl = url), photoWork = null)
                    },
                    onFailure = { now.copy(photoWork = null, photoProblem = it.message) },
                )
            }
        }
    }

    ProfileScreen(
        state = state,
        email = email,
        host = host,
        onDraft = { draft -> editing()?.let { state = it.copy(draft = draft, slugProblem = null, notice = null) } },
        onSave = {
            val now = editing() ?: return@ProfileScreen
            state = now.copy(saving = true, slugProblem = null, notice = null)
            val data = JSONObject()
                .put("displayName", now.draft.displayName)
                .put("bio", now.draft.bio)
                .put("slug", now.draft.slug)
                .put("currentSlug", now.profile.savedSlug ?: JSONObject.NULL)
            onAsk("saveProfile", data) { ok, message ->
                editing()?.let {
                    state = if (ok) {
                        Log.i("CuroliaProfile", "Profile saved")
                        val saved = it.draft.slug.trim().ifEmpty { null } ?: it.profile.savedSlug
                        it.copy(profile = it.profile.copy(draft = it.draft, savedSlug = saved), saving = false, notice = "Profile saved")
                    } else {
                        // The web app only refuses with words about the profile URL or the save as a whole.
                        val words = message ?: "Could not save profile."
                        if ("profile URL" in words) it.copy(saving = false, slugProblem = words) else it.copy(saving = false, notice = words)
                    }
                }
            }
        },
        onUpload = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRemovePhoto = {
            val now = editing()
            val url = now?.profile?.avatarUrl
            if (now != null && url != null) {
                state = now.copy(photoWork = "Working…", photoProblem = null)
                scope.launch {
                    val removed = withContext(Dispatchers.IO) { runCatching { source.removeAvatar(url) }.isSuccess }
                    editing()?.let {
                        state = if (removed) {
                            Log.i("CuroliaProfile", "Photo removed")
                            changed()
                            it.copy(profile = it.profile.copy(avatarUrl = null), photoWork = null)
                        } else {
                            it.copy(photoWork = null, photoProblem = "Could not remove the photo.")
                        }
                    }
                }
            }
        },
        onVisibility = { next ->
            val now = editing()
            if (now != null && next != now.profile.visibility) {
                state = now.copy(visibilityBusy = true, visibilityProblem = null)
                scope.launch {
                    val set = withContext(Dispatchers.IO) { runCatching { source.setVisibility(next) }.isSuccess }
                    editing()?.let {
                        state = if (set) {
                            Log.i("CuroliaProfile", "Profile is now ${next.id}")
                            changed()
                            it.copy(profile = it.profile.copy(visibility = next), visibilityBusy = false)
                        } else {
                            it.copy(visibilityBusy = false, visibilityProblem = "Could not change who sees your profile.")
                        }
                    }
                }
            }
        },
        onRetry = { attempt++ },
        onBack = onBack,
        photo = { url, modifier ->
            AsyncImage(
                model = "$url?v=$photoVersion",
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier,
            )
        },
    )
}

@Composable
fun ProfileScreen(
    state: ProfileState,
    email: String?,
    host: String,
    onDraft: (ProfileDraft) -> Unit,
    onSave: () -> Unit,
    onUpload: () -> Unit,
    onRemovePhoto: () -> Unit,
    onVisibility: (ProfileVisibility) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    /** Draws the profile photo; the screen itself loads nothing. */
    photo: @Composable (url: String, Modifier) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
        }
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Profile",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Hint("Update how you appear in the app. Email is managed by your account provider.")
                if (email != null) Hint("Signed in as $email")
            }
            when (state) {
                ProfileState.Loading -> Hint("Loading…")
                ProfileState.Failed -> {
                    Hint("Your profile could not be loaded.")
                    TextButton(onClick = onRetry) { Text("Try again") }
                }
                is ProfileState.Editing -> ProfileForm(state, host, onDraft, onSave, onUpload, onRemovePhoto, onVisibility, photo)
            }
        }
    }
}

@Composable
private fun ProfileForm(
    state: ProfileState.Editing,
    host: String,
    onDraft: (ProfileDraft) -> Unit,
    onSave: () -> Unit,
    onUpload: () -> Unit,
    onRemovePhoto: () -> Unit,
    onVisibility: (ProfileVisibility) -> Unit,
    photo: @Composable (url: String, Modifier) -> Unit,
) {
    val draft = state.draft
    OutlinedTextField(
        value = draft.displayName,
        onValueChange = { onDraft(draft.copy(displayName = it)) },
        label = { Text("Display name") },
        placeholder = { Text("Your name") },
        singleLine = true,
        enabled = !state.saving,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = draft.bio,
        onValueChange = { onDraft(draft.copy(bio = it.take(MAX_BIO_LENGTH))) },
        label = { Text("Bio") },
        supportingText = {
            Text("Optional. Shown on your public profile and on your public map blog when visitors are not signed in.")
        },
        enabled = !state.saving,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Photo")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                val url = state.profile.avatarUrl
                if (url != null) {
                    photo(url, Modifier.fillMaxSize())
                } else {
                    Icon(
                        Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Column {
                val idle = state.photoWork == null && !state.saving
                OutlinedButton(onClick = onUpload, enabled = idle) { Text(state.photoWork ?: "Upload photo") }
                TextButton(onClick = onRemovePhoto, enabled = idle && state.profile.avatarUrl != null) { Text("Remove photo") }
            }
        }
        state.photoProblem?.let { Problem(it) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = draft.slug,
            onValueChange = { onDraft(draft.copy(slug = it)) },
            label = { Text("Profile URL") },
            prefix = { Text("$host/") },
            placeholder = { Text("your-name") },
            singleLine = true,
            enabled = !state.saving,
            isError = state.slugProblem != null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        val slug = draft.slug.trim()
        if (state.slugProblem != null) {
            Problem(state.slugProblem)
        } else {
            Hint("Your public profile lives at ${if (slug.isEmpty()) "your profile URL" else "/$slug"}.")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Visibility")
        for (choice in ProfileVisibility.entries) {
            val chosen = choice == state.profile.visibility
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .border(
                        1.dp,
                        if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape,
                    )
                    .clickable(enabled = !state.visibilityBusy, role = Role.RadioButton) { onVisibility(choice) }
                    .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = chosen, onClick = null, modifier = Modifier.padding(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(choice.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                    Hint(choice.hint)
                }
            }
        }
        state.visibilityProblem?.let { Problem(it) }
    }

    // Above the button, which is at the screen's end on most phones.
    state.notice?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    }
    Button(onClick = onSave, enabled = !state.saving) { Text(if (state.saving) "Saving…" else "Save changes") }
}

@Composable
private fun FieldName(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Problem(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}
