package `in`.imutechz.sam.music

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import `in`.imutechz.sam.core.Gif
import `in`.imutechz.sam.ui.Art
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.chalk
import `in`.imutechz.sam.ui.drop
import `in`.imutechz.sam.ui.dust
import `in`.imutechz.sam.ui.note
import `in`.imutechz.sam.ui.pens
import `in`.imutechz.sam.ui.powder
import `in`.imutechz.sam.ui.specks
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The card somebody sends when they tell a friend about SAM. SAM is a music app first: its sign large, a record of its own turning,
 * and in eight seconds what is in it. Listening together is one of those things, not the whole card.
 * One drawing for the page and for the moving picture that is sent. Everything is measured in hundredths of its width; it is [HIGH] of them high.
 */
internal class AppCard(val name: String, val hue: Int, private val gold: Boolean, private val round: Typeface) {
    val key get() = "$name/$hue/$gold"
    private val sky = skies[hue]; private val wears = dress(listOf(name, "\u0000you")); private val wire get() = if (gold) Gold else Color.White
    /** One for each weight: a paint that already has a weight doesn't take it again for another typeface. */
    private val inks = HashMap<Int, Paint>()
    private fun ink(weight: Int) = inks.getOrPut(weight) { Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = if (Build.VERSION.SDK_INT >= 28) Typeface.create(round, weight, false) else round; if (Build.VERSION.SDK_INT >= 26) fontVariationSettings = "'wght' $weight" } }
    private val marks = HashMap<String, List<Triple<Path, VectorPath, Float>>>()

    /** Everything that is the same in every picture, made for one size. */
    private class Set(val n: Int, val paper: ImageBitmap, val left: ImageBitmap, val right: ImageBitmap, val pens: List<Stroke>, val thin: List<Stroke>)
    private var set: Set? = null
    fun ready(n: Int): Boolean = set?.n == n
    /** Takes a moment: not for the screen's thread. */
    fun prepare(n: Int) { if (ready(n)) return; val u = n / 100f; val den = Density(R * u / 44);   // the dust on a face as fine as in a room, where a face is 44 wide
        val h = (n * HIGH / 100).roundToInt(); val f = (R * 2 / .942f * u).roundToInt(); val all = Size(n.toFloat(), h.toFloat())
        val paper = ImageBitmap(n, h); CanvasDrawScope().draw(den, LayoutDirection.Ltr, Canvas(paper), all) { powder(sky.back, sky.blush, Offset.Zero, all, dust(n, h, specks(150, 11), .5f * u)); lines(u) }
        fun face(w: Wear) = drop(f, den, w.skin, lerp(w.skin, Color.White, .6f), specks(170, 5), 1.3f)
        set = Set(n, paper, face(wears[0]), face(wears[1]), pens(1.05f * u), pens(.6f * u)) }

    /** What never moves: SAM's sign and name, large, and below who sends it and where to get it. */
    private fun DrawScope.lines(u: Float) {
        mark("sam", Offset(33f * u, 12.5f * u), 17f * u, Color.White); text("SAM", 43f * u, 17.6f * u, 15f * u, 800, 40f * u, left = true); text("Free music app for Android", 50 * u, 27f * u, 4.6f * u, 700, 80 * u)
        drawRoundRect(Color.White, Offset(17 * u, 108 * u), Size(66 * u, 11 * u), CornerRadius(5.5f * u)); text("sam.example.com", 50 * u, 115.4f * u, 5.6f * u, 800, 58 * u, sky.back)
        text("Sent by $name", 50 * u, 101.5f * u, 4.8f * u, 700, 80 * u)
    }
    /** The record: it is there the whole time, with SAM's sign going round in the middle. */
    private fun DrawScope.record(at: Offset, t: Float, u: Float, pens: List<Stroke>) {
        val r = 19f * u; drawCircle(Vinyl, r, at); for (k in 1..3) drawCircle(Color.White.copy(alpha = .12f), r - 2.6f * k * u, at, style = Stroke(.45f * u))
        chalk(Path().apply { addOval(androidx.compose.ui.geometry.Rect(at, r)) }, 1.05f * u, wire, pens)
        rotate(t / LONG * 360f * 3, at) { drawCircle(Cream, 8.6f * u, at); mark("sam", at, 13f * u); drawCircle(Color.White.copy(alpha = .5f), 1.1f * u, at + Offset(0f, -13f * u)) }
    }
    /** One line in [size], made smaller until it fits into [most]. */
    private fun DrawScope.text(t: String, x: Float, y: Float, size: Float, weight: Int, most: Float, tint: Color = Color.White, left: Boolean = false) {
        val ink = ink(weight); ink.color = tint.toArgb(); ink.textAlign = if (left) Paint.Align.LEFT else Paint.Align.CENTER; ink.textSize = size; val w = ink.measureText(t); if (w > most) ink.textSize = size * most / w; drawContext.canvas.nativeCanvas.drawText(t, x, y, ink)
    }
    private fun DrawScope.mark(name: String, at: Offset, side: Float, tint: Color? = null) {
        val l = marks.getOrPut(name) { Art.mark(name).root.filterIsInstance<VectorPath>().map { Triple(it.pathData.toPath().apply { fillType = it.pathFillType }, it, it.strokeLineWidth) } }; val k = side / if (name == "sam") 100f else 120f
        withTransform({ translate(at.x - side / 2, at.y - side / 2); scale(k, k, Offset.Zero) }) { l.forEach { (p, v, w) -> v.fill?.let { drawPath(p, if (tint != null) SolidColor(tint) else it, v.fillAlpha) }; v.stroke?.let { drawPath(p, it, v.strokeAlpha, Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)) } } }
    }

    /** The card at second [t] of its [LONG]. It ends as it begins, so nobody sees where it starts again. */
    fun DrawScope.draw(t: Float) {
        val s = set ?: return; val u = size.width / 100f; drawImage(s.paper, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        // 0 the invitation, 1 the songs, 2 radio and words, 3 together, 4 the rest.
        val part = STARTS.indexOfLast { t >= it }.coerceAtLeast(0); val into = t - STARTS[part]; val left = (STARTS.getOrNull(part + 1) ?: LONG) - t; val come = if (part == 0) 1f else soft(into / .26f); val go = if (part == 0 || part == STARTS.lastIndex) soft(left / .16f) else 1f
        val words = when (part) { 0 -> "$name listens\non SAM"; 1 -> "Every song\nyou love"; 2 -> "Radio, podcasts\nand lyrics"; 3 -> "Listen together,\neven far apart"; else -> "Lessons and\njob news too" }.split('\n')
        words.forEachIndexed { k, l -> val up = (1 - come) * 5f * u; withLayer(minOf(come, go)) { text(l, 50 * u, (40f + 9.6f * k) * u + up, 8.4f * u, 800, 90 * u) } }
        val beat = t * 2 * PI.toFloat() / LONG; val c = Offset(50 * u, 73f * u); val shown = come * go
        // Notes leave the record on both sides, all the time: this is music.
        for (k in 0..2) { val q = ((t / LONG * 6 + k / 3f) % 1f); val fade = sin(q * PI.toFloat()); if (fade > .15f) for (side in intArrayOf(-1, 1)) note(Offset(c.x + side * (20f + 9f * q) * u, c.y - (8f + 13f * q) * u - 3f * u * sin(q * 6)), 1.5f * u * fade, side * 12f, Color.White) }
        // Sound bars beside the record while the songs and the radio are told.
        if (part <= 2) for (side in intArrayOf(-1, 1)) for (k in 0..3) { val h = (2.5f + 5.5f * abs(sin(beat * (9 + 2 * k) + k + side))) * u; val x = c.x + side * (24f + 4.6f * k) * u
            drawLine(Color.White, Offset(x, c.y + 6 * u - h), Offset(x, c.y + 6 * u + h), 2f * u, StrokeCap.Round) }
        record(c, t, u, s.pens)
        if (part == 3) { val a = Offset((13f - 14f * (1 - come)) * u, (73f + .9f * sin(beat * 6)) * u); val b = Offset(size.width - a.x, (73f + .9f * sin(beat * 6 + 2.2f)) * u)
            val lineA = Path().apply { moveTo(a.x + R * .97f * u, a.y); quadraticTo(27f * u, 84f * u, c.x - 19f * u, c.y) }; val lineB = Path().apply { moveTo(b.x - R * .97f * u, b.y); quadraticTo(73f * u, 84f * u, c.x + 19f * u, c.y) }
            withLayer(go) { chalk(lineA, 1.05f * u, wire, s.pens); chalk(lineB, 1.05f * u, wire, s.pens)
                faceOf(s.left, a, wears[0], Feel(1f, .4f, eyes = Offset(.9f, 0f)), 3f + 1.5f * sin(beat * 6), 1, u); faceOf(s.right, b, wears[1], Feel(1f, .4f, eyes = Offset(-.9f, 0f)), -3f - 1.5f * sin(beat * 6 + 2.2f), -1, u) } }
        if (part == 4) { val r = 9f * u * shown * (1 + .2f * sin(come * PI.toFloat())); if (r > 0) listOf("learn" to 13f, "business" to 87f).forEach { (m, x) -> val at = Offset(x * u, c.y); drawCircle(Cream, r, at); mark(m, at, r * 1.3f) } }
    }
    private fun DrawScope.faceOf(pic: ImageBitmap, at: Offset, w: Wear, m: Feel, tilt: Float, ear: Int, u: Float) = person(at, R * u, w, pic, m, tilt, ear)
    private inline fun DrawScope.withLayer(alpha: Float, block: () -> Unit) { if (alpha >= .99f) return block(); if (alpha <= .02f) return; val cv = drawContext.canvas.nativeCanvas; val n = cv.saveLayerAlpha(0f, 0f, size.width, size.height, (alpha * 255).toInt()); block(); cv.restoreToCount(n) }
    private fun soft(q: Float) = q.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    /** The moving picture for a chat, [n] wide. [far] hears how much is done, 0 to 1. */
    suspend fun film(out: File, n: Int, far: (Float) -> Unit) {
        prepare(n); val h = (n * HIGH / 100).roundToInt(); val pic = ImageBitmap(n, h); val soft = pic.asAndroidBitmap(); val cv = Canvas(pic); val all = Size(n.toFloat(), h.toFloat()); val scope = CanvasDrawScope(); val den = Density(1f); val px = IntArray(n * h); val many = (LONG * 100 / PAUSE).roundToInt()
        fun at(k: Int) { scope.draw(den, LayoutDirection.Ltr, cv, all) { draw(k * PAUSE / 100f) }; soft.getPixels(px, 0, n, 0, 0, n, h) }
        val colours = Gif.colours(listOf(10, 32, 52, 72, 95).map { at(it.coerceAtMost(many - 1)); px.copyOf() }); currentCoroutineContext().ensureActive()
        val part = File(out.path + ".part"); try { part.outputStream().buffered(65536).use { o -> val g = Gif(n, h, o, colours, PAUSE); for (k in 0 until many) { currentCoroutineContext().ensureActive(); at(k); g.add(px); far((k + 1f) / many) }; g.end() }; if (!part.renameTo(out)) throw IOException("rename") } finally { part.delete(); soft.recycle() }
    }

    companion object {
        const val HIGH = 125f; const val LONG = 8.4f; /** Hundredths of a second for one picture. */ const val PAUSE = 8
        private const val R = 10f
        private val STARTS = floatArrayOf(0f, 1.9f, 3.4f, 4.9f, 6.8f)
        private val Vinyl = Color(0xFF231A2E); private val Cream = Color(0xFFFFF6E6); val Gold = Color(0xFFFFCB52)

        fun file(c: Context) = File(File(c.cacheDir, "cards").apply { mkdirs() }, "SAM-for-a-friend.gif")
        /** Hands the card, a line and the link to WhatsApp ([to]) or to whatever the person chooses. */
        fun send(c: Context, f: File, words: String, to: String?) { val u = try { FileProvider.getUriForFile(c, "${c.packageName}.cards", f) } catch (e: IllegalArgumentException) { return Toast.say("Couldn’t open the share menu.") }
            val i = Intent(Intent.ACTION_SEND).setType("image/gif").putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_TEXT, words).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.clipData = ClipData.newRawUri("SAM", u); if (to != null) i.setPackage(to)
            try { c.startActivity(if (to == null) Intent.createChooser(i, null) else i) } catch (e: Exception) { Toast.say(if (to == null) "Couldn’t open the share menu." else "WhatsApp didn’t open. Try More.") } }
    }
}
