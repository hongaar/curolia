package com.curolia.app.ui.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.curolia.app.ui.pin.MarkdownText

/** One of the texts in `packages/site/content/texts` (contact, privacy, terms, open source), which the web app passes. */
@Composable
fun TextRoute(title: String, body: String, onBack: () -> Unit, onNavigate: (path: String) -> Unit) {
    // A link from one text to another keeps this screen, which then starts at its top again.
    key(title) { TextScreen(title, body, onBack, rememberOpenLink(onNavigate)) }
}

@Composable
fun TextScreen(title: String, body: String, onBack: () -> Unit, onLink: (String) -> Unit) {
    Page(title, onBack) {
        item(key = "body") { MarkdownText(body, onLink) }
    }
}
