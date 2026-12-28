package `in`.imutechz.sam.play

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.clock
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.me.Calm
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.Saved
import `in`.imutechz.sam.music.addToList
import `in`.imutechz.sam.music.heartLine
import `in`.imutechz.sam.music.savedKeys
import `in`.imutechz.sam.ui.Pop
import `in`.imutechz.sam.ui.Spot
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.spot
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

// The keys beside the song's name, and the song's line, in the colour of the chosen look.

/** The pieces of a small picture, made once for its size. [u] is one part of 48 of the key. */
private class Kit(val u: Float) { val w = u * 2.6f; val pen = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round); val thin = Stroke(u * 2f, cap = StrokeCap.Round); val piece = Path(); val measure = PathMeasure() }
/** The first [part] of a line. */
private fun DrawScope.write(p: Path, part: Float, k: Kit, ink: Color, pen: Stroke = k.pen) { if (part <= 0f) return; if (part >= 1f) return drawPath(p, ink, style = pen); k.measure.setPath(p, false); k.piece.reset(); k.measure.getSegment(0f, k.measure.length * part, k.piece, true); drawPath(k.piece, ink, style = pen) }

/** A round key with a picture in it. [on] runs from 0 to 1 when it is switched on: then a ring in the look's colour is drawn around it. */
@Composable private fun RingKey(label: String, on: State<Float>, tint: Color, modifier: Modifier = Modifier, onLong: (() -> Unit)? = null, onClick: () -> Unit, picture: DrawScope.(Kit) -> Unit) =
    Canvas(modifier.size(48.dp).tap(label, shape = CircleShape, onLong = onLong, onClick = onClick).background(Color(0x1FFFFFFF), CircleShape).drawWithCache {
        val k = Kit(size.minDimension / 48); onDrawBehind { val p = on.value; if (p > 0f) { val r = 22.6f * k.u; drawArc(tint, -90f, 360 * p, false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = k.thin) }; picture(k) }
    }) {}
/** A heart that fills from below like a glass, the [left] half and the [right] half each for itself. */
internal fun DrawScope.fill(heart: Path, c: Offset, s: Float, left: Float, right: Float, mine: Color, theirs: Color, t: Float) = clipPath(heart) { for (k in 0..1) { val much = if (k == 0) left else right; if (much <= 0f) continue
    val top = c.y + s * (1.05f - 2.15f * much); val water = Path().apply { moveTo(c.x - 1.2f * s, c.y + 1.2f * s); var x = -1.2f; while (x <= 1.21f) { lineTo(c.x + x * s, top + s * .11f * sin(x * 4.6f + t * 5 + much * 6) * (1 - much * .6f)); x += .1f }; lineTo(c.x + 1.2f * s, c.y + 1.2f * s); close() }
    clipRect(if (k == 0) c.x - 2 * s else c.x, c.y - 2 * s, if (k == 0) c.x else c.x + 2 * s, c.y + 2 * s) { drawPath(water, if (k == 0) mine else theirs) } } }

/** Like: the heart fills from below, beats once, and small hearts fly up. */
@Composable internal fun LikeKey(song: Item) = key(song.key) {
    val s = Player.real(song)
    val yes = Hearts.has(s); val tint = look.link; val spot = remember { Spot() }; val part = animateFloatAsState(if (yes) 1f else 0f, tween(if (yes) 520 else 240, easing = FastOutSlowInEasing), label = "like"); val beat = remember { Animatable(0f) }; val scope = rememberCoroutineScope()
    RingKey(if (yes) "Remove from liked songs" else "Like", part, tint, Modifier.spot(spot).graphicsLayer { val z = 1 + .16f * sin(PI.toFloat() * beat.value); scaleX = z; scaleY = z }, onClick = { if (!yes) { Pop.hearts(spot, tint); scope.launch { beat.snapTo(0f); beat.animateTo(1f, tween(430)) } }; Lists.like(s) }) { k ->
        val c = Offset(center.x, center.y + k.u); val r = 11.5f * k.u; val h = Path().apply { moveTo(c.x, c.y + .9f * r); heartLine(c, r) }
        fill(h, c, r, part.value, part.value, tint, tint, 0f); drawPath(h, if (part.value >= 1f) tint else Color.White, style = k.pen)
    }
}
/** Add to a playlist: a small list with a plus, which becomes a tick when the song is in one. A long press puts it straight into the playlist used last. */
@Composable internal fun ListKey(s: Item) = key(s.key) {
    val lists = Lists.mine; val inside by produceState(false, lists) { value = withContext(Dispatchers.Default) { lists.any { l -> l.songs.any { it.same(s) } } } }; val part = animateFloatAsState(if (inside) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "list"); val tint = look.link
    RingKey(if (inside) "In your playlists. Change" else "Add to playlist", part, tint, onLong = { Lists.again(s) }, onClick = { addToList(s) }) { k -> val u = k.u; val p = part.value
        fun line(vararg at: Float) = Path().apply { moveTo(at[0] * u, at[1] * u); for (z in 2 until at.size step 2) lineTo(at[z] * u, at[z + 1] * u) }
        write(line(13f, 16.5f, 34f, 16f), 1f, k, Color.White); write(line(13f, 24f, 28f, 23.6f), 1f, k, Color.White); write(line(13f, 31.5f, 21f, 31.2f), 1f, k, Color.White)
        val rest = 1 - (p * 2).coerceAtMost(1f); if (rest > 0) rotate(90 * (1 - rest), Offset(31f * u, 30f * u)) { scale(rest, rest, Offset(31f * u, 30f * u)) { write(line(31f, 24.4f, 31.2f, 35.8f), 1f, k, Color.White); write(line(25.4f, 30.2f, 36.8f, 30f), 1f, k, Color.White) } }
        write(line(25f, 30.4f, 29.4f, 35f, 37f, 25.2f), ((p - .4f) / .6f).coerceIn(0f, 1f), k, tint)
    }
}
/** Download, for songs that allow it. The ring is drawn as far as the song has come. */
@Composable internal fun KeepKey(s: Item) = key(s.key) {
    val part = Saved.busy[s.key]; val have = s.key in savedKeys(); val tint = look.link; val far = animateFloatAsState(if (have) 1f else part ?: 0f, tween(300), label = "part"); val tick = animateFloatAsState(if (have) 1f else 0f, tween(420), label = "have")
    RingKey(if (part != null) "Downloading" else if (have) "Remove download" else "Download", far, tint, onClick = { if (part == null) keep(s) }) { k -> val u = k.u; val p = tick.value; val sink = 1 - (p * 2).coerceAtMost(1f)
        fun line(vararg at: Float) = Path().apply { moveTo(at[0] * u, at[1] * u); for (z in 2 until at.size step 2) lineTo(at[z] * u, at[z + 1] * u) }
        if (sink > 0) { val ink = Color.White.copy(alpha = sink); write(line(24f, 13.5f, 24.2f, 28f), 1f, k, ink); write(line(18f, 22.6f, 24.1f, 28.8f, 30.2f, 22.4f), 1f, k, ink); write(line(15.5f, 34f, 32.6f, 33.7f), 1f, k, ink) }
        write(line(16.5f, 25f, 22.4f, 31f, 32.4f, 17.6f), ((p - .35f) / .65f).coerceIn(0f, 1f), k, tint)
    }
}

