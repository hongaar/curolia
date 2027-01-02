package com.curolia.app.nav

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import com.curolia.app.data.SignedOutException
import com.curolia.app.data.SupabaseRest
import com.curolia.app.session.Auth
import com.curolia.app.session.PasskeyOffer
import com.curolia.app.session.PasskeyResult
import com.curolia.app.session.Passkeys
import com.curolia.app.ui.signin.PasskeyOfferSheet
import com.curolia.app.ui.theme.AppAppearance
import com.curolia.app.ui.theme.CuroliaTheme
import com.curolia.app.ui.tour.TourSeen
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.Executors
import org.json.JSONObject

/** Passes the check that a person is not a robot, where the project asks for one. */
interface Captcha {
    /** Calls [then] on the main thread with a token, or with null when the check did not pass. */
    fun pass(then: (token: String?) -> Unit)

    /** For a project without such a check: every request goes without a token. */
    object None : Captcha {
        override fun pass(then: (String?) -> Unit) = then(null)
    }
}

/**
 * The app's own router: it keeps where the person is and was, works out what each address
 * shows ([Resolver]), puts that screen in front ([ScreenStack]) and does the work screens leave
 * to it ([Work], [Auth]). Call it on the main thread.
 */
class Navigator(
    private val activity: ComponentActivity,
    private val rest: SupabaseRest,
    private val maps: MapDirectory,
    private val resolver: Resolver,
    private val work: Work,
    private val auth: Auth,
    private val passkeys: Passkeys,
    /** Null on a phone that has no passkeys, where nobody is asked to add one. */
    private val passkeyOffer: PasskeyOffer? = null,
    /** The site people's links start with, such as `https://curolia.com`. */
    private val siteOrigin: String,
    private val captcha: Captcha = Captcha.None,
    /** Forgets everything the app read for the person who was signed in. */
    private val forget: () -> Unit = {},
    private val onSignedIn: () -> Unit = {},
    /** The person signs out; called off the main thread, while the session still works. */
    private val onSigningOut: () -> Unit = {},
    /** The person turned push notifications on. */
    private val onPushWanted: () -> Unit = {},
    /** The person chose another theme. */
    private val onTheme: () -> Unit = {},
    onShown: (name: String) -> Unit = {},
) : ScreenHost {
    private val history = BackStack("/")
    private val screens = ScreenStack(activity, nativeScreens(this), onShown)
    private val background = Executors.newCachedThreadPool()
    private val main = Handler(Looper.getMainLooper())

    /** The person who is being asked to add a passkey, in a sheet over whatever screen is up. */
    private val offering = mutableStateOf<String?>(null)

    /** The person to ask once the welcome tour is over. */
    private var offerAfterTour: String? = null

    init {
        // The sheet is a window of its own, so this view only holds it and takes no room.
        val holder = ComposeView(activity).apply {
            setContent {
                CuroliaTheme {
                    val person = offering.value
                    if (person != null) {
                        PasskeyOfferSheet(
                            passkeys,
                            onAdded = {
                                offering.value = null
                                say("Passkey added")
                            },
                            onNotNow = {
                                passkeyOffer?.declined(person)
                                offering.value = null
                            },
                        )
                    }
                }
            }
        }
        activity.addContentView(holder, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** The screen in front, by its name. */
    private var front: String? = null

    /** What each address showed last, so going back to it, or to it again, shows at once; it is then read again for what changed. */
    private val seen = mutableMapOf<String, Resolved.Show>()

    /** Counts the addresses that were opened, so a late answer for an earlier one is dropped. */
    private var opens = 0

    init {
        activity.onBackPressedDispatcher.addCallback(activity, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = back()
        })
    }

    /** Starts at [address], forgetting where the person was: when the app opens, or a link into it is tapped. */
    fun start(address: String) {
        history.restart(address)
        open()
    }

    override fun rest(): SupabaseRest = rest

    override fun passkeys(): Passkeys = passkeys

    /**
     * The person's notifications changed: a map, blog or gallery in front is read again for the
     * number on its account button. Other screens do not show it, and get it when they come back.
     */
    fun notificationsChanged() {
        if (front in MAP_LOOKS) open()
    }

    /**
     * Makes a pin from text another app shared, when it holds a link that names a place
     * (`useNativeShareLink` on the web). It goes on the map that is open, else on the person's own.
     */
    fun shared(text: String) {
        val url = Regex("https?://\\S+").find(text)?.value ?: return say("No link found in shared content.")
        val open = front?.takeIf { it in MAP_LOOKS }?.let(screens::params)?.takeIf { it.optString("canAdd") == "1" && it.has("id") && it.has("path") }
        inBackground({
            runCatching {
                val map = open ?: maps.home()?.let { JSONObject().put("id", it.id).put("path", it.path) } ?: throw NotDone("Sign in to add a pin from a link.")
                work.run("sharedLink", JSONObject().put("url", url), map)
            }
        }) { result ->
            val problem = result.exceptionOrNull()
            if (problem != null) {
                Log.w("CuroliaWork", "Could not make a pin of a shared link", problem)
                say((problem as? NotDone)?.message ?: "Could not create pin from link.")
            }
            result.getOrNull()?.goTo?.let(::navigate)
        }
    }

    private fun say(words: String) = Toast.makeText(activity, words, Toast.LENGTH_LONG).show()

    override fun navigate(path: String) {
        if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(path)) return outside(path)
        val to = routeOf(path)
        when {
            // The looks of a map, and the maps themselves, are one place: going from one to another is no step to go back over.
            routeOf(history.current).isBase() && to.isBase() -> history.go(path, replace = true)
            // So are the pins of a map: back from a pin that was swiped to leads to the map, blog or gallery.
            besideEachOther(routeOf(history.current), to) -> history.go(path, replace = true)
            // Back to the map the person came from, as after deleting a pin: what was opened over it is left behind.
            to.isBase() && history.all.firstOrNull()?.let { mapOf(routeOf(it)) } == mapOf(to) && mapOf(to) != null -> history.restart(path)
            else -> history.go(path, replace = false)
        }
        open()
    }

    override fun back() {
        if (history.back()) return open()
        val parent = parentOf(history.current) ?: return activity.finish()
        start(parent)
    }

    override fun ask(what: String, data: JSONObject, done: (Boolean) -> Unit) = askForAnswer(what, data) { ok, _ -> done(ok) }

    override fun askForAnswer(what: String, data: JSONObject, done: (Boolean, String?) -> Unit) {
        when (what) {
            "setTheme" -> {
                AppAppearance.choose(activity, data.optString("theme"))
                onTheme()
                Log.i("CuroliaSettings", "The app's theme is ${AppAppearance.choice.id}")
                done(true, null)
            }
            "signIn", "signUp" -> captcha.pass { token ->
                val (email, password) = data.optString("email") to data.optString("password")
                inBackground({ if (what == "signIn") auth.signIn(email, password, token) else auth.signUp(email, password, token) }) { problem ->
                    done(problem == null, problem)
                    if (problem == null && auth.signedIn()) {
                        signedIn()
                        offerPasskey()
                    }
                }
            }
            "signInWithPasskey" -> captcha.pass { token ->
                inBackground({ passkeys.signIn(token) }) { result ->
                    done(result == PasskeyResult.Done, (result as? PasskeyResult.Refused)?.words)
                    if (result == PasskeyResult.Done) signedIn()
                }
            }
            "resetPassword" -> captcha.pass { token ->
                inBackground({ auth.resetPassword(data.optString("email"), token) }) { problem -> done(problem == null, problem) }
            }
            "changePassword" -> inBackground({
                auth.changePassword(data.optString("currentPassword"), data.optString("newPassword"), data.optString("confirmPassword"))
            }) { problem -> done(problem == null, problem) }
            "signInFirst" -> {
                navigate("/login?next=" + URLEncoder.encode(history.current, "UTF-8"))
                done(true, null)
            }
            "enablePush" -> {
                onPushWanted()
                done(true, null)
            }
            "signOut" -> inBackground({
                onSigningOut()
                auth.signOut()
            }) {
                done(true, null)
                forgetPerson()
                start("/")
            }
            else -> {
                val params = front?.let(screens::params) ?: JSONObject()
                inBackground({ runCatching { work.run(what, data, params) } }) { result ->
                    if (what == "tourDone" && offerAfterTour != null) {
                        offering.value = offerAfterTour?.takeIf { it == passkeys.person() }
                        offerAfterTour = null
                    }
                    val problem = result.exceptionOrNull()
                    if (problem != null) Log.w("CuroliaWork", "Could not do $what", problem)
                    done(problem == null, (problem as? NotDone)?.message)
                    result.getOrNull()?.let { finished ->
                        // What was seen of people before is no longer what the person may see.
                        if (what in CHANGES_WHO_IS_SEEN) seen.clear()
                        val next = finished.goTo
                        if (next != null && finished.fresh) {
                            start(next)
                        } else if (next != null) {
                            history.go(next, finished.replace)
                            open()
                        } else if (what in REREAD_AFTER) {
                            open()
                        }
                    }
                }
            }
        }
    }

    /** After a sign in the person goes where they were headed, or to their map. */
    private fun signedIn() {
        val next = Address.parse(history.current).query["next"]?.takeIf { it.startsWith("/") && !it.startsWith("//") }
        forgetPerson()
        onSignedIn()
        start(next ?: "/")
    }

    /**
     * Asks the person who just typed their password to add a passkey, while their account has none.
     * A new person first gets the welcome tour, and the question when they are through it.
     */
    private fun offerPasskey() {
        val offer = passkeyOffer ?: return
        val person = passkeys.person()?.takeIf(offer::due) ?: return
        inBackground({
            val toured = runCatching { resolver.account()?.toured }.getOrNull()
            toured to passkeys.list()
        }) { (toured, list) ->
            if (toured == null || list == null || list.isNotEmpty() || passkeys.person() != person) return@inBackground
            if (toured || TourSeen.by(person)) offering.value = person else offerAfterTour = person
        }
    }

    private fun forgetPerson() {
        maps.forget()
        seen.clear()
        forget()
        screens.clear()
        front = null
    }

    private fun open() {
        val address = history.current
        val serial = ++opens
        seen[address]?.let { put(it.screen, it.params) }
        inBackground({
            try {
                resolver.resolve(address)
            } catch (error: SignedOutException) {
                Resolved.Redirect("/login")
            } catch (error: IOException) {
                Log.w("CuroliaNav", "Could not open $address", error)
                Resolved.Missing("Could not load this. Check your connection and try again.")
            }
        }) { resolved -> if (serial == opens) show(address, resolved) }
    }

    private fun show(address: String, resolved: Resolved) {
        Log.i("CuroliaNav", "$address is ${resolved.javaClass.simpleName}${(resolved as? Resolved.Show)?.let { " " + it.screen } ?: ""}")
        when (resolved) {
            is Resolved.Show -> {
                seen[address] = resolved
                put(resolved.screen, resolved.params)
            }
            is Resolved.Redirect -> {
                history.go(resolved.address, replace = true)
                open()
            }
            is Resolved.Outside -> {
                activity.openInBrowser(Uri.parse(siteOrigin + resolved.address))
                // The app stays where it was; with nothing up yet, that is the start.
                if (!history.back()) history.restart("/")
                if (front == null) open()
            }
            is Resolved.Missing -> put("text", JSONObject().put("title", "Nothing here").put("body", resolved.what))
        }
    }

    /** Puts a screen in front. The one before it is told first, so the new one knows what it covers, and stays drawn until the new one is. */
    private fun put(name: String, params: JSONObject) {
        val before = front
        if (before != null && before != name) screens.hide(before)
        screens.show(name, params)
        front = name
    }

    private fun outside(address: String) {
        // A phone without a browser or mail app has nothing to open it with.
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
    }

    private fun <T> inBackground(work: () -> T, then: (T) -> Unit) {
        background.execute {
            val result = work()
            main.post { if (!activity.isDestroyed) then(result) }
        }
    }

    private companion object {
        /** Work after which the screen in front is opened with what is true now. */
        val MAP_LOOKS = setOf("map", "blog", "gallery")
        val REREAD_AFTER = setOf("mapChanged", "profileChanged", "pluginChanged", "setPluginEnabled", "pinsImported", "toggleFollow", "blockProfile", "unblockProfile")
        val CHANGES_WHO_IS_SEEN = setOf("blockProfile", "unblockProfile")
    }
}

