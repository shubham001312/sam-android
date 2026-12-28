package `in`.imutechz.sam.music

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The tools every share card is drawn with. Only Android's own canvas, so a card is made away from the screen and the saved picture is the one that was seen. */
internal const val CARD = 1080f
internal enum class Form(val label: String, val h: Int) { Story("Story", 1920), Post("Post", 1350), Square("Square", 1080) }
internal class Fonts(val round: Typeface, val wide: Typeface)
internal class Track(val title: String, val by: String, val secs: Int)
/** What a card tells about. There is always at least one cover; [one]: the first stands for the whole playlist. */
internal class Stuff(val title: String, val by: String, val list: Boolean, val songs: List<Track>, val covers: List<Bitmap>, val mark: Path, val fonts: Fonts, val one: Boolean = false, val hues: Hues = huesOf(covers[0])) {
    val secs = songs.sumOf { it.secs }; val seed = (title + by).hashCode()
}
/** A sticker: its middle as a part of the card's sides, its size as a part of the width. */
internal data class Stick(val id: Int, val kind: Int, val x: Float, val y: Float, val size: Float = .24f, val turn: Float = 0f)
/** [mood] and [back] below zero: what suits the design. */
internal data class Card(val design: Int = 0, val mood: Int = -1, val back: Int = -1, val form: Form = Form.Story, val line: String = "", val sticks: List<Stick> = emptyList())

// ---- Colours
internal fun hsl(h: Float, s: Float, l: Float): Int {
    val x = ((h % 360) + 360) % 360; val c = (1 - abs(2 * l - 1)) * s
    fun f(n: Int): Int { val k = (n + x / 30) % 12; return ((l - c / 2 * max(-1f, min(1f, min(k - 3, 9 - k)))) * 255 + .5f).toInt().coerceIn(0, 255) }
    return Color.rgb(f(0), f(8), f(4))
}
private val lin = FloatArray(256) { val v = it / 255f; if (v <= .04045f) v / 12.92f else ((v + .055f) / 1.055f).pow(2.4f) }
private fun back(v: Float) = ((if (v <= .0031308f) v * 12.92f else 1.055f * v.pow(1 / 2.4f) - .055f) * 255 + .5f).toInt().coerceIn(0, 255)
internal fun light(c: Int) = .2126f * lin[Color.red(c)] + .7152f * lin[Color.green(c)] + .0722f * lin[Color.blue(c)]
internal fun contrast(a: Int, b: Int): Float { val x = light(a) + .05f; val y = light(b) + .05f; return max(x, y) / min(x, y) }
internal fun mix(a: Int, b: Int, t: Float) = Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())
internal fun clear(c: Int, a: Float) = (c and 0xFFFFFF) or ((a * 255).toInt().coerceIn(0, 255) shl 24)
/** [c], moved just so far towards black or white that [on] can be read on it (or the other way round). */
internal fun safe(c: Int, on: Int, least: Float = 4.6f): Int {
    val l = light(c); val o = light(on)
    if (o > .3f) { val most = (o + .05f) / least - .05f; if (l <= most) return c; val k = max(0f, most) / l; return Color.rgb(back(lin[Color.red(c)] * k), back(lin[Color.green(c)] * k), back(lin[Color.blue(c)] * k)) }
    val need = min(1f, (o + .05f) * least - .05f); if (l >= need) return c; val t = (need - l) / (1 - l); fun f(v: Int) = back(lin[v] + (1 - lin[v]) * t)
    return Color.rgb(f(Color.red(c)), f(Color.green(c)), f(Color.blue(c)))
}
/** Black or white, whichever reads better on [c]. */
internal fun inkOn(c: Int) = if (contrast(c, 0xFF141216.toInt()) >= 5.4f) 0xFF141216.toInt() else Color.WHITE

