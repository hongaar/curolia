package com.curolia.app.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.curolia.app.data.Changes
import com.curolia.app.ui.theme.CuroliaTheme
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface NotificationsState {
    data object Loading : NotificationsState
    data object Failed : NotificationsState
    data class Loaded(val items: List<Notification>) : NotificationsState
}

/** The notifications screen with its data: loads the list and marks a tapped one as read. */
@Composable
fun NotificationsRoute(
    source: NotificationsSource,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
) {
    var state by remember { mutableStateOf<NotificationsState>(NotificationsState.Loading) }
    var attempt by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    // Also when a notification comes in or is read elsewhere; a list that is up stays up while it is read again.
    LaunchedEffect(attempt, Changes.notifications) {
        if (state !is NotificationsState.Loaded) state = NotificationsState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { NotificationsState.Loaded(source.newest()) }.getOrDefault(state.takeIf { it is NotificationsState.Loaded } ?: NotificationsState.Failed)
        }
    }

    NotificationsScreen(
        state = state,
        now = Instant.now(),
        onBack = onBack,
        onSettings = { onNavigate("/settings") },
        onRetry = { attempt++ },
        onOpen = { notification ->
            scope.launch {
                if (notification.unread) {
                    withContext(Dispatchers.IO) { runCatching { source.markRead(notification.id) } }
                }
                if (notification.actionPath != null) onNavigate(notification.actionPath) else attempt++
            }
        },
    )
}

/** Android's version of `apps/web/src/pages/notifications-page.tsx`. */
@Composable
fun NotificationsScreen(
    state: NotificationsState,
    now: Instant,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (Notification) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Notifications",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            val link = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            Text(
                buildAnnotatedString {
                    append("Change how you receive notifications in ")
                    withLink(LinkAnnotation.Clickable("settings", TextLinkStyles(link)) { onSettings() }) {
                        append("settings")
                    }
                    append(".")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(24.dp))
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        ) {
            when (state) {
                NotificationsState.Loading -> Message("Loading…")
                NotificationsState.Failed -> Column {
                    Message("Notifications could not be loaded.")
                    TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text("Try again")
                    }
                }
                is NotificationsState.Loaded ->
                    if (state.items.isEmpty()) {
                        Message("Nothing here yet.")
                    } else {
                        LazyColumn {
                            itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                NotificationRow(item, now, onClick = { onOpen(item) })
                            }
                        }
                    }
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

@Composable
private fun NotificationRow(item: Notification, now: Instant, onClick: () -> Unit) {
    val colors = CuroliaTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (item.unread) colors.primary.copy(alpha = 0.05f) else colors.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .background(if (item.unread) colors.primary else colors.card.copy(alpha = 0f), CircleShape),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (item.unread) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    timeAgo(item.createdAt, now),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.body != null) {
                Text(
                    item.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
