package `in`.imutechz.sam.music

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import `in`.imutechz.sam.ui.tap
import `in`.imutechz.sam.ui.look
import androidx.compose.foundation.layout.width
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.me.Calm
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.blob
import `in`.imutechz.sam.ui.chalk
import `in`.imutechz.sam.ui.chalkRound
import `in`.imutechz.sam.ui.drop
import `in`.imutechz.sam.ui.heart
import `in`.imutechz.sam.ui.note
import `in`.imutechz.sam.ui.pens
import `in`.imutechz.sam.ui.specks
import `in`.imutechz.sam.ui.wall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** One of the two people in the picture. */
internal data class Soul(val name: String, val wear: Wear, val asleep: Boolean = false)
/** A small heart on its way along the wire, and a puff of chalk dust. */
private class Fly(val mine: Boolean, val born: Float); private class Puff(val at: Offset, val far: Float, val born: Float, val many: Int, val seed: Int)
/** Everything that moves in the picture. Counted by hand for each frame, so a frame costs no memory and nothing is composed again. */
private class Motion {
    var t = 0f; var beat = 0f; var join = 0f; var left = 0f; var right = 0f; var joy = 0f; var warm = 0f; var bumpL = 0f; var bumpR = 0f; val flies = ArrayList<Fly>(); val puffs = ArrayList<Puff>()
    fun near(a: Float, to: Float, step: Float) = if (a < to) minOf(to, a + step) else maxOf(to, a - step)
    /** 1 while the two are still out of step: they nod at different moments, and it goes to 0 as they find each other. */
    var apart = 0f
    fun quick() = apart > 0f || join > 0f && join < 1f || left > 0f || right > 0f || bumpL > 0f || bumpR > 0f || flies.isNotEmpty() || puffs.isNotEmpty()
    fun busy() = apart > 0f || joy > 0f || warm > 0f || left > 0f || right > 0f || flies.isNotEmpty() || puffs.isNotEmpty()
}
/** Alone they look around for somebody: at the empty place, the other way, up, back again, and then they sigh. */
private val glances = listOf(0f to Offset(.9f, 0f), 2.3f to Offset(.9f, 0f), 2.7f to Offset(-.9f, .1f), 4.1f to Offset(-.9f, .1f), 4.5f to Offset(-.2f, -.9f), 5.4f to Offset(.2f, -.9f), 5.8f to Offset(.9f, 0f), 6.7f to Offset(.9f, 0f), 7.2f to Offset(.4f, .9f), 8.6f to Offset(.4f, .9f), 9f to Offset(.9f, 0f))
private fun glance(t: Float): Offset { val q = t % 9f; val k = glances.indexOfLast { it.first <= q }.coerceIn(0, glances.lastIndex - 1); val (a, x) = glances[k]; val (b, y) = glances[k + 1]; return x + (y - x) * ease((q - a) / (b - a)) }
private fun ease(x: Float): Float { val y = x.coerceIn(0f, 1f); return y * y * (3 - 2 * y) }
/** Comes a little too far and swings back. */
private fun hop(x: Float): Float { val y = x.coerceIn(0f, 1f) - 1; return 1 + 2.3f * y * y * y + 1.3f * y * y }
private const val TURN = (2 * PI).toFloat(); private const val LAND = .8f
/** Four beats of a hundred a minute: they sway once. It follows the song's place, so both phones sway together. */
private const val SWAY = 2.4f

@Composable private fun face(w: Wear, r: Dp): ImageBitmap? { val den = LocalDensity.current; val n = with(den) { (r * 2 / .942f).roundToPx() }
    return produceState<ImageBitmap?>(null, w.skin, n) { value = withContext(Dispatchers.Default) { drop(n, den, w.skin, lerp(w.skin, Color.White, .6f), specks(170, 5), 1.3f) } }.value
}
/** The paper: its colour flows out of the heart when another song begins. */
private class Paper(val hue: Int, val size: IntSize, val brush: ShaderBrush) { var far by mutableFloatStateOf(0f) }

