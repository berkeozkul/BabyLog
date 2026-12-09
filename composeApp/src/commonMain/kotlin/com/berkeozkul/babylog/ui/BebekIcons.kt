package com.berkeozkul.babylog.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Circadian Field Notes line icon set: 24×24 grid, stroke only, round caps and joins.
 * Path data is copied verbatim from the design file so app and design stay identical.
 */
object BebekIcons {
    private val cache = HashMap<String, ImageVector>()

    fun line(pathData: String, strokeWidth: Float = 1.75f): ImageVector =
        cache.getOrPut("$strokeWidth|$pathData") {
            ImageVector.Builder(
                name = "bebek",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).addPath(
                pathData = addPathNodes(pathData),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ).build()
        }

    // Navigation
    const val Today = "M12 16a4 4 0 1 0 0 -8 4 4 0 0 0 0 8zM12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41"
    const val Health = "M19 14c1.49 -1.46 3 -3.21 3 -5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0 -3 .5 -4.5 2 -1.5 -1.5 -2.74 -2 -4.5 -2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7zM3.22 12H9.5l.5 -1 2 4.5 2 -7 1.5 3.5h5.27"
    const val Mom = "M19 21v-2a4 4 0 0 0 -4 -4H9a4 4 0 0 0 -4 4v2M12 11a4 4 0 1 0 0 -8 4 4 0 0 0 0 8z"
    const val Growth = "M3 3v16a2 2 0 0 0 2 2h16M7 16c1 -3 2 -6 4 -6s2.5 3 4.5 3S19 8 20 6"
    const val More = "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1H4a1 1 0 0 1 -1 -1V4a1 1 0 0 1 1 -1zM15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1V4a1 1 0 0 1 1 -1zM4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1H4a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1zM15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z"

    // Categories
    const val Sleep = "M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"
    const val Nurse = "M12 2.7l5.66 5.66a8 8 0 1 1 -11.31 0z"
    const val Formula = "M9 2h6M10 2v3.5L8 8.5V20a2 2 0 0 0 2 2h4a2 2 0 0 0 2 -2V8.5l-2 -3V2M8 12h8M8 16h8"
    const val Diaper = "M2.5 7h19v2.5A9.5 9.5 0 0 1 12 19a9.5 9.5 0 0 1 -9.5 -9.5zM7 7v2.5a5 5 0 0 0 10 0V7"
    const val Food = "M12 21v-9M9 3v4a3 3 0 0 0 6 0V3M12 10V3"
    const val Wake = Today
    const val Thermometer = "M14 4v10.54a4 4 0 1 1 -4 0V4a2 2 0 0 1 4 0z"
    const val Pill = "M10.5 20.5l10 -10a4.95 4.95 0 1 0 -7 -7l-10 10a4.95 4.95 0 1 0 7 7zM8.5 8.5l7 7"
    const val Pump = "M7 3h10v6a5 5 0 0 1 -10 0zM12 14v7M9 21h6"
    const val Fridge = "M7 3h10v18H7zM7 10h10M10 6v2M10 13v3"
    const val Freezer = "M12 3v18M4.2 7.5l15.6 9M4.2 16.5l15.6 -9M9.5 4.5L12 6l2.5 -1.5M9.5 19.5L12 18l2.5 1.5"
    const val Water = Nurse
    const val Vitamin = Pill

    // Health rows
    const val Calendar = "M8 2v4M16 2v4M3 10h18M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V6a2 2 0 0 1 2 -2z"
    const val Question = "M7.9 20A9 9 0 1 0 4 16.1L2 22zM9.09 9a3 3 0 0 1 5.83 1c0 2 -3 3 -3 3M12 17h.01"
    const val Tooth = "M7.5 3C5 3 4 5 4 7.5c0 3.5 1.2 6.3 2 10 .4 2 2.6 2 3 0l.6 -3.5h4.8l.6 3.5c.4 2 2.6 2 3 0 .8 -3.7 2 -6.5 2 -10C20 5 19 3 16.5 3 14.5 3 13.5 4 12 4S9.5 3 7.5 3z"
    const val Steps = "M3 20h4v-5h4v-5h4V5h6"
    const val Report = "M15 2H6a2 2 0 0 0 -2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2 -2V7zM14 2v5h6M16 13H8M16 17H8"

    // More rows
    const val Baby = "M12 12a4 4 0 1 0 0 -8 4 4 0 0 0 0 8zM6 21v-1a6 6 0 0 1 12 0v1"
    const val Family = "M8 11a3 3 0 1 0 0 -6 3 3 0 0 0 0 6zM17 11a3 3 0 1 0 0 -6 3 3 0 0 0 0 6zM2 20a6 6 0 0 1 12 0M14 20a5 5 0 0 1 8 0"
    const val Image = "M4 5h16v14H4zM4 15l4 -4 5 5 3 -3 4 4"
    const val Sound = "M4 10v4M8 7v10M12 4v16M16 8v8M20 11v2"
    const val Assistant = "M4 5h16v11H9l-5 4zM9 10h6"
    const val Bell = "M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 20h4"
    const val Grid = "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z"
    const val Moon = "M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z"
    const val Cloud = "M7 18a4 4 0 0 1 0 -8 6 6 0 0 1 11.5 2A3 3 0 0 1 17 18zM12 11v5M10 14l2 2 2 -2"
    const val Lock = "M5 11h14v9H5zM8 11V8a4 4 0 0 1 8 0v3"
    const val Doc = "M6 3h9l4 4v14H6zM9 12h7M9 16h7"
    const val Help = "M12 21a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9.5 9a2.5 2.5 0 0 1 5 .5c0 1.5 -2.5 2 -2.5 3.5M12 17h.01"

