package com.curolia.app.push

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.curolia.app.data.SupabaseRest
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Turns push notifications on for people who have them on in their settings, and off when they
 * sign out. [PushService] hears from Firebase how to reach this phone and tells the server.
 * Make it in `onCreate`, where an activity may still say that it will ask for a permission.
 */
class Push(private val activity: ComponentActivity, private val rest: SupabaseRest) {
    private val background = Executors.newSingleThreadExecutor()

    private val askPermission = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) register()
    }

    /** Call when the app opens, when someone signs in and when they turn it on. Asks Android's permission when it is needed. */
    fun enableIfWanted() {
        // A build without the Firebase settings file cannot receive messages.
        if (!available(activity)) return
        background.execute {
            val wanted = runCatching {
                val userId = rest.userId() ?: return@runCatching false
                JSONArray(rest.get("profiles?select=notification_push_enabled&id=eq.$userId")).optJSONObject(0)?.optBoolean("notification_push_enabled") == true
            }.getOrDefault(false)
            if (wanted) activity.runOnUiThread { if (!activity.isDestroyed) allowThenRegister() }
        }
    }

    /**
     * Stops this person's notifications on this phone. Call it off the main thread, while they
     * are still signed in. Without a connection Firebase may keep the phone until the next sign in.
     */
    fun disable() {
        if (!available(activity)) return
        val phone = registeredPhone(activity)
        if (phone != null) {
            runCatching { rest.delete("push_tokens?token=eq.${URLEncoder.encode(phone, "UTF-8")}") }
                .onFailure { Log.w(TAG, "Could not remove this phone", it) }
        }
        // Firebase then refuses messages for this phone, also when the line above did not work.
        runCatching { Tasks.await(FirebaseMessaging.getInstance().unregister(), UNREGISTER_SECONDS, TimeUnit.SECONDS) }
            .onFailure { Log.w(TAG, "Could not unregister from push notifications", it) }
    }

    private fun allowThenRegister() {
        val needsAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) askPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else register()
    }

    private fun register() {
        FirebaseMessaging.getInstance().register()
            .addOnFailureListener { Log.w(TAG, "Could not register for push notifications", it) }
    }

    companion object {
        internal const val TAG = "CuroliaPush"
        private const val UNREGISTER_SECONDS = 5L

        /** Whether this build has the Firebase settings file, without which there is no push. */
        private fun available(context: Context) = FirebaseApp.getApps(context).isNotEmpty()

        private fun remembered(context: Context) = context.getSharedPreferences("push", Context.MODE_PRIVATE)

        private fun registeredPhone(context: Context): String? = remembered(context).getString("phone", null)

        /** Tells the server to reach the signed-in person on this phone. Call it off the main thread. */
        @SuppressLint("HardwareIds")
        internal fun save(context: Context, rest: SupabaseRest, installationId: String) {
            if (rest.userId() == null) return
            remembered(context).edit().putString("phone", installationId).apply()
            rest.rpc(
                "register_push_token",
                JSONObject()
                    .put("p_token", installationId)
                    .put("p_platform", "android")
                    .put("p_provider", "fcm")
                    .put("p_device_id", Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)),
            )
            Log.i(TAG, "This phone gets push notifications")
        }
    }
}
