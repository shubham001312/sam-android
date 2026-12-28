package `in`.imutechz.sam.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import `in`.imutechz.sam.ui.Ghost
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// ---- The card, live
@Composable internal fun Preview(w: Work, pager: PagerState) = BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
    val d = LocalDensity.current; val part = CARD / w.card.form.h; val wide = min(min(maxHeight * part, maxWidth - 56.dp), 520.dp); val high = wide / part; val side = (maxWidth - wide) / 2; val px = with(d) { wide.roundToPx() }.coerceIn(200, 720)
    val s = w.stuff; if (s == null) { Ghost(Modifier.size(wide, high), RoundedCornerShape(24.dp)); return@BoxWithConstraints }
    HorizontalPager(pager, Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = side), pageSize = PageSize.Fixed(wide), pageSpacing = 14.dp, beyondViewportPageCount = 1, key = { it }) { k ->
        Box(Modifier.fillMaxSize(), Alignment.Center) { Box(Modifier.size(wide, high).graphicsLayer { val far = kotlin.math.abs(pager.currentPage - k + pager.currentPageOffsetFraction).coerceIn(0f, 1f); alpha = 1 - .45f * far; val z = 1 - .06f * far; scaleX = z; scaleY = z }.clip(RoundedCornerShape(24.dp))) { Drawn(w, s, k, px); if (k == pager.currentPage) Stage(w, s) } }
    }
}
@Composable private fun Drawn(w: Work, s: Stuff, k: Int, px: Int) {
    var pic by remember { mutableStateOf<ImageBitmap?>(null) }; val want = w.card.copy(design = k, sticks = emptyList()); val link = w.short
    // The last picture stays until the new one is there.
    LaunchedEffect(want, link, px, s) { if (pic != null) delay(60); pic = withContext(brush) { drawn(px, want, s, link) }?.asImageBitmap() }
    val p = pic; if (p == null) Ghost(Modifier.fillMaxSize(), RoundedCornerShape(24.dp)) else Image(p, "${designs[k].name} card: ${s.title}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}
/** Null when the phone has no memory left for it. */
private fun drawn(px: Int, k: Card, s: Stuff, link: String) = try { cardPicture(px, k, s, link, false) } catch (e: OutOfMemoryError) { null }

/** The stickers over the card: one finger moves, two fingers turn and size, and the chosen one has a key to remove it and one to turn and size it. */
@Composable private fun Stage(w: Work, s: Stuff) {
    val sticks = w.card.sticks; val sel = w.chosen; val h = w.card.form.h.toFloat(); val edge = Color.White
    val acts = if (sel == null) emptyList() else listOf<Pair<String, (Stick) -> Stick>>("Bigger" to { it.copy(size = (it.size * 1.15f).coerceAtMost(.8f)) }, "Smaller" to { it.copy(size = (it.size / 1.15f).coerceAtLeast(.1f)) }, "Turn" to { it.copy(turn = it.turn + 15) }, "Move up" to { it.copy(y = (it.y - .06f).coerceAtLeast(.02f)) }, "Move down" to { it.copy(y = (it.y + .06f).coerceAtMost(.98f)) }, "Move left" to { it.copy(x = (it.x - .08f).coerceAtLeast(.02f)) }, "Move right" to { it.copy(x = (it.x + .08f).coerceAtMost(.98f)) }).map { (n, f) -> CustomAccessibilityAction(n) { w.change(sel, f); true } } + CustomAccessibilityAction("Remove sticker") { w.drop(sel); true }
    Canvas(Modifier.fillMaxSize().semantics { if (sel != null) { contentDescription = "Sticker: ${sticks.firstOrNull { it.id == sel }?.let { stickers[it.kind].name }}"; customActions = acts } }.pointerInput(w) {
        val key = 24.dp.toPx()
        fun mid(x: Stick) = Offset(x.x * size.width, x.y * size.height)
        /** The corner of a sticker's frame: [way] is -1 for the upper left, 1 for the lower right. */
        fun corner(x: Stick, way: Int): Offset { val a = Math.toRadians(x.turn.toDouble() + 45).toFloat(); val r = half(x, size.width.toFloat()) * 1.4142f; return mid(x) + Offset(cos(a) * r * way, sin(a) * r * way) }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false); val p = down.position; val was = w.chosen?.let { id -> w.card.sticks.firstOrNull { it.id == id } }
            if (was != null && (p - corner(was, -1)).getDistance() < key) { down.consume(); w.drop(was.id); return@awaitEachGesture }
            val grip = was != null && (p - corner(was, 1)).getDistance() < key
            val hit = if (grip) was else w.card.sticks.lastOrNull { (p - mid(it)).getDistance() < maxOf(half(it, size.width.toFloat()), key) }
            if (hit == null) { while (true) { val e = awaitPointerEvent(); if (e.changes.any { it.isConsumed }) break; if (e.changes.all { it.changedToUp() }) { w.chosen = null; break } }; return@awaitEachGesture }
            down.consume(); val id = w.own(hit.id); w.chosen = id; val m = mid(hit); val r0 = hypot(p.x - m.x, p.y - m.y).coerceAtLeast(1f); val a0 = atan2(p.y - m.y, p.x - m.x)
            while (true) {
                val e = awaitPointerEvent(); if (e.changes.none { it.pressed }) break; val at = e.changes[0].position
                if (grip) { val z = hypot(at.x - m.x, at.y - m.y) / r0; val a = Math.toDegrees((atan2(at.y - m.y, at.x - m.x) - a0).toDouble()).toFloat(); w.change(id) { it.copy(size = (hit.size * z).coerceIn(.1f, .8f), turn = hit.turn + a) } }
                else { val move = e.calculatePan(); val z = e.calculateZoom(); val a = e.calculateRotation(); w.change(id) { it.copy(x = (it.x + move.x / size.width).coerceIn(.02f, .98f), y = (it.y + move.y / size.height).coerceIn(.02f, .98f), size = (it.size * z).coerceIn(.1f, .8f), turn = it.turn + a) } }
                e.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        }
    }) {
        val z = size.width / CARD; drawIntoCanvas { cv -> val n = cv.nativeCanvas; n.save(); n.scale(z, z); for (x in sticks) stick(n, x, h, s.fonts); n.restore() }
        val x = sticks.firstOrNull { it.id == sel } ?: return@Canvas; val m = Offset(x.x * size.width, x.y * size.height); val r = half(x, size.width)
        rotate(x.turn, m) {
            val a = Offset(m.x - r, m.y - r); val b = Offset(m.x + r, m.y + r); val dash = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())); drawRoundRect(Color.Black.copy(alpha = .45f), a, Size(2 * r, 2 * r), CornerRadius(10.dp.toPx()), Stroke(3.dp.toPx(), pathEffect = dash)); drawRoundRect(edge, a, Size(2 * r, 2 * r), CornerRadius(10.dp.toPx()), Stroke(1.6.dp.toPx(), pathEffect = dash))
            val k = 13.dp.toPx(); val i = 4.5.dp.toPx(); val t = 2.2.dp.toPx(); val ink = Color(0xFF1B1720); drawCircle(ink, k, a); drawLine(edge, a - Offset(i, i), a + Offset(i, i), t); drawLine(edge, a + Offset(i, -i), a + Offset(-i, i), t)
            drawCircle(edge, k, b); drawCircle(ink, k, b, style = Stroke(1.dp.toPx())); drawLine(ink, b - Offset(i, i), b + Offset(i, i), t); for (q in listOf(-1f, 1f)) { val e = b + Offset(i, i) * q; drawLine(ink, e, e - Offset(i * q, 0f), t); drawLine(ink, e, e - Offset(0f, i * q), t) }
        }
    }
}
private fun half(s: Stick, w: Float) = s.size * w * .56f
