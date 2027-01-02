package com.curolia.app.ui.moderation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.curolia.app.data.RefusedException
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h760dp-mdpi")
class ModerationTest {
    @get:Rule
    val compose = createComposeRule()

    private val ben = Person("ben-id", "Ben")
    private val map = ReportTarget(ReportKind.Map, "map-id", ben)

    @Test
    fun aReportSaysWhatAndWhy() {
        val sent = reportArguments(map, ReportReason.ChildSafety, "  The second photo ")
        assertEquals("map", sent.getString("p_target_type"))
        assertEquals("map-id", sent.getString("p_target_id"))
        assertEquals("child_safety", sent.getString("p_reason"))
        assertEquals("The second photo", sent.getString("p_details"))
    }

    @Test
    fun onlySomeoneElseWithAnAccountCanBeBlocked() {
        assertEquals(ben, reportablePerson("ben-id", " Ben ", "anna-id"))
        assertEquals("this person", reportablePerson("ben-id", null, "anna-id")?.name)
        assertNull(reportablePerson("anna-id", "Anna", "anna-id"))
        assertNull(reportablePerson(null, "Visitor", "anna-id"))
    }

    @Test
    fun readsWhoIsBlocked() {
        val people = parseBlockedPeople(
            """[{"id":"ben-id","slug":"ben","display_name":"Ben","avatar_url":"https://x/ben.jpg","gravatar_hash":"ab"},
            {"id":"c","slug":"charlotte","display_name":null,"avatar_url":null,"gravatar_hash":null}]""",
        )
        assertEquals(BlockedPerson(ben, "https://x/ben.jpg"), people[0])
        assertEquals(BlockedPerson(Person("c", "charlotte"), null), people[1])
    }

    @Test
    fun onlyTheDatabasesOwnRefusalIsShown() {
        assertEquals("Try again tomorrow.", moderationProblem(RefusedException("Try again tomorrow."), "We couldn't send your report."))
        assertEquals("We couldn't send your report.", moderationProblem(IOException("timeout"), "We couldn't send your report."))
    }

    @Test
    fun aTappedReasonIsTaken() {
        var form = ReportForm()
        show(dark = false) { ReportFields(map, form, onForm = { form = it }) }
        compose.onNodeWithText("Hate or discrimination").performClick()
        assertEquals(ReportReason.Hate, form.reason)
        compose.onNodeWithText("Also block Ben").performClick()
        assertTrue(form.alsoBlock)
    }

    @Test
    @Config(qualifiers = "w360dp-h840dp-mdpi")
    fun reportLight() {
        show(dark = false) { ReportFields(map, ReportForm(reason = ReportReason.Spam), onForm = {}) }
        compose.onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h840dp-mdpi")
    fun reportDark() {
        val form = ReportForm(ReportReason.Harassment, "It is about me.", alsoBlock = true)
        show(dark = true) { ReportFields(ReportTarget(ReportKind.Comment, "c", ben), form, onForm = {}) }
        compose.onRoot().captureRoboImage()
    }

    @Test
    fun blockLight() {
        show(dark = false) { BlockDialog(ben, busy = false, onClose = {}, onBlock = {}) }
        compose.onNode(isDialog()).captureRoboImage()
    }

    @Test
    fun blockDark() {
        show(dark = true) { BlockDialog(ben, busy = false, onClose = {}, onBlock = {}) }
        compose.onNode(isDialog()).captureRoboImage()
    }

    private fun show(dark: Boolean, content: @Composable () -> Unit) = compose.setContent {
        CuroliaTheme(dark = dark) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp)) { content() } }
    }
}
