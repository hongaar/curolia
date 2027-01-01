package com.curolia.app.ui.plugins

import com.curolia.app.data.SupabaseRest
import org.json.JSONArray
import org.json.JSONObject

/**
 * What a plugin lets a person set up for their whole account, by the rules and in the words of
 * each plugin's `account-settings-panel.tsx`, so change them together.
 */
sealed interface PluginSetup {
    val hint: String

    /** One choice of several, kept in the person's settings of the plugin at [group] and [key]. */
    data class Choice(
        val title: String,
        override val hint: String,
        val options: List<Pair<String, String>>,
        val group: String,
        val key: String,
        /** What the plugin's status becomes on a choice; null leaves it. */
        val status: String? = null,
    ) : PluginSetup {
        /** The chosen value, which is the first until the person chooses. */
        fun chosen(config: JSONObject): String {
            val stored = config.optJSONObject(group)?.optString(key)
            return options.firstOrNull { it.first == stored }?.first ?: options.first().first
        }

        fun label(value: String): String = options.first { it.first == value }.second
    }

    /** An account at someone else's that the plugin reads. */
    data class Account(override val hint: String, val name: String) : PluginSetup
}

private val setups = mapOf(
    "directions" to PluginSetup.Choice(
        title = "Navigation app",
        hint = "Opens turn-by-turn directions to each pin in your chosen map app.",
        options = listOf(
            "google_maps" to "Google Maps",
            "apple_maps" to "Apple Maps",
            "waze" to "Waze",
            "citymapper" to "Citymapper",
            "here_wego" to "HERE WeGo",
        ),
        group = "directions",
        key = "provider",
        status = "connected",
    ),
    "wikidata" to PluginSetup.Choice(
        title = "Wikipedia language",
        hint = "Choose which Wikipedia to prefer for nearby landmarks and search. Auto uses your phone's language and the " +
            "pin's country when available, then falls back to English or any available article.",
        options = listOf(
            "auto" to "Auto",
            "en" to "English",
            "nl" to "Nederlands",
            "de" to "Deutsch",
            "fr" to "Français",
            "es" to "Español",
            "it" to "Italiano",
            "pt" to "Português",
            "pl" to "Polski",
            "ja" to "日本語",
        ),
        group = "wikidata",
        key = "wikipediaLanguage",
    ),
    "spotify" to PluginSetup.Account("Link Spotify to search your playlists and saved tracks when editing pins.", "Spotify"),
    "google_photos" to PluginSetup.Account("Connect your library to search and import photos on pins.", "Google Photos"),
    "google_maps_saved_lists" to PluginSetup.Account(
        "Connect Google to import starred places and saved lists via the official Data Portability export.",
        "Google Maps",
    ),
)

/** What a plugin lets a person set up, or null when that is nothing. */
fun pluginSetup(plugin: String): PluginSetup? = setups[plugin]

/** @param account The name of the linked account, as far as it is known. */
data class AccountLink(val linked: Boolean, val account: String? = null)

fun parseAccountLink(json: String): AccountLink {
    val answer = JSONObject(json)
    val account = listOf("email", "sub").firstNotNullOfOrNull { name ->
        if (answer.isNull(name)) null else answer.getString(name).takeIf { it.isNotBlank() }
    }
    return AccountLink(answer.optBoolean("linked"), account)
}

/** The person's settings of a plugin after a choice; whatever else is kept there stays. */
fun withChoice(config: JSONObject, setup: PluginSetup.Choice, value: String): JSONObject {
    val next = JSONObject(config.toString())
    return next.put(setup.group, (next.optJSONObject(setup.group) ?: JSONObject()).put(setup.key, value))
}

/** Reads and changes what a person has set up for a plugin. Calls block. */
class PluginSetupSource(private val rest: SupabaseRest) {
    private class Row(val config: JSONObject, val status: String)

    fun chosen(plugin: String, setup: PluginSetup.Choice): String = setup.chosen(row(plugin).config)

    /** Stores a choice on what is kept now, for the plugin is on while it is set up. */
    fun choose(plugin: String, setup: PluginSetup.Choice, value: String) {
        val row = row(plugin)
        rest.upsert(
            "user_plugins",
            "user_id,plugin_type_id",
            JSONObject()
                .put("user_id", rest.userId())
                .put("plugin_type_id", plugin)
                .put("enabled", true)
                .put("config", withChoice(row.config, setup, value))
                .put("status", setup.status ?: row.status),
        )
    }

    fun link(plugin: String): AccountLink = parseAccountLink(call("link_status", plugin))

    fun unlink(plugin: String) {
        call("unlink", plugin)
    }

    /** The page where the other service asks the person, which leads back to the app afterwards. */
    fun startLink(plugin: String): String =
        JSONObject(call("start", plugin, JSONObject().put("redirect_after", LINK_RETURN))).getString("url")

    private fun row(plugin: String): Row {
        val rows = JSONArray(rest.get("user_plugins?select=config,status&user_id=eq.${rest.userId()}&plugin_type_id=eq.$plugin"))
        val row = rows.optJSONObject(0)
        return Row(row?.optJSONObject("config") ?: JSONObject(), row?.optString("status")?.ifEmpty { null } ?: "pending")
    }

    private fun call(action: String, plugin: String, more: JSONObject = JSONObject()) =
        rest.callFunction("plugin-oauth", more.put("action", action).put("plugin_type_id", plugin))

    private companion object {
        /** An address only the app opens (`AndroidManifest.xml`). */
        const val LINK_RETURN = "com.curolia.app://plugins"
    }
}
