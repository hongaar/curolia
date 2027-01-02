package com.curolia.app.ui.whatsnew

import com.curolia.app.data.SupabaseRest
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import org.json.JSONArray
import org.json.JSONObject

/** A public map in the feed, as the web's `HomeFeedMap`. */
data class FeedMap(
    val id: String,
    val name: String,
    val description: String?,
    val coverUrl: String?,
    val emoji: String?,
    val updatedAt: Instant,
    val owner: String,
    val pins: Int,
    /** Where a tap leads, as a path in the app. */
    val path: String,
)

/** A line of the app's own news, from the table `changelog_entries`. */
data class NewsEntry(val id: String, val date: LocalDate, val text: String, val imageUrl: String?)

/** Who is signed in, for the row that opens their profile. */
data class FeedPerson(val name: String, val path: String)

/** @property canViewAllNews Whether there is older news that this person may open, which only admins may. */
data class Feed(
    val person: FeedPerson?,
    val news: List<NewsEntry>,
    val maps: List<FeedMap>,
    val canViewAllNews: Boolean = false,
)

/** How much news the screen shows, as the web's `LATEST_CHANGELOG_ENTRIES`. */
const val LATEST_NEWS = 5

private fun JSONObject.textOrNull(name: String): String? =
    if (isNull(name)) null else getString(name).trim().ifEmpty { null }

/** The rows of the feed's database functions, such as `list_discover_recent_public_maps`. */
fun parseFeedMaps(json: String): List<FeedMap> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        val ownerSlug = row.getString("owner_profile_slug").trim()
        FeedMap(
            id = row.getString("map_id"),
            name = row.getString("name"),
            description = row.textOrNull("description"),
            coverUrl = row.textOrNull("cover_url"),
            emoji = row.textOrNull("icon_emoji"),
            updatedAt = OffsetDateTime.parse(row.getString("updated_at")).toInstant(),
            owner = row.textOrNull("owner_display_name") ?: "@$ownerSlug",
            pins = row.optInt("pin_count", 0),
            path = "/$ownerSlug/${row.getString("slug").trim()}",
        )
    }
}

fun parseNews(json: String): List<NewsEntry> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        NewsEntry(
            id = row.getString("id"),
            date = LocalDate.parse(row.getString("published_on")),
            text = row.getString("description"),
            imageUrl = row.textOrNull("image_url"),
        )
    }
}

/**
 * Maps of followed people and other public maps in turn, without doubles: the same rules and
 * test cases as `mixHomeFeedMaps` in `apps/web/src/lib/home-feed.ts`, so change both together.
 */
fun mixFeedMaps(followed: List<FeedMap>, discover: List<FeedMap>, limit: Int = 24): List<FeedMap> {
    val seen = mutableSetOf<String>()
    val result = mutableListOf<FeedMap>()
    var index = 0
    while (result.size < limit) {
        val nextFollowed = followed.getOrNull(index)
        if (nextFollowed != null && seen.add(nextFollowed.id)) result += nextFollowed
        if (result.size >= limit) break
        val nextDiscover = discover.getOrNull(index)
        if (nextDiscover != null && seen.add(nextDiscover.id)) result += nextDiscover
        index++
        if (nextFollowed == null && nextDiscover == null) break
    }
    return result
}

/** The web's `formatPinCount`. */
fun pinCount(count: Int): String = when (count) {
    0 -> "No pins"
    1 -> "1 pin"
    else -> "$count pins"
}

/** Reads what the What's new screen shows. Calls block. */
class WhatsNewSource(private val rest: SupabaseRest) {
    fun feed(): Feed {
        val limit = JSONObject().put("p_limit", 12)
        val followed = parseFeedMaps(rest.rpc("list_followed_recent_public_maps", limit))
        val discover = parseFeedMaps(rest.rpc("list_discover_recent_public_maps", limit))
        // One more than is shown, to know whether there is older news.
        val news = news("&limit=${LATEST_NEWS + 1}")
        return Feed(
            person = person(),
            news = news.take(LATEST_NEWS),
            maps = mixFeedMaps(followed, discover),
            canViewAllNews = news.size > LATEST_NEWS && isAdmin(),
        )
    }

    fun allNews(): List<NewsEntry> = news("")

    private fun news(limit: String): List<NewsEntry> =
        parseNews(rest.get("changelog_entries?select=*&order=published_on.desc,created_at.desc$limit"))

    private fun isAdmin(): Boolean =
        runCatching { rest.rpc("is_app_admin", JSONObject()).trim() == "true" }.getOrDefault(false)

    private fun person(): FeedPerson? {
        val user = rest.userId() ?: return null
        val rows = JSONArray(rest.get("profiles?select=slug,display_name&id=eq.$user"))
        val row = rows.optJSONObject(0)
        val slug = row?.textOrNull("slug")
        val name = row?.textOrNull("display_name") ?: slug?.let { "@$it" } ?: rest.userEmail() ?: "you"
        return FeedPerson(name, if (slug != null) "/$slug" else "/profile")
    }
}
