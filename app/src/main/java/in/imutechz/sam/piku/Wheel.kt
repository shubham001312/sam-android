package `in`.imutechz.sam.piku

import `in`.imutechz.sam.ui.Whirl
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The words in the middle of the wheel. */
data class Words(val over: String, val big: String, val under: String)

/**
 * One whole cycle as a ring, one mark for each day, coloured by what kind of day it is, with a white bead on the chosen day ([at], from 0).
 * [onPick] gets the day that is tapped or that the bead is pulled to; null means the wheel is only to look at.
 */
@Composable fun Wheel(kinds: List<Kind>, at: Int, words: Words, modifier: Modifier = Modifier, done: Int = at, again: Any? = null, onPick: ((Int) -> Unit)? = null) {
    val n = kinds.size.coerceAtLeast(1); val dark = look.dark; val rest = if (dark) Color(0xFF4A3040) else Color(0xFFF3CFDD); val gone = if (dark) Color(0xFF74506A) else Color(0xFFE5A4BF)
    val period = toneOf(Kind.Period); val fertile = toneOf(Kind.Fertile); val pms = toneOf(Kind.Pms); val page = look.page
    val here = kinds.getOrElse(at) { Kind.None }
    val (a, b) = when (here) { Kind.Period, Kind.Expected -> Color(0xFFE03A5C) to Color(0xFFB81F6E); Kind.Fertile -> Color(0xFF9A3FD6) to Color(0xFF5F2BB5); Kind.Pms -> Color(0xFFC4531C) to Color(0xFFB0285C); else -> Color(0xFFC92A68) to Color(0xFF8A37A8) }
    val up by animateColorAsState(a, tween(420), label = "up"); val down by animateColorAsState(b, tween(420), label = "down")
    // The marks come one after the other when the page opens.
    val shown = remember { Animatable(0f) }; LaunchedEffect(Whirl.turns, again) { shown.snapTo(0f); shown.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val bead = remember { Animatable(at.toFloat()) }; LaunchedEffect(at, n) { bead.animateTo(at.toFloat(), spring(.78f, 260f)) }
    val touch = LocalHapticFeedback.current; val pick by rememberUpdatedState(onPick); val now by rememberUpdatedState(at); val many by rememberUpdatedState(n)
    Box(modifier.fillMaxWidth(), Alignment.Center) { Box(Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f).semantics(mergeDescendants = true) { contentDescription = "${words.over} ${words.big}. ${words.under}" }.then(if (onPick == null) Modifier else Modifier.pointerInput(Unit) {
        val mid = Offset(size.width / 2f, size.height / 2f); val r = min(size.width, size.height) / 2f - 20.dp.toPx()
        fun dayAt(p: Offset): Int { val v = p - mid; val turn = ((atan2(v.y, v.x) / (2 * PI) + 1.25) % 1.0) * many; return turn.toInt().coerceIn(0, many - 1) }
        fun place(k: Int): Offset { val w = (k + .5) / many * 2 * PI - PI / 2; return Offset(mid.x + r * cos(w).toFloat(), mid.y + r * sin(w).toFloat()) }
        awaitEachGesture {
            val d = awaitFirstDown(); val from = (d.position - mid).getDistance(); if (from < r - 30.dp.toPx() || from > r + 30.dp.toPx()) return@awaitEachGesture
            // Only the bead can be pulled. Anywhere else a finger that moves is scrolling the page.
            val held = (d.position - place(now)).getDistance() < 34.dp.toPx(); var last = now; if (held) d.consume(); var moved = false
            while (true) {
                val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                if ((e.position - d.position).getDistance() > viewConfiguration.touchSlop) moved = true
                if (held && moved) { val k = dayAt(e.position); if (k != last) { last = k; touch.performHapticFeedback(HapticFeedbackType.TextHandleMove); pick?.invoke(k) } }
                if (!e.pressed) { if (!moved) { touch.performHapticFeedback(HapticFeedbackType.TextHandleMove); pick?.invoke(dayAt(d.position)) }; break }
                if (e.isConsumed && !held) break; if (held) e.consume()
            }
        }
    }), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val mid = center; val r = size.minDimension / 2 - 20.dp.toPx(); val each = 360f / n; val arc = (2 * PI * r / n).toFloat(); val w = min(17.dp.toPx(), arc * .72f); val box = Size(r * 2, r * 2); val at0 = Offset(mid.x - r, mid.y - r)
            val inner = r - 28.dp.toPx(); drawCircle(Brush.radialGradient(0f to up.copy(alpha = .42f), .74f to up.copy(alpha = .34f), 1f to Color.Transparent, center = mid, radius = inner * 1.32f), inner * 1.32f, mid)
            drawCircle(Brush.linearGradient(listOf(up, down), Offset(mid.x - inner, mid.y - inner), Offset(mid.x + inner * .8f, mid.y + inner)), inner, mid); drawCircle(Color.White.copy(alpha = .16f), inner - 1.dp.toPx(), mid, style = Stroke(1.5.dp.toPx()))
            // The round ends stand out by half the width, so the line itself is shorter.
            val round = (w / r * 180 / PI).toFloat(); val sweep = (each - round - (3.dp.toPx() / r * 180 / PI).toFloat()).coerceAtLeast(.02f)
            for (k in 0 until n) {
                val grow = ((shown.value * 1.5f - k / n.toFloat()) * 3f).coerceIn(0f, 1f); if (grow == 0f) continue
                val c = when (kinds[k]) { Kind.Period -> period.dot; Kind.Fertile -> fertile.dot; Kind.Pms -> pms.dot; Kind.Expected -> period.dot; else -> if (k < done) gone else rest }
                drawArc(c, -90 + (k + .5f) * each - sweep / 2, sweep, false, at0, box, style = Stroke(w * grow, cap = StrokeCap.Round))
            }
            val x = ((bead.value + .5) / n * 2 * PI - PI / 2); val p = Offset(mid.x + r * cos(x).toFloat(), mid.y + r * sin(x).toFloat()); val big = shown.value
            drawCircle(page, 17.dp.toPx() * big, p); drawCircle(Color.White, 14.dp.toPx() * big, p); drawCircle(up, 6.5.dp.toPx() * big, p); if (!dark) drawCircle(up.copy(alpha = .5f), 14.dp.toPx() * big, p, style = Stroke(1.5.dp.toPx()))
        }
        AnimatedContent(words, Modifier.padding(horizontal = 62.dp), transitionSpec = { (fadeIn(tween(220, 60)) + scaleIn(tween(260, 60), .92f)) togetherWith fadeOut(tween(110)) }, contentAlignment = Alignment.Center, label = "words") { t ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(t.over, style = Type.strong.copy(fontSize = 16.sp), color = Color.White, textAlign = TextAlign.Center)
                Text(t.big, style = Type.big.copy(fontSize = (if (t.big.length < 8) 44 else if (t.big.length < 12) 34 else 27).sp, lineHeight = (if (t.big.length < 8) 48 else 36).sp), color = Color.White, textAlign = TextAlign.Center)
                Text(t.under, style = Type.small.copy(fontSize = 14.5.sp), color = Color.White, textAlign = TextAlign.Center)
            }
        }
    } }
}
