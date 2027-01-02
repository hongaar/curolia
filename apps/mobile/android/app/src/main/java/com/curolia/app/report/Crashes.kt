package com.curolia.app.report

import android.content.Context
import android.os.Build
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.UUID
import kotlin.concurrent.thread

/** Where reports go, read from the address Bugsink gives a project (its DSN). */
data class ReportAddress(val envelopeUrl: String, val key: String)

/** `https://key@host/7` leads to `https://host/api/7/envelope/`; anything else is no address. */
fun reportAddress(dsn: String): ReportAddress? {
    val parts = Regex("^(https?)://([^@/:]+)@([^/]+)/(?:(.+)/)?([^/]+)$").matchEntire(dsn.trim()) ?: return null
    val (scheme, key, host, path, project) = parts.destructured
    val before = if (path.isEmpty()) "" else "/$path"
    return ReportAddress("$scheme://$host$before/api/$project/envelope/", key)
}

/** What a report says about the app and the phone. Nothing in it names the person. */
data class ReportedApp(val release: String, val environment: String, val android: String, val phone: String)

/**
 * A crash as Bugsink reads it (Sentry's event), with the error that caused it first in the
 * list and each error's oldest call first, as that format asks.
 */
fun crashEvent(id: String, at: Instant, error: Throwable, thread: String, app: ReportedApp): JSONObject {
    val chain = generateSequence(error) { it.cause.takeIf { cause -> cause !== it } }.take(MAX_CAUSES).toList()
    val values = JSONArray()
    for (one in chain.reversed()) {
        val frames = JSONArray()
        for (call in one.stackTrace.take(MAX_FRAMES).reversed()) {
            frames.put(
                JSONObject()
                    .put("module", call.className)
                    .put("function", call.methodName)
                    .put("filename", call.fileName ?: JSONObject.NULL)
                    .put("lineno", if (call.lineNumber > 0) call.lineNumber else JSONObject.NULL)
                    .put("in_app", call.className.startsWith("com.curolia.")),
            )
        }
        values.put(
            JSONObject()
                .put("type", one.javaClass.simpleName.ifEmpty { one.javaClass.name })
                .put("module", one.javaClass.`package`?.name ?: JSONObject.NULL)
                // An error's words can hold what a person typed or an address with their data.
                .put("value", one.message?.take(MAX_WORDS) ?: "")
                .put("stacktrace", JSONObject().put("frames", frames)),
        )
    }
    // The newest is the one that stopped the app.
    values.optJSONObject(values.length() - 1)?.put("mechanism", JSONObject().put("type", "UncaughtExceptionHandler").put("handled", false))
    return JSONObject()
        .put("event_id", id)
        .put("timestamp", at.toString())
        .put("platform", "java")
        .put("level", "fatal")
        .put("release", app.release)
        .put("environment", app.environment)
        .put("tags", JSONObject().put("app", "android").put("thread", thread))
        .put("contexts", JSONObject().put("os", JSONObject().put("name", "Android").put("version", app.android)).put("device", JSONObject().put("model", app.phone)))
        .put("exception", JSONObject().put("values", values))
}

/** The event as it is sent: three lines, the way Sentry's envelopes are written. */
fun envelope(event: JSONObject, sentAt: Instant): String =
    JSONObject().put("event_id", event.getString("event_id")).put("sent_at", sentAt.toString()).toString() + "\n" +
        JSONObject().put("type", "event").put("content_type", "application/json").toString() + "\n" +
        event.toString() + "\n"

private const val MAX_CAUSES = 8
private const val MAX_FRAMES = 100
private const val MAX_WORDS = 500

/**
 * Reports the app's crashes to Bugsink, as the website reports its errors (`bugsink.ts`), without
 * a library: a crash is written to a file as the app stops, and sent the next time it starts.
 * Without an address (`VITE_BUGSINK_DSN` at build time) nothing is kept or sent.
 */
object Crashes {
    private var installed = false

    fun install(context: Context, dsn: String, release: String, debug: Boolean) {
        val address = reportAddress(dsn) ?: return
        if (installed) return
        installed = true
        val folder = File(context.applicationContext.filesDir, "crashes")
        val app = ReportedApp(release, if (debug) "development" else "production", Build.VERSION.RELEASE, "${Build.MANUFACTURER} ${Build.MODEL}")
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Whatever goes wrong here, Android still gets the crash.
            runCatching {
                folder.mkdirs()
                val id = UUID.randomUUID().toString().replace("-", "")
                if ((folder.list()?.size ?: 0) < MAX_KEPT) File(folder, "$id.json").writeText(crashEvent(id, Instant.now(), error, thread.name, app).toString())
            }
            before?.uncaughtException(thread, error)
        }
        thread(name = "crash-reports", isDaemon = true) { runCatching { sendKept(folder, address) } }
    }

    private fun sendKept(folder: File, address: ReportAddress) {
        for (file in folder.listFiles().orEmpty()) {
            val event = runCatching { JSONObject(file.readText()) }.getOrNull()
            // A report Bugsink refuses is not sent again; one that could not be sent waits for the next start.
            if (event == null || send(envelope(event, Instant.now()), address)) file.delete()
        }
    }

    /** Whether the report is done with: taken or refused, but not lost on the way. */
    private fun send(body: String, address: ReportAddress): Boolean {
        val connection = URL(address.envelopeUrl).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-sentry-envelope")
            connection.setRequestProperty("X-Sentry-Auth", "Sentry sentry_version=7, sentry_client=curolia-android/1, sentry_key=${address.key}")
            connection.outputStream.use { it.write(body.toByteArray()) }
            val code = connection.responseCode
            Log.i("CuroliaCrashes", "Sent a crash report: $code")
            code < 500 && code != 429
        } catch (error: java.io.IOException) {
            false
        } finally {
            connection.disconnect()
        }
    }

    private const val MAX_KEPT = 5
    private const val TIMEOUT_MILLIS = 15_000
}
