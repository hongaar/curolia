package com.curolia.app.ui.settings

import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormOutlinedButton
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.curolia.app.push.notificationsAllowed
import com.curolia.app.session.Passkeys
import com.curolia.app.ui.moderation.ModerationSource
import com.curolia.app.ui.signin.AskForAnswer
import com.curolia.app.ui.theme.AppAppearance
import com.curolia.app.ui.theme.Appearance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface PrefsState {
    data object Loading : PrefsState

    data object Failed : PrefsState

    /**
     * @param notice What the last save came to, shown above the button.
     * @param pushSaved Whether push is on for the account, apart from a choice that is not saved yet.
     */
    data class Loaded(
        val prefs: NotificationPrefs,
        val saving: Boolean = false,
        val notice: String? = null,
        val pushSaved: Boolean = prefs.push,
    ) : PrefsState
}

/**
 * The settings screen with its data. The theme is the web app's to keep ([onAsk]), which tells
 * every native screen in turn, and so is changing the password; the notification choices are saved straight to the profile.
 */
@Composable
fun SettingsRoute(
    source: SettingsSource,
    moderation: ModerationSource,
    onAsk: AskForAnswer,
    onBack: () -> Unit,
    /** Null on a phone that has no passkeys. */
    passkeys: Passkeys?,
    onNavigate: (path: String) -> Unit,
) {
    var state by remember { mutableStateOf<PrefsState>(PrefsState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(notificationsAllowed(context)) }

    // Android's question and the phone's settings both cover the app, and both can change this.
    LifecycleResumeEffect(Unit) {
        allowed = notificationsAllowed(context)
        onPauseOrDispose {}
    }

    LaunchedEffect(attempt) {
        state = PrefsState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { source.notificationPrefs()?.let { PrefsState.Loaded(it) } ?: PrefsState.Failed }
                .getOrDefault(PrefsState.Failed)
        }
    }

    SettingsScreen(
        appearance = AppAppearance.choice,
        systemDark = isSystemInDarkTheme(),
        prefs = state,
        onAppearance = {
            // At once here, so the screen does not wait for the web app to say it back.
            AppAppearance.choose(context, it.id)
            onAsk("setTheme", JSONObject().put("theme", it.id)) { _, _ -> }
            Log.i("CuroliaSettings", "Theme ${it.id}")
        },
        onPrefs = { prefs -> (state as? PrefsState.Loaded)?.let { state = it.copy(prefs = prefs, notice = null) } },
        onSave = {
            val loaded = state as? PrefsState.Loaded ?: return@SettingsScreen
            state = loaded.copy(saving = true, notice = null)
            scope.launch {
                val saved = withContext(Dispatchers.IO) { runCatching { source.save(loaded.prefs) }.isSuccess }
                if (saved) Log.i("CuroliaSettings", "Notification preferences saved")
                if (saved && loaded.prefs.push) onAsk("enablePush", JSONObject()) { _, _ -> }
                state = loaded.copy(
                    saving = false,
                    pushSaved = if (saved) loaded.prefs.push else loaded.pushSaved,
                    notice = if (saved) "Notification preferences saved" else "Could not save. Please try again.",
                )
            }
        },
        onRetry = { attempt++ },
        notificationsAllowed = allowed,
        onPhoneSettings = {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            runCatching { context.startActivity(intent) }
        },
        onBack = onBack,
        password = { PasswordRoute(onAsk) },
        passkeys = { if (passkeys != null) PasskeysRoute(passkeys) },
        blocked = { BlockedPeopleRoute(moderation, onAsk, onReports = { onNavigate("/reports") }) },
        onDeleteAccount = { onNavigate("/settings/delete-account") },
    )
}

@Composable
fun SettingsScreen(
    appearance: Appearance,
    systemDark: Boolean,
    prefs: PrefsState,
    onAppearance: (Appearance) -> Unit,
    onPrefs: (NotificationPrefs) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    notificationsAllowed: Boolean,
    onPhoneSettings: () -> Unit,
    onBack: () -> Unit,
    password: @Composable () -> Unit,
    onDeleteAccount: () -> Unit,
    passkeys: @Composable () -> Unit,
    /** The people this person has blocked. */
    blocked: @Composable () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Hint("Appearance and other preferences.")
            }

            Section("Theme", "Choose a color scheme. System follows your device setting.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (choice in Appearance.entries) {
                        if (choice == appearance) {
                            FormButton(onClick = {}) { Text(choice.label) }
                        } else {
                            FormOutlinedButton(onClick = { onAppearance(choice) }) { Text(choice.label) }
                        }
                    }
                }
                if (appearance == Appearance.System) {
                    Hint("Active appearance: ${if (systemDark) "Dark" else "Light"}")
                }
            }

            Section(
                "Notifications",
                "In-app notifications are always on. Email and push control how we may reach you when delivery " +
                    "is available.",
            ) {
                when (prefs) {
                    PrefsState.Loading -> Hint("Loading…")
                    PrefsState.Failed -> {
                        Hint("Your notification preferences could not be loaded.")
                        TextButton(onClick = onRetry) { Text("Try again") }
                    }
                    is PrefsState.Loaded -> {
                        SwitchRow(
                            "Email",
                            "Invitation and activity summaries by email when enabled.",
                            prefs.prefs.email,
                            enabled = !prefs.saving,
                        ) { onPrefs(prefs.prefs.copy(email = it)) }
                        SwitchRow(
                            "Push",
                            "Invitations, followers, comments and reactions, also while the app is closed.",
                            prefs.prefs.push,
                            enabled = !prefs.saving,
                        ) { onPrefs(prefs.prefs.copy(push = it)) }
                        if (prefs.pushSaved && prefs.prefs.push && !notificationsAllowed) {
                            Hint("Your phone does not let Curolia show notifications.")
                            FormOutlinedButton(onClick = onPhoneSettings) { Text("Open phone settings") }
                        }
                        // Above the button, which is at the screen's end on most phones.
                        prefs.notice?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                        FormButton(onClick = onSave, enabled = !prefs.saving) {
                            Text(if (prefs.saving) "Saving…" else "Save notification preferences")
                        }
                    }
                }
            }

            password()

            passkeys()

            blocked()

            Section(
                "Delete account",
                "Deletes your account with your maps, pins and photos, for good. You see what goes before you confirm.",
            ) {
                FormOutlinedButton(onClick = onDeleteAccount) { Text("Delete account…") }
            }
        }
    }
}

@Composable
internal fun Section(name: String, hint: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Hint(hint)
        }
        content()
    }
}

@Composable
private fun SwitchRow(name: String, hint: String, checked: Boolean, enabled: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Hint(hint)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "$name notifications" },
        )
    }
}

