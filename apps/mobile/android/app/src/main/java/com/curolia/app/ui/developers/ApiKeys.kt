package com.curolia.app.ui.developers

import com.curolia.app.data.SupabaseRest
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** A key of the public API, as the list shows it. The key itself is only known when it is made. */
data class ApiKey(
    val id: String,
    val name: String,
    /** The first characters of the key, to tell it by. */
    val prefix: String,
    val write: Boolean,
    val createdAt: Instant,
    val lastUsedAt: Instant?,
)

fun parseApiKeys(json: String): List<ApiKey> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.map { row ->
        val scopes = row.getJSONArray("scopes")
        ApiKey(
            id = row.getString("id"),
            name = row.getString("name"),
            prefix = row.getString("prefix"),
            write = (0 until scopes.length()).any { scopes.getString(it) == "write" },
            createdAt = OffsetDateTime.parse(row.getString("created_at")).toInstant(),
            lastUsedAt = if (row.isNull("last_used_at")) null else OffsetDateTime.parse(row.getString("last_used_at")).toInstant(),
        )
    }
}

/** The line under a key's name, as on the web: "cur_live_ab12… · created 1 Jan 2027 · never used". */
fun apiKeyLine(key: ApiKey, locale: Locale = Locale.getDefault(), zone: ZoneId = ZoneId.systemDefault()): String {
    val day = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withZone(zone)
    val used = key.lastUsedAt?.let { "last used ${day.format(it)}" } ?: "never used"
    return "${key.prefix}… · created ${day.format(key.createdAt)} · $used"
}

/** The arguments of the database's `create_api_key`. Reading is always included. */
fun newKeyArguments(name: String, write: Boolean): JSONObject = JSONObject()
    .put("p_name", name.trim())
    .put("p_scopes", JSONArray(if (write) listOf("read", "write") else listOf("read")))

/** Reads, makes and revokes the person's API keys, as the web's `api-keys.ts`. Calls block. */
class ApiKeysSource(private val rest: SupabaseRest) {
    fun keys(): List<ApiKey> = parseApiKeys(
        rest.get("api_keys?select=id,name,prefix,scopes,last_used_at,created_at&revoked_at=is.null&order=created_at.desc"),
    )

    /** The new key in full, which nothing can show a second time. */
    fun create(name: String, write: Boolean): String =
        JSONArray(rest.rpc("create_api_key", newKeyArguments(name, write))).getJSONObject(0).getString("key")

    fun revoke(id: String) {
        rest.patch("api_keys?id=eq.$id", JSONObject().put("revoked_at", Instant.now().toString()))
    }
}
