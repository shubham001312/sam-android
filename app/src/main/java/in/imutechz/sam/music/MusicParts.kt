package `in`.imutechz.sam.music

import androidx.compose.runtime.derivedStateOf
import `in`.imutechz.sam.ui.breakable
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.songMenu
import `in`.imutechz.sam.ui.Bars
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.openItem
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.CancellationException

/** Lists that were already shown. A page opens with them at once, and keeps its place when you come back. */
internal object Ready {
    private class Kept(val at: Long, val list: List<Item>)
    private val had = object : LinkedHashMap<String, Kept>(64, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Kept>?) = size > 80 }
    private var renewedAt = 0L
    /** Goes up when the person asks for everything new. */
    var turn by mutableIntStateOf(0); private set
    fun renew() { renewedAt = SystemClock.elapsedRealtime(); turn++ }
    operator fun get(id: String): List<Item>? = had[id]?.list
    operator fun set(id: String, l: List<Item>) { had[id] = Kept(SystemClock.elapsedRealtime(), l) }
    /** Somebody else listens now, see newListener. */
    fun clear() = had.clear()
    /** After six hours a list is asked again: SAM can stay open for days while music plays. The old one stays until the new one is here. */
    fun fresh(id: String) = had[id]?.let { it.at > renewedAt && SystemClock.elapsedRealtime() - it.at < 6 * 3600_000L } ?: false
}
/** A song found on its own starts a radio: songs like it follow. Free songs go on through their list. */
internal fun playFound(s: Item, list: List<Item>) { if (s.isYt) Player.radio(s) else Player.play(list, list.indexOf(s)) }
/**
 * The list called [id]: null while it loads, empty when there is nothing. It is asked again when internet
 * returns, when [again] changes, and after an artist was blocked.
 */
@Composable internal fun loaded(id: String, again: Any? = null, load: suspend () -> List<Item>): List<Item>? {
    val key = id + "|" + (Store["blockedArtists"]?.hashCode() ?: 0)
    var out by remember(key) { mutableStateOf(Ready[key]) }
    LaunchedEffect(key, again, Ready.turn, Net.online) {
        if (!out.isNullOrEmpty() && Ready.fresh(key) || out != null && !Net.online) return@LaunchedEffect
        if (out?.isEmpty() == true) out = null
        val l = try { load() } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
        if (l.isNotEmpty()) Ready[key] = l
        if (l.isNotEmpty() || out == null) out = l
    }
    return out
}

/** Play, or what the song is doing now, on the corner of a cover. */
@Composable private fun Corner(modifier: Modifier) = Box(modifier.padding(8.dp).size(34.dp).background(Color(0xF2FFFFFF), CircleShape), Alignment.Center) { Ico(Icons.Play, 17.dp, Color(0xFF1D1C22)) }

/** A card that is as wide as its [modifier] says: a song or station plays, anything else opens. */
@Composable internal fun TuneCard(x: Item, list: List<Item>, modifier: Modifier = Modifier) {
    val round = x.t == "artist"; val on by remember(x) { derivedStateOf { x.isSong && Player.plays(x) } }; val shape = if (round) CircleShape else RoundedCornerShape(20.dp)
    Column(modifier.tap(shape = RoundedCornerShape(20.dp), onLong = if (x.isSong) ({ songMenu(x) }) else null) { if (x.isSong) Player.play(list, list.indexOf(x)) else openItem(x, list) }.padding(bottom = 6.dp), horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            Pic(x.art, Modifier.matchParentSize(), shape, 400, spare = if (x.live) R.drawable.art_radio else if (x.t == "show") R.drawable.art_podcast else R.drawable.art_mix)
            if (on) Box(Modifier.matchParentSize().clip(shape).background(Color(0x99121116)), Alignment.Center) { if (Player.tuning) CircularProgressIndicator(Modifier.size(34.dp), Color.White, 3.dp) else Bars(Modifier.size(26.dp)) }
            else if (x.isSong) Corner(Modifier.align(Alignment.BottomEnd))
        }
        Spacer(Modifier.height(8.dp))
        // With large text a double name may break after its hyphen, not in the middle of a word.
        Text(x.title.breakable(), Modifier.padding(horizontal = 3.dp), style = Type.strong.copy(fontSize = Type.small.fontSize * 1.08f, lineHeight = Type.small.lineHeight), color = if (on) look.link else look.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (round) TextAlign.Center else TextAlign.Start)
        if (x.by.isNotEmpty()) Text(x.by, Modifier.padding(horizontal = 3.dp), style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
@Composable private fun GhostCard(modifier: Modifier, round: Boolean = false) = Column(modifier) {
    Ghost(Modifier.fillMaxWidth().aspectRatio(1f), if (round) CircleShape else RoundedCornerShape(20.dp)); Spacer(Modifier.height(10.dp)); Ghost(Modifier.fillMaxWidth(.7f).height(13.dp)); Spacer(Modifier.height(25.dp))
}

/** A named row of cards that slides sideways. Without anything to show it takes no room. */
@Composable internal fun Band(title: String, id: String, round: Boolean = false, onMore: (() -> Unit)? = null, load: suspend () -> List<Item>) {
    val items = loaded(id, load = load)
    if (items == null || items.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(top = 18.dp)) { Heading(title, onMore = onMore); CardRow(items, if (round) 118.dp else 142.dp, round) }
}
@Composable internal fun CardRow(items: List<Item>?, side: Dp = 142.dp, round: Boolean = false) = LazyRow(contentPadding = PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(13.dp), userScrollEnabled = items != null) {
    if (items == null) items(4) { GhostCard(Modifier.width(side), round) }
    else itemsIndexed(items, key = { k, x -> "$k${x.key}" }, contentType = { _, _ -> "card" }) { _, x -> TuneCard(x, items, Modifier.width(side)) }
}

/** How many cards of about [wide] dp fit beside each other. */
@Composable internal fun columns(wide: Int): Int = ((LocalConfiguration.current.screenWidthDp - 32 + 13) / (wide + 13)).coerceIn(2, 6)
/** Cards in [n] columns, as lines of a LazyColumn. [list] is what plays; null shows grey cards. */
internal fun LazyListScope.cardGrid(name: String, shown: List<Item>?, n: Int, list: List<Item> = shown.orEmpty()) {
    if (shown == null) items(3, key = { "$name-wait$it" }) { GridLine(n) { GhostCard(Modifier.weight(1f)) } }
    else shown.chunked(n).let { lines -> itemsIndexed(lines, key = { k, l -> "$name$k${l[0].key}" }) { _, l ->
        Row(Modifier.fillMaxWidth().padding(horizontal = Side).padding(bottom = 12.dp), Arrangement.spacedBy(13.dp)) { l.forEach { TuneCard(it, list, Modifier.weight(1f)) }; repeat(n - l.size) { Spacer(Modifier.weight(1f)) } }
    } }
}
@Composable private fun GridLine(n: Int, one: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(Modifier.fillMaxWidth().padding(horizontal = Side).padding(bottom = 12.dp), Arrangement.spacedBy(13.dp)) { repeat(n) { one() } }
