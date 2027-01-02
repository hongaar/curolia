package com.curolia.app.nav

import java.net.URLDecoder

/** The three looks of a map, as they stand in an address. */
enum class MapLook(val segment: String) { Map("map"), Blog("blog"), Gallery("gallery") }

/**
 * Where an address of the app leads. The addresses are the web app's (`App.tsx` and
 * `app-shell-routes.tsx` in `apps/web`), so a link means the same on the web and in the app;
 * change both together.
 */
sealed interface Route {
    /** `/`: the welcome, or the person's map once signed in. */
    data object Root : Route

    data class SignIn(val signUp: Boolean) : Route

    data object ForgotPassword : Route

    /** Contact, privacy, terms, open source and how to delete an account, by the name of their file in `packages/site/content/texts`. */
    data class Text(val page: String) : Route

    data object Licenses : Route

    data object Developers : Route

    data object ApiKeys : Route

    data object Profile : Route

    data object Settings : Route

    data object DeleteAccount : Route

    data object Plugins : Route

    data object Notifications : Route

    data class Invitation(val token: String?) : Route

    data object WhatsNew : Route

    /** A map's bare address, which leads to the look that map opens with. */
    data class MapHome(val profile: String, val map: String) : Route

    data class MapView(val profile: String, val map: String, val look: MapLook) : Route

    data class MapSettings(val profile: String, val map: String) : Route

    data class Pin(val profile: String, val map: String, val pin: String) : Route

    data class PinEdit(val profile: String, val map: String, val pin: String) : Route

    data class PublicProfile(val profile: String) : Route

    /** An address the app has no screen for, such as the pages the emails link to: it opens in the browser. */
    data class Outside(val path: String) : Route
}

/** An address split into its path and what follows the question mark. */
data class Address(val path: String, val query: Map<String, String>) {
    companion object {
        fun parse(address: String): Address {
            val withoutHash = address.substringBefore('#')
            val path = withoutHash.substringBefore('?').trimEnd('/').ifEmpty { "/" }
            val query = withoutHash.substringAfter('?', "").split('&').filter { it.isNotEmpty() }.associate {
                decode(it.substringBefore('=')) to decode(it.substringAfter('=', ""))
            }
            return Address(path, query)
        }
    }
}

private fun decode(text: String) = runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)

private val textPages = mapOf("contact" to "contact", "privacy" to "privacy", "terms" to "terms", "open-source" to "open-source", "delete-account" to "delete-account")

/** First parts of an address that are pages of the app, so never a person's profile (`profile-route.ts`). */
private val notProfiles = setOf(
    "for", "stories", "profile", "settings", "plugins", "notifications", "invitations", "whats-new", "map", "pins",
    "login", "signup", "forgot-password", "reset-password", "confirm-email", "contact", "privacy", "terms",
    "open-source", "delete-account", "plugins-overview", "licenses", "developers", "reports",
)

/** First parts of an address that the site answers with something other than the web app. */
private val notTheApp = setOf("admin", "api", "cms-preview")

/**
 * Whether a link to the site belongs in the browser: pages without a screen here, such as those
 * the emails link to, files, and the way back from linking a plugin's account on the website. The
 * manifest leaves the same addresses out of the links that open the app, so change both together.
 */
fun opensOnWebsite(address: String): Boolean =
    "plugin_oauth" in Address.parse(address).query || routeOf(address) is Route.Outside

/** Where [address] leads. */
fun routeOf(address: String): Route {
    val parsed = Address.parse(address)
    val parts = parsed.path.split('/').filter { it.isNotEmpty() }.map { decode(it).trim() }
    val outside = Route.Outside(address)
    if (parts.isEmpty()) return Route.Root
    val first = parts[0].lowercase()
    // No name in an address has a dot, so that is a file, such as `/licenses.txt`.
    if (first in notTheApp || '.' in parts.last()) return outside
    if (parts.size == 1) {
        return when (first) {
            "login" -> Route.SignIn(signUp = parsed.query["tab"] == "signup")
            "signup" -> Route.SignIn(signUp = true)
            "forgot-password" -> Route.ForgotPassword
            "licenses" -> Route.Licenses
            "developers" -> Route.Developers
            "profile" -> Route.Profile
            "settings" -> Route.Settings
            "plugins" -> Route.Plugins
            "notifications" -> Route.Notifications
            "invitations" -> Route.Invitation(parsed.query["token"]?.ifEmpty { null })
            "whats-new" -> Route.WhatsNew
            in textPages -> Route.Text(textPages.getValue(first))
            in notProfiles -> outside
            else -> Route.PublicProfile(parts[0])
        }
    }
    if (parts.size == 2) {
        return when {
            first == "developers" && parts[1] == "keys" -> Route.ApiKeys
            first == "settings" && parts[1] == "delete-account" -> Route.DeleteAccount
            first == "settings" && (parts[1] == "plugins" || parts[1] == "connectors") -> Route.Plugins
            first in notProfiles -> outside
            else -> Route.MapHome(parts[0], parts[1])
        }
    }
    if (first in notProfiles) return outside
    val (profile, map) = parts
    return when {
        parts.size == 3 && parts[2] == "settings" -> Route.MapSettings(profile, map)
        parts.size == 3 -> MapLook.entries.firstOrNull { it.segment == parts[2] }?.let { Route.MapView(profile, map, it) } ?: outside
        parts.size == 4 && parts[2] == "pin" -> Route.Pin(profile, map, parts[3])
        parts.size == 5 && parts[2] == "pin" && parts[4] == "edit" -> Route.PinEdit(profile, map, parts[3])
        else -> outside
    }
}
