package com.curolia.app.nav

import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.curolia.app.BuildConfig
import com.curolia.app.MainActivity
import com.curolia.app.data.ResizedImages
import com.curolia.app.data.SupabaseRest
import com.curolia.app.session.sessionStore
import com.curolia.app.ui.about.LicensesScreen
import com.curolia.app.ui.about.androidSoftware
import com.curolia.app.ui.about.TextRoute
import com.curolia.app.ui.about.parsePackages
import com.curolia.app.ui.about.rememberOpenLink
import com.curolia.app.ui.developers.ApiKeysRoute
import com.curolia.app.ui.developers.ApiKeysSource
import com.curolia.app.ui.developers.DevelopersScreen
import com.curolia.app.ui.developers.parseApiGroups
import com.curolia.app.ui.edit.PinEditRoute
import com.curolia.app.ui.edit.PinEditSource
import com.curolia.app.ui.invitation.InvitationRoute
import com.curolia.app.ui.list.ListMap
import com.curolia.app.ui.list.ListRoute
import com.curolia.app.ui.list.ListSource
import com.curolia.app.ui.list.parseOwner
import com.curolia.app.ui.map.MapSource
import com.curolia.app.ui.map.MapView
import com.curolia.app.ui.map.parseMapChoices
import com.curolia.app.ui.map.parseViews
import com.curolia.app.ui.mapsettings.GoogleMapsSource
import com.curolia.app.ui.mapsettings.MapCoverSource
import com.curolia.app.ui.mapsettings.MapPluginsSource
import com.curolia.app.ui.mapsettings.MapSettingsRoute
import com.curolia.app.ui.mapsettings.MapSettingsSource
import com.curolia.app.ui.mapsettings.MapSharingSource
import com.curolia.app.ui.mapsettings.PolarstepsSource
import com.curolia.app.ui.mapsettings.parseMapPlugins
import com.curolia.app.ui.map.MapRoute
import com.curolia.app.ui.map.OpenMap
import com.curolia.app.ui.map.PlaceSource
import com.curolia.app.ui.notifications.NotificationsRoute
import com.curolia.app.ui.notifications.NotificationsSource
import com.curolia.app.ui.pin.PinRoute
import com.curolia.app.ui.pin.PinSource
import com.curolia.app.ui.profile.ProfileRoute
import com.curolia.app.ui.profile.ProfileSource
import com.curolia.app.ui.settings.SettingsRoute
import com.curolia.app.ui.settings.SettingsSource
import com.curolia.app.ui.signin.ForgotPasswordRoute
import com.curolia.app.ui.signin.SignInRoute
import com.curolia.app.ui.signin.SignInTab
import com.curolia.app.ui.signin.WelcomeScreen
import com.curolia.app.ui.plugins.PluginSetupSource
import com.curolia.app.ui.plugins.PluginsRoute
import com.curolia.app.ui.plugins.parsePluginChoices
import com.curolia.app.ui.publicprofile.PublicProfileRoute
import com.curolia.app.ui.publicprofile.parsePublicProfile
import com.curolia.app.ui.whatsnew.WhatsNewRoute
import com.curolia.app.ui.whatsnew.WhatsNewSource
import com.curolia.app.ui.theme.AppAppearance
import com.curolia.app.ui.theme.CuroliaTheme
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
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
 * Draws a native screen over the web view while the web app is on that screen's route.
 *
 * The web app's router stays in charge of where the person is: it asks for a screen with `show`
 * when its route opens and `hide` when it closes or is covered. A native screen asks the router to move with
 * the `back` and `navigate` events. Android's back button already reaches the router.
 */
@CapacitorPlugin(name = "NativeScreen")
class NativeScreenPlugin : Plugin() {
    private class Shown(val params: MutableState<JSObject>, val view: ComposeView, val inFront: MutableState<Boolean>)

    private val shown = mutableMapOf<String, Shown>()

    /** The kept screen that was covered last, which is what lies below the screen in front. */
    private var covered: String? = null

    /** Whether the screen in front has moved aside and shows the kept screen below it. */
    private var peeking = false

    private fun screenBelow(): ScreenBelow? = covered?.let { name -> shown[name]?.let { ScreenBelow(name, it.view.visibility == View.VISIBLE) } }

    private fun peekBelow(show: Boolean): Boolean {
        peeking = show
        val below = shown[covered] ?: return false
        if (!below.inFront.value) below.view.visibility = if (show) View.VISIBLE else View.GONE
        return covered == "map"
    }

