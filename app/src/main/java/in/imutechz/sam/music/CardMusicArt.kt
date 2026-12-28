package `in`.imutechz.sam.music

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.text.Layout
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ---- 1. A record in coloured wax, with splashes; the cover is its label
private fun Pen.record(x: Float, y: Float, r: Float, label: Float) {
    val q = disc(x, y, r); shadow(q, 60f, 34f, .5f); val wax = m.pop
    c.drawPath(q, p(wax).apply { shader = RadialGradient(x, y, r, intArrayOf(mix(wax, Color.BLACK, .35f), wax, mix(wax, Color.BLACK, .18f)), floatArrayOf(.4f, .75f, 1f), Shader.TileMode.CLAMP) })
    within(q) {
        val g = Random(s.seed + 1); val tones = intArrayOf(m.pop2, if (m.dark) Color.WHITE else m.bg2, mix(wax, Color.BLACK, .55f))
        // Splashes run outwards, thin near the label and heavy at the rim.
        for (k in 0 until 150) { val a = g.nextFloat() * 360; val from = r * (.46f + .5f * sqrt(g.nextFloat())); val long = r * (.02f + .13f * g.nextFloat() * from / r); val thick = r * (.004f + .017f * g.nextFloat()); turned(a, x, y) { c.drawOval(x + from, y - thick, x + from + long, y + thick, p(clear(tones[k % 3], .8f))) } }
        for (k in 0 until 46) { val rr = r * (.47f + k * .0112f); if (k % 13 == 12) c.drawCircle(x, y, rr, p(clear(Color.BLACK, .32f), 5f)) else { c.drawCircle(x, y, rr, p(clear(Color.BLACK, .1f + .08f * g.nextFloat()), 2.2f)); c.drawCircle(x, y, rr + 2.4f, p(clear(Color.WHITE, .07f), 1.4f)) } }
        val w = Color.WHITE; val n = clear(w, 0f); c.drawCircle(x, y, r, p(w).apply { shader = SweepGradient(x, y, intArrayOf(n, clear(w, .05f), clear(w, .5f), clear(w, .05f), n, n, clear(w, .04f), clear(w, .34f), clear(w, .04f), n, n), floatArrayOf(0f, .06f, .115f, .17f, .23f, .5f, .56f, .615f, .67f, .73f, 1f)) })
    }
    c.drawCircle(x, y, r - 3, p(clear(Color.WHITE, .3f), 4f)); val l = r * label; val b = disc(x, y, l); shadow(b, 14f, 3f, .5f); c.save(); c.clipPath(b); front(RectF(x - l, y - l, x + l, y + l)); c.restore()
    c.drawCircle(x, y, l, p(clear(Color.BLACK, .3f), 3f)); c.drawCircle(x, y, r * .037f, p(m.bg)); c.drawCircle(x, y, r * .037f, p(clear(Color.BLACK, .4f), 3f))
}
internal fun Pen.names(y: Float, room: Float, most: Float, a: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL, x: Float = 72f, w: Float = 936f, lines: Int = 2, face: Face = bold): Float {
    val by = 46f; val t = text(s.title, face, most, w, lines, least = most * .5f, high = room - by * 1.5f, a = a, tight = .94f); t.draw(c, x, y); val yy = y + t.h + 14
    val b = text(s.by, mid, by, w, 1, m.loud, least = by * .86f, a = a); b.draw(c, x, yy); return yy + b.h
}
internal fun Pen.vinyl() {
    val foot = end - 62
    if (square) {
        // The sleeve lies beside its record.
        val z = 560f; val t = 74f; record(72 + z + 92, t + z / 2, z * .47f, .4f); val q = box(72f, t, 72 + z, t + z, 8f); shadow(q, 34f, 16f, .5f); front(RectF(72f, t, 72 + z, t + z), 8f)
        c.drawRect(72 + z - 16, t, 72 + z, t + z, p(Color.BLACK).apply { shader = across(72 + z - 16, 0f, 72 + z, 0f, clear(Color.BLACK, 0f), clear(Color.BLACK, .3f)) }); names(t + z + 40, foot - (t + z + 40), 98f)
        tag(850f, t + z - 6, 4f, m.pop2)
    } else {
        val r = if (story) 556f else 412f; val x = if (story) 596f else 624f; val y = top + r - if (story) 10 else 8; record(x, y, r, .43f); arm(x, y, r)
        val t = y + r + if (story) 66 else 40; names(t, foot - t, if (story) 128f else 104f); tag(if (story) 330f else 300f, top + 78, -7f, m.pop2, most = if (story) 50f else 42f, w = if (story) 500f else 420f)
    }
    foot()
}
/** The arm of the player, coming in from the upper corner. */
private fun Pen.arm(x: Float, y: Float, r: Float) {
    val ax = 992f; val ay = y - r + 118; val bx = x + r * .5f; val by = y + r * .56f; val g = Path().apply { moveTo(ax, ay); lineTo(ax - 6, y + r * .16f); quadTo(ax - 8, y + r * .3f, bx + 22, by - 40) }
    shadow(Path().apply { addPath(g) }.let { val o = Path(); p(0, 20f).getFillPath(it, o); o }, 16f, 20f, .45f)
    c.drawPath(g, p(0xFF8D8A93.toInt(), 22f)); c.drawPath(g, p(0xFFE9E7EC.toInt(), 13f)); c.drawPath(g, p(Color.WHITE, 4f))
    turned(38f, bx, by) { val q = box(bx - 27, by - 60, bx + 27, by + 42, 10f); shadow(q, 12f, 12f, .4f); c.drawPath(q, p(0xFF24212A.toInt())); c.drawRect(bx - 27, by - 12, bx + 27, by - 4, p(m.pop2)); c.drawRect(bx - 9, by - 96, bx + 9, by - 58, p(0xFFB9B6BF.toInt())) }
    val b = disc(ax, ay, 66f); shadow(b, 20f, 14f, .45f); c.drawPath(b, p(Color.BLACK).apply { shader = down(ay - 66, ay + 66, 0xFFF6F4F8.toInt(), 0xFF9D99A5.toInt()) }); c.drawCircle(ax, ay, 40f, p(Color.BLACK).apply { shader = down(ay - 40, ay + 40, 0xFF8D8A93.toInt(), 0xFFEDEBF0.toInt()) }); c.drawCircle(ax, ay, 13f, p(0xFF2A2730.toInt()))
}

