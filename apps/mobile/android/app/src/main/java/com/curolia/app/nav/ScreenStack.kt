package com.curolia.app.nav

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import com.curolia.app.ui.theme.CuroliaTheme
import org.json.JSONObject

/**
 * Whether this screen is the one the person sees. A screen that is kept while another covers it
 * is still there, so it must not take Android's back button then.
 */
val LocalScreenInFront = compositionLocalOf { true }

/** How long a kept screen stays drawn after it was covered, until the screen over it has drawn. */
private const val COVERED_MILLIS = 300L

/**
 * Lets a screen that moves aside, such as the pin's page while it is pulled down, have the kept
 * screen it covers drawn below it (true), and hidden again when it is back in place (false).
 * The answer says whether that screen is the map, where the pin's sheet stands at half height.
 */
val LocalPeekBelow = compositionLocalOf<(Boolean) -> Boolean> { { false } }

/** The kept screen below the screen in front: its name, and whether it is still drawn, as it is just after it was covered. */
data class ScreenBelow(val name: String, val drawn: Boolean)

/**
 * The kept screen that lies below the screen in front, or null when there is none. A pin's page
 * reads it to know whether it opened over the blog or gallery, where it slides up.
 */
val LocalScreenBelow = compositionLocalOf<() -> ScreenBelow?> { { null } }

/**
 * The native screens that are up, each a view of its own over the activity. One is in front;
 * kept screens such as the map stay alive below it, not drawn, so they are as they were left.
 * Call it on the main thread.
 */
class ScreenStack(private val activity: Activity, private val screens: Map<String, Screen>, private val onShown: (name: String) -> Unit = {}) {
    private class Shown(val params: MutableState<JSONObject>, val view: ComposeView, val inFront: MutableState<Boolean>)

    private val shown = mutableMapOf<String, Shown>()

    /** The kept screen that was covered last, which is what lies below the screen in front. */
    private var covered: String? = null

    /** Whether the screen in front has moved aside and shows the kept screen below it. */
    private var peeking = false

    fun has(name: String): Boolean = name in screens

    /** What the screen [name] was last shown with, or null while it is not up. */
    fun params(name: String): JSONObject? = shown[name]?.params?.value

    private fun screenBelow(): ScreenBelow? = covered?.let { name -> shown[name]?.let { ScreenBelow(name, it.view.visibility == View.VISIBLE) } }

    private fun peekBelow(show: Boolean): Boolean {
        peeking = show
        val below = shown[covered] ?: return false
        if (!below.inFront.value) below.view.visibility = if (show) View.VISIBLE else View.GONE
        return covered == "map"
    }

    /** Puts the screen [name] in front. One that is up already takes the new [params] as it stands, so the map keeps its place. */
    fun show(name: String, params: JSONObject) {
        val screen = screens.getValue(name)
        // A screen that was left a moment ago is only still drawn. It is opened anew, as it may have slid out of sight.
        if (!screen.keep && shown[name]?.inFront?.value == false) remove(name)
        val existing = shown[name]
        if (existing != null) {
            if (existing.params.value.toString() != params.toString()) existing.params.value = params
            if (covered == name) covered = null
            existing.view.visibility = View.VISIBLE
            existing.inFront.value = true
            existing.view.bringToFront()
        } else {
            val state = mutableStateOf(params)
            val inFront = mutableStateOf(true)
            val view = ComposeView(activity).also {
                it.setContent {
                    CompositionLocalProvider(LocalScreenInFront provides inFront.value, LocalPeekBelow provides ::peekBelow, LocalScreenBelow provides ::screenBelow) {
                        CuroliaTheme { screen.content(Params(state.value)) }
                    }
                }
            }
            activity.addContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            shown[name] = Shown(state, view, inFront)
        }
        onShown(name)
    }

    /**
     * Takes the screen [name] away, or, for a kept one, out of sight until it is shown again.
     * Either stays drawn a moment longer: it is what shows until the next screen has drawn, not
     * what lies underneath.
     */
    fun hide(name: String) {
        val leaving = shown[name] ?: return
        leaving.inFront.value = false
        // Whatever the screen that leaves showed below it is for the next one to ask for.
        peeking = false
        if (screens[name]?.keep == true) {
            covered = name
            leaving.view.postDelayed({ if (!leaving.inFront.value && !peeking) leaving.view.visibility = View.GONE }, COVERED_MILLIS)
        } else {
            leaving.view.postDelayed({ if (shown[name] === leaving && !leaving.inFront.value) remove(name) }, COVERED_MILLIS)
        }
    }

    /** Takes every screen away, kept ones too, as after signing out. */
    fun clear() {
        shown.keys.toList().forEach(::remove)
        covered = null
        peeking = false
    }

    private fun remove(name: String) {
        shown.remove(name)?.let { (it.view.parent as? ViewGroup)?.removeView(it.view) }
    }
}
