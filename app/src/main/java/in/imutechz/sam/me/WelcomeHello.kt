package `in`.imutechz.sam.me

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Sketch
import `in`.imutechz.sam.ui.SketchDisc
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.layout.layout

@Composable internal fun Hello(m: Meet, go: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val room = constraints.maxHeight; val c = LocalContext.current; val least = with(LocalDensity.current) { 230.dp.roundToPx() }; val most = with(LocalDensity.current) { 520.dp.roundToPx() }
    // The picture takes whatever the words and buttons leave free. When large text leaves too little, the page scrolls.
    Layout({
        Orbits()
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Headline(); Spacer(Modifier.height(26.dp))
            val at = androidx.compose.ui.platform.LocalContext.current; LaunchedEffect(Unit) { kotlinx.coroutines.delay(3400); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Account.ready(at) } }
            GoogleKey("Continue with Google", Modifier.fillMaxWidth(), 58.dp) { if (Net.online) Account.google(c, "me") else Toast.say("No internet. Connect and try again.") }
            Spacer(Modifier.height(12.dp)); InkKey("Continue as guest", onClick = go); Spacer(Modifier.height(10.dp))
            Text("By continuing as a guest or signing in, you accept the", style = Type.small, color = look.muted, textAlign = TextAlign.Center)
            FlowRow(horizontalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                Rules("Terms") { Nav.go("terms") }; Text("and", style = Type.small, color = look.muted); Rules("Privacy") { Nav.go("privacy") }
            }
        }
    }, Modifier.verticalScroll(rememberScrollState())) { (art, words), k ->
        val low = words.measure(Constraints(maxWidth = minOf(k.maxWidth, most))); val top = art.measure(Constraints.fixed(k.maxWidth, maxOf(least, room - low.height)))
        layout(k.maxWidth, top.height + low.height) { top.place(0, 0); low.place((k.maxWidth - low.width) / 2, top.height) }
    }
}
@Composable private fun Rules(name: String, open: () -> Unit) = Box(Modifier.heightIn(min = 44.dp).tap(role = Role.Button, shape = RoundedCornerShape(12.dp), onClick = open).padding(horizontal = 8.dp), Alignment.Center) {
    val ink = look.link; Text(name, Modifier.drawBehind { drawLine(ink, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }, style = Type.small.copy(fontWeight = FontWeight(650)), color = ink)
}

@Composable private fun Orbits() = BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), Alignment.Center) {
    val w = min(maxWidth, 620.dp); val h = maxHeight
    val inner = min(w * .66f, h * .62f); val outer = min(w * 1.26f, h * .91f); val core = inner * .56f
    val t = rememberInfiniteTransition(label = "orbits")
    val a = t.animateFloat(0f, 360f, infiniteRepeatable(tween(90_000, easing = LinearEasing)), label = "near"); val b = t.animateFloat(0f, -360f, infiniteRepeatable(tween(130_000, easing = LinearEasing)), label = "far")
    val ring = if (look.dark) Color(0x30FFFFFF) else look.card
    val pop = remember { Animatable(0f) }; LaunchedEffect(Unit) { pop.animateTo(1f, spring(.62f, 160f)) }
    if (h >= 390.dp) { Box(Modifier.requiredRing(outer, ring)); away.forEach { Drift(it, outer, b, pop.asState()) } }
    Box(Modifier.requiredRing(inner, ring)); near.forEach { Drift(it, inner, a, pop.asState()) }
    Box(Modifier.graphicsLayer { val p = .4f + .6f * pop.value; scaleX = p; scaleY = p; alpha = pop.value.coerceIn(0f, 1f) }.size(core).background(if (look.dark) Color(0x14FFFFFF) else Color(0x73FFFFFF), CircleShape).border(2.dp, ring, CircleShape), Alignment.Center) { Cloud(core * .66f, floats = false) }
}
/** A circle that may be wider than the screen. */
@Composable private fun Modifier.requiredRing(d: Dp, c: Color) = fillMaxSize().drawBehind { drawCircle(c, d.toPx() / 2, style = Stroke(2.dp.toPx())) }
/** The drawing goes around, but always stands upright. */
@Composable private fun Drift(x: Thing, d: Dp, turn: State<Float>, pop: State<Float>) = Box(Modifier.graphicsLayer {
    val r = Math.toRadians((x.at + turn.value).toDouble()); val far = d.toPx() / 2; val p = .4f + .6f * pop.value
    translationX = (cos(r) * far).toFloat(); translationY = (sin(r) * far).toFloat(); scaleX = p; scaleY = p; alpha = pop.value.coerceIn(0f, 1f)
}) { if (x.tone != null) SketchDisc(x.mark, Color(x.tone), x.size.dp, Modifier.border(3.dp, Color.White, CircleShape)) else Sketch(x.mark, x.size.dp) }

