package com.curolia.app.ui.settings

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsTest {
    @Test
    fun readsTheProfilesChoices() {
        val json = """[{"notification_email_enabled":false,"notification_push_enabled":true}]"""
        assertEquals(NotificationPrefs(email = false, push = true), parseNotificationPrefs(json))
    }

    @Test
    fun emailIsOnAndPushOffUntilChosen() {
        val json = """[{"notification_email_enabled":null,"notification_push_enabled":null}]"""
        assertEquals(NotificationPrefs(email = true, push = false), parseNotificationPrefs(json))
    }

    @Test
    fun noProfileGivesNoChoices() {
        assertNull(parseNotificationPrefs("[]"))
    }

    @Test
    fun savesBothChoicesWithTheTime() {
        val row = notificationPrefsRow(NotificationPrefs(email = true, push = false), Instant.parse("2027-01-01T10:00:00Z"))
        assertEquals(true, row.getBoolean("notification_email_enabled"))
        assertEquals(false, row.getBoolean("notification_push_enabled"))
        assertEquals("2027-01-01T10:00:00Z", row.getString("updated_at"))
    }
}
