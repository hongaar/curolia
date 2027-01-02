package com.curolia.app.push

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.curolia.app.data.SupabaseRest
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tells the server where to send this person's push notifications, for people who have them on
 * in their settings. Android shows a message that arrives while the app is closed by itself.
 * Make it in `onCreate`, where an activity may still say that it will ask for a permission.
 */
class Push(private val activity: ComponentActivity, private val rest: SupabaseRest) {
    private val background = Executors.newSingleThreadExecutor()

    /** What was last registered, so the same person and token are sent once. */
    private var registered: String? = null

    private val askPermission = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) register()
    }

    /** Call when the app opens and when someone signs in. Asks Android's permission when it is needed. */
    fun enableIfWanted() {
        // A build without the Firebase settings file cannot receive messages.
        if (FirebaseApp.getApps(activity).isEmpty()) return
        background.execute {
            val wanted = runCatching {
                val userId = rest.userId() ?: return@runCatching false
                JSONArray(rest.get("profiles?select=notification_push_enabled&id=eq.$userId")).optJSONObject(0)?.optBoolean("notification_push_enabled") == true
            }.getOrDefault(false)
            if (wanted) activity.runOnUiThread { if (!activity.isDestroyed) allowThenRegister() }
        }
    }

    private fun allowThenRegister() {
        val needsAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) askPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else register()
    }

    private fun register() {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            background.execute {
                runCatching {
                    val key = "${rest.userId()}:$token"
                    if (key == registered) return@runCatching
                    rest.rpc(
                        "register_push_token",
                        JSONObject().put("p_token", token).put("p_platform", "android").put("p_provider", "fcm").put("p_device_id", deviceId(activity)),
                    )
                    registered = key
                }.onFailure { Log.w("CuroliaPush", "Could not register for push notifications", it) }
            }
        }.addOnFailureListener { Log.w("CuroliaPush", "Could not register for push notifications", it) }
    }

    private companion object {
        /** The phone's own id for this app, the same one the server knew it by before. */
        fun deviceId(context: Context): String = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }
}
