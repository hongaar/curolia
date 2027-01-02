package com.curolia.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.curolia.app.data.Changes
import com.curolia.app.data.LiveNotifications
import com.curolia.app.data.ResizedImages
import com.curolia.app.data.SignedPhotos
import com.curolia.app.data.SupabaseRest
import com.curolia.app.nav.BuiltContent
import com.curolia.app.nav.Captcha
import com.curolia.app.nav.LastMap
import com.curolia.app.nav.MapDirectory
import com.curolia.app.nav.Navigator
import com.curolia.app.nav.Resolver
import com.curolia.app.nav.Work
import com.curolia.app.nav.openInBrowser
import com.curolia.app.nav.opensOnWebsite
import com.curolia.app.push.Push
import com.curolia.app.push.createChannel
import com.curolia.app.push.forgetTap
import com.curolia.app.push.tappedNotification
import com.curolia.app.report.Crashes
import com.curolia.app.session.Auth
import com.curolia.app.session.OfferStorage
import com.curolia.app.session.PasskeyOffer
import com.curolia.app.session.Passkeys
import com.curolia.app.session.PhonePasskeys
import com.curolia.app.session.SupabaseAuthSend
import com.curolia.app.session.TurnstileCaptcha
import com.curolia.app.session.sessionStore
import com.curolia.app.ui.form.UnsavedEdits
import com.curolia.app.ui.list.readPinId
import com.curolia.app.ui.notifications.NotificationsSource
import com.curolia.app.ui.showStagingHint
import com.curolia.app.ui.theme.AppAppearance
import com.curolia.app.ui.theme.Appearance
import kotlin.concurrent.thread

/**
 * The app: every screen is native, and [Navigator] is its router. It starts at the address of
 * the link that opened it, or at the start, which leads to the person's map or the welcome.
 */
class MainActivity : ComponentActivity() {
    private val startedAt = SystemClock.elapsedRealtime()
    private var opening = true
    private lateinit var navigator: Navigator
    private lateinit var rest: SupabaseRest
    private lateinit var live: LiveNotifications

    /** Takes Android's opening screen with the logo away, once the first screen is up. */
    private fun opened(what: String) {
        if (!opening) return
        opening = false
        Log.i("CuroliaLaunch", "Opened with $what after ${SystemClock.elapsedRealtime() - startedAt} ms")
        // Android asks again when it draws a frame, which nothing may cause by itself.
        window.decorView.invalidate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { opening }
        Handler(Looper.getMainLooper()).postDelayed({ opened("nothing ready yet") }, OPENING_MILLIS)
        // Screens draw behind the system's bars and keep clear of them themselves.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        super.onCreate(savedInstanceState)
        if (handToBrowser(intent)) return finish()

        Crashes.install(this, BuildConfig.BUGSINK_DSN, "curolia@${BuildConfig.VERSION_NAME}", BuildConfig.DEBUG)
        AppAppearance.load(this)
        styleBars()
        val session = sessionStore(this)
        rest = SupabaseRest(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY, session)
        resizeImages(rest)
        val maps = MapDirectory(rest, RememberedMap(this))
        val content = BuiltContent { assets.open("content.json").bufferedReader().use { it.readText() } }
        createChannel(this)
        val push = Push(this, rest)
        val send = SupabaseAuthSend(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY)
        live = LiveNotifications(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY, session::fresh) {
            runOnUiThread {
                Changes.notificationsChanged()
                navigator.notificationsChanged()
            }
        }
        navigator = Navigator(
            activity = this,
            rest = rest,
            maps = maps,
            resolver = Resolver(rest, maps, BuildConfig.SITE_ORIGIN, content, ::readPinId),
            work = Work(rest, maps),
            auth = Auth(session, BuildConfig.SITE_ORIGIN, send),
            passkeys = Passkeys(session, PhonePasskeys(this), send),
            passkeyOffer = if (PhonePasskeys.available) PasskeyOffer(OfferAnswers(this)) else null,
            siteOrigin = BuildConfig.SITE_ORIGIN,
            captcha = if (BuildConfig.TURNSTILE_SITE_KEY.isEmpty()) Captcha.None else TurnstileCaptcha(this, BuildConfig.TURNSTILE_SITE_KEY, BuildConfig.SITE_ORIGIN),
            forget = {
                Changes.pinsChanged()
                SignedPhotos.forget()
                live.stop()
            },
            onSignedIn = {
                push.enableIfWanted()
                live.restart()
            },
            onSigningOut = push::disable,
            onPushWanted = push::enableIfWanted,
            onTheme = ::styleBars,
            onShown = { opened("the native screen $it") },
        )
        push.enableIfWanted()
        // Android gives an activity it starts again, or opens from the recent apps, its old intent.
        val fresh = savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
        navigator.start((if (fresh) tapped(intent) else null) ?: addressOf(intent) ?: "/")
        share(intent)
        if (BuildConfig.STAGING) showStagingHint(this)
    }

