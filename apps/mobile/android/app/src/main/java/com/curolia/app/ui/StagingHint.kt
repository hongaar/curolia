package com.curolia.app.ui

import android.app.Activity
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme

/**
 * A small tab on the left edge, halfway up, that says the app works with the staging database.
 * It is there so that a tester never takes test data for their real maps, so it must stay in
 * view on every screen: it is clear of the header and of the controls at the bottom.
 */
@Composable
fun StagingHint() {
    Box(Modifier.background(CuroliaTheme.colors.accentStrong, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))) {
        Text(
            "Staging",
            Modifier.upright().padding(horizontal = 8.dp, vertical = 1.dp),
            color = CuroliaTheme.colors.accentStrongForeground,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

/** Turns what it holds a quarter to the left, so it reads from the bottom up and takes the room of its turned shape. */
private fun Modifier.upright() = layout { measurable, _ ->
    val placeable = measurable.measure(Constraints())
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer((placeable.height - placeable.width) / 2, (placeable.width - placeable.height) / 2) { rotationZ = -90f }
    }
}

/**
 * Puts [StagingHint] over every screen of [activity]. It is a view of its own, no larger than
 * the tab, so touches beside it reach the screen, and it is raised so that a screen that comes
 * to the front stays below it.
 */
fun showStagingHint(activity: Activity) {
    val view = ComposeView(activity).apply {
        translationZ = 1000f
        setContent { CuroliaTheme { StagingHint() } }
    }
    activity.addContentView(
        view,
        FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START or Gravity.CENTER_VERTICAL),
    )
}
