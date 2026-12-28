package `in`.imutechz.sam.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The gaps of a chalk line, uneven like the real thing. In widths of the line. */
private val grain = listOf(floatArrayOf(3.1f, .28f, 1.4f, .22f, 5.2f, .4f, .9f, .25f), floatArrayOf(1.7f, .45f, 4.3f, .3f, .8f, .5f, 2.6f, .35f), floatArrayOf(.9f, .8f, 2.2f, .6f, .5f, .9f, 1.6f, .7f))
/** The three pens for a line of width [w]: made once, not at every drawing. */
internal fun pens(w: Float) = grain.mapIndexed { k, g -> Stroke(w * if (k == 1) .62f else .42f, cap = StrokeCap.Butt, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(FloatArray(g.size) { g[it] * w }, k * w)) }
/** One chalk stroke: three thin lines side by side, each with its own gaps. */
internal fun DrawScope.chalk(p: Path, w: Float, tint: Color, pens: List<Stroke>) { for (k in 0..2) {
    val off = (k - 1) * w * .3f
    translate(off, -off * .7f) { drawPath(p, tint, if (k == 1) .95f else .62f, pens[k]) }
} }

/** A round drawn by hand: a little more than one turn, never a perfect circle, and its end passes just inside its start. */
internal fun chalkRound(c: Offset, r: Float): Path { val ring = Path(); val all = 1.06 * 2 * PI
    for (k in 0..120) { val a = all * k / 120; val at = r * (1 + .022 * sin(2 * a + .6) + .013 * sin(3 * a + 2) - .03 * k / 120).toFloat(); val x = c.x + at * cos(a).toFloat(); val y = c.y + at * sin(a).toFloat(); if (k == 0) ring.moveTo(x, y) else ring.lineTo(x, y) }
    return ring
}
/** How far something is, 0 to 100: the chalk ring is drawn on as it comes, with the number inside. */
@Composable fun ChalkMeter(part: Int, size: Dp = 132.dp, tint: Color = look.mark) {
    val now = androidx.compose.animation.core.animateFloatAsState(part.coerceIn(0, 100) / 100f, tween(420, easing = FastOutSlowInEasing), label = "part"); val faint = look.line
    val shown by remember { androidx.compose.runtime.derivedStateOf { Math.round(now.value * 100) } }
    Box(Modifier.size(size), Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = -90f }.drawWithCache {
            val r = this.size.minDimension / 2 * .86f; val ring = chalkRound(Offset(this.size.width / 2, this.size.height / 2), r); val m = PathMeasure().apply { setPath(ring, false) }; val piece = Path(); val w = r * .1f; val pens = pens(w); val under = Stroke(w * .3f, cap = StrokeCap.Round)
            onDrawBehind { drawPath(ring, faint, style = under); piece.reset(); if (now.value > .004f) { m.getSegment(0f, m.length * now.value, piece, true); chalk(piece, w, tint, pens) } }
        }) {}
        androidx.compose.material3.Text("$shown%", style = Type.title)
    }
}

/** SAM's loader: a ring drawn by hand in chalk, round and round, with the swirl turning inside. When [done] the ring closes and a tick is written. */
@Composable fun ChalkLoader(size: Dp = 132.dp, done: Boolean = false, tint: Color = look.ink) {
    val t = rememberInfiniteTransition(label = "chalk")
    val run = t.animateFloat(0f, 1f, infiniteRepeatable(tween(1900, easing = LinearEasing)), label = "run")
    val turn = t.animateFloat(0f, 360f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "turn")
    val end = remember { Animatable(0f) }; LaunchedEffect(done) { if (done) end.animateTo(1f, tween(560, easing = FastOutSlowInEasing)) else end.snapTo(0f) }
    val mark = look.mark; val still = `in`.imutechz.sam.me.Calm.scaleFactor == 0f   // the battery saver: a whole ring that stands still
    Box(Modifier.size(size), Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn.value * (1 - end.value) - 90f }.drawWithCache {
            val r = this.size.minDimension / 2 * .86f; val c = Offset(this.size.width / 2, this.size.height / 2)
            val ring = chalkRound(c, r)
            val m = PathMeasure().apply { setPath(ring, false) }; val long = m.length; val piece = Path(); val w = r * .085f; val pens = pens(w)
            onDrawBehind {
                val p = run.value; fun ease(x: Float): Float { val y = x.coerceIn(0f, 1f); return y * y * (3 - 2 * y) }
                // The front runs ahead, the back follows: the line grows, then is wiped away.
                val front = if (still) 1f else maxOf(ease((p + .18f) / .72f), end.value); val back = if (still) 0f else ease((p - .42f) / .58f) * (1 - end.value)
                piece.reset(); if (front > back) { m.getSegment(back * long, front * long, piece, true); chalk(piece, w, tint, pens) }
            }
        }) {}
        Mark(size * .46f, Modifier.graphicsLayer { rotationZ = turn.value * 2; val e = end.value; alpha = 1 - e; scaleX = 1 - .4f * e; scaleY = scaleX })
        if (done) Canvas(Modifier.fillMaxSize().drawWithCache {
            val s = this.size.minDimension; val tick = Path().apply { moveTo(s * .335f, s * .515f); quadraticTo(s * .41f, s * .57f, s * .455f, s * .645f); quadraticTo(s * .53f, s * .47f, s * .675f, s * .365f) }
            val m = PathMeasure().apply { setPath(tick, false) }; val piece = Path(); val pens = pens(s * .05f)
            onDrawBehind { val e = ((end.value - .25f) / .75f).coerceIn(0f, 1f); piece.reset(); if (e > 0) { m.getSegment(0f, m.length * e, piece, true); chalk(piece, s * .05f, mark, pens) } }
        }) {}
    }
}
