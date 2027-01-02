package com.curolia.app.push

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.curolia.app.MainActivity
import com.curolia.app.R

/** What a tapped notification leads to. */
data class TappedNotification(
    /** An address in the app, such as `/ann/iceland/pin/harbor`. */
    val address: String,
    val id: String?,
)

/** Names the server gives the values of a message (`enqueue_push_notification`), which Android passes on when it is tapped. */
private const val ADDRESS = "action_path"
private const val ID = "notification_id"

/** The notification whose tap opened the app, or null when something else did. Any app may send such an intent, so only addresses in the app count. */
fun tappedNotification(intent: Intent?): TappedNotification? {
    val address = intent?.getStringExtra(ADDRESS) ?: return null
    // A notification without an address of its own opens the list.
    if (address.isEmpty()) return TappedNotification("/notifications", intent.getStringExtra(ID))
    if (!address.startsWith("/") || address.startsWith("//")) return null
    return TappedNotification(address, intent.getStringExtra(ID))
}

/** Forgets the tap, so the same intent does not open it again. */
fun forgetTap(intent: Intent) {
    intent.removeExtra(ADDRESS)
    intent.removeExtra(ID)
}

/** Whether Android lets the app show notifications. */
fun notificationsAllowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

/** The one kind of notification the app has; Android shows its name in the phone's settings. Call it before the first message can arrive. */
fun createChannel(context: Context) {
    val channel = NotificationChannel(
        context.getString(R.string.notification_channel),
        "Activity",
        NotificationManager.IMPORTANCE_DEFAULT,
    )
    channel.description = "Invitations, followers, comments and reactions"
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
}

/** The same notification Android shows by itself for a message that arrives while the app is closed. */
fun buildNotification(context: Context, title: String?, body: String?, values: Map<String, String>): Notification {
    val open = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra(ADDRESS, values[ADDRESS].orEmpty())
        .putExtra(ID, values[ID])
    val tap = PendingIntent.getActivity(
        context,
        // Intents that differ only in their extras count as the same one.
        values[ID].hashCode(),
        open,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    return NotificationCompat.Builder(context, context.getString(R.string.notification_channel))
        .setSmallIcon(R.drawable.logo)
        .setColor(ContextCompat.getColor(context, R.color.notification))
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setContentIntent(tap)
        .setAutoCancel(true)
        .build()
}

fun showNotification(context: Context, title: String?, body: String?, values: Map<String, String>) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    // The id as tag, as the server asks Firebase to do, so that a message that comes twice shows once.
    NotificationManagerCompat.from(context).notify(values[ID], 0, buildNotification(context, title, body, values))
}
