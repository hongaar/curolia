package com.curolia.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Tells screens that are kept while another covers them, such as the map, that what they show
 * has changed. A screen reads [pins] as a key of its loading and loads again when it goes up.
 */
object Changes {
    var pins by mutableIntStateOf(0)
        private set

    /** Counts the tags that were added, which changes no pin. */
    var tags by mutableIntStateOf(0)
        private set

    /** A pin was added, changed or removed, or a tag got another name, color or emoji. */
    fun pinsChanged() {
        pins++
    }

    /** A map got a new tag. */
    fun tagsChanged() {
        tags++
    }

    var notifications by mutableIntStateOf(0)
        private set

    /** The person got a notification, or one was read or removed, here or elsewhere ([LiveNotifications]). */
    fun notificationsChanged() {
        notifications++
    }
}