// ---- 2. The title as big as it goes: every line is made just as wide as the card
internal fun Pen.loud() {
    val t = up(s.title).trim().ifEmpty { "SAM" }; val abc = latin(t); val words = t.split(Regex("\\s+")).take(12); val w = 952f; val x = 64f; val low = end - 70
    val room = (low - top) * if (story) .6f else if (square) .52f else .56f
    fun rows(n: Int): List<String> { val all = words.sumOf { it.length + 1 }; val o = ArrayList<String>(); var k = 0; for (r in 0 until n) { var l = words[k++]; val goal = (all - o.sumOf { it.length + 1 }) / (n - r).toFloat(); while (k < words.size && words.size - k > n - r - 1 && (r == n - 1 || abs(l.length + words[k].length + 2 - goal) <= abs(l.length + 1 - goal))) l += " " + words[k++]; o += l }; return o }
    fun sized(l: String, wd: Int) = w / wideOf(l, if (abc) wide(wd) else bold, 100f) * 100
    val tall = if (abc) .7f else 1.12f; val gap = if (abc) 22f else 6f
    val best = (1..min(6, words.size)).map { rows(it) }.minBy { r -> val high = r.sumOf { (sized(it, 60) * tall + gap).toDouble() }; abs(ln(high / room)) + if (r.size == 1 && words.size > 1) .2 else .0 }
    // Of all widths the letters have, the one that comes nearest to the height each line should get.
    class Row(val t: String, val f: Face, val size: Float)
    val goal = room / best.size; val made = best.map { l -> if (!abc) Row(l, bold, min(sized(l, 0), 330f)) else { val wd = (25..151 step 14).minBy { abs(sized(l, it) * tall + gap - goal) }; Row(l, wide(wd), sized(l, wd)) } }
    val high = made.sumOf { (it.size * tall + gap).toDouble() }.toFloat(); val pull = (room / high).coerceIn(.3f, if (abc) 1.55f else 1f)
    var y = top; val ink = m.ink
    for (r in made) { val z = r.size * tall * pull; val tp = letters(r.f, r.size, ink); c.save(); c.translate(x - r.size * .02f, y + z - if (abc) 0f else r.size * .3f * pull); c.scale(if (abc) 1f else min(1f, pull * 1.0f), pull); c.drawText(r.t, 0f, 0f, tp); c.restore(); y += z + gap }
    // The cover, printed in two colours, leans at the lower right.
    val side = min(low - y - 30, if (story) 560f else 420f).coerceIn(220f, 560f); val cx = CARD - 74 - side / 2; val cy = low - side / 2 - 8
    turned(5f, cx, cy) { val q = box(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2); c.save(); c.translate(-20f, 20f); c.drawPath(q, p(m.pop)); c.restore(); val dark = if (m.dark) m.bg else mix(m.pop, Color.BLACK, .62f); val lit = if (m.dark) mix(m.pop, Color.WHITE, .35f) else mix(m.bg, Color.WHITE, .5f); cover(0, RectF(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2), b = duo(0, dark, lit, 7)) }
    val free = cx - side / 2 - x - 56; val by = text(up(s.by), if (abc) wide(100) else bold, 58f, free, 4, m.loud, least = 26f, high = side * .62f, tight = .95f); by.draw(c, x, low - by.h - 6)
    c.drawRect(x, low - by.h - 40, x + min(free, 150f), low - by.h - 28, p(m.loud))
    if (card.line.isNotBlank()) tag(x + free / 2 + 10, low - by.h - 130, -4f, m.pop2, mid, 40f, free - 30)
    foot()
}

