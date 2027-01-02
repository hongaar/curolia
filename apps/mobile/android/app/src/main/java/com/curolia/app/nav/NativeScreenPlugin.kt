package com.curolia.app.nav

import android.util.Log
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.curolia.app.BuildConfig
import com.curolia.app.WebActivity
import com.curolia.app.data.ResizedImages
import com.curolia.app.data.SupabaseRest
import com.curolia.app.session.sessionStore
import com.curolia.app.ui.theme.AppAppearance
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import org.json.JSONObject

/**
 * Draws a native screen over the web view while the web app is on that screen's route.
 *
 * The web app's router stays in charge of where the person is: it asks for a screen with `show`
 * when its route opens and `hide` when it closes or is covered. A native screen asks the router to move with
 * the `back` and `navigate` events. Android's back button already reaches the router.
 */
@CapacitorPlugin(name = "NativeScreen")
class NativeScreenPlugin : Plugin(), ScreenHost {
    private val stack by lazy { ScreenStack(activity, nativeScreens(this)) { (activity as? WebActivity)?.opened("the native screen $it") } }

    @PluginMethod
    fun show(call: PluginCall) {
        val name = call.getString("name")
        if (name == null || !stack.has(name)) return call.reject("There is no native screen named $name")
        val params = call.getObject("params") ?: JSObject()
        activity.runOnUiThread {
            stack.show(name, params)
            call.resolve()
        }
    }

    /** The web app shows its first screen and no longer its logo, so Android's can go. */
    @PluginMethod
    fun ready(call: PluginCall) {
        activity.runOnUiThread {
            (activity as? WebActivity)?.opened("the web app")
            call.resolve()
        }
    }

    @PluginMethod
    fun hide(call: PluginCall) {
        val name = call.getString("name") ?: return call.reject("name is missing")
        activity.runOnUiThread {
            stack.hide(name)
            call.resolve()
        }
    }

    override fun load() {
        AppAppearance.load(context)
        resizeImages()
    }

    /** Has native screens load stored images in the size they show them, when that is turned on. */
    private fun resizeImages() {
        if (BuildConfig.IMAGE_RESIZING != "supabase") return
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components { add(ResizedImages(BuildConfig.SUPABASE_URL) { path, size -> rest().signedPhotoUrl(path, size) }) }
                .build()
        }
    }

    /** The theme chosen in the web app: "light", "dark" or "system". Native screens follow it. */
    @PluginMethod
    fun theme(call: PluginCall) {
        val theme = call.getString("theme")
        activity.runOnUiThread {
            AppAppearance.choose(context, theme)
            Log.i("CuroliaSettings", "The web app's theme is ${AppAppearance.choice.id}")
            call.resolve()
        }
    }

    override fun back() = notifyListeners("back", JSObject())

    override fun navigate(path: String) = notifyListeners("navigate", JSObject().put("path", path))

    private val asked = mutableMapOf<String, (Boolean, String?) -> Unit>()
    private var asks = 0

    /**
     * Leaves work to the web app that it already knows how to do, such as naming a place. [done]
     * hears on the main thread whether it worked.
     */
    override fun ask(what: String, data: JSONObject, done: (Boolean) -> Unit) =
        askForAnswer(what, data) { ok, _ -> done(ok) }

    /** As [ask], for a screen that shows the person the web app's own words when it did not work. */
    override fun askForAnswer(what: String, data: JSONObject, done: (Boolean, String?) -> Unit) {
        val id = (++asks).toString()
        asked[id] = done
        notifyListeners("ask", JSObject().put("id", id).put("what", what).put("data", data.toString()))
    }

    @PluginMethod
    fun answer(call: PluginCall) {
        val id = call.getString("id") ?: return call.reject("id is missing")
        val ok = call.getBoolean("ok", false) == true
        activity.runOnUiThread {
            asked.remove(id)?.invoke(ok, call.getString("message"))
            call.resolve()
        }
    }

    override fun rest() = SupabaseRest(
        BuildConfig.SUPABASE_URL,
        BuildConfig.SUPABASE_PUBLISHABLE_KEY,
        sessionStore(context),
    )
}
