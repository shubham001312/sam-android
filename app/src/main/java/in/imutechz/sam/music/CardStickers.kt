package `in`.imutechz.sam.music

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Stickers, drawn by SAM. Each lives in a square from -50 to 50 and gets a white cut edge, like one from a sheet. */
internal class Sticker(val name: String, val edge: Path, val art: (Canvas, Fonts) -> Unit)

private fun q(c: Int, w: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c; if (w > 0) { style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND } }
private fun path(f: Path.() -> Unit) = Path().apply(f)
private fun c(v: Long) = v.toInt()
private val INK = c(0xFF1B1720)
/** A ring of [n] points between two distances; [soft] rounds it. */
private fun star(n: Int, far: Float, near: Float, turn: Float = -90f) = path { for (k in 0 until 2 * n) { val a = (turn + k * 180f / n) * PI.toFloat() / 180; val r = if (k % 2 == 0) far else near; if (k == 0) moveTo(cos(a) * r, sin(a) * r) else lineTo(cos(a) * r, sin(a) * r) }; close() }
private fun petals(n: Int, d: Float, r: Float) = path { for (k in 0 until n) { val a = k * 2 * PI.toFloat() / n; addCircle(cos(a) * d, sin(a) * d, r, Path.Direction.CW) }; addCircle(0f, 0f, d, Path.Direction.CW) }.let { val o = Path(); for (k in 0 until n) { val a = k * 2 * PI.toFloat() / n; o.op(path { addCircle(cos(a) * d, sin(a) * d, r, Path.Direction.CW) }, Path.Op.UNION) }; o.op(path { addCircle(0f, 0f, d, Path.Direction.CW) }, Path.Op.UNION); o }
private fun word(cv: Canvas, f: Fonts, t: String, x: Float, y: Float, w: Float, most: Float, color: Int, wdth: Int = 100) { val p = q(color); p.typeface = f.wide; if (Build.VERSION.SDK_INT >= 26) p.fontVariationSettings = "'wdth' $wdth"; p.textAlign = Paint.Align.CENTER; p.textSize = most; val a = p.measureText(t); if (a > w) p.textSize = most * w / a; cv.drawText(t, x, y + p.textSize * .35f, p) }
private fun pill(w: Float, h: Float, r: Float) = path { addRoundRect(RectF(-w, -h, w, h), r, r, Path.Direction.CW) }
private fun badge(name: String, shape: Path, back: Int, art: (Canvas, Fonts) -> Unit) = Sticker(name, shape) { cv, f -> cv.drawPath(shape, q(back)); art(cv, f) }

private val heart = path { moveTo(0f, 42f); cubicTo(-70f, -4f, -48f, -48f, -21f, -44f); cubicTo(-8f, -42f, 0f, -30f, 0f, -22f); cubicTo(0f, -30f, 8f, -42f, 21f, -44f); cubicTo(48f, -48f, 70f, -4f, 0f, 42f); close() }
private val flame = path { moveTo(2f, -48f); cubicTo(8f, -30f, 34f, -18f, 34f, 12f); cubicTo(34f, 34f, 18f, 47f, 0f, 47f); cubicTo(-18f, 47f, -34f, 34f, -34f, 12f); cubicTo(-34f, -4f, -24f, -12f, -20f, -26f); cubicTo(-12f, -20f, -9f, -14f, -8f, -8f); cubicTo(2f, -18f, 5f, -32f, 2f, -48f); close() }
private val bolt = path { moveTo(12f, -48f); lineTo(-32f, 8f); lineTo(-5f, 8f); lineTo(-14f, 48f); lineTo(32f, -12f); lineTo(5f, -12f); close() }
private val sparkle = path { moveTo(0f, -48f); quadTo(6f, -6f, 40f, 0f); quadTo(6f, 6f, 0f, 48f); quadTo(-6f, 6f, -40f, 0f); quadTo(-6f, -6f, 0f, -48f); close() }
private val cherry = path { addCircle(-20f, 24f, 20f, Path.Direction.CW); addCircle(22f, 28f, 18f, Path.Direction.CW) }
private val phones = path { addArc(RectF(-38f, -42f, 38f, 34f), 180f, 180f) }
private val cups = path { addRoundRect(RectF(-47f, -8f, -24f, 34f), 11f, 11f, Path.Direction.CW); addRoundRect(RectF(24f, -8f, 47f, 34f), 11f, 11f, Path.Direction.CW) }
private fun thick(p: Path, w: Float) = Path().also { q(0, w).getFillPath(p, it) }

