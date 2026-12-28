package `in`.imutechz.sam.play

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.R
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The small player above the bar: touch it to open, swipe it sideways for another song. */
@Composable fun MiniPlayer() {
    val s = Player.current ?: return; val scope = rememberCoroutineScope(); var x by remember { mutableFloatStateOf(0f) }; var wide by remember { mutableFloatStateOf(1f) }
    val pull = rememberDraggableState { d -> val to = x + d; x = if (to > 0 && Player.at <= 0 || to < 0 && Player.at >= Player.queue.lastIndex) x + d * .25f else to }
    Row(Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(24.dp)).background(look.mini, RoundedCornerShape(24.dp)).border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(24.dp)).heightIn(min = 64.dp).padding(start = 7.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clipToBounds().draggable(pull, Orientation.Horizontal, onDragStopped = { v -> scope.launch {
            wide = maxOf(1f, wide); val go = if ((x < -wide * .28f || v < -1100) && x < 0 && Player.at < Player.queue.lastIndex) 1 else if ((x > wide * .28f || v > 1100) && x > 0 && Player.at > 0) -1 else 0
            if (go != 0) { animate(x, -go * wide, animationSpec = tween(130)) { n, _ -> x = n }; Player.jump(Player.at + go); x = go * wide * .6f }
            animate(x, 0f, animationSpec = spring(.85f, 500f)) { n, _ -> x = n }
        } }).tap("Open the player: ${s.title}", shape = RoundedCornerShape(20.dp)) { Player.open = true }.graphicsLayer { wide = size.width; translationX = x; alpha = 1f - (abs(x) / maxOf(1f, size.width)).coerceIn(0f, 1f) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).graphicsLayer {}.songRing(), Alignment.Center) { Pic(s.art, Modifier.size(43.dp), CircleShape, 160, if (s.live) R.drawable.art_radio else R.drawable.art_mix) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) { Text(s.title, style = Type.strong.copy(fontSize = 15.sp, lineHeight = 20.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis); if (s.by.isNotEmpty()) Text(s.by, style = Type.small.copy(fontSize = 13.sp), color = Color(0xFFEFEAFF), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Box(contentAlignment = Alignment.Center) {
            RoundKey(if (Player.playing) Icons.Pause else Icons.Play, if (Player.playing) "Pause" else "Play", icon = 25.dp, tint = Color.White) { Player.toggle() }
            if (Player.tuning) CircularProgressIndicator(Modifier.size(42.dp), Color.White, 2.5.dp)
        }
        RoundKey(Icons.Next, "Next song", icon = 23.dp, tint = Color.White) { Player.next() }
        RoundKey(Icons.Close, "Stop the music", icon = 17.dp, tint = Color.White) { Player.stop() }
    }
}
/** How much of the song is over, as a ring around the cover. */
@Composable private fun Modifier.songRing(): Modifier {
    val now = songClock(500, !Player.open)
    return drawBehind {
        val w = 3.dp.toPx(); val box = Size(size.width - w, size.height - w); val from = Offset(w / 2, w / 2); val part = if (Player.length > 0 && Player.current?.live != true) (now.value / Player.length).toFloat().coerceIn(0f, 1f) else 0f
        drawArc(Color(0x40FFFFFF), 0f, 360f, false, from, box, style = Stroke(w)); if (part > 0) drawArc(Color.White, -90f, 360 * part, false, from, box, style = Stroke(w, cap = StrokeCap.Round))
    }
}
