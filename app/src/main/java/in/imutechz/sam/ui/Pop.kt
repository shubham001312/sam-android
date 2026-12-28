package `in`.imutechz.sam.ui

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.Start
import `in`.imutechz.sam.me.Calm
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Where something stands on the screen, for what bursts out of it. Kept outside Compose: it changes with every scroll. */
class Spot { var at = Offset.Zero }
fun Modifier.spot(s: Spot) = onGloballyPositioned { s.at = it.boundsInRoot().center }

private val bright = listOf(Color(0xFFFFC94D), Color(0xFF7CE3FF), Color(0xFFFF8AB8), Color(0xFFB79BFF), Color(0xFF8BE3A4))
private val heart = Path().apply { moveTo(0f, .9f); cubicTo(-1.5f, -.15f, -.95f, -1.05f, -.42f, -.95f); cubicTo(-.15f, -.9f, 0f, -.65f, 0f, -.5f); cubicTo(0f, -.65f, .15f, -.9f, .42f, -.95f); cubicTo(.95f, -1.05f, 1.5f, -.15f, 0f, .9f); close() }
internal fun DrawScope.heart(p: Offset, s: Float, turn: Float, c: Color) = withTransform({ translate(p.x, p.y); rotate(turn, Offset.Zero); scale(s, s, Offset.Zero) }) { drawPath(heart, c) }
/** A music note: a head, a stem and a flag. */
internal fun DrawScope.note(p: Offset, s: Float, turn: Float, c: Color) = rotate(turn, p) {
    drawOval(c, Offset(p.x - s * .75f, p.y + s * .35f), Size(s * .95f, s * .7f)); drawLine(c, Offset(p.x + s * .12f, p.y + s * .65f), Offset(p.x + s * .12f, p.y - s), s * .17f, StrokeCap.Round); drawLine(c, Offset(p.x + s * .12f, p.y - s), Offset(p.x + s * .75f, p.y - s * .45f), s * .24f, StrokeCap.Round)
}

/** Small bursts for good moments. They lie over everything, catch no finger, and are gone in about a second. */
object Pop {
    internal enum class Kind { Hearts, Drops, Party }
    internal class Bit(val angle: Float, val speed: Float, val size: Float, val turn: Float, val colour: Color, val left: Boolean)
    internal class Shot(val id: Int, val kind: Kind, val at: Offset, val bits: List<Bit>, val long: Int)
    internal val shots = mutableStateListOf<Shot>(); private var n = 0
    private fun r() = Random.nextFloat()
    private fun fire(kind: Kind, at: Offset, many: Int, long: Int, size: Float, colours: List<Color>) {
        if (Calm.scaleFactor == 0f || shots.size > 3) return
        shots += Shot(++n, kind, at, List(many) { Bit(if (kind == Kind.Party) -PI.toFloat() * (.28f + .24f * r()) else (it + r()) / many * 2 * PI.toFloat(), .45f + .75f * r(), size * (.5f + .8f * r()), r() * 360, colours[it % colours.size], it % 2 == 0) }, long)
    }
    /** A song was liked. */
    fun hearts(s: Spot, tint: Color = Color(0xFFFF5C8F)) = fire(Kind.Hearts, s.at, 13, 1150, 9f, listOf(tint, androidx.compose.ui.graphics.lerp(tint, Color.White, .4f), Color.White))
    /** Something went right. */
    fun drops(s: Spot) = fire(Kind.Drops, s.at, 18, 800, 6f, bright)
    /** Something is finished: chalk pieces from both lower corners. */
    fun party() = fire(Kind.Party, Offset.Zero, 84, 2300, 8f, bright)
}
@Composable fun Pops() { for (s in Pop.shots) key(s.id) { Burst(s) } }
@Composable private fun Burst(s: Pop.Shot) {
    val t = remember { Animatable(0f) }; LaunchedEffect(Unit) { try { t.animateTo(1f, tween(s.long, easing = LinearEasing)) } finally { Pop.shots.remove(s) } }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val x = t.value; val b = x * s.long / 1000f; val fade = min(1f, (1 - x) * 2.6f)
        for (d in s.bits) { val c = d.colour.copy(alpha = fade); val z = d.size.dp.toPx(); when (s.kind) {
            // Hearts rise and sway.
            Pop.Kind.Hearts -> { val go = (1 - exp(-4f * b)) * 74.dp.toPx() * d.speed; val p = s.at + Offset(cos(d.angle) * go + sin(b * 6 + d.turn) * 7.dp.toPx() * b, sin(d.angle) * go * .8f - 95.dp.toPx() * b * d.speed); heart(p, z * (1 - .35f * x), sin(b * 5 + d.turn) * 22, c) }
            Pop.Kind.Drops -> { val go = (1 - exp(-5f * b)) * 66.dp.toPx() * d.speed; val p = s.at + Offset(cos(d.angle) * go, sin(d.angle) * go + 60.dp.toPx() * b * b); if (d.left) drawCircle(c, z * .55f * (1 - .5f * x), p) else drawCircle(c, z * .6f, p, style = Stroke(z * .28f * (1 - .5f * x))) }
            Pop.Kind.Party -> {
                val way = if (d.left) 1f else -1f; val push = size.height * 1.12f * d.speed.coerceAtMost(1.05f); val slow = (1 - exp(-1.9f * b)) / 1.9f
                val p = Offset(if (d.left) -8.dp.toPx() else size.width + 8.dp.toPx(), size.height * .86f) + Offset(way * cos(d.angle) * push * slow * 1.1f + sin(b * 5 + d.turn) * 9.dp.toPx(), sin(d.angle) * push * slow * 1.75f + size.height * .27f * b * b)
                // A piece that turns in the air shows its edge now and then.
                val flat = cos(b * 7 + d.turn); rotate(d.turn + b * 190 * way, p) { drawLine(c, p - Offset(z, 0f), p + Offset(z, 0f), z * (.18f + .55f * kotlin.math.abs(flat)), StrokeCap.Round) }
            }
        } }
    }
}

