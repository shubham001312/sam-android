package `in`.imutechz.sam.chat

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

// ---- The conversation
@Composable internal fun Talk(modifier: Modifier) {
    val busy = Chat.busy; val rows by remember { derivedStateOf { Chat.asked?.let { Chat.before + Msg("user", it) } ?: Chat.history } }
    // The answers further up are cut into parts now, so scrolling to them stays smooth.
    LaunchedEffect(rows) { val l = rows; withContext(Dispatchers.Default) { l.asReversed().forEach { if (!it.mine) runCatching { cut(it.content) } } } }
    // An earlier answer is read from its question on.
    val list = rememberLazyListState(maxOf(0, rows.size - 2)); var follow by remember { mutableStateOf(true) }
    LaunchedEffect(list) { list.interactionSource.interactions.collectLatest { i -> when (i) {
        is DragInteraction.Start -> follow = false
        is DragInteraction.Stop, is DragInteraction.Cancel -> { delay(60); snapshotFlow { list.isScrollInProgress }.first { !it }; follow = !list.canScrollForward }
    } } }
    LaunchedEffect(Chat.asked) { if (Chat.asked != null) follow = true }
    // Goes along with a growing answer, unless the person scrolled up to read.
    LaunchedEffect(busy, follow) { while (busy && follow) { if (list.canScrollForward) list.scrollToItem(maxOf(0, list.layoutInfo.totalItemsCount - 1)); delay(60) } }
    LazyColumn(modifier.fillMaxWidth(), list, contentPadding = PaddingValues(Side, 10.dp)) {
        itemsIndexed(rows, key = { k, _ -> k }, contentType = { _, m -> m.role }) { k, m -> if (m.mine) Mine(m, k, !busy) else Theirs(m, k, k == rows.lastIndex && !busy) }
        if (busy) item(key = rows.size, contentType = "assistant") { Growing() }
        item(key = "end") { Spacer(Modifier.height(1.dp)) }
    }
}
@Composable internal fun Bubble(text: String) = Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
    SelectionContainer(Modifier.fillMaxWidth(.87f).wrapContentWidth(Alignment.End)) { Text(text, Modifier.background(look.soft2, RoundedCornerShape(21.dp, 21.dp, 5.dp, 21.dp)).padding(horizontal = 16.dp, vertical = 12.dp), style = Type.body) }
}
@Composable private fun Mine(m: Msg, k: Int, keys: Boolean) {
    val c = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(top = if (k == 0) 0.dp else 14.dp, bottom = 12.dp), horizontalAlignment = Alignment.End) {
        Bubble(m.content)
        Row { Act(Icons.Copy, "Copy") { copyText(c, m.content) }; if (keys) Act(Icons.Pen, "Edit") { Chat.edit(k) } }
    }
}
@Composable private fun Theirs(m: Msg, k: Int, last: Boolean) {
    val c = LocalContext.current; val reading = Voice.at == k
    Column(Modifier.fillMaxWidth()) {
        SelectionContainer { Answer(m.content, Modifier.padding(horizontal = 4.dp)) }
        Row(Modifier.offset(x = (-8).dp).padding(top = 2.dp)) {
            Act(Icons.Copy, "Copy") { copyAnswer(c, m.content) }
            Act(Icons.Share, "Share") { val before = Chat.history.getOrNull(k - 1)?.takeIf { it.mine }; Sheet.open { ShareSheet(listOfNotNull(before, m)) } }
            Act(if (reading) Icons.Stop else Icons.Speaker, if (reading) "Stop reading" else "Read aloud") { if (reading) Voice.stop() else Voice.say(c, k, m.content) }
            if (last) Act(Again, "Try again") { Chat.again() }
        }
    }
}
@Composable private fun Act(i: androidx.compose.ui.graphics.vector.ImageVector, label: String, run: () -> Unit) = RoundKey(i, label, icon = 20.dp, tint = look.muted, onClick = run)

/** The answer while it arrives. It is cut into parts away from the screen's thread. */
@Composable private fun Growing() {
    val parts by produceState(emptyList<Block>()) { snapshotFlow { Chat.live }.conflate().map { blocks(soFar(it)) }.flowOn(Dispatchers.Default).collect { value = it } }
    if (parts.isEmpty()) Dots() else Parts(parts, Modifier.padding(horizontal = 4.dp).padding(bottom = 12.dp))
}
@Composable internal fun Dots() {
    val t = rememberInfiniteTransition(label = "wait")
    Row(Modifier.padding(horizontal = 6.dp, vertical = 14.dp).semantics { contentDescription = "Waiting for the answer"; liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(6.dp)) {
        repeat(3) { k -> val a = t.animateFloat(.25f, 1f, infiniteRepeatable(tween(520), RepeatMode.Reverse, StartOffset(k * 160)), label = "dot"); Box(Modifier.size(8.dp).graphicsLayer { alpha = a.value }.background(look.link, CircleShape)) }
    }
}
