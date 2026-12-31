package com.curolia.app.session

import android.content.Context
import com.curolia.app.BuildConfig
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin

/** Lets the web app keep its Supabase session in [SessionStore] instead of the web view's storage. */
@CapacitorPlugin(name = "Session")
class SessionPlugin : Plugin() {

    @PluginMethod
    fun get(call: PluginCall) {
        // JSObject drops a null value, and the web side reads a missing one as signed out.
        call.resolve(JSObject().put("value", sessionStore(context).fresh()))
    }

    @PluginMethod
    fun set(call: PluginCall) {
        val value = call.getString("value") ?: return call.reject("value is missing")
        sessionStore(context).set(value)
        call.resolve()
    }

    @PluginMethod
    fun remove(call: PluginCall) {
        sessionStore(context).set(null)
        call.resolve()
    }
}

private var store: SessionStore? = null

/** The app's session, for native screens too. */
@Synchronized
fun sessionStore(context: Context): SessionStore =
    store ?: SessionStore(
        storage = PreferencesStorage(context.applicationContext),
        refresh = SupabaseRefresh(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY),
    ).also { store = it }

private class PreferencesStorage(context: Context) : SessionStorage {
    private val preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString(KEY, null)

    override fun write(value: String?) {
        preferences.edit().apply { if (value == null) remove(KEY) else putString(KEY, value) }.apply()
    }

    private companion object {
        const val KEY = "supabase"
    }
}