    /** Notifications are heard live while the app is on screen. */
    override fun onStart() {
        super.onStart()
        live.start()
    }

    override fun onStop() {
        live.stop()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (handToBrowser(intent)) return
        setIntent(intent)
        (tapped(intent) ?: addressOf(intent))?.let { address -> UnsavedEdits.leave { navigator.start(address) } }
        share(intent)
    }

    /** Dark clock and icons in the system's bars over the light theme, and light ones over the dark theme. */
    private fun styleBars() {
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val dark = when (AppAppearance.choice) {
            Appearance.Dark -> true
            Appearance.Light -> false
            Appearance.System -> night
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    /** The manifest has the activity keep running when the phone turns dark or light. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        styleBars()
    }

    /** The address of the notification that was tapped, which then counts as read. */
    private fun tapped(intent: Intent): String? {
        val notification = tappedNotification(intent) ?: return null
        forgetTap(intent)
        notification.id?.let { id ->
            thread {
                runCatching { NotificationsSource(rest).markRead(id) }
                    .onFailure { Log.w("CuroliaPush", "Could not mark the notification as read", it) }
            }
        }
        return notification.address
    }

    /** Opens a link to a page of the site that the app has no screen for in the browser; whether it did. */
    private fun handToBrowser(intent: Intent?): Boolean {
        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data?.takeIf { it.scheme == "https" } ?: return false
        if (!opensOnWebsite(addressOf(intent) ?: return false)) return false
        openInBrowser(link)
        return true
    }

    /** The address a link into the app means, such as the way back from linking a plugin's account. */
    private fun addressOf(intent: Intent?): String? {
        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return null
        // In `com.curolia.app://plugins?x=1` the first part of the address is the link's host.
        val path = if (link.scheme == "https" || link.scheme == "http") link.path.orEmpty() else "/" + link.host.orEmpty() + link.path.orEmpty()
        return path.ifEmpty { "/" } + (link.encodedQuery?.let { "?$it" } ?: "")
    }

    /** Text another app shared with this one, such as a link from a maps app. */
    private fun share(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type?.startsWith("text/") != true) return
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        // Turning the phone starts the activity again with the same intent.
        intent.action = null
        if (text.isNotEmpty()) UnsavedEdits.leave { navigator.shared(text) }
    }

    /** Has screens load stored images in the size they show them, when that is turned on. */
    private fun resizeImages(rest: SupabaseRest) {
        if (BuildConfig.IMAGE_RESIZING != "supabase") return
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components { add(ResizedImages(BuildConfig.SUPABASE_URL) { path, size -> rest.signedPhotoUrl(path, size) }) }
                .build()
        }
    }

    private companion object {
        /** The logo shows at most this long, so that a first screen that fails to load is not hidden by it. */
        const val OPENING_MILLIS = 8000L
    }
}

/** The map the person had open last, kept on the phone. */
private class RememberedMap(context: Context) : LastMap {
    private val preferences = context.applicationContext.getSharedPreferences("maps", Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString("last", null)

    override fun write(id: String) = preferences.edit().putString("last", id).apply()
}

/** What people answered when asked to add a passkey, kept on the phone. */
private class OfferAnswers(context: Context) : OfferStorage {
    private val preferences = context.applicationContext.getSharedPreferences("passkey-offer", Context.MODE_PRIVATE)

    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String) = preferences.edit().putString(key, value).apply()
}