/** The two strongest colours of a cover, as hues, and how strong they are. */
internal class Hues(val a: Float, val b: Float, val force: Float)
internal fun huesOf(b: Bitmap): Hues {
    val s = Bitmap.createScaledBitmap(b, 40, 40, true); val px = IntArray(1600); s.getPixels(px, 0, 40, 0, 0, 40, 40); if (s !== b) s.recycle()
    val bins = FloatArray(24); val v = FloatArray(3); var all = 0f
    for (p in px) { Color.colorToHSV(p, v); val w = v[1] * v[1] * v[2] * if (v[2] < .16f) .1f else 1f; bins[(v[0] / 15).toInt() % 24] += w; all += w }
    fun wide(k: Int) = bins[k] + .6f * (bins[(k + 1) % 24] + bins[(k + 23) % 24])
    val x = (0 until 24).maxBy { wide(it) }; val far = (0 until 24).filter { val d = abs(it - x); min(d, 24 - d) >= 3 }.maxBy { wide(it) }
    val force = (all / 1600 * 7).coerceIn(0f, 1f); val second = if (wide(far) > wide(x) * .16f) far * 15f + 7 else x * 15f + 45
    return Hues(x * 15f + 7, second, if (force < .12f) 0f else .55f + .45f * force)
}
/** The colours of a card: ground, second ground, two bright ones, and ink that reads on both grounds. */
internal class Mood(val name: String, bg: Int, bg2: Int, val pop: Int, val pop2: Int, val dark: Boolean) {
    val ink = if (dark) 0xFFFFFAF4.toInt() else mix(0xFF120E14.toInt(), bg, .06f)
    val bg = safe(bg, ink); val bg2 = safe(bg2, ink)
    /** A bright colour that also reads as text on the ground. */
    val loud = if (contrast(pop, this.bg) >= 4.5f && contrast(pop, this.bg2) >= 3.6f) pop else if (contrast(pop2, this.bg) >= 4.5f && contrast(pop2, this.bg2) >= 3.6f) pop2 else ink
}
private fun h(v: Long) = v.toInt()
internal val moodNames = listOf("Cover", "Night", "Soft", "Acid", "Candy", "Cyber", "Sunset", "Retro", "Matcha", "Ice", "Noir")
/** Dark yellow turns to mud: such a ground leans to amber or to green instead. */
private fun deep(h: Float): Float { val x = ((h % 360) + 360) % 360; return if (x in 20f..72f) 13f else if (x in 72f..115f) 150f else x }
internal fun moodOf(k: Int, u: Hues): Mood {
    val s = u.force; val grey = s == 0f; val gap = ((u.b - u.a + 540) % 360) - 180; val near = u.a + if (abs(gap) > 65) (if (gap > 0) 48f else -48f) else if (abs(gap) < 20) 35f else gap
    val one = deep(u.a); val two = deep(near).let { if (abs(((it - one + 540) % 360) - 180) > 66) one - 34 else it }
    return when (k) {
        0 -> if (grey) Mood("Cover", h(0xFF26262B), h(0xFF55555F), h(0xFFFF5A36), h(0xFFF3EFE6), true) else Mood("Cover", hsl(one, .84f * s, .33f), hsl(two, .88f * s, .4f), hsl(u.b, .95f, .66f), hsl(u.a + 180, .9f, .7f), true)
        1 -> if (grey) Mood("Night", h(0xFF0B0B0E), h(0xFF26262E), h(0xFFF3EFE6), h(0xFFFF5A36), true) else Mood("Night", hsl(one, .6f * s, .06f), hsl(two, .8f * s, .2f), hsl(u.a, .95f, .66f), hsl(u.b, .95f, .68f), true)
        2 -> if (grey) Mood("Soft", h(0xFFEFECE6), h(0xFFD6D2CA), h(0xFFE2452A), h(0xFF2B2B30), false) else Mood("Soft", hsl(u.a, .8f * s, .89f), hsl(near, .85f * s, .8f), hsl(u.a, .85f, .48f), hsl(u.b, .85f, .46f), false)
        3 -> Mood("Acid", h(0xFFCBFF2E), h(0xFF6CF06A), h(0xFF6A1FFF), h(0xFFFF3FA4), false)
        4 -> Mood("Candy", h(0xFFFFB8DE), h(0xFFC6B2FF), h(0xFFF0187F), h(0xFF5A35F0), false)
        5 -> Mood("Cyber", h(0xFF14062E), h(0xFF4A18C8), h(0xFFFF46E8), h(0xFF3DF2FF), true)
        6 -> Mood("Sunset", h(0xFFFF6B3D), h(0xFFFFB52E), h(0xFF7A1257), h(0xFFFFF1D0), false)
        7 -> Mood("Retro", h(0xFFF4E4C4), h(0xFFF0AE45), h(0xFFCF3A28), h(0xFF17626B), false)
        8 -> Mood("Matcha", h(0xFFE3EBC8), h(0xFFA6C27F), h(0xFF285A32), h(0xFFE0673B), false)
        9 -> Mood("Ice", h(0xFFE2F2FF), h(0xFFA5C6FF), h(0xFF1C50F2), h(0xFFFF6A4D), false)
        else -> Mood("Noir", h(0xFF0C0C0E), h(0xFF2B2B31), h(0xFFFF3B30), h(0xFFF3EFE6), true)
    }
}
internal val backNames = listOf("Cover", "Aura", "Plain", "Checks", "Rays", "Groove", "Dots")

