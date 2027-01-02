package com.curolia.app.session

import android.content.Context
import com.curolia.app.BuildConfig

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
