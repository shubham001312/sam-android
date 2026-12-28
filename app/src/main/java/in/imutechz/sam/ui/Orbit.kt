package `in`.imutechz.sam.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.PathFillType
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.ImageBitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import `in`.imutechz.sam.me.Calm
import kotlinx.coroutines.delay
import kotlin.math.hypot
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalFocusManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.learn.Courses
import `in`.imutechz.sam.learn.newEntry
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.music.Search
import `in`.imutechz.sam.music.Tunes
import `in`.imutechz.sam.music.tasteMix
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.sleepMenu
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A tap on SAM's logo: six quick things come out of the swirl and stand around it. The page behind stays as it is. */
object Orbit {
    var on by mutableStateOf(false); private set
    /** 0 closed, 1 open. Read only where things are drawn. */
    internal val open = Animatable(0f)
    internal var leaving by mutableStateOf(false); private set
    /** The action that was tapped. Its colour runs over the screen (0 to 1), the page changes under it, and it opens again (1 to 2). */
    internal var picked by mutableStateOf<Int?>(null)
    internal val burst = Animatable(0f)
    fun show() { if (on || Whirl.on) return; leaving = false; picked = null; on = true }
    fun close() { if (on) leaving = true }
    internal fun gone() { val chosen = picked != null; on = false; leaving = false; picked = null; if (Whirl.next) { Whirl.next = false; Whirl.go() } else if (!chosen && Store["logoHold"] == null) { Store["logoHold"] = "1"; Toast.say("Hold the SAM logo for a whole new page") } }
}
private class Quick(val name: String, val glyph: Glyph, val back: Color, val blush: Color, val act: () -> Unit)
private var making: Job? = null
private fun quick(): List<Quick> {
    val course = Courses.active().firstOrNull { (Courses.plans[it]?.next ?: -1) >= 0 }
    return listOf(
        Quick("My mix", Glyph.Mix, Color(0xFF7445D8), Color(0xFFF09AD0)) {
            if (making?.isActive != true) { Toast.say("Getting your mix…"); val from = Player.started
                // If they started something themselves meanwhile, that stays.
                making = main.launch { val l = runCatching { tasteMix().filter(Tunes::fine) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault(emptyList()); if (Player.started != from) return@launch; if (l.isEmpty()) Toast.say(if (Net.online) "Couldn’t get your mix. Try again." else "No internet. Your mix comes when you are online.") else Player.play(l, 0) } }
        },
        Quick("Surprise me", Glyph.Dice, Color(0xFFCB3370), Color(0xFFFFAE8C)) {
            // Something they like but have not heard just now. With nothing liked yet, today's songs.
            val just = Lists.played.take(12).map { it.key }.toSet(); val own = Lists.liked.filter { it.key !in just && Tunes.fine(it) && !Player.plays(it) }.ifEmpty { Lists.played.drop(12).filter { Tunes.fine(it) && !Player.plays(it) } }
            val s = own.ifEmpty { val f = `in`.imutechz.sam.music.Fronts.now?.let { it.picks + it.quick }.orEmpty().filter { Tunes.fine(it) && !Player.plays(it) }; f.filter { it.key !in just }.ifEmpty { f } }.randomOrNull()
            if (s == null) Toast.say("Play a few songs first, then SAM can surprise you.") else Player.radio(s)
        },
        Quick("Say a song", Glyph.Mic, Color(0xFF177696), Color(0xFF7FD8C4)) { if (Nav.here.path != "music/search") Nav.root("music/search"); Search.hear = true },
        Quick("Sleep timer", Glyph.Moon, Color(0xFF3D4FBC), Color(0xFFB49CF2)) { if (Player.current == null) Toast.say("Play something first, then set the timer.") else sleepMenu() },
        Quick(if (course != null) "Next lesson" else "Courses", Glyph.Book, Color(0xFF1A6E46), Color(0xFFB9D06A)) { if (course != null) Nav.go("session/$course/${Courses.plans[course]?.next}") else Nav.root("courses") },
        Quick("Remind me", Glyph.Bell, Color(0xFFAE4C0C), Color(0xFFFFB27E)) { newEntry(Entry(kind = 1)) },
    )
}

private fun ease(x: Float): Float { val y = x.coerceIn(0f, 1f); return y * y * (3 - 2 * y) }
private val places by lazy { specks(5200, 11) }
/** The six drops, painted once and kept. Until the first time they are ready, a plain drop stands there. */
private var drops by mutableStateOf<List<ImageBitmap>?>(null)

@Composable fun OrbitMenu() {
    if (!Orbit.on) return
    val all = remember { quick() }; val view = LocalView.current; val still = Calm.scaleFactor == 0f; val pose = remember { List(all.size) { Animatable(1f) } }
    // Everything dusty is painted beforehand and away from the screen's own thread: small for the drops, large for the wall of colour.
    val den = LocalDensity.current; LaunchedEffect(Unit) { if (drops == null) { val n = with(den) { 70.dp.roundToPx() }; drops = withContext(Dispatchers.Default) { all.mapIndexed { k, q -> drop(n, den, q.back, q.blush, places.subList(k * 700, k * 700 + 1500), k * 1.3f) } } } }
    val win = LocalWindowInfo.current.containerSize; var wall by remember { mutableStateOf<ShaderBrush?>(null) }; val seen = remember { Animatable(0f) }
    // An open keyboard would cover the lower actions.
    val focus = LocalFocusManager.current; LaunchedEffect(Unit) { focus.clearFocus() }
    // Each picture makes its small move once when it arrives.
    LaunchedEffect(Unit) { Orbit.burst.snapTo(0f); if (!still) pose.forEachIndexed { k, p -> launch { delay(170L + 55 * k); if (Orbit.picked == null) { p.snapTo(0f); p.animateTo(1f, tween(900, easing = LinearEasing)) } } } }
    LaunchedEffect(Orbit.leaving) { if (Orbit.leaving) { Orbit.open.animateTo(0f, tween(210)); Orbit.gone() } else { Orbit.open.snapTo(0f); Orbit.open.animateTo(1f, spring(.68f, 190f)) } }
    val picked = Orbit.picked
    LaunchedEffect(picked) {
        val q = all.getOrNull(picked ?: return@LaunchedEffect) ?: return@LaunchedEffect; view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        if (still) { q.act(); Orbit.gone(); return@LaunchedEffect }
        launch { pose[picked].snapTo(0f); pose[picked].animateTo(1f, tween(620, easing = LinearEasing)) }
        if (win.width > 0) launch { wall = withContext(Dispatchers.Default) { wall(win.width, win.height, den, q.back, q.blush, places) }; seen.animateTo(1f, tween(130)) }
        flow(0f, 320f); q.act()
        // The new page is made while the colour covers everything, so its first slow picture is never seen.
        repeat(2) { withFrameNanos { } }; flow(1f, 400f); Orbit.gone()
    }
    BackHandler { if (picked == null) Orbit.close() }
    BoxWithConstraints(Modifier.fillMaxSize().drawBehind {
        if (Orbit.burst.value >= 1f) return@drawBehind
        val x = Orbit.open.value.coerceIn(0f, 1f); drawRect(Color(0xFF0B0914).copy(alpha = .8f * x))
    }.semantics { isTraversalGroup = true; paneTitle = "Quick actions" }) {
        // A tap beside the actions closes them.
        Box(Modifier.fillMaxSize().tap("Close quick actions") { if (picked == null) Orbit.close() })
        val far = minOf(maxWidth * .345f, maxHeight * .27f, 150.dp); val cell = 104.dp; val x0 = maxWidth / 2; val y0 = maxHeight * .46f
        fun angle(k: Int, x: Float) = (k / 6f * 2 * PI - PI / 2 - (1 - x) * 2.6).toFloat()
        all.forEachIndexed { k, q ->
            Column(Modifier.offset(x0 - cell / 2, y0 - 36.dp).width(cell).graphicsLayer {
                // When one is chosen the others go back into the swirl.
                val b = (Orbit.burst.value * 1.7f).coerceIn(0f, 1f); val mine = Orbit.picked == k; val x = Orbit.open.value * if (mine) 1f else 1 - ease(b); val a = angle(k, x); translationX = cos(a) * far.toPx() * x; translationY = sin(a) * far.toPx() * x * 1.08f
                val s = (.3f + .7f * x).coerceAtLeast(0f); scaleX = s; scaleY = s; alpha = if (mine && b > 0f) 0f else (x * 1.6f - .3f).coerceIn(0f, 1f)
            }.tap { if (!Orbit.leaving && Orbit.picked == null) Orbit.picked = k }, horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(70.dp)) {
                    val d = drops; if (d != null) drawImage(d[k], dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())) else drawPath(Path().apply { blob(center, 33.dp.toPx(), .022f, k * 1.3f) }, q.back)
                    glyph(q.glyph, center, 38.dp.toPx(), pose[k].value, q.back)
                }
                `in`.imutechz.sam.me.FitText(q.name, 14.sp, Modifier.padding(top = 4.dp).fillMaxWidth(), Color.White)
            }
        }
        Box(Modifier.offset(x0 - 44.dp, y0 - 44.dp).size(88.dp).tap("SAM", shape = CircleShape) { if (!Orbit.leaving && Orbit.picked == null) { Orbit.close(); Whirl.next = true } }, Alignment.Center) {
            Mark(78.dp, Modifier.graphicsLayer { val b = ease(Orbit.burst.value * 2f); val x = Orbit.open.value; rotationZ = -220 * (1 - x) + 160 * b; val s = (.4f + .6f * x) * (1 - .7f * b); scaleX = s; scaleY = s; alpha = (x * 2).coerceIn(0f, 1f) * (1 - b) }, tint = Color.White)
        }
        if (picked != null) { val q = all[picked]; val path = remember { Path() }
            Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
                val b = Orbit.burst.value; if (b <= 0f) return@Canvas
                val mid = Offset(size.width / 2, y0.toPx()); val a = angle(picked, 1f); val from = Offset(mid.x + cos(a) * far.toPx(), mid.y - 1.dp.toPx() + sin(a) * far.toPx() * 1.08f); val all = hypot(mid.x, maxOf(mid.y, size.height - mid.y)) * 1.16f
                path.reset(); path.fillType = PathFillType.NonZero
                if (b < 1f) {
                    // First it swells, then it runs.
                    val x = ease(b); val c = lerp(from, mid, x); val r = 33.dp.toPx() * (1 + .25f * x) + all * b * b * b; path.blob(c, r, .022f + .035f * sin(PI.toFloat() * b), picked * 1.3f + b * 3)
                    drawPath(path, q.back); wall?.let { drawPath(path, it, seen.value) }
                    // At first the drop itself lies on top and melts into the wall.
                    val d = drops; val left = 1 - b * 2.5f; if (d != null && left > 0) { val w = (r / .471f).roundToInt(); drawImage(d[picked], dstOffset = IntOffset((c.x - w / 2f).roundToInt(), (c.y - w / 2f).roundToInt()), dstSize = IntSize(w, w), alpha = left) }
                    glyph(q.glyph, c, (38 + 40 * x).dp.toPx(), pose[picked].value, q.back)
                } else {
                    val x = b - 1; val y = 1 - (1 - x) * (1 - x); path.fillType = PathFillType.EvenOdd; path.addRect(Rect(Offset.Zero, size)); path.blob(mid, all * y * y + 1f, .05f * (1 - x), 2 + x * 3)
                    drawPath(path, q.back); wall?.let { drawPath(path, it, seen.value) }
                    val a = 1 - x * 2.6f; if (a > 0) glyph(q.glyph, mid, (78 + 50 * x).dp.toPx(), pose[picked].value, q.back, a)
                }
            }
        }
    }
}
/** Moves the colour on by one, in [ms] milliseconds, and never jumps over a slow picture. */
private suspend fun flow(from: Float, ms: Float) {
    var had = 0f; var last = withFrameNanos { it }
    while (had < 1f) { val now = withFrameNanos { it }; had = minOf(1f, had + minOf(now - last, 60_000_000L) / (ms * 1e6f)); last = now; Orbit.burst.snapTo(from + had) }
}