/** Two people, one pair of earphones, and a heart in the wire that both can hold. [right] is null while the second earphone is still free. [solo]: the heart belongs to one finger alone. [search]: they are getting in step. [knock]: somebody waits at the door on the right. */
@Composable internal fun Stage(left: Soul, right: Soul?, hue: Int, moving: Boolean, touch: Touch, heartName: String, modifier: Modifier = Modifier, solo: Boolean = false, search: Boolean = false, knock: Boolean = false, onHold: (Boolean) -> Unit = {}, onTap: () -> Unit = {}, words: @Composable ColumnScope.() -> Unit) {
    val den = LocalDensity.current; val view = LocalView.current; val sky = skies[hue]; val still = Calm.scaleFactor == 0f; val R = 44.dp; val HIGH = 214.dp
    var box by remember { mutableStateOf(IntSize.Zero) }; val papers = remember { mutableStateListOf<Paper>() }
    LaunchedEffect(hue, box) {
        if (box.width == 0 || papers.lastOrNull()?.let { it.hue == hue && it.size == box } == true) return@LaunchedEffect
        val p = Paper(hue, box, withContext(Dispatchers.Default) { wall(box.width, box.height, den, sky.back, sky.blush, specks(520, 11)) }); val flows = !still && papers.lastOrNull()?.let { it.hue != hue } == true
        papers += p; if (flows) animate(0f, 1f, animationSpec = tween(950)) { v, _ -> p.far = v } else p.far = 1f; if (papers.size > 1) papers.removeRange(0, papers.size - 1)
    }
    val knocking = rememberUpdatedState(knock); val m = remember { Motion() }; var frame by remember { mutableIntStateOf(0) }
    val there = right != null; val live = rememberUpdatedState(Triple(there, moving, solo)); val looks = rememberUpdatedState(search); val heartAt = with(den) { Offset(box.width / 2f, 126.dp.toPx()) }; val spotNow = rememberUpdatedState(heartAt); val step = with(den) { 1.dp.toPx() }
    if (still) LaunchedEffect(there, moving, touch.mine, touch.theirs.size) { m.t = 1f; m.join = if (there) 1f else 0f; m.joy = if (moving) 1f else 0f; m.left = if (touch.mine) 1f else 0f; m.right = if (if (solo) touch.mine else touch.theirs.isNotEmpty()) 1f else 0f; m.warm = if (m.left == 1f && m.right == 1f) 1f else 0f; m.flies.clear(); m.puffs.clear(); frame++ }
    else LaunchedEffect(Unit) {
        var last = 0L; var sent = touch.sent; var got = touch.got; var off = 0f; var pulse = 0f
        while (true) {
            // The big player or a video lies over the picture: it waits until it is seen again.
            if (Player.open || Player.filled) { snapshotFlow { Player.open || Player.filled }.first { !it }; last = 0L; sent = touch.sent; got = touch.got }
            // Nothing dances: twelve pictures a second are enough for a blink and a swinging wire.
            if (!live.value.second && !m.busy() && m.join == 1f && m.join.let { it == 0f || it == 1f }) delay(75)
            // The dance alone is drawn thirty times a second, like a film made by hand. It saves half the battery.
            if ((live.value.second || m.join == 0f) && !m.quick()) delay(24)
            withFrameNanos { ns ->
                val dt = if (last == 0L) 0f else ((ns - last) / 1e9f).coerceIn(0f, .15f); last = ns; m.t += dt; val (here, plays, one) = live.value; val c = spotNow.value
                if (plays) { val d = Player.now().toFloat() - (m.t + off); off += if (abs(d) > 1.5f) d else d * .03f }; m.beat = m.t + off
                val was = m.join; m.join = m.near(m.join, if (here) 1f else 0f, dt / 1.35f); if (was < 1f && m.join == 1f) { m.puffs += Puff(c, 74 * step, m.t, 34, 3); m.bumpL = 1f; m.bumpR = 1f; view.feel(true) }
                // Found: both hop at the same moment, and dust flies from the heart.
                val lost = m.apart; m.apart = m.near(m.apart, if (looks.value) 1f else 0f, dt / if (looks.value) .5f else .8f); if (lost > 0f && m.apart == 0f && here) { m.puffs += Puff(c, 96 * step, m.t, 40, 5); m.bumpL = 1f; m.bumpR = 1f; view.feel(true) }
                val mine = touch.mine; val theirs = if (one) mine else touch.theirs.isNotEmpty(); m.left = m.near(m.left, if (mine) 1f else 0f, dt / if (mine) .55f else .4f); m.right = m.near(m.right, if (theirs) 1f else 0f, dt / if (theirs) .55f else .4f)
                m.joy = m.near(m.joy, if (plays) 1f else 0f, dt / .4f); val full = m.left == 1f && m.right == 1f
                if (full && m.warm == 0f) { m.puffs += Puff(c, 150 * step, m.t, 64, 8); pulse = m.t; view.feel(true) }; m.warm = m.near(m.warm, if (full) 1f else 0f, dt / .5f)
                if (full && m.t - pulse > .95f) { pulse = m.t; m.puffs += Puff(c, 82 * step, m.t, 16, (m.t * 10).toInt()) }
                while (sent < touch.sent) { sent++; if (m.flies.size < 8) m.flies += Fly(true, m.t) }; while (got < touch.got) { got++; if (m.flies.size < 8) m.flies += Fly(false, m.t) }
                m.flies.removeAll { f -> (m.t - f.born > LAND).also { if (it) { val w = box.width; m.puffs += Puff(Offset(if (f.mine) w * .75f - 43 * step else w * .25f + 43 * step, 92 * step), 40 * step, m.t, 12, m.flies.size); if (f.mine) m.bumpR = 1f else { m.bumpL = 1f; view.feel(false) } } } }
                m.puffs.removeAll { m.t - it.born > 1.15f }; m.bumpL = m.near(m.bumpL, 0f, dt / .45f); m.bumpR = m.near(m.bumpR, 0f, dt / .45f)
            }; frame++
        }
    }
    Heartbeat(touch, !Player.open)
    // Without motion a heart that comes or goes is at least felt.
    val met = remember { intArrayOf(touch.sent, touch.got) }; LaunchedEffect(touch.sent, touch.got) { if (still && !Player.open && (met[0] != touch.sent || met[1] != touch.got)) view.feel(false); met[0] = touch.sent; met[1] = touch.got }
    val picL = face(left.wear, R); val picR = right?.let { face(it.wear, R) }; val lastRight = remember { arrayOf(right) }; if (right != null) lastRight[0] = right; val pals = remember(left, right) { left to lastRight[0] }
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(34.dp)).drawBehind { drawRect(sky.back); for (p in papers) if (p.far >= 1f) drawRect(p.brush) else if (p.far > 0f) clipPath(Path().apply { blob(heartAt, ease(p.far) * hypot(size.width, size.height), .05f, p.far * 5) }) { drawRect(p.brush) } }.onSizeChanged { box = it }) {
        Canvas(Modifier.matchParentSize().graphicsLayer {}.drawWithCache {
            val s = 39.dp.toPx(); val r = R.toPx(); val w = 4.6.dp.toPx(); val pens = pens(w); val thin = pens(3.6.dp.toPx()); val line = Path(); val piece = Path(); val round = Path(); val measure = PathMeasure(); val far = size.width; val y = 88.dp.toPx(); val c = heartAt; 
            // The free place only turns, its shape stays: painted once.
            val wide = (r * 2.3f).roundToInt(); val ring = ImageBitmap(wide, wide).also { pic -> CanvasDrawScope().draw(this, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(pic), Size(wide.toFloat(), wide.toFloat())) { chalk(chalkRound(center, r * .96f), w * .8f, Color.White.copy(alpha = .8f), thin) } }
            onDrawBehind {
                if (frame < 0) return@onDrawBehind
                val (a, b) = pals; val sway = sin(TURN * m.beat / SWAY) * m.joy; val out = ease(m.apart); val nod = abs(sin(TURN * m.beat / SWAY * 2)) * maxOf(m.joy, out); val nodB = abs(sin(TURN * m.beat / SWAY * 2 + 1.35f * out)) * maxOf(m.joy, out); val lean = ease(m.warm); val come = m.join
                val lone = if (a.asleep) 0f else 1 - ease(come / .8f); val eyes = glance(m.t) * lone; val sigh = lone * maxOf(0f, eyes.y)
                // They come closer when both hold the heart.
                val pa = Offset(far * .25f + 9.dp.toPx() * lean + 5.dp.toPx() * eyes.x, y + 4.dp.toPx() * sigh - 4.dp.toPx() * (1 + out) * nod - 7.dp.toPx() * sin(PI.toFloat() * m.bumpL)); val pb = Offset(far * .75f - 9.dp.toPx() * lean + (1 - hop(come / .55f)) * far * .42f, y - 4.dp.toPx() * (1 + out) * nodB - 7.dp.toPx() * sin(PI.toFloat() * m.bumpR))
                val ea = Offset(pa.x + r * .97f, pa.y + r * .04f); val eb = Offset(pb.x - r * .97f, pb.y + r * .04f); val beat = s * (1 + .035f * nod + .1f * lean * abs(sin(TURN * m.t / .95f)))
                val blink = m.t % 3.7f < .13f; val swing = sin(m.t * 1.7f)
                if (come < .55f) {
                    // The second place is still free, and so is the second earphone.
                    val fade = 1 - come / .55f; val seat = Offset(far * .75f, y)
                    rotate(m.t * 9, seat) { drawImage(ring, Offset(seat.x - wide / 2f, seat.y - wide / 2f), alpha = fade) }
                    val end = Offset(far * .5f + swing * 7.dp.toPx(), 150.dp.toPx()); line.reset(); line.moveTo(ea.x, ea.y); line.cubicTo(ea.x + 6.dp.toPx(), ea.y + 92.dp.toPx(), end.x - 6.dp.toPx() - swing * 5.dp.toPx(), end.y - 84.dp.toPx(), end.x, end.y)
                    measure.setPath(line, false); piece.reset(); measure.getSegment(0f, measure.length * ease(fade), piece, true); chalk(piece, w, Perks.wire, pens); if (come == 0f) bud(end, r)
                }
                wire(line, ea, eb, c, beat, 78.dp.toPx(), (sway * 7 + swing * 1.5f).dp.toPx())
                val run = ease((come - .35f) / .65f); if (run > 0f) {
                    if (run >= 1f && b != null) { round.reset(); round.moveTo(c.x, c.y + .9f * beat); round.heartLine(c, beat); round.close(); colourIn(round, c, beat, ease(m.left), ease(m.right), if (solo) Color(0xFFFF6F91) else a.wear.skin, if (solo) Color(0xFFFF6F91) else b.wear.skin) }
                    measure.setPath(line, false); if (run >= 1f) chalk(line, w, Perks.wire, pens) else { piece.reset(); measure.getSegment(0f, measure.length * run, piece, true); chalk(piece, w, Perks.wire, pens) }
                }
                if (b != null && come > .02f) person(pb, r, b.wear, picR, Feel(if (b.asleep) 0f else m.joy, lean, b.asleep, m.t % 4.3f < .13f), sway * 6 - lean * 8, if (run >= 1f) -1 else 0)
                person(pa, r, a.wear, picL, Feel(m.joy * (1 - lone), lean, a.asleep, blink, lone, eyes), sway * 6 + lean * 8 + 6 * eyes.x, 1)
                // Out of step: rings of sound leave each of them at different moments. They come closer in time until they are one.
                if (out > 0f) for (side in 0..1) { if (side == 1 && come < 1f) continue; val at = if (side == 0) pa else pb; for (k in 0..1) { val q = (m.t * .8f + k * .5f + if (side == 1) .27f * out else 0f) % 1f; val rr = r * (1.12f + .5f * q)
                    drawArc(Color.White.copy(alpha = .75f * out * sin(PI.toFloat() * q)), if (side == 0) 118f else -62f, 124f, false, Offset(at.x - rr, at.y - rr), Size(rr * 2, rr * 2), style = androidx.compose.ui.graphics.drawscope.Stroke(w * .55f, cap = StrokeCap.Round)) } }
                // Knock, knock: three short strokes at the door, twice, then a pause to listen.
                if (knocking.value && come == 0f) { val q = m.t % 2.6f; val hit = if (q < .28f) q / .28f else if (q in .42f..(.70f)) (q - .42f) / .28f else -1f; if (hit >= 0f) { val seat = Offset(far * .75f - r * 1.02f, y); for (k in -1..1) { val g = Math.toRadians(180.0 + 34 * k).toFloat(); val z = r * (.12f + .3f * hit); val end = Offset(cos(g), sin(g))
                    drawLine(Color.White.copy(alpha = sin(PI.toFloat() * hit)), seat + end * z, seat + end * (z + r * .2f), w * .7f, StrokeCap.Round) } } }
                // Is anybody there?
                if (lone > .9f && !knocking.value) { val q = (m.t % 9f - 2.6f) / 2.9f; if (q in 0f..1f) wonder(Offset(pa.x + r * .72f, pa.y - r * (1.05f + .25f * q)), r * .5f, 8 * sin(q * 7), Color.White.copy(alpha = sin(PI.toFloat() * q))) }
                if (b?.asleep == true && come == 1f) snore(Offset(pb.x + r * .8f, pb.y - r * .9f), r, m.t)
                // Small notes rise from both while the song plays.
                if (m.joy > 0f) for (k in 0 until if (come == 1f) 6 else 3) { val mine = k % 2 == 0 || come < 1f; val q = (m.t * .23f + k * .37f) % 1f; val at = if (mine) pa else pb; val side = if (mine) -1 else 1
                    note(Offset(at.x + side * (r * (.75f + .35f * (k / 2)) + 9.dp.toPx() * sin(q * 7 + k)), at.y + r * .2f - 78.dp.toPx() * q), (6.5f + k % 3).dp.toPx(), 14 * sin(q * 6 + k), Color.White.copy(alpha = .85f * m.joy * sin(PI.toFloat() * q))) }
                for (f in m.flies) { val q = ((m.t - f.born) / LAND).coerceIn(0f, 1f); if (come < 1f) continue; val e = ease(q); val p = measure.getPosition(measure.length * if (f.mine) e else 1 - e); if (p.x.isNaN()) continue; heart(p, (9 + 4 * sin(PI.toFloat() * q)).dp.toPx(), sin(q * 9) * 14, if (f.mine) a.wear.skin else b!!.wear.skin) }
                for (p in m.puffs) dustOf(p, m.t - p.born, step, a.wear.skin, b?.wear?.skin ?: Color.White)
            }
        }) {}
        Column {
            Box(Modifier.fillMaxWidth().height(HIGH)) {
                for ((k, who) in listOf(left, right).withIndex()) if (who != null) Box(Modifier.fillMaxWidth(.5f).align(if (k == 0) Alignment.TopStart else Alignment.TopEnd).padding(top = 142.dp), Alignment.TopCenter) { Text(who.name, Modifier.fillMaxWidth(.52f), style = Type.strong, color = Color.White, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                if (there) Box(Modifier.align(Alignment.TopCenter).offset(y = 64.dp).size(116.dp, 124.dp).semantics { contentDescription = heartName; role = Role.Button; onClick { onTap(); true } }.press(onHold, onTap))
            }
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, content = words)
        }
    }
}
/** The words under the picture. */
@Composable internal fun Say(title: String, sub: String) { Text(title, style = Type.title, color = Color.White, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis); if (sub.isNotEmpty()) { Spacer(Modifier.height(5.dp)); Text(sub, color = Color.White.copy(alpha = .92f), textAlign = TextAlign.Center) } }

