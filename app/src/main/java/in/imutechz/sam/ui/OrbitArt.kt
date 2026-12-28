package `in`.imutechz.sam.ui

import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The six pictures of the quick actions, drawn for SAM in a box of 48 by 48. Each has its own small move: [p] goes from 0 to 1, and at both ends the picture rests. */
internal enum class Glyph { Mix, Dice, Mic, Moon, Book, Bell }

private const val Round1 = (2 * PI).toFloat()
/** Round like a drop, never quite a circle. [soft] is how far it is from one, [phase] turns the waves. */
internal fun Path.blob(c: Offset, r: Float, soft: Float, phase: Float) {
    for (k in 0..119) { val a = k / 120f * Round1; val z = r * (1 + soft * (sin(3 * a + phase) + .35f * sin(5 * a - phase * 1.4f))); val x = c.x + cos(a) * z; val y = c.y + sin(a) * z; if (k == 0) moveTo(x, y) else lineTo(x, y) }
    close()
}

// The thin line in the same colour smooths the edge: some phones fill a small path with rough steps.
private fun DrawScope.shape(p: Path, ink: Color) { drawPath(p, ink); drawPath(p, ink, style = Stroke(.7f, join = StrokeJoin.Round)) }
private val moon by lazy { val a = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(21.5f, 25.5f), 16f)) }; val b = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(29.5f, 19.5f), 13.6f)) }; Path.combine(PathOperation.Difference, a, b) }
private val bell by lazy { Path().apply { moveTo(24f, 8f); cubicTo(15.4f, 8f, 12.4f, 14f, 12.4f, 20.5f); cubicTo(12.4f, 28f, 9.6f, 30f, 8.2f, 32.6f); cubicTo(7.2f, 34.6f, 8.2f, 36f, 10f, 36f); lineTo(38f, 36f); cubicTo(39.8f, 36f, 40.8f, 34.6f, 39.8f, 32.6f); cubicTo(38.4f, 30f, 35.6f, 28f, 35.6f, 20.5f); cubicTo(35.6f, 14f, 32.6f, 8f, 24f, 8f); close() } }
private val page by lazy { Path().apply { moveTo(23f, 13.5f); cubicTo(19f, 10.4f, 12.5f, 9.6f, 7.4f, 10.6f); cubicTo(5.8f, 10.9f, 5f, 11.9f, 5f, 13.4f); lineTo(5f, 33f); cubicTo(5f, 34.8f, 6.2f, 35.5f, 7.8f, 35.3f); cubicTo(13f, 34.6f, 19f, 35.3f, 23f, 38.2f); close() } }
private val beam by lazy { Path().apply { moveTo(16.2f, 13.2f); lineTo(38.4f, 7.4f); cubicTo(39.8f, 7.1f, 40.8f, 7.9f, 40.8f, 9.3f); lineTo(40.8f, 14.4f); lineTo(16.2f, 20.8f); close() } }

private fun DrawScope.star(c: Offset, r: Float, ink: Color) { val s = Path().apply { moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r); quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close() }; drawPath(s, ink) }
private fun DrawScope.die(c: Offset, side: Float, turn: Float, body: Color, pip: Color, dots: Int) = rotate(turn, c) {
    drawRoundRect(body, Offset(c.x - side / 2, c.y - side / 2), Size(side, side), CornerRadius(side * .27f)); val d = side * .25f; val r = side * .095f
    if (dots % 2 == 1) drawCircle(pip, r, c); if (dots > 1) { drawCircle(pip, r, c + Offset(-d, -d)); drawCircle(pip, r, c + Offset(d, d)) }; if (dots > 3) { drawCircle(pip, r, c + Offset(d, -d)); drawCircle(pip, r, c + Offset(-d, d)) }
}

