package `in`.imutechz.sam.play

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The video. Until it begins, the cover stands here for a few seconds at most; then nothing lies on it. */
@Composable internal fun Film(s: Item, modifier: Modifier, least: Dp) = BoxWithConstraints(modifier) {
    var late by remember(s.face) { mutableStateOf(false) }; LaunchedEffect(s.face, Player.tuning) { if (Player.tuning) { delay(3500); late = true } }
    Box(Modifier.fillMaxWidth().height(maxOf(least, min(maxWidth * 9 / 16, maxHeight))).clip(RoundedCornerShape(20.dp)).background(Color.Black)) {
        if (!Player.floating && !Player.wide) TubeBox(Modifier.fillMaxSize())
        if (!Player.rolling && !late) Box(Modifier.fillMaxSize().tap("Play", shape = RoundedCornerShape(20.dp)) { if (!Player.playing) Player.resume() }) { Pic(s.art, Modifier.fillMaxSize(), RoundedCornerShape(20.dp), 720) }
    }
}

/** The cover, with its neighbours waiting outside the screen: swipe for the next or the last song. */
@Composable internal fun Covers(s: Item, modifier: Modifier) = BoxWithConstraints(modifier.fillMaxWidth(), Alignment.Center) {
    val side = min(maxWidth, maxHeight); val step = with(LocalDensity.current) { (maxWidth + 60.dp).toPx() }; val at = Player.at
    val seen = remember { object { var face = s.face; var at = at; var swiped = false } }
    // A song that came by itself or by a button slides in from its side. A swiped one is already in place.
    val x = remember(s.face) { val from = if (seen.face == s.face || seen.swiped) 0f else if (at < seen.at) -step else step; seen.face = s.face; seen.swiped = false; mutableFloatStateOf(from) }
    SideEffect { seen.at = at }
    LaunchedEffect(x) { if (x.floatValue != 0f) animate(x.floatValue, 0f, animationSpec = spring(.92f, 260f)) { v, _ -> x.floatValue = v } }
    val scope = rememberCoroutineScope()
    val pull = rememberDraggableState { d -> val to = x.floatValue + d; x.floatValue = if (to > 0 && Player.at <= 0 || to < 0 && Player.at >= Player.queue.lastIndex) x.floatValue + d * .22f else to }
    val dim = if (Player.tuning) rememberInfiniteTransition(label = "wait").animateFloat(1f, .72f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "wait") else rememberUpdatedState(1f)
    Box(Modifier.fillMaxSize().draggable(pull, Orientation.Horizontal, onDragStopped = { v -> scope.launch {
        val go = if ((x.floatValue < -step * .22f || v < -1000) && x.floatValue < 0 && Player.at < Player.queue.lastIndex) 1 else if ((x.floatValue > step * .22f || v > 1000) && x.floatValue > 0 && Player.at > 0) -1 else 0
        if (go == 0) animate(x.floatValue, 0f, animationSpec = spring(.85f, 380f)) { n, _ -> x.floatValue = n }
        else { animate(x.floatValue, -go * step, animationSpec = tween(190)) { n, _ -> x.floatValue = n }; val was = Player.current?.face; seen.swiped = Player.queue.getOrNull(Player.at + go)?.face != was; Player.jump(Player.at + go); if (!seen.swiped) x.floatValue = 0f }
    } }), Alignment.Center) {
        for (k in at - 1..at + 1) { val q = (if (k == at) s else Player.queue.getOrNull(k)) ?: continue
            key(k, q.face) { Pic(q.art, Modifier.size(side).graphicsLayer { translationX = x.floatValue + (k - at) * step; if (k == at) alpha = dim.value }.border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(30.dp)), RoundedCornerShape(30.dp), 720, if (q.live) R.drawable.art_radio else R.drawable.art_mix) }
        }
    }
}