/** Whether a route is one of the looks of a map, which lie at the bottom with the other screens stacked over them. */
internal fun Route.isBase(): Boolean = this is Route.MapView || this is Route.MapHome || this is Route.Root

/** Whether both routes are pins of one map, which a person swipes between. */
internal fun besideEachOther(one: Route, other: Route): Boolean =
    one is Route.Pin && other is Route.Pin && one.profile.equals(other.profile, ignoreCase = true) && one.map.equals(other.map, ignoreCase = true)

/** The map a look of a map belongs to, as the two first parts of its address; null for any other route. */
internal fun mapOf(route: Route): Pair<String, String>? = when (route) {
    is Route.MapView -> route.profile.lowercase() to route.map.lowercase()
    is Route.MapHome -> route.profile.lowercase() to route.map.lowercase()
    else -> null
}

/**
 * Where "back" leads from an address that was opened with nothing before it, as from a link:
 * a pin's map, and the start for the rest. Null where back leaves the app.
 */
internal fun parentOf(address: String): String? = when (val route = routeOf(address)) {
    is Route.Pin -> "/${route.profile}/${route.map}/map"
    is Route.PinEdit -> "/${route.profile}/${route.map}/pin/${route.pin}"
    is Route.MapSettings -> "/${route.profile}/${route.map}"
    Route.ForgotPassword -> "/login"
    else -> if (route.isBase()) null else "/"
}
