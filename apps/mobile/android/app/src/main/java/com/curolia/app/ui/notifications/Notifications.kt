package com.curolia.app.ui.notifications

import com.curolia.app.data.SupabaseRest
import java.time.Instant
import java.time.OffsetDateTime
import org.json.JSONArray
import org.json.JSONObject

data class Notification(
    val id: String,
    val title: String,
    val body: String?,
    val createdAt: Instant,
    val unread: Boolean,
    /** Where a tap leads, as a path in the app. */
    val actionPath: String?,
)

/** The rows of the `notifications` table, as the REST API returns them. */
fun parseNotifications(json: String): List<Notification> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        Notification(
            id = row.getString("id"),
            title = row.getString("title"),
            body = row.textOrNull("body"),
            createdAt = OffsetDateTime.parse(row.getString("created_at")).toInstant(),
            unread = row.isNull("read_at"),
            actionPath = row.textOrNull("action_path"),
        )
    }
}

private fun JSONObject.textOrNull(name: String): String? =
    if (isNull(name)) null else getString(name).ifEmpty { null }

/** Short relative time, the same as `formatTimeAgo` on the web: "just now", "3d ago". */
fun timeAgo(then: Instant, now: Instant): String {
    val seconds = maxOf(0, now.epochSecond - then.epochSecond)
    val minutes = seconds / 60
    val hours = seconds / 3600
    val days = seconds / 86_400
    return when {
        seconds < 60 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        days / 7 < 5 -> "${days / 7}w ago"
        days / 30 < 12 -> "${days / 30}mo ago"
        else -> "${maxOf(days / 365, 1)}y ago"
    }
}

/** Reads and updates the signed-in person's notifications. Calls block. */
class NotificationsSource(private val rest: SupabaseRest) {
    fun newest(): List<Notification> {
        val user = rest.userId() ?: return emptyList()
        return parseNotifications(
            rest.get("notifications?select=*&user_id=eq.$user&order=created_at.desc&limit=100"),
        )
    }

    fun markRead(id: String) {
        rest.rpc("mark_notification_read", JSONObject().put("p_notification_id", id))
    }
}
