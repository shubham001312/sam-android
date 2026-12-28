package `in`.imutechz.sam.play

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.ui.look
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** From the edge to the middle of the moon's way. */
private val Rim = 25.dp
private val Moonlight = Color(0xFFFFEBC4); private val Lilac = Color(0xFFA99BFF)
/** Stars beside the words: place from the middle (1 is the edge), size, and the minute at which each one comes out. */
private val stars = Random(11).let { r -> generateSequence { val a = r.nextFloat() * 2 * PI; val d = .68f * sqrt(r.nextFloat()); Offset((cos(a) * d).toFloat(), (sin(a) * d).toFloat()) }.filter { it.y < .2f && !(it.y > -.3f && abs(it.x) < .64f) }.take(34).mapIndexed { k, p -> Triple(p, .7f + r.nextFloat() * 1.1f, 2f + k * 3.4f) }.toList() }

/** The still part: the night, in the colour of the look, and hills below. */
internal fun Modifier.sky(main: Color) = drawWithCache {
    val r = size.minDimension / 2; val mid = Offset(size.width / 2, size.height / 2); val top = Color(0xFF14112F); val low = lerp(Color(0xFF3A3078), main, .42f)
    val night = Brush.verticalGradient(0f to top, .55f to lerp(top, low, .55f), 1f to low); val inner = r - Rim.toPx() - 16.dp.toPx()
    val round = Path().apply { addOval(Rect(mid, inner)) }
    fun hill(y0: Float, y1: Float, y2: Float) = Path().apply { moveTo(mid.x - r, mid.y + r); lineTo(mid.x - r, mid.y + r * y0); cubicTo(mid.x - r * .35f, mid.y + r * y1, mid.x + r * .2f, mid.y + r * y2, mid.x + r, mid.y + r * y0); lineTo(mid.x + r, mid.y + r); close() }
    val far = hill(.5f, .2f, .62f); val near = hill(.42f, .72f, .36f)
    onDrawBehind {
        drawCircle(night, r, mid); drawCircle(Color.White.copy(alpha = .14f), r - .5.dp.toPx(), mid, style = Stroke(1.dp.toPx()))
        clipPath(round) { drawPath(far, Color(0xFF221C4C)); drawPath(near, Color(0xFF110E28)) }
        drawCircle(Color.White.copy(alpha = .09f), r - Rim.toPx(), mid, style = Stroke(28.dp.toPx()))
    }
}
/** What moves: the stars that are out, the light behind the moon, and the moon. It fills up over the first hour. */
internal fun DrawScope.ring(m: Float) {
    val r = size.minDimension / 2; val way = r - Rim.toPx(); val lap = maxOf(0f, ceil(m / 60) - 1); val part = (m / 60 - lap).coerceIn(0f, 1f)
    for ((p, s, from) in stars) { val a = ((m - from) / 3).coerceIn(0f, 1f); if (a > 0) drawCircle(Color.White.copy(alpha = a * (.45f + .27f * s)), s.dp.toPx(), center + p * r) }
    for (k in 0 until 12) { val a = k * PI / 6; val five = k % 3 == 0; drawCircle(Color.White.copy(alpha = if (five) .75f else .32f), (if (five) 2.2.dp else 1.4.dp).toPx(), center + Offset((sin(a) * way).toFloat(), (-cos(a) * way).toFloat())) }
    val wide = 28.dp.toPx(); val box = Size(way * 2, way * 2); val corner = center - Offset(way, way)
    if (lap > 0) drawCircle(Lilac.copy(alpha = .22f + .1f * lap), way, center, style = Stroke(wide))
    if (part > .002f) rotate(-90f) {
        val dim = Lilac.copy(alpha = if (lap > 0) .3f else .16f); val lit = Moonlight.copy(alpha = .82f); val e = part.coerceAtMost(.96f); val gap = (1 + e) / 2
        drawArc(Brush.sweepGradient(0f to dim, e * .45f to Lilac.copy(alpha = .55f), e * .75f to Color(0xC7F0B9CF), e to lit, gap to lit, gap to dim, 1f to dim, center = center), 0f, part * 360, false, corner, box, style = Stroke(wide, cap = StrokeCap.Round))
    }
    val a = m / 60 * 2 * PI; moon(center + Offset((sin(a) * way).toFloat(), (-cos(a) * way).toFloat()), 18.dp.toPx(), (m / 60).coerceIn(.1f, 1f))
}
/** [full] 0..1: how much of the moon is lit, from the right side on. */
private fun DrawScope.moon(p: Offset, q: Float, full: Float) {
    drawCircle(Moonlight.copy(alpha = .1f), q * 1.75f, p); drawCircle(Moonlight.copy(alpha = .16f), q * 1.35f, p); drawCircle(Color(0xFF4A4377), q, p)
    val w = abs(1 - 2 * full) * q; val light = Path().apply { addArc(Rect(p, q), -90f, 180f); if (w > .5f) arcTo(Rect(p.x - w, p.y - q, p.x + w, p.y + q), 90f, if (full < .5f) -180f else 180f, false) else lineTo(p.x, p.y - q); close() }
    drawPath(light, Moonlight); clipPath(light) { val s = Color(0x33A8875A); drawCircle(s, q * .22f, p + Offset(q * .42f, -q * .3f)); drawCircle(s, q * .15f, p + Offset(q * .5f, q * .34f)); drawCircle(s, q * .26f, p + Offset(-q * .28f, q * .22f)) }
    drawCircle(Moonlight.copy(alpha = .75f), q, p, style = Stroke(1.2.dp.toPx()))
}

/**
 * A finger on the ring turns the dial; it can go round more than once. In the middle and beside it the sheet moves as always.
 * With [free] a touch anywhere on the ring brings the moon there, otherwise it only moves along with the finger.
 */
internal suspend fun PointerInputScope.turning(spot: () -> Float, free: () -> Boolean, grab: () -> Unit, turn: (Float, Boolean) -> Unit, done: (Boolean) -> Unit) = awaitEachGesture {
    val d = awaitFirstDown(); val r = size.width / 2f; val mid = Offset(r, size.height / 2f); val way = r - Rim.toPx()
    fun minute(p: Offset): Float { val v = p - mid; return ((atan2(v.x, -v.y) / (2 * PI) * 60 + 60) % 60).toFloat() }
    val a = spot() / 60 * 2 * PI; val near = (d.position - mid - Offset((sin(a) * way).toFloat(), (-cos(a) * way).toFloat())).getDistance() < 36.dp.toPx()
    if (!near && abs((d.position - mid).getDistance() - way) > 25.dp.toPx()) return@awaitEachGesture
    d.consume(); grab(); var last = minute(d.position); var to = spot(); var moved = false
    try {
        if (!near && free()) { to = floor(maxOf(0f, to - .5f) / 60) * 60 + if (last < .5f) 60f else last; moved = true; turn(to, true) }
        while (true) {
            val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
            if ((e.position - d.position).getDistance() > viewConfiguration.touchSlop / 2) { moved = true; if ((e.position - mid).getDistance() > r * .2f) { val m = minute(e.position); to = (to + (m - last + 90) % 60 - 30).coerceIn(-28f, Longest + 28f); last = m; turn(to, false) } }
            e.consume(); if (!e.pressed) break
        }
    } finally { done(moved) }
}
