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

    /** Seçili alt menü sekmesi: dolgulu şekil + 2 px çizgi (tasarım kuralı). */
    fun navSelected(pathData: String): ImageVector {
        val fillPath = NAV_FILLS[pathData] ?: return line(pathData, 2f)
        return cache.getOrPut("nav|$pathData") {
            ImageVector.Builder("bebek-nav", 24.dp, 24.dp, 24f, 24f)
                .addPath(pathData = addPathNodes(fillPath), fill = SolidColor(Color.Black))
                .addPath(
                    pathData = addPathNodes(pathData), fill = null, stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                ).build()
        }
    }
    private val NAV_FILLS by lazy {
        mapOf(
            Today to "M6.5 18.5a5.5 5.5 0 0111 0z",
            Health to "M12 20.5s-8-4.7-8-10.6A4.6 4.6 0 0112 7a4.6 4.6 0 018 2.9c0 5.9-8 10.6-8 10.6z",
            Mom to "M12 10.5a3.5 3.5 0 100-7 3.5 3.5 0 000 7zM5 21a7 7 0 0114 0z",
            More to "M4 4h6.5v6.5H4z",
        )
    }

    // Navigation
    const val Today = "M3 18.5h18M6.5 18.5a5.5 5.5 0 0111 0M12 6.5v3M5.4 10.7l2 1.4M18.6 10.7l-2 1.4"
    const val Health = "M12 20.5s-8-4.7-8-10.6A4.6 4.6 0 0112 7a4.6 4.6 0 018 2.9c0 5.9-8 10.6-8 10.6zM7.5 12.5h2.3l1.2-2 2 4 1.2-2h2.3"
    const val Mom = "M12 10.5a3.5 3.5 0 100-7 3.5 3.5 0 000 7zM8.5 7c0 3.2-.6 5-2 6.3M15.5 7c0 3.2.6 5 2 6.3M5 21a7 7 0 0114 0z"
    const val Growth = "M3.5 3.5v15a2 2 0 002 2h15M7.5 16c1.2-3.3 2.4-6 4.3-6 1.8 0 2.2 2.6 4 2.6 1.6 0 2.6-3.1 3.7-5.6"
    const val More = "M4 4h6.5v6.5H4zM13.5 4H20v6.5h-6.5zM4 13.5h6.5V20H4zM13.5 13.5H20V20h-6.5z"

    // Categories
    const val Sleep = "M19.5 14.6A7.5 7.5 0 019.4 4.5a7.5 7.5 0 1010.1 10.1zM15 3.5h4l-4 4h4"
    const val Nurse = "M12 3.5c3.2 3.8 6 7.2 6 10.5a6 6 0 01-12 0c0-3.3 2.8-6.7 6-10.5zM9.4 14.6a2.6 2.6 0 002.6 2.6"
    const val Formula = "M10 2.5h4M10.6 2.5v2.1c0 .6-.3 1.1-.7 1.4L9 6.9a2.4 2.4 0 00-1 1.9V19a2.5 2.5 0 002.5 2.5h3A2.5 2.5 0 0016 19V8.8a2.4 2.4 0 00-1-1.9L14.1 6c-.4-.3-.7-.8-.7-1.4V2.5M8 11.5h2.5M8 14.5h2M8 17.5h2.5"
    const val Diaper = "M3.5 6.5h17v3.2c0 2.3-1.7 4.2-4 4.8L15 16v2.5H9V16l-1.5-1.5c-2.3-.6-4-2.5-4-4.8zM6.5 6.5v2.5M17.5 6.5v2.5"
    const val Food = "M3.5 12.5h17a8.5 8.5 0 01-17 0zM13.5 12.5l4.8-8.3a1.3 1.3 0 012.2 1.3l-3.2 7M9 21h6"
    const val Wake = "M3 18.5h18M7 18.5a5 5 0 0110 0M12 7.5v3M5.7 11.6l1.9 1.3M18.3 11.6l-1.9 1.3M9 21h6"
    const val Thermometer = "M10 13.6V5a2 2 0 014 0v8.6a4 4 0 11-4 0zM12 9v8M16.5 5.5h2M16.5 8.5h1.5"
    const val Pill = "M15 3l6 6M18 6l-8.8 8.8-3.4 1 1-3.4L15.6 3.6M6.7 17.3L3.5 20.5"
    const val Pump = "M4.5 4h9l-3 4.5h-3zM9 8.5v2M6.5 10.5h5v8.2a2.5 2.5 0 01-5 0zM13.5 6h3.5a2.5 2.5 0 012.5 2.5v1.5M6.5 14.5h2"
    const val Fridge = "M6 2.5h12v19H6zM6 10h12M9.2 5.5v2M9.2 13v3"
    const val Freezer = "M12 2.5v19M4 7l16 10M4 17L20 7M9.5 4L12 5.5 14.5 4M9.5 20l2.5-1.5 2.5 1.5"
    const val Water = "M3.5 6.5h17v3.2c0 2.3-1.7 4.2-4 4.8L15 16v2.5H9V16l-1.5-1.5c-2.3-.6-4-2.5-4-4.8zM6.5 6.5v2.5M17.5 6.5v2.5M12 8.5c.7.9 1.1 1.5 1.1 2.1a1.1 1.1 0 01-2.2 0c0-.6.4-1.2 1.1-2.1z"
    const val Vitamin = "M10.4 20.6a4.9 4.9 0 01-7-7l5.2-5.2a4.9 4.9 0 017 7zM6 11l7 7M17 3.5l.6 1.4 1.4.6-1.4.6-.6 1.4-.6-1.4-1.4-.6 1.4-.6z"

    // Health rows
    const val Calendar = "M7.5 2.5v4M16.5 2.5v4M3.5 10h17M5.5 4.5h13a2 2 0 012 2v12a2 2 0 01-2 2h-13a2 2 0 01-2-2v-12a2 2 0 012-2zM8 14h2M14 14h2M8 17.5h2"
    const val Question = "M4 5.5A2.5 2.5 0 016.5 3h11A2.5 2.5 0 0120 5.5v8a2.5 2.5 0 01-2.5 2.5H10l-4.5 4v-4A1.5 1.5 0 014 14.5zM9.8 7.8a2.3 2.3 0 014.4.9c0 1.5-2.2 1.9-2.2 3.1M12 13.6h.01"
    const val Tooth = "M8 3C5.5 3 4 4.8 4 7.4c0 2.6 1 4.6 1.6 7.4.5 2.4.9 5.7 2.6 5.7 1.6 0 1.6-3.5 2.1-5 .3-1 .9-1.5 1.7-1.5s1.4.5 1.7 1.5c.5 1.5.5 5 2.1 5 1.7 0 2.1-3.3 2.6-5.7.6-2.8 1.6-4.8 1.6-7.4C20 4.8 18.5 3 16 3c-1.6 0-2.6.9-4 .9S9.6 3 8 3z"
    const val Steps = "M3 20.5h5v-5h5v-5h5v-7M18 3.5l3 1.5-3 1.5"
    const val Report = "M14 2.5H6.5a2 2 0 00-2 2v15a2 2 0 002 2h11a2 2 0 002-2V8zM14 2.5V8h5.5M8.5 17.5v-3M12 17.5v-6M15.5 17.5v-4"

    // More rows
    const val Baby = "M12 21a8.5 8.5 0 100-17 8.5 8.5 0 000 17zM12.3 4.1c-1.4-.4-2.7.2-2.8 1.4-.1 1 .9 1.7 1.9 1.3M9.3 12.4v.6M14.7 12.4v.6M10 16c1.1.8 2.9.8 4 0"
    const val Family = "M8.5 10a3 3 0 100-6 3 3 0 000 6zM16.5 11a2.5 2.5 0 100-5 2.5 2.5 0 000 5zM2.5 20.5a6 6 0 0112 0M14.2 20.5a4.5 4.5 0 017.3-3.6"
    const val Image = "M4.5 5h15A1.5 1.5 0 0121 6.5v11a1.5 1.5 0 01-1.5 1.5h-15A1.5 1.5 0 013 17.5v-11A1.5 1.5 0 014.5 5zM3 15.5l5-4.5 4 3.5 3-2.5 6 5M16 9.5v.01"
    const val Sound = "M4 10v4M8 7v10M12 4v16M16 8v8M20 10.5v3"
    const val Assistant = "M4 6a3 3 0 013-3h10a3 3 0 013 3v7a3 3 0 01-3 3h-5l-5 4v-4a3 3 0 01-3-3zM9 9.5h.01M15 9.5h.01M9.5 12.2a3.5 3.5 0 005 0"
    const val Bell = "M6 16.5V11a6 6 0 0112 0v5.5l1.5 1.5h-15zM10 20.5a2.2 2.2 0 004 0"
    const val Grid = "M4 4h6.5v6.5H4zM13.5 4H20v6.5h-6.5zM4 13.5h6.5V20H4zM13.5 13.5H20V20h-6.5z"
    const val Moon = "M19.5 14.6A7.5 7.5 0 019.4 4.5a7.5 7.5 0 1010.1 10.1zM15 3.5h4l-4 4h4"
    const val Cloud = "M7 18.5a4.5 4.5 0 01-.6-9A6 6 0 0118 9.5a4.5 4.5 0 01-.5 9M12 12v8M9 17l3 3 3-3"
    const val Lock = "M6.5 10.5h11a1.5 1.5 0 011.5 1.5v7.5a1.5 1.5 0 01-1.5 1.5h-11A1.5 1.5 0 015 19.5V12a1.5 1.5 0 011.5-1.5zM8 10.5V7.5a4 4 0 018 0v3M12 14.5v2"
    const val Doc = "M14 2.5H6.5a2 2 0 00-2 2v15a2 2 0 002 2h11a2 2 0 002-2V8zM14 2.5V8h5.5M8.5 17.5v-3M12 17.5v-6M15.5 17.5v-4"
    const val Help = "M12 21a9 9 0 100-18 9 9 0 000 18zM9.6 9.2a2.5 2.5 0 014.8.8c0 1.7-2.4 2-2.4 3.6M12 17v.01"

    // Generic
    const val Check = "M4.5 12.5l4.5 4.5L19.5 6.5"
    const val Close = "M6 6l12 12M18 6L6 18"
    const val ChevronRight = "M9 5l7 7-7 7"
    const val ChevronLeft = "M15 5l-7 7 7 7"
    const val ChevronDown = "M5 9l7 7 7-7"
    const val Plus = "M12 5v14M5 12h14"
    const val Warning = "M10.3 4.2L2.8 17.5A2 2 0 004.5 20.5h15a2 2 0 001.7-3L13.7 4.2a2 2 0 00-3.4 0zM12 9.5v4M12 17v.01"
    const val Info = "M12 21a9 9 0 100-18 9 9 0 000 18zM12 11v5.5M12 7.8v.01"
    const val Heart = "M12 20s-8-4.7-8-10.5A4.5 4.5 0 0112 6.8a4.5 4.5 0 018 2.7C20 15.3 12 20 12 20z"
    const val Sort = "M7 4v16M3.5 7.5L7 4l3.5 3.5M17 20V4M13.5 16.5L17 20l3.5-3.5"
    const val Phone = "M5 3.5h3.5l2 5-2.5 1.5a11 11 0 005.5 5.5l1.5-2.5 5 2v3.5a2 2 0 01-2 2A16.5 16.5 0 013 5.5a2 2 0 012-2z"
    const val Upload = "M12 3v12M7.5 7.5L12 3l4.5 4.5M5 13v5.5A2.5 2.5 0 007.5 21h9a2.5 2.5 0 002.5-2.5V13"
    const val Trash = "M4 7h16M9.5 7V4.5h5V7M6.5 7l.9 12.2a2 2 0 002 1.8h5.2a2 2 0 002-1.8L17.5 7M10 11v6M14 11v6"
    const val Edit = "M4 20h4L18.8 9.2a2.1 2.1 0 00-3-3L5 17v3zM14.3 7.7l3 3"
    const val Send = "M21 3L10.5 13.5M21 3l-6.5 18-4-7.5-7.5-4z"
    const val Pause = "M8 5v14M16 5v14"
    const val Sync = "M20 11.5a8 8 0 00-14.3-4.8M4 12.5a8 8 0 0014.3 4.8M5.5 3v4h4M18.5 21v-4h-4"
    const val Offline = "M3 3l18 18M7 18.5a4.5 4.5 0 01-.8-8.9M10.2 6.3A6 6 0 0118 9.5a4.5 4.5 0 011.9 8.3"
    const val Ruler = "M11 19a7 7 0 100-14 7 7 0 000 14zM11 14.5a2.5 2.5 0 100-5 2.5 2.5 0 000 5zM11 19h10v-3.5M14.5 19v-2M18 19v-2"
    const val Mic = "M12 3a3 3 0 013 3v6a3 3 0 01-6 0V6a3 3 0 013-3zM5.5 11.5a6.5 6.5 0 0013 0M12 18v3"
    const val Wave = "M3 12c1.5-3 3-3 4.5 0s3 3 4.5 0 3-3 4.5 0 3 3 4.5 0"
    const val More3 = "M4 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0M11 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0M18 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0"

    val Moods = listOf(
        "M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M8.8 16.5c2-1.8 4.4-1.8 6.4 0",
        "M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M9 15.5h6",
        "M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M9 15c2 1 4 1 6 0",
        "M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M8.6 14.3c1.9 2.3 4.9 2.3 6.8 0",
        "M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M8 13.8h8a4 4 0 01-8 0z",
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
    val Clock: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM12 7v5l3.2 2")
    val Chat: ImageVector get() = BebekIcons.line("M4 6a3 3 0 013-3h10a3 3 0 013 3v7a3 3 0 01-3 3h-5l-5 4v-4a3 3 0 01-3-3zM9 9.5h.01M15 9.5h.01M9.5 12.2a3.5 3.5 0 005 0")
    val Sprout: ImageVector get() = BebekIcons.line("M12 21v-7.5M12 13.5C12 9.6 9.3 7 4.5 7c0 3.9 2.7 6.5 7.5 6.5zM12 11.5c0-3.4 2.3-6 7-6 0 3.4-2.3 6-7 6zM8 21h8")
    val Search: ImageVector get() = BebekIcons.line("M12 6.5C10.2 5 7.6 4.5 3.5 4.5v14c4.1 0 6.7.5 8.5 2 1.8-1.5 4.4-2 8.5-2v-14c-4.1 0-6.7.5-8.5 2zM12 6.5v14M15.5 5v5l1.5-1.2L18.5 10V4.7")
    val Eye: ImageVector get() = BebekIcons.line("M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 15a3 3 0 100-6 3 3 0 000 6z")
    val Smile: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M8.6 14.3c1.9 2.3 4.9 2.3 6.8 0")
    val Bulb: ImageVector get() = BebekIcons.line("M9 18.5h6M10 21h4M12 3a6 6 0 00-3.5 10.9c.6.4 1 1.1 1 1.9v.7h5v-.7c0-.8.4-1.5 1-1.9A6 6 0 0012 3z")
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
    val Play: ImageVector get() = BebekIcons.line("M7.5 4.8v14.4a1 1 0 001.5.9l11.4-7.2a1 1 0 000-1.8L9 3.9a1 1 0 00-1.5.9z")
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

/** Tasarımdaki ikon seti (91 ikon, tek çizim dili). Yol verisi tasarım dosyasından birebir alınmıştır. */
object BtIcons {
    val NavBugun: ImageVector get() = BebekIcons.line("M3 18.5h18M6.5 18.5a5.5 5.5 0 0111 0M12 6.5v3M5.4 10.7l2 1.4M18.6 10.7l-2 1.4")
    val NavSaglik: ImageVector get() = BebekIcons.line("M12 20.5s-8-4.7-8-10.6A4.6 4.6 0 0112 7a4.6 4.6 0 018 2.9c0 5.9-8 10.6-8 10.6zM7.5 12.5h2.3l1.2-2 2 4 1.2-2h2.3")
    val NavAnne: ImageVector get() = BebekIcons.line("M12 10.5a3.5 3.5 0 100-7 3.5 3.5 0 000 7zM8.5 7c0 3.2-.6 5-2 6.3M15.5 7c0 3.2.6 5 2 6.3M5 21a7 7 0 0114 0z")
    val NavBuyume: ImageVector get() = BebekIcons.line("M3.5 3.5v15a2 2 0 002 2h15M7.5 16c1.2-3.3 2.4-6 4.3-6 1.8 0 2.2 2.6 4 2.6 1.6 0 2.6-3.1 3.7-5.6")
    val NavDiger: ImageVector get() = BebekIcons.line("M4 4h6.5v6.5H4zM13.5 4H20v6.5h-6.5zM4 13.5h6.5V20H4zM13.5 13.5H20V20h-6.5z")
    val Uyku: ImageVector get() = BebekIcons.line("M19.5 14.6A7.5 7.5 0 019.4 4.5a7.5 7.5 0 1010.1 10.1zM15 3.5h4l-4 4h4")
    val Uyandi: ImageVector get() = BebekIcons.line("M3 18.5h18M7 18.5a5 5 0 0110 0M12 7.5v3M5.7 11.6l1.9 1.3M18.3 11.6l-1.9 1.3M9 21h6")
    val Zamanlayici: ImageVector get() = BebekIcons.line("M12 21.5a8 8 0 100-16 8 8 0 000 16zM12 9.5v4l2.5 1.5M10 2.5h4M18.5 6l1.5-1.5")
    val UykuSesi: ImageVector get() = BebekIcons.line("M4 10v4M8 7v10M12 4v16M16 8v8M20 10.5v3")
    val Ninni: ImageVector get() = BebekIcons.line("M9 18.5a2.5 2.5 0 11-5 0 2.5 2.5 0 015 0zM9 18.5V5.5l11-2.5v13M20 16a2.5 2.5 0 11-5 0 2.5 2.5 0 015 0zM9 9.5L20 7")
    val BeyazGurultu: ImageVector get() = BebekIcons.line("M3 12c1.5-3 3-3 4.5 0s3 3 4.5 0 3-3 4.5 0 3 3 4.5 0")
    val Vantilator: ImageVector get() = BebekIcons.line("M12 13.5a1.5 1.5 0 100-3 1.5 1.5 0 000 3zM12 10.5c0-3.5 1.5-6.5 4-6s1.2 4.5-2.5 6M13.5 12c3.5 0 6.5 1.5 6 4s-4.5 1.2-6-2.5M12 13.5c0 3.5-1.5 6.5-4 6s-1.2-4.5 2.5-6M10.5 12c-3.5 0-6.5-1.5-6-4s4.5-1.2 6 2.5")
    val Yagmur: ImageVector get() = BebekIcons.line("M7 13.5a4.5 4.5 0 01-.6-9A6 6 0 0118 4.5a4.5 4.5 0 01-.5 9M8 17l-1 3M12 17l-1 3M16 17l-1 3")
    val KalpAtisi: ImageVector get() = BebekIcons.line("M3 12h4l2-5 3 10 2-5h7")
    val Emzirme: ImageVector get() = BebekIcons.line("M12 3.5c3.2 3.8 6 7.2 6 10.5a6 6 0 01-12 0c0-3.3 2.8-6.7 6-10.5zM9.4 14.6a2.6 2.6 0 002.6 2.6")
    val EmzirmeSol: ImageVector get() = BebekIcons.line("M12 3.5c3.2 3.8 6 7.2 6 10.5a6 6 0 01-12 0c0-3.3 2.8-6.7 6-10.5z")
    val EmzirmeSag: ImageVector get() = BebekIcons.line("M12 3.5c3.2 3.8 6 7.2 6 10.5a6 6 0 01-12 0c0-3.3 2.8-6.7 6-10.5z")
    val Biberon: ImageVector get() = BebekIcons.line("M10 2.5h4M10.6 2.5v2.1c0 .6-.3 1.1-.7 1.4L9 6.9a2.4 2.4 0 00-1 1.9V19a2.5 2.5 0 002.5 2.5h3A2.5 2.5 0 0016 19V8.8a2.4 2.4 0 00-1-1.9L14.1 6c-.4-.3-.7-.8-.7-1.4V2.5M8 11.5h2.5M8 14.5h2M8 17.5h2.5")
    val Sagim: ImageVector get() = BebekIcons.line("M4.5 4h9l-3 4.5h-3zM9 8.5v2M6.5 10.5h5v8.2a2.5 2.5 0 01-5 0zM13.5 6h3.5a2.5 2.5 0 012.5 2.5v1.5M6.5 14.5h2")
    val EkGida: ImageVector get() = BebekIcons.line("M3.5 12.5h17a8.5 8.5 0 01-17 0zM13.5 12.5l4.8-8.3a1.3 1.3 0 012.2 1.3l-3.2 7M9 21h6")
    val Bez: ImageVector get() = BebekIcons.line("M3.5 6.5h17v3.2c0 2.3-1.7 4.2-4 4.8L15 16v2.5H9V16l-1.5-1.5c-2.3-.6-4-2.5-4-4.8zM6.5 6.5v2.5M17.5 6.5v2.5")
    val BezIslak: ImageVector get() = BebekIcons.line("M3.5 6.5h17v3.2c0 2.3-1.7 4.2-4 4.8L15 16v2.5H9V16l-1.5-1.5c-2.3-.6-4-2.5-4-4.8zM6.5 6.5v2.5M17.5 6.5v2.5M12 8.5c.7.9 1.1 1.5 1.1 2.1a1.1 1.1 0 01-2.2 0c0-.6.4-1.2 1.1-2.1z")
    val BezKirli: ImageVector get() = BebekIcons.line("M3.5 6.5h17v3.2c0 2.3-1.7 4.2-4 4.8L15 16v2.5H9V16l-1.5-1.5c-2.3-.6-4-2.5-4-4.8zM6.5 6.5v2.5M17.5 6.5v2.5M10.3 9.8h.01M13.7 9.8h.01M12 12h.01")
    val Ates: ImageVector get() = BebekIcons.line("M10 13.6V5a2 2 0 014 0v8.6a4 4 0 11-4 0zM12 9v8M16.5 5.5h2M16.5 8.5h1.5")
    val Ilac: ImageVector get() = BebekIcons.line("M15 3l6 6M18 6l-8.8 8.8-3.4 1 1-3.4L15.6 3.6M6.7 17.3L3.5 20.5")
    val Asi: ImageVector get() = BebekIcons.line("M17.5 2.5l4 4M19.5 4.5l-3 3M16.8 6.6L8.4 15l-3.3.6.6-3.3 8.4-8.4M10.4 9.6l2 2M8.4 11.6l2 2M5.7 18.3L3 21")
    val Doktor: ImageVector get() = BebekIcons.line("M6 3H5v5a4 4 0 008 0V3h-1M9 12v2.5a5 5 0 0010 0V12M19 12a2 2 0 100-4 2 2 0 000 4z")
    val Soru: ImageVector get() = BebekIcons.line("M4 5.5A2.5 2.5 0 016.5 3h11A2.5 2.5 0 0120 5.5v8a2.5 2.5 0 01-2.5 2.5H10l-4.5 4v-4A1.5 1.5 0 014 14.5zM9.8 7.8a2.3 2.3 0 014.4.9c0 1.5-2.2 1.9-2.2 3.1M12 13.6h.01")
    val Rapor: ImageVector get() = BebekIcons.line("M14 2.5H6.5a2 2 0 00-2 2v15a2 2 0 002 2h11a2 2 0 002-2V8zM14 2.5V8h5.5M8.5 17.5v-3M12 17.5v-6M15.5 17.5v-4")
    val Dis: ImageVector get() = BebekIcons.line("M8 3C5.5 3 4 4.8 4 7.4c0 2.6 1 4.6 1.6 7.4.5 2.4.9 5.7 2.6 5.7 1.6 0 1.6-3.5 2.1-5 .3-1 .9-1.5 1.7-1.5s1.4.5 1.7 1.5c.5 1.5.5 5 2.1 5 1.7 0 2.1-3.3 2.6-5.7.6-2.8 1.6-4.8 1.6-7.4C20 4.8 18.5 3 16 3c-1.6 0-2.6.9-4 .9S9.6 3 8 3z")
    val Olcum: ImageVector get() = BebekIcons.line("M11 19a7 7 0 100-14 7 7 0 000 14zM11 14.5a2.5 2.5 0 100-5 2.5 2.5 0 000 5zM11 19h10v-3.5M14.5 19v-2M18 19v-2")
    val Boy: ImageVector get() = BebekIcons.line("M9 2.5h6v19H9zM9 6h3M9 9.5h2M9 13h3M9 16.5h2")
    val Kilo: ImageVector get() = BebekIcons.line("M3 9h18c0 3.3-2.7 5.5-6 5.5H9C5.7 14.5 3 12.3 3 9zM12 14.5V17M6.5 17h11v3.5h-11zM12 19.4l1.4-1.2")
    val Gelisim: ImageVector get() = BebekIcons.line("M3 20.5h5v-5h5v-5h5v-7M18 3.5l3 1.5-3 1.5")
    val Filiz: ImageVector get() = BebekIcons.line("M12 21v-7.5M12 13.5C12 9.6 9.3 7 4.5 7c0 3.9 2.7 6.5 7.5 6.5zM12 11.5c0-3.4 2.3-6 7-6 0 3.4-2.3 6-7 6zM8 21h8")
    val Donem: ImageVector get() = BebekIcons.line("M5 21V3.5M5 4h12.5L15 8.5l2.5 4.5H5")
    val Ilkler: ImageVector get() = BebekIcons.line("M11 3.5l2.3 4.7 5.2.8-3.8 3.7.9 5.2-4.6-2.4-4.6 2.4.9-5.2L3.5 9l5.2-.8zM19.5 15v4M17.5 17h4")
    val AnneUyku: ImageVector get() = BebekIcons.line("M2.5 16.5h19M2.5 20v-8.5M21.5 20v-4.5M5 13.5a2 2 0 100-4 2 2 0 000 4zM8.5 12.5h8a3 3 0 013 3v1M15 3h3.5L15 6.5h3.5")
    val RuhHali: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM8.3 14.2c1 1.3 2.3 2 3.7 2s2.7-.7 3.7-2M9 9.8v.5M15 9.8v.5")
    val Ruh1: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M8.8 16.5c2-1.8 4.4-1.8 6.4 0")
    val Ruh2: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M9 15.5h6")
    val Ruh3: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M9 15c2 1 4 1 6 0")
    val Ruh4: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M8.6 14.3c1.9 2.3 4.9 2.3 6.8 0")
    val Ruh5: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM9 10v.5M15 10v.5M8 13.8h8a4 4 0 01-8 0z")
    val Su: ImageVector get() = BebekIcons.line("M6 3h12l-1.6 16.7a2 2 0 01-2 1.8H9.6a2 2 0 01-2-1.8zM6.6 9.5c1.9.8 3.6.8 5.4 0s3.5-.8 5.4 0")
    val Vitamin: ImageVector get() = BebekIcons.line("M10.4 20.6a4.9 4.9 0 01-7-7l5.2-5.2a4.9 4.9 0 017 7zM6 11l7 7M17 3.5l.6 1.4 1.4.6-1.4.6-.6 1.4-.6-1.4-1.4-.6 1.4-.6z")
    val Buzdolabi: ImageVector get() = BebekIcons.line("M6 2.5h12v19H6zM6 10h12M9.2 5.5v2M9.2 13v3")
    val Dondurucu: ImageVector get() = BebekIcons.line("M12 2.5v19M4 7l16 10M4 17L20 7M9.5 4L12 5.5 14.5 4M9.5 20l2.5-1.5 2.5 1.5")
    val Poset: ImageVector get() = BebekIcons.line("M7 2.5h10v3l1.5 2.5v11a2.5 2.5 0 01-2.5 2.5H8A2.5 2.5 0 015.5 19V8L7 5.5zM5.5 8h13M9.5 12.5h5M9.5 15.5h3")
    val Bebek: ImageVector get() = BebekIcons.line("M12 21a8.5 8.5 0 100-17 8.5 8.5 0 000 17zM12.3 4.1c-1.4-.4-2.7.2-2.8 1.4-.1 1 .9 1.7 1.9 1.3M9.3 12.4v.6M14.7 12.4v.6M10 16c1.1.8 2.9.8 4 0")
    val Aile: ImageVector get() = BebekIcons.line("M8.5 10a3 3 0 100-6 3 3 0 000 6zM16.5 11a2.5 2.5 0 100-5 2.5 2.5 0 000 5zM2.5 20.5a6 6 0 0112 0M14.2 20.5a4.5 4.5 0 017.3-3.6")
    val Nobet: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM12 3v18")
    val Devir: ImageVector get() = BebekIcons.line("M4 8h13l-3.5-3.5M20 16H7l3.5 3.5")
    val Ani: ImageVector get() = BebekIcons.line("M4 5h16v14H4zM12 15.8s-3.2-1.9-3.2-4a1.7 1.7 0 013.2-.8 1.7 1.7 0 013.2.8c0 2.1-3.2 4-3.2 4z")
    val Fotograf: ImageVector get() = BebekIcons.line("M4.5 5h15A1.5 1.5 0 0121 6.5v11a1.5 1.5 0 01-1.5 1.5h-15A1.5 1.5 0 013 17.5v-11A1.5 1.5 0 014.5 5zM3 15.5l5-4.5 4 3.5 3-2.5 6 5M16 9.5v.01")
    val Kalp: ImageVector get() = BebekIcons.line("M12 20s-8-4.7-8-10.5A4.5 4.5 0 0112 6.8a4.5 4.5 0 018 2.7C20 15.3 12 20 12 20z")
    val Not: ImageVector get() = BebekIcons.line("M4 20.5h16M6 17l10.5-10.5 2.5 2.5L8.5 19.5H6z")
    val Asistan: ImageVector get() = BebekIcons.line("M4 6a3 3 0 013-3h10a3 3 0 013 3v7a3 3 0 01-3 3h-5l-5 4v-4a3 3 0 01-3-3zM9 9.5h.01M15 9.5h.01M9.5 12.2a3.5 3.5 0 005 0")
    val Kesfet: ImageVector get() = BebekIcons.line("M12 6.5C10.2 5 7.6 4.5 3.5 4.5v14c4.1 0 6.7.5 8.5 2 1.8-1.5 4.4-2 8.5-2v-14c-4.1 0-6.7.5-8.5 2zM12 6.5v14M15.5 5v5l1.5-1.2L18.5 10V4.7")
    val Ses: ImageVector get() = BebekIcons.line("M12 3a3 3 0 013 3v6a3 3 0 01-6 0V6a3 3 0 013-3zM5.5 11.5a6.5 6.5 0 0013 0M12 18v3")
    val SesliKomut: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM8 10.5v3M10.7 8v8M13.3 9.5v5M16 11v2")
    val Oneri: ImageVector get() = BebekIcons.line("M9 18.5h6M10 21h4M12 3a6 6 0 00-3.5 10.9c.6.4 1 1.1 1 1.9v.7h5v-.7c0-.8.4-1.5 1-1.9A6 6 0 0012 3z")
    val Tumu: ImageVector get() = BebekIcons.line("M4.5 4.5h5v5h-5zM14.5 4.5h5v5h-5zM4.5 14.5h5v5h-5zM17 14.5v5M14.5 17h5")
    val Geri: ImageVector get() = BebekIcons.line("M15 5l-7 7 7 7")
    val Ileri: ImageVector get() = BebekIcons.line("M9 5l7 7-7 7")
    val Asagi: ImageVector get() = BebekIcons.line("M5 9l7 7 7-7")
    val Kapat: ImageVector get() = BebekIcons.line("M6 6l12 12M18 6L6 18")
    val Ekle: ImageVector get() = BebekIcons.line("M12 5v14M5 12h14")
    val Onay: ImageVector get() = BebekIcons.line("M4.5 12.5l4.5 4.5L19.5 6.5")
    val Duzenle: ImageVector get() = BebekIcons.line("M4 20h4L18.8 9.2a2.1 2.1 0 00-3-3L5 17v3zM14.3 7.7l3 3")
    val Sil: ImageVector get() = BebekIcons.line("M4 7h16M9.5 7V4.5h5V7M6.5 7l.9 12.2a2 2 0 002 1.8h5.2a2 2 0 002-1.8L17.5 7M10 11v6M14 11v6")
    val Paylas: ImageVector get() = BebekIcons.line("M12 3v12M7.5 7.5L12 3l4.5 4.5M5 13v5.5A2.5 2.5 0 007.5 21h9a2.5 2.5 0 002.5-2.5V13")
    val Kopyala: ImageVector get() = BebekIcons.line("M8 8h10.5A2.5 2.5 0 0121 10.5V19a2 2 0 01-2 2h-8.5A2.5 2.5 0 018 18.5zM16 8V5.5A2.5 2.5 0 0013.5 3H5.5A2.5 2.5 0 003 5.5v8A2.5 2.5 0 005.5 16H8")
    val Baglanti: ImageVector get() = BebekIcons.line("M10 14a4.5 4.5 0 006.4 0l3-3a4.5 4.5 0 00-6.4-6.4l-1 1M14 10a4.5 4.5 0 00-6.4 0l-3 3a4.5 4.5 0 006.4 6.4l1-1")
    val Gonder: ImageVector get() = BebekIcons.line("M21 3L10.5 13.5M21 3l-6.5 18-4-7.5-7.5-4z")
    val Oynat: ImageVector get() = BebekIcons.line("M7.5 4.8v14.4a1 1 0 001.5.9l11.4-7.2a1 1 0 000-1.8L9 3.9a1 1 0 00-1.5.9z")
    val Duraklat: ImageVector get() = BebekIcons.line("M8 5v14M16 5v14")
    val Sirala: ImageVector get() = BebekIcons.line("M7 4v16M3.5 7.5L7 4l3.5 3.5M17 20V4M13.5 16.5L17 20l3.5-3.5")
    val Filtre: ImageVector get() = BebekIcons.line("M4 6h16M7 12h10M10 18h4")
    val Gizle: ImageVector get() = BebekIcons.line("M3 3l18 18M10.6 6.1A9.6 9.6 0 0121.5 12a14 14 0 01-2.4 3.1M6.6 6.6A14 14 0 002.5 12a9.6 9.6 0 0013.4 5M9.9 9.9a3 3 0 004.2 4.2")
    val Takvim: ImageVector get() = BebekIcons.line("M7.5 2.5v4M16.5 2.5v4M3.5 10h17M5.5 4.5h13a2 2 0 012 2v12a2 2 0 01-2 2h-13a2 2 0 01-2-2v-12a2 2 0 012-2zM8 14h2M14 14h2M8 17.5h2")
    val Saat: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM12 7v5l3.2 2")
    val Telefon: ImageVector get() = BebekIcons.line("M5 3.5h3.5l2 5-2.5 1.5a11 11 0 005.5 5.5l1.5-2.5 5 2v3.5a2 2 0 01-2 2A16.5 16.5 0 013 5.5a2 2 0 012-2z")
    val Bilgi: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM12 11v5.5M12 7.8v.01")
    val Uyari: ImageVector get() = BebekIcons.line("M10.3 4.2L2.8 17.5A2 2 0 004.5 20.5h15a2 2 0 001.7-3L13.7 4.2a2 2 0 00-3.4 0zM12 9.5v4M12 17v.01")
    val Yardim: ImageVector get() = BebekIcons.line("M12 21a9 9 0 100-18 9 9 0 000 18zM9.6 9.2a2.5 2.5 0 014.8.8c0 1.7-2.4 2-2.4 3.6M12 17v.01")
    val Kilit: ImageVector get() = BebekIcons.line("M6.5 10.5h11a1.5 1.5 0 011.5 1.5v7.5a1.5 1.5 0 01-1.5 1.5h-11A1.5 1.5 0 015 19.5V12a1.5 1.5 0 011.5-1.5zM8 10.5V7.5a4 4 0 018 0v3M12 14.5v2")
    val Bildirim: ImageVector get() = BebekIcons.line("M6 16.5V11a6 6 0 0112 0v5.5l1.5 1.5h-15zM10 20.5a2.2 2.2 0 004 0")
    val Yedek: ImageVector get() = BebekIcons.line("M7 18.5a4.5 4.5 0 01-.6-9A6 6 0 0118 9.5a4.5 4.5 0 01-.5 9M12 12v8M9 17l3 3 3-3")
    val Esitle: ImageVector get() = BebekIcons.line("M20 11.5a8 8 0 00-14.3-4.8M4 12.5a8 8 0 0014.3 4.8M5.5 3v4h4M18.5 21v-4h-4")
    val Cevrimdisi: ImageVector get() = BebekIcons.line("M3 3l18 18M7 18.5a4.5 4.5 0 01-.8-8.9M10.2 6.3A6 6 0 0118 9.5a4.5 4.5 0 011.9 8.3")
}
