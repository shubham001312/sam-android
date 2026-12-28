package `in`.imutechz.sam.ui

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.music.knownTongues
import `in`.imutechz.sam.music.Fronts
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.Net
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableIntStateOf
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.R
import `in`.imutechz.sam.feed.Deck
import `in`.imutechz.sam.me.Calm
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** What happens when SAM's logo is held: the screen is drawn into the swirl like water, the swirl bursts, and the screen comes back out of it. */
object Whirl {
    var on by mutableStateOf(false); private set
    /** Seconds since it began. Read only where things are drawn. */
    internal val time = Animatable(0f)
    /** Where the logo stands, and which way round it goes this time. */
    internal var from = Offset.Zero; internal var way = 1f
    internal class Drop(val angle: Float, val speed: Float, val size: Float, val kind: Int, val colour: Int, val life: Float)
    internal var drops: List<Drop> = emptyList(); internal var notes = false
    /** The middle of the open quick actions was tapped: the whirl follows when they are gone. */
    internal var next = false
    /** Counts the whirls, for what draws itself anew after one. */
    var turns by mutableIntStateOf(0); private set
    internal const val In = .95f; internal const val Burst = 1.55f; internal const val Out = .85f; internal const val End = 3f
    fun go() { if (on || Orbit.on) return; val still = Calm.scaleFactor == 0f; job(still); if (still) return; way = -way; notes = Player.playing; drops = List(90) { Drop(Random.nextFloat() * 6.2832f, .25f + Random.nextFloat() * 1.05f, 5f + Random.nextFloat() * Random.nextFloat() * 24f, it % 4, it % 6, .75f + Random.nextFloat() * .7f) }; on = true }
    internal suspend fun play() { time.snapTo(0f); time.animateTo(End, tween((End * 1000).toInt(), easing = LinearEasing)); on = false }
    internal fun stop() { on = false; turns++ }
    /** It isn't only for show: the swirl takes the old page and brings a new one. Music gets songs of another mood each time, Study other videos, the Feed other Shorts. */
    private fun job(still: Boolean) {
        Store["logoHold"] = "1"; if (!Net.online) return Toast.say("No internet. New songs and videos come when you are online.")
        val at = Nav.here.path; val part = when { at == "feed" -> "feed"; at.startsWith("music") -> "music"; at == "piku" -> ""; else -> "home" }
        when (part) { "music" -> if (!Fronts.busy) Fronts.refresh(knownTongues(), true); "home" -> { found = null; fresh++ }; "feed" -> Deck.wish = true }
        if (part != "music" && at != "home") return
        main.launch {
            if (!still) delay((End * 1000).toLong())
            val say = if (part == "music") { withTimeoutOrNull(15_000) { snapshotFlow { Fronts.busy }.first { !it } }; if (Fronts.failed || Fronts.busy) null else (Fronts.brought ?: "New songs") + " for you" }
                else if (withTimeoutOrNull(1000) { snapshotFlow { found }.first { it != null } } == true) "New videos for you" else "No other videos right now"
            if (say != null && Nav.here.path == at && !Orbit.on) Toast.say(say)
        }
    }
    /** Study's page shows other videos each time this grows. */
    var fresh by mutableIntStateOf(0); private set
    /** Whether it had others to show; null until it has looked. */
    var found by mutableStateOf<Boolean?>(null)

    /** How much the screen is turned (radians in the middle) and how much of it is already gone, 0 to 1. A little under 0 it is larger than usual. */
    internal fun twist(t: Float): Float = way * if (t < In) { val x = t / In; 11f * x * x * x } else if (t < Burst) 11f else { val x = ((t - Burst) / Out).coerceAtMost(1f); -8f * (1 - x) * (1 - x) * (1 - x) }
    internal fun gone(t: Float): Float = if (t < In) { val x = t / In; x * x * x * x } else if (t < Burst) 1f else { val x = ((t - Burst) / Out).coerceAtMost(1f) - 1; 1 - (1 + 2.1f * x * x * x + 1.1f * x * x) }
    internal fun wave(t: Float): Float = if (t < Burst) 0f else ((t - Burst) / 1.05f).coerceAtMost(1f)
}

