package com.curolia.app.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curolia.app.nav.LocalScreenInFront
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.map.TagIcon
import com.curolia.app.ui.map.lucide
import com.curolia.app.ui.theme.CuroliaColors
import com.curolia.app.ui.theme.CuroliaTheme
import org.json.JSONArray

/** A circle as a path, for Lucide's icons that have one. */
private fun circle(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

/* Lucide's icons of the web's tour. */
private val CompassIcon = lucide("Compass", circle(12f, 12f, 10f), "m16.24 7.76-1.804 5.411a2 2 0 0 1-1.265 1.265L7.76 16.24l1.804-5.411a2 2 0 0 1 1.265-1.265z")
private val LayersIcon = lucide(
    "Layers",
    "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z",
    "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12",
    "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17",
)
private val PinIcon = lucide("Pin", "M20 10c0 4.993-5.539 10.193-7.399 11.799a1 1 0 0 1-1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0", circle(12f, 10f, 3f))
private val SparklesIcon = lucide(
    "Sparkles",
    "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z",
    "M20 2v4",
    "M22 4h-4",
    circle(4f, 20f, 2f),
)
private val PuzzleIcon = lucide(
    "Puzzle",
    "M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z",
)
private val NewspaperIcon = lucide(
    "Newspaper",
    "M15 18h-5",
    "M18 14h-8",
    "M4 22h16a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2H8a2 2 0 0 0-2 2v16a2 2 0 0 1-4 0v-9a2 2 0 0 1 2-2h2",
    "M11 6h6a1 1 0 0 1 1 1v2a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z",
)
private val SearchIcon = lucide("Search", "m21 21-4.34-4.34", circle(11f, 11f, 8f))
private val ShareIcon = lucide("Share", circle(18f, 5f, 3f), circle(6f, 12f, 3f), circle(18f, 19f, 3f), "M8.59 13.51l6.83 3.98", "M15.41 6.51l-6.82 3.98")

/** One of the tour's five steps, in the web's order and colors (`onboarding-tour.tsx`, `onboarding.module.css`). */
private enum class TourStep(val icon: ImageVector, val eyebrow: String, val title: String) {
    Welcome(CompassIcon, "Welcome", "Welcome to Curolia"),
    Maps(LayersIcon, "Maps & pins", "Everything lives on a map"),
    FirstPin(PinIcon, "Your first pin", "Drop your first pin"),
    Features(SparklesIcon, "Core features", "Make it your own"),
    Plugins(PuzzleIcon, "One more thing", "Supercharge pins with plugins");

    /** The step's color and the one its banner fades into. */
    fun tones(colors: CuroliaColors): Pair<Color, Color> = when (this) {
        Welcome -> colors.chart1 to colors.chart5
        Maps -> colors.chart2 to colors.chart1
        FirstPin -> colors.chart3 to colors.chart5
        Features -> colors.tourViolet to colors.chart2
        Plugins -> colors.tourRose to colors.chart3
    }
}

/** The last step has three buttons, which fit a narrow phone with less room around their words. */
private val NARROW = PaddingValues(horizontal = 8.dp)

/** Below this height the banner is lower. */
private val SHORT_SCREEN = 600.dp

/** A plugin the tour's last step names. */
data class TourPlugin(val name: String, val description: String)

fun parseTourPlugins(json: String?): List<TourPlugin> {
    val rows = JSONArray(json ?: return emptyList())
    return (0 until rows.length()).map(rows::getJSONObject).map { TourPlugin(it.getString("name"), it.getString("description")) }
}

/**
 * Who has seen the tour while the app runs. The profile keeps that too, but a screen the app
 * has shown before is shown again with what it knew then, which would bring the tour back.
 */
object TourSeen {
    private var people by mutableStateOf(emptySet<String>())

    fun by(person: String): Boolean = person in people

    fun done(person: String) {
        people = people + person
    }
}

/**
 * The welcome tour for a new person, the web's `OnboardingTour`, so change them together: five
 * steps in a card over the screen. Every way out of it is the end of the tour ([onDone]), also
 * Android's back button; "Explore plugins" then leads to the plugins.
 * @param mapName the person's map, which the second step names.
 * @param start the step that is open from the start, for pictures of the tour.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Tour(mapName: String?, plugins: List<TourPlugin>, onDone: (explorePlugins: Boolean) -> Unit, start: Int = 0) {
    var index by remember { mutableIntStateOf(start) }
    val step = TourStep.entries[index]
    val (tone, alt) = step.tones(CuroliaTheme.colors)
    BackHandler(enabled = LocalScreenInFront.current) { onDone(false) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f))
            // Taps on the screen below do nothing while the tour is up.
            .clickable(interactionSource = null, indication = null) {}
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
            .semantics { contentDescription = "Welcome to Curolia" },
        contentAlignment = Alignment.Center,
    ) {
        // A short screen keeps its room for the words.
        val banner = if (maxHeight < SHORT_SCREEN) 104.dp else 152.dp
        Column(Modifier.widthIn(max = 480.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)) {
            Banner(step.icon, tone, alt, banner, onSkip = { onDone(false) })
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    step.eyebrow.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = lerp(MaterialTheme.colorScheme.onSurface, tone, 0.7f),
                )
                Text(step.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
                when (step) {
                    TourStep.Welcome -> Words(
                        "Curolia is your collaborative place-memory. Save the spots that matter as pins, group them into maps, and revisit " +
                            "your journeys together. This quick tour shows you the essentials in under a minute.",
                    )
                    TourStep.Maps -> Words(
                        "You already have a map called “${mapName ?: "your first map"}”. A map is a collection of pins, and each pin is a place " +
                            "you care about — complete with notes, tags, photos and dates. Create as many maps as you like for trips, food, hikes and more.",
                    )
                    // The web's words, with the phone's ways to add a pin in place of the right click and the pasted link.
                    TourStep.FirstPin -> Words(
                        "Pins are the heart of Curolia. Search for a place, pick it from the list, then tap Add pin — Curolia fills in the title " +
                            "and address automatically. You can also press and hold the map or share a link with a location with Curolia.",
                    )
                    TourStep.Features -> {
                        Words("A few things to explore once you have some pins on the map:")
                        val features = listOf(
                            Triple(TagIcon, "Tags & filters", "Color-code pins with tags and filter the map to focus on what matters."),
                            Triple(NewspaperIcon, "Map & blog views", "Switch between the live map and a chronological blog of your pins."),
                            Triple(SearchIcon, "Search", "Jump to any pin or place instantly with global search."),
                            Triple(ShareIcon, "Share maps", "Invite friends to collaborate or publish a map to share publicly."),
                        )
                        for (row in features.chunked(2)) {
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                for ((icon, title, text) in row) Feature(icon, title, text, tone, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                    TourStep.Plugins -> {
                        Words(
                            "Plugins enrich your pins automatically — pull in points of interest, weather, photos and music. Enable your first " +
                                "plugin to see Curolia do the work for you.",
                        )
                        for (plugin in plugins) PluginRow(plugin)
                    }
                }
            }
            // The buttons go below the dots where a narrow phone has no room for both beside each other.
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.height(40.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (dot in TourStep.entries.indices) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .clickable(onClickLabel = "Step ${dot + 1}", role = Role.Tab) { index = dot }
                                .size(if (dot == index) 20.dp else 8.dp, 8.dp)
                                .background(if (dot == index) tone else MaterialTheme.colorScheme.outlineVariant)
                                .semantics { contentDescription = "Go to step ${dot + 1}" },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (index > 0) TextButton(onClick = { index-- }, modifier = Modifier.defaultMinSize(minWidth = 1.dp), contentPadding = NARROW) { Text("Back") }
                    if (index == TourStep.entries.lastIndex) {
                        TextButton(onClick = { onDone(false) }, modifier = Modifier.defaultMinSize(minWidth = 1.dp), contentPadding = NARROW) { Text("Finish") }
                        FormButton(onClick = { onDone(true) }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Explore plugins", maxLines = 1, softWrap = false) }
                    } else {
                        FormButton(onClick = { index++ }) { Text(if (index == 0) "Take the tour" else "Next") }
                    }
                }
            }
        }
    }
}

/** The step's banner: its colors, its icon on a chip of glass, and the way out. */
@Composable
private fun Banner(icon: ImageVector, tone: Color, alt: Color, height: Dp, onSkip: () -> Unit) {
    val glass = Color.White
    Box(
        Modifier.fillMaxWidth().height(height).clipToBounds().background(Brush.linearGradient(listOf(tone, alt))),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.TopEnd).offset(x = 32.dp, y = (-56).dp).size(144.dp).background(glass.copy(alpha = 0.11f), CircleShape))
        Box(Modifier.align(Alignment.BottomStart).offset(x = (-24).dp, y = 44.dp).size(96.dp).background(glass.copy(alpha = 0.09f), CircleShape))
        Box(
            Modifier.size(68.dp).background(glass.copy(alpha = 0.26f), RoundedCornerShape(20.dp)).border(1.dp, glass.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = glass, modifier = Modifier.size(34.dp))
        }
        TextButton(onClick = onSkip, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) { Text("Skip", color = glass) }
    }
}

@Composable
private fun Words(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String, tone: Color, modifier: Modifier) {
    Column(
        modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(32.dp).background(tone.copy(alpha = 0.16f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = lerp(MaterialTheme.colorScheme.onSurface, tone, 0.78f), modifier = Modifier.size(17.dp))
        }
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PluginRow(plugin: TourPlugin) {
    Column(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(plugin.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text(plugin.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
