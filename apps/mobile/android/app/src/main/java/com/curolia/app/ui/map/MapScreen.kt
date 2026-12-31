package com.curolia.app.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The map screen with its data: loads the open map's pins and draws them with MapLibre. */
@Composable
fun MapRoute(open: OpenMap, source: MapPinsSource, onNavigate: (path: String) -> Unit) {
    var pins by remember(open.id) { mutableStateOf<List<MapPin>>(emptyList()) }
    LaunchedEffect(open.id) {
        pins = withContext(Dispatchers.IO) { runCatching { source.pins(open.id) }.getOrDefault(emptyList()) }
    }
    val dark = isSystemInDarkTheme()
    val pinColor = CuroliaTheme.colors.accentStrong
    val pinEdge = CuroliaTheme.colors.card

    MapScreen(open = open, onNavigate = onNavigate) {
        PinMapView(
            style = mapStyle(open.style, dark),
            pins = pins,
            pinColor = pinColor,
            pinEdge = pinEdge,
            onPin = { slug -> onNavigate("${open.path}/pin/$slug") },
        )
    }
}

/**
 * Android's version of the map in `apps/web/src/pages/map-page.tsx`: the map with the controls
 * over it. The map itself is passed in, so pictures of this screen can use a stand-in.
 */
@Composable
fun MapScreen(open: OpenMap, onNavigate: (path: String) -> Unit, map: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        map()
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                  Row(
                    Modifier.floating(RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    if (open.emoji != null) Text(open.emoji)
                    Text(
                        open.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                RoundButton(Icons.Filled.Notifications, "Notifications") { onNavigate("/notifications") }
                RoundButton(Icons.Filled.Person, "Profile") { onNavigate("/profile") }
            }
            Row(Modifier.align(Alignment.BottomCenter).floating(RoundedCornerShape(50)).padding(4.dp)) {
                ViewTab("Map", selected = true) {}
                ViewTab("Blog", selected = false) { onNavigate("${open.path}/blog") }
                ViewTab("Gallery", selected = false) { onNavigate("${open.path}/gallery") }
            }
        }
    }
}

@Composable
private fun Modifier.floating(shape: androidx.compose.ui.graphics.Shape): Modifier =
    shadow(6.dp, shape)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.floating(CircleShape).clickable(onClick = onClick).size(44.dp), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ViewTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}
