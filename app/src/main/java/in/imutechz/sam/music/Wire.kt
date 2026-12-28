package `in`.imutechz.sam.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** What a person in a duet looks like: one matt colour and a bit of hair. Made from the name, so it is the same on every phone. */
internal data class Wear(val skin: Color, val hair: Int)
private val skins = listOf(Color(0xFFFFC9A8), Color(0xFFFFDD85), Color(0xFFBFE6C4), Color(0xFFBBDDF8), Color(0xFFDBC8F8), Color(0xFFFFB9CB))
/** Dresses everybody in [names]. As long as there are colours left nobody gets the same one. */
internal fun dress(names: List<String>): List<Wear> { val used = HashSet<Int>()
    return names.map { n -> val h = n.trim().lowercase().hashCode(); var k = Math.floorMod(h, skins.size); if (used.size < skins.size) while (k in used) k = (k + 1) % skins.size; used += k; Wear(skins[k], Math.floorMod(h / 7, 4)) }
}

/** The colours of the paper behind two people: a deep one that white can be read on, and its blush. Every song brings its own. */
internal class Sky(val back: Color, val blush: Color)
internal val skies = listOf(Sky(Color(0xFFB02E58), Color(0xFFFF9D7E)), Sky(Color(0xFF5A2A88), Color(0xFFF2709F)), Sky(Color(0xFFB4431A), Color(0xFFFFC45A)), Sky(Color(0xFF0F5F6B), Color(0xFF86DDB4)), Sky(Color(0xFF26387A), Color(0xFFF08AAE)), Sky(Color(0xFF7A1F45), Color(0xFFFFB067)))
internal fun hueOf(key: String?) = if (key.isNullOrEmpty()) 0 else Math.floorMod(key.hashCode(), skies.size)

/** Fingers on the heart: this phone's and the others'. */
internal class Touch {
    var mine by mutableStateOf(false)
    /** Who holds the heart on another phone, and when we last heard so. */
    val theirs = mutableStateMapOf<String, Long>()
    /** Small hearts, counted: sent from here, and come from others. */
    var sent by mutableIntStateOf(0); var got by mutableIntStateOf(0)
    val both get() = mine && theirs.isNotEmpty()
    fun heard(id: String, what: String, now: Long) { when (what) { "hold" -> theirs[id] = now; "off" -> theirs.remove(id); else -> got++ } }
    /** A line can break while a finger is down: who is gone, or was not heard for nine seconds, holds nothing. */
    fun tidy(now: Long, here: Collection<String>) { theirs.toMap().forEach { (id, at) -> if (now - at > 9000 || id !in here) theirs.remove(id) } }
    fun clear() { mine = false; theirs.clear() }
}

/** The heart around [c], [s] is half its width. The line begins at the tip and goes over the right side first, as a hand writes it. */
internal fun Path.heartLine(c: Offset, s: Float) {
    fun at(x: Float, y: Float) = Offset(c.x + x * s, c.y + y * s)
    fun go(a: Offset, b: Offset, e: Offset) = cubicTo(a.x, a.y, b.x, b.y, e.x, e.y)
    go(at(1.5f, -.15f), at(.95f, -1.05f), at(.42f, -.95f)); go(at(.15f, -.9f), at(0f, -.65f), at(0f, -.5f)); go(at(0f, -.65f), at(-.15f, -.9f), at(-.42f, -.95f)); go(at(-.95f, -1.05f), at(-1.5f, -.15f), at(0f, .9f))
}
/** One wire from ear [a] to ear [b], tied into a heart on its way. [sway] swings the loose ends, [curl] says how far the wire runs under the heart. */
internal fun wire(out: Path, a: Offset, b: Offset, c: Offset, s: Float, drop: Float, sway: Float, curl: Float = 1f) {
    val tip = Offset(c.x, c.y + .9f * s); out.reset(); out.moveTo(a.x, a.y)
    out.cubicTo(a.x + s * .2f + sway, a.y + drop, tip.x - 1.35f * s * curl + sway * .5f, tip.y + .95f * s * curl, tip.x, tip.y); out.heartLine(c, s)
    out.cubicTo(tip.x + 1.35f * s * curl + sway * .5f, tip.y + .95f * s * curl, b.x - s * .2f + sway, b.y + drop, b.x, b.y)
}
/** The heart is coloured in with chalk, stroke by stroke from below: the [left] half is mine, the [right] half theirs, each from 0 to 1. */
internal fun DrawScope.colourIn(heart: Path, c: Offset, s: Float, left: Float, right: Float, mine: Color, theirs: Color) {
    if (left <= 0f && right <= 0f) return
    clipPath(heart) { for (side in 0..1) { val much = if (side == 0) left else right; if (much <= 0f) continue; val tint = if (side == 0) mine else theirs
        clipRect(if (side == 0) c.x - 2 * s else c.x, c.y - 2 * s, if (side == 0) c.x else c.x + 2 * s, c.y + 2 * s) {
            val lines = 17; val now = much * lines
            for (k in 0 until lines) { val part = (now - k).coerceIn(0f, 1f); if (part <= 0f) break
                val y = c.y + s * (1.5f - 3.1f * k / (lines - 1)); val from = Offset(c.x - 1.15f * s, y + .42f * s); val to = Offset(c.x + 1.15f * s, y - .42f * s)
                drawLine(tint.copy(alpha = if (k % 3 == 1) .86f else .97f), from, from + (to - from) * part, s * if (k % 2 == 0) .155f else .135f, StrokeCap.Round) }
        }
    } }
}

