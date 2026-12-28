package `in`.imutechz.sam.music

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap

// ---- Choosing several songs, and changing their order
/** Moves a line of [list] with the finger. [move] swaps in the list on screen, [drop] saves it. */
private class Drag(val list: LazyListState, val move: (Int, Int) -> Unit, val drop: () -> Unit) {
    var key by mutableStateOf<Any?>(null); private set
    var dy by mutableFloatStateOf(0f); private set
    private var want = -1
    private fun row() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
    fun start(k: Any) { key = k; dy = 0f; want = -1 }
    fun by(d: Float) { dy += d; swap() }
    fun end() { if (key == null) return; key = null; dy = 0f; drop() }
    private fun swap() {
        val me = row() ?: return; if (want >= 0 && me.index != want) return; want = -1
        val mid = (me.offset + dy + me.size / 2f).toInt(); val to = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key != key && mid in it.offset..<it.offset + it.size } ?: return
        // The list holds on to its first line. Without this it would travel with a line dragged from there.
        if (me.index == list.firstVisibleItemIndex || to.index == list.firstVisibleItemIndex) list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        val lands = if (to.index > me.index) to.offset + to.size - me.size else to.offset
        move(me.index, to.index); dy += me.offset - lands; want = to.index
    }
    /** At the edges the list scrolls along, as long as the finger stays there. */
    suspend fun roll(edge: Float) {
        while (key != null) {
            withFrameNanos { }; val me = row() ?: continue; val i = list.layoutInfo; val top = me.offset + dy; val low = i.viewportEndOffset - i.afterContentPadding
            val v = when { top < i.viewportStartOffset + edge / 3 -> -((i.viewportStartOffset + edge / 3 - top) / 5).coerceAtMost(26f); top + me.size > low -> ((top + me.size - low) / 5).coerceAtMost(26f); else -> 0f }
            if (v != 0f) { dy += list.scrollBy(v); swap() }
        }
    }
}
@Composable internal fun Picking(id: String, songs: List<Item>, onEnd: () -> Unit) {
    val own = id.startsWith("list-"); val can = own || id == "liked" || id == "history" || id == "files" || id == "downloads"
    val rows = remember { mutableStateListOf<Pair<String, Item>>() }; val on = remember { mutableStateListOf<String>() }; val touch = LocalHapticFeedback.current; val list = rememberLazyListState()
    // The list on screen follows the saved one, except when both already say the same.
    LaunchedEffect(songs) { if (rows.map { it.second } != songs) { rows.clear(); rows.addAll(lineKeys(songs).zip(songs)); on.retainAll(rows.map { it.first }.toSet()) } }
    fun keep() { if (own) { val s = rows.map { it.second }; Lists.mine = Lists.mine.map { if ("list-${it.id}" == id) it.copy(songs = s) else it } } }
    val drag = remember(list) { Drag(list, { a, b -> if (a in rows.indices && b in rows.indices) { rows.add(b, rows.removeAt(a)); touch.performHapticFeedback(HapticFeedbackType.SegmentTick) } }) { keep() } }
    if (drag.key != null) { val edge = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.toPx() }; LaunchedEffect(drag) { drag.roll(edge) } }
    fun chosen() = rows.filter { it.first in on }.map { it.second }
    fun remove() {
        val gone = chosen(); val left = rows.filter { it.first !in on }.map { it.second }; if (gone.isEmpty()) return; val names = gone.map { it.key }.toSet()
        val word = songCount(gone.size); val go = {
            when { own -> Lists.mine = Lists.mine.map { if ("list-${it.id}" == id) it.copy(songs = left) else it }; id == "liked" -> Lists.liked = Lists.liked.filter { it.key !in names }; id == "history" -> Lists.played = Lists.played.filter { it.key !in names }; else -> gone.forEach(Saved::remove) }
            on.clear(); Toast.say("$word removed"); if (left.isEmpty()) onEnd()
        }
        when (id) { "files" -> sure("Remove $word from SAM?", "The original files on your phone are untouched.", "Remove", then = go); "downloads" -> sure("Remove $word from this phone?", "You can download them again while they are offered.", "Remove", then = go); else -> go() }
    }
    BackHandler { onEnd() }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundKey(Icons.Close, "Done", onClick = onEnd)
                Text(if (on.isEmpty()) "Choose songs" else "${on.size} chosen", Modifier.weight(1f).padding(horizontal = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = Type.head, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val all = rows.isNotEmpty() && on.size == rows.size
                Text(if (all) "None" else "All", Modifier.tap(shape = RoundedCornerShape(14.dp)) { on.clear(); if (!all) on.addAll(rows.map { it.first }) }.heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 11.dp), style = Type.strong, color = look.link)
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, PaddingValues(top = 4.dp, bottom = bottomRoom() + 24.dp)) {
                itemsIndexed(rows, key = { _, r -> r.first }, contentType = { _, _ -> "song" }) { k, (key, s) ->
                    val held = drag.key == key; val mark = key in on; val flip = { if (key in on) on.remove(key) else on.add(key); Unit }
                    TrackRow(s, subOf(s), (if (held) Modifier.zIndex(1f).graphicsLayer { translationY = drag.dy } else Modifier.animateItem()).padding(horizontal = Side).padding(bottom = 9.dp).then(if (held) Modifier.shadow(12.dp, RoundedCornerShape(18.dp)) else Modifier)
                        .semantics { selected = mark; if (own) customActions = listOfNotNull(CustomAccessibilityAction("Move up") { rows.add(k - 1, rows.removeAt(k)); keep(); true }.takeIf { k > 0 }, CustomAccessibilityAction("Move down") { rows.add(k + 1, rows.removeAt(k)); keep(); true }.takeIf { k < rows.lastIndex }) },
                        lead = {
                            Box(Modifier.padding(start = 4.dp).size(26.dp).background(if (mark) look.main else Color.Transparent, CircleShape).border(1.5.dp, if (mark) Color.Transparent else look.muted, CircleShape), Alignment.Center) { if (mark) Ico(Icons.Check, 17.dp, Color.White) }
                            Spacer(Modifier.width(12.dp)); Pic(s.art, Modifier.size(46.dp), RoundedCornerShape(12.dp), 160)
                        },
                        end = if (own) ({
                            val now by rememberUpdatedState(key)
                            Box(Modifier.size(48.dp).semantics { contentDescription = "Drag to move ${s.title}" }.pointerInput(drag) { detectVerticalDragGestures({ touch.performHapticFeedback(HapticFeedbackType.LongPress); drag.start(now) }, { drag.end() }, { drag.end() }) { p, d -> p.consume(); drag.by(d) } }, Alignment.Center) { Ico(Icons.Grip, 24.dp, look.muted) }
                        }) else null, chosen = mark, onLong = null, onClick = flip)
                }
            }
        }
        val pad = if (Player.current != null) 82.dp else 10.dp
        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 12.dp).padding(bottom = pad).fillMaxWidth().shadow(if (look.dark) 0.dp else 12.dp, RoundedCornerShape(26.dp)).background(look.card, RoundedCornerShape(26.dp)).border(1.dp, look.line, RoundedCornerShape(26.dp)).padding(5.dp)) {
            val some = on.isNotEmpty(); val keeps = remember(songs) { songs.any(Tunes::maySave) }; val save = remember(on.toList()) { chosen().any(Tunes::maySave) }
            Tool(Icons.Play, "Play", some, Modifier.weight(1f)) { Player.play(chosen(), 0, whole = true); onEnd() }
            Tool(Icons.Queue, "Queue", some, Modifier.weight(1f)) { queueAll(chosen()); onEnd() }
            Tool(Icons.Plus, "Playlist", some, Modifier.weight(1f)) { addAllToList(chosen(), onEnd) }
            if (keeps && id != "downloads" && id != "files") Tool(Icons.Save, "Save", save, Modifier.weight(1f)) { SaveAll.ask("chosen songs", chosen()); onEnd() }
            if (can) Tool(Icons.Bin, "Remove", some, Modifier.weight(1f)) { remove() }
        }
    }
}
@Composable private fun Tool(i: ImageVector, name: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) =
    Column(modifier.tap(enabled = on, shape = RoundedCornerShape(21.dp), onClick = onClick).graphicsLayer { alpha = if (on) 1f else .4f }.heightIn(min = 54.dp).padding(vertical = 7.dp), Arrangement.Center, Alignment.CenterHorizontally) { Ico(i, 22.dp); Spacer(Modifier.height(2.dp)); Text(name, style = Type.small.copy(fontSize = 12.sp, lineHeight = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