private fun DrawScope.dustOf(p: Puff, age: Float, step: Float, one: Color, two: Color) { val go = 1 - exp(-3.6f * age); val fade = (1 - age / 1.15f).coerceIn(0f, 1f)
    for (k in 0 until p.many) { val h = sin((k + 1) * 12.9898f + p.seed * 78.233f) * 43758.547f; val z = h - kotlin.math.floor(h); val a = TURN * (k + z) / p.many; val d = p.far * (.35f + .75f * z) * go
        drawCircle((if (k % 3 == 0) Color.White else if (k % 3 == 1) one else two).copy(alpha = fade), step * (1.2f + 2.6f * z) * (1 - .3f * age), Offset(p.at.x + cos(a) * d, p.at.y + sin(a) * d + 46 * step * age * age)) }
}
private fun DrawScope.wonder(at: Offset, s: Float, tilt: Float, ink: Color) = rotate(tilt, at) { val line = androidx.compose.ui.graphics.drawscope.Stroke(s * .17f, cap = StrokeCap.Round); drawPath(Path().apply { moveTo(at.x - s * .3f, at.y - s * .2f); cubicTo(at.x - s * .3f, at.y - s * .7f, at.x + s * .38f, at.y - s * .7f, at.x + s * .32f, at.y - s * .2f); cubicTo(at.x + s * .28f, at.y + s * .05f, at.x, at.y + s * .05f, at.x, at.y + s * .33f) }, ink, style = line); drawCircle(ink, s * .1f, Offset(at.x, at.y + s * .62f)) }
/** Somebody's line is gone: they doze off until it is back. */
private fun DrawScope.snore(at: Offset, r: Float, t: Float) { for (k in 0..1) { val q = (t * .4f + k * .5f) % 1f; val z = r * (.13f + .1f * q); val p = Offset(at.x + r * .35f * q, at.y - r * .55f * q); val ink = Color.White.copy(alpha = sin(PI.toFloat() * q))
    val w = r * .06f; drawLine(ink, p, p + Offset(z, 0f), w); drawLine(ink, p + Offset(z, 0f), p + Offset(0f, z), w); drawLine(ink, p + Offset(0f, z), p + Offset(z, z), w) } }

