package com.curolia.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.curolia.app.R

/** Geist, the web app's `--font-sans`. One file holds every weight. */
@OptIn(ExperimentalTextApi::class)
private val Sans = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(R.font.geist, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    },
)

/** Faculty Glyphic, the web app's `--font-heading`. It has one weight, so headings are never bold. */
private val Heading = FontFamily(Font(R.font.faculty_glyphic, FontWeight.Normal))

private fun TextStyle.sans() = copy(fontFamily = Sans)

/** Headings as the web's `h1` to `h6`: the heading font at its one weight, set a little tighter. */
private fun TextStyle.heading() = copy(fontFamily = Heading, fontWeight = FontWeight.Normal, letterSpacing = (-0.025).em)

private val Material = Typography()

/** Material's sizes with the web app's two fonts: large titles in the heading font, the rest in Geist. */
internal val CuroliaTypography = Typography(
    displayLarge = Material.displayLarge.heading(),
    displayMedium = Material.displayMedium.heading(),
    displaySmall = Material.displaySmall.heading(),
    headlineLarge = Material.headlineLarge.heading(),
    headlineMedium = Material.headlineMedium.heading(),
    headlineSmall = Material.headlineSmall.heading(),
    titleLarge = Material.titleLarge.heading(),
    titleMedium = Material.titleMedium.sans(),
    titleSmall = Material.titleSmall.sans(),
    bodyLarge = Material.bodyLarge.sans(),
    bodyMedium = Material.bodyMedium.sans(),
    bodySmall = Material.bodySmall.sans(),
    labelLarge = Material.labelLarge.sans(),
    labelMedium = Material.labelMedium.sans(),
    labelSmall = Material.labelSmall.sans(),
)
