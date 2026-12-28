package `in`.imutechz.sam.music

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.icu.text.BreakIterator
import android.os.Build
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ---- 4. A computer from 1999
private fun Pen.pane(l: Float, t: Float, r: Float, b: Float, name: String, tone: Int, face: Int = 0xFFF1ECF4.toInt()): RectF {
    c.drawRect(l + 16, t + 16, r + 16, b + 16, p(clear(0xFF120A20.toInt(), .42f))); c.drawRect(l, t, r, b, p(INKED)); c.drawRect(l + 5, t + 5, r - 5, b - 5, p(Color.WHITE)); c.drawRect(l + 10, t + 10, r - 5, b - 5, p(0xFFA79FB4.toInt())); c.drawRect(l + 10, t + 10, r - 10, b - 10, p(face))
    val bar = 58f; c.drawRect(l + 16, t + 16, r - 16, t + 16 + bar, p(Color.BLACK).apply { shader = across(l, 0f, r, 0f, mix(tone, Color.BLACK, .4f), mix(tone, Color.BLACK, .12f)) }); line(name, mono, 31f, l + 34, t + 56, r - l - 220, Color.WHITE)
    for (k in 0..2) { val x = r - 16 - 8 - (3 - k) * 48f; val y = t + 24; key(x, y, x + 42, y + 42); val q = p(INKED, 5f); when (k) { 0 -> c.drawLine(x + 11, y + 31, x + 27, y + 31, q); 1 -> c.drawRect(x + 11, y + 11, x + 31, y + 30, q); else -> { c.drawLine(x + 12, y + 12, x + 30, y + 30, q); c.drawLine(x + 30, y + 12, x + 12, y + 30, q) } } }
    return RectF(l + 16, t + 16 + bar, r - 16, b - 16)
}
/** A raised key of that time. */
private fun Pen.key(l: Float, t: Float, r: Float, b: Float, face: Int = 0xFFE4DDEA.toInt()) { c.drawRect(l, t, r, b, p(INKED)); c.drawRect(l + 3, t + 3, r - 3, b - 3, p(0xFF9A91A8.toInt())); c.drawRect(l + 3, t + 3, r - 7, b - 7, p(Color.WHITE)); c.drawRect(l + 7, t + 7, r - 7, b - 7, p(face)) }
internal fun Pen.desktop() {
    val low = end - 66; val art = if (story) 720f else if (square) 470f else 600f; val x = 60f; val y = top + 6
    val a = pane(x, y, x + art + 32, y + art + 90 + 16, "now_playing.jpg", m.pop); front(RectF(a.left + 8, a.top + 8, a.right - 8, a.bottom - 8))
    // The player overlaps the picture and holds the names.
    val pw = if (story) 820f else if (square) 640f else 760f; val px = CARD - 60 - pw; val lines = if (square) 2 else 2; val t = text(s.title, bold, if (story) 84f else 66f, pw - 90, lines, INKED, least = 40f, high = if (square) 150f else 210f, tight = .95f)
    val by = text(s.by, mid, 40f, pw - 90, 1, mix(m.pop, Color.BLACK, .45f), least = 34f); val ph = 74 + 34 + t.h + 10 + by.h + 34 + 40 + 40 + 84 + 40; val py = min(low - ph - if (story) 190 else 0, y + art + if (story) -40 else if (square) -60 else -30)
    val q = pane(px, py, px + pw, py + ph, "sam.exe", m.pop2); var yy = q.top + 26; t.draw(c, q.left + 28, yy); yy += t.h + 8; by.draw(c, q.left + 28, yy); yy += by.h + 28
    c.drawRect(q.left + 28, yy, q.right - 28, yy + 38, p(INKED)); c.drawRect(q.left + 32, yy + 4, q.right - 28, yy + 38, p(Color.WHITE)); val cell = 26f; var k = q.left + 38; val to = q.left + (q.width()) * .64f; while (k < to) { c.drawRect(k, yy + 9, k + cell - 6, yy + 31, p(mix(m.pop, Color.BLACK, .08f))); k += cell }; yy += 62
    val kw = (q.width() - 56 - 36) / 4; for (i in 0..3) { val l = q.left + 28 + i * (kw + 12); key(l, yy, l + kw, yy + 80); val mx = l + kw / 2; val my = yy + 38; val o = p(INKED); fun tri(ax: Float, d: Float) = c.drawPath(Path().apply { moveTo(ax - d * 15, my - 19); lineTo(ax + d * 15, my); lineTo(ax - d * 15, my + 19); close() }, o)
        when (i) { 0 -> { tri(mx + 14, -1f); tri(mx - 14, -1f) }; 1 -> { c.drawRect(mx - 17, my - 19, mx - 5, my + 19, o); c.drawRect(mx + 5, my - 19, mx + 17, my + 19, o) }; 2 -> { tri(mx - 14, 1f); tri(mx + 14, 1f) }; else -> { c.save(); c.translate(mx, my); c.scale(19f, 19f); c.drawPath(heartPath, p(mix(m.pop, Color.BLACK, .05f))); c.restore() } } }
    // A small question nobody answers with yes; the person's own words when there are some.
    if (story) { val w = 640f; val l = 60f; val b = text(card.line.trim().ifEmpty { "Stop listening?" }, mono, 38f, w - 170, 2, INKED, least = 30f); val hh = 74 + 30 + b.h + 26 + 72 + 36; val tt = min(low - hh, py + ph - 26); val v = pane(l, tt, l + w, tt + hh, "alert", mix(m.pop, m.pop2, .5f))
        c.drawPath(Path().apply { moveTo(v.left + 62, v.top + 26); lineTo(v.left + 104, v.top + 100); lineTo(v.left + 20, v.top + 100); close() }, p(0xFFFFC928.toInt())); line("!", wide(60), 58f, v.left + 62, v.top + 92, 40f, INKED, Paint.Align.CENTER); b.draw(c, v.left + 128, v.top + 30)
        val by2 = v.bottom - 88; listOf("no", "NO", "never").forEachIndexed { i, n -> val z = v.left + 128 + i * 146; key(z, by2, z + 134, by2 + 66); line(n, mono, 32f, z + 66, by2 + 42, 120f, INKED, Paint.Align.CENTER) }
    } else tag(if (square) 820f else 840f, y + 130, 5f, m.pop, mono, 36f, if (square) 330f else 300f)
    val mx = px + pw - 120; val my = py + ph - if (story) 34 else 92; c.drawPath(Path().apply { moveTo(mx, my); lineTo(mx, my + 86); lineTo(mx + 20, my + 68); lineTo(mx + 34, my + 100); lineTo(mx + 52, my + 92); lineTo(mx + 38, my + 61); lineTo(mx + 64, my + 60); close() }.also { c.drawPath(it, p(Color.WHITE)) }, p(INKED, 6f))
    foot()
}
internal val heartPath = Path().apply { moveTo(0f, .9f); cubicTo(-1.5f, -.15f, -.95f, -1.05f, -.42f, -.95f); cubicTo(-.15f, -.9f, 0f, -.65f, 0f, -.5f); cubicTo(0f, -.65f, .15f, -.9f, .42f, -.95f); cubicTo(.95f, -1.05f, 1.5f, -.15f, 0f, .9f); close() }