/** A short touch, or a finger that stays. While it stays the page under it doesn't scroll. */
internal fun Modifier.press(onHold: (Boolean) -> Unit, onTap: () -> Unit) = pointerInput(onHold, onTap) {
    awaitEachGesture {
        awaitFirstDown()
        try { val up = withTimeout(200) { waitForUpOrCancellation() }; if (up != null) { up.consume(); onTap() } }
        catch (_: PointerEventTimeoutCancellationException) { onHold(true); try { do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed }) } finally { onHold(false) } }
    }
}
internal fun View.feel(strong: Boolean) { performHapticFeedback(if (strong) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.VIRTUAL_KEY) }
/** While the other one holds the heart, this phone beats like one: two short knocks a second. Stronger when both hold it. */
@Composable internal fun Heartbeat(touch: Touch, on: Boolean) { val view = LocalView.current; val theirs = touch.theirs.isNotEmpty()
    if (on && theirs) LaunchedEffect(Unit) { while (true) { if (Player.seen) { view.feel(touch.mine); delay(150); view.feel(false) }; delay(800) } }
}

/** Two faces and a heart, standing still: for lists and cards. */
@Composable internal fun Twins(a: String, b: String, side: Dp, corner: Dp, modifier: Modifier = Modifier) {
    val den = LocalDensity.current; val (wa, wb) = remember(a, b) { dress(listOf(a, b).sorted()).let { if (a <= b) it[0] to it[1] else it[1] to it[0] } }; val hue = hueOf(listOf(a, b).sorted().joinToString("+")); val r = side * .175f; val n = with(den) { side.roundToPx() }
    val paper by produceState<ShaderBrush?>(null, hue, n) { value = withContext(Dispatchers.Default) { wall(n, n, den, skies[hue].back, skies[hue].blush, specks(150, 11)) } }; val pa = face(wa, r); val pb = face(wb, r)
    Canvas(modifier.size(side).clip(RoundedCornerShape(corner)).drawWithCache {
        val x = size.width; val p = r.toPx(); val w = x * .03f; val pens = pens(w); val ea = Offset(x * .25f + p * .97f, x * .397f); val eb = Offset(x * .75f - p * .97f, x * .397f); val c = Offset(x * .5f, x * .67f); val s = x * .165f; val line = Path().also { wire(it, ea, eb, c, s, x * .34f, 0f, .5f) }; val h = Path().apply { moveTo(c.x, c.y + .9f * s); heartLine(c, s); close() }
        onDrawBehind { drawRect(skies[hue].back); paper?.let { drawRect(it) }; drawPath(h, Color(0xFFFF6F91)); chalk(line, w, Perks.wire, pens); person(Offset(x * .25f, x * .39f), p, wa, pa, Feel(1f, .4f), 4f, 1); person(Offset(x * .75f, x * .39f), p, wb, pb, Feel(1f, .4f), -4f, -1) }
    }) {}
}
/** The card of a duet, as wide as the cards beside it. */
@Composable internal fun TwinCard(friend: String, onClick: () -> Unit) = Column(Modifier.width(142.dp).tap(shape = RoundedCornerShape(20.dp), onClick = onClick).padding(bottom = 6.dp)) {
    Twins(myName(), friend, 142.dp, 20.dp); Spacer(Modifier.height(8.dp)); Text("You and $friend", Modifier.padding(horizontal = 4.dp), style = Type.strong.copy(fontSize = Type.small.fontSize * 1.08f, lineHeight = Type.small.lineHeight), maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text("Duet, new every day", Modifier.padding(horizontal = 4.dp), style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
