package com.curolia.app.nav

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import com.curolia.app.BuildConfig
import com.curolia.app.data.SupabaseRest
import com.curolia.app.session.sessionStore
import com.curolia.app.ui.notifications.NotificationsRoute
import com.curolia.app.ui.notifications.NotificationsSource
import com.curolia.app.ui.theme.CuroliaTheme
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin

/**
 * Draws a native screen over the web view while the web app is on that screen's route.
 *
 * The web app's router stays in charge of where the person is: it asks for a screen with `show`
 * when its route opens and `hide` when it closes. A native screen asks the router to move with
 * the `back` and `navigate` events. Android's back button already reaches the router.
 */
@CapacitorPlugin(name = "NativeScreen")
class NativeScreenPlugin : Plugin() {
    private var shown: ComposeView? = null

    @PluginMethod
    fun show(call: PluginCall) {
        val name = call.getString("name")
        val screen = screens[name] ?: return call.reject("There is no native screen named $name")
        activity.runOnUiThread {
            remove()
            shown = ComposeView(activity).also { view ->
                view.setContent { CuroliaTheme { screen() } }
                activity.addContentView(
                    view,
                    ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
                )
            }
            call.resolve()
        }
    }

    @PluginMethod
    fun hide(call: PluginCall) {
        activity.runOnUiThread {
            remove()
            call.resolve()
        }
    }

    private fun remove() {
        shown?.let { (it.parent as? ViewGroup)?.removeView(it) }
        shown = null
    }

    private fun back() = notifyListeners("back", JSObject())

    private fun navigate(path: String) = notifyListeners("navigate", JSObject().put("path", path))

    /** Every native screen, by the name the web route asks for. Keep in step with `apps/mobile/parity.json`. */
    private val screens: Map<String, @Composable () -> Unit> = mapOf(
        "notifications" to {
            NotificationsRoute(
                source = NotificationsSource(rest()),
                onBack = ::back,
                onNavigate = ::navigate,
            )
        },
    )

    private fun rest() = SupabaseRest(
        BuildConfig.SUPABASE_URL,
        BuildConfig.SUPABASE_PUBLISHABLE_KEY,
        sessionStore(context),
    )
}
