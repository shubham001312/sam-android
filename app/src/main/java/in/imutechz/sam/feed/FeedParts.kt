package `in`.imutechz.sam.feed

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Type
import kotlinx.coroutines.flow.first

// A few Shorts have no tall picture. Those get the sharp wide one, cut to the middle, and are remembered so the wrong one isn't asked again.
private val noTall = mutableStateMapOf<String, Boolean>()
private fun pic(id: String) = when (noTall[id]) { null -> "https://i.ytimg.com/vi_webp/$id/oar2.webp"; true -> "https://i.ytimg.com/vi/$id/hq720.jpg"; else -> "https://i.ytimg.com/vi/$id/hqdefault.jpg" }
private fun noPic(id: String) { if (Net.online) noTall[id] = id !in noTall }
/** Only fetched, not made into a picture: that happens when its page is there. */
@OptIn(coil3.annotation.ExperimentalCoilApi::class) internal fun early(c: Context, id: String) { SingletonImageLoader.get(c).enqueue(ImageRequest.Builder(c).data(pic(id)).size(32, 32).memoryCachePolicy(CachePolicy.DISABLED).decoderFactory(coil3.decode.BlackholeDecoder.Factory()).listener(onError = { _, _ -> if (Net.online && id !in noTall) { noPic(id); early(c, id) } }).build()) }

@Composable internal fun Short(s: Deck.Card, wide: Dp, low: Dp, seen: () -> Boolean, onTap: () -> Unit, onHold: (Boolean) -> Unit, onMove: (Int) -> Unit, middle: @Composable () -> Unit) {
    val v = s.clip; val name = remember(v) { v.title.replace(Regex("\\s*#\\S+"), "").trim().ifEmpty { v.title } }; val by = (if (v.revision) "Again · " else "") + v.channel.ifEmpty { "YouTube" }
    val tap by rememberUpdatedState(onTap); val hold by rememberUpdatedState(onHold); val open = seen()
    val cover = animateFloatAsState(if (open) 0f else 1f, tween(if (open) 160 else 0), label = "cover")
    Box(Modifier.fillMaxSize().pointerInput(s.n) {
        awaitEachGesture {
            awaitFirstDown(); var up: PointerInputChange? = null; var done = false
            withTimeoutOrNull(230) { up = waitForUpOrCancellation(); done = true }
            if (done) { up?.let { it.consume(); tap() } } else { hold(true); try { waitForUpOrCancellation()?.consume() } finally { hold(false) } }
        }
    }.semantics(mergeDescendants = true) {
        contentDescription = "$name, $by"; onClick(if (Deck.sound) "Sound off" else "Sound on") { tap(); true }
        customActions = listOf(CustomAccessibilityAction("Next video") { onMove(1); true }, CustomAccessibilityAction("Previous video") { onMove(-1); true })
    }, Alignment.Center) {
        // YouTube draws its buttons on a paused video, so the picture also stands in while it is held.
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = cover.value }.background(Night), Alignment.Center) {
            val u = pic(v.id); AsyncImage(u, null, Modifier.width(wide).fillMaxHeight(), contentScale = ContentScale.Crop, onError = { if (pic(v.id) == u) noPic(v.id) })
        }
        Column(Modifier.align(Alignment.BottomCenter).width(wide).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xB0000000)))).padding(start = 18.dp, end = 18.dp, top = 70.dp, bottom = low)) {
            Text(by, style = Type.small, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(2.dp))
            Text(name, style = Type.strong, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        middle()
    }
}

@Composable internal fun Disc(i: ImageVector, modifier: Modifier = Modifier) = Box(modifier.size(74.dp).background(Color(0x99000000), CircleShape), Alignment.Center) { Ico(i, 32.dp, Color.White) }
/** The speaker that shows for a moment after a tap. */
@Composable internal fun Flash(n: Int) {
    val a = remember { Animatable(1f) }; val first = remember { n }
    LaunchedEffect(n) { if (n != first) { a.snapTo(0f); a.animateTo(1f, tween(750, easing = LinearEasing)) } }
    Disc(if (Deck.sound) Icons.Speaker else Icons.Mute, Modifier.graphicsLayer { val x = a.value; alpha = if (x < .2f) x / .2f else if (x < .6f) 1f else (1 - x) / .4f; val k = .7f + .3f * minOf(1f, x / .2f); scaleX = k; scaleY = k })
}
@Composable internal fun Note(title: String, text: String, key: String? = null, onKey: () -> Unit = {}) =
    Column(Modifier.padding(horizontal = 28.dp).widthIn(max = 360.dp).background(Color(0xCC11100E), RoundedCornerShape(24.dp)).padding(22.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        Text(title, style = Type.head, color = Color.White, textAlign = TextAlign.Center); Text(text, style = Type.body, color = Soft, textAlign = TextAlign.Center)
        if (key != null) { Spacer(Modifier.height(6.dp)); Key(key, onClick = onKey) }
    }

/** The last page: still looking, nothing found, or everything seen. */
@Composable internal fun End(low: Dp, live: () -> Boolean, onNew: () -> Unit, onAgain: () -> Unit) {
    if (Videos.loading || !Videos.some || Deck.looking) return Wait(low, live())
    val none = Videos.nothing
    Column(Modifier.fillMaxSize().background(Night).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 30.dp).padding(top = 40.dp, bottom = low), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        val quiet = Color(0xFF2B2925)
        Text(if (!none) "You’re caught up" else if (!Net.online) "No internet" else "Couldn’t get your videos", style = Type.title, color = Color.White, textAlign = TextAlign.Center)
        Text(if (!none) "That’s everything new in your fields." else if (!Net.online) "Shorts need the internet. They load by themselves when you’re back online." else "Nothing came back. Try again in a moment.", style = Type.body, color = Soft, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp)); val m = Modifier.widthIn(min = 220.dp)
        if (Videos.anyShort) Key("Watch again", m, icon = Icons.Repeat, onClick = onAgain)
        if (Net.online) Key(if (none) "Try again" else "Look for new ones", m, back = quiet, ink = Color.White) { onNew() }
        if (!none) Key("Add fields", m, back = quiet, ink = Color.White) { Nav.go("welcome/3") }
    }
}
/** It lies one page below the last Short, so it only moves when somebody sees it. */
@Composable private fun Wait(low: Dp, live: Boolean) {
    val still = remember { mutableFloatStateOf(1f) }; val x = if (live) rememberInfiniteTransition(label = "wait").animateFloat(.45f, 1f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "wait") else still
    Box(Modifier.fillMaxSize().background(Night).semantics { contentDescription = "Getting videos for you"; liveRegion = LiveRegionMode.Polite }) {
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = x.value }.background(Color(0xFF1B1A20)).padding(start = 18.dp, end = 18.dp, bottom = low), Arrangement.spacedBy(10.dp, Alignment.Bottom)) {
            Box(Modifier.fillMaxWidth(.42f).height(13.dp).background(Color(0x24FFFFFF), RoundedCornerShape(7.dp))); Box(Modifier.fillMaxWidth(.74f).height(16.dp).background(Color(0x24FFFFFF), RoundedCornerShape(8.dp)))
        }
    }
}
