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
import androidx.compose.foundation.layout.calculateEndPadding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.curolia.app.R
import com.curolia.app.ui.map.AccountButton
import com.curolia.app.ui.map.MapNameButton
import com.curolia.app.ui.map.MapSettingsButton
import com.curolia.app.ui.map.ROUND_BUTTON_SIZE
import kotlin.math.abs

/**
 * What the blog and the gallery show over the list: every control at its top ([Top]), only the
 * logo once scrolled ([Collapsed]), and everything in a bar after a tap on that ([Open]).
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

/** From the controls to the sides of the screen, as on the map. */
private val PAD = 12.dp

/** From the logo to the edge of the round button around it. */
private val RING = 6.dp

/** Between the controls, as on the map. */
private val GAP = 8.dp

private val ROUND = LOGO + RING * 2

/** From the status bar to the round button, whose middle is that of the other controls. */
private val ABOVE = PAD + (ROUND_BUTTON_SIZE - ROUND) / 2

/** As the web's `main-toolbar.module.css`. */
private val GROW = tween<Float>(260, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
private val FADE = tween<Float>(160)

/**
 * The web's phone toolbar of the blog and the gallery (`MainToolbar` in `packages/ui`): the logo, the
 * map's name, its settings and the account, in the spots they have on the map. At the top of the
 * list they stand on the page; once scrolled only a round button around the logo stays, which grows
 * into a bar with everything again. The bar reaches under the status bar, so this is drawn over the
 * whole screen.
 */
@Composable
internal fun ListToolbar(
    state: ToolbarState,
    map: ListMap,
    account: ListAccount,
    onOpen: () -> Unit,
    /** The logo leads to the map. */
    onHome: () -> Unit,
    onMaps: () -> Unit,
    /** Opens the map's settings, or null when the person has none to open. */
    onSettings: (() -> Unit)?,
    onAccount: () -> Unit,
    photo: @Composable (String, Modifier) -> Unit,
) {
    val backdrop by animateFloatAsState(if (state == ToolbarState.Top) 0f else 1f, FADE, label = "backdrop")
    val scale by animateFloatAsState(if (state == ToolbarState.Top) 0.6f else 1f, GROW, label = "scale")
    val open by animateFloatAsState(if (state == ToolbarState.Open) 1f else 0f, GROW, label = "open")
    val controls by animateFloatAsState(if (state == ToolbarState.Collapsed) 0f else 1f, FADE, label = "controls")

    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val top = insets.calculateTopPadding()
    val start = insets.calculateStartPadding(LocalLayoutDirection.current)
    val end = insets.calculateEndPadding(LocalLayoutDirection.current)
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (backdrop > 0f) {
            val shape = RoundedCornerShape(lerp(ROUND / 2, 0.dp, open))
            // The open bar is a little larger than the screen, so that only its bottom border is in view.
            Box(
                Modifier
                    .offset(lerp(start + PAD - RING, (-1).dp, open), lerp(top + ABOVE, (-1).dp, open))
                    .graphicsLayer {
                        alpha = backdrop
                        scaleX = scale
                        scaleY = scale
                    }
                    .wrapContentWidth(Alignment.Start, unbounded = true)
                    .size(lerp(ROUND, maxWidth + 2.dp, open), lerp(ROUND, top + ROUND_BUTTON_SIZE + PAD * 2 + 1.dp, open))
                    .shadow(6.dp, shape)
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, colors.outlineVariant, shape)
                    // The list under the open bar takes no taps through it.
                    .then(if (state == ToolbarState.Open) Modifier.pointerInput(Unit) { detectTapGestures {} } else Modifier),
            )
        }
        Row(
            Modifier.padding(start = start + PAD - RING, top = top + ABOVE, end = end + PAD).fillMaxWidth().height(ROUND),
            horizontalArrangement = Arrangement.spacedBy(GAP - RING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val collapsed = state == ToolbarState.Collapsed
            Box(
                Modifier.size(ROUND).clip(CircleShape).clickable(onClick = if (collapsed) onOpen else onHome),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painterResource(if (colors.surface.luminance() < 0.5f) R.drawable.logo_dark else R.drawable.logo),
                    contentDescription = if (collapsed) "Show toolbar" else "Curolia",
                    modifier = Modifier.size(LOGO),
                )
            }
            if (!collapsed || controls > 0f) {
                Row(
                    Modifier.weight(1f).graphicsLayer {
                        alpha = controls
                        translationY = (controls - 1f) * 12.dp.toPx()
                        // Without this the fade cuts off the shadows and the number on the account button.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
                    horizontalArrangement = Arrangement.spacedBy(GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        MapNameButton(map.name, map.emoji, Modifier.weight(1f, fill = false), onMaps)
                        if (onSettings != null) MapSettingsButton(onClick = onSettings)
                    }
                    AccountButton(account.avatar.takeIf { account.signedIn }, if (account.signedIn) account.unread else 0, photo, onAccount)
                }
            }
        }
    }
}