internal val stickers = listOf(
    Sticker("Heart", heart) { cv, _ -> cv.drawPath(heart, q(Color.BLACK).apply { shader = RadialGradient(-14f, -20f, 80f, c(0xFFFF7BAC), c(0xFFE3124F), Shader.TileMode.CLAMP) }); cv.save(); cv.rotate(-38f, -22f, -24f); cv.drawOval(-31f, -30f, -13f, -20f, q(clear(Color.WHITE, .85f))); cv.restore() },
    Sticker("Smile", path { addCircle(0f, 0f, 46f, Path.Direction.CW) }) { cv, _ -> cv.drawCircle(0f, 0f, 46f, q(c(0xFFFFD91F))); cv.drawOval(-21f, -23f, -9f, -1f, q(INK)); cv.drawOval(9f, -23f, 21f, -1f, q(INK)); cv.drawPath(path { moveTo(-28f, 8f); quadTo(-18f, 32f, 0f, 32f); quadTo(18f, 32f, 28f, 8f) }, q(INK, 6f)); cv.drawLine(-33f, 7f, -24f, 9f, q(INK, 5f)); cv.drawLine(33f, 7f, 24f, 9f, q(INK, 5f)) },
    Sticker("Fire", flame) { cv, _ -> cv.drawPath(flame, q(c(0xFFFF4B1F))); cv.save(); cv.translate(1f, 15f); cv.scale(.62f, .66f); cv.drawPath(flame, q(c(0xFFFFA51F))); cv.restore(); cv.save(); cv.translate(1f, 27f); cv.scale(.32f, .38f); cv.drawPath(flame, q(c(0xFFFFF0A6))); cv.restore() },
    Sticker("Sparkle", sparkle) { cv, _ -> cv.drawPath(sparkle, q(Color.BLACK).apply { shader = android.graphics.LinearGradient(-30f, -45f, 30f, 45f, intArrayOf(c(0xFFFFFFFF), c(0xFFB9A8FF), c(0xFF6A5BFF), c(0xFFFF9BE8), c(0xFFFFFFFF)), null, Shader.TileMode.CLAMP) }); cv.drawPath(sparkle, q(c(0xFF3A2A9E), 2.4f)) },
    petals(8, 28f, 15f).let { g -> Sticker("Daisy", g) { cv, _ -> cv.drawPath(g, q(Color.WHITE)); for (k in 0..7) { cv.save(); cv.rotate(k * 45f + 22.5f); cv.drawLine(16f, 0f, 27f, 0f, q(c(0xFFD9D2EC), 2.4f)); cv.restore() }; cv.drawCircle(0f, 0f, 15f, q(c(0xFFFFB800))); cv.drawPath(g, q(c(0xFFBFB2E4), 1.8f)) } },
    Sticker("Bolt", bolt) { cv, _ -> cv.drawPath(bolt, q(c(0xFFFFE11F))); cv.drawPath(bolt, q(INK, 4.5f)) },
    Sticker("Cherry", path { addPath(cherry); addPath(thick(path { moveTo(-20f, 6f); quadTo(-10f, -28f, 14f, -42f); moveTo(22f, 12f); quadTo(26f, -20f, 14f, -42f) }, 6f)); addOval(RectF(12f, -46f, 44f, -26f), Path.Direction.CW) }) { cv, _ -> cv.drawPath(path { moveTo(-20f, 6f); quadTo(-10f, -28f, 14f, -42f); moveTo(22f, 12f); quadTo(26f, -20f, 14f, -42f) }, q(c(0xFF2E6B2F), 5f)); cv.drawOval(12f, -46f, 44f, -26f, q(c(0xFF4FA83D))); cv.drawPath(cherry, q(c(0xFFDB1236))); cv.drawCircle(-27f, 16f, 5f, q(clear(Color.WHITE, .85f))); cv.drawCircle(16f, 21f, 4.5f, q(clear(Color.WHITE, .85f))) },
    Sticker("Headphones", path { addPath(thick(phones, 11f)); addPath(cups) }) { cv, _ -> cv.drawPath(phones, q(INK, 11f)); cv.drawPath(phones, q(c(0xFFFF5FA8), 5f)); cv.drawPath(cups, q(c(0xFFFF5FA8))); cv.drawPath(cups, q(INK, 4f)); cv.drawLine(-36f, 4f, -36f, 20f, q(Color.WHITE, 4f)); cv.drawLine(36f, 4f, 36f, 20f, q(Color.WHITE, 4f)) },
    Sticker("Disco", path { addCircle(0f, 6f, 41f, Path.Direction.CW); addRect(-3f, -50f, 3f, -34f, Path.Direction.CW) }) { cv, _ -> cv.drawLine(0f, -48f, 0f, -34f, q(INK, 3.5f)); cv.save(); cv.clipPath(path { addCircle(0f, 6f, 41f, Path.Direction.CW) }); cv.drawColor(c(0xFF3B2F6B)); val t = intArrayOf(c(0xFFFF8AD8), c(0xFF9BE8FF), c(0xFFFFFFFF), c(0xFFB79BFF), c(0xFF7F6BE0), c(0xFFFFE08A)); for (y in 0..7) { val a = (y - 3.5f) * 21 * PI.toFloat() / 180; val yy = 6 + 41 * sin(a); val r = 41 * cos(a); for (x in 0..7) { val b = (x - 3.5f) * 22 * PI.toFloat() / 180; val w = 7.2f * cos(b) * max(.3f, cos(a)); val h = 6f * cos(a); cv.drawRect(r * sin(b) - w, yy - h, r * sin(b) + w, yy + h, q(t[(x * 5 + y * 7 + x * y) % 6])) } }; cv.restore(); cv.save(); cv.translate(-14f, -10f); cv.scale(.34f, .34f); cv.drawPath(sparkle, q(Color.WHITE)); cv.restore() },
    badge("On repeat", path { addCircle(0f, 0f, 47f, Path.Direction.CW) }, INK) { cv, f -> val ring = path { addCircle(0f, 0f, 33f, Path.Direction.CW) }; val p = q(c(0xFFCBFF2E)); p.typeface = f.wide; p.textSize = 12.4f; if (Build.VERSION.SDK_INT >= 26) p.fontVariationSettings = "'wdth' 110"; val t = "ON REPEAT * ON REPEAT * "; p.letterSpacing = 0f; val need = 2 * PI.toFloat() * 33; p.letterSpacing = (need - p.measureText(t)) / t.length / p.textSize; cv.drawTextOnPath(t, ring, 0f, 0f, p); cv.drawArc(RectF(-15f, -15f, 15f, 15f), -60f, 285f, false, q(c(0xFFCBFF2E), 5f)); cv.drawPath(path { moveTo(4f, -24f); lineTo(17f, -13f); lineTo(1f, -6f); close() }, q(c(0xFFCBFF2E))) },
    star(16, 49f, 40f).let { g -> badge("No skips", g, c(0xFFFF3FA4)) { cv, f -> word(cv, f, "NO", 0f, -13f, 60f, 30f, Color.WHITE, 120); word(cv, f, "SKIPS", 0f, 14f, 68f, 26f, Color.WHITE, 90) } },
    pill(49f, 24f, 24f).let { g -> badge("Ten out of ten", g, c(0xFFCBFF2E)) { cv, f -> word(cv, f, "10/10", 0f, 0f, 82f, 34f, INK, 110) } },
    path { addPath(pill(49f, 20f, 8f)) }.let { g -> badge("Main character", g, c(0xFF6A3BFF)) { cv, f -> word(cv, f, "MAIN", 0f, -8f, 80f, 15f, c(0xFFFFE11F), 140); word(cv, f, "CHARACTER", 0f, 8f, 88f, 17f, Color.WHITE, 100) } },
    path { addRoundRect(RectF(-49f, -30f, 49f, 18f), 16f, 16f, Path.Direction.CW); moveTo(-28f, 14f); lineTo(-34f, 38f); lineTo(-8f, 16f); close() }.let { g -> badge("Me at 3 am", g, c(0xFF2457FF)) { cv, f -> word(cv, f, "me at 3 am", 0f, -6f, 84f, 22f, Color.WHITE, 70) } },
)

private val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clear(Color.BLACK, .3f); style = Paint.Style.FILL_AND_STROKE; strokeWidth = 9f; strokeJoin = Paint.Join.ROUND }
/** Draws one sticker on a card that is 1080 wide and [h] high. */
internal fun stick(cv: Canvas, s: Stick, h: Float, f: Fonts) { val d = stickers.getOrNull(s.kind) ?: return; cv.save(); cv.translate(s.x * CARD, s.y * h); cv.rotate(s.turn); val z = s.size * CARD / 100; cv.scale(z, z); sticker(cv, d, f); cv.restore() }
internal fun sticker(cv: Canvas, d: Sticker, f: Fonts) {
    cv.save(); cv.translate(0f, 3f); cv.drawPath(d.edge, Paint(soft).apply { maskFilter = BlurMaskFilter(4f, BlurMaskFilter.Blur.NORMAL) }); cv.restore()
    cv.drawPath(d.edge, q(Color.WHITE, 9f)); cv.drawPath(d.edge, q(Color.WHITE)); d.art(cv, f)
}