/** How somebody feels: [joy] 0 awake, 1 eyes closed in the music. [warm] reddens the cheeks. [sad] 1 alone and worried, on the way to 0 the mouth says oh. [eyes]: where they look, -1 to 1. */
internal class Feel(val joy: Float = 0f, val warm: Float = 0f, val asleep: Boolean = false, val blink: Boolean = false, val sad: Float = 0f, val eyes: Offset = Offset.Zero)
private val Coal = Color(0xFF2B1020); private val Cheek = Color(0xFFEF5F82)
/** One of the two, drawn by hand on a matt drop of colour ([pic], see ui/Grain.kt). [ear] says where the earphone sits: 1 right, -1 left, 0 none. */
internal fun DrawScope.person(c: Offset, r: Float, w: Wear, pic: ImageBitmap?, m: Feel, tilt: Float, ear: Int) = rotate(tilt, Offset(c.x, c.y + r)) {
    val line = Stroke(r * .075f, cap = StrokeCap.Round)
    when (w.hair) {
        0 -> for (k in -1..1) drawLine(Coal, Offset(c.x + k * r * .1f, c.y - r * .9f), Offset(c.x + k * r * .3f, c.y - r * (1.24f - .06f * k * k)), r * .075f, StrokeCap.Round)
        1 -> drawArc(Coal, 120f, 290f, false, Offset(c.x - r * .06f, c.y - r * 1.27f), Size(r * .32f, r * .32f), style = line)
        2 -> { drawCircle(w.skin, r * .23f, Offset(c.x, c.y - r * 1.06f)); drawCircle(Coal, r * .23f, Offset(c.x, c.y - r * 1.06f), style = line) }
        else -> for (k in 0..1) drawArc(Coal, 180f + 8 * k, 78f, false, Offset(c.x - r * .02f, c.y - r * (1.2f - .1f * k)), Size(r * .74f, r * .6f), style = line)
    }
    if (pic != null) { val n = (r * 2 / .942f).roundToInt(); drawImage(pic, dstOffset = IntOffset((c.x - n / 2f).roundToInt(), (c.y - n / 2f).roundToInt()), dstSize = IntSize(n, n)) } else drawCircle(w.skin, r, c)
    for (k in intArrayOf(-1, 1)) {
        // Cheeks: three short strokes, as one rubs them on with chalk.
        for (z in -1..1) { val x = c.x + k * r * .56f + z * r * .1f; drawLine(Cheek.copy(alpha = .42f + .5f * m.warm), Offset(x - r * .04f, c.y + r * (.3f + .05f * m.warm)), Offset(x + r * .05f, c.y + r * (.17f - .05f * m.warm)), r * .062f, StrokeCap.Round) }
        val e = Offset(c.x + k * r * .33f, c.y - r * .04f); val box = Size(r * .3f, r * .26f); val from = Offset(e.x - r * .15f, e.y - r * .13f)
        if (m.asleep) drawArc(Coal, 20f, 140f, false, from - Offset(0f, r * .08f), box, style = line)
        else if (m.joy > .5f) drawArc(Coal, 200f, 140f, false, from + Offset(0f, r * .05f), box, style = line)
        else if (m.blink) drawLine(Coal, e - Offset(r * .09f, 0f), e + Offset(r * .09f, 0f), r * .075f, StrokeCap.Round)
        else { val big = 1 + .28f * m.sad; val at = e + Offset(m.eyes.x * r * .11f, m.eyes.y * r * .08f); drawOval(Coal, Offset(at.x - r * .075f * big, at.y - r * .1f * big), Size(r * .15f * big, r * .2f * big)); if (m.sad > .3f) drawCircle(Color.White, r * .035f, Offset(at.x + r * .025f, at.y - r * .06f)) }
        // Worried eyebrows: their inner ends go up.
        if (m.sad > .1f && !m.asleep) drawLine(Coal.copy(alpha = m.sad), Offset(c.x + k * r * .2f, c.y - r * (.33f + .1f * m.sad) + m.eyes.y * r * .04f), Offset(c.x + k * r * .47f, c.y - r * .3f + m.eyes.y * r * .04f), r * .07f, StrokeCap.Round)
    }
    val wide = r * (.26f + .16f * m.joy + .08f * m.warm); if (m.asleep) drawCircle(Coal, r * .06f, Offset(c.x, c.y + r * .3f), style = line)
    else if (m.sad > .7f) drawArc(Coal, 205f, 130f, false, Offset(c.x - r * .15f + m.eyes.x * r * .05f, c.y + r * .28f), Size(r * .3f, r * .22f), style = line) else if (m.sad > .25f) drawCircle(Coal, r * .085f, Offset(c.x, c.y + r * .3f), style = line)
    else drawArc(Coal, 18f, 144f, false, Offset(c.x - wide / 2, c.y + r * .08f), Size(wide, r * (.24f + .1f * m.joy)), style = line)
    if (ear != 0) bud(Offset(c.x + ear * r * .97f, c.y + r * .04f), r)
}
/** One earphone. */
internal fun DrawScope.bud(at: Offset, r: Float) { drawCircle(Color.White, r * .17f, at); drawCircle(Coal, r * .055f, at) }
