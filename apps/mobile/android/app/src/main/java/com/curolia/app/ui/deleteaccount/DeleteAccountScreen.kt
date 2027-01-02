package com.curolia.app.ui.deleteaccount

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.form.ControlShape
import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.dangerousColors
import com.curolia.app.ui.signin.AskForAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface DeleteAccountState {
    data object Loading : DeleteAccountState

    data object Failed : DeleteAccountState

    /** @param problem Why the last try did not work. */
    data class Loaded(
        val summary: DeletionSummary,
        val email: String,
        val typed: String = "",
        val busy: Boolean = false,
        val problem: String? = null,
    ) : DeleteAccountState {
        val ready get() = !busy && confirmsDeletion(typed, email)
    }
}

/** The screen with its data. Deleting is the router's work (`deleteAccount`), which then opens the welcome. */
@Composable
fun DeleteAccountRoute(source: DeleteAccountSource, onAsk: AskForAnswer, onBack: () -> Unit) {
    var state by remember { mutableStateOf<DeleteAccountState>(DeleteAccountState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        state = DeleteAccountState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { DeleteAccountState.Loaded(source.summary(), source.email()!!) }
                .onFailure { Log.w("CuroliaSettings", "Could not read what the account holds", it) }
                .getOrDefault(DeleteAccountState.Failed)
        }
    }

    // Leaving halfway would look like calling it off, which is no longer possible.
    BackHandler(enabled = (state as? DeleteAccountState.Loaded)?.busy == true) {}

    DeleteAccountScreen(
        state = state,
        onTyped = { typed -> (state as? DeleteAccountState.Loaded)?.let { state = it.copy(typed = typed, problem = null) } },
        onDelete = {
            val loaded = state as? DeleteAccountState.Loaded
            if (loaded?.ready == true) {
                state = loaded.copy(busy = true, problem = null)
                onAsk("deleteAccount", JSONObject().put("email", loaded.email)) { ok, problem ->
                    if (!ok) state = loaded.copy(problem = problem ?: "We couldn't delete your account. Please try again.")
                }
            }
        },
        onRetry = { attempt++ },
        onBack = onBack,
    )
}

/** What goes and what stays, and the field that confirms it: the web's `delete-account-page.tsx`, in its words. */
@Composable
fun DeleteAccountScreen(
    state: DeleteAccountState,
    onTyped: (String) -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val busy = (state as? DeleteAccountState.Loaded)?.busy == true
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
    ) {
        IconButton(onClick = onBack, enabled = !busy, modifier = Modifier.padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Delete account", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Hint("This deletes your Curolia account and everything in it, for good.")
            }
            when (state) {
                DeleteAccountState.Loading -> Hint("Loading…")
                DeleteAccountState.Failed -> {
                    Hint("Could not load what your account holds. Check your connection and try again.")
                    TextButton(onClick = onRetry) { Text("Try again") }
                }
                is DeleteAccountState.Loaded -> {
                    WhatGoes(state.summary)
                    if (state.summary.joinedMaps > 0) WhatStays(state.summary)
                    Confirm(state, onTyped, onDelete, onBack)
                }
            }
        }
    }
}

@Composable
private fun WhatGoes(summary: DeletionSummary) {
    Part("What is deleted") {
        FieldName("Your ${if (summary.maps.size == 1) "map" else "maps"}, with all pins and photos")
        Column(Modifier.fillMaxWidth().border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), ControlShape)) {
            if (summary.maps.isEmpty()) {
                Column(Modifier.padding(12.dp)) { Hint("You have no maps of your own.") }
            }
            summary.maps.forEachIndexed { index, map ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(
                        listOfNotNull(map.emoji, map.name).joinToString(" "),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Hint(doomedMapLine(map))
                }
            }
        }
        Hint(
            "Also deleted: your profile and profile photo, your comments and reactions, who you follow and who follows " +
                "you, your notifications, API keys and the accounts you linked to plugins.",
        )
        val shared = summary.maps.count { it.members > 0 }
        if (shared > 0) {
            val one = shared == 1
            Column(
                Modifier.fillMaxWidth().border(BorderStroke(1.dp, MaterialTheme.colorScheme.error), ControlShape).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (one) "A shared map is deleted for everyone" else "Shared maps are deleted for everyone",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
                Hint(
                    "${plural(shared, "map")} of yours ${if (one) "is" else "are"} shared with other people, who lose " +
                        "${if (one) "it" else "them"} too. To keep a map for them, first make one of them its owner under " +
                        "Sharing in the map's settings.",
                )
            }
        }
    }
}

@Composable
private fun WhatStays(summary: DeletionSummary) {
    Part("What stays") { Hint(whatStays(summary)) }
}

@Composable
private fun Confirm(state: DeleteAccountState.Loaded, onTyped: (String) -> Unit, onDelete: () -> Unit, onBack: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    Part("Confirm") {
        Hint("Your account is deleted right away and cannot be brought back. Type your email address, ${state.email}, to confirm.")
        FormField(
            value = state.typed,
            onValueChange = onTyped,
            label = { Text("Your email address") },
            singleLine = true,
            enabled = !state.busy,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
            // Only puts the keyboard away: the button itself deletes.
            keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
            modifier = Modifier.fillMaxWidth(),
        )
        state.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        FormButton(
            onClick = onDelete,
            enabled = state.ready,
            colors = dangerousColors(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (state.busy) "Deleting…" else "Delete my account for good") }
        FormOutlinedButton(onClick = onBack, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Keep my account") }
    }
}

@Composable
private fun Part(name: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        content()
    }
}
