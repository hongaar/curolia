package com.curolia.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.curolia.app.data.SupabaseRest
import com.curolia.app.session.Passkeys
import com.curolia.app.session.PhonePasskeys
import com.curolia.app.ui.about.LicensesScreen
import com.curolia.app.ui.about.TextRoute
import com.curolia.app.ui.about.androidSoftware
import com.curolia.app.ui.about.parsePackages
import com.curolia.app.ui.about.rememberOpenLink
import com.curolia.app.ui.deleteaccount.DeleteAccountRoute
import com.curolia.app.ui.deleteaccount.DeleteAccountSource
import com.curolia.app.ui.developers.ApiKeysRoute
import com.curolia.app.ui.developers.ApiKeysSource
import com.curolia.app.ui.developers.DevelopersScreen
import com.curolia.app.ui.developers.parseApiGroups
import com.curolia.app.ui.edit.PinEditRoute
import com.curolia.app.ui.edit.PinEditSource
import com.curolia.app.ui.edit.PinExtrasSource
import com.curolia.app.ui.edit.parseMapChoices
import com.curolia.app.ui.edit.parsePluginIds
import com.curolia.app.ui.edit.parsePluginNames
import com.curolia.app.ui.invitation.InvitationRoute
import com.curolia.app.ui.list.ListAccount
import com.curolia.app.ui.list.ListMap
import com.curolia.app.ui.list.ListRoute
import com.curolia.app.ui.list.ListSource
import com.curolia.app.ui.list.parseOwner
import com.curolia.app.ui.map.MapRoute
import com.curolia.app.ui.map.MapSource
import com.curolia.app.ui.map.MapView
import com.curolia.app.ui.map.OpenMap
import com.curolia.app.ui.map.PlaceSource
import com.curolia.app.ui.map.parseMapChoices
import com.curolia.app.ui.map.ExploreSource
import com.curolia.app.ui.map.parseExplore
import com.curolia.app.ui.map.parseRouteLook
import com.curolia.app.ui.map.parseTerrain
import com.curolia.app.ui.map.parseViews
import com.curolia.app.ui.mapsettings.GoogleMapsSource
import com.curolia.app.ui.mapsettings.MapCoverSource
import com.curolia.app.ui.mapsettings.MapPluginsSource
import com.curolia.app.ui.mapsettings.MapSettingsRoute
import com.curolia.app.ui.mapsettings.MapSettingsSource
import com.curolia.app.ui.mapsettings.MapSharingSource
import com.curolia.app.ui.mapsettings.PolarstepsSource
import com.curolia.app.ui.mapsettings.parseMapPlugins
import com.curolia.app.ui.moderation.ModerationHost
import com.curolia.app.ui.moderation.ModerationSource
import com.curolia.app.ui.notifications.NotificationsRoute
import com.curolia.app.ui.notifications.NotificationsSource
import com.curolia.app.ui.pin.PinRoute
import com.curolia.app.ui.pin.PinSource
import com.curolia.app.ui.plugins.PluginSetupSource
import com.curolia.app.ui.plugins.PluginsRoute
import com.curolia.app.ui.plugins.parsePluginChoices
import com.curolia.app.ui.profile.ProfileRoute
import com.curolia.app.ui.profile.ProfileSource
import com.curolia.app.ui.publicprofile.FollowersSource
import com.curolia.app.ui.publicprofile.PublicProfileRoute
import com.curolia.app.ui.publicprofile.parsePublicProfile
import com.curolia.app.ui.search.SearchSource
import com.curolia.app.ui.settings.SettingsRoute
import com.curolia.app.ui.settings.SettingsSource
import com.curolia.app.ui.signin.ForgotPasswordRoute
import com.curolia.app.ui.tags.TagSource
import com.curolia.app.ui.signin.SignInRoute
import com.curolia.app.ui.signin.SignInTab
import com.curolia.app.ui.signin.WelcomeScreen
import com.curolia.app.ui.tour.Tour
import com.curolia.app.ui.tour.TourSeen
import com.curolia.app.ui.tour.parseTourPlugins
import com.curolia.app.ui.whatsnew.WhatsNewRoute
import com.curolia.app.ui.whatsnew.WhatsNewSource
import org.json.JSONObject

/** What a screen was opened with: text by name, as the web app passes it. */
class Params(private val json: JSONObject) {
    /** The text under [name], or null when there is none. */
    fun getString(name: String): String? = (json.opt(name) as? String)
}

/** What a native screen can ask of whoever shows it: the web app's router, or the app's own. */
interface ScreenHost {
    fun back()

    fun navigate(path: String)

    /** Leaves work to the host that it knows how to do, such as naming a place. [done] hears on the main thread whether it worked. */
    fun ask(what: String, data: JSONObject, done: (Boolean) -> Unit)

    /** As [ask], for a screen that shows the person the host's own words when it did not work. */
    fun askForAnswer(what: String, data: JSONObject, done: (Boolean, String?) -> Unit)

