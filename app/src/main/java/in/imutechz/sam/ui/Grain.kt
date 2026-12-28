package `in`.imutechz.sam.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Rect
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlin.random.Random

/** Fine grain like on matt paper: light and dark points, made once and laid out like tiles. Only for pictures that are painted once (dust(), drop()): drawn live it made the test phone's graphics crash. */
internal val grit: ShaderBrush by lazy {
    val n = 160; val by = Random(7); val dots = IntArray(n * n) { val v = by.nextInt(256); val light = if (by.nextBoolean()) 255 else 0; (v shl 24) or (light shl 16) or (light shl 8) or light }
    ShaderBrush(ImageShader(Bitmap.createBitmap(dots, n, n, Bitmap.Config.ARGB_8888).asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}
/** Places for [n] specks of dust in a square of 1 by 1: many in the lower right corner, fewer and fewer towards the upper left. */
internal fun specks(n: Int, seed: Int): List<Offset> { val by = Random(seed); return List(n) { var p: Offset; do p = Offset(by.nextFloat(), by.nextFloat()) while (by.nextFloat() > ((p.x + p.y) / 2).let { it * it * it * it } * 1.1f); p } }
/** The dust and the grain as a picture of [w] by [h] pixels: dark specks in the lower right, a third as many light ones in the upper left. It fits every colour. Make it once and keep it, never for every frame. */
internal fun dust(w: Int, h: Int, at: List<Offset>, speck: Float): ImageBitmap {
    val out = ImageBitmap(w, h); val c = Canvas(out); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = grit.createShader(Size(w.toFloat(), h.toFloat())); alpha = .09f })
    c.drawPoints(PointMode.Points, at.map { Offset(it.x * w, it.y * h) }, Paint().apply { color = Color(0xFF14060F).copy(alpha = .25f); strokeWidth = speck; strokeCap = StrokeCap.Round; isAntiAlias = true })
    c.drawPoints(PointMode.Points, at.subList(0, at.size / 3).map { Offset((1 - it.x) * w, (1 - it.y) * h) }, Paint().apply { color = Color.White.copy(alpha = .46f); strokeWidth = speck * .85f; strokeCap = StrokeCap.Round; isAntiAlias = true })
    return out
}
/** A matt colour with a soft [blush] in the upper left and [dust] over it, as if put on with a dry brush. */
internal fun DrawScope.powder(back: Color, blush: Color, at: Offset, size: Size, dust: ImageBitmap?) {
    drawRect(back, at, size)
    drawRect(Brush.radialGradient(0f to blush.copy(alpha = .9f), .25f to blush.copy(alpha = .76f), .5f to blush.copy(alpha = .45f), .75f to blush.copy(alpha = .14f), 1f to blush.copy(alpha = 0f), center = Offset(at.x + size.width * .16f, at.y + size.height * .08f), radius = size.maxDimension * .78f), at, size)
    if (dust != null) drawImage(dust, dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
}
/** A drop of colour, matt and dusty, as a finished picture of [n] by [n] pixels. [phase] turns its shape a little. */
internal fun drop(n: Int, den: Density, back: Color, blush: Color, at: List<Offset>, phase: Float): ImageBitmap {
    val out = ImageBitmap(n, n); val all = Size(n.toFloat(), n.toFloat()); val c = Canvas(out); val r = n * .471f; val from = Offset(n / 2f - r * 1.05f, n / 2f - r * 1.05f); val side = r * 2.1f
    CanvasDrawScope().draw(den, LayoutDirection.Ltr, c, all) {
        drawPath(Path().apply { blob(center, r, .022f, phase) }, back)
        // Only where the shape already is, so its edge stays smooth.
        drawContext.canvas.saveLayer(Rect(Offset.Zero, all), Paint().apply { blendMode = BlendMode.SrcIn }); powder(back, blush, from, Size(side, side), dust(n, n, at, 1.dp.toPx())); drawContext.canvas.restore()
    }
    return out
}
/** The same as a whole wall for a screen of [w] by [h] pixels: one finished picture to fill any shape with. It takes a moment, so not on the screen's own thread. */
internal fun wall(w: Int, h: Int, den: Density, back: Color, blush: Color, at: List<Offset>): ShaderBrush {
    val part = 2 / 3f; val x = (w * part).toInt(); val y = (h * part).toInt(); val out = ImageBitmap(x, y); val all = Size(x.toFloat(), y.toFloat())
    CanvasDrawScope().draw(den, LayoutDirection.Ltr, Canvas(out), all) { powder(back, blush, Offset.Zero, all, dust(x, y, at, 1.1.dp.toPx())) }
    return ShaderBrush(ImageShader(out).apply { setLocalMatrix(android.graphics.Matrix().apply { setScale(w / all.width, h / all.height) }) })
}
