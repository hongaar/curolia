package com.curolia.app.nav

import java.net.URLEncoder
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** What the app does with an address. */
sealed interface Resolved {
    /** Shows the native screen [screen] with what it needs, as text by name. */
    data class Show(val screen: String, val params: JSONObject = JSONObject()) : Resolved

    /** The address stands for another one, which takes its place. */
    data class Redirect(val address: String) : Resolved

    /** Nothing in the app is at the address: it opens in the phone's browser. */
    data class Outside(val address: String) : Resolved

    /** The address is of the app but leads to nothing the person may see. */
    data class Missing(val what: String) : Resolved
}

/** What the app shows that is written in the repository, not in the database: see `android-content.ts` in `apps/web`. */
interface Content {
    /** A text page's `title` and `body`, by the name in its address; null when there is no such page. */
    fun text(page: String): JSONObject?

    /** The API docs: their `base` address and `groups` of endpoints. */
    fun developers(): JSONObject

    /** Every plugin that works: `id`, `name`, `description`, `experimental`, `tint` (its icon is one color, to be drawn in the text's), and `mapSettings` for one with a part in a map's settings. */
    fun plugins(): List<JSONObject>

    /** What the map draws over its tiles, as the web draws it: the `satelliteLabels` style, the `terrain` and the `route`. */
    fun map(): JSONObject

    /** The Explore chips of every plugin (`categories`), how many show first (`teaser`) and how results are drawn (`look`). */
    fun explore(): JSONObject? = null
}

/** [Content] from the file the app is built with. */
class BuiltContent(private val read: () -> String) : Content {
    private val all by lazy { JSONObject(read()) }

    override fun text(page: String): JSONObject? = all.getJSONObject("texts").optJSONObject(page)

    override fun developers(): JSONObject = all.getJSONObject("developers")

    override fun plugins(): List<JSONObject> = all.getJSONArray("plugins").let { list -> (0 until list.length()).map(list::getJSONObject) }

    override fun map(): JSONObject = all.optJSONObject("map") ?: JSONObject()

    override fun explore(): JSONObject? = all.optJSONObject("explore")
}

/** The signed-in person as the account button shows them. */
data class Account(
    val name: String?,
    val avatar: String?,
    val unread: Int,
    /** Whether the person has seen the welcome tour, on any device. */
    val toured: Boolean = true,
)

/**
 * Works out what an address shows and what that screen needs: which map, which pin, whether the
 * person may change it, by the rules of the web's routes and pages for the same addresses.
 *
 * It asks the database and waits, so call it off the main thread.
 */