private const val Water = """
uniform shader page; uniform float2 size; uniform float2 mid; uniform float twist; uniform float gone; uniform float wave;
half4 at(float2 p) { return p.x < 0.0 || p.y < 0.0 || p.x >= size.x || p.y >= size.y ? half4(0.0) : page.eval(p); }
half4 main(float2 p) {
  float2 d = p - mid; float n = length(d) / (length(size) * 0.5);
  float a = twist * exp(-2.3 * n); float s = sin(a); float c = cos(a);
  float ripple = wave > 0.0 && wave < 1.0 ? sin((n - wave * 1.2) * 34.0) * exp(-pow((n - wave * 1.2) * 7.0, 2.0)) * 0.07 * (1.0 - wave) : 0.0;
  float2 q = float2(c * d.x - s * d.y, s * d.x + c * d.y) * (1.0 + ripple) / max(1.0 - gone, 0.0005);
  float split = 0.022 * min(abs(twist) / 5.0, 1.0) + abs(ripple) * 0.5;
  half4 g = at(mid + q); half4 r = at(mid + q * (1.0 + split)); half4 b = at(mid + q * (1.0 - split));
  float deep = mix(1.0, smoothstep(0.0, 0.42, n), min(abs(twist) / 6.0, 1.0));
  return half4(half3(r.r, g.g, b.b) * half(deep), max(g.a, max(r.a, b.a)));
}"""
@RequiresApi(33) private class Pool { val shader = RuntimeShader(Water) }

/** Lies over the page while the logo plays, and costs nothing otherwise. */
@Composable fun Modifier.whirl(): Modifier {
    if (!Whirl.on) return this
    val back = lerp(Color(0xFF05040A), look.mark, .1f); val pool = remember { if (Build.VERSION.SDK_INT >= 33) runCatching { Pool() }.getOrNull() else null }
    return drawBehind { drawRect(back) }.graphicsLayer {
        val t = Whirl.time.value; val gone = Whirl.gone(t); val twist = Whirl.twist(t); alpha = if (gone > .985f) 0f else 1f
        if (Build.VERSION.SDK_INT >= 33 && pool != null && size.width > 0) {
            pool.shader.setFloatUniform("size", size.width, size.height); pool.shader.setFloatUniform("mid", size.width / 2, size.height * .46f); pool.shader.setFloatUniform("twist", twist); pool.shader.setFloatUniform("gone", min(gone, .999f)); pool.shader.setFloatUniform("wave", Whirl.wave(t))
            renderEffect = RenderEffect.createRuntimeShaderEffect(pool.shader, "page").asComposeRenderEffect()
        } else { val k = (1 - gone).coerceAtLeast(.001f); scaleX = k; scaleY = k; rotationZ = twist * 34; if (t in .01f..Whirl.Burst + Whirl.Out) { clip = true; shape = androidx.compose.foundation.shape.RoundedCornerShape(40.dp) } }
    }
}