    // Generic
    const val Check = "M5 12l4 4 10 -10"
    const val Close = "M6 6l12 12M18 6L6 18"
    const val ChevronRight = "M9 6l6 6 -6 6"
    const val ChevronLeft = "M15 6l-6 6 6 6"
    const val ChevronDown = "M6 9l6 6 6 -6"
    const val Plus = "M12 5v14M5 12h14"
    const val Warning = "M12 3l9 16H3zM12 10v4M12 17h.01"
    const val Info = "M12 21a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM12 11v5M12 8h.01"
    const val Heart = "M19 14c1.49 -1.46 3 -3.21 3 -5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0 -3 .5 -4.5 2 -1.5 -1.5 -2.74 -2 -4.5 -2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7z"
    const val Sort = "M7 4v16M3 8l4 -4 4 4M17 20V4M13 16l4 4 4 -4"
    const val Phone = "M5 4h4l2 5 -2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1 -2 2A16 16 0 0 1 3 6a2 2 0 0 1 2 -2"
    const val Upload = "M12 3v12M7 8l5 -5 5 5M5 14v6h14v-6"
    const val Trash = "M4 7h16M9 7V4h6v3M6 7l1 13h10l1 -13"
    const val Edit = "M4 20h4L19 9l-4 -4L4 16zM14 6l4 4"
    const val Send = "M4 12l16 -8 -6 16 -3 -7z"
    const val Pause = "M8 5v14M16 5v14"
    const val Sync = "M20 12a8 8 0 0 1 -14 5M4 12a8 8 0 0 1 14 -5M18 3v4h-4M6 21v-4h4"
    const val Offline = "M3 3l18 18M8.5 8.5A6 6 0 0 0 6 16h11M17.5 10A6 6 0 0 0 12 6"
    const val Ruler = "M3 17L17 3l4 4L7 21zM7 13l2 2M10 10l2 2M13 7l2 2"
    const val Mic = "M12 3a3 3 0 0 1 3 3v6a3 3 0 0 1 -6 0V6a3 3 0 0 1 3 -3zM5 11a7 7 0 0 0 14 0M12 18v3"
    const val Wave = "M2 12c2 -4 4 -4 6 0s4 4 6 0 4 -4 6 0"
    const val More3 = "M4 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0M11 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0M18 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0"

    private const val Face = "M12 21a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10h.01M15 10h.01"
    val Moods = listOf(
        Face + "M8.5 16.5c2 -2 5 -2 7 0",
        Face + "M8.5 15.5h7",
        Face + "M9 15c2 1 4 1 6 0",
        Face + "M8.5 14.5c2 2.5 5 2.5 7 0",
        Face + "M8 14h8a4 4 0 0 1 -8 0z",
    )
}

/** Draws one design line icon. [path] is one of the [BebekIcons] constants. */
@Composable
fun BebekIcon(
    path: String,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = Color.Unspecified,
    strokeWidth: Float = 1.75f,
) {
    Icon(
        imageVector = BebekIcons.line(path, strokeWidth),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        tint = if (tint == Color.Unspecified) androidx.compose.material3.LocalContentColor.current else tint,
    )
}

/** ImageVector accessors for the line icon set, named by meaning. */
object LineIcons {
    val Clock: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM12 7v5l3 2")
    val Chat: ImageVector get() = BebekIcons.line("M21 12a8 8 0 01-11.6 7.1L4 20l1-4.6A8 8 0 1121 12zM8.5 12h.01M12 12h.01M15.5 12h.01")
    val Sprout: ImageVector get() = BebekIcons.line("M12 21v-9M12 12c0-4 3-7 8-7 0 4-3 7-8 7zM12 14c0-3-2.5-5.5-7-5.5 0 3.5 2.5 5.5 7 5.5")
    val Search: ImageVector get() = BebekIcons.line("M11 18a7 7 0 100-14 7 7 0 000 14zM20 20l-4-4")
    val Eye: ImageVector get() = BebekIcons.line("M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 15a3 3 0 100-6 3 3 0 000 6z")
    val Smile: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM8.5 14a4.5 4.5 0 007 0M9 9.5h.01M15 9.5h.01")
    val Bulb: ImageVector get() = BebekIcons.line("M9 18h6M10 21h4M12 3a6 6 0 00-3.5 10.9c.6.5 1 1.2 1 2V16h5v-.1c0-.8.4-1.5 1-2A6 6 0 0012 3z")
    val Move: ImageVector get() = BebekIcons.line("M13 4.5a1.5 1.5 0 100-3 1.5 1.5 0 000 3zM7 21l3-6 3 2v5M9.5 11l2-3 3 2.5 3 .5M11.5 8l-3 1-2 3")
    val Question: ImageVector get() = BebekIcons.line(BebekIcons.Question)
    val Tooth: ImageVector get() = BebekIcons.line(BebekIcons.Tooth)
    val Fridge: ImageVector get() = BebekIcons.line(BebekIcons.Fridge)
    val Doc: ImageVector get() = BebekIcons.line(BebekIcons.Doc)
    val Phone: ImageVector get() = BebekIcons.line(BebekIcons.Phone)
    val Edit: ImageVector get() = BebekIcons.line(BebekIcons.Edit)
    val Upload: ImageVector get() = BebekIcons.line(BebekIcons.Upload)
    val Mic: ImageVector get() = BebekIcons.line(BebekIcons.Mic)
    val Send: ImageVector get() = BebekIcons.line(BebekIcons.Send)
    val Close: ImageVector get() = BebekIcons.line(BebekIcons.Close)
    val Sort: ImageVector get() = BebekIcons.line(BebekIcons.Sort)
    val Pause: ImageVector get() = BebekIcons.line(BebekIcons.Pause)