    fun rest(): SupabaseRest

    fun passkeys(): Passkeys
}

/**
 * @param keep Keep the screen as it is while another screen covers it, instead of building it
 *   again when the person comes back. For the map, which would lose its place.
 */
class Screen(val keep: Boolean = false, val content: @Composable (params: Params) -> Unit)

/** Every native screen, by the name its route asks for. Keep in step with `apps/mobile/parity.json`. */
fun nativeScreens(host: ScreenHost): Map<String, Screen> = screens(host).mapValues { (_, screen) ->
    // Every screen can report what someone else made, and block them.
    Screen(screen.keep) { params -> ModerationHost(remember { ModerationSource(host.rest()) }, host::askForAnswer) { screen.content(params) } }
}

private fun screens(host: ScreenHost): Map<String, Screen> = mapOf(
    "notifications" to Screen {
        NotificationsRoute(
            source = NotificationsSource(host.rest()),
            onBack = host::back,
            onNavigate = host::navigate,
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
            route = remember(params.getString("route")) { params.getString("route")?.let(::parseRouteLook) },
            terrain = remember(params.getString("terrain")) { params.getString("terrain")?.let(::parseTerrain) },
            labelsStyle = params.getString("labels"),
        )
        val maps = remember(params.getString("maps")) { parseMapChoices(params.getString("maps") ?: "[]") }
        val source = remember { MapSource(host.rest()) }
        val places = remember { PlaceSource() }
        // The welcome tour lies over the map for a person who has not seen it.
        val touring = params.getString("tour")?.let { !TourSeen.by(it) } == true
        Box(Modifier.fillMaxSize()) {
            MapRoute(open, maps, source, places, canAdd = params.getString("canAdd") == "1", pinSource = remember { PinSource(host.rest()) }, timeline = params.getString("timeline") == "1", searchSource = remember { SearchSource(host.rest()) }, exploreSetup = remember(params.getString("explore")) { params.getString("explore")?.let(::parseExplore) }, exploreSource = remember { ExploreSource(host.rest()) }, signedIn = params.getString("signedIn") == "1", person = params.getString("person"), avatar = params.getString("avatar"), unread = params.getString("unread")?.toIntOrNull() ?: 0, covered = touring, onAsk = host::ask, tagSource = remember { TagSource(host.rest()) }, owner = remember(params.getString("owner")) { params.getString("owner")?.let(::parseOwner) }, onNavigate = host::navigate)
            if (touring) NewPersonTour(params, open.name, host)
        }
    },
    // Kept, so that coming back from a pin finds the list where it was left.
    "blog" to Screen(keep = true) { params -> ListRoute(MapView.Blog, params, host) },
    "gallery" to Screen(keep = true) { params -> ListRoute(MapView.Gallery, params, host) },
    "pin" to Screen { params ->
        PinRoute(
            id = params.getString("id")!!,
            editPath = params.getString("edit"),
            pinsPath = params.getString("pins")!!,
            source = remember { PinSource(host.rest()) },
            onBack = host::back,
            onNavigate = host::navigate,
        )
    },
    "plugins" to Screen { params ->
        PluginsRoute(
            plugins = remember(params.getString("plugins")) { parsePluginChoices(params.getString("plugins") ?: "[]") },
            setupSource = remember { PluginSetupSource(host.rest()) },
            onAsk = host::askForAnswer,
            onBack = host::back,
        )
    },
    "publicProfile" to Screen { params ->
        PublicProfileRoute(
            profile = remember(params.getString("profile")) { parsePublicProfile(params.getString("profile")!!) },
            followers = remember { FollowersSource(host.rest()::rpc) },
            onAsk = host::askForAnswer,
            onBack = host::back,
            onNavigate = host::navigate,
        )
    },
    "text" to Screen { params -> TextRoute(params.getString("title") ?: "", params.getString("body") ?: "", onBack = host::back, onNavigate = host::navigate) },
    "licenses" to Screen { params ->
        val assets = LocalContext.current.assets
        LicensesScreen(
            software = remember { androidSoftware(assets) },
            packages = remember(params.getString("packages")) { parsePackages(params.getString("packages") ?: "[]") },
            onBack = host::back,
            onLink = rememberOpenLink(host::navigate),
        )
    },
    "developers" to Screen { params ->
        DevelopersScreen(
            base = params.getString("base"),
            groups = remember(params.getString("groups")) { parseApiGroups(params.getString("groups") ?: "[]") },
            onBack = host::back,
            onLink = rememberOpenLink(host::navigate),
        )
    },
    "apiKeys" to Screen { ApiKeysRoute(remember { ApiKeysSource(host.rest()) }, onBack = host::back, onLink = rememberOpenLink(host::navigate)) },
    "whatsNew" to Screen { WhatsNewRoute(remember { WhatsNewSource(host.rest()) }, onBack = host::back, onNavigate = host::navigate) },
    "settings" to Screen { SettingsRoute(remember { SettingsSource(host.rest()) }, remember { ModerationSource(host.rest()) }, onAsk = host::askForAnswer, onBack = host::back, passkeys = remember { if (PhonePasskeys.available) host.passkeys() else null }, onNavigate = host::navigate) },
    "deleteAccount" to Screen { DeleteAccountRoute(remember { DeleteAccountSource(host.rest()) }, onAsk = host::askForAnswer, onBack = host::back) },
    "invitation" to Screen { params ->
        InvitationRoute(
            hasToken = params.getString("token") == "1",
            ready = params.getString("ready") == "1",
            onAsk = host::askForAnswer,
            onBack = host::back,
        )
    },
    "mapSettings" to Screen { params ->
        MapSettingsRoute(
            mapId = params.getString("id")!!,
            owner = params.getString("owner") == "1",
            link = params.getString("link")!!,
            plugins = params.getString("plugins")?.let { remember(it) { parseMapPlugins(it) } },
            source = remember { MapSettingsSource(host.rest()) },
            coverSource = remember { MapCoverSource(host.rest()) },
            sharingSource = remember { MapSharingSource(host.rest()) },
            pluginsSource = remember { MapPluginsSource(host.rest()) },
            polarsteps = remember { PolarstepsSource(host.rest()) },
            googleMaps = remember { GoogleMapsSource(host.rest()) },
            onAsk = host::ask,
            onBack = host::back,
        )
    },
    "profile" to Screen { params ->
        ProfileRoute(
            host = params.getString("host") ?: "",
            source = remember { ProfileSource(host.rest()) },
            onAsk = host::askForAnswer,
            onBack = host::back,
        )
    },
    "signIn" to Screen { params ->
        SignInRoute(
            start = if (params.getString("tab") == "signup") SignInTab.SignUp else SignInTab.SignIn,
            onAsk = host::askForAnswer,
            onBack = host::back,
            onNavigate = host::navigate,
        )
    },
    "welcome" to Screen {
        WelcomeScreen(onSignUp = { host.navigate("/login?tab=signup") }, onLogIn = { host.navigate("/login") })
    },
    "forgotPassword" to Screen { ForgotPasswordRoute(onAsk = host::askForAnswer, onBack = host::back) },
    "pinEdit" to Screen { params ->
        PinEditRoute(
            id = params.getString("id")!!,
            mapPath = params.getString("map")!!,
            style = params.getString("style") ?: "",
            ownsMap = params.getString("owner") == "1",
            onAsk = host::ask,
            source = remember { PinEditSource(host.rest()) },
            extraSource = remember { PinExtrasSource(host.rest()) },
            maps = remember(params.getString("maps")) { parseMapChoices(params.getString("maps")) },
            plugins = remember(params.getString("pluginsOn")) { parsePluginIds(params.getString("pluginsOn")) },
            pluginNames = remember(params.getString("pluginNames")) { parsePluginNames(params.getString("pluginNames")) },
            tagSource = remember { TagSource(host.rest()) },
            onBack = host::back,
            onNavigate = host::navigate,
        )
    },
)

