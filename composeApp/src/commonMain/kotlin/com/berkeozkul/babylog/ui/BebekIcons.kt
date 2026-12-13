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
                pathData = addPathNodes(normalizeSvgPath(pathData)),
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
                .addPath(pathData = addPathNodes(normalizeSvgPath(fillPath)), fill = SolidColor(Color.Black))
                .addPath(
                    pathData = addPathNodes(normalizeSvgPath(pathData)), fill = null, stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                ).build()
        }
    }
    private val NAV_FILLS by lazy {
        mapOf(
            Today to "M6.5 18.5 a5.5 5.5 0 0 1 11 0z",
            Health to "M12 20.5 s-8 -4.7 -8 -10.6 A4.6 4.6 0 0 1 12 7 a4.6 4.6 0 0 1 8 2.9 c0 5.9 -8 10.6 -8 10.6z",
            Mom to "M12 10.5 a3.5 3.5 0 1 0 0 -7 3.5 3.5 0 0 0 0 7zM5 21 a7 7 0 0 1 14 0z",
            More to "M4 4 h6.5 v6.5 H4z",
        )
    }

    // Navigation
    const val Today = "M3 18.5 h18M6.5 18.5 a5.5 5.5 0 0 1 11 0M12 6.5 v3M5.4 10.7 l2 1.4M18.6 10.7 l-2 1.4"
    const val Health = "M12 20.5 s-8 -4.7 -8 -10.6 A4.6 4.6 0 0 1 12 7 a4.6 4.6 0 0 1 8 2.9 c0 5.9 -8 10.6 -8 10.6zM7.5 12.5 h2.3 l1.2 -2 2 4 1.2 -2 h2.3"
    const val Mom = "M12 10.5 a3.5 3.5 0 1 0 0 -7 3.5 3.5 0 0 0 0 7zM8.5 7 c0 3.2 -.6 5 -2 6.3M15.5 7 c0 3.2 .6 5 2 6.3M5 21 a7 7 0 0 1 14 0z"
    const val Growth = "M3.5 3.5 v15 a2 2 0 0 0 2 2 h15M7.5 16 c1.2 -3.3 2.4 -6 4.3 -6 1.8 0 2.2 2.6 4 2.6 1.6 0 2.6 -3.1 3.7 -5.6"
    const val More = "M4 4 h6.5 v6.5 H4zM13.5 4 H20 v6.5 h-6.5zM4 13.5 h6.5 V20 H4zM13.5 13.5 H20 V20 h-6.5z"

    // Categories
    const val Sleep = "M19.5 14.6 A7.5 7.5 0 0 1 9.4 4.5 a7.5 7.5 0 1 0 10.1 10.1zM15 3.5 h4 l-4 4 h4"
    const val Nurse = "M12 3.5 c3.2 3.8 6 7.2 6 10.5 a6 6 0 0 1 -12 0 c0 -3.3 2.8 -6.7 6 -10.5zM9.4 14.6 a2.6 2.6 0 0 0 2.6 2.6"
    const val Formula = "M10 2.5 h4M10.6 2.5 v2.1 c0 .6 -.3 1.1 -.7 1.4 L9 6.9 a2.4 2.4 0 0 0 -1 1.9 V19 a2.5 2.5 0 0 0 2.5 2.5 h3 A2.5 2.5 0 0 0 16 19 V8.8 a2.4 2.4 0 0 0 -1 -1.9 L14.1 6 c-.4 -.3 -.7 -.8 -.7 -1.4 V2.5M8 11.5 h2.5M8 14.5 h2M8 17.5 h2.5"
    const val Diaper = "M3.5 6.5 h17 v3.2 c0 2.3 -1.7 4.2 -4 4.8 L15 16 v2.5 H9 V16 l-1.5 -1.5 c-2.3 -.6 -4 -2.5 -4 -4.8zM6.5 6.5 v2.5M17.5 6.5 v2.5"
    const val Food = "M3.5 12.5 h17 a8.5 8.5 0 0 1 -17 0zM13.5 12.5 l4.8 -8.3 a1.3 1.3 0 0 1 2.2 1.3 l-3.2 7M9 21 h6"
    const val Wake = "M3 18.5 h18M7 18.5 a5 5 0 0 1 10 0M12 7.5 v3M5.7 11.6 l1.9 1.3M18.3 11.6 l-1.9 1.3M9 21 h6"
    const val Thermometer = "M10 13.6 V5 a2 2 0 0 1 4 0 v8.6 a4 4 0 1 1 -4 0zM12 9 v8M16.5 5.5 h2M16.5 8.5 h1.5"
    const val Pill = "M15 3 l6 6M18 6 l-8.8 8.8 -3.4 1 1 -3.4 L15.6 3.6M6.7 17.3 L3.5 20.5"
    const val Pump = "M4.5 4 h9 l-3 4.5 h-3zM9 8.5 v2M6.5 10.5 h5 v8.2 a2.5 2.5 0 0 1 -5 0zM13.5 6 h3.5 a2.5 2.5 0 0 1 2.5 2.5 v1.5M6.5 14.5 h2"
    const val Fridge = "M6 2.5 h12 v19 H6zM6 10 h12M9.2 5.5 v2M9.2 13 v3"
    const val Freezer = "M12 2.5 v19M4 7 l16 10M4 17 L20 7M9.5 4 L12 5.5 14.5 4M9.5 20 l2.5 -1.5 2.5 1.5"
    const val Water = "M3.5 6.5 h17 v3.2 c0 2.3 -1.7 4.2 -4 4.8 L15 16 v2.5 H9 V16 l-1.5 -1.5 c-2.3 -.6 -4 -2.5 -4 -4.8zM6.5 6.5 v2.5M17.5 6.5 v2.5M12 8.5 c.7 .9 1.1 1.5 1.1 2.1 a1.1 1.1 0 0 1 -2.2 0 c0 -.6 .4 -1.2 1.1 -2.1z"
    const val Vitamin = "M10.4 20.6 a4.9 4.9 0 0 1 -7 -7 l5.2 -5.2 a4.9 4.9 0 0 1 7 7zM6 11 l7 7M17 3.5 l.6 1.4 1.4 .6 -1.4 .6 -.6 1.4 -.6 -1.4 -1.4 -.6 1.4 -.6z"

    // Health rows
    const val Calendar = "M7.5 2.5 v4M16.5 2.5 v4M3.5 10 h17M5.5 4.5 h13 a2 2 0 0 1 2 2 v12 a2 2 0 0 1 -2 2 h-13 a2 2 0 0 1 -2 -2 v-12 a2 2 0 0 1 2 -2zM8 14 h2M14 14 h2M8 17.5 h2"
    const val Question = "M4 5.5 A2.5 2.5 0 0 1 6.5 3 h11 A2.5 2.5 0 0 1 20 5.5 v8 a2.5 2.5 0 0 1 -2.5 2.5 H10 l-4.5 4 v-4 A1.5 1.5 0 0 1 4 14.5zM9.8 7.8 a2.3 2.3 0 0 1 4.4 .9 c0 1.5 -2.2 1.9 -2.2 3.1M12 13.6 h.01"
    const val Tooth = "M8 3 C5.5 3 4 4.8 4 7.4 c0 2.6 1 4.6 1.6 7.4 .5 2.4 .9 5.7 2.6 5.7 1.6 0 1.6 -3.5 2.1 -5 .3 -1 .9 -1.5 1.7 -1.5 s1.4 .5 1.7 1.5 c.5 1.5 .5 5 2.1 5 1.7 0 2.1 -3.3 2.6 -5.7 .6 -2.8 1.6 -4.8 1.6 -7.4 C20 4.8 18.5 3 16 3 c-1.6 0 -2.6 .9 -4 .9 S9.6 3 8 3z"
    const val Steps = "M3 20.5 h5 v-5 h5 v-5 h5 v-7M18 3.5 l3 1.5 -3 1.5"
    const val Report = "M14 2.5 H6.5 a2 2 0 0 0 -2 2 v15 a2 2 0 0 0 2 2 h11 a2 2 0 0 0 2 -2 V8zM14 2.5 V8 h5.5M8.5 17.5 v-3M12 17.5 v-6M15.5 17.5 v-4"

    // More rows
    const val Baby = "M12 21 a8.5 8.5 0 1 0 0 -17 8.5 8.5 0 0 0 0 17zM12.3 4.1 c-1.4 -.4 -2.7 .2 -2.8 1.4 -.1 1 .9 1.7 1.9 1.3M9.3 12.4 v.6M14.7 12.4 v.6M10 16 c1.1 .8 2.9 .8 4 0"
    const val Family = "M8.5 10 a3 3 0 1 0 0 -6 3 3 0 0 0 0 6zM16.5 11 a2.5 2.5 0 1 0 0 -5 2.5 2.5 0 0 0 0 5zM2.5 20.5 a6 6 0 0 1 12 0M14.2 20.5 a4.5 4.5 0 0 1 7.3 -3.6"
    const val Image = "M4.5 5 h15 A1.5 1.5 0 0 1 21 6.5 v11 a1.5 1.5 0 0 1 -1.5 1.5 h-15 A1.5 1.5 0 0 1 3 17.5 v-11 A1.5 1.5 0 0 1 4.5 5zM3 15.5 l5 -4.5 4 3.5 3 -2.5 6 5M16 9.5 v.01"
    const val Sound = "M4 10 v4M8 7 v10M12 4 v16M16 8 v8M20 10.5 v3"
    const val Assistant = "M4 6 a3 3 0 0 1 3 -3 h10 a3 3 0 0 1 3 3 v7 a3 3 0 0 1 -3 3 h-5 l-5 4 v-4 a3 3 0 0 1 -3 -3zM9 9.5 h.01M15 9.5 h.01M9.5 12.2 a3.5 3.5 0 0 0 5 0"
    const val Bell = "M6 16.5 V11 a6 6 0 0 1 12 0 v5.5 l1.5 1.5 h-15zM10 20.5 a2.2 2.2 0 0 0 4 0"
    const val Grid = "M4 4 h6.5 v6.5 H4zM13.5 4 H20 v6.5 h-6.5zM4 13.5 h6.5 V20 H4zM13.5 13.5 H20 V20 h-6.5z"
    const val Moon = "M19.5 14.6 A7.5 7.5 0 0 1 9.4 4.5 a7.5 7.5 0 1 0 10.1 10.1zM15 3.5 h4 l-4 4 h4"
    const val Cloud = "M7 18.5 a4.5 4.5 0 0 1 -.6 -9 A6 6 0 0 1 18 9.5 a4.5 4.5 0 0 1 -.5 9M12 12 v8M9 17 l3 3 3 -3"
    const val Lock = "M6.5 10.5 h11 a1.5 1.5 0 0 1 1.5 1.5 v7.5 a1.5 1.5 0 0 1 -1.5 1.5 h-11 A1.5 1.5 0 0 1 5 19.5 V12 a1.5 1.5 0 0 1 1.5 -1.5zM8 10.5 V7.5 a4 4 0 0 1 8 0 v3M12 14.5 v2"
    const val Doc = "M14 2.5 H6.5 a2 2 0 0 0 -2 2 v15 a2 2 0 0 0 2 2 h11 a2 2 0 0 0 2 -2 V8zM14 2.5 V8 h5.5M8.5 17.5 v-3M12 17.5 v-6M15.5 17.5 v-4"
    const val Help = "M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9.6 9.2 a2.5 2.5 0 0 1 4.8 .8 c0 1.7 -2.4 2 -2.4 3.6M12 17 v.01"

    // Generic
    const val Check = "M4.5 12.5 l4.5 4.5 L19.5 6.5"
    const val Close = "M6 6 l12 12M18 6 L6 18"
    const val ChevronRight = "M9 5 l7 7 -7 7"
    const val ChevronLeft = "M15 5 l-7 7 7 7"
    const val ChevronDown = "M5 9 l7 7 7 -7"
    const val Plus = "M12 5 v14M5 12 h14"
    const val Warning = "M10.3 4.2 L2.8 17.5 A2 2 0 0 0 4.5 20.5 h15 a2 2 0 0 0 1.7 -3 L13.7 4.2 a2 2 0 0 0 -3.4 0zM12 9.5 v4M12 17 v.01"
    const val Info = "M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM12 11 v5.5M12 7.8 v.01"
    const val Heart = "M12 20 s-8 -4.7 -8 -10.5 A4.5 4.5 0 0 1 12 6.8 a4.5 4.5 0 0 1 8 2.7 C20 15.3 12 20 12 20z"
    const val Sort = "M7 4 v16M3.5 7.5 L7 4 l3.5 3.5M17 20 V4M13.5 16.5 L17 20 l3.5 -3.5"
    const val Phone = "M5 3.5 h3.5 l2 5 -2.5 1.5 a11 11 0 0 0 5.5 5.5 l1.5 -2.5 5 2 v3.5 a2 2 0 0 1 -2 2 A16.5 16.5 0 0 1 3 5.5 a2 2 0 0 1 2 -2z"
    const val Upload = "M12 3 v12M7.5 7.5 L12 3 l4.5 4.5M5 13 v5.5 A2.5 2.5 0 0 0 7.5 21 h9 a2.5 2.5 0 0 0 2.5 -2.5 V13"
    const val Trash = "M4 7 h16M9.5 7 V4.5 h5 V7M6.5 7 l.9 12.2 a2 2 0 0 0 2 1.8 h5.2 a2 2 0 0 0 2 -1.8 L17.5 7M10 11 v6M14 11 v6"
    const val Edit = "M4 20 h4 L18.8 9.2 a2.1 2.1 0 0 0 -3 -3 L5 17 v3zM14.3 7.7 l3 3"
    const val Send = "M21 3 L10.5 13.5M21 3 l-6.5 18 -4 -7.5 -7.5 -4z"
    const val Pause = "M8 5 v14M16 5 v14"
    const val Sync = "M20 11.5 a8 8 0 0 0 -14.3 -4.8M4 12.5 a8 8 0 0 0 14.3 4.8M5.5 3 v4 h4M18.5 21 v-4 h-4"
    const val Offline = "M3 3 l18 18M7 18.5 a4.5 4.5 0 0 1 -.8 -8.9M10.2 6.3 A6 6 0 0 1 18 9.5 a4.5 4.5 0 0 1 1.9 8.3"
    const val Ruler = "M11 19 a7 7 0 1 0 0 -14 7 7 0 0 0 0 14zM11 14.5 a2.5 2.5 0 1 0 0 -5 2.5 2.5 0 0 0 0 5zM11 19 h10 v-3.5M14.5 19 v-2M18 19 v-2"
    const val Mic = "M12 3 a3 3 0 0 1 3 3 v6 a3 3 0 0 1 -6 0 V6 a3 3 0 0 1 3 -3zM5.5 11.5 a6.5 6.5 0 0 0 13 0M12 18 v3"
    const val Wave = "M3 12 c1.5 -3 3 -3 4.5 0 s3 3 4.5 0 3 -3 4.5 0 3 3 4.5 0"
    const val More3 = "M4 12 a1 1 0 1 0 2 0 a1 1 0 1 0 -2 0M11 12 a1 1 0 1 0 2 0 a1 1 0 1 0 -2 0M18 12 a1 1 0 1 0 2 0 a1 1 0 1 0 -2 0"

    val Moods = listOf(
        "M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M8.8 16.5 c2 -1.8 4.4 -1.8 6.4 0",
        "M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M9 15.5 h6",
        "M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M9 15 c2 1 4 1 6 0",
        "M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M8.6 14.3 c1.9 2.3 4.9 2.3 6.8 0",
        "M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M8 13.8 h8 a4 4 0 0 1 -8 0z",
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
    val Clock: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM12 7 v5 l3.2 2")
    val Chat: ImageVector get() = BebekIcons.line("M4 6 a3 3 0 0 1 3 -3 h10 a3 3 0 0 1 3 3 v7 a3 3 0 0 1 -3 3 h-5 l-5 4 v-4 a3 3 0 0 1 -3 -3zM9 9.5 h.01M15 9.5 h.01M9.5 12.2 a3.5 3.5 0 0 0 5 0")
    val Sprout: ImageVector get() = BebekIcons.line("M12 21 v-7.5M12 13.5 C12 9.6 9.3 7 4.5 7 c0 3.9 2.7 6.5 7.5 6.5zM12 11.5 c0 -3.4 2.3 -6 7 -6 0 3.4 -2.3 6 -7 6zM8 21 h8")
    val Search: ImageVector get() = BebekIcons.line("M12 6.5 C10.2 5 7.6 4.5 3.5 4.5 v14 c4.1 0 6.7 .5 8.5 2 1.8 -1.5 4.4 -2 8.5 -2 v-14 c-4.1 0 -6.7 .5 -8.5 2zM12 6.5 v14M15.5 5 v5 l1.5 -1.2 L18.5 10 V4.7")
    val Eye: ImageVector get() = BebekIcons.line("M2 12 s3.5 -7 10 -7 10 7 10 7 -3.5 7 -10 7 S2 12 2 12zM12 15 a3 3 0 1 0 0 -6 3 3 0 0 0 0 6z")
    val Smile: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M8.6 14.3 c1.9 2.3 4.9 2.3 6.8 0")
    val Bulb: ImageVector get() = BebekIcons.line("M9 18.5 h6M10 21 h4M12 3 a6 6 0 0 0 -3.5 10.9 c.6 .4 1 1.1 1 1.9 v.7 h5 v-.7 c0 -.8 .4 -1.5 1 -1.9 A6 6 0 0 0 12 3z")
    val Move: ImageVector get() = BebekIcons.line("M13 4.5 a1.5 1.5 0 1 0 0 -3 1.5 1.5 0 0 0 0 3zM7 21 l3 -6 3 2 v5M9.5 11 l2 -3 3 2.5 3 .5M11.5 8 l-3 1 -2 3")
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
    val Minus: ImageVector get() = BebekIcons.line("M5 12 h14")
    val Moon: ImageVector get() = BebekIcons.line(BebekIcons.Moon)
    val More3: ImageVector get() = BebekIcons.line(BebekIcons.More3)
    val Nurse: ImageVector get() = BebekIcons.line(BebekIcons.Nurse)
    val Offline: ImageVector get() = BebekIcons.line(BebekIcons.Offline)
    val Pill: ImageVector get() = BebekIcons.line(BebekIcons.Pill)
    val Play: ImageVector get() = BebekIcons.line("M7.5 4.8 v14.4 a1 1 0 0 0 1.5 .9 l11.4 -7.2 a1 1 0 0 0 0 -1.8 L9 3.9 a1 1 0 0 0 -1.5 .9z")
    val Plus: ImageVector get() = BebekIcons.line(BebekIcons.Plus)
    val Pump: ImageVector get() = BebekIcons.line(BebekIcons.Pump)
    val Report: ImageVector get() = BebekIcons.line(BebekIcons.Report)
    val Ruler: ImageVector get() = BebekIcons.line(BebekIcons.Ruler)
    val Sleep: ImageVector get() = BebekIcons.line(BebekIcons.Sleep)
    val Sound: ImageVector get() = BebekIcons.line(BebekIcons.Sound)
    val Steps: ImageVector get() = BebekIcons.line(BebekIcons.Steps)
    val Stop: ImageVector get() = BebekIcons.line("M6 6 h12 v12 H6z")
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
    val Mikrofon: ImageVector get() = BebekIcons.line("M12 3 a3 3 0 0 0 -3 3 v6 a3 3 0 0 0 6 0 V6 a3 3 0 0 0 -3 -3zM5.5 11.5 a6.5 6.5 0 0 0 13 0M12 18 v3M9 21 h6")
    val NavBugun: ImageVector get() = BebekIcons.line("M3 18.5 h18M6.5 18.5 a5.5 5.5 0 0 1 11 0M12 6.5 v3M5.4 10.7 l2 1.4M18.6 10.7 l-2 1.4")
    val NavSaglik: ImageVector get() = BebekIcons.line("M12 20.5 s-8 -4.7 -8 -10.6 A4.6 4.6 0 0 1 12 7 a4.6 4.6 0 0 1 8 2.9 c0 5.9 -8 10.6 -8 10.6zM7.5 12.5 h2.3 l1.2 -2 2 4 1.2 -2 h2.3")
    val NavAnne: ImageVector get() = BebekIcons.line("M12 10.5 a3.5 3.5 0 1 0 0 -7 3.5 3.5 0 0 0 0 7zM8.5 7 c0 3.2 -.6 5 -2 6.3M15.5 7 c0 3.2 .6 5 2 6.3M5 21 a7 7 0 0 1 14 0z")
    val NavBuyume: ImageVector get() = BebekIcons.line("M3.5 3.5 v15 a2 2 0 0 0 2 2 h15M7.5 16 c1.2 -3.3 2.4 -6 4.3 -6 1.8 0 2.2 2.6 4 2.6 1.6 0 2.6 -3.1 3.7 -5.6")
    val NavDiger: ImageVector get() = BebekIcons.line("M4 4 h6.5 v6.5 H4zM13.5 4 H20 v6.5 h-6.5zM4 13.5 h6.5 V20 H4zM13.5 13.5 H20 V20 h-6.5z")
    val Uyku: ImageVector get() = BebekIcons.line("M19.5 14.6 A7.5 7.5 0 0 1 9.4 4.5 a7.5 7.5 0 1 0 10.1 10.1zM15 3.5 h4 l-4 4 h4")
    val Uyandi: ImageVector get() = BebekIcons.line("M3 18.5 h18M7 18.5 a5 5 0 0 1 10 0M12 7.5 v3M5.7 11.6 l1.9 1.3M18.3 11.6 l-1.9 1.3M9 21 h6")
    val Zamanlayici: ImageVector get() = BebekIcons.line("M12 21.5 a8 8 0 1 0 0 -16 8 8 0 0 0 0 16zM12 9.5 v4 l2.5 1.5M10 2.5 h4M18.5 6 l1.5 -1.5")
    val UykuSesi: ImageVector get() = BebekIcons.line("M4 10 v4M8 7 v10M12 4 v16M16 8 v8M20 10.5 v3")
    val Ninni: ImageVector get() = BebekIcons.line("M9 18.5 a2.5 2.5 0 1 1 -5 0 2.5 2.5 0 0 1 5 0zM9 18.5 V5.5 l11 -2.5 v13M20 16 a2.5 2.5 0 1 1 -5 0 2.5 2.5 0 0 1 5 0zM9 9.5 L20 7")
    val BeyazGurultu: ImageVector get() = BebekIcons.line("M3 12 c1.5 -3 3 -3 4.5 0 s3 3 4.5 0 3 -3 4.5 0 3 3 4.5 0")
    val Vantilator: ImageVector get() = BebekIcons.line("M12 13.5 a1.5 1.5 0 1 0 0 -3 1.5 1.5 0 0 0 0 3zM12 10.5 c0 -3.5 1.5 -6.5 4 -6 s1.2 4.5 -2.5 6M13.5 12 c3.5 0 6.5 1.5 6 4 s-4.5 1.2 -6 -2.5M12 13.5 c0 3.5 -1.5 6.5 -4 6 s-1.2 -4.5 2.5 -6M10.5 12 c-3.5 0 -6.5 -1.5 -6 -4 s4.5 -1.2 6 2.5")
    val Yagmur: ImageVector get() = BebekIcons.line("M7 13.5 a4.5 4.5 0 0 1 -.6 -9 A6 6 0 0 1 18 4.5 a4.5 4.5 0 0 1 -.5 9M8 17 l-1 3M12 17 l-1 3M16 17 l-1 3")
    val KalpAtisi: ImageVector get() = BebekIcons.line("M3 12 h4 l2 -5 3 10 2 -5 h7")
    val Emzirme: ImageVector get() = BebekIcons.line("M12 3.5 c3.2 3.8 6 7.2 6 10.5 a6 6 0 0 1 -12 0 c0 -3.3 2.8 -6.7 6 -10.5zM9.4 14.6 a2.6 2.6 0 0 0 2.6 2.6")
    val EmzirmeSol: ImageVector get() = BebekIcons.line("M12 3.5 c3.2 3.8 6 7.2 6 10.5 a6 6 0 0 1 -12 0 c0 -3.3 2.8 -6.7 6 -10.5z")
    val EmzirmeSag: ImageVector get() = BebekIcons.line("M12 3.5 c3.2 3.8 6 7.2 6 10.5 a6 6 0 0 1 -12 0 c0 -3.3 2.8 -6.7 6 -10.5z")
    val Biberon: ImageVector get() = BebekIcons.line("M10 2.5 h4M10.6 2.5 v2.1 c0 .6 -.3 1.1 -.7 1.4 L9 6.9 a2.4 2.4 0 0 0 -1 1.9 V19 a2.5 2.5 0 0 0 2.5 2.5 h3 A2.5 2.5 0 0 0 16 19 V8.8 a2.4 2.4 0 0 0 -1 -1.9 L14.1 6 c-.4 -.3 -.7 -.8 -.7 -1.4 V2.5M8 11.5 h2.5M8 14.5 h2M8 17.5 h2.5")
    val Sagim: ImageVector get() = BebekIcons.line("M4.5 4 h9 l-3 4.5 h-3zM9 8.5 v2M6.5 10.5 h5 v8.2 a2.5 2.5 0 0 1 -5 0zM13.5 6 h3.5 a2.5 2.5 0 0 1 2.5 2.5 v1.5M6.5 14.5 h2")
    val EkGida: ImageVector get() = BebekIcons.line("M3.5 12.5 h17 a8.5 8.5 0 0 1 -17 0zM13.5 12.5 l4.8 -8.3 a1.3 1.3 0 0 1 2.2 1.3 l-3.2 7M9 21 h6")
    val Bez: ImageVector get() = BebekIcons.line("M3.5 6.5 h17 v3.2 c0 2.3 -1.7 4.2 -4 4.8 L15 16 v2.5 H9 V16 l-1.5 -1.5 c-2.3 -.6 -4 -2.5 -4 -4.8zM6.5 6.5 v2.5M17.5 6.5 v2.5")
    val BezIslak: ImageVector get() = BebekIcons.line("M3.5 6.5 h17 v3.2 c0 2.3 -1.7 4.2 -4 4.8 L15 16 v2.5 H9 V16 l-1.5 -1.5 c-2.3 -.6 -4 -2.5 -4 -4.8zM6.5 6.5 v2.5M17.5 6.5 v2.5M12 8.5 c.7 .9 1.1 1.5 1.1 2.1 a1.1 1.1 0 0 1 -2.2 0 c0 -.6 .4 -1.2 1.1 -2.1z")
    val BezKirli: ImageVector get() = BebekIcons.line("M3.5 6.5 h17 v3.2 c0 2.3 -1.7 4.2 -4 4.8 L15 16 v2.5 H9 V16 l-1.5 -1.5 c-2.3 -.6 -4 -2.5 -4 -4.8zM6.5 6.5 v2.5M17.5 6.5 v2.5M10.3 9.8 h.01M13.7 9.8 h.01M12 12 h.01")
    val Ates: ImageVector get() = BebekIcons.line("M10 13.6 V5 a2 2 0 0 1 4 0 v8.6 a4 4 0 1 1 -4 0zM12 9 v8M16.5 5.5 h2M16.5 8.5 h1.5")
    val Ilac: ImageVector get() = BebekIcons.line("M15 3 l6 6M18 6 l-8.8 8.8 -3.4 1 1 -3.4 L15.6 3.6M6.7 17.3 L3.5 20.5")
    val Asi: ImageVector get() = BebekIcons.line("M17.5 2.5 l4 4M19.5 4.5 l-3 3M16.8 6.6 L8.4 15 l-3.3 .6 .6 -3.3 8.4 -8.4M10.4 9.6 l2 2M8.4 11.6 l2 2M5.7 18.3 L3 21")
    val Doktor: ImageVector get() = BebekIcons.line("M6 3 H5 v5 a4 4 0 0 0 8 0 V3 h-1M9 12 v2.5 a5 5 0 0 0 10 0 V12M19 12 a2 2 0 1 0 0 -4 2 2 0 0 0 0 4z")
    val Soru: ImageVector get() = BebekIcons.line("M4 5.5 A2.5 2.5 0 0 1 6.5 3 h11 A2.5 2.5 0 0 1 20 5.5 v8 a2.5 2.5 0 0 1 -2.5 2.5 H10 l-4.5 4 v-4 A1.5 1.5 0 0 1 4 14.5zM9.8 7.8 a2.3 2.3 0 0 1 4.4 .9 c0 1.5 -2.2 1.9 -2.2 3.1M12 13.6 h.01")
    val Rapor: ImageVector get() = BebekIcons.line("M14 2.5 H6.5 a2 2 0 0 0 -2 2 v15 a2 2 0 0 0 2 2 h11 a2 2 0 0 0 2 -2 V8zM14 2.5 V8 h5.5M8.5 17.5 v-3M12 17.5 v-6M15.5 17.5 v-4")
    val Dis: ImageVector get() = BebekIcons.line("M8 3 C5.5 3 4 4.8 4 7.4 c0 2.6 1 4.6 1.6 7.4 .5 2.4 .9 5.7 2.6 5.7 1.6 0 1.6 -3.5 2.1 -5 .3 -1 .9 -1.5 1.7 -1.5 s1.4 .5 1.7 1.5 c.5 1.5 .5 5 2.1 5 1.7 0 2.1 -3.3 2.6 -5.7 .6 -2.8 1.6 -4.8 1.6 -7.4 C20 4.8 18.5 3 16 3 c-1.6 0 -2.6 .9 -4 .9 S9.6 3 8 3z")
    val Olcum: ImageVector get() = BebekIcons.line("M11 19 a7 7 0 1 0 0 -14 7 7 0 0 0 0 14zM11 14.5 a2.5 2.5 0 1 0 0 -5 2.5 2.5 0 0 0 0 5zM11 19 h10 v-3.5M14.5 19 v-2M18 19 v-2")
    val Boy: ImageVector get() = BebekIcons.line("M9 2.5 h6 v19 H9zM9 6 h3M9 9.5 h2M9 13 h3M9 16.5 h2")
    val Kilo: ImageVector get() = BebekIcons.line("M3 9 h18 c0 3.3 -2.7 5.5 -6 5.5 H9 C5.7 14.5 3 12.3 3 9zM12 14.5 V17M6.5 17 h11 v3.5 h-11zM12 19.4 l1.4 -1.2")
    val Gelisim: ImageVector get() = BebekIcons.line("M3 20.5 h5 v-5 h5 v-5 h5 v-7M18 3.5 l3 1.5 -3 1.5")
    val Filiz: ImageVector get() = BebekIcons.line("M12 21 v-7.5M12 13.5 C12 9.6 9.3 7 4.5 7 c0 3.9 2.7 6.5 7.5 6.5zM12 11.5 c0 -3.4 2.3 -6 7 -6 0 3.4 -2.3 6 -7 6zM8 21 h8")
    val Donem: ImageVector get() = BebekIcons.line("M5 21 V3.5M5 4 h12.5 L15 8.5 l2.5 4.5 H5")
    val Ilkler: ImageVector get() = BebekIcons.line("M11 3.5 l2.3 4.7 5.2 .8 -3.8 3.7 .9 5.2 -4.6 -2.4 -4.6 2.4 .9 -5.2 L3.5 9 l5.2 -.8zM19.5 15 v4M17.5 17 h4")
    val AnneUyku: ImageVector get() = BebekIcons.line("M2.5 16.5 h19M2.5 20 v-8.5M21.5 20 v-4.5M5 13.5 a2 2 0 1 0 0 -4 2 2 0 0 0 0 4zM8.5 12.5 h8 a3 3 0 0 1 3 3 v1M15 3 h3.5 L15 6.5 h3.5")
    val RuhHali: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM8.3 14.2 c1 1.3 2.3 2 3.7 2 s2.7 -.7 3.7 -2M9 9.8 v.5M15 9.8 v.5")
    val Ruh1: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M8.8 16.5 c2 -1.8 4.4 -1.8 6.4 0")
    val Ruh2: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M9 15.5 h6")
    val Ruh3: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M9 15 c2 1 4 1 6 0")
    val Ruh4: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M8.6 14.3 c1.9 2.3 4.9 2.3 6.8 0")
    val Ruh5: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9 10 v.5M15 10 v.5M8 13.8 h8 a4 4 0 0 1 -8 0z")
    val Su: ImageVector get() = BebekIcons.line("M6 3 h12 l-1.6 16.7 a2 2 0 0 1 -2 1.8 H9.6 a2 2 0 0 1 -2 -1.8zM6.6 9.5 c1.9 .8 3.6 .8 5.4 0 s3.5 -.8 5.4 0")
    val Vitamin: ImageVector get() = BebekIcons.line("M10.4 20.6 a4.9 4.9 0 0 1 -7 -7 l5.2 -5.2 a4.9 4.9 0 0 1 7 7zM6 11 l7 7M17 3.5 l.6 1.4 1.4 .6 -1.4 .6 -.6 1.4 -.6 -1.4 -1.4 -.6 1.4 -.6z")
    val Buzdolabi: ImageVector get() = BebekIcons.line("M6 2.5 h12 v19 H6zM6 10 h12M9.2 5.5 v2M9.2 13 v3")
    val Dondurucu: ImageVector get() = BebekIcons.line("M12 2.5 v19M4 7 l16 10M4 17 L20 7M9.5 4 L12 5.5 14.5 4M9.5 20 l2.5 -1.5 2.5 1.5")
    val Poset: ImageVector get() = BebekIcons.line("M7 2.5 h10 v3 l1.5 2.5 v11 a2.5 2.5 0 0 1 -2.5 2.5 H8 A2.5 2.5 0 0 1 5.5 19 V8 L7 5.5zM5.5 8 h13M9.5 12.5 h5M9.5 15.5 h3")
    val Bebek: ImageVector get() = BebekIcons.line("M12 21 a8.5 8.5 0 1 0 0 -17 8.5 8.5 0 0 0 0 17zM12.3 4.1 c-1.4 -.4 -2.7 .2 -2.8 1.4 -.1 1 .9 1.7 1.9 1.3M9.3 12.4 v.6M14.7 12.4 v.6M10 16 c1.1 .8 2.9 .8 4 0")
    val Aile: ImageVector get() = BebekIcons.line("M8.5 10 a3 3 0 1 0 0 -6 3 3 0 0 0 0 6zM16.5 11 a2.5 2.5 0 1 0 0 -5 2.5 2.5 0 0 0 0 5zM2.5 20.5 a6 6 0 0 1 12 0M14.2 20.5 a4.5 4.5 0 0 1 7.3 -3.6")
    val Nobet: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM12 3 v18")
    val Devir: ImageVector get() = BebekIcons.line("M4 8 h13 l-3.5 -3.5M20 16 H7 l3.5 3.5")
    val Ani: ImageVector get() = BebekIcons.line("M4 5 h16 v14 H4zM12 15.8 s-3.2 -1.9 -3.2 -4 a1.7 1.7 0 0 1 3.2 -.8 1.7 1.7 0 0 1 3.2 .8 c0 2.1 -3.2 4 -3.2 4z")
    val Fotograf: ImageVector get() = BebekIcons.line("M4.5 5 h15 A1.5 1.5 0 0 1 21 6.5 v11 a1.5 1.5 0 0 1 -1.5 1.5 h-15 A1.5 1.5 0 0 1 3 17.5 v-11 A1.5 1.5 0 0 1 4.5 5zM3 15.5 l5 -4.5 4 3.5 3 -2.5 6 5M16 9.5 v.01")
    val Kalp: ImageVector get() = BebekIcons.line("M12 20 s-8 -4.7 -8 -10.5 A4.5 4.5 0 0 1 12 6.8 a4.5 4.5 0 0 1 8 2.7 C20 15.3 12 20 12 20z")
    val Not: ImageVector get() = BebekIcons.line("M4 20.5 h16M6 17 l10.5 -10.5 2.5 2.5 L8.5 19.5 H6z")
    val Asistan: ImageVector get() = BebekIcons.line("M4 6 a3 3 0 0 1 3 -3 h10 a3 3 0 0 1 3 3 v7 a3 3 0 0 1 -3 3 h-5 l-5 4 v-4 a3 3 0 0 1 -3 -3zM9 9.5 h.01M15 9.5 h.01M9.5 12.2 a3.5 3.5 0 0 0 5 0")
    val Kesfet: ImageVector get() = BebekIcons.line("M12 6.5 C10.2 5 7.6 4.5 3.5 4.5 v14 c4.1 0 6.7 .5 8.5 2 1.8 -1.5 4.4 -2 8.5 -2 v-14 c-4.1 0 -6.7 .5 -8.5 2zM12 6.5 v14M15.5 5 v5 l1.5 -1.2 L18.5 10 V4.7")
    val Ses: ImageVector get() = BebekIcons.line("M12 3 a3 3 0 0 1 3 3 v6 a3 3 0 0 1 -6 0 V6 a3 3 0 0 1 3 -3zM5.5 11.5 a6.5 6.5 0 0 0 13 0M12 18 v3")
    val SesliKomut: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM8 10.5 v3M10.7 8 v8M13.3 9.5 v5M16 11 v2")
    val Oneri: ImageVector get() = BebekIcons.line("M9 18.5 h6M10 21 h4M12 3 a6 6 0 0 0 -3.5 10.9 c.6 .4 1 1.1 1 1.9 v.7 h5 v-.7 c0 -.8 .4 -1.5 1 -1.9 A6 6 0 0 0 12 3z")
    val Tumu: ImageVector get() = BebekIcons.line("M4.5 4.5 h5 v5 h-5zM14.5 4.5 h5 v5 h-5zM4.5 14.5 h5 v5 h-5zM17 14.5 v5M14.5 17 h5")
    val Geri: ImageVector get() = BebekIcons.line("M15 5 l-7 7 7 7")
    val Ileri: ImageVector get() = BebekIcons.line("M9 5 l7 7 -7 7")
    val Asagi: ImageVector get() = BebekIcons.line("M5 9 l7 7 7 -7")
    val Kapat: ImageVector get() = BebekIcons.line("M6 6 l12 12M18 6 L6 18")
    val Ekle: ImageVector get() = BebekIcons.line("M12 5 v14M5 12 h14")
    val Onay: ImageVector get() = BebekIcons.line("M4.5 12.5 l4.5 4.5 L19.5 6.5")
    val Duzenle: ImageVector get() = BebekIcons.line("M4 20 h4 L18.8 9.2 a2.1 2.1 0 0 0 -3 -3 L5 17 v3zM14.3 7.7 l3 3")
    val Sil: ImageVector get() = BebekIcons.line("M4 7 h16M9.5 7 V4.5 h5 V7M6.5 7 l.9 12.2 a2 2 0 0 0 2 1.8 h5.2 a2 2 0 0 0 2 -1.8 L17.5 7M10 11 v6M14 11 v6")
    val Paylas: ImageVector get() = BebekIcons.line("M12 3 v12M7.5 7.5 L12 3 l4.5 4.5M5 13 v5.5 A2.5 2.5 0 0 0 7.5 21 h9 a2.5 2.5 0 0 0 2.5 -2.5 V13")
    val Kopyala: ImageVector get() = BebekIcons.line("M8 8 h10.5 A2.5 2.5 0 0 1 21 10.5 V19 a2 2 0 0 1 -2 2 h-8.5 A2.5 2.5 0 0 1 8 18.5zM16 8 V5.5 A2.5 2.5 0 0 0 13.5 3 H5.5 A2.5 2.5 0 0 0 3 5.5 v8 A2.5 2.5 0 0 0 5.5 16 H8")
    val Baglanti: ImageVector get() = BebekIcons.line("M10 14 a4.5 4.5 0 0 0 6.4 0 l3 -3 a4.5 4.5 0 0 0 -6.4 -6.4 l-1 1M14 10 a4.5 4.5 0 0 0 -6.4 0 l-3 3 a4.5 4.5 0 0 0 6.4 6.4 l1 -1")
    val Gonder: ImageVector get() = BebekIcons.line("M21 3 L10.5 13.5M21 3 l-6.5 18 -4 -7.5 -7.5 -4z")
    val Oynat: ImageVector get() = BebekIcons.line("M7.5 4.8 v14.4 a1 1 0 0 0 1.5 .9 l11.4 -7.2 a1 1 0 0 0 0 -1.8 L9 3.9 a1 1 0 0 0 -1.5 .9z")
    val Duraklat: ImageVector get() = BebekIcons.line("M8 5 v14M16 5 v14")
    val Sirala: ImageVector get() = BebekIcons.line("M7 4 v16M3.5 7.5 L7 4 l3.5 3.5M17 20 V4M13.5 16.5 L17 20 l3.5 -3.5")
    val Filtre: ImageVector get() = BebekIcons.line("M4 6 h16M7 12 h10M10 18 h4")
    val Gizle: ImageVector get() = BebekIcons.line("M3 3 l18 18M10.6 6.1 A9.6 9.6 0 0 1 21.5 12 a14 14 0 0 1 -2.4 3.1M6.6 6.6 A14 14 0 0 0 2.5 12 a9.6 9.6 0 0 0 13.4 5M9.9 9.9 a3 3 0 0 0 4.2 4.2")
    val Takvim: ImageVector get() = BebekIcons.line("M7.5 2.5 v4M16.5 2.5 v4M3.5 10 h17M5.5 4.5 h13 a2 2 0 0 1 2 2 v12 a2 2 0 0 1 -2 2 h-13 a2 2 0 0 1 -2 -2 v-12 a2 2 0 0 1 2 -2zM8 14 h2M14 14 h2M8 17.5 h2")
    val Saat: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM12 7 v5 l3.2 2")
    val Telefon: ImageVector get() = BebekIcons.line("M5 3.5 h3.5 l2 5 -2.5 1.5 a11 11 0 0 0 5.5 5.5 l1.5 -2.5 5 2 v3.5 a2 2 0 0 1 -2 2 A16.5 16.5 0 0 1 3 5.5 a2 2 0 0 1 2 -2z")
    val Bilgi: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM12 11 v5.5M12 7.8 v.01")
    val Uyari: ImageVector get() = BebekIcons.line("M10.3 4.2 L2.8 17.5 A2 2 0 0 0 4.5 20.5 h15 a2 2 0 0 0 1.7 -3 L13.7 4.2 a2 2 0 0 0 -3.4 0zM12 9.5 v4M12 17 v.01")
    val Yardim: ImageVector get() = BebekIcons.line("M12 21 a9 9 0 1 0 0 -18 9 9 0 0 0 0 18zM9.6 9.2 a2.5 2.5 0 0 1 4.8 .8 c0 1.7 -2.4 2 -2.4 3.6M12 17 v.01")
    val Kilit: ImageVector get() = BebekIcons.line("M6.5 10.5 h11 a1.5 1.5 0 0 1 1.5 1.5 v7.5 a1.5 1.5 0 0 1 -1.5 1.5 h-11 A1.5 1.5 0 0 1 5 19.5 V12 a1.5 1.5 0 0 1 1.5 -1.5zM8 10.5 V7.5 a4 4 0 0 1 8 0 v3M12 14.5 v2")
    val Bildirim: ImageVector get() = BebekIcons.line("M6 16.5 V11 a6 6 0 0 1 12 0 v5.5 l1.5 1.5 h-15zM10 20.5 a2.2 2.2 0 0 0 4 0")
    val Yedek: ImageVector get() = BebekIcons.line("M7 18.5 a4.5 4.5 0 0 1 -.6 -9 A6 6 0 0 1 18 9.5 a4.5 4.5 0 0 1 -.5 9M12 12 v8M9 17 l3 3 3 -3")
    val Esitle: ImageVector get() = BebekIcons.line("M20 11.5 a8 8 0 0 0 -14.3 -4.8M4 12.5 a8 8 0 0 0 14.3 4.8M5.5 3 v4 h4M18.5 21 v-4 h-4")
    val Cevrimdisi: ImageVector get() = BebekIcons.line("M3 3 l18 18M7 18.5 a4.5 4.5 0 0 1 -.8 -8.9M10.2 6.3 A6 6 0 0 1 18 9.5 a4.5 4.5 0 0 1 1.9 8.3")
}