    val Assistant: ImageVector get() = BebekIcons.line(BebekIcons.Assistant)
    val Baby: ImageVector get() = BebekIcons.line(BebekIcons.Baby)
    val Bell: ImageVector get() = BebekIcons.line(BebekIcons.Bell)
    val Calendar: ImageVector get() = BebekIcons.line(BebekIcons.Calendar)
    val Check: ImageVector get() = BebekIcons.line(BebekIcons.Check)
    val ChevronDown: ImageVector get() = BebekIcons.line(BebekIcons.ChevronDown)
    val ChevronLeft: ImageVector get() = BebekIcons.line(BebekIcons.ChevronLeft)
    val ChevronRight: ImageVector get() = BebekIcons.line(BebekIcons.ChevronRight)
    val Cloud: ImageVector get() = BebekIcons.line(BebekIcons.Cloud)
    val Diaper: ImageVector get() = BebekIcons.line(BebekIcons.Diaper)
    val Family: ImageVector get() = BebekIcons.line(BebekIcons.Family)
    val Food: ImageVector get() = BebekIcons.line(BebekIcons.Food)
    val Formula: ImageVector get() = BebekIcons.line(BebekIcons.Formula)
    val Freezer: ImageVector get() = BebekIcons.line(BebekIcons.Freezer)
    val Grid: ImageVector get() = BebekIcons.line(BebekIcons.Grid)
    val Health: ImageVector get() = BebekIcons.line(BebekIcons.Health)
    val Heart: ImageVector get() = BebekIcons.line(BebekIcons.Heart)
    val Help: ImageVector get() = BebekIcons.line(BebekIcons.Help)
    val Image: ImageVector get() = BebekIcons.line(BebekIcons.Image)
    val Info: ImageVector get() = BebekIcons.line(BebekIcons.Info)
    val Lock: ImageVector get() = BebekIcons.line(BebekIcons.Lock)
    val Minus: ImageVector get() = BebekIcons.line("M5 12h14")
    val Moon: ImageVector get() = BebekIcons.line(BebekIcons.Moon)
    val More3: ImageVector get() = BebekIcons.line(BebekIcons.More3)
    val Nurse: ImageVector get() = BebekIcons.line(BebekIcons.Nurse)
    val Offline: ImageVector get() = BebekIcons.line(BebekIcons.Offline)
    val Pill: ImageVector get() = BebekIcons.line(BebekIcons.Pill)
    val Play: ImageVector get() = BebekIcons.line("M7 4l13 8 -13 8z")
    val Plus: ImageVector get() = BebekIcons.line(BebekIcons.Plus)
    val Pump: ImageVector get() = BebekIcons.line(BebekIcons.Pump)
    val Report: ImageVector get() = BebekIcons.line(BebekIcons.Report)
    val Ruler: ImageVector get() = BebekIcons.line(BebekIcons.Ruler)
    val Sleep: ImageVector get() = BebekIcons.line(BebekIcons.Sleep)
    val Sound: ImageVector get() = BebekIcons.line(BebekIcons.Sound)
    val Steps: ImageVector get() = BebekIcons.line(BebekIcons.Steps)
    val Stop: ImageVector get() = BebekIcons.line("M6 6h12v12H6z")
    val Sync: ImageVector get() = BebekIcons.line(BebekIcons.Sync)
    val Thermometer: ImageVector get() = BebekIcons.line(BebekIcons.Thermometer)
    val Today: ImageVector get() = BebekIcons.line(BebekIcons.Today)
    val Trash: ImageVector get() = BebekIcons.line(BebekIcons.Trash)
    val Warning: ImageVector get() = BebekIcons.line(BebekIcons.Warning)
    val Water: ImageVector get() = BebekIcons.line(BebekIcons.Water)
    val Wave: ImageVector get() = BebekIcons.line(BebekIcons.Wave)
}