/** A new look flows over the screen from the finger: the old screen stays as a picture, and a hole in it grows. */
object Flow {
    internal class Old(val picture: ImageBitmap, val at: Offset)
    internal var old by mutableStateOf<Old?>(null); private var waits = false
    fun over(a: Start?, at: Offset, change: () -> Unit) {
        val v = a?.window?.decorView
        if (v == null || Build.VERSION.SDK_INT < 26 || Calm.scaleFactor == 0f || v.width < 1 || v.height < 1) return change()
        if (waits) return; if (old != null) { old = null; return change() }
        val b = runCatching { Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return change()
        waits = true
        runCatching { PixelCopy.request(a.window, b, { r -> waits = false; if (r == PixelCopy.SUCCESS && !a.isFinishing) old = Old(b.asImageBitmap(), at); change() }, Handler(Looper.getMainLooper())) }.onFailure { waits = false; change() }
    }
}
@Composable fun FlowCover() {
    val o = Flow.old ?: return; val edge = look.mark
    key(o) {
        val t = remember { Animatable(0f) }; val hole = remember { Path() }
        LaunchedEffect(Unit) { try {
            // Painting everything in the new look takes a moment. The hole waits for it, and never jumps over a slow picture.
            repeat(3) { withFrameNanos { } }; var had = 0f; var last = withFrameNanos { it }
            while (had < 1f) { val now = withFrameNanos { it }; had = min(1f, had + min(now - last, 40_000_000L) / 780e6f); last = now; t.snapTo(FastOutSlowInEasing.transform(had)) }
        } finally { if (Flow.old === o) Flow.old = null } }
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val x = t.value; if (x == 0f) { drawImage(o.picture); return@Canvas }; val far = hypot(maxOf(o.at.x, size.width - o.at.x), maxOf(o.at.y, size.height - o.at.y)) * 1.12f; val r = far * x
            // Never a perfect circle: it runs like paint.
            hole.reset(); for (k in 0..72) { val a = k / 72f * 2 * PI.toFloat(); val z = r * (1 + (1 - x) * (.07f * sin(3 * a + 1 + x * 4) + .045f * sin(7 * a + 2 - x * 6))); val q = Offset(o.at.x + cos(a) * z, o.at.y + sin(a) * z); if (k == 0) hole.moveTo(q.x, q.y) else hole.lineTo(q.x, q.y) }; hole.close()
            clipPath(hole, ClipOp.Difference) { drawImage(o.picture) }
            drawPath(hole, edge.copy(alpha = .9f * (1 - x)), style = Stroke(9.dp.toPx() * (1 - x) + 1f))
        }
    }
}