// ---- 5. Liquid metal around the cover
/** Molten chrome: a ring that swells and thins, and drops beside it. Each place gets the light of a round surface, which mirrors a made-up sky. */
private fun Pen.metal(cx: Float, cy: Float, r: Float, thick: Float, drops: List<FloatArray>) {
    val n = 432; val hh = (n * h / CARD).toInt(); val f = FloatArray(n * hh); val z = CARD / n; val b = drops.map { floatArrayOf(it[0] / z, it[1] / z, (it[2] / z) * (it[2] / z)) }; val g = Random(s.seed + 3); val o = FloatArray(4) { g.nextFloat() * 6.3f }; val rr = r / z; val th = thick / z
    // The ring's width for each direction, worked out once.
    val wide = FloatArray(720) { val a = it * PI.toFloat() / 360; val v = 1 + .42f * sin(2 * a + o[0]) + .34f * sin(3 * a + o[1]) + .22f * sin(5 * a + o[2]); th * max(.3f, v) }; val sway = FloatArray(720) { val a = it * PI.toFloat() / 360; rr * (1 + .035f * sin(3 * a + o[3]) + .02f * sin(4 * a + o[0])) }
    for (y in 0 until hh) for (x in 0 until n) { var v = 0f; for (q in b) { val dx = x - q[0]; val dy = y - q[1]; v += q[2] / (dx * dx + dy * dy + 1f) }
        val dx = x - cx / z; val dy = y - cy / z; val d = sqrt(dx * dx + dy * dy); val turn = (atan2(dy, dx) / PI.toFloat() * 360 + 720) % 720; val k = turn.toInt(); val t = turn - k; val w = wide[k % 720] * (1 - t) + wide[(k + 1) % 720] * t; val e = d - (sway[k % 720] * (1 - t) + sway[(k + 1) % 720] * t); v += w * w / (e * e + .5f); f[y * n + x] = v }
    val white = Color.WHITE; val night = 0xFF0B0A14.toInt(); val sky = listOf(0xFF8E86C9.toInt(), mix(white, m.pop, .22f), mix(0xFFB9C4E8.toInt(), m.pop2, .3f), mix(0xFF2A2748.toInt(), m.pop, .25f), night, white, 0xFFDDE8FF.toInt(), mix(0xFF7F95D8.toInt(), m.pop, .35f), mix(0xFF2B2F5E.toInt(), m.pop2, .15f), mix(white, m.pop2, .15f)); val stop = floatArrayOf(-1f, -.78f, -.5f, -.2f, -.03f, .07f, .28f, .55f, .8f, 1f); val last = stop.size - 1
    val px = IntArray(n * hh); for (y in 1 until hh - 1) for (x in 1 until n - 1) {
        val v = f[y * n + x]; if (v < .9f) continue; val gx = f[y * n + x - 1] - f[y * n + x + 1]; val gy = f[(y - 1) * n + x] - f[(y + 1) * n + x]; val q = sqrt(gx * gx + gy * gy) + 1e-6f
        val flat = min(1f, 1 / max(1f, v)); val side = sqrt(flat); val nz = sqrt(1 - flat); val nx = gx / q * side; val ny = gy / q * side
        // What the surface mirrors: up is sky, down is ground, and the line between them bends.
        val e = (-2 * nz * ny * .8f - .45f * nz * nx + .16f * sin(4 * nx + 2.4f * ny + x * .013f) + .1f * sin(y * .021f + 3 * nx)).coerceIn(-1f, 1f); var k = 1; while (k < last && stop[k] < e) k++; val col = mix(sky[k - 1], sky[k], ((e - stop[k - 1]) / (stop[k] - stop[k - 1])).coerceIn(0f, 1f))
        val glint = max(0f, -.42f * nx - .58f * ny + .7f * nz).let { i -> val j = i * i; val l = j * j; l * l * l * l }; val rim = 1 - ((v - 1) / .16f).coerceIn(0f, 1f); px[y * n + x] = clear(mix(mix(col, night, .55f * rim), white, glint), ((v - .9f) / .12f).coerceIn(0f, 1f))
    }
    c.drawBitmap(Bitmap.createBitmap(px, n, hh, Bitmap.Config.ARGB_8888), null, RectF(0f, 0f, CARD, h), Paint(Paint.FILTER_BITMAP_FLAG))
}
private fun Pen.glitter(x: Float, y: Float, r: Float, color: Int = Color.WHITE) { val g = Path().apply { moveTo(x, y - r); quadTo(x + r * .1f, y - r * .1f, x + r * .72f, y); quadTo(x + r * .1f, y + r * .1f, x, y + r); quadTo(x - r * .1f, y + r * .1f, x - r * .72f, y); quadTo(x - r * .1f, y - r * .1f, x, y - r); close() }; c.drawPath(g, p(color)) }
internal fun Pen.chrome() {
    val low = end - 66; val r = if (story) 350f else if (square) 226f else 290f; val x = 540f; val y = top + r + if (story) 120 else 62; val drops = listOf(floatArrayOf(x - r * 1.3f, y + r * .98f, r * .1f), floatArrayOf(x - r * 1.16f, y + r * 1.16f, r * .045f), floatArrayOf(x + r * 1.3f, y - r * .92f, r * .12f), floatArrayOf(x + r * 1.38f, y + r * .78f, r * .06f), floatArrayOf(x - r * 1.36f, y - r * .76f, r * .055f))
    metal(x, y, r * 1f, r * .15f, drops); val q = disc(x, y, r * .86f); shadow(q, 34f, 10f, .6f); within(q) { front(RectF(x - r * .86f, y - r * .86f, x + r * .86f, y + r * .86f)) }; c.drawCircle(x, y, r * .86f, p(clear(Color.WHITE, .55f), 5f))
    glitter(x + r * .78f, y - r * .86f, r * .26f); glitter(x - r * .98f, y + r * .62f, r * .17f); glitter(x - r * .72f, y - r * 1.02f, r * .1f, clear(Color.WHITE, .9f))
    val t = y + r + if (story) 150 else if (square) 70 else 88; val abc = latin(s.title); val room = low - t - (if (card.line.isBlank()) 0f else if (story) 130f else 84f); names(t, room, if (story) 124f else if (square) 78f else 96f, center, 60f, 960f, if (square) 2 else 3, if (abc) wide(128, -.02f) else bold)
    if (card.line.isNotBlank()) { val b = text(card.line.trim(), script, if (story) 66f else 48f, 860f, 2, m.ink, least = 36f, a = center); b.draw(c, 110f, low - b.h - 4) }; foot()
}