// ---- 3. A mixtape in front of its case
internal fun Pen.tape() {
    val low = end - 70; val room = low - top; val w = if (story) 930f else if (square) 760f else 840f; val z = w * .62f; val art = if (story) 800f else if (square) 560f else 690f
    val ax = if (square) 660f else 560f; val ay = top + art / 2 + 6
    turned(if (square) 6f else 4f, ax, ay) { val q = box(ax - art / 2, ay - art / 2, ax + art / 2, ay + art / 2, 14f); shadow(q, 40f, 22f, .4f); front(RectF(ax - art / 2, ay - art / 2, ax + art / 2, ay + art / 2), 14f); c.drawPath(q, p(clear(Color.WHITE, .35f), 5f)) }
    val cx = if (square) 440f else 520f; val cy = if (square) low - z / 2 - 10 else ay + art / 2 + z * .16f; turned(-6f, cx, cy) { cassette(cx - w / 2, cy - z / 2, w, z) }
    if (!square) {
        val y = cy + z / 2 + if (story) 76 else 30; val left = low - y; if (story) {
            val rows = if (s.list) s.songs.take(4).joinToString("  /  ") { it.title } + if (s.songs.size > 4) "  /  + ${s.songs.size - 4} more" else "" else s.by
            val t = text(rows, if (s.list) mid else bold, if (s.list) 40f else 62f, 900f, 3, least = 32f, high = left - if (card.line.isBlank()) 0f else 120f, a = center); t.draw(c, 90f, y); tag(540f, min(low - 40, y + t.h + 66), 2f, m.pop)
        } else if (card.line.isNotBlank()) tag(800f, top + 60, 5f, m.pop, most = 40f, w = 440f)
    } else if (card.line.isNotBlank()) tag(250f, top + 90, -5f, m.pop, most = 38f, w = 330f)
    foot()
}
private fun Pen.cassette(l: Float, t: Float, w: Float, z: Float) {
    val u = w / 900; val r = l + w; val b = t + z; val body = box(l, t, r, b, 34 * u); val shell = m.pop; shadow(body, 46f, 30f, .5f)
    c.drawPath(body, p(Color.BLACK).apply { shader = down(t, b, mix(shell, Color.WHITE, .18f), shell, mix(shell, Color.BLACK, .22f)) }); c.drawPath(box(l + 6 * u, t + 6 * u, r - 6 * u, b - 6 * u, 29 * u), p(clear(Color.WHITE, .4f), 3 * u))
    for ((x, y) in listOf(l + 32 * u to t + 32 * u, r - 32 * u to t + 32 * u, l + 32 * u to b - 32 * u, r - 32 * u to b - 32 * u)) { c.drawCircle(x, y, 13 * u, p(mix(shell, Color.BLACK, .45f))); turned(40f, x, y) { c.drawRect(x - 9 * u, y - 2 * u, x + 9 * u, y + 2 * u, p(mix(shell, Color.WHITE, .5f))); c.drawRect(x - 2 * u, y - 9 * u, x + 2 * u, y + 9 * u, p(mix(shell, Color.WHITE, .5f))) } }
    val ll = l + 58 * u; val lr = r - 58 * u; val lt = t + 42 * u; val lb = t + 432 * u; val label = box(ll, lt, lr, lb, 18 * u); c.drawPath(label, p(PAPER))
    within(label) { val bands = intArrayOf(m.pop2, m.bg2, mix(shell, Color.WHITE, .25f)); for (k in 0..2) c.drawRect(ll, lt + (190 + k * 58) * u, lr, lt + (190 + (k + 1) * 58) * u, p(bands[k])); c.drawRect(ll, lt + 364 * u, lr, lb, p(PAPER)) }
    // Side A and the name, by hand.
    c.drawRoundRect(RectF(ll + 24 * u, lt + 34 * u, ll + 110 * u, lt + 120 * u), 12 * u, 12 * u, p(INKED)); line("A", wide(100, 0f), 66 * u, ll + 67 * u, lt + 100 * u, 80 * u, PAPER, Paint.Align.CENTER)
    val tw = lr - ll - 160 * u; for (k in 0..1) c.drawLine(ll + 132 * u, lt + (88 + k * 74) * u, lr - 24 * u, lt + (88 + k * 74) * u, p(clear(INKED, .22f), 2.5f * u))
    val name = text(s.title, hand, 74 * u, tw, 2, INKED, least = 40 * u, high = 156 * u, tight = .92f); name.draw(c, ll + 134 * u, lt + 92 * u - name.h / 2 + 4 * u)
    val hx = l + w / 2; val hy = lt + 277 * u; val hw = 228 * u; val hh = 72 * u; val win = box(hx - hw - 70 * u, hy - hh, hx + hw + 70 * u, hy + hh, 72 * u); c.drawPath(win, p(0xFF17141B.toInt())); within(win) {
        c.drawCircle(hx - hw * .82f, hy, 176 * u, p(0xFF46302A.toInt())); c.drawCircle(hx - hw * .82f, hy, 168 * u, p(0xFF5B4037.toInt(), 3 * u)); c.drawCircle(hx + hw * .82f, hy, 104 * u, p(0xFF46302A.toInt())); c.drawRect(hx - 74 * u, hy - hh, hx + 74 * u, hy + hh, p(Color.BLACK).apply { shader = down(hy - hh, hy + hh, clear(Color.WHITE, .3f), clear(Color.WHITE, .08f)) }) }
    for (sx in listOf(hx - hw * .98f, hx + hw * .98f)) { c.drawCircle(sx, hy, 48 * u, p(PAPER)); c.drawCircle(sx, hy, 34 * u, p(0xFF17141B.toInt())); for (k in 0..5) turned(k * 60f + 14, sx, hy) { c.drawRect(sx - 5 * u, hy - 39 * u, sx + 5 * u, hy - 20 * u, p(PAPER)) } }
    line(if (s.list) "${s.songs.size} songs" else "60 min of this", mid, 25 * u, ll + 26 * u, lb - 12 * u, 300 * u, INKED); line("STEREO", wide(130, .08f), 21 * u, lr - 26 * u, lb - 13 * u, 300 * u, INKED, Paint.Align.RIGHT)
    val g = Path().apply { moveTo(l + 170 * u, b); lineTo(l + 206 * u, b - 98 * u); lineTo(r - 206 * u, b - 98 * u); lineTo(r - 170 * u, b); close() }; c.drawPath(g, p(mix(shell, Color.BLACK, .16f))); c.drawPath(g, p(clear(Color.WHITE, .25f), 3 * u))
    for (k in intArrayOf(-190, -96, 96, 190)) c.drawCircle(hx + k * u, b - 42 * u, if (abs(k) > 100) 17 * u else 13 * u, p(mix(shell, Color.BLACK, .6f)))
}

