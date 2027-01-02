package com.curolia.app.session

import org.json.JSONObject

/** Where [PasskeyOffer] keeps its answers; the phone's preferences in the app. */
interface OfferStorage {
    fun read(key: String): String?

    fun write(key: String, value: String)
}

/**
 * When to ask a person to add a passkey: after they signed in with their password, while their
 * account has none. "Not now" puts the question off for 30 days on this phone, and a second
 * "Not now" ends it there. The rules of the web's `apps/web/src/lib/passkey-offer.ts`, so change
 * them together.
 */
class PasskeyOffer(private val storage: OfferStorage, private val now: () -> Long = System::currentTimeMillis) {
    /** Whether this phone may ask the person now. */
    fun due(userId: String): Boolean {
        val last = storage.read(userId)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return true
        return last.optInt("times") < TIMES_ASKED_AT_MOST && now() - last.optLong("at") >= ASK_AGAIN_AFTER_MILLIS
    }

    fun declined(userId: String) {
        val times = (storage.read(userId)?.let { runCatching { JSONObject(it).optInt("times") }.getOrNull() } ?: 0) + 1
        storage.write(userId, JSONObject().put("times", times).put("at", now()).toString())
    }

    private companion object {
        const val ASK_AGAIN_AFTER_MILLIS = 30L * 24 * 60 * 60 * 1000
        const val TIMES_ASKED_AT_MOST = 2
    }
}