// ---- 6. A page out of a scrapbook, the title in letters cut from magazines
private fun parts(t: String): List<String> { if (Build.VERSION.SDK_INT < 24) return t.map { it.toString() }; val i = BreakIterator.getCharacterInstance(); i.setText(t); val o = ArrayList<String>(); var a = i.first(); var b = i.next(); while (b != BreakIterator.DONE) { o += t.substring(a, b); a = b; b = i.next() }; return o }
/** Cuts [t] into tiles and lays them in lines around [cx]. Short names go letter by letter, long ones word by word. */
private fun Pen.ransom(t: String, cx: Float, y: Float, w: Float, room: Float, most: Float): Float {
    val g = Random(s.seed + 9); val words = t.trim().split(Regex("\\s+")).take(14); val abc = latin(t); val single = parts(t).size <= 26 && abc
    class Tile(val t: String, val f: Face, val paper: Int, val ink: Int, val turn: Float, val grow: Float)
    val papers = listOf(Color.WHITE, INKED, m.pop, 0xFFF3E6C2.toInt(), m.pop2, Color.WHITE, 0xFFE9E2D6.toInt()); val fonts = if (abc) listOf(wide(25), serif, wide(120), mono, bold, wide(60)) else listOf(bold, serif); var last = -1
    val tiles = words.map { word -> (if (single) parts(word) else listOf(word)).map { q -> var k = g.nextInt(papers.size); if (k == last) k = (k + 1) % papers.size; last = k; Tile(if (abc && g.nextFloat() < .82f) up(q) else q, fonts[g.nextInt(fonts.size)], papers[k], inkOn(papers[k]), (g.nextFloat() - .5f) * if (single) 15 else 6, .9f + g.nextFloat() * .22f) } }
    var size = most; var rows = listOf<List<List<Tile>>>(); val pad = .17f; fun wOf(x: Tile) = wideOf(x.t, x.f, size * x.grow) + size * pad * 2
    fun wordW(x: List<Tile>) = x.sumOf { (wOf(it) - size * .02f).toDouble() }.toFloat()
    val high = 1.3f
    while (true) { val o = ArrayList<List<List<Tile>>>(); var now = ArrayList<List<Tile>>(); var ww = 0f; for (x in tiles) { val a = wordW(x); if (now.isNotEmpty() && ww + a + size * .3f > w) { o += now; now = ArrayList(); ww = 0f }; now += x; ww += a + size * .3f }; o += now; rows = o; if (size < 34 || (o.size * size * high <= room && tiles.all { wordW(it) <= w })) break; size *= .94f }
    var yy = y + size * high / 2
    for (row in rows) { var x = cx - (row.sumOf { wordW(it).toDouble() }.toFloat() + (row.size - 1) * size * .3f) / 2; for (word in row) { for (q in word) { val a = wOf(q); val mx = x + a / 2; val my = yy + (g.nextFloat() - .5f) * size * .12f; val hh = size * .6f
        turned(q.turn, mx, my) { fun j() = (g.nextFloat() - .5f) * size * .1f
            val z = Path().apply { moveTo(mx - a / 2 + j(), my - hh + j()); lineTo(mx + a / 2 + j(), my - hh + j()); lineTo(mx + a / 2 + j(), my + hh + j()); lineTo(mx - a / 2 + j(), my + hh + j()); close() }; shadow(z, 8f, 5f, .4f); c.drawPath(z, p(q.paper))
            line(q.t, q.f, size * q.grow, mx, my + size * .35f, 2000f, q.ink, Paint.Align.CENTER) }; x += a - size * .02f }; x += size * .3f }; yy += size * high }
    return yy - size * high / 2
}
internal fun Pen.scrap() {
    val low = end - 70; val sheet = mix(PAPER, Color.WHITE, .3f)
    // A sheet of squared paper, torn on one side, on the ground of the card.
    turned(-2f, 540f, h / 2) { val l = 46f; val t = top - if (story) 40 else 26; val r = CARD - 46; val b = low + 14; torn(l, t, r, b, sheet, s.seed, 6f); within(box(l + 6, t + 6, r - 6, b - 6)) { val q = p(clear(0xFF7EA3C9.toInt(), .34f), 2f); var x = l + 40; while (x < r) { c.drawLine(x, t, x, b, q); x += 46 }; var y = t + 40; while (y < b) { c.drawLine(l, y, r, y, q); y += 46 }; c.drawLine(l + 124, t, l + 124, b, p(clear(0xFFE2566B.toInt(), .5f), 3f)) } }
    val art = if (story) 640f else if (square) 450f else 520f; val x = if (square) 336f else 560f; val y = top + art / 2 + if (story) 78 else 44
    // Something under the photo, so it lies on a heap and not on a table.
    turned(9f, x + 40, y + 30) { torn(x - art * .5f, y - art * .42f, x + art * .62f, y + art * .62f, m.pop, s.seed + 20) }
    turned(-4f, x, y) { val f = art * .055f; val q = box(x - art / 2 - f, y - art / 2 - f, x + art / 2 + f, y + art / 2 + art * .2f, 6f); shadow(q, 26f, 14f, .4f); c.drawPath(q, p(0xFFFDFCF8.toInt())); front(RectF(x - art / 2, y - art / 2, x + art / 2, y + art / 2)); line(s.by, hand, art * .085f, x, y + art / 2 + art * .125f, art, INKED, Paint.Align.CENTER) }
    tape(x + 10, y - art / 2 - art * .05f, art * .42f, -9f, m.pop2)
    if (square) { val e = ransom(s.title, 806f, top + 96, 440f, 440f, 132f); if (card.line.isNotBlank()) note(806f, max(e + 30, y + art / 2 - 40), 400f, 200f) else doodles(806f, max(e + 70, y + art / 2 + 40)) }
    else { val t = y + art / 2 + art * .2f + if (story) 46 else 24; val more = card.line.isNotBlank(); val e = ransom(s.title, 540f, t, 860f, low - t - (if (more) 130f else 40f) - if (story) 40 else 0, if (story) 150f else 104f); if (more) note(540f, e + 12, 800f, low - e - 24) else if (story && low - e > 130) doodles(540f, (e + low) / 2) }
    foot()
}
private fun Pen.note(x: Float, y: Float, w: Float, room: Float) { if (card.line.isBlank()) return; val b = text(card.line.trim(), hand, 62f, w, 3, 0xFF24408F.toInt(), least = 32f, high = room, a = center); turned(-2f, x, y) { b.draw(c, x - w / 2, y) } }
private fun Pen.doodles(x: Float, y: Float) {
    val q = p(0xFF24408F.toInt(), 7f); val g = Path().apply { moveTo(x - 190, y); for (k in 0 until 8) { val a = x - 190 + k * 34; quadTo(a + 8.5f, y - 26, a + 17, y); quadTo(a + 25.5f, y + 26, a + 34, y) } }; c.drawPath(g, q)
    c.save(); c.translate(x + 150, y); c.rotate(12f); c.scale(38f, 38f); c.drawPath(heartPath, p(mix(m.pop, Color.WHITE, .05f), .2f)); c.restore()
}