// ---- 9. The song as it plays, on a matt card (the owner wants no glass anywhere)
internal fun Pen.player() {
    val low = end - 74; val l = if (square) 60f else 84f; val r = CARD - l; val pad = if (square) 34f else 46f; val iw = r - l - 2 * pad; val list = s.list && !square; val matt = if (m.dark) mix(m.bg, Color.BLACK, .4f) else mix(m.bg, Color.WHITE, .62f); val g = Random(s.seed + 2)
    fun sheet(t: Float, b: Float) { val q = box(l, t, r, b, 64f); shadow(q, 48f, 24f, .22f); c.drawPath(q, p(matt)) }
    fun bars(x: Float, y: Float, w: Float, hh: Float) { val n = (w / 17).toInt(); for (k in 0 until n) { val v = .16f + .84f * abs(sin(k * .33f + s.seed % 7)) * (.45f + .55f * g.nextFloat()); val z = hh * v; val a = x + k * w / n; c.drawRoundRect(RectF(a, y - z / 2, a + 8.5f, y + z / 2), 4.5f, 4.5f, p(if (k < n * .42f) m.ink else clear(m.ink, .36f))) } }
    fun keys(y: Float, k: Float) { val x = 540f; val o = p(m.ink); fun tri(ax: Float, d: Float, z: Float) = c.drawPath(Path().apply { moveTo(ax - d * z * .5f, y - z * .62f); lineTo(ax + d * z * .55f, y); lineTo(ax - d * z * .5f, y + z * .62f); close() }, p(m.ink).apply { style = Paint.Style.FILL_AND_STROKE; strokeWidth = 9f; strokeJoin = Paint.Join.ROUND })
        c.drawCircle(x, y, 78 * k, o); val hole = p(if (m.dark) mix(m.bg, Color.BLACK, .2f) else Color.WHITE); c.drawRoundRect(RectF(x - 25 * k, y - 31 * k, x - 8 * k, y + 31 * k), 5f, 5f, hole); c.drawRoundRect(RectF(x + 8 * k, y - 31 * k, x + 25 * k, y + 31 * k), 5f, 5f, hole)
        tri(x - 206 * k, -1f, 34 * k); tri(x - 172 * k, -1f, 34 * k); tri(x + 172 * k, 1f, 34 * k); tri(x + 206 * k, 1f, 34 * k) }
    if (square) {
        val t = top + 16; sheet(t, low); val art = 400f; val q = RectF(l + pad, t + pad, l + pad + art, t + pad + art); shadow(box(q.left, q.top, q.right, q.bottom, 40f), 30f, 16f, .4f); front(q, 40f); val tx = q.right + 40; val tw = r - pad - tx
        val n = text(s.title, bold, 82f, tw, 4, least = 38f, high = 270f, tight = .95f); val by = text(s.by, mid, 38f, tw, 2, m.loud, least = 32f); val yy = q.centerY() - (n.h + by.h + 14) / 2; n.draw(c, tx, yy); by.draw(c, tx, yy + n.h + 14); val y = q.bottom + 92; bars(l + pad, y, iw, 92f)
        val b = low - 112; if (card.line.isBlank()) keys(b, .9f) else text(card.line.trim(), mid, 46f, iw, 2, least = 34f, a = center).let { it.draw(c, l + pad, b - it.h / 2) }; return foot()
    }
    val art = if (story) iw else if (list) 420f else 520f; val nm = text(s.title, bold, if (story) 84f else 68f, iw, 2, least = 44f, high = if (story) 190f else 130f, tight = .95f); val by = text(s.by, mid, 44f, iw, 1, m.loud, least = 36f); val say = card.line.trim().takeIf { it.isNotEmpty() }?.let { text(it, mid, 42f, iw, 2, least = 34f) }
    val rows = if (list) min(if (story) 3 else 2, s.songs.size) else 0; val rowH = 92f; val tail = if (list) rows * rowH + 26 else 118f + if (story) 196 else 20
    val art2 = min(art, low - top - pad * 2 - 40 - nm.h - 12 - by.h - 30 - tail - (if (say == null) 0f else say.h + 26)); val all = pad * 2 + art2 + 40 + nm.h + 12 + by.h + 30 + tail + if (say == null) 0f else say.h + 26; val t = top + max(0f, (low - top - all) / 2); sheet(t, t + all)
    val aw = if (story && art2 > iw * .8f) iw else art2; val q = RectF(540 - aw / 2, t + pad, 540 + aw / 2, t + pad + art2); shadow(box(q.left, q.top, q.right, q.bottom, 44f), 36f, 20f, .4f); front(q, 44f); var y = q.bottom + 40; val x = l + pad; nm.draw(c, x, y); y += nm.h + 12; by.draw(c, x, y); y += by.h + 26; say?.let { it.draw(c, x, y); y += it.h + 26 }
    if (list) for (k in 0 until rows) { val z = s.songs[k]; val last = k == rows - 1 && s.songs.size > rows; c.drawLine(x, y, r - pad, y, p(clear(m.ink, .22f), 2f)); line("${k + 1}", bold, 36f, x + 4, y + 58, 50f, clear(m.ink, .7f)); line(z.title, mid, 38f, x + 58, y + 58, iw - 58 - if (last) 190 else 0, m.ink); if (last) line("+ ${s.songs.size - rows} more", mid, 34f, r - pad, y + 58, 180f, m.loud, Paint.Align.RIGHT); y += rowH }
    else { bars(x, y + 54, iw, 96f); if (story) keys(y + 212, 1f) }
    foot()
}