private val swaps = listOf(Triple("Learn", "anything", Color(0xFF5B3FC4)), Triple("Play", "games", Color(0xFFC02468)), Triple("Listen to", "music", Color(0xFFA14A00)))
private val wave by lazy { PathParser().parsePathString("M3 6.8 C12 2.4 19 2.6 25 6 C31 9.4 37 8.8 44 5.4 C51 2.2 57 2.8 63 6 C69 9 76 8.6 83 5.4 C90 2.4 97 3 103 5.8 C110 8.8 119 7.8 129 3.4").toPath() }

/** The words change, because SAM is for more than one thing. */
@Composable private fun Headline() = BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "SAM. Learn, play and listen, your way."; heading() }, Alignment.Center) {
    val ruler = rememberTextMeasurer(); val d = LocalDensity.current; val base = Type.big.copy(lineHeight = 1.12.em, letterSpacing = (-.035).em)
    // The longest line must fit on the narrowest phone.
    val size = remember(maxWidth, d) { with(d) {
        val want = min(maxWidth * .121f, 50.dp); val style = base.copy(fontSize = want.toSp())
        val widest = swaps.maxOf { ruler.measure(it.first, style).size.width + ruler.measure(it.second, style).size.width } + want.toPx() * .88f; val room = maxWidth.toPx()
        if (widest > room) want * (room / widest * .97f) else want
    } }
    val style = with(d) { base.copy(fontSize = size.toSp()) }; var k by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2500); if (!Calm.on) k = (k + 1) % swaps.size } }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(size * .24f), verticalAlignment = Alignment.CenterVertically) {
            Swap(k) { Text(swaps[it].first, style = style, maxLines = 1, softWrap = false) }
            Box(Modifier.shadow(if (look.dark) 0.dp else 8.dp, RoundedCornerShape(size * .46f), ambientColor = Color(0x446A4FD4), spotColor = Color(0x446A4FD4)).background(if (look.dark) Color.White else look.card, RoundedCornerShape(size * .46f)).padding(start = size * .3f, end = size * .3f, top = size * .02f, bottom = size * .09f)) {
                Swap(k) { Text(swaps[it].second, style = style, color = swaps[it].third, maxLines = 1, softWrap = false) }
            }
        }
        Text("your way", Modifier.padding(top = size * .1f).drawBehind {
            val s = size.toPx() * .3f / 12f; withTransform({ translate((this@drawBehind.size.width - 132 * s) / 2, this@drawBehind.size.height - 12 * s); scale(s, s, Offset.Zero) }) { drawPath(wave, Color(0xFFD9481E), style = Stroke(3f, cap = StrokeCap.Round)) }
        }.padding(bottom = size * .26f), style = style, maxLines = 1, softWrap = false)
    }
}
@Composable private fun Swap(k: Int, word: @Composable (Int) -> Unit) = AnimatedContent(k, transitionSpec = { (slideInVertically(spring(.6f, 420f)) { it * 3 / 4 } + fadeIn(tween(200, 120))) togetherWith (slideOutVertically(tween(190)) { -it * 3 / 4 } + fadeOut(tween(170))) using SizeTransform(false) { _, _ -> tween(320) } }, contentAlignment = Alignment.Center, label = "word") { word(it) }