    @PluginMethod
    fun show(call: PluginCall) {
        val name = call.getString("name")
        val screen = screens[name] ?: return call.reject("There is no native screen named $name")
        val params = call.getObject("params") ?: JSObject()
        activity.runOnUiThread {
            val existing = shown[name]
            if (existing != null) {
                // The screen takes new params as it stands, so the map keeps its place.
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
                            CuroliaTheme { screen.content(state.value) }
                        }
                    }
                }
                activity.addContentView(
                    view,
                    ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
                )
                shown[name!!] = Shown(state, view, inFront)
            }
            (activity as? MainActivity)?.opened("the native screen $name")
            call.resolve()
        }
    }

    /** The web app shows its first screen and no longer its logo, so Android's can go. */
    @PluginMethod
    fun ready(call: PluginCall) {
        activity.runOnUiThread {
            (activity as? MainActivity)?.opened("the web app")
            call.resolve()
        }
    }

    @PluginMethod
    fun hide(call: PluginCall) {
        val name = call.getString("name") ?: return call.reject("name is missing")
        activity.runOnUiThread {
            if (screens[name]?.keep == true) {
                shown[name]?.let {
                    it.inFront.value = false
                    covered = name
                    // The web app hides this screen before it shows the next one. Drawn a moment
                    // longer, it is what shows between the two, not the web view underneath.
                    it.view.postDelayed({ if (!it.inFront.value && !peeking) it.view.visibility = View.GONE }, COVERED_MILLIS)
                }
            } else {
                remove(name)
            }
            call.resolve()
        }
    }

    private fun remove(name: String) {
        shown.remove(name)?.let { (it.view.parent as? ViewGroup)?.removeView(it.view) }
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

    private fun back() = notifyListeners("back", JSObject())

    private fun navigate(path: String) = notifyListeners("navigate", JSObject().put("path", path))

    private val asked = mutableMapOf<String, (Boolean, String?) -> Unit>()
    private var asks = 0

    /**
     * Leaves work to the web app that it already knows how to do, such as naming a place. [done]
     * hears on the main thread whether it worked.
     */
    private fun ask(what: String, data: JSONObject, done: (Boolean) -> Unit) =
        askForAnswer(what, data) { ok, _ -> done(ok) }

    /** As [ask], for a screen that shows the person the web app's own words when it did not work. */
    private fun askForAnswer(what: String, data: JSONObject, done: (Boolean, String?) -> Unit) {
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

    /**
     * @param keep Keep the screen as it is while another screen covers it, instead of building it
     *   again when the person comes back. For the map, which would lose its place.
     */
    private class Screen(val keep: Boolean = false, val content: @Composable (params: JSObject) -> Unit)

    /** Every native screen, by the name the web route asks for. Keep in step with `apps/mobile/parity.json`. */
    private val screens: Map<String, Screen> = mapOf(
        "notifications" to Screen {
            NotificationsRoute(
                source = NotificationsSource(rest()),
                onBack = ::back,
                onNavigate = ::navigate,
            )
        },
        "map" to Screen(keep = true) { params ->
            val open = OpenMap(
                id = params.getString("id")!!,
                name = params.getString("name")!!,
                emoji = params.getString("emoji"),
                style = params.getString("style")!!,
                path = params.getString("path")!!,
                views = parseViews(params.getString("views")),
            )
            val maps = remember(params.getString("maps")) { parseMapChoices(params.getString("maps") ?: "[]") }
            val source = remember { MapSource(rest()) }
            val places = remember { PlaceSource() }
            MapRoute(open, maps, source, places, canAdd = params.getString("canAdd") == "1", pinSource = remember { PinSource(rest()) }, timeline = params.getString("timeline") == "1", signedIn = params.getString("signedIn") == "1", person = params.getString("person"), avatar = params.getString("avatar"), unread = params.getString("unread")?.toIntOrNull() ?: 0, onAsk = ::ask, onNavigate = ::navigate)
        },
        // Kept, so that coming back from a pin finds the list where it was left.
        "blog" to Screen(keep = true) { params -> ListRoute(MapView.Blog, listMap(params), remember { ListSource(rest()) }, remember(params.getString("maps")) { parseMapChoices(params.getString("maps") ?: "[]") }, onNavigate = ::navigate) },
        "gallery" to Screen(keep = true) { params -> ListRoute(MapView.Gallery, listMap(params), remember { ListSource(rest()) }, remember(params.getString("maps")) { parseMapChoices(params.getString("maps") ?: "[]") }, onNavigate = ::navigate) },
        "pin" to Screen { params ->
            PinRoute(
                id = params.getString("id")!!,
                editPath = params.getString("edit"),
                pinsPath = params.getString("pins")!!,
                source = remember { PinSource(rest()) },
                onBack = ::back,
                onNavigate = ::navigate,
            )
        },
        "plugins" to Screen { params ->
            PluginsRoute(
                plugins = remember(params.getString("plugins")) { parsePluginChoices(params.getString("plugins") ?: "[]") },
                setupSource = remember { PluginSetupSource(rest()) },
                onAsk = ::askForAnswer,
                onBack = ::back,
            )
        },
        "publicProfile" to Screen { params ->
            PublicProfileRoute(
                profile = remember(params.getString("profile")) { parsePublicProfile(params.getString("profile")!!) },
                onAsk = ::askForAnswer,
                onBack = ::back,
                onNavigate = ::navigate,
            )
        },
        "text" to Screen { params -> TextRoute(params.getString("title") ?: "", params.getString("body") ?: "", onBack = ::back, onNavigate = ::navigate) },
        "licenses" to Screen { params ->
            val assets = LocalContext.current.assets
            LicensesScreen(
                software = remember { androidSoftware(assets) },
                packages = remember(params.getString("packages")) { parsePackages(params.getString("packages") ?: "[]") },
                onBack = ::back,
                onLink = rememberOpenLink(::navigate),
            )
        },
        "developers" to Screen { params ->
            DevelopersScreen(
                base = params.getString("base"),
                groups = remember(params.getString("groups")) { parseApiGroups(params.getString("groups") ?: "[]") },
                onBack = ::back,
                onLink = rememberOpenLink(::navigate),
            )
        },
        "apiKeys" to Screen { ApiKeysRoute(remember { ApiKeysSource(rest()) }, onBack = ::back, onLink = rememberOpenLink(::navigate)) },
        "whatsNew" to Screen { WhatsNewRoute(remember { WhatsNewSource(rest()) }, onBack = ::back, onNavigate = ::navigate) },
        "settings" to Screen { SettingsRoute(remember { SettingsSource(rest()) }, onAsk = ::askForAnswer, onBack = ::back) },
        "invitation" to Screen { params ->
            InvitationRoute(
                hasToken = params.getString("token") == "1",
                ready = params.getString("ready") == "1",
                onAsk = ::askForAnswer,
                onBack = ::back,
            )
        },
        "mapSettings" to Screen { params ->
            MapSettingsRoute(
                mapId = params.getString("id")!!,
                owner = params.getString("owner") == "1",
                link = params.getString("link")!!,
                plugins = params.getString("plugins")?.let { remember(it) { parseMapPlugins(it) } },
                source = remember { MapSettingsSource(rest()) },
                coverSource = remember { MapCoverSource(rest()) },
                sharingSource = remember { MapSharingSource(rest()) },
                pluginsSource = remember { MapPluginsSource(rest()) },
                polarsteps = remember { PolarstepsSource(rest()) },
                googleMaps = remember { GoogleMapsSource(rest()) },
                onAsk = ::ask,
                onBack = ::back,
            )
        },
        "profile" to Screen { params ->
            ProfileRoute(
                host = params.getString("host") ?: "",
                source = remember { ProfileSource(rest()) },
                onAsk = ::askForAnswer,
                onBack = ::back,
            )
        },
        "signIn" to Screen { params ->
            SignInRoute(
                start = if (params.getString("tab") == "signup") SignInTab.SignUp else SignInTab.SignIn,
                onAsk = ::askForAnswer,
                onBack = ::back,
                onNavigate = ::navigate,
            )
        },
        "welcome" to Screen {
            WelcomeScreen(onSignUp = { navigate("/login?tab=signup") }, onLogIn = { navigate("/login") })
        },
        "forgotPassword" to Screen { ForgotPasswordRoute(onAsk = ::askForAnswer, onBack = ::back) },
        "pinEdit" to Screen { params ->
            PinEditRoute(
                id = params.getString("id")!!,
                fullPath = params.getString("full")!!,
                mapPath = params.getString("map")!!,
                style = params.getString("style") ?: "",
                onAsk = ::ask,
                source = remember { PinEditSource(rest()) },
                onBack = ::back,
                onNavigate = ::navigate,
            )
        },
    )

    private fun listMap(params: JSObject) = ListMap(
        id = params.getString("id")!!,
        name = params.getString("name")!!,
        description = params.getString("description")?.trim()?.ifEmpty { null },
        path = params.getString("path")!!,
        views = parseViews(params.getString("views")),
        owner = params.getString("owner")?.let(::parseOwner),
    )

    private fun rest() = SupabaseRest(
        BuildConfig.SUPABASE_URL,
        BuildConfig.SUPABASE_PUBLISHABLE_KEY,
        sessionStore(context),
    )
}
