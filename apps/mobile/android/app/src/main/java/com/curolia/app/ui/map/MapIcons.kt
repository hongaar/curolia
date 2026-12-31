package com.curolia.app.ui.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/*
 * The web map's own icons (Lucide), for the controls Material's small icon set has no match for.
 * They are drawn in the color the `Icon` that shows them is given.
 */

private fun lucide(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        for (path in paths) {
            addPath(
                addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

/** Lucide's `tag`. */
val TagIcon: ImageVector = lucide(
    "Tag",
    "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z",
    "M7.5 7.5h.01",
)

/** Lucide's `scan`, the web map's "Fit pins". */
val FitIcon: ImageVector = lucide(
    "Fit",
    "M3 7V5a2 2 0 0 1 2-2h2",
    "M17 3h2a2 2 0 0 1 2 2v2",
    "M21 17v2a2 2 0 0 1-2 2h-2",
    "M7 21H5a2 2 0 0 1-2-2v-2",
)

/** Lucide's `locate`, the web map's "My location". */
val LocateIcon: ImageVector = lucide(
    "Locate",
    "M2 12h3",
    "M19 12h3",
    "M12 2v3",
    "M12 19v3",
    "M5 12a7 7 0 1 0 14 0a7 7 0 1 0-14 0",
)
