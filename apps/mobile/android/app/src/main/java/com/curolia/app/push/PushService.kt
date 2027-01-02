package com.curolia.app.push

import android.util.Log
import com.curolia.app.BuildConfig
import com.curolia.app.data.SupabaseRest
import com.curolia.app.session.sessionStore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.util.concurrent.Executors

/**
 * Hears from Firebase. Android shows messages by itself while the app is closed or in the
 * background; while it is open they arrive here.
 */
class PushService : FirebaseMessagingService() {
    /** After [Push] registered this phone, also when it was registered already. */
    override fun onRegistered(installationId: String) {
        background.execute {
            val rest = SupabaseRest(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY, sessionStore(this))
            runCatching { Push.save(this, rest, installationId) }
                .onFailure { Log.w(Push.TAG, "Could not tell the server about this phone", it) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val shown = message.notification ?: return
        showNotification(this, shown.title, shown.body, message.data)
    }

    private companion object {
        val background = Executors.newSingleThreadExecutor()
    }
}
