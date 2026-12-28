package `in`.imutechz.sam.play

import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.me.FitText
import kotlinx.coroutines.delay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.me.Calm
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.heart
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** The song's line in the big player. The person chooses one in Themes. */
internal enum class SongLine(val key: String, val label: String) { Classic("classic", "Classic"), Wave("wave", "Wave"), Plain("plain", "Simple"), String("string", "Guitar string"), Pulse("pulse", "Heartbeat");
    companion object { val now: SongLine get() = Store["songLine"].let { k -> entries.firstOrNull { it.key == k } ?: Classic } }
}
/** Seconds that run while [on], thirty times a second: enough for a small line, and it saves the battery. */
@Composable internal fun running(on: Boolean): State<Float> { val t = remember { mutableFloatStateOf(0f) }
    if (on && Calm.scaleFactor != 0f) LaunchedEffect(Unit) { var last = 0L; while (true) { delay(24); withFrameNanos { ns -> if (last != 0L) t.floatValue = (t.floatValue + ((ns - last) / 1e9f).coerceAtMost(.1f)) % 3600f; last = ns } } }
    return t
}
private const val TURN = (2 * PI).toFloat()

/** What a line needs, made once for its size. */
internal class LineKit(val dp: Float) {
    val path = Path(); val thick = Stroke(4.5f * dp, cap = StrokeCap.Round, join = StrokeJoin.Round); val thin = Stroke(2.4f * dp, cap = StrokeCap.Round, join = StrokeJoin.Round)
}
/** Draws [style]: [part] of the song is over, [t] are running seconds, [life] is 1 while it plays and 0 when it stands, [grip] is 1 under a finger. */
internal fun DrawScope.songLine(style: SongLine, k: LineKit, part: Float, t: Float, life: Float, grip: Float, tint: Color) {
    val u = k.dp; val y = size.height / 2; val edge = 9 * u; val x = edge + (size.width - 2 * edge) * part; val faint = Color.White.copy(alpha = .26f); val p = k.path; val left = 2.5f * u; val right = size.width - 2.5f * u
    fun rest(from: Float) { if (from < right) drawLine(faint, Offset(from, y), Offset(right, y), 4.5f * u, StrokeCap.Round) }
    fun knob(r: Float) = drawCircle(Color.White, r * u, Offset(x, y))
    when (style) {
        SongLine.Classic -> { val h = 6 * u; val round = CornerRadius(h / 2); drawRoundRect(Color(0x47FFFFFF), Offset(0f, y - h / 2), Size(size.width, h), round); drawRoundRect(Color.White, Offset(0f, y - h / 2), Size(x, h), round); knob(9f + 2 * grip) }
        SongLine.Wave -> { rest(x + 13 * u); p.reset(); p.moveTo(left, y); val long = 32 * u; val high = 4.4f * u * life; var z = left; while (z < x) { z = minOf(z + 2.5f * u, x); val calm = minOf(1f, (z - left) / long, (x - z) / (long * .8f)); p.lineTo(z, y + high * calm * sin(TURN * (z / long - t * .7f))) }; drawPath(p, tint, style = k.thick); knob(8f + 3.5f * grip) }
        SongLine.Plain -> { val h = (6 + 6 * grip) * u; val round = CornerRadius(h / 2); drawRoundRect(faint, Offset(0f, y - h / 2), Size(size.width, h), round); drawRoundRect(tint, Offset(0f, y - h / 2), Size(maxOf(x, h), h), round)
            // A lighter stretch runs through what was played, once in three seconds.
            val run = (t / 3f % 1f) * (x + 90 * u) - 45 * u; val a = maxOf(run - 24 * u, h / 2); val b = minOf(run + 24 * u, x - h / 2); if (life > 0f && b > a) drawLine(Color.White.copy(alpha = .5f * life), Offset(a, y), Offset(b, y), h * .5f, StrokeCap.Round)
            if (grip > 0f) knob(11 * grip) }
        SongLine.String -> { rest(x + 9 * u)
            // Plucked again and again: it swings wide and grows calm. Seen as fast as it is, a string is two curves and what lies between.
            val since = t % 1.9f; val high = 7.5f * u * life * exp(-1.5f * since); for (side in -1..1) { if (side != 0 && high < .3f * u) continue; p.reset(); p.moveTo(left, y); var z = left; while (z < x) { z = minOf(z + 3 * u, x); val q = (z - left) / maxOf(1f, x - left); p.lineTo(z, y + side * high * sin(TURN / 2 * 3 * q) * (.75f + .25f * cos(t * 21))) }; drawPath(p, tint.copy(alpha = if (side == 0) 1f else .5f), style = k.thin) }
            val w = (6 + 2 * grip) * u; val h = (22 + 8 * grip) * u; drawRoundRect(Color.White, Offset(x - w / 2, y - h / 2), Size(w, h), CornerRadius(w / 2)) }
        SongLine.Pulse -> { rest(x + 14 * u); p.reset(); p.moveTo(left, y); val long = 62 * u; val high = 11 * u * life; var from = left + 8 * u; while (from + long * .5f < x - 6 * u) { val a = from; p.lineTo(a, y); p.lineTo(a + 5 * u, y - high * .28f); p.lineTo(a + 9 * u, y); p.lineTo(a + 13 * u, y + high * .3f); p.lineTo(a + 18 * u, y - high); p.lineTo(a + 23 * u, y + high * .62f); p.lineTo(a + 27 * u, y); from += long }; p.lineTo(x, y); drawPath(p, tint, style = k.thin)
            // The heart at its end beats: two knocks, a rest.
            val b = t * 1.15f % 1f; val beat = life * (exp(-60 * (b - .1f) * (b - .1f)) + .7f * exp(-60 * (b - .34f) * (b - .34f))); heart(Offset(x, y), (10 + 2.6f * beat + 3 * grip) * u, 0f, lerp(tint, Color.White, 1 - .25f * beat)) }
    }
}

/** All lines, alive, to choose one. For Themes. */
@Composable internal fun LineChoice() { val now = SongLine.now; val t = running(!Player.open && !Player.filled); val tint = lerp(Color.White, look.main, .42f)
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { for (two in listOf(SongLine.entries.take(1)) + SongLine.entries.drop(1).chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { for (s in two) { val on = s == now; val shape = RoundedCornerShape(22.dp); val ring = animateFloatAsState(if (on) 1f else 0f, tween(260), label = "line")
        Column(Modifier.weight(1f).semantics { selected = on }.tap(role = Role.RadioButton, shape = shape) { Store["songLine"] = s.key }.background(Color(0xFF1D1C22), shape).border(2.5.dp, look.link.copy(alpha = ring.value), shape).padding(start = 15.dp, end = 15.dp, top = 10.dp, bottom = 13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.fillMaxWidth().height(46.dp).drawWithCache { val k = LineKit(density); onDrawBehind { songLine(s, k, .62f, t.value, if (Calm.scaleFactor == 0f) 0f else 1f, 0f, tint) } }) {}
            Spacer(Modifier.height(4.dp)); FitText(s.label, 13.5.sp, Modifier.fillMaxWidth(), Color.White, Type.small) } }
    } }
}
