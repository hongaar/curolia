package com.curolia.app.ui.about

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// High enough for a whole page.
@Config(qualifiers = "w360dp-h1500dp")
class AboutScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val body = """
        Curolia is built in the open.

        ## Why open source matters to us

        Our code lives on [GitHub](https://github.com/hongaar/curolia). See also our [Privacy Policy](/privacy).

        - **Open source** — we prefer software we can read.
        - **Security** — sensible defaults and clear data handling.
    """.trimIndent()

    private val packages = listOf(
        Software("@babel/runtime", "MIT", "https://github.com/babel/babel", "7.29.7"),
        Software("react", "MIT", null, "19.3.1"),
    )

    @Test
    fun readsTheWebAppsPackages() = assertEquals(
        packages,
        parsePackages(
            """[{"name":"@babel/runtime","version":"7.29.7","licenses":"MIT","repository":"https://github.com/babel/babel"},
                {"name":"react","version":"19.3.1","licenses":"MIT"}]""",
        ),
    )

    private val software = listOf(
        Software("Geist", "OFL-1.1", "https://github.com/vercel/geist-font", null),
        Software("com.squareup.okhttp3:okhttp", "Apache-2.0", "https://github.com/square/okhttp", null),
    )

    @Test
    fun readsTheListGradleWrote() {
        val names = androidSoftware(ApplicationProvider.getApplicationContext<Context>().assets)
        for (one in software) assertTrue(one.name, one in names)
    }

    @Test
    fun textLight() = text(dark = false)

    @Test
    fun textDark() = text(dark = true)

    @Test
    fun licensesLight() = licenses(dark = false)

    @Test
    fun licensesDark() = licenses(dark = true)

    @Test
    fun sheetLight() = sheet(dark = false)

    @Test
    fun sheetDark() = sheet(dark = true)

    private fun sheet(dark: Boolean) {
        show(dark) { Box(Modifier.fillMaxSize()) { AboutSheet("1.2.3", onNavigate = {}, onClose = {}) } }
        compose.onRoot().captureRoboImage()
    }

    private fun text(dark: Boolean) {
        show(dark) { TextScreen("Open source at Curolia", body, onBack = {}, onLink = {}) }
        compose.onRoot().captureRoboImage()
    }

    private fun licenses(dark: Boolean) {
        show(dark) { LicensesScreen(software, packages, onBack = {}, onLink = {}, showPackagesAtStart = true) }
        compose.onRoot().captureRoboImage()
    }

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { CuroliaTheme(dark = dark) { content() } }
    }
}