/** The place in the song, drawn as the person likes it (SongLine.kt). Live radio has none. */
@Composable internal fun Seek(s: Item) {
    if (s.live) return Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Box(Modifier.size(9.dp).background(Color(0xFFFF5C7A), CircleShape)); Text("Live", style = Type.strong, color = Color.White) }
    val now = songClock(); val len by rememberUpdatedState(Player.length); var pull by remember { mutableStateOf<Float?>(null) }; val scope = rememberCoroutineScope(); val letGo = remember { arrayOfNulls<Job>(1) }
    // What a screen reader hears changes once a second, not with every step of the clock.
    val part = remember(now) { derivedStateOf { pull ?: if (len > 0) (now.value / len).toFloat().coerceIn(0f, 1f) else 0f } }; val said = remember(now) { derivedStateOf { floor(part.value * len) } }
    // The clock needs a moment to notice the jump, so the knob waits for it.
    val go = { p: Float -> Player.seek(p * len); pull = p; letGo[0] = scope.launch { delay(280); pull = null } }
    val tint = look.link; val style = SongLine.now; val plays = Player.playing && !Player.tuning && !Player.held; val still = Calm.scaleFactor == 0f; val t = running(plays && style != SongLine.Classic && !Player.filled)
    val life = animateFloatAsState(if (plays && pull == null && !still) 1f else 0f, tween(450), label = "life"); val grip = animateFloatAsState(if (pull != null) 1f else 0f, tween(160), label = "grip")
    Canvas(Modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = "Place in the song"; stateDescription = "${clock(said.value)} of ${clock(len)}"; progressBarRangeInfo = ProgressBarRangeInfo(if (len > 0) (said.value / len).toFloat().coerceIn(0f, 1f) else 0f, 0f..1f); setProgress { go(it.coerceIn(0f, 1f)); true } }
        .pointerInput(Unit) { awaitEachGesture {
            val d = awaitFirstDown(); if (len <= 0) return@awaitEachGesture; d.consume(); letGo[0]?.cancel(); var p = (d.position.x / size.width).coerceIn(0f, 1f); pull = p
            while (true) { val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id }; if (c == null) { pull = null; return@awaitEachGesture }; p = (c.position.x / size.width).coerceIn(0f, 1f); pull = p; c.consume(); if (!c.pressed) break }
            go(p)
        } }.drawWithCache { val k = LineKit(density); onDrawBehind { songLine(style, k, part.value, t.value, life.value, grip.value, tint) } }) {}
    Row(Modifier.fillMaxWidth().offset(y = (-5).dp), Arrangement.SpaceBetween) { Time { clock(part.value * len) }; if (len > 0) Text(clock(len), style = times, color = Color(0xFFE9E3FF)) }
}
private val times = Type.small.copy(fontSize = 13.sp, fontFeatureSettings = "tnum")
@Composable private fun Time(text: () -> String) { val t by remember(text) { derivedStateOf(text) }; Text(t, style = times, color = Color(0xFFE9E3FF)) }

/** A tick in a ring, for lists where one can choose. */
@Composable internal fun TickRing(on: Boolean, size: Dp = 30.dp) { val p = animateFloatAsState(if (on) 1f else 0f, tween(280, easing = FastOutSlowInEasing), label = "tick"); val tint = look.main; val faint = look.muted
    Canvas(Modifier.size(size).drawWithCache { val k = Kit(this.size.minDimension / 48); val u = k.u; val tick = Path().apply { moveTo(14.5f * u, 24.8f * u); lineTo(21.2f * u, 31.4f * u); lineTo(33.6f * u, 17.4f * u) }; val pen = Stroke(u * 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round); val edge = Stroke(u * 3f)
        onDrawBehind { val v = p.value; if (v < 1f) drawCircle(faint.copy(alpha = .6f * (1 - v)), 20 * u, center, style = edge); if (v > 0f) drawCircle(tint, 21.5f * u * v, center); write(tick, ((v - .35f) / .65f).coerceIn(0f, 1f), k, Color.White, pen) } }) {}
}
