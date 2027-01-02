package com.curolia.app.data

import com.curolia.app.session.SessionStore
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

/** The signed-in person has to sign in again before this can work. */
class SignedOutException : IOException("Signed out")

/** The database refused on purpose; the message is written for the person, as the web shows it. */
class RefusedException(message: String) : IOException(message)

/** Supabase said no, with its own [answer], which names the rule that was broken. */
class AnsweredException(val status: Int, val answer: String?, message: String) : IOException(message) {
    private val json get() = runCatching { JSONObject(answer ?: "") }.getOrNull()

    /** Postgres' code for what went wrong, such as 23505 for a value that is taken. */
    val code: String? get() = json?.optString("code")?.ifEmpty { null }

    /** The database's own words. */
    val words: String get() = json?.optString("message").orEmpty()
}

/**
 * Supabase's REST API as the signed-in person, or as a visitor when nobody is signed in, so the
 * database's own access rules apply as they do on the web. Calls block: run them off the main thread.
 */
class SupabaseRest(
    private val supabaseUrl: String,
    private val publishableKey: String,
    private val session: SessionStore,
) : com.curolia.app.nav.MapRows {
    /** The signed-in person's id, or null when signed out. */
    override fun userId(): String? =
        session.fresh()?.let { JSONObject(it).optJSONObject("user")?.optString("id") }?.ifEmpty { null }

    /** The signed-in person's email address, or null when signed out. */
    override fun userEmail(): String? =
        session.fresh()?.let { JSONObject(it).optJSONObject("user")?.optString("email") }?.ifEmpty { null }

    /** Reads rows, for example `get("notifications?select=*&limit=100")`; the answer is a JSON array. */
    override fun get(pathAndQuery: String): String = request("GET", "/rest/v1/$pathAndQuery", null)

    /** Changes the rows a query names, for example `patch("pins?id=eq.1", fields)`. */
    fun patch(pathAndQuery: String, fields: JSONObject): String = request("PATCH", "/rest/v1/$pathAndQuery", fields.toString())

    /** Adds rows to a table. Every row needs the same fields. */
    fun insert(table: String, rows: JSONArray): String = request("POST", "/rest/v1/$table", rows.toString())

    /** Adds one row and gives it back as the database keeps it, in a JSON array. */
    fun insertReturning(table: String, row: JSONObject): String =
        send("POST", "/rest/v1/$table", row.toString().toByteArray(), "application/json", TIMEOUT_MILLIS, prefer = "return=representation")

    /** Adds a row, or changes the row that has the same values in the [same] columns. */
    fun upsert(table: String, same: String, row: JSONObject): String =
        send("POST", "/rest/v1/$table?on_conflict=$same", row.toString().toByteArray(), "application/json", TIMEOUT_MILLIS, prefer = "resolution=merge-duplicates")

    /** Removes the rows a query names, for example `delete("pin_tags?pin_id=eq.1")`. */
    fun delete(pathAndQuery: String): String = request("DELETE", "/rest/v1/$pathAndQuery", null)

    /** Calls a database function with named arguments. */
    override fun rpc(name: String, arguments: JSONObject): String =
        request("POST", "/rest/v1/rpc/$name", arguments.toString())

    /**
     * Addresses that show photos kept in the `pin-photos` storage for a week, by their path
     * (`signPinPhotoPaths` on the web). A path that cannot be signed is left out. A path keeps
     * the address it got first while the app runs (see [SignedPhotos]).
     */
    fun signedPhotoUrls(paths: List<String>): Map<String, String> {
        val now = System.currentTimeMillis()
        val known = paths.mapNotNull { path -> SignedPhotos.known(path, now)?.let { path to it } }.toMap()
        val missing = paths.filterNot { it in known }
        if (missing.isEmpty()) return known
        val body = JSONObject().put("expiresIn", PHOTO_URL_SECONDS).put("paths", JSONArray(missing))
        val signed = parseSignedUrls(request("POST", "/storage/v1/object/sign/pin-photos", body.toString()), "$supabaseUrl/storage/v1")
        SignedPhotos.keep(signed, now)
        return known + signed
    }

    /** An address that shows one stored photo in a size, for as long as [signedPhotoUrls] does. */
    fun signedPhotoUrl(path: String, size: ImageSize): String {
        // Both sides are given, or Supabase crops the side that is left out.
        val fit = JSONObject().put("width", size.side).put("height", size.side).put("resize", "contain")
        val body = JSONObject().put("expiresIn", PHOTO_URL_SECONDS).put("transform", fit)
        val answer = request("POST", "/storage/v1/object/sign/pin-photos/${storagePath(path)}", body.toString())
        val address = "$supabaseUrl/storage/v1" + JSONObject(answer).getString("signedURL")
        SignedPhotos.keep(mapOf(photoKey(path, size) to address), System.currentTimeMillis())
        return address
    }

    private fun storagePath(path: String) = path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    /** Puts a file in the `pin-photos` storage at [path]; a file that is already there is kept. */
    fun upload(path: String, bytes: ByteArray, contentType: String): String =
        send("POST", "/storage/v1/object/pin-photos/$path", bytes, contentType, UPLOAD_TIMEOUT_MILLIS)

    /** Takes a file out of the `pin-photos` storage. */
    fun removeStored(path: String): String = request("DELETE", "/storage/v1/object/pin-photos/$path", null)

    /** Puts a file in a storage everyone may read, in place of one that is already at [path]. */
    fun uploadPublic(bucket: String, path: String, bytes: ByteArray, contentType: String): String =
        send("POST", "/storage/v1/object/$bucket/$path", bytes, contentType, UPLOAD_TIMEOUT_MILLIS, replace = true)

    /** Reads a photo kept in the `pin-photos` storage. */
    fun storedPhoto(path: String): ByteArray {
        val address = signedPhotoUrls(listOf(path))[path] ?: throw IOException("No address for the photo")
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = UPLOAD_TIMEOUT_MILLIS
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("The photo could not be read: ${connection.responseCode}")
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    /** The address of a file in a storage everyone may read. */
    fun publicUrl(bucket: String, path: String): String = "$supabaseUrl/storage/v1/object/public/$bucket/$path"

    /** Takes a file out of a storage. */
    fun removeStored(bucket: String, path: String): String = request("DELETE", "/storage/v1/object/$bucket/$path", null)

    /** The address of an Edge Function. */
    fun functionUrl(slug: String): String = "$supabaseUrl/functions/v1/$slug"

    /** Calls an Edge Function, which may ask another service before it answers, and gives its answer. */
    fun callFunction(slug: String, body: JSONObject): String =
        send("POST", "/functions/v1/$slug", body.toString().toByteArray(), "application/json", FUNCTION_TIMEOUT_MILLIS)

    private fun request(method: String, path: String, body: String?): String =
        send(method, path, body?.toByteArray(), "application/json", TIMEOUT_MILLIS)

    private fun send(
        method: String,
        path: String,
        body: ByteArray?,
        contentType: String,
        timeout: Int,
        replace: Boolean = false,
        prefer: String? = null,
    ): String {
        // Signed out, a request goes as a visitor, who may read what is public.
        val token = session.fresh()?.let { JSONObject(it).getString("access_token") } ?: publishableKey
        val connection = URL(supabaseUrl + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = timeout
            connection.setRequestProperty("apikey", publishableKey)
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (replace) connection.setRequestProperty("x-upsert", "true")
            if (prefer != null) connection.setRequestProperty("Prefer", prefer)
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                val answer = runCatching { connection.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull()
                parseRefusal(answer)?.let { throw RefusedException(it) }
                throw AnsweredException(status, answer, "Supabase answered $status to $method $path")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 15_000
        const val UPLOAD_TIMEOUT_MILLIS = 120_000
        const val FUNCTION_TIMEOUT_MILLIS = 60_000
        const val PHOTO_URL_SECONDS = 7 * 24 * 60 * 60
    }
}

/** What one of Curolia's own database functions said when it refused, or null for any other error. */
fun parseRefusal(answer: String?): String? {
    val error = runCatching { JSONObject(answer ?: return null) }.getOrNull() ?: return null
    return error.optString("message").takeIf { error.optString("code") == RAISED_BY_FUNCTION && it.isNotBlank() }
}

/** Postgres' code for `raise exception` in a function. */
private const val RAISED_BY_FUNCTION = "P0001"

/** Storage's answer to a request for signed addresses, as a map from path to full address. */
fun parseSignedUrls(json: String, storageUrl: String): Map<String, String> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }
        .filter { !it.isNull("signedURL") && !it.isNull("path") }
        .associate { it.getString("path") to storageUrl + it.getString("signedURL") }
}

/**
 * The signed address each stored photo got, for as long as the app runs. A photo signed again
 * gets a new address, which the picture loader takes for a new photo and loads again, so every
 * screen asks here first and a photo that was shown once is shown at once the next time.
 */
internal object SignedPhotos {
    /** Well within the week an address works. */
    private const val KEPT_MILLIS = 24 * 60 * 60 * 1000L
    private val signed = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()

    fun known(path: String, now: Long): String? = signed[path]?.takeIf { now - it.second < KEPT_MILLIS }?.first

    fun keep(addresses: Map<String, String>, now: Long) {
        for ((path, address) in addresses) signed[path] = address to now
    }

    fun forget() = signed.clear()
}
