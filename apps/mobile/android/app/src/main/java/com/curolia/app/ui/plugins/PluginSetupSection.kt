package com.curolia.app.ui.plugins

import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.curolia.app.ui.mapsettings.Choices
import com.curolia.app.ui.mapsettings.FieldName
import com.curolia.app.ui.mapsettings.Hint
import com.curolia.app.ui.mapsettings.Notice
import com.curolia.app.ui.mapsettings.Problem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What is known of a plugin's setup: the chosen value or the linked account; neither while loading. */
data class PluginSetupState(
    val chosen: String? = null,
    val link: AccountLink? = null,
    val failed: Boolean = false,
    val busy: Boolean = false,
    /** The person went to the other service's page to link their account. */
    val linking: Boolean = false,
    val notice: String? = null,
    val problem: String? = null,
)

/** A plugin's setup with its data. A choice is saved at once. */
@Composable
fun PluginSetupRoute(
    plugin: String,
    setup: PluginSetup,
    source: PluginSetupSource,
    /** Called when something was changed that the web app has read. */
    onChanged: () -> Unit,
) {
    var state by remember(plugin) { mutableStateOf(PluginSetupState()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun read() {
        val linking = state.linking
        val read = withContext(Dispatchers.IO) {
            runCatching {
                when (setup) {
                    is PluginSetup.Choice -> PluginSetupState(chosen = source.chosen(plugin, setup))
                    is PluginSetup.Account -> PluginSetupState(link = source.link(plugin))
                }
            }.getOrElse { PluginSetupState(failed = true) }
        }
        state = when {
            !linking || read.link == null -> read.copy(linking = linking)
            read.link.linked -> {
                Log.i("CuroliaPlugins", "Plugin $plugin: account linked")
                onChanged()
                read.copy(notice = "Account linked")
            }
            else -> read.copy(linking = true, notice = "Not linked yet. Finish linking in your browser, or start again.")
        }
    }

    /** Does something, and reads again what came of it. */
    fun change(done: String, work: () -> Unit) {
        if (state.busy) return
        state = state.copy(busy = true, linking = false, notice = null, problem = null)
        scope.launch {
            val worked = withContext(Dispatchers.IO) { runCatching(work) }
            worked.exceptionOrNull()?.let { Log.w("CuroliaPlugins", "Plugin $plugin was not changed", it) }
            if (worked.isSuccess) {
                read()
                Log.i("CuroliaPlugins", "Plugin $plugin: $done")
                state = state.copy(notice = done)
                onChanged()
            } else {
                state = state.copy(busy = false, problem = "That did not work. Try again.")
            }
        }
    }

    // Also when the person comes back from the browser.
    LifecycleResumeEffect(plugin) {
        scope.launch { if (!state.busy) read() }
        onPauseOrDispose {}
    }

    PluginSetupSection(
        setup = setup,
        state = state,
        onChoose = { value -> if (setup is PluginSetup.Choice) change("${setup.title} saved") { source.choose(plugin, setup, value) } },
        onLink = {
            if (!state.busy) {
                state = state.copy(busy = true, notice = null, problem = null)
                scope.launch {
                    val opened = withContext(Dispatchers.IO) { runCatching { Uri.parse(source.startLink(plugin)) } }
                        // In the browser: Google refuses to sign people in inside an app.
                        .mapCatching { context.startActivity(Intent(Intent.ACTION_VIEW, it)) }
                    state = state.copy(
                        busy = false,
                        linking = opened.isSuccess,
                        problem = if (opened.isSuccess) null else "Linking could not be started. Try again.",
                    )
                }
            }
        },
        onUnlink = { change("Account unlinked") { source.unlink(plugin) } },
        onRetry = { scope.launch { read() } },
    )
}

@Composable
fun PluginSetupSection(
    setup: PluginSetup,
    state: PluginSetupState,
    onChoose: (String) -> Unit,
    onLink: () -> Unit,
    onUnlink: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName(if (setup is PluginSetup.Choice) setup.title else "Account")
        when {
            state.failed -> {
                Hint("This could not be loaded.")
                TextButton(onClick = onRetry) { Text("Try again") }
            }
            setup is PluginSetup.Choice && state.chosen != null -> {
                Hint(setup.hint)
                Choices(chosen = setup.label(state.chosen), name = setup.title, enabled = !state.busy) { close ->
                    for ((value, label) in setup.options) {
                        DropdownMenuItem(text = { Text(label) }, onClick = { close { if (value != state.chosen) onChoose(value) } })
                    }
                }
            }
            setup is PluginSetup.Account && state.link?.linked == true -> {
                Hint("Linked as ${state.link.account ?: setup.name}")
                FormOutlinedButton(onClick = onUnlink, enabled = !state.busy) { Text("Unlink ${setup.name}") }
            }
            setup is PluginSetup.Account && state.link != null -> {
                Hint(setup.hint)
                FormOutlinedButton(onClick = onLink, enabled = !state.busy) { Text("Link ${setup.name}") }
            }
            else -> Hint("Loading…")
        }
        state.problem?.let { Problem(it) }
        state.notice?.let { Notice(it) }
    }
}
