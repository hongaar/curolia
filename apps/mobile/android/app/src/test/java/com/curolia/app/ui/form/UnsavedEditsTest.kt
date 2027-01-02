package com.curolia.app.ui.form

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.curolia.app.ui.map.FormSheets
import com.curolia.app.ui.map.SheetForm
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

private const val QUESTION = "Discard your changes?"

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UnsavedEditsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var unsaved by mutableStateOf(false)
    private val went = mutableListOf<String>()

    private fun show(dark: Boolean = false) = compose.setContent {
        CuroliaTheme(dark = dark) {
            val leave = askBeforeLeaving(unsaved) { went += "back" }
            TextButton(onClick = { leave { went += "arrow" } }) { Text("Arrow") }
        }
    }

    private fun pressBack() {
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun fromOutside(what: String) {
        compose.runOnUiThread { UnsavedEdits.leave { went += what } }
        compose.waitForIdle()
    }

    @Test
    fun leavesAtOnceWithoutEdits() {
        show()
        compose.onNodeWithText("Arrow").performClick()
        fromOutside("notification")
        assertEquals(listOf("arrow", "notification"), went)
    }

    @Test
    fun asksFirstWithEdits() {
        show()
        unsaved = true
        compose.onNodeWithText("Arrow").performClick()
        compose.onNodeWithText(QUESTION).assertIsDisplayed()
        captureScreenRoboImage()
        compose.onNodeWithText("Keep editing").performClick()
        compose.onNodeWithText(QUESTION).assertDoesNotExist()
        assertEquals(emptyList<String>(), went)

        compose.onNodeWithText("Arrow").performClick()
        compose.onNodeWithText("Discard").performClick()
        assertEquals(listOf("arrow"), went)
    }

    @Test
    fun asksInTheDark() {
        show(dark = true)
        unsaved = true
        compose.onNodeWithText("Arrow").performClick()
        compose.onNodeWithText(QUESTION).assertIsDisplayed()
        captureScreenRoboImage()
    }

    @Test
    fun androidsBackButtonAsksToo() {
        show()
        unsaved = true
        compose.waitForIdle()
        pressBack()
        assertEquals(emptyList<String>(), went)
        compose.onNodeWithText("Discard").performClick()
        assertEquals(listOf("back"), went)
    }

    @Test
    fun aTappedNotificationAsksUntilTheEditsAreSaved() {
        show()
        unsaved = true
        compose.waitForIdle()
        fromOutside("notification")
        compose.onNodeWithText("Discard").performClick()
        compose.waitForIdle()
        assertEquals(listOf("notification"), went)

        unsaved = false
        compose.waitForIdle()
        fromOutside("another")
        assertEquals(listOf("notification", "another"), went)
    }

    @Test
    fun theFormForANewMapAsksBeforeItCloses() {
        var form by mutableStateOf<SheetForm?>(SheetForm.NewMap)
        compose.setContent {
            CuroliaTheme(dark = false) {
                Box(Modifier.fillMaxSize()) { FormSheets(form, { form = it }, onNewMap = { _, _, done -> done(null) }, onSaveTag = { _, _, done -> done(null) }) }
            }
        }
        compose.onNodeWithText("Map").performTextInput("Family trips 2027")
        pressBack()
        compose.onNodeWithText("Keep editing").performClick()
        assertEquals(SheetForm.NewMap, form)
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Discard").performClick()
        compose.waitForIdle()
        assertNull(form)
    }
}