// ---- 7. The bill for tonight's feelings
internal fun Pen.receipt() {
    val low = end - 74; val w = if (square) 700f else if (story) 856f else 800f; val l = 540 - w / 2; val r = l + w; val pad = 52f; val il = l + pad; val ir = r - pad; val iw = ir - il; val t = top + if (story) 10 else 0
    val say = card.line.trim().takeIf { it.isNotEmpty() }?.let { text("“$it”", mono, 34f, iw, 2, INKED, least = 28f, a = center) }
    val head = text(up(s.title), if (latin(s.title)) wide(if (s.title.length < 14) 100 else 60) else bold, if (story) 112f else 76f, iw, if (square) 1 else 2, INKED, least = if (square) 40f else 46f, a = center, tight = .92f)
    val few = !s.list || s.songs.size < 8; val row = if (story) (if (few) 76f else 60f) else if (square) 47f else if (few) 58f else 50f; val fs = row * .62f
    val top2 = 42f + 54 + 18 + head.h + 14 + 46 + 26; val under = 26f + 70 + (if (say == null) 0f else say.h + 22) + 26 + (if (square) 84f else 124f) + 44 + 40; val most = max(1, ((low - t - top2 - under) / row).toInt())
    val rows: List<Triple<String, String, String>> = if (s.list) { val n = if (s.songs.size <= most) s.songs.size else most - 1; s.songs.take(n).mapIndexed { i, x -> Triple((i + 1).toString().padStart(2, '0'), x.title, if (x.secs > 0) mins(x.secs) else "") } + if (s.songs.size > n) listOf(Triple("..", "and ${s.songs.size - n} more", "")) else emptyList() }
        else listOf(Triple("1", s.songs.firstOrNull()?.title ?: s.title, if (s.secs > 0) mins(s.secs) else ""), Triple("1", "Goosebumps", "FREE"), Triple("99", "Replays", "FREE"), Triple("0", "Skips", "0.00"), Triple("1", "Main character mood", "YES"), Triple("2", "Tears, happy ones", "FREE")).take(max(3, most))
    val b = min(low, t + top2 + rows.size * row + under); val dy = (low - b) / 2 * if (story) .8f else 1f
    turned(if (square) -1.2f else -2.2f, 540f, h / 2) { c.save(); c.translate(0f, dy)
        val g = Path().apply { moveTo(l, t); var x = l; while (x < r - 1) { lineTo(x + 12.5f, t + 14); lineTo(x + 25, t); x += 25 }; lineTo(r, b); x = r; while (x > l + 1) { lineTo(x - 12.5f, b - 14); lineTo(x - 25, b); x -= 25 }; close() }
        shadow(g, 44f, 26f, .42f); c.drawPath(g, p(0xFFFCFAF4.toInt())); within(g) { // Folds in the paper.
            for ((y, a) in listOf(.31f to .09f, .67f to .07f)) { val v = t + (b - t) * y; c.drawRect(l, v, r, v + 90, p(Color.BLACK).apply { shader = down(v, v + 90, clear(Color.BLACK, a), clear(Color.BLACK, 0f)) }); c.drawRect(l, v - 40, r, v, p(Color.BLACK).apply { shader = down(v - 40, v, clear(Color.WHITE, 0f), clear(Color.WHITE, .8f)) }) }; c.drawRect(l, t, r, b, p(Color.BLACK).apply { shader = across(l, t, r, b, clear(Color.BLACK, 0f), clear(Color.BLACK, .05f)) }) }
        fun dash(y: Float) { var x = il; while (x < ir) { c.drawRect(x, y, min(ir, x + 15), y + 4, p(INKED)); x += 25 } }
        var y = t + 42; val nm = wide(120, .03f); val nw = wideOf("SAM", nm, 40f); mark(540 - nw / 2 - 12, y + 26, 54f, INKED); line("SAM", nm, 40f, 540 - nw / 2 + 26, y + 40, 200f, INKED); y += 72
        head.draw(c, il, y); y += head.h + 14; line(s.by, mono, 32f, 540f, y + 32, iw, INKED, Paint.Align.CENTER); y += 46; dash(y + 8); y += 26
        for ((a, x, z) in rows) { val zw = if (z.isEmpty()) 0f else wideOf(z, mono, fs) + 20; line(a, mono, fs, il, y + row * .7f, 90f, INKED); line(x, if (latin(x)) mono else mid, fs, il + fs * 2.1f, y + row * .7f, iw - fs * 2.1f - zw, INKED); if (z.isNotEmpty()) line(z, mono, fs, ir, y + row * .7f, 300f, INKED, Paint.Align.RIGHT); y += row }
        dash(y + 10); y += 26; line("TOTAL", wide(100), 50f, il, y + 52, 300f, INKED); line(if (s.list) (if (s.secs > 0) hours(s.secs) else "${s.songs.size} songs") else if (s.secs > 0) mins(s.secs) else "1 song", wide(100), 50f, ir, y + 52, iw - 240, INKED, Paint.Align.RIGHT); y += 70
        say?.let { y += 10; it.draw(c, il, y); y += it.h + 12 }; y += 26; val bar = if (square) 84f else 124f; val q = Random(s.seed); var x = il + 30; while (x < ir - 40) { val a = 3f + q.nextInt(4) * 3.4f; c.drawRect(x, y, x + a, y + bar, p(INKED)); x += a + 4 + q.nextInt(3) * 3.4f }; y += bar
        line("THANK YOU FOR LISTENING", mono, 25f, 540f, y + 38, iw, INKED, Paint.Align.CENTER); c.restore() }
    foot()
}

