package com.curolia.app.nav

/**
 * The addresses the person went through, newest last, as a browser keeps its history. It is
 * never empty: going back from the only address leaves the app.
 */
class BackStack(start: String) {
    private val addresses = mutableListOf(start)

    val current: String get() = addresses.last()

    val all: List<String> get() = addresses.toList()

    /** Goes to [address]. With [replace] it takes the place of the current one, as after a sign in. */
    fun go(address: String, replace: Boolean = false) {
        if (replace) addresses.removeAt(addresses.lastIndex)
        if (addresses.lastOrNull() != address) addresses.add(address)
    }

    /** Goes one address back. False when there is none, which is when the app closes. */
    fun back(): Boolean {
        if (addresses.size < 2) return false
        addresses.removeAt(addresses.lastIndex)
        return true
    }

    /** Forgets where the person was and starts at [address], as after signing out. */
    fun restart(address: String) {
        addresses.clear()
        addresses.add(address)
    }
}
