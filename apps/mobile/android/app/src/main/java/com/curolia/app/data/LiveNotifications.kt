package com.curolia.app.data

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/** Where Supabase's live service listens, from the project's address. */
internal fun liveAddress(supabaseUrl: String, publishableKey: String): String =
    supabaseUrl.trimEnd('/').replaceFirst("http", "ws") + "/realtime/v1/websocket?apikey=$publishableKey&vsn=1.0.0"

private fun topic(userId: String) = "realtime:notifications:$userId"

/**
 * Asks for every change to the person's own notifications, as the web's
 * `NotificationsRealtimeSync` does, so change them together.
 */
internal fun joinMessage(userId: String, accessToken: String): String {
    val changes = JSONObject().put("event", "*").put("schema", "public").put("table", "notifications").put("filter", "user_id=eq.$userId")
    val config = JSONObject()
        .put("broadcast", JSONObject().put("ack", false).put("self", false))
        .put("presence", JSONObject().put("key", "").put("enabled", false))
        .put("postgres_changes", JSONArray().put(changes))
        .put("private", false)
    return JSONObject()
        .put("topic", topic(userId))
        .put("event", "phx_join")
        .put("payload", JSONObject().put("config", config).put("access_token", accessToken))
        .put("ref", "1")
        .put("join_ref", "1")
        .toString()
}

/** The line that keeps the connection open; the service closes one that is silent for a minute. */
internal fun heartbeatMessage(ref: Int): String =
    JSONObject().put("topic", "phoenix").put("event", "heartbeat").put("payload", JSONObject()).put("ref", ref.toString()).toString()

/** Whether a line from the service says that a notification was added, changed or removed. */
internal fun saysChange(line: String): Boolean =
    runCatching { JSONObject(line).optString("event") == "postgres_changes" }.getOrDefault(false)

/** Whether a line is the service's yes to [joinMessage]. */
internal fun saysJoined(line: String): Boolean = runCatching {
    val message = JSONObject(line)
    message.optString("event") == "phx_reply" && message.optString("ref") == "1" && message.optJSONObject("payload")?.optString("status") == "ok"
}.getOrDefault(false)

/** Whether a line says that the service has closed or refused the channel, after which a new connection is made. */
internal fun saysClosed(line: String): Boolean = runCatching {
    val message = JSONObject(line)
    when (message.optString("event")) {
        "phx_error", "phx_close" -> true
        "phx_reply" -> message.optString("ref") == "1" && message.optJSONObject("payload")?.optString("status") == "error"
        "system" -> message.optJSONObject("payload")?.optString("status") == "error"
        else -> false
    }
}.getOrDefault(false)

/** How long to wait before the next try, which grows to a minute. */
internal fun retryMillis(failures: Int): Long = minOf(60_000L, 2_000L shl minOf(failures, 5))

/**
 * Hears at once when the signed-in person gets a notification, or reads one elsewhere, while the
 * app is on screen: the number on the account button and the list follow through
 * [Changes.notificationsChanged]. Push notifications are for when the app is not on screen.
 * @param session the stored session as JSON, fresh, or null when nobody is signed in; it may block.
 */
class LiveNotifications(
    private val supabaseUrl: String,
    private val publishableKey: String,
    private val session: () -> String?,
    private val onChange: () -> Unit,
) {
    private val client by lazy { OkHttpClient.Builder().pingInterval(0, TimeUnit.SECONDS).build() }
    private val worker = Executors.newSingleThreadScheduledExecutor()
    private var socket: WebSocket? = null
    private var beat: ScheduledFuture<*>? = null
    private var retry: ScheduledFuture<*>? = null
    private var wanted = false
    private var failures = 0
    private var refs = 1

    /** Listens from now on: when the app comes on screen, and after a sign in. */
    fun start() = worker.execute {
        wanted = true
        if (socket == null) connect()
    }

    /** Stops listening: when the app leaves the screen, and at a sign out. */
    fun stop() = worker.execute {
        wanted = false
        drop()
    }

    /** As [stop] and then [start], for another person. */
    fun restart() {
        stop()
        start()
    }

    private fun drop() {
        beat?.cancel(false)
        retry?.cancel(false)
        socket?.close(1000, null)
        socket = null
    }

    private fun connect() {
        val stored = runCatching { session()?.let(::JSONObject) }.getOrNull()
        val userId = stored?.optJSONObject("user")?.optString("id").orEmpty()
        val token = stored?.optString("access_token").orEmpty()
        // Nobody is signed in: the next sign in starts it again.
        if (userId.isEmpty() || token.isEmpty()) return
        val request = Request.Builder().url(liveAddress(supabaseUrl, publishableKey)).build()
        socket = client.newWebSocket(request, Listener(userId, token))
    }

    private fun again(from: WebSocket) = worker.execute {
        if (socket !== from) return@execute
        drop()
        if (!wanted) return@execute
        retry = worker.schedule({ if (wanted && socket == null) connect() }, retryMillis(failures++), TimeUnit.MILLISECONDS)
    }

    private inner class Listener(private val userId: String, private val token: String) : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send(joinMessage(userId, token))
            worker.execute {
                if (socket !== webSocket) return@execute
                beat = worker.scheduleWithFixedDelay({ webSocket.send(heartbeatMessage(++refs)) }, BEAT_SECONDS, BEAT_SECONDS, TimeUnit.SECONDS)
            }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            when {
                saysChange(text) -> onChange()
                // Also when the token has run out: the next connection signs in with a fresh one.
                saysClosed(text) -> again(webSocket)
                saysJoined(text) -> {
                    // The emulator's journey looks for this line.
                    Log.i("CuroliaLive", "Listening for notifications")
                    worker.execute { if (socket === webSocket) failures = 0 }
                }
            }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = again(webSocket)

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.i("CuroliaLive", "Live notifications stopped: ${t.message}")
            again(webSocket)
        }
    }

    private companion object {
        const val BEAT_SECONDS = 25L
    }
}
