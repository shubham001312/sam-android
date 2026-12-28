package `in`.imutechz.sam.music

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Section
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Pull
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.openItem
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The rows of tiles as they stand on the page, and in which order. It stays while the person is there: also when they open a tile and come back. */
internal object Tiles {
    /** What YouTube sent, and the same in the person's order. */
    private var raw: List<Section>? = null; var rows: List<Section>? = null; private set
    private var madeFor = ""; private var left = 0L
    /** The tile that was tapped last, so its page knows its name and picture at once. */
    var last: Item? = null
    private fun now() = SystemClock.elapsedRealtime()
    fun leave() { left = now() }
    fun clear() { rows = null; last = null }
    /** The order again when somebody comes back after a while, with other languages, or with new rows. */
    suspend fun arrange(new: List<Section>? = null): List<Section>? {
        val all = new ?: raw ?: return null; val who = "${Store["whose"]}/${Store["tongues"]}/${today()}"
        if (rows != null && all === raw && who == madeFor && now() - left < 20 * 60_000L) return rows
        val opens = Store.json("tileOpens", emptyMap<String, Visits>()); val langs = knownTongues(); val day = today()
        val l = withContext(Dispatchers.Default) { all.map { it.copy(items = MoodFit.order(it.items, opens, langs, day)) } }
        raw = all; madeFor = who; left = now(); rows = l; return l
    }
    /** Counted when its page opens. The order follows at the next visit. */
    fun opened(tile: String) = Store.put("tileOpens", MoodFit.opened(Store.json("tileOpens", emptyMap()), tile, today()))
}

/** Nothing typed yet: recent searches, moods and genres. */
@Composable internal fun Browse() {
    var again by remember { mutableIntStateOf(0) }; val past = remember(Store["songSearches"]) { Search.past }; val n = columns(150)
    var tiles by remember { mutableStateOf(Tiles.rows) }; var busy by remember { mutableStateOf(false) }
    remember(Store["tileArt"] == null) { TileArt.start(); 0 }; DisposableEffect(Unit) { onDispose { Tiles.leave() } }
    LaunchedEffect(Store["tongues"]) { Tiles.arrange()?.let { tiles = it } }
    LaunchedEffect(again, Net.online) {
        if (!busy && !tiles.isNullOrEmpty() || tiles != null && !Net.online) return@LaunchedEffect
        try { if (tiles?.isEmpty() == true) tiles = null; val new = Tunes.browse(MOODS).sections; if (new.isNotEmpty() || tiles == null) tiles = if (new.isEmpty()) new else Tiles.arrange(new) } finally { busy = false }
    }
    val l = tiles; val lines = remember(l, n) { l?.map { part -> part.items.chunked(n) }.orEmpty() }; val turn = tasteTurn
    Pull(busy, { if (Net.online) { Tunes.renew(); busy = true; again++ } else Toast.say("No internet. Try again when you are online.") }, Modifier.fillMaxSize()) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomRoom())) {
        if (past.isNotEmpty()) item("past", "past") {
            Column(Modifier.padding(bottom = 10.dp)) {
                Heading("Recent searches", more = "Clear") { Store["songSearches"] = "[]" }
                LazyRow(contentPadding = PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(past, { it }) { w -> Chip(w, false, Modifier.widthIn(max = 240.dp)) { lookUp(w) } } }
            }
        }
        item("charts", "band") { Band("Charts", "charts$turn") { theirsFirst(charts("list")) } }
        item("stars", "band") { Band("Top artists", "stars$turn", round = true) { theirsFirst(charts("artist")).take(20) }; Spacer(Modifier.height(18.dp)) }
        if (l == null) items(4, { "wait$it" }, { "wait" }) { Row(Modifier.fillMaxWidth().padding(horizontal = Side).padding(bottom = 12.dp), Arrangement.spacedBy(12.dp)) { repeat(n) { Ghost(Modifier.weight(1f).heightIn(min = 98.dp), RoundedCornerShape(22.dp)) } } }
        else if (l.isEmpty()) item("none") { Quiet(if (Net.online) "Couldn’t load the moods" else "No internet", if (Net.online) "You can still search above, or try again." else "Moods and search come back with your internet.", icon = Icons.Find, key = "Try again") { again++ } }
        else l.forEachIndexed { s, part ->
            item("head$s", "head") { Heading(part.title, Modifier.padding(top = if (s == 0) 0.dp else 8.dp)) }
            itemsIndexed(lines[s], key = { k, line -> "$s-$k${line[0].title}" }, contentType = { _, _ -> "tiles" }) { _, line ->
                Row(Modifier.fillMaxWidth().padding(horizontal = Side).padding(bottom = 12.dp), Arrangement.spacedBy(12.dp)) { line.forEach { x -> key(x.title) { Tile(x, Modifier.weight(1f)) } }; repeat(n - line.size) { Spacer(Modifier.weight(1f)) } }
            }
        }
    } }
}
private suspend fun charts(kind: String) = Tunes.browse("FEmusic_charts").sections.flatMap { it.items }.filter { it.t == kind }.distinctBy { it.id }

private val hex = Regex("#[0-9a-fA-F]{6}"); private val shade = Brush.verticalGradient(.3f to Color.Transparent, 1f to Color(0xB3000000))
private val TileName = Type.head.copy(fontSize = Type.head.fontSize * .9f, lineHeight = Type.head.lineHeight * .9f)
@Composable private fun Tile(x: Item, modifier: Modifier) {
    val back = remember(x.color) { val c = x.color?.takeIf { hex.matches(it) }?.let { Color(android.graphics.Color.parseColor(it)) } ?: Color(0xFF7A5FE0); Brush.linearGradient(listOf(lerp(Color(0xFF4A2F9E), c, .62f), lerp(Color(0xFF7A3FC0), c, .45f))) }
    // Only its own picture: one that comes for another tile changes nothing here.
    val art by remember(x.title) { derivedStateOf { TileArt.url(x.title) } }; val shape = RoundedCornerShape(22.dp); val c = LocalContext.current.applicationContext
    // Who only scrolls past asks nothing.
    LaunchedEffect(x.title, Net.online, tasteTurn) { delay(350); TileArt.find(c, x) }
    Box(modifier.heightIn(min = 98.dp).tap(shape = shape) { Tiles.last = x; openItem(x) }.background(back).border(1.dp, Color(0x4DFFFFFF), shape), Alignment.BottomStart) {
        if (art != null) Pic(art, Modifier.matchParentSize(), RectangleShape, 300, spare = moods[x.title] ?: R.drawable.art_mix)
        Box(Modifier.matchParentSize().background(shade))
        Text(x.title, Modifier.padding(horizontal = 14.dp, vertical = 11.dp), style = TileName, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
