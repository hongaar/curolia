package com.curolia.app.push

import android.app.Notification
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.curolia.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PushNotificationsTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test
    fun aTapOpensWhatTheNotificationIsAbout() {
        val values = mapOf("action_path" to "/ann/iceland/pin/harbor", "notification_id" to "n1")
        val shown = buildNotification(context, "New comment on your map", "Ben commented", values)

        assertEquals("New comment on your map", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(context.getString(R.string.notification_channel), shown.channelId)
        val intent = shadowOf(shown.contentIntent).savedIntent
        assertEquals(TappedNotification("/ann/iceland/pin/harbor", "n1"), tappedNotification(intent))
        forgetTap(intent)
        assertNull(tappedNotification(intent))
    }

    @Test
    fun aNotificationWithoutAnAddressOpensTheList() {
        val shown = buildNotification(context, "Hello", null, mapOf("action_path" to "", "notification_id" to "n1"))
        assertEquals("/notifications", tappedNotification(shadowOf(shown.contentIntent).savedIntent)?.address)
    }

    @Test
    fun addressesOutsideTheAppAreRefused() {
        assertNull(tappedNotification(null))
        assertNull(tappedNotification(Intent()))
        for (address in listOf("https://example.com", "//example.com", "ann")) {
            assertNull(tappedNotification(Intent().putExtra("action_path", address)))
        }
    }
}
