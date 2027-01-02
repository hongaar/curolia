package com.curolia.app.nav

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log

/**
 * Opens a page of the site in the phone's browser. The site's links open this app, so without the
 * selector, which only a browser answers to, Android would bring the page straight back here.
 */
fun Context.openInBrowser(page: Uri) {
    val open = Intent(Intent.ACTION_VIEW, page).apply {
        selector = Intent(Intent.ACTION_VIEW, Uri.fromParts("https", "", null)).addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    // A phone without a browser has nothing to open it with.
    runCatching { startActivity(open) }.onFailure { Log.w("CuroliaNav", "No browser to open a page in", it) }
}