/** Draws [g] around [c], [size] pixels wide. [back] is the colour it stands on: what lies inside the white shapes has it too. */
internal fun DrawScope.glyph(g: Glyph, c: Offset, size: Float, p: Float, back: Color, alpha: Float = 1f) {
    if (alpha <= 0f || size <= 0f) return
    val ink = Color.White.copy(alpha = alpha); val half = lerp(back, Color.White, .62f).copy(alpha = alpha); val deep = back.copy(alpha = alpha); val rest = 1 - p
    withTransform({ translate(c.x - size / 2, c.y - size / 2); scale(size / 48, size / 48, Offset.Zero) }) { when (g) {
        Glyph.Mix -> {
            // Two notes that dance, with sparks that rise beside them.
            translate(0f, -4.5f * abs(sin(Round1 * p)) * rest) { rotate(11 * sin(2 * Round1 * p) * rest, Offset(26f, 26f)) {
                shape(beam, ink); drawLine(ink, Offset(17.9f, 16f), Offset(17.9f, 35f), 3.4f); drawLine(ink, Offset(39.1f, 11f), Offset(39.1f, 30f), 3.4f)
                rotate(-18f, Offset(13.4f, 35.4f)) { drawOval(ink, Offset(7.2f, 30.8f), Size(12.6f, 9.4f)) }; rotate(-18f, Offset(34.6f, 30.4f)) { drawOval(ink, Offset(28.4f, 25.8f), Size(12.6f, 9.4f)) }
            } }
            if (p > 0f && p < 1f) for ((x, y, late) in listOf(Triple(7f, 22f, 0f), Triple(45f, 20f, .15f), Triple(24f, 6f, .3f))) { val q = ((p - late) / .6f).coerceIn(0f, 1f); if (q > 0 && q < 1) drawCircle(half.copy(alpha = alpha * (1 - q)), 2.6f * (1 - q * .4f), Offset(x, y - 12 * q)) }
        }
        Glyph.Dice -> {
            val e = 1 - rest * rest * rest; val hop = 5f * sin(PI.toFloat() * p)
            die(Offset(34f, 14.5f - hop * .6f), 15.5f, 16 - 360 * e, half, deep, if (p > .15f && p < .7f) 1 else 2)
            die(Offset(19.5f, 28f - hop), 25f, -13 + 360 * e, ink, deep, if (p > .12f && p < .4f) 2 else if (p >= .4f && p < .7f) 4 else 5)
        }
        Glyph.Mic -> {
            val beat = 1 + .1f * sin(2 * Round1 * p) * rest
            scale(beat, beat, Offset(24f, 18f)) { drawRoundRect(ink, Offset(17.4f, 5f), Size(13.2f, 24.5f), CornerRadius(6.6f)); for (y in listOf(13f, 18f)) drawLine(deep.copy(alpha = alpha * .55f), Offset(21.4f, y), Offset(26.6f, y), 1.9f, StrokeCap.Round) }
            drawArc(ink, 8f, 164f, false, Offset(12.2f, 11.2f), Size(23.6f, 23.6f), style = Stroke(3.1f, cap = StrokeCap.Round)); drawLine(ink, Offset(24f, 35f), Offset(24f, 41f), 3.1f); drawLine(ink, Offset(18f, 42f), Offset(30f, 42f), 3.1f, StrokeCap.Round)
            // The voice runs out to both sides.
            for (late in listOf(0f, .3f)) { val q = ((p - late) / .7f).coerceIn(0f, 1f); val moving = q > 0 && q < 1; if (!moving && late > 0) continue; val r = 17.5f + if (moving) 7 * q else 0f; val a = if (moving) 1 - q else 1f
                for (s in listOf(-32f, 148f)) drawArc(half.copy(alpha = alpha * a), s, 64f, false, Offset(24 - r, 19 - r), Size(2 * r, 2 * r), style = Stroke(2.8f, cap = StrokeCap.Round)) }
        }
        Glyph.Moon -> {
            rotate(-24 * sin(Round1 * p) * rest, Offset(21.5f, 25.5f)) { shape(moon, ink) }
            val a = 1 + .55f * sin(2 * Round1 * p) * rest; val b = 1 - .55f * sin(2 * Round1 * p) * rest
            star(Offset(35f, 13f), 6.4f * a, half); star(Offset(41.5f, 25.5f), 3.8f * b, half); star(Offset(29.5f, 23f), 2.9f * b, half)
        }
        Glyph.Book -> {
            shape(page, ink); scale(-1f, 1f, Offset(24f, 24f)) { shape(page, ink) }
            for (y in listOf(18f, 24f)) { drawLine(deep.copy(alpha = alpha * .5f), Offset(9.6f, y - .8f), Offset(18.6f, y + 1f), 2.1f, StrokeCap.Round); drawLine(deep.copy(alpha = alpha * .5f), Offset(29.4f, y + 1f), Offset(38.4f, y - .8f), 2.1f, StrokeCap.Round) }
            // One page turns over from right to left.
            if (p > 0f && p < 1f) { val e = p * p * (3 - 2 * p); val s = -cos(PI.toFloat() * e); val up = sin(PI.toFloat() * e); scale(if (abs(s) < .03f) .03f else s, 1 + .1f * up, Offset(24f, 38f)) { shape(page, lerp(Color.White, back, .16f + .3f * up).copy(alpha = alpha)) } }
        }
        Glyph.Bell -> {
            val swing = 24 * sin(3 * Round1 * p) * rest * rest; val late = -15 * sin(3 * Round1 * p - .7f) * rest * rest * if (p > 0f) 1f else 0f
            rotate(swing, Offset(24f, 6f)) { drawCircle(ink, 2.7f, Offset(24f, 6.6f)); rotate(late, Offset(24f, 20f)) { drawArc(half, 0f, 180f, true, Offset(18.8f, 33.6f), Size(10.4f, 10.4f)) }; shape(bell, ink) }
            if (p > 0f && p < 1f) for (s in listOf(-28f, 152f)) drawArc(half.copy(alpha = alpha * sin(PI.toFloat() * p)), s, 56f, false, Offset(24 - 21f, 21 - 21f), Size(42f, 42f), style = Stroke(2.6f, cap = StrokeCap.Round))
        }
    } }
}
