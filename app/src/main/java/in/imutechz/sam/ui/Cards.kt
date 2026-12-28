package `in`.imutechz.sam.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.clock
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.songMenu

/** Opens anything from a list: a song plays, everything else opens its page. */
fun openItem(x: Item, list: List<Item> = listOf(x)) { when (x.t) { "song" -> if (list.size > 1) Player.play(list, list.indexOf(x)) else Player.radio(x); "show" -> Nav.go("music/open/show-${x.id}"); else -> Nav.go("music/open/${x.id}" + (x.params?.let { "/" + android.net.Uri.decode(it) } ?: "")) } }

/** The little bars that dance on the song that plays. */
@Composable fun Bars(modifier: Modifier = Modifier, tint: Color = Color.White) = Row(modifier.size(20.dp), Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally), Alignment.Bottom) {
    val t = rememberInfiniteTransition(label = "bars")
    for (k in 0..2) { val h by if (Player.playing && !Player.tuning && !Player.open) t.animateFloat(.3f, 1f, infiniteRepeatable(tween(360 + k * 130), RepeatMode.Reverse), label = "bar") else androidx.compose.runtime.rememberUpdatedState(.35f); Box(Modifier.width(4.dp).height(18.dp).graphicsLayer { scaleY = h; transformOrigin = TransformOrigin(.5f, 1f) }.background(tint, CircleShape)) }
}
/**
 * A song in a list: cover, name, artist and length, and the three dots. Tapping plays [list] from here. [end] replaces the dots.
 * Holding it opens the menu too.
 */
@Composable fun SongRow(s: Item, list: List<Item>, modifier: Modifier = Modifier, number: Int? = null, boxed: Boolean = false, end: (@Composable () -> Unit)? = null, onClick: () -> Unit = { Player.play(list, list.indexOf(s)) }) {
    // Only the line of the old and of the new song is made again when the song changes, not every line of the list.
    val on by remember(s) { derivedStateOf { Player.plays(s) } }; val sub = remember(s) { listOfNotNull(s.by.ifEmpty { null }, clock(s.d).takeIf { s.d > 0 && !s.live }).joinToString(" · ") }
    Row(modifier.fillMaxWidth().tap(shape = RoundedCornerShape(18.dp), onLong = { songMenu(s) }, onClick = onClick).then(if (boxed) Modifier.background(look.card).border(1.dp, look.line, RoundedCornerShape(18.dp)) else Modifier).padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        if (number != null) Text("$number", Modifier.width(with(androidx.compose.ui.platform.LocalDensity.current) { 30.sp.toDp() }), style = Type.small, color = look.muted, textAlign = TextAlign.Center)
        Box(contentAlignment = Alignment.Center) { Pic(s.art, Modifier.size(52.dp), RoundedCornerShape(13.dp), 160); if (on) Box(Modifier.size(52.dp).background(Color(0x99121116), RoundedCornerShape(13.dp)), Alignment.Center) { if (Player.tuning) CircularProgressIndicator(Modifier.size(24.dp), Color.White, 2.5.dp) else Bars() } }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) { Text(s.title, style = Type.strong, color = if (on) look.link else look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(sub, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        if (end != null) end() else RoundKey(Icons.Dots, "More about ${s.title}", tint = look.muted) { songMenu(s) }
    }
}
private val CardName = Type.strong.copy(fontSize = Type.small.fontSize * 1.08f, lineHeight = Type.small.lineHeight)
/** Lets a line end after a hyphen, so that "Vishal-Shekhar" is not cut inside a word. */
internal fun String.breakable() = replace("-", "-\u200B")
/** An album, playlist, artist (round) or song as a card with its picture above. */
@Composable fun ItemCard(x: Item, modifier: Modifier = Modifier, side: Dp = 142.dp, list: List<Item> = listOf(x), onClick: () -> Unit = { openItem(x, list) }) {
    val round = x.t == "artist"
    Column(modifier.width(side).tap(shape = RoundedCornerShape(20.dp), onLong = if (x.isSong) ({ songMenu(x) }) else null, onClick = onClick).padding(bottom = 6.dp), horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start) {
        Pic(x.art, Modifier.size(side), if (round) CircleShape else RoundedCornerShape(20.dp), 400); Spacer(Modifier.height(8.dp))
        Text(x.title.breakable(), Modifier.padding(horizontal = 4.dp), style = CardName, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (round) TextAlign.Center else TextAlign.Start)
        if (x.by.isNotEmpty() && !round) Text(x.by, Modifier.padding(horizontal = 4.dp), style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
/** A named row that slides sideways. It loads when it comes on screen, shows grey shapes meanwhile, and leaves no gap when there is nothing. */
@Composable fun Shelf(title: String, key: Any?, onMore: (() -> Unit)? = null, side: Dp = 142.dp, load: suspend () -> List<Item>) {
    val items by produceState<List<Item>?>(null, key) { value = runCatching { load() }.getOrDefault(emptyList()) }
    if (items?.isEmpty() == true) return
    Column(Modifier.fillMaxWidth()) {
        Heading(title, onMore = onMore)
        LazyRow(contentPadding = PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            val l = items; if (l == null) items(4, contentType = { "wait" }) { Column { Ghost(Modifier.size(side), RoundedCornerShape(20.dp)); Spacer(Modifier.height(10.dp)); Ghost(Modifier.width(side * .7f).height(13.dp)); Spacer(Modifier.height(26.dp)) } }
            else itemsIndexed(l, key = { k, x -> "$k${x.key}" }, contentType = { _, x -> x.t }) { _, x -> ItemCard(x, side = side, list = l) }
        }
    }
}
/** Grey song lines while a list loads. */
@Composable fun GhostRows(n: Int = 6) = Column(Modifier.padding(horizontal = Side), Arrangement.spacedBy(14.dp)) { repeat(n) { Row(verticalAlignment = Alignment.CenterVertically) { Ghost(Modifier.size(52.dp)); Spacer(Modifier.width(13.dp)); Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) { Ghost(Modifier.fillMaxWidth(.7f).height(13.dp)); Ghost(Modifier.fillMaxWidth(.4f).height(11.dp)) } } } }