/**
 * SVG yolundaki bitişik yazımı açar ("a2 2 0 11-2.8" → "a2 2 0 1 1 -2.8", ".5.5" → ".5 .5").
 * Compose'un yol ayrıştırıcısı yay bayraklarını bitişik okuyamıyor; tasarımdan kopyalanan ikonlar bu yüzden bozuk çiziliyordu.
 */
internal fun normalizeSvgPath(d: String): String {
    val out = StringBuilder()
    var cmd = ' '
    var argIndex = 0
    var i = 0
    while (i < d.length) {
        val ch = d[i]
        when {
            ch.isLetter() && ch != 'e' && ch != 'E' -> { cmd = ch; argIndex = 0; out.append(ch).append(' '); i++ }
            ch == ' ' || ch == ',' || ch == '\n' || ch == '\t' -> i++
            (cmd == 'a' || cmd == 'A') && (argIndex % 7 == 3 || argIndex % 7 == 4) && (ch == '0' || ch == '1') -> {
                out.append(ch).append(' '); argIndex++; i++
            }
            else -> {
                val start = i
                if (d[i] == '-' || d[i] == '+') i++
                var dot = false
                while (i < d.length) {
                    val c = d[i]
                    if (c.isDigit()) i++
                    else if (c == '.' && !dot) { dot = true; i++ }
                    else if ((c == 'e' || c == 'E') && i + 1 < d.length) { i++; if (d[i] == '-' || d[i] == '+') i++ }
                    else break
                }
                if (i == start) { i++; continue }
                out.append(d, start, i).append(' ')
                argIndex++
            }
        }
    }
    return out.toString().trim()
}