/** Letters: which font, how wide ([wdth], for [Pen.wide]) and how far apart. */
internal class Face(val tf: Typeface, val axes: String? = null, val track: Float = 0f, val fakeBold: Boolean = false, val lean: Float = 0f)
internal class Block(val l: StaticLayout, val size: Float) {
    val h get() = l.height.toFloat(); val w get() = (0 until l.lineCount).maxOf { l.getLineWidth(it) }
    fun draw(c: Canvas, x: Float, y: Float) { c.save(); c.translate(x, y); l.draw(c); c.restore() }
}
/** Letters that need no more room above and below than A to Z do. */
internal fun latin(t: String) = t.all { it.code < 0x250 || it.code in 0x2010..0x206F || it.code == 0x20B9 }
/** Scripts written without spaces may break anywhere. */
private fun flows(t: String) = t.any { it.code in 0x0E00..0x0EFF || it.code in 0x2E80..0xD7FF }

/** One card being drawn. Everything is measured on a card 1080 wide and [h] high. */
internal class Pen(val c: Canvas, val card: Card, val s: Stuff, val m: Mood, val link: String, private val px: Int) {
    val h = card.form.h.toFloat(); val story = card.form == Form.Story; val square = card.form == Form.Square
    /** Where a status or story still shows everything: the app's own lines lie over the top and the bottom. */
    val top = if (story) 176f else 64f; val end = h - if (story) 212f else 70f
    val rnd = Random(s.seed)
    private val f = s.fonts
    private val black = if (Build.VERSION.SDK_INT >= 28) Typeface.create(f.wide, 900, false) else f.wide
    private fun roundOf(w: Int) = Face(if (Build.VERSION.SDK_INT >= 28) Typeface.create(f.round, w, false) else f.round, "'wght' $w", -.02f)
    val bold = roundOf(800); val mid = roundOf(600)
    fun wide(wdth: Int, track: Float = -.01f) = Face(black, "'wdth' ${wdth.coerceIn(25, 151)}", track)
    val mono = Face(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); val hand = Face(Typeface.create("casual", Typeface.BOLD), fakeBold = true); val script = Face(Typeface.create("cursive", Typeface.BOLD), fakeBold = true); val serif = Face(Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC), track = -.02f)

    fun p(color: Int, line: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.color = color; if (line > 0) { style = Paint.Style.STROKE; strokeWidth = line; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND } }
    fun letters(face: Face, size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = face.tf; this.color = color; textSize = size; letterSpacing = face.track; isFakeBoldText = face.fakeBold; textSkewX = face.lean; if (face.axes != null && Build.VERSION.SDK_INT >= 26) fontVariationSettings = face.axes }
    private fun lay(t: String, tp: TextPaint, w: Float, lines: Int, a: Layout.Alignment, mul: Float) = StaticLayout.Builder.obtain(t, 0, t.length, tp, max(1, w.toInt())).setAlignment(a).setIncludePad(false).setLineSpacing(0f, mul).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
        .setBreakStrategy(if (lines > 1) Layout.BREAK_STRATEGY_HIGH_QUALITY else Layout.BREAK_STRATEGY_SIMPLE).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE).apply { if (Build.VERSION.SDK_INT >= 28) setUseLineSpacingFromFallbacks(true) }.build()
    /** The biggest letters from [most] down to [least] with which [t] stands in [w] and [lines]. No word is cut in two unless it is wider than the card. */
    fun text(t: String, face: Face, most: Float, w: Float, lines: Int = 1, color: Int = m.ink, least: Float = most * .5f, high: Float = 1e6f, a: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL, tight: Float = 1f): Block {
        val mul = if (latin(t)) tight else max(tight, 1f); val tp = letters(face, most, color); var size = most; val words = if (flows(t)) emptyList() else t.split(' ', '\n')
        while (true) {
            tp.textSize = size; val end = size <= least + .5f
            if (end || words.all { tp.measureText(it) <= w }) { val l = lay(t, tp, w, lines, a, mul); if (end || (l.height <= high && (0 until l.lineCount).none { l.getEllipsisCount(it) > 0 })) return Block(l, size) }
            size = max(least, size * .94f)
        }
    }
    /** One line, cut with dots when it is too long. */
    fun line(t: String, face: Face, size: Float, x: Float, y: Float, w: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) { val tp = letters(face, size, color); tp.textAlign = align; c.drawText(TextUtils.ellipsize(t, tp, w, TextUtils.TruncateAt.END).toString(), x, y, tp) }
    fun wideOf(t: String, face: Face, size: Float) = letters(face, size, 0).measureText(t)
    val center = Layout.Alignment.ALIGN_CENTER

    inline fun turned(deg: Float, x: Float, y: Float, draw: () -> Unit) { val k = c.save(); c.rotate(deg, x, y); draw(); c.restoreToCount(k) }
    inline fun within(path: Path, draw: () -> Unit) { val k = c.save(); c.clipPath(path); draw(); c.restoreToCount(k) }
    fun box(l: Float, t: Float, r: Float, b: Float, round: Float = 0f) = Path().apply { if (round > 0) addRoundRect(RectF(l, t, r, b), round, round, Path.Direction.CW) else addRect(l, t, r, b, Path.Direction.CW) }
    fun disc(x: Float, y: Float, r: Float) = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
    fun shadow(path: Path, blur: Float = 40f, down: Float = 22f, a: Float = .34f, color: Int = Color.BLACK) { c.save(); c.translate(0f, down); c.drawPath(path, p(clear(color, a)).apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) }); c.restore() }
    fun down(y0: Float, y1: Float, vararg colors: Int) = LinearGradient(0f, y0, 0f, y1, colors, null, Shader.TileMode.CLAMP)
    fun across(x0: Float, y0: Float, x1: Float, y1: Float, vararg colors: Int) = LinearGradient(x0, y0, x1, y1, colors, null, Shader.TileMode.CLAMP)

    /** Cover [k] (they come round again), cut to fill [r]. [zoom] above 1 goes closer. */
    fun cover(k: Int, r: RectF, round: Float = 0f, zoom: Float = 1f, b: Bitmap = s.covers[k % s.covers.size], filter: android.graphics.ColorFilter? = null) {
        val z = max(r.width() / b.width, r.height() / b.height) * zoom; val mx = Matrix().apply { setScale(z, z); postTranslate(r.centerX() - b.width * z / 2, r.centerY() - b.height * z / 2) }
        val q = p(Color.BLACK).apply { shader = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(mx) }; colorFilter = filter }; c.drawRoundRect(r, round, round, q)
    }
    /** The picture of the whole: one cover, or four together when a playlist has that many. */
    fun front(r: RectF, round: Float = 0f) {
        if (!s.list || s.one || s.covers.size < 4) return cover(0, r, round)
        val w = r.width() / 2; val z = r.height() / 2; within(box(r.left, r.top, r.right, r.bottom, round)) { for (k in 0..3) cover(k, RectF(r.left + k % 2 * w, r.top + k / 2 * z, r.left + (k % 2 + 1) * w + .5f, r.top + (k / 2 + 1) * z + .5f)) }
    }
    /** A cover in two colours only. [dots] prints it like a newspaper. */
    fun duo(k: Int, dark: Int, bright: Int, dots: Int = 0, zoom: Float = 1f): Bitmap {
        val n = 300; val b = s.covers[k % s.covers.size]; val o = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val side = (min(b.width, b.height) / zoom).toInt(); val x = (b.width - side) / 2; val y = (b.height - side) / 2
        Canvas(o).drawBitmap(b, Rect(x, y, x + side, y + side), Rect(0, 0, n, n), Paint(Paint.FILTER_BITMAP_FLAG)); val px = IntArray(n * n); o.getPixels(px, 0, n, 0, 0, n, n)
        // The darkest and the brightest spot become the two colours, so a dull cover works too.
        val v = FloatArray(px.size) { light(px[it]).pow(.45f) }; val sorted = v.sortedArray(); val lo = sorted[px.size / 50]; val hi = max(lo + .08f, sorted[px.size * 49 / 50])
        for (i in v.indices) v[i] = ((v[i] - lo) / (hi - lo)).coerceIn(0f, 1f)
        if (dots == 0) for (i in px.indices) px[i] = mix(dark, bright, v[i])
        else for (yy in 0 until n) for (xx in 0 until n) {
            // A turned grid; the dot in each cell grows with the light.
            val u = (xx + yy) * .7071f / dots; val w = (xx - yy) * .7071f / dots + 1000; val fu = u - u.toInt() - .5f; val fw = w - w.toInt() - .5f
            val d = (cos(fu * 2 * PI.toFloat()) + cos(fw * 2 * PI.toFloat())) / 4 + .5f; px[yy * n + xx] = mix(dark, bright, ((v[yy * n + xx] - (1 - d)) * 5 + .5f).coerceIn(0f, 1f))
        }
        o.setPixels(px, 0, n, 0, 0, n, n); return o
    }
    /** A soft picture made of numbers: [at] gives the colour for a place, x 0..1 and y 0..h/w. */
    private fun small(n: Int, at: (Float, Float) -> Int): Bitmap { val hh = (n * h / CARD).toInt(); val px = IntArray(n * hh); for (y in 0 until hh) for (x in 0 until n) px[y * n + x] = at(x / (n - 1f), y / (n - 1f)); return Bitmap.createBitmap(px, n, hh, Bitmap.Config.ARGB_8888) }
    private fun whole(b: Bitmap) = c.drawBitmap(b, null, RectF(0f, 0f, CARD, h), Paint(Paint.FILTER_BITMAP_FLAG))

    fun ground(kind: Int) {
        c.drawColor(m.bg)
        // The second colour of a pattern stays near enough to the first that words on it read well.
        val two = safe(mix(m.bg, if (contrast(m.bg, m.bg2) > 1.18f) m.bg2 else m.pop, .62f), m.ink, 4.6f); val q = p(two)
        when (kind) {
            0 -> { val n = 120; val b = s.covers[0]; val hh = (n * h / CARD).toInt(); val o = Bitmap.createBitmap(n, hh, Bitmap.Config.ARGB_8888); val z = max(n / b.width.toFloat(), hh / b.height.toFloat()) * 1.15f
                Canvas(o).drawBitmap(b, Matrix().apply { setScale(z, z); postTranslate((n - b.width * z) / 2, (hh - b.height * z) / 2) }, Paint(Paint.FILTER_BITMAP_FLAG)); soften(o, 9); val px = IntArray(n * hh); o.getPixels(px, 0, n, 0, 0, n, hh)
                val v = FloatArray(3); for (i in px.indices) { Color.colorToHSV(px[i], v); v[1] = min(1f, v[1] * 1.25f); px[i] = safe(mix(Color.HSVToColor(v), m.bg, .3f), m.ink, 5f) }; o.setPixels(px, 0, n, 0, 0, n, hh); whole(o) }
            1 -> { fun rich(c: Int): Int { val v = FloatArray(3); Color.colorToHSV(c, v); if (m.dark) v[0] = deep(v[0]); return Color.HSVToColor(v) }; aura(listOf(m.bg, m.bg2, rich(mix(m.bg, m.pop, .75f)), rich(mix(m.bg2, m.pop, .4f)), m.bg)) }
            3 -> { // Checks that bend like a flag.
                val n = 9; val z = CARD / n; val rows = (h / z).toInt() + 3; fun at(x: Int, y: Int) = floatArrayOf(x * z + 26 * sin(y * .55f), y * z + 34 * sin(x * .62f + 1) - 40)
                val g = Path(); for (y in 0..rows) for (x in -1..n) if ((x + y) and 1 == 0) { val a = at(x, y); val b = at(x + 1, y); val d = at(x + 1, y + 1); val e = at(x, y + 1); g.moveTo(a[0], a[1]); g.lineTo(b[0], b[1]); g.lineTo(d[0], d[1]); g.lineTo(e[0], e[1]); g.close() }; c.drawPath(g, q) }
            4 -> { val cy = h * .46f; val g = Path(); for (k in 0 until 18) { val a = k * PI.toFloat() / 9; val b = a + PI.toFloat() / 18; g.moveTo(540f, cy); g.lineTo(540 + 1500 * cos(a), cy + 1500 * sin(a)); g.lineTo(540 + 1500 * cos(b), cy + 1500 * sin(b)); g.close() }; c.drawPath(g, q) }
            5 -> { // Wide bands that swing, as in the seventies.
                val tones = listOf(two, safe(mix(m.bg, m.pop, .5f), m.ink), safe(mix(m.bg, m.pop2, .45f), m.ink)); for (k in 0 until 3) for (part in 0..1) { val g = Path(); val o = -h * .12f + part * h * .62f + k * 86f; g.moveTo(-80f, o + 520); g.cubicTo(300f, o - 160, 560f, o + 980, CARD + 80, o + 120); c.drawPath(g, p(tones[k], 87f).apply { strokeCap = Paint.Cap.BUTT }) } }
            6 -> { val z = 54f; val g = Path(); var y = 0f; var row = 0; while (y < h + z) { var x = if (row % 2 == 0) 0f else z / 2; while (x < CARD + z) { val r = 4 + 17 * (abs(y / h - .5f) * 2).pow(1.4f); g.addCircle(x, y, r, Path.Direction.CW); x += z }; y += z / 2; row++ }; c.drawPath(g, q) }
        }
    }
    /** Colours that flow into one another. */
    fun aura(tones: List<Int>) {
        val r = Random(s.seed + 5); val hh = h / CARD; val at = tones.map { floatArrayOf(r.nextFloat(), r.nextFloat() * hh, .7f + r.nextFloat() * .7f) }; val low = tones.map { safe(it, m.ink) }
        whole(small(120) { x, y ->
            val u = x + .09f * sin(y * 5 + 1) + .05f * sin(y * 11); val v = y + .1f * sin(x * 4 + 2); var a = 0f; var rr = 0f; var g = 0f; var b = 0f
            for (k in at.indices) { val dx = u - at[k][0]; val dy = v - at[k][1]; val w = at[k][2] * exp(-(dx * dx + dy * dy) * 5.5f) + .0015f; a += w; rr += w * lin[Color.red(low[k])]; g += w * lin[Color.green(low[k])]; b += w * lin[Color.blue(low[k])] }
            Color.rgb(back(rr / a), back(g / a), back(b / a))
        })
    }
    /** Fine grain over everything, like print. It also hides steps in soft colours. */
    fun grain() {
        val n = 220; val r = Random(7); val px = IntArray(n * n) { val v = r.nextInt(-15, 16); if (v < 0) Color.argb(-v, 0, 0, 0) else Color.argb(v, 255, 255, 255) }
        c.drawRect(0f, 0f, CARD, h, Paint().apply { shader = BitmapShader(Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { setLocalMatrix(Matrix().apply { setScale(CARD / px(), CARD / px()) }) } })
    }
    private fun px() = max(540, px).toFloat()

    fun mark(x: Float, y: Float, size: Float, color: Int, turn: Float = 0f) { c.save(); c.translate(x, y); c.rotate(turn); c.scale(size / 100, size / 100); c.translate(-50f, -50f); c.drawPath(s.mark, p(color)); c.restore() }
    /** The swirl, SAM, and where to find this. [x] is the middle. */
    fun foot(color: Int = m.ink, y: Float = end, x: Float = CARD / 2) {
        val name = wide(112, .02f); val a = wideOf("SAM", name, 38f); val b = min(wideOf(link, mid, 32f), 720f); val w = 50 + 14 + a + 22 + b; val l = x - w / 2
        mark(l + 25, y, 50f, color); line("SAM", name, 38f, l + 64, y + 13.5f, 200f, color); line(link, mid, 32f, l + 86 + a, y + 12f, b + 2, clear(color, .82f))
    }
    /** The person's own words, on a strip of [back]. Returns nothing drawn when there are none. */
    fun tag(x: Float, y: Float, turn: Float, back: Int, face: Face = bold, most: Float = 50f, w: Float = 860f) {
        if (card.line.isBlank()) return; val b = text(card.line.trim(), face, most, w, 2, inkOn(back), least = 34f, a = center, tight = .98f); val ww = b.w + 64; val hh = b.h + 36
        turned(turn, x, y) { val q = box(x - ww / 2, y - hh / 2, x + ww / 2, y + hh / 2, 16f); shadow(q, 18f, 8f, .25f); c.drawPath(q, p(back)); b.draw(c, x - w / 2, y - b.h / 2) }
    }
    /** A strip of paper torn by hand: a rough white edge under the paper itself. */
    fun torn(l: Float, t: Float, r: Float, b: Float, paper: Int, seed: Int, rough: Float = 9f) {
        fun edge(out: Float, k: Int): Path { val q = Random(seed + k); val g = Path(); var first = true; fun at(x: Float, y: Float) { if (first) g.moveTo(x, y) else g.lineTo(x, y); first = false }; fun j() = (q.nextFloat() - .5f) * 2 * rough
            var x = l; while (x < r) { at(x, t - out + j()); x += 13 }; var y = t; while (y < b) { at(r + out + j(), y); y += 13 }; x = r; while (x > l) { at(x, b + out + j()); x -= 13 }; y = b; while (y > t) { at(l - out + j(), y); y -= 13 }; g.close(); return g }
        val white = edge(rough * .9f, 1); shadow(white, 16f, 8f, .3f); c.drawPath(white, p(mix(paper, Color.WHITE, .8f))); c.drawPath(edge(0f, 2), p(paper))
    }
    /** A strip of sticky tape. */
    fun tape(x: Float, y: Float, w: Float, turn: Float, color: Int, hh: Float = 52f) = turned(turn, x, y) {
        val g = Path(); val l = x - w / 2; val r = x + w / 2; val t = y - hh / 2; val n = 6; g.moveTo(l, t); g.lineTo(r, t); for (k in 0 until n) { g.lineTo(r - if (k % 2 == 0) 9 else 0, t + hh * (k + 1) / n) }; for (k in 0 until n) { g.lineTo(l + if (k % 2 == 0) 9 else 0, t + hh - hh * (k + 1) / n) }; g.close()
        c.drawPath(g, p(clear(color, .78f))); within(g) { var i = l; while (i < r + hh) { c.drawLine(i, t, i - hh * .6f, t + hh, p(clear(Color.WHITE, .3f), 9f)); i += 30 } }
    }
}
/** Three quick passes make a wide soft blur, on every Android. */
internal fun soften(b: Bitmap, r: Int) {
    val w = b.width; val h = b.height; val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h); val o = IntArray(w * h)
    fun pass(a: IntArray, z: IntArray, n: Int, lines: Int, step: Int, next: Int) { for (l in 0 until lines) { val base = l * next; var rr = 0; var g = 0; var bb = 0; val d = 2 * r + 1
        for (i in -r..r) { val v = a[base + i.coerceIn(0, n - 1) * step]; rr += v shr 16 and 255; g += v shr 8 and 255; bb += v and 255 }
        for (i in 0 until n) { z[base + i * step] = Color.rgb(rr / d, g / d, bb / d); val x = a[base + min(n - 1, i + r + 1) * step]; val y = a[base + max(0, i - r) * step]; rr += (x shr 16 and 255) - (y shr 16 and 255); g += (x shr 8 and 255) - (y shr 8 and 255); bb += (x and 255) - (y and 255) } } }
    repeat(3) { pass(px, o, w, h, 1, w); pass(o, px, h, w, w, 1) }; b.setPixels(px, 0, w, 0, 0, w, h)
}
/** A cover for music that has none: the swirl on two colours that belong to the name. */
internal fun bareCover(name: String, mark: Path): Bitmap {
    val n = 480; val o = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val c = Canvas(o); val hue = abs(name.hashCode() % 360).toFloat()
    c.drawRect(0f, 0f, n * 1f, n * 1f, Paint().apply { shader = LinearGradient(0f, 0f, n * 1f, n * 1f, hsl(hue, .75f, .58f), hsl(hue + 55, .8f, .4f), Shader.TileMode.CLAMP) })
    c.save(); c.translate(n * .16f, n * .16f); c.scale(n * .0068f, n * .0068f); c.drawPath(mark, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clear(Color.WHITE, .9f) }); c.restore(); return o
}
/** The black bars above and below an old video's picture go. */
internal fun trimmed(b: Bitmap): Bitmap {
    if (b.width * 3 != b.height * 4 && abs(b.width / b.height.toFloat() - 4 / 3f) > .02f) return b
    fun dim(y: Int) = (0 until 12).all { val v = b.getPixel(b.width * (2 * it + 1) / 24, y); Color.red(v) < 26 && Color.green(v) < 26 && Color.blue(v) < 26 }
    val cut = b.height / 8; if (!(dim(2) && dim(cut / 2) && dim(b.height - 3) && dim(b.height - cut / 2))) return b
    return Bitmap.createBitmap(b, 0, cut, b.width, b.height - 2 * cut)
}
/** [b] in one colour. */
internal fun tinted(color: Int) = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
