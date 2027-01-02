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

internal fun lucide(name: String, vararg paths: String): ImageVector =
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

/** Lucide's `flag`, which reports a comment. */
val FlagIcon: ImageVector = lucide(
    "Flag",
    "M4 22V4a1 1 0 0 1 .4-.8A6 6 0 0 1 8 2c3 0 5 2 7.333 2q2 0 3.067-.8A1 1 0 0 1 20 4v10a1 1 0 0 1-.4.8A6 6 0 0 1 16 16c-3 0-5-2-8-2a6 6 0 0 0-4 1.528",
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

/** Lucide's `images`, the photo count on the web's gallery cards. */
val PhotosIcon: ImageVector = lucide(
    "Photos",
    "m22 11-1.296-1.296a2.4 2.4 0 0 0-3.408 0L11 16",
    "M4 8a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2",
    "M12.5 7a.5.5 0 1 0 1 0a.5.5 0 1 0-1 0",
    "M10 2h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z",
)

/** Lucide's `panel-right`, on the web blog's "Pin details". */
val PanelIcon: ImageVector = lucide(
    "Panel",
    "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
    "M15 3v18",
)

/** Lucide's `message-circle`, the number of comments on the web's blog. */
val CommentIcon: ImageVector = lucide(
    "Comment",
    "M2.992 16.342a2 2 0 0 1 .094 1.167l-1.065 3.29a1 1 0 0 0 1.236 1.168l3.413-.998a2 2 0 0 1 1.099.092 10 10 0 1 0-4.777-4.719",
)

/** Lucide's `grip-vertical`, the handle to drag a photo by. */
val GripIcon: ImageVector = lucide(
    "Grip",
    "M9 5h.01", "M9 12h.01", "M9 19h.01",
    "M15 5h.01", "M15 12h.01", "M15 19h.01",
)

/** Lucide's `ellipsis`, the menu of a photo. */
val EllipsisIcon: ImageVector = lucide("Ellipsis", "M5 12h.01", "M12 12h.01", "M19 12h.01")

/** Lucide's `map`, for what is about the map itself. */
val MapIcon: ImageVector = lucide(
    "Map",
    "M14.106 5.553a2 2 0 0 0 1.788 0l3.659-1.83A1 1 0 0 1 21 4.619v12.764a1 1 0 0 1-.553.894l-4.553 2.277a2 2 0 0 1-1.788 0l-4.212-2.106a2 2 0 0 0-1.788 0l-3.659 1.83A1 1 0 0 1 3 19.381V6.618a1 1 0 0 1 .553-.894l4.553-2.277a2 2 0 0 1 1.788 0z",
    "M15 5.764v15",
    "M9 3.236v15",
)
