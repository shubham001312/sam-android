package `in`.imutechz.sam.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** SAM's own icons, from the same drawings as the web version (music.js `icons` and `lines`, pages.js `thin`). Tint them with Icon(tint=…). */
object Icons {
    private fun solid(d: String) = lazy { ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).addPath(addPathNodes(d), fill = SolidColor(Color.Black)).build() }
    /** Thin lines. Circles are written as arcs. */
    fun line(d: String, w: Float = 2f, fill: String? = null) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(d), stroke = SolidColor(Color.Black), strokeLineWidth = w, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .apply { if (fill != null) addPath(addPathNodes(fill), fill = SolidColor(Color.Black)) }.build()
    private fun l(d: String, w: Float = 2f, fill: String? = null) = lazy { line(d, w, fill) }
    private fun o(x: Double, y: Double, r: Double) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0Z"

    val Play by solid("M8 5.6v12.8c0 .9 1 1.5 1.8 1l10-6.4c.7-.5.7-1.5 0-2l-10-6.4C9 4.1 8 4.7 8 5.6Z")
    val Pause by solid("M7.5 4.5h1.6c.8 0 1.4.6 1.4 1.4v12.2c0 .8-.6 1.4-1.4 1.4H7.5c-.8 0-1.4-.6-1.4-1.4V5.9c0-.8.6-1.4 1.4-1.4Zm7.4 0h1.6c.8 0 1.4.6 1.4 1.4v12.2c0 .8-.6 1.4-1.4 1.4h-1.6c-.8 0-1.4-.6-1.4-1.4V5.9c0-.8.6-1.4 1.4-1.4Z")
    val Next by solid("M5 6.3v11.4c0 .9 1 1.4 1.7.9l8.3-5.5V18a1.5 1.5 0 0 0 3 0V6a1.5 1.5 0 0 0-3 0v4.9L6.7 5.4C6 4.9 5 5.4 5 6.3Z")
    val Prev by solid("M19 6.3v11.4c0 .9-1 1.4-1.7.9L9 13.1V18a1.5 1.5 0 0 1-3 0V6a1.5 1.5 0 0 1 3 0v4.9l8.3-5.5C18 4.9 19 5.4 19 6.3Z")
    val HeartFull by solid("M12 20.3 4.7 13C2.6 10.9 2.6 7.5 4.7 5.5c2-2 5.2-2 7.3 0 2.1-2 5.3-2 7.3 0 2.1 2 2.1 5.4 0 7.5L12 20.3Z")
    val Heart by l("M12 20.3 4.7 13C2.6 10.9 2.6 7.5 4.7 5.5c2-2 5.2-2 7.3 0 2.1-2 5.3-2 7.3 0 2.1 2 2.1 5.4 0 7.5L12 20.3Z")
    val Dots by solid("M6 10.3a1.7 1.7 0 1 1 0 3.4 1.7 1.7 0 0 1 0-3.4Zm6 0a1.7 1.7 0 1 1 0 3.4 1.7 1.7 0 0 1 0-3.4Zm6 0a1.7 1.7 0 1 1 0 3.4 1.7 1.7 0 0 1 0-3.4Z")
    val Shuffle by l("M3 6h3.5c2 0 3 1 4 2.500l3 6.500c1 1.500 2 2.500 4 2.500H21M3 17.500h3.500c1.500 0 2.500-.6 3.300-1.700M14 8.200C14.800 6.800 16 6 17.500 6H21M18.500 3.500 21 6l-2.500 2.500M18.500 15l2.500 2.500-2.500 2.500")
    val Repeat by l("M4 11V9.500A3.500 3.500 0 0 1 7.500 6H20M17 3l3 3-3 3M20 13v1.500a3.500 3.500 0 0 1-3.500 3.500H4M7 21l-3-3 3-3")
    val Down by l("M5 9l7 7 7-7")
    val Moon by l("M20 14.500A8.500 8.500 0 0 1 9.500 4 8.500 8.500 0 1 0 20 14.500Z")
    val Find by l(o(11.0, 11.0, 6.5) + "M16 16l4.500 4.500")
    val Home by l("M3.500 11 12 4l8.500 7M6 9.500V20h12V9.500M10 20v-5h4v5")
    val Radio by l("M6 8.500h12a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3v-6a3 3 0 0 1 3-3ZM7 8.500l11-5M14 13h4M14 16.500h4" + o(8.5, 14.5, 2.5))
    val Library by l("M7 8h10a3 3 0 0 1 3 3v7a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3v-7a3 3 0 0 1 3-3ZM6.500 5h11M9 2h6M14.500 11.500v5" + o(12.5, 16.5, 2.0))
    val Mic by l("M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3ZM5.500 11.500a6.500 6.500 0 0 0 13 0M12 18v3")
    val Plus by l("M12 5v14M5 12h14")
    val Queue by l("M4 6h16M4 11h10M4 16h7", fill = "M16 14v6l4.500-3Z")
    val Words by l("M5 5h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-7l-5 4v-4H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2ZM8 9.500h8M8 13h5")
    val Sound by l("M6 4v6M6 14v6M12 4v9M12 17v3M18 4v3M18 11v9M4 12h4M10 15h4M16 9h4")
    val Share by l("M12 15V3M8 6.500 12 3l4 3.500M6 11H5v10h14V11h-1")
    val Wave by l("M4 10v4M8 6v12M12 9v6M16 4v16M20 10v4")
    val Person by l(o(12.0, 8.0, 4.0) + "M4.500 20.500c1-4 4-5.500 7.500-5.500s6.500 1.500 7.500 5.500")
    val Disc by l(o(12.0, 12.0, 9.0) + o(12.0, 12.0, 2.5))
    val Ban by l(o(12.0, 12.0, 8.5) + "M6 6l12 12")
    val Eye by l("M2.8 12s3.4-6.2 9.2-6.2 9.2 6.2 9.2 6.2-3.4 6.2-9.2 6.2S2.8 12 2.8 12z" + o(12.0, 12.0, 2.7))
    val Hide by l("M2.8 12s3.4-6.2 9.2-6.2 9.2 6.2 9.2 6.2-3.4 6.2-9.2 6.2S2.8 12 2.8 12z" + o(12.0, 12.0, 2.7) + "M4.5 19.5l15-15")
    val Bin by l("M5 7h14M10 7V4.500h4V7M7 7l1 13h8l1-13")
    val Pen by l("M5 19l1-4L16 5l3 3L9 18Z")
    val Speed by l("M4 17a8.500 8.500 0 1 1 16 0M12 14l4-5")
    val Chart by l("M5 20v-7M12 20V5M19 20v-10")
    val Grip by l("M5 9h14M5 15h14")
    val Out by l("M14 4h6v6M20 4l-9 9M18 14v6H4V6h6")
    val Check by l("M5 12.500l4.500 4.500L19 7.500")
    val Up by l("M12 16V5M8 8.500 12 5l4 3.500M5 19h14")
    val Save by l("M12 4v11M7.500 10.500 12 15l4.500-4.500M5 19.500h14")
    val Close by l("M6 6l12 12M18 6 6 18")
    val Back by l("M15 5.500 8.500 12l6.500 6.500", 2.4f)
    val Chevron by l("M9 5.500 15.500 12 9 18.500", 2.4f)
    val Music by l(o(7.0, 17.5, 2.8) + o(17.0, 15.5, 2.8) + "M9.800 17.500V6.500l10-2v11", 1.8f)
    val Drop by l("M12 3.500c3.500 4.200 6 7.200 6 10.700a6 6 0 0 1-12 0c0-3.500 2.500-6.500 6-10.700Z", 1.8f)
    val Bell by l("M6 16.500V11a6 6 0 0 1 12 0v5.500l1.500 1.500h-15zM10 20.500a2.200 2.200 0 0 0 4 0", 1.8f)
    val Gear by l("M4 8h9M18.500 8H20M4 16h1.500M11 16h9" + o(15.75, 8.0, 2.6) + o(8.25, 16.0, 2.6), 1.8f)
    val Bookmark by l("M5 21V5Q5 3 7 3H17Q19 3 19 5V21L12 16Z", 1.8f)
    val Send by l("M12 19V5M6 11l6-6 6 6", 2.4f)
    val Stop by solid("M8 6h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2Z")
    val Case by l("M5 8h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2ZM8.500 8V6a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v2M3 13h18")
    val Book by l("M12 6.500C10 5 7 4.500 3.500 5v13.500c3.500-.5 6.500 0 8.500 1.500 2-1.500 5-2 8.500-1.500V5c-3.500-.5-6.500 0-8.500 1.500ZM12 6.500V20")
    val Reel by l("M8 3h8a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3ZM10.500 9.200v5.600l4.500-2.800Z")
    val Copy by l("M9 9h10v11H9ZM5 15V4h10")
    val Speaker by l("M4 9.500v5h3.500L12 18.500v-13L7.500 9.500ZM15.500 9a4 4 0 0 1 0 6M18 6.500a8 8 0 0 1 0 11")
    val Mute by l("M4 9.500v5h3.500L12 18.500v-13L7.500 9.500ZM16 9.500l5 5M21 9.500l-5 5")
}