/** The blog or the gallery, with what both take from the address. */
@Composable
private fun ListRoute(view: MapView, params: Params, host: ScreenHost) = ListRoute(
    view,
    listMap(params),
    remember { ListSource(host.rest()) },
    remember(params.getString("maps")) { parseMapChoices(params.getString("maps") ?: "[]") },
    account = listAccount(params),
    canEdit = params.getString("canAdd") == "1",
    tagSource = remember { TagSource(host.rest()) },
    onAsk = host::ask,
    onNavigate = host::navigate,
)

/** The welcome tour over a screen, for a person who has not seen it ([Resolver] says who). */
@Composable
private fun NewPersonTour(params: Params, mapName: String?, host: ScreenHost) {
    val person = params.getString("tour") ?: return
    if (TourSeen.by(person)) return
    val plugins = remember(params.getString("tourPlugins")) { parseTourPlugins(params.getString("tourPlugins")) }
    Tour(mapName, plugins, onDone = { explorePlugins ->
        TourSeen.done(person)
        host.ask("tourDone", JSONObject()) {}
        if (explorePlugins) host.navigate("/plugins")
    })
}

private fun listMap(params: Params) = ListMap(
    id = params.getString("id")!!,
    name = params.getString("name")!!,
    description = params.getString("description")?.trim()?.ifEmpty { null },
    path = params.getString("path")!!,
    views = parseViews(params.getString("views")),
    owner = params.getString("owner")?.let(::parseOwner),
    emoji = params.getString("emoji"),
)

private fun listAccount(params: Params) = ListAccount(
    signedIn = params.getString("signedIn") == "1",
    person = params.getString("person"),
    avatar = params.getString("avatar"),
    unread = params.getString("unread")?.toIntOrNull() ?: 0,
)

