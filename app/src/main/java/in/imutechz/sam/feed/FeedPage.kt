package `in`.imutechz.sam.feed

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key as Keyboard
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.BarHeight
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Pull
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

internal val Night = Color(0xFF11100E)
internal val Soft = Color(0xFFC9C3B8)

/** Shorts over the whole screen: swipe for the next one, tap for sound, hold to pause (web: videos.js `feed`). */
@Composable fun FeedPage() {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); val place = remember { Nav.here.id }
    val frame = remember { FrameLayout(c).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS } }
    val pager = rememberPagerState(Deck.at.coerceIn(0, Deck.list.size)) { Deck.list.size + 1 }
    var active by remember { mutableIntStateOf(Deck.at.coerceIn(0, Deck.list.size)) }
    var started by remember { mutableStateOf(false) }
    // rolling: the video shows and its picture is gone. playing: YouTube says it runs. held: a finger keeps it still.
    var rolling by remember { mutableStateOf(false) }; var playing by remember { mutableStateOf(false) }; var paused by remember { mutableStateOf(false) }; var held by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }; var stuck by remember { mutableStateOf(false) }; var again by remember { mutableIntStateOf(0) }; var misses by remember { mutableIntStateOf(0) }; var flash by remember { mutableIntStateOf(0) }
    // YouTube said something about this video. Without that, its frame never loaded and is made again.
    var heard by remember { mutableStateOf(false) }
    // It ran, so a stop is a real one. It waits for the internet.
    var ran by remember { mutableStateOf(false) }; var dry by remember { mutableStateOf(false) }
    // How long this one really plays, for choosing the next ones.
    var watch by remember { mutableStateOf<Watch?>(null) }
    val card = Deck.list.getOrNull(active); val go = started && Nav.here.id == place && !Player.open; val cardNow by rememberUpdatedState(card); val goNow by rememberUpdatedState(go)

    LifecycleStartEffect(Unit) { started = true; onStopOrDispose { started = false; rolling = false; Cinema.sleep(frame); Videos.keep() } }
    DisposableEffect(Unit) { onDispose { Cinema.release(frame) } }
    LaunchedEffect(Unit) {
        if (Player.playing) Player.pause()
        // Music started from the notification wins: the Short goes on without sound.
        snapshotFlow { Player.playing }.collect { if (it && Deck.sound) { Deck.sound = false; Deck.hushed = true; Cinema.sound(frame, false) } else if (!it && Deck.hushed) { Deck.hushed = false; Deck.sound = true; Cinema.sound(frame, true) } }
    }
    LaunchedEffect(Net.online) { Videos.load() }
    // The next ones are ready long before they are needed: five wait, or three while the channels still answer.
    LaunchedEffect(Unit) { snapshotFlow { Triple(Videos.some && Deck.list.size - active <= (if (Videos.loaded) 5 else 3), Videos.version, Deck.list.size) }.collect { if (it.first) Deck.more() } }
    LaunchedEffect(pager) {
        // The next video starts just before its page has settled.
        snapshotFlow { if (abs(pager.currentPageOffsetFraction) < .12f) pager.currentPage else -1 }.filter { it >= 0 }.distinctUntilChanged().collect { n ->
            // The picture covers the next page at once, else the old video shows on it for a moment.
            if (n != active) { watch?.left = true; rolling = false }
            active = n; Deck.at = n
            launch { Videos.load() }
        }
    }
    // Their pictures are on the phone before the finger gets there.
    LaunchedEffect(active, Deck.list.size) {
        if (!Net.online) return@LaunchedEffect; delay(500)
        for (k in 2..3) Deck.list.getOrNull(active + k)?.let { early(c, it.clip.id) }
    }
    DisposableEffect(card?.n) { val w = card?.let { Watch(it.clip) }; watch = w; onDispose { w?.let(Likes::learn) } }

    fun first() { pager.requestScrollToPage(0); active = 0 }
    fun refresh() { scope.launch { Deck.refresh(::first) } }
    // The Feed tab was tapped while the Feed is open: that makes a new page, and the new one brings new videos.
    LaunchedEffect(Unit) { if (snapshotFlow { Nav.here }.first { it.id != place }.path == "feed") Deck.wish = true }
    LaunchedEffect(Unit) { snapshotFlow { Deck.wish && Nav.here.id == place }.filter { it }.collect { Deck.wish = false; refresh() } }

    fun show(n: Int) = scope.launch { delay(450); if (playing && !held && cardNow?.n == n) { rolling = true; slow = false } }
    LaunchedEffect(card?.n, go, Net.online, again) {
        if (card == null || !go) { rolling = false; slow = false; Cinema.pause(frame)
            // The videos are still being found: a good moment to get the player ready.
            if (go && !Cinema.made) { delay(500); Cinema.warm(c) }
            return@LaunchedEffect
        }
        // Only the internet changed: what plays goes on.
        if (rolling && Cinema.has(frame, card.clip.id)) { if (dry && Net.online) Cinema.resume(frame); return@LaunchedEffect }
        rolling = false; playing = false; paused = false; held = false; slow = false; stuck = false; ran = false; dry = false
        if (!Net.online) { Cinema.pause(frame); return@LaunchedEffect }
        // Making the web view stops the phone for a moment. It waits until the page has come in and shows the picture.
        if (!Cinema.made) delay(300)
        val n = card.n; if (!heard) Cinema.again(frame); heard = false
        Cinema.play(frame, card.clip.id, 0.0, true, Deck.sound, Ear(
            now = { state, t, d -> heard = true; if (!held) watch?.hear(t, d); when (state) { 1 -> if (!goNow || cardNow?.n != n) Cinema.pause(frame) else { playing = true; ran = true; dry = false; stuck = false; if (!held) { paused = false; misses = 0; show(n) } }; 2 -> { playing = false; if (!held && ran) paused = true }; 3 -> dry = true; else -> {} } },
            bad = { code ->
                if (!Net.online) { rolling = false; Cinema.again(frame) }
                // Some owners block playback in other apps. Those are skipped instead of showing an error.
                else if (++misses > 6) { stuck = true; rolling = false; Cinema.again(frame) }
                else { Videos.bad(card.clip.id, code); Deck.refuse(card) }
            },
            gone = { rolling = false; playing = false; if (++misses < 3) again++ else stuck = true },
            round = { watch?.round() }))
        Videos.saw(card.clip.id)
        if (Store["shortsTip"] == null) { Store["shortsTip"] = "1"; Toast.say(if (Deck.sound) "Tap to mute. Hold to pause." else "Tap for sound. Hold to pause.") }
        delay(1600); if (!rolling && !held) slow = true
        // YouTube says "stopped" for a moment while a video loads. Only when it stays like that it needs a tap.
        launch { delay(1500); if (heard && !ran && !playing && !dry && !held) paused = true }
        // Never leave the picture on top for good. A player that says nothing at all never loaded.
        delay(5400); if (!heard) delay(8000)
        if (!rolling && !held && !stuck) { slow = false; if (heard) rolling = true else stuck = true }
    }
    fun retry() { misses = 0; Cinema.again(frame); again++ }
    fun tap() {
        val k = card ?: return; if (stuck || !Net.online) return
        // If the phone stopped the video by itself, the first tap starts it again.
        if (!playing) { paused = false; if (Cinema.has(frame, k.clip.id)) Cinema.resume(frame) else again++; return }
        Deck.sound = !Deck.sound; Deck.hushed = false; if (Deck.sound && Player.playing) Player.pause(); Cinema.sound(frame, Deck.sound); flash++
    }
    fun hold(on: Boolean) { if (on == held || on && (stuck || !playing)) return; held = on; if (on) { rolling = false; Cinema.pause(frame) } else if (go) Cinema.resume(frame) }
    fun move(step: Int) { scope.launch { pager.animateScrollToPage((pager.currentPage + step).coerceIn(0, Deck.list.size)) } }

    val keys = remember { FocusRequester() }; LaunchedEffect(Unit) { runCatching { keys.requestFocus() } }
    val roof = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxSize().background(Night).onKeyEvent { e -> val step = when (e.key) { Keyboard.DirectionDown -> 1; Keyboard.DirectionUp -> -1; else -> 0 }; if (step != 0 && e.type == KeyEventType.KeyDown) move(step); step != 0 }.focusRequester(keys).focusable()) {
        val wide = minOf(maxWidth, maxHeight * 9 / 16); val low = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + BarHeight + 20.dp
        Pull(Deck.busy, ::refresh, Modifier.fillMaxSize(), roof) {
            // The one player lies under the pages and moves with the page it belongs to. The pages take every touch.
            AndroidView({ (frame.parent as? ViewGroup)?.removeView(frame); frame }, Modifier.fillMaxSize().clearAndSetSemantics {}.graphicsLayer { translationY = (active - pager.currentPage - pager.currentPageOffsetFraction) * size.height })
            VerticalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, flingBehavior = PagerDefaults.flingBehavior(pager, snapPositionalThreshold = .2f), key = { k -> Deck.list.getOrNull(k)?.n ?: "end${Deck.list.size}" }) { k ->
                val s = Deck.list.getOrNull(k)
                if (s == null) End(low, { go && k == active }, onNew = ::refresh, onAgain = { scope.launch { Deck.replay(::first) } })
                else Short(s, wide, low, seen = { k == active && rolling && !stuck }, onTap = { if (k == active) tap() }, onHold = { if (k == active) hold(it) }, onMove = ::move) {
                    if (k == active) {
                        if (stuck) Note("Videos won’t play right now", "They aren’t loading. Try again in a moment.", "Try again", ::retry)
                        else if (!Net.online && (!rolling || dry)) Note("No internet", "Shorts play again when you’re back online.")
                        else if (paused && !held) Disc(Icons.Play)
                        else if (slow && !held) CircularProgressIndicator(Modifier.size(34.dp), color = Color.White, strokeWidth = 3.dp)
                        Flash(flash)
                    }
                }
            }
        }
        RoundKey(Again, "New videos", Modifier.align(Alignment.TopEnd).padding(top = roof + 6.dp, end = 12.dp), icon = 22.dp, tint = Color.White, back = Color(0x66000000), enabled = !Deck.busy, onClick = ::refresh)
    }
}
internal val Again by lazy { Icons.line("M19.500 12a7.500 7.500 0 1 1-2.300-5.400L19.500 9M19.500 4v5h-5") }
