package com.curolia.app.ui.signin

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curolia.app.session.PasskeyResult
import com.curolia.app.session.Passkeys
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.map.KeyIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PasskeyOfferState(val busy: Boolean = false, val message: String? = null)

/**
 * Asks a person who just signed in with their password to add a passkey, in a sheet over the
 * screen they arrive on (the web's `PasskeyOffer`, so change them together). Closing it any way
 * is "Not now".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasskeyOfferSheet(passkeys: Passkeys, onAdded: () -> Unit, onNotNow: () -> Unit) {
    var state by remember { mutableStateOf(PasskeyOfferState()) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onNotNow,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        PasskeyOfferContent(
            state,
            onAdd = {
                state = PasskeyOfferState(busy = true)
                scope.launch {
                    when (val result = withContext(Dispatchers.IO) { passkeys.add() }) {
                        PasskeyResult.Done -> {
                            Log.i("CuroliaSignIn", "Passkey added from the offer")
                            onAdded()
                        }
                        // Closing the phone's own window leaves the question open.
                        PasskeyResult.Cancelled -> state = PasskeyOfferState()
                        is PasskeyResult.Refused -> state = PasskeyOfferState(message = result.words)
                    }
                }
            },
            onNotNow = onNotNow,
        )
    }
}

@Composable
fun PasskeyOfferContent(state: PasskeyOfferState, onAdd: () -> Unit, onNotNow: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Sign in faster next time",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onNotNow, enabled = !state.busy) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hint("Add a passkey and use your fingerprint, face or screen lock instead of your password.")
            state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface) }
            FormButton(onClick = onAdd, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                Icon(KeyIcon, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
                Text("Add a passkey")
            }
            TextButton(onClick = onNotNow, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
        }
    }
}