// ---- 8. Four pictures from the booth
internal fun Pen.booth() {
    val low = end - 70; val n = if (story) 4 else 3; val gap = if (story) 24f else 18f; val foot = if (story) 96f else 66f; val high = low - top - if (story) 10 else 0; val side = (high - foot - gap * n - gap) / n; val w = side + gap * 2; val x = if (story) 268f else if (square) 220f else 250f; val y = top + 4
    val film = if (m.dark) 0xFFFBF8F1.toInt() else 0xFF17141B.toInt(); val dark = mix(m.pop, Color.BLACK, .72f); val lit = mix(m.pop, Color.WHITE, .55f); val dark2 = mix(m.pop2, Color.BLACK, .75f); val lit2 = mix(m.pop2, Color.WHITE, .62f)
    val many = s.covers.size > 1; fun print(k: Int, z: RectF) = when (if (many && k % 2 == 0) 0 else k % 4) { 0 -> cover(k, z, 6f); 1 -> cover(k, z, 6f, b = duo(k, dark, lit)); 2 -> cover(k, z, 6f, b = duo(k, dark2, lit2, 6, 1.7f)); else -> { c.save(); c.scale(-1f, 1f, z.centerX(), 0f); cover(k, z, 6f, zoom = 1.35f); c.restore(); c.drawRoundRect(z, 6f, 6f, p(Color.BLACK).apply { shader = across(z.left, z.top, z.right, z.bottom, clear(m.pop, .55f), clear(m.pop2, .45f)) }) } }
    fun strip(x: Float, y: Float, first: Int) {
        val l = x - w / 2; val q = box(l, y, l + w, y + high, 10f); shadow(q, 40f, 22f, .45f); c.drawPath(q, p(film))
        for (k in 0 until n) print(k + first, RectF(l + gap, y + gap + k * (side + gap), l + gap + side, y + gap + k * (side + gap) + side))
        line(if (s.list) "${s.songs.size} songs" else "x o x o", hand, foot * .5f, x, y + high - foot * .36f, w - 30, inkOn(film), Paint.Align.CENTER)
    }
    // The name runs down the other side in tall narrow letters.
    val tx = x + w / 2 + if (story) 74 else 70; val tw = CARD - 56 - tx; val abc = latin(s.title); val t = text(if (abc) up(s.title) else s.title, if (abc) wide(25) else bold, if (story) 230f else 190f, tw, if (story) 7 else 5, least = if (abc) 62f else 50f, high = high * if (card.line.isBlank()) .68f else .52f, tight = .84f)
    val by = text(s.by, mid, 46f, tw, 3, m.loud, least = 34f); var yy = low - by.h - 14; val ty = yy - t.h - 26; val say = if (card.line.isBlank()) null else text(card.line.trim(), script, if (story) 72f else 56f, tw, 4, m.ink, least = 38f, high = ty - 80 - top)
    // The second strip hangs behind, out of the upper edge, down to where the words begin.
    val sx = CARD - w / 2 - if (story) 74 else 60; val sy = ty - 120 - high - if (say == null) 0f else say.h + 30; if (sy + high > 120) turned(5f, sx, sy + high) { strip(sx, sy, 2) }
    turned(-3.4f, x, y + high / 2) { strip(x, y, 0) }
    by.draw(c, tx, yy); yy = ty; t.draw(c, tx, yy); c.drawRect(tx, yy - 38, tx + 96, yy - 26, p(m.loud))
    say?.draw(c, tx, yy - 62 - say.h); foot()
}
