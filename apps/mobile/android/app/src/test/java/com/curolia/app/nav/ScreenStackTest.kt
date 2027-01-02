package com.curolia.app.nav

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ScreenStackTest {
    private var pinsOpened = 0
    private var listsOpened = 0
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible().get()
    private val stack = ScreenStack(
        activity,
        mapOf(
            "gallery" to Screen(keep = true) { remember { listsOpened++ } },
            "pin" to Screen { remember { pinsOpened++ } },
        ),
    )

    private fun go(from: String?, to: String, id: String) {
        from?.let(stack::hide)
        stack.show(to, JSONObject().put("id", id))
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** The page slides out of sight when it is left, so the next pin must not get that same page while it is still drawn. */
    @Test
    fun aPinOpenedRightAfterLeavingAnotherIsANewPage() {
        go(null, "gallery", "map")
        go("gallery", "pin", "tram")
        go("pin", "gallery", "map")
        go("gallery", "pin", "bus")
        assertEquals(2, pinsOpened)
        assertEquals(1, listsOpened)
        assertEquals("bus", stack.params("pin")?.getString("id"))
    }

    @Test
    fun aPinSwipedToKeepsThePage() {
        go(null, "pin", "tram")
        go(null, "pin", "bus")
        assertEquals(1, pinsOpened)
    }
}
