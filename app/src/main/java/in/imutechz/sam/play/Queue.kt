package `in`.imutechz.sam.play

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.music.lineKeys
import `in`.imutechz.sam.music.newListOf
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap

/** What plays next. The handle at the end of a line drags the song to another place. */
@Composable internal fun QueuePane(modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) {
    val first = Player.at + 1; val rest = Player.queue.toList().drop(first); val keys = lineKeys(rest); val endless = Store["autoRadio"] != "off"
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Flip("Never-ending radio", endless, Modifier.weight(1f, false)) { Player.endless(it) }
        Text("Save list", Modifier.tap(shape = RoundedCornerShape(12.dp)) { newListOf(Player.queue.filter { !it.live }) }.heightIn(min = 44.dp).padding(horizontal = 8.dp, vertical = 12.dp), style = Type.small.copy(fontWeight = Type.strong.fontWeight), maxLines = 1)
    }
    if (rest.isEmpty()) { Quiet("Nothing after this song", if (endless) "Similar songs join in a moment." else "Turn on the never-ending radio and similar songs follow."); return@Column }

    val list = rememberLazyListState(); val touch = LocalHapticFeedback.current; val keysNow by rememberUpdatedState(keys); val firstNow by rememberUpdatedState(first)
    var held by remember { mutableStateOf<String?>(null) }; var dy by remember { mutableFloatStateOf(0f) }; val due = remember { intArrayOf(-1) }
    /** Changes places as soon as the middle of the held line is over another one. */
    fun settle() {
        val seen = list.layoutInfo.visibleItemsInfo; val me = seen.firstOrNull { it.key == held } ?: return
        if (due[0] >= 0 && me.index != due[0]) return else due[0] = -1   // the last change isn't on screen yet
        val middle = me.offset + dy + me.size / 2f; val to = seen.firstOrNull { it.index != me.index && middle >= it.offset && middle < it.offset + it.size } ?: return
        if (me.index !in keysNow.indices || to.index !in keysNow.indices) return
        if (me.index == list.firstVisibleItemIndex || to.index == list.firstVisibleItemIndex) list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        dy += me.offset - if (to.index > me.index) to.offset + to.size - me.size else to.offset; due[0] = to.index; Player.move(firstNow + me.index, firstNow + to.index); touch.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    LaunchedEffect(held) {
        if (held != null) while (true) { withFrameNanos { }; val i = list.layoutInfo; val me = i.visibleItemsInfo.firstOrNull { it.key == held } ?: continue
            val top = me.offset + dy; val over = if (top < i.viewportStartOffset) top - i.viewportStartOffset else (top + me.size - i.viewportEndOffset).coerceAtLeast(0f)
            if (over != 0f) { dy += list.scrollBy((over * .18f).coerceIn(-22f, 22f)); settle() } }
    }
    LazyColumn(Modifier.weight(1f), list, PaddingValues(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(rest, key = { k, _ -> keys[k] }) { k, s ->
            val key = keys[k]; val up = held == key
            Row((if (up) Modifier.zIndex(1f).graphicsLayer { translationY = dy } else Modifier.animateItem()).fillMaxWidth().tap(shape = RoundedCornerShape(18.dp), onLong = { songMenu(s) }) { val j = keysNow.indexOf(key); if (j >= 0) Player.jump(firstNow + j) }
                .background(if (up) Color(0xFF4A4458) else look.soft).border(1.dp, look.line, RoundedCornerShape(18.dp)).padding(start = 7.dp, top = 6.dp, bottom = 6.dp)
                .semantics { customActions = listOfNotNull(CustomAccessibilityAction("Move up") { Player.move(first + k, first + k - 1); true }.takeIf { k > 0 }, CustomAccessibilityAction("Move down") { Player.move(first + k, first + k + 1); true }.takeIf { k < rest.lastIndex }) }, verticalAlignment = Alignment.CenterVertically) {
                Pic(s.art, Modifier.size(46.dp), RoundedCornerShape(12.dp), 160); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text(s.title, style = Type.strong, maxLines = 1, overflow = TextOverflow.Ellipsis); if (s.by.isNotEmpty()) Text(s.by, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                RoundKey(Icons.Close, "Remove ${s.title}", icon = 17.dp) { val j = keysNow.indexOf(key); if (j >= 0) Player.remove(firstNow + j) }
                Box(Modifier.size(44.dp, 48.dp).semantics { contentDescription = "Drag to move" }.pointerInput(key) {
                    awaitEachGesture {
                        val d = awaitFirstDown(); d.consume(); held = key; dy = 0f; due[0] = -1; touch.performHapticFeedback(HapticFeedbackType.LongPress)
                        try { while (true) { val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break; dy += c.positionChange().y; c.consume(); settle(); if (!c.pressed) break } } finally { held = null; dy = 0f }
                    }
                }, Alignment.Center) { Ico(Icons.Grip, 20.dp) }
            }
        }
    }
}
