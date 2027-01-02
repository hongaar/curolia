package com.curolia.app.ui.list

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.curolia.app.R
import com.curolia.app.ui.map.MapSettingsButton
import kotlin.math.abs

/**
 * What the blog and the gallery show over the list: nothing at its top, where the header is
 * ([Top]), only the logo once scrolled ([Collapsed]), and a bar after a tap on that ([Open]).
 */
enum class ToolbarState { Top, Collapsed, Open }

/** Ignore tiny offsets. */
private const val SCROLLED = 8f

/** Scrolling this far after opening the bar collapses it again. */
private const val RECOLLAPSE = 48f

/**
 * Follows how far a list is scrolled, in dp. The same rules, numbers and test cases as
 * `apps/web/src/lib/toolbar-scroll-state.ts`, so change both together.
 */
class ToolbarScroll(private val density: Float) : NestedScrollConnection {
    var state by mutableStateOf(ToolbarState.Top)
        private set
    private var position = 0f
    private var openedAt = 0f

    fun scrolledTo(next: Float) {
        position = next
        if (next <= SCROLLED) {
            state = ToolbarState.Top
        } else if (state == ToolbarState.Top) {
            state = ToolbarState.Collapsed
        } else if (state == ToolbarState.Open && abs(next - openedAt) > RECOLLAPSE) {
            state = ToolbarState.Collapsed
        }
    }

    fun open() {
        if (state != ToolbarState.Collapsed) return
        openedAt = position
        state = ToolbarState.Open
    }

    // A list that composes only what is in view does not know how far it is scrolled, so count.
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y != 0f) scrolledTo((position - consumed.y / density).coerceAtLeast(0f))
        return Offset.Zero
    }
}

private val LOGO = 40.dp

/** From the logo to the sides of the screen. */
private val PAD = 12.dp

/** From the logo to the edge of the round button around it. */
private val RING = 6.dp

/** As the web's `main-toolbar.module.css`. */
private val GROW = tween<Float>(260, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
private val FADE = tween<Float>(160)

/**
 * The web's phone toolbar over a scrolled blog or gallery (`MainToolbar` in `packages/ui`): a round
 * button around the logo that grows into a bar with the map's name. The bar reaches under the
 * status bar, so this is drawn over the whole screen.
 */
@Composable
internal fun ScrolledToolbar(
    state: ToolbarState,
    name: String,
    onOpen: () -> Unit,
    /** The logo of the open bar leads to the map. */
    onHome: () -> Unit,
    onMaps: () -> Unit,
    /** Opens the map's settings, or null when the person has none to open. */
    onSettings: (() -> Unit)?,
) {
    val shown by animateFloatAsState(if (state == ToolbarState.Top) 0f else 1f, FADE, label = "shown")
    val scale by animateFloatAsState(if (state == ToolbarState.Top) 0.6f else 1f, GROW, label = "scale")
    val open by animateFloatAsState(if (state == ToolbarState.Open) 1f else 0f, GROW, label = "open")
    if (state == ToolbarState.Top && shown == 0f) return

    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val top = insets.calculateTopPadding()
    val start = insets.calculateStartPadding(LocalLayoutDirection.current)
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().graphicsLayer { alpha = shown }) {
        val round = LOGO + RING * 2
        val shape = RoundedCornerShape(lerp(round / 2, 0.dp, open))
        // The open bar is a little larger than the screen, so that only its bottom border is in view.
        Box(
            Modifier
                .offset(lerp(start + PAD - RING, (-1).dp, open), lerp(top + PAD - RING, (-1).dp, open))
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .size(lerp(round, maxWidth + 2.dp, open), lerp(round, top + LOGO + PAD * 2 + 1.dp, open))
                .shadow(6.dp, shape)
                .clip(shape)
                .background(colors.surface)
                .border(1.dp, colors.outlineVariant, shape)
                // The list under the open bar takes no taps through it.
                .then(if (state == ToolbarState.Open) Modifier.pointerInput(Unit) { detectTapGestures {} } else Modifier),
        )
        Row(
            Modifier.padding(start = start + PAD - RING, top = top + PAD - RING, end = PAD - RING).fillMaxWidth().height(round),
            horizontalArrangement = Arrangement.spacedBy(RING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val opened = state == ToolbarState.Open
            Box(
                Modifier.size(round).clip(CircleShape).then(
                    if (state == ToolbarState.Top) Modifier else Modifier.clickable(onClick = if (opened) onHome else onOpen),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painterResource(if (colors.surface.luminance() < 0.5f) R.drawable.logo_dark else R.drawable.logo),
                    contentDescription = if (opened) "Curolia" else "Show toolbar",
                    modifier = Modifier.size(LOGO),
                )
            }
            if (opened) {
                Row(
                    Modifier.weight(1f).graphicsLayer {
                        alpha = open
                        translationY = (open - 1f) * 12.dp.toPx()
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier.weight(1f, fill = false).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Select map", onClick = onMaps).padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, style = MaterialTheme.typography.titleLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = colors.onSurfaceVariant)
                    }
                    if (onSettings != null) MapSettingsButton(onClick = onSettings)
                }
            }
        }
    }
}
