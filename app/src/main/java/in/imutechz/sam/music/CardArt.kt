package `in`.imutechz.sam.music

import android.graphics.Bitmap
import android.graphics.Canvas
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** The designs of a share card. [mood] and [back] are what a design looks best with, [backs] what also suits it; [spots] are free places for stickers on a Story: x, y, turn. */
internal class Design(val name: String, val mood: Int, val back: Int, val backs: List<Int>, val spots: List<FloatArray>, val draw: Pen.() -> Unit)
private fun at(vararg v: Float) = floatArrayOf(*v)
internal val designs = listOf(
    Design("Vinyl", 0, 1, listOf(0, 1, 2, 4, 5, 6), listOf(at(.13f, .59f, -12f), at(.86f, .67f, 14f)), Pen::vinyl),
    Design("Loud", 3, 2, listOf(1, 2, 4, 6), listOf(at(.2f, .665f, -10f)), Pen::loud),
    Design("Tape", 7, 4, listOf(0, 1, 4, 5), listOf(at(.88f, .14f, 12f), at(.13f, .74f, -12f)), Pen::tape),
    Design("Desktop", 4, 3, listOf(0, 1, 3, 5), listOf(at(.88f, .14f, 10f), at(.84f, .81f, -12f)), Pen::desktop),
    Design("Chrome", 1, 1, listOf(0, 1), listOf(at(.14f, .15f, -10f), at(.87f, .5f, 12f)), Pen::chrome),
    Design("Scrap", 2, 2, listOf(1, 2, 3, 5, 6), listOf(at(.86f, .16f, 14f), at(.13f, .44f, -14f)), Pen::scrap),
    Design("Receipt", 6, 1, listOf(1, 2, 3, 5, 6), listOf(at(.88f, .15f, 14f), at(.1f, .8f, -14f)), Pen::receipt),
    Design("Booth", 0, 2, listOf(1, 2, 3, 6), listOf(at(.48f, .13f, 10f)), Pen::booth),
    Design("Player", 0, 0, listOf(0, 1), listOf(at(.87f, .13f, 12f), at(.12f, .83f, -12f)), Pen::player),
)
internal fun moodFor(k: Card, u: Hues) = moodOf(if (k.mood < 0) designs[k.design].mood else k.mood, u)
/** Draws the whole card [px] pixels wide on [c]. The one place where the screen and the saved picture come from. */
internal fun paintCard(c: Canvas, px: Int, k: Card, s: Stuff, link: String, sticks: Boolean) {
    val d = designs[k.design]; c.save(); c.scale(px / CARD, px / CARD)
    val q = Pen(c, k, s, moodFor(k, s.hues), link, px); q.ground(if (k.back < 0) d.back else k.back); d.draw(q); q.grain()
    if (sticks) for (x in k.sticks) stick(c, x, k.form.h.toFloat(), s.fonts); c.restore()
}
internal fun cardPicture(px: Int, k: Card, s: Stuff, link: String, sticks: Boolean): Bitmap = Bitmap.createBitmap(px, (px * k.form.h / CARD).toInt(), Bitmap.Config.ARGB_8888).also { paintCard(Canvas(it), px, k, s, link, sticks) }

/** Only the ground of a card, for choosing one. */
internal fun groundPicture(px: Int, kind: Int, mood: Mood, s: Stuff): Bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { val c = Canvas(it); c.scale(px / CARD, px / CARD); Pen(c, Card(form = Form.Square), s, mood, "", px).ground(kind) }

internal const val PAPER = 0xFFFBF5E8.toInt(); internal const val INKED = 0xFF1B1720.toInt()
internal fun mins(s: Int) = "${s / 60}:" + (s % 60).toString().padStart(2, '0')
internal fun hours(s: Int) = if (s >= 3600) "${s / 3600} h ${s / 60 % 60} min" else "${max(1, s / 60)} min"
internal fun up(t: String) = t.uppercase(Locale.ROOT)
