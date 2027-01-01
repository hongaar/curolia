package com.curolia.app.ui.mapsettings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/** Puts text on the phone's clipboard; [label] is what Android may call it. */
internal fun copyText(context: Context, label: String, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
}
