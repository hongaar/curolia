package com.curolia.app.ui.settings

import com.curolia.app.data.SupabaseRest
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

/** How Curolia may reach the person besides the notifications in the app. */
data class NotificationPrefs(val email: Boolean, val push: Boolean)

/** The profile's choices; as on the web, email is on and push is off until the person says otherwise. */
fun parseNotificationPrefs(json: String): NotificationPrefs? {
    val rows = JSONArray(json)
    if (rows.length() == 0) return null
    val row = rows.getJSONObject(0)
    return NotificationPrefs(
        email = row.optBoolean("notification_email_enabled", true),
        push = row.optBoolean("notification_push_enabled", false),
    )
}

fun notificationPrefsRow(prefs: NotificationPrefs, now: Instant): JSONObject = JSONObject()
    .put("notification_email_enabled", prefs.email)
    .put("notification_push_enabled", prefs.push)
    .put("updated_at", now.toString())

/** Reads and saves the signed-in person's settings. Calls block. */
class SettingsSource(private val rest: SupabaseRest) {
    fun notificationPrefs(): NotificationPrefs? {
        val user = rest.userId() ?: return null
        return parseNotificationPrefs(
            rest.get("profiles?select=notification_email_enabled,notification_push_enabled&id=eq.$user"),
        )
    }

    fun save(prefs: NotificationPrefs) {
        val user = rest.userId() ?: throw IllegalStateException("Signed out")
        rest.patch("profiles?id=eq.$user", notificationPrefsRow(prefs, Instant.now()))
    }
}