private fun soft(x: Float): Float { val y = x.coerceIn(0f, 1f); return y * y * (3 - 2 * y) }
/** The swirl in the middle, the word, and the drops. */
@Composable fun Whirlpool() {
    if (!Whirl.on) return
    val view = LocalView.current; val l = look
    val paints = remember(l) { listOf(l.mark, l.main, Color(0xFFFFC94D), Color(0xFF7CE3FF), Color(0xFFFF8AB8), Color(0xFFB79BFF)) }
    LaunchedEffect(Unit) {
        // Ticks that come closer together, then one strong knock.
        launch { var at = 0L; for (n in listOf(60, 190, 180, 150, 120, 95, 70, 50)) { at += n; delay(n.toLong()); view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }; delay((Whirl.Burst * 1000).toLong() - at); view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
        try { Whirl.play() } finally { Whirl.stop() }
    }
    Box(Modifier.fillMaxSize().clearAndSetSemantics { }.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }) {
        Canvas(Modifier.fillMaxSize()) {
            val t = Whirl.time.value; val mid = Offset(size.width / 2, size.height * .46f); val far = size.minDimension
            // The light around the swirl grows until it bursts.
            val glow = if (t < Whirl.Burst) soft((t - .3f) / 1f) else 1 - soft((t - Whirl.Burst) / .4f)
            if (glow > 0) { val r = far * (.35f + .25f * glow); drawCircle(Brush.radialGradient(listOf(l.mark.copy(alpha = .55f * glow), Color.Transparent), mid, r), r, mid) }
            val b = t - Whirl.Burst; if (b < 0) return@Canvas
            if (b < .7f) for (k in 0..1) { val x = ((b - k * .09f) / .6f).coerceIn(0f, 1f); if (x > 0 && x < 1) drawCircle(paints[k].copy(alpha = (1 - x) * .9f), far * 1.1f * (1 - (1 - x) * (1 - x)), mid, style = Stroke((22 - 14 * k).dp.toPx() * (1 - x))) }
            for (d in Whirl.drops) {
                val x = b / d.life; if (x >= 1) continue
                // Thrown out, slowed by the air, then falling.
                val go = d.speed * far * (1 - exp(-3.4f * b)) * .95f; val spin = d.angle + Whirl.way * .9f * (1 - exp(-3f * b))
                val p = Offset(mid.x + cos(spin) * go, mid.y + sin(spin) * go + far * .75f * b * b); val c = paints[d.colour].copy(alpha = min(1f, (1 - x) * 2.2f)); val s = d.size.dp.toPx() * (1 - .45f * x)
                if (Whirl.notes && d.kind < 3) note(p, s * .95f, d.angle * 57 + b * 120 * (d.kind - 1), c) else when (d.kind) { 0 -> drawCircle(c, s * .55f, p, style = Stroke(s * .26f)); 1 -> { val v = Offset(cos(spin), sin(spin)) * s * (1.6f * (1 - x) + .2f); drawLine(c, p - v, p + v, s * .55f, StrokeCap.Round) }; else -> drawCircle(c, s * .6f, p) }
            }
        }
        // The swirl flies from the strip to the middle, turns faster and faster, holds its breath, and jumps back after the burst.
        Mark(168.dp, Modifier.graphicsLayer {
            val t = Whirl.time.value; val b = t - Whirl.Burst; val small = 30.dp.toPx() / size.width
            val there = if (b < 0) soft(t / .8f) else 1 - soft((b - .12f) / .6f); val x0 = Whirl.from.x - size.width / 2; val y0 = Whirl.from.y - size.height / 2
            val x1 = (view.width - size.width) / 2; val y1 = view.height * .46f - size.height / 2
            translationX = x0 + (x1 - x0) * there; translationY = y0 + (y1 - y0) * there
            val breath = if (b < 0) 1 - .3f * soft((t - 1.32f) / .2f) else 1 + .75f * exp(-7f * b) * cos(9f * b); val k = (small + (1 - small) * there) * breath; scaleX = k; scaleY = k
            rotationZ = Whirl.way * if (b < 0) 1150f * t * t / (Whirl.Burst * Whirl.Burst) else 1150f + 290f * soft(b / .8f)
            alpha = if (b < .72f) 1f else 1 - soft((b - .72f) / .12f)
        }, tint = l.mark)
        Image(painterResource(R.drawable.sam_word), null, Modifier.align(Alignment.TopCenter).height(46.dp).graphicsLayer {
            val t = Whirl.time.value; val a = ((t - .85f) / .34f).coerceIn(0f, 1f); val pop = 1 + 2.7f * (a - 1) * (a - 1) * (a - 1) + 1.7f * (a - 1) * (a - 1); val b = ((t - Whirl.Burst) / .22f).coerceIn(0f, 1f)
            translationY = view.height * .46f + 108.dp.toPx(); val k = pop.coerceAtLeast(0f) * (1 + 1.6f * b); scaleX = k; scaleY = k; alpha = min(1f, a * 3) * (1 - b)
        }, colorFilter = ColorFilter.tint(Color.White))
    }
}