class Resolver(
    private val rows: MapRows,
    private val maps: MapDirectory,
    /** The site people's links start with, such as `https://curolia.com`. */
    private val siteOrigin: String,
    private val content: Content,
    /** The id of a pin the app has read already, by its map and the last part of its address, so that opening it costs no request. */
    private val readPin: (mapId: String, slug: String) -> String? = { _, _ -> null },
    /** Whether the timeline below the map is on. */
    private val timeline: Boolean = true,
) {
    fun resolve(address: String): Resolved {
        val signedIn = rows.userId() != null
        return when (val route = routeOf(address)) {
            Route.Root -> if (signedIn) home() else Resolved.Show("welcome")
            is Route.SignIn -> if (signedIn) Resolved.Redirect("/") else Resolved.Show("signIn", JSONObject().putText("tab", if (route.signUp) "signup" else null))
            Route.ForgotPassword -> Resolved.Show("forgotPassword")
            is Route.MapHome -> map(route.profile, route.map) { Resolved.Redirect(it.homePath + queryOf(address)) }
            is Route.MapView -> map(route.profile, route.map) { mapView(it, route, address) }
            is Route.Pin -> map(route.profile, route.map) { pin(it, route.pin, address) }
            is Route.PinEdit -> needsAccount(address) ?: map(route.profile, route.map) { pinEdit(it, route.pin, address) }
            is Route.MapSettings -> needsAccount(address) ?: map(route.profile, route.map) { mapSettings(it, route, address) }
            Route.Notifications -> needsAccount(address) ?: Resolved.Show("notifications")
            Route.Settings -> needsAccount(address) ?: Resolved.Show("settings")
            Route.DeleteAccount -> needsAccount(address) ?: Resolved.Show("deleteAccount")
            Route.WhatsNew -> needsAccount(address) ?: Resolved.Show("whatsNew")
            Route.ApiKeys -> needsAccount(address) ?: Resolved.Show("apiKeys")
            Route.Profile -> needsAccount(address) ?: Resolved.Show("profile", JSONObject().put("host", siteOrigin.substringAfter("://")))
            is Route.Text -> content.text(route.page)?.let { Resolved.Show("text", it) } ?: Resolved.Outside(address)
            Route.Licenses -> Resolved.Show("licenses")
            Route.Developers -> Resolved.Show("developers", content.developers())
            Route.Plugins -> needsAccount(address) ?: Resolved.Show("plugins", JSONObject().put("plugins", pluginChoices().toString()))
            is Route.Invitation -> needsAccount(address) ?: invitation(route.token)
            is Route.PublicProfile -> Resolved.Show(
                "publicProfile",
                JSONObject().put(
                    "profile",
                    lookUpProfile(
                        rows,
                        maps,
                        route.profile,
                        "/login?next=" + URLEncoder.encode(address, "UTF-8"),
                        openRequests = Address.parse(address).query["followers"] == "requests",
                    ).toString(),
                ),
            )
            is Route.Outside -> Resolved.Outside(route.path)
        }
    }

    /** The signed-in person's name, picture and unread notifications, for the account button. */
    fun account(): Account? {
        val userId = rows.userId() ?: return null
        val profile = JSONArray(rows.get("profiles?select=display_name,avatar_url,onboarding_completed&id=eq.$userId")).optJSONObject(0)
        val unread = JSONArray(rows.get("notifications?select=id&user_id=eq.$userId&read_at=is.null&limit=100")).length()
        // A profile that could not be read is no reason to show the tour.
        val toured = profile?.optBoolean("onboarding_completed", true) ?: true
        return Account(profile?.text("display_name"), profile?.text("avatar_url") ?: rows.userEmail()?.let(::gravatarOfEmail), unread, toured)
    }

    /** As the web app: an address that needs an account leads to the sign in, and back after it. */
    private fun needsAccount(address: String): Resolved? =
        if (rows.userId() != null) null else Resolved.Redirect("/login?next=" + URLEncoder.encode(address, "UTF-8"))

    private fun home(): Resolved = maps.home()?.let { Resolved.Redirect(it.homePath) } ?: Resolved.Missing("You have no map yet.")

    private fun map(profile: String, slug: String, then: (KnownMap) -> Resolved): Resolved {
        val map = maps.find(profile, slug)
            ?: return needsAccount("/$profile/$slug") ?: Resolved.Missing("This map does not exist, or you cannot see it.")
        return then(map)
    }

    private fun mapView(map: KnownMap, route: Route.MapView, address: String): Resolved {
        val look = com.curolia.app.ui.mapsettings.ViewKind.entries.first { it.id == route.look.segment }
        // A renamed map or profile is followed to its address of today, and a look that is off gives way to the one that opens first.
        val canonical = route.profile == map.ownerSlug && route.map == map.slug
        if (!canonical || look !in map.views.enabled) {
            val shown = if (look in map.views.enabled) look else map.views.default
            return Resolved.Redirect("${map.path}/${shown.id}${queryOf(address)}")
        }
        // On the web an open pin is part of the map's address; here it is a page over the map.
        Address.parse(address).query["pin"]?.let { findPin(map.id, it) }?.let { (_, pin) -> return Resolved.Redirect("${map.path}/pin/$pin") }
        val params = JSONObject()
            .put("id", map.id)
            .put("name", map.name)
            .put("path", map.path)
            .put("views", mapViews(map))
            .put("maps", mapChoices(maps.memberMaps()))
            .putText("emoji", map.emoji)
            // Who may change the map gets "Add pin" on the map and the tag forms on every look.
            .putText("canAdd", "1".takeIf { canChange(map) })
        val account = runCatching { account() }.getOrNull()
        params.putText("signedIn", "1".takeIf { rows.userId() != null })
            .putText("person", account?.name)
            .putText("avatar", account?.avatar)
            .putText("unread", account?.unread?.takeIf { it > 0 }?.toString())
        if (route.look != MapLook.Map) {
            params.putText("description", map.description)
            if (!map.member || map.ownerId != rows.userId()) params.putText("owner", ownerCard(map))
            return Resolved.Show(route.look.segment, params)
        }
        // Only someone else's map has its maker beside its name, to report it or block them.
        if (!map.member) params.putText("owner", runCatching { ownerCard(map) }.getOrNull())
        params.put("style", map.style)
            .putText("timeline", "1".takeIf { timeline })
            // As on the web: terrain is for the street map, place names for the satellite one.
            .putText("route", content.map().optJSONObject("route")?.takeIf { map.route }?.toString())
            .putText("terrain", content.map().optJSONObject("terrain")?.takeIf { map.terrain && map.style == "street" }?.toString())
            .putText("labels", content.map().optJSONObject("satelliteLabels")?.takeIf { map.satelliteLabels && map.style == "satellite" }?.toString())
            .putText("explore", explore())
        if (account?.toured == false) {
            // The welcome tour for a new person, with the plugins its last step names (`featuredPlugins` on the web).
            val featured = content.plugins().filter { !it.optBoolean("experimental") }.take(3)
            params.putText("tour", rows.userId())
                .put("tourPlugins", JSONArray(featured.map { JSONObject().put("name", it.getString("name")).put("description", it.getString("description")) }).toString())
        }
        return Resolved.Show("map", params)
    }

    /** Who made the map, for the card on someone else's blog and gallery and the menu beside its name on the map (`nativeMapOwner` on the web). */
    private fun ownerCard(map: KnownMap): String? {
        val row = JSONArray(rows.rpc("get_map_owner_card", JSONObject().put("p_map_id", map.id))).optJSONObject(0) ?: return null
        val slug = row.text("slug") ?: return null
        return JSONObject()
            .put("id", map.ownerId)
            .put("name", row.text("display_name") ?: slug)
            .put("bio", row.text("bio") ?: JSONObject.NULL)
            .put("avatar", row.text("avatar_url") ?: row.text("gravatar_hash")?.let(::gravatarOfHash) ?: JSONObject.NULL)
            .put("path", "/$slug")
            .toString()
    }

    /** A pin's id and the last part of its address today, also for an address it had before. */
    private fun findPin(mapId: String, slug: String): Pair<String, String>? {
        readPin(mapId, slug)?.let { return it to slug }
        val needle = URLEncoder.encode(slug.trim().lowercase().ifEmpty { return null }, "UTF-8")
        val column = if (UUID.matches(needle)) "id" else "slug"
        JSONArray(rows.get("pins?select=id,slug&map_id=eq.$mapId&$column=eq.$needle")).optJSONObject(0)?.let { return it.getString("id") to it.getString("slug") }
        val old = JSONArray(rows.get("pin_slug_redirects?select=pin_id&map_id=eq.$mapId&slug=eq.$needle")).optJSONObject(0) ?: return null
        return JSONArray(rows.get("pins?select=id,slug&id=eq.${old.getString("pin_id")}")).optJSONObject(0)?.let { it.getString("id") to it.getString("slug") }
    }

    private fun canChange(map: KnownMap): Boolean = map.member && maps.role(map.id).let { it == "owner" || it == "editor" }

    private fun pin(map: KnownMap, slug: String, address: String): Resolved {
        val (id, current) = findPin(map.id, slug) ?: return Resolved.Missing("This pin does not exist.")
        val here = "${map.path}/pin/$current"
        if (Address.parse(address).path != here) return Resolved.Redirect(here)
        return Resolved.Show(
            "pin",
            JSONObject().put("id", id).put("pins", "${map.path}/pin/").putText("edit", "$here/edit".takeIf { canChange(map) }),
        )
    }

    private fun pinEdit(map: KnownMap, slug: String, address: String): Resolved {
        val (id, current) = findPin(map.id, slug) ?: return Resolved.Missing("This pin does not exist.")
        if (!canChange(map)) return Resolved.Missing("You cannot change this pin.")
        val here = "${map.path}/pin/$current/edit"
        if (Address.parse(address).path != here) return Resolved.Redirect(here)
        return Resolved.Show(
            "pinEdit",
            JSONObject().put("id", id).put("map", "${map.path}/map").put("style", map.style).put("mapId", map.id)
                .put("owner", if (maps.role(map.id) == "owner") "1" else "0")
                // The maps the pin can move to (the web form's `otherMaps`), and the plugins with a part on the form.
                .put("maps", JSONArray(maps.memberMaps().filter { it.id != map.id }.map { JSONObject().put("id", it.id).put("name", it.name).put("icon", it.emoji ?: JSONObject.NULL) }).toString())
                .put("pluginsOn", JSONArray(pluginsOn()).toString())
                .put("pluginNames", JSONObject(content.plugins().associate { it.getString("id") to it.getString("name") }).toString()),
        )
    }

    /** The plugins the person has turned on, by their id. */
    private fun pluginsOn(): Set<String> {
        val userId = rows.userId() ?: return emptySet()
        val chosen = JSONArray(rows.get("user_plugins?select=plugin_type_id,enabled&user_id=eq.$userId"))
        return (0 until chosen.length()).map(chosen::getJSONObject).filter { it.optBoolean("enabled") }.map { it.getString("plugin_type_id") }.toSet()
    }

    /** The Explore chips of the plugins the person has on (`exploreCategoriesForEnabledPlugins` on the web); null without any. */
    private fun explore(): String? {
        val all = content.explore() ?: return null
        val on = runCatching { pluginsOn() }.getOrDefault(emptySet())
        val categories = all.optJSONArray("categories") ?: return null
        val mine = (0 until categories.length()).map(categories::getJSONObject).filter { it.optString("plugin") in on }
        if (mine.isEmpty()) return null
        return JSONObject(all.toString()).put("categories", JSONArray(mine)).toString()
    }

    /** Every plugin with the person's choice, for the list of plugins (`plugins-page.tsx` on the web). */
    private fun pluginChoices(): JSONArray {
        val on = pluginsOn()
        return JSONArray(
            content.plugins().map {
                JSONObject()
                    .put("id", it.getString("id"))
                    .put("name", it.getString("name"))
                    .put("description", it.getString("description"))
                    .put("experimental", it.optBoolean("experimental"))
                    .put("tint", it.optBoolean("tint"))
                    .put("enabled", it.getString("id") in on)
            },
        )
    }

    /** As the web's invitation page: opening it marks its notification as read. */
    private fun invitation(token: String?): Resolved {
        if (token != null) runCatching { rows.rpc("mark_notification_read_by_token", JSONObject().put("p_invitation_token", token)) }
        return Resolved.Show("invitation", JSONObject().put("token", if (token != null) "1" else "0").put("ready", "1").putText("invitation", token))
    }

    private fun mapSettings(map: KnownMap, route: Route.MapSettings, address: String): Resolved {
        if (!map.member) return Resolved.Missing("You cannot change this map.")
        val here = "${map.path}/settings"
        if (Address.parse(address).path != here) return Resolved.Redirect(here)
        val owner = maps.role(map.id) == "owner"
        val params = JSONObject().put("id", map.id).put("owner", if (owner) "1" else "0").put("link", siteOrigin + map.path)
        if (owner) {
            // The plugins the person has on that have a part of their own in a map's settings.
            val on = pluginsOn()
            val parts = content.plugins().filter { it.getString("id") in on }.mapNotNull { plugin ->
                plugin.optJSONObject("mapSettings")?.let { JSONObject().put("id", plugin.getString("id")).put("title", it.getString("title")).put("description", it.getString("description")) }
            }
            params.put("plugins", JSONArray(parts).toString())
        }
        return Resolved.Show("mapSettings", params)
    }
}

private val UUID = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")

private fun queryOf(address: String): String = address.substringBefore('#').substringAfter('?', "").let { if (it.isEmpty()) "" else "?$it" }

private fun JSONObject.text(name: String): String? = if (isNull(name)) null else optString(name).trim().ifEmpty { null }

/** Leaves a name out when there is nothing to say, which screens read as null. */
private fun JSONObject.putText(name: String, value: String?): JSONObject = apply { if (value != null) put(name, value) }

/** Gravatar's picture for a hash, which answers 404 when the person has none (`gravatarUrlFromHash` on the web). */
fun gravatarOfHash(hash: String, size: Int = 128): String = "https://www.gravatar.com/avatar/$hash?s=$size&d=404&r=g"

fun gravatarOfEmail(email: String): String? {
    val normal = email.trim().lowercase().ifEmpty { return null }
    val hash = MessageDigest.getInstance("SHA-256").digest(normal.toByteArray()).joinToString("") { "%02x".format(it) }
    return gravatarOfHash(hash)
}
