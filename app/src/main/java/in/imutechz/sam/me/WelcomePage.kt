package `in`.imutechz.sam.me

import `in`.imutechz.sam.ui.Art
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.music.myTongues
import `in`.imutechz.sam.music.tongues
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.SymbolDisc
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.sin
import coil3.compose.AsyncImage

@Composable fun WelcomePage(only: Int?) {
    val fixed = remember(only) { val p = Me.now; when { p == null -> { if (Meet.first.scene == Meet.Scene.Ready) Meet.again(); null }; only != null && only in 1..4 -> Meet(only, only, p).apply { if (only == 4) tongues = myTongues() }; else -> Meet(1, null, p, edit = only == 0) } }
    val m = fixed ?: Meet.first; val focus = LocalFocusManager.current
    Box(Modifier.fillMaxSize()) {
        if (look.name == "Light") {
            // As tall as the screen, so it stands still when the keyboard comes.
            val tall = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
            AsyncImage(R.drawable.aura, null, Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, true).height(tall), contentScale = ContentScale.Crop)
        }
        BackHandler(m.scene != Meet.Scene.Steps || m.mayBack) { if (m.scene == Meet.Scene.Steps) { focus.clearFocus(); m.back() } }
        AnimatedContent(Triple(m, m.scene, m.step), transitionSpec = { (fadeIn(tween(240, 60)) + slideInVertically(tween(320)) { it / 40 }) togetherWith fadeOut(tween(120)) }, label = "step") { (m, scene, step) ->
            val go = { focus.clearFocus(); m.next() }
            when (scene) {
                Meet.Scene.Nice -> Nice(m); Meet.Scene.Ready -> Prepare(m)
                else -> when (step) { 0 -> Hello(m, go); 1 -> NameStep(m, go); 2 -> GoalStep(m, go); 4 -> SongStep(m, go); 5 -> SingerStep(m, go); else -> FieldStep(m, go) }
            }
        }
    }
}

/** The question "What do you listen to?", shown once in Music when it was skipped before. */
fun askTongues() {
    fun known() = Store.has("tongues") || Store["tonguesAsked"] != null
    if (known()) return
    main.launch {
        delay(700); if (known() || Me.now == null || Nav.here.path != "music" || Sheet.content != null || Player.open) return@launch
        Store["tonguesAsked"] = "1"
        Sheet.open {
            var l by remember { mutableStateOf(emptyList<String>()) }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Cloud(96.dp, happy = true); Spacer(Modifier.height(10.dp))
                Text("What do you\nlisten to?", Modifier.semantics { heading() }, style = Type.title.copy(fontSize = 27.sp, lineHeight = 31.sp), textAlign = TextAlign.Center); Spacer(Modifier.height(20.dp))
                TongueKeys(l) { k -> l = if (k in l) l - k else l + k }; Spacer(Modifier.height(22.dp))
                InkKey(if (l.isEmpty()) "Pick at least one" else "Done", l.isNotEmpty(), RoundedCornerShape(20.dp)) { Store.put("tongues", l); Sheet.close() }
            }
        }
    }
}

// ---- Step 0

internal class Thing(val mark: String, val at: Float, val size: Int, val tone: Long? = null)
/** Draws up what the first pages show, away from the screen. */
internal fun readyWelcome() { Art.mark("sam"); (near + away).forEach { Art.mark(it.mark) }; Choices.goals.forEach { Art.symbol(it.icon) }; Choices.groups.forEach { g -> g.fields.forEach { f -> Me.allFields[f.key]?.let { Art.symbol(it.icon) } } } }
internal val near = listOf(Thing("learn", -118f, 66), Thing("rocket", -48f, 58, 0xFFE3D6FF), Thing("code", 22f, 62), Thing("pencil", 88f, 58, 0xFFFFD3DF), Thing("calendar", 158f, 60))
internal val away = listOf(Thing("star", -112f, 58, 0xFFFFE6A3), Thing("trophy", -66f, 60), Thing("chart", -24f, 58, 0xFFC9F0D6), Thing("business", 38f, 60), Thing("palette", 142f, 58), Thing("coffee", -160f, 58, 0xFFCFE6FF))

// ---- Between the steps

@Composable internal fun Nice(m: Meet) {
    LaunchedEffect(Unit) { delay(1500); m.scene = Meet.Scene.Steps; m.step = 2 }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Cloud(190.dp, happy = true); Spacer(Modifier.height(26.dp))
        Column(Modifier.semantics(true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Nice to meet you" + if (m.who.name.isEmpty()) "." else "", style = Type.big, textAlign = TextAlign.Center)
            if (m.who.name.isNotEmpty()) Text(m.who.name, style = Type.big, color = look.link, textAlign = TextAlign.Center)
        }
    }
}

/** Each field flies into SAM's mark when its own videos have really arrived. Slow internet never traps anyone here. */
@Composable private fun Prepare(m: Meet) {
    val fields = remember { m.who.fields.filter { it in Me.allFields }.ifEmpty { listOf("cs", "jobs") }.take(8) }; val got = remember { mutableStateListOf<String>() }
    var title by remember { mutableStateOf("Setting up your SAM") }; var say by remember { mutableStateOf("Finding videos for you…") }; var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Not tied to this page: what is still on its way goes on loading for the feed.
        val load = main.launch { runCatching { Videos.load(true) { f -> main.launch { if (!done && f !in got) { got += f; Me.allFields[f]?.let { say = "Found videos for ${it.topic}" } } } } } }
        val least = launch { delay(1900) }
        withTimeoutOrNull(9000) { joinAll(load, least) }
        val some = got.isNotEmpty(); done = true; got += fields.filter { it !in got }; delay(450)
        title = if (m.who.name.isNotEmpty()) "All set, ${m.who.name}" else "All set"
        say = if (some) "Your videos are waiting." else if (!Net.online) "Your videos come when you have internet." else "Your videos are still on the way."
        delay(1100); if (Nav.here.path == "welcome") Nav.root("music")
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth; val r = min(wide * .37f, 170.dp); val turn = rememberInfiniteTransition(label = "gather").animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "gather")
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 24.dp, vertical = 30.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(r * 2 + 66.dp), Alignment.Center) {
                Cloud(min(wide * .42f, 180.dp), happy = done, busy = !done)
                fields.forEachIndexed { k, f -> Me.allFields[f]?.let { x -> val near by animateFloatAsState(if (f in got) 1f else 0f, tween(560), label = "fly")
                    Box(Modifier.graphicsLayer { val a = Math.toRadians((turn.value + 360f * k / fields.size).toDouble()); val d = r.toPx() * (1 - near); translationX = (cos(a) * d).toFloat(); translationY = (sin(a) * d).toFloat(); val s = 1f - .9f * near; scaleX = s; scaleY = s; alpha = ((1 - near) * 2.5f).coerceIn(0f, 1f) }) { SymbolDisc(x.icon, Color(x.soft), Color(x.strong), 58.dp, Modifier.border(3.dp, Color.White, CircleShape)) } } }
            }
            Spacer(Modifier.height(24.dp)); Text(title, style = Type.big.copy(fontSize = 31.sp, lineHeight = 36.sp), textAlign = TextAlign.Center)
            Text(say, Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = Type.body.copy(fontSize = 17.sp), color = look.muted, textAlign = TextAlign.Center)
        }
    }
}
