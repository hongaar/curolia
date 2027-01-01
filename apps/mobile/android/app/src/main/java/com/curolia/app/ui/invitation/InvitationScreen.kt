package com.curolia.app.ui.invitation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.signin.AskForAnswer
import org.json.JSONObject

enum class InvitationWork { Accepting, Declining }

/**
 * An invitation to a map. Accepting and declining are left to the web page underneath ([onAsk]),
 * which also moves on when it worked; its own words are shown when it did not.
 */
@Composable
fun InvitationRoute(hasToken: Boolean, ready: Boolean, onAsk: AskForAnswer, onBack: () -> Unit) {
    var work by remember { mutableStateOf<InvitationWork?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun answer(what: String, doing: InvitationWork) {
        work = doing
        problem = null
        onAsk(what, JSONObject()) { ok, message ->
            work = null
            if (!ok) problem = message ?: "That did not work. Try again."
        }
    }

    InvitationScreen(
        hasToken = hasToken,
        ready = ready,
        work = work,
        problem = problem,
        onAccept = { answer("accept", InvitationWork.Accepting) },
        onDecline = { answer("decline", InvitationWork.Declining) },
        onBack = onBack,
    )
}

@Composable
fun InvitationScreen(
    hasToken: Boolean,
    ready: Boolean,
    work: InvitationWork?,
    problem: String?,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (!hasToken) {
                Hint("Missing invitation link. Open the link from your email or notification.")
                return@Column
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Curolia map invitation",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Hint(if (ready) "You can accept to join this map or decline." else "Loading…")
            }
            problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val idle = ready && work == null
                Button(onClick = onAccept, enabled = idle) {
                    Text(if (work == InvitationWork.Accepting) "Accepting…" else "Accept")
                }
                OutlinedButton(onClick = onDecline, enabled = idle) {
                    Text(if (work == InvitationWork.Declining) "Declining…" else "Decline")
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
