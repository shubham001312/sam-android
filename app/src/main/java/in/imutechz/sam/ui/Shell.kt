package `in`.imutechz.sam.ui

import androidx.compose.ui.layout.layout
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.play.MiniPlayer
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.PlayerSheet
import `in`.imutechz.sam.play.playerPulled

/** Everything on screen: the page, SAM's top strip, the bar below, the small player, the big player, the sheet and the short message. */
@Composable fun Shell() {
    val here = Nav.here; val path = here.path; val top = here.path in Nav.roots
    val bars = top && path != "welcome"; val strip = bars && path != "feed"
    val keep = key(Nav.born) { rememberSaveableStateHolder() }; val typing = typing()
    // What a page remembered goes when the page is gone.
    val met = remember { HashSet<Int>() }; val ids = Nav.stack.map { it.id }
    LaunchedEffect(ids) { met.filter { it !in ids }.forEach { keep.removeState(it); met.remove(it) }; met += ids }
    BackHandler(Nav.stack.size > 1) { Nav.back() }
    val music by remember { derivedStateOf { Player.current != null } }; val over = remember { MutableTransitionState(false) }; over.targetState = Player.open && music
    // Under the open player, and under a video that fills the phone, nothing is drawn: nobody sees it, and it would cost every frame.
    Box(Modifier.fillMaxSize().drawWithContent { if (!Player.filled) drawContent() }) { Box(Modifier.fillMaxSize().drawWithContent { if (!(over.isIdle && over.currentState && playerPulled == 0f)) drawContent() }.whirl().background(look.whole)) {
        Column(Modifier.fillMaxSize()) {
            // The top strip stands still. What scrolls goes under the phone's clock, never through it.
            if (strip) TopStrip(path)
            Box(Modifier.weight(1f).then(if (strip) Modifier.consumeWindowInsets(androidx.compose.foundation.layout.WindowInsets.statusBars) else Modifier).imePadding()) {
                AnimatedContent(here, transitionSpec = { val w = Nav.turn; if (w == 0) fadeIn(tween(170)) togetherWith fadeOut(tween(110)) else (slideInHorizontally(tween(260)) { it / 6 * w } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(260)) { -it / 8 * w } + fadeOut(tween(140))) }, contentKey = { it.id }, label = "page") { s ->
                    keep.SaveableStateProvider(s.id) { Box(Modifier.fillMaxSize()) { Screen(s.path) } }
                }
            }
        }
        // While somebody types they are only not placed. Thrown away, both had to be built anew each time the keyboard closed.
        Column(Modifier.align(Alignment.BottomCenter).layout { m, c -> val p = m.measure(c); layout(p.width, p.height) { if (!typing) p.place(0, 0) } }.navigationBarsPadding().padding(horizontal = 12.dp).padding(bottom = 8.dp).widthIn(max = 560.dp), Arrangement.spacedBy(8.dp)) {
            if (music && path != "feed" && path != "welcome" && !path.startsWith("chat")) MiniPlayer()
            if (bars && path != "piku") BottomBar(path)
        }
        }
        AnimatedVisibility(over, enter = slideInVertically(tween(300)) { it }, exit = slideOutVertically(tween(240)) { it }) { BackHandler { Player.open = false }; PlayerSheet() }
        `in`.imutechz.sam.music.ShareDesk()
        Notice(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding()); Panels(); FlowCover(); Pops(); OrbitMenu(); Whirlpool()
    }
    val c = LocalContext.current
    LaunchedEffect(path) { `in`.imutechz.sam.core.Log.step(path); `in`.imutechz.sam.core.Frames.on(path) }
    // Once, before the first music page: what SAM needs from the phone.
    LaunchedEffect(path) { if (path == "music" && Me.now != null && `in`.imutechz.sam.me.Allow.due(c)) Nav.go("allow") }
    AskUpdate(); `in`.imutechz.sam.me.Announcement()
    `in`.imutechz.sam.me.SignCover()
}

/** The short message. By itself, so that a message does not make the whole screen anew. */
@Composable fun Notice(modifier: Modifier = Modifier) {
    val t = Toast.text ?: return
    Text(t, modifier.padding(start = 24.dp, end = 24.dp, bottom = if (Player.wide) 0.dp else if (Player.open) 40.dp else if (Player.current != null) 160.dp else 92.dp).shadow(10.dp, RoundedCornerShape(18.dp)).background(look.mini, RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = Color.White, style = Type.small)
}
@Composable private fun Panels() {
    val c = Sheet.content ?: return
    ModalBottomSheet({ Sheet.close() }, sheetState = rememberModalBottomSheetState(true), containerColor = look.card, contentColor = look.ink) { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 18.dp)) { c() } }
}
