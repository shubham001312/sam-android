package `in`.imutechz.sam.music

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.sized
import `in`.imutechz.sam.me.MadeBy
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.openItem
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** What the top cards tell: whose fan the person is, their song and their time. */
private class You(val top: List<Heard>, val fan: Pair<Item, Heard>?, val week: List<Int>, val all: Long)
private class Shelves(val mine: List<MyList>, val kept: List<Item>)
private class Firsts(val likedArt: String?, val liked: Int, val playedArt: String?)

@Composable fun LibraryPage() {
    val you = worked("heardSongs", "heardDays") { val seen = Lists.seen(); val days = Lists.days; You(seen.take(10), topArtists(seen).firstOrNull(), lastWeek(days).map { it.second }, days.values.sumOf { it.toLong() }) }
    val shelves = worked("myLists", "keptMusic") { Shelves(Lists.mine, Lists.kept) }
    val firsts = worked("likedSongs", "playedSongs") { val l = Lists.liked; Firsts(l.firstOrNull()?.art, l.size, Lists.played.firstOrNull()?.art) }
    val saved = savedKeys().size; val own = remember(Store["ownFiles"]) { Saved.mine.size }
    var tab by rememberSaveable { mutableStateOf("lists") }
    // Both are here after a moment. Waiting for them keeps the page from jumping.
    if (you == null || shelves == null) { Column(Modifier.padding(horizontal = Side).padding(top = 8.dp)) { Ghost(Modifier.size(224.dp, 276.dp), RoundedCornerShape(26.dp)) }; return }
    val kept = shelves.kept.filter { when (tab) { "artists" -> it.t == "artist"; "albums" -> it.t == "album"; else -> it.t == "list" || it.t == "show" } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = bottomRoom())) {
        item("you") { AboutYou(you) }
        item("tabs") { FlowRow(Modifier.padding(horizontal = Side, vertical = 18.dp), Arrangement.spacedBy(9.dp), Arrangement.spacedBy(9.dp)) { listOf("lists" to "Playlists", "artists" to "Artists", "albums" to "Albums").forEach { (k, n) -> Chip(n, tab == k) { tab = k } } } }
        if (tab == "lists") {
            item("duet") { WithFriends() }
            item("new") { Entry("Create new playlist", "Or paste a YouTube playlist link in Explore", { Disc(Icons.Plus) }) { newList() } }
            items(shelves.mine, key = { "m" + it.id }) { l ->
                Entry(l.name, songCount(l.songs.size), { Pic(l.songs.firstOrNull()?.art, Modifier.size(54.dp), RoundedCornerShape(15.dp), 160) }, Modifier.animateItem(), { listMenu(l.id) }, {
                    if (l.songs.isNotEmpty()) RoundKey(Icons.Play, "Play ${l.name}", icon = 19.dp, back = look.soft2) { playMine(l.id) }
                    RoundKey(Icons.Dots, "More for ${l.name}", tint = look.muted) { listMenu(l.id) }
                }) { Nav.go("music/mine/list-${l.id}") }
            }
        }
        items(kept, key = { "k" + it.t + it.id }) { x ->
            Entry(x.title, x.by.takeIf { it != "Artist" } ?: "", { Pic(x.art, Modifier.size(54.dp), if (x.t == "artist") CircleShape else RoundedCornerShape(15.dp), 160) }, Modifier.animateItem(), { keptMenu(x) }, { RoundKey(Icons.Dots, "More for ${x.title}", tint = look.muted) { keptMenu(x) } }) { openItem(x) }
        }
        if (kept.isEmpty() && tab != "lists") item("none") { Text("Open an ${if (tab == "artists") "artist" else "album"} and tap + to keep it here.", Modifier.padding(horizontal = Side + 2.dp, vertical = 10.dp), color = look.muted) }
        item("tiles") {
            Column(Modifier.padding(horizontal = Side).padding(top = 12.dp), Arrangement.spacedBy(11.dp)) {
                Pair2({ Tile("liked", firsts?.likedArt, Icons.HeartFull, "Liked", songCount(firsts?.liked ?: 0), it) }, { Tile("top", you.top.firstOrNull()?.s?.art, Icons.Chart, "My top 50", "Most played", it) })
                Pair2({ Tile("history", firsts?.playedArt, Icons.Repeat, "History", "Played before", it) }, { Tile("mix", (you.top.getOrNull(1) ?: you.top.firstOrNull())?.s?.art, Icons.Shuffle, "Daily mix", "New every day", it) })
                Pair2({ Tile("files", null, Icons.Disc, "My files", if (own > 0) songCount(own) else "On this phone", it) }, { Tile("downloads", null, Icons.Save, "Downloads", if (saved > 0) songCount(saved) else "Play offline", it) })
            }
        }
        item("by") { MadeBy() }
    }
}
private fun keptMenu(x: Item) = Sheet.open {
    Text(x.title, style = Type.title, maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(8.dp))
    Option(Icons.Out, "Open") { openItem(x) }
    Option(Icons.Bin, "Remove from library") { Lists.keep(x) }
}
/** The way to the friends, in the colours of their room, so it isn't taken for one more list. */
@Composable private fun WithFriends() { val mate = Room.partner?.name
    Row(Modifier.padding(horizontal = Side).padding(bottom = 9.dp).fillMaxWidth().tap(shape = RoundedCornerShape(20.dp)) { Nav.go("music/duet") }.paper(skies[if (Room.on) hueOf(Room.code) else 0], 20.dp).padding(start = 15.dp, end = 11.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("With friends", style = Type.strong, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(if (mate != null) "You and $mate, right now" else if (Room.on) "Your room is open" else "Listen together, or mix your songs", style = Type.small, color = Color.White.copy(alpha = .94f), maxLines = 2, overflow = TextOverflow.Ellipsis) }
        Spacer(Modifier.width(10.dp)); Two(myName(), mate ?: Pals.circle.friends.firstOrNull()?.first, Modifier.size(82.dp, 56.dp))
    }
}
@Composable private fun Disc(i: ImageVector) = Box(Modifier.size(54.dp).background(look.soft2, RoundedCornerShape(15.dp)), Alignment.Center) { Ico(i, 24.dp, look.link) }
@Composable internal fun Entry(title: String, sub: String, lead: @Composable () -> Unit, modifier: Modifier = Modifier, onLong: (() -> Unit)? = null, end: @Composable () -> Unit = {}, onClick: () -> Unit) =
    Row(modifier.padding(horizontal = Side).padding(bottom = 9.dp).fillMaxWidth().tap(shape = RoundedCornerShape(20.dp), onLong = onLong, onClick = onClick).background(look.card).border(1.dp, look.line, RoundedCornerShape(20.dp)).padding(horizontal = 9.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        lead(); Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) { Text(title, style = Type.strong, maxLines = 1, overflow = TextOverflow.Ellipsis); if (sub.isNotEmpty()) Text(sub, style = Type.small, color = look.muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        end()
    }
@Composable private fun Pair2(a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) { a(Modifier.weight(1f)); b(Modifier.weight(1f)) }
@Composable private fun Tile(go: String, art: String?, icon: ImageVector, name: String, sub: String, modifier: Modifier) =
    Row(modifier.tap(shape = RoundedCornerShape(22.dp)) { Nav.go("music/mine/$go") }.background(look.card).border(1.dp, look.line, RoundedCornerShape(22.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (art.isNullOrEmpty()) Disc(icon) else Pic(art, Modifier.size(54.dp), RoundedCornerShape(15.dp), 160)
        Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(name, style = Type.strong.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis); Text(sub, style = Type.small.copy(fontSize = 12.5.sp), color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }

// ---- The cards about the person
private val ink = Color(0xFF1D1C22)
private val cardHead = Type.big.copy(fontSize = 30.sp, lineHeight = 32.sp)
@Composable private fun YouCard(back: Color, onClick: (() -> Unit)?, pad: Boolean = true, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.width(224.dp).heightIn(min = 276.dp).fillMaxHeight().then(if (onClick != null) Modifier.tap(shape = RoundedCornerShape(26.dp), onClick = onClick) else Modifier).background(back, RoundedCornerShape(26.dp)).padding(if (pad) 18.dp else 0.dp), content = content)
@Composable private fun Small(t: String, c: Color, modifier: Modifier = Modifier) = Text(t, modifier, style = Type.small.copy(fontSize = 14.sp), color = c)

@Composable private fun AboutYou(y: You) {
    val best = y.top.firstOrNull()
    Row(Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max).padding(horizontal = Side), Arrangement.spacedBy(12.dp)) {
        if (best == null) { YouCard(Color(0xFFFFD75E), null) { Small("Your music", ink); Text("Play a few songs", Modifier.padding(top = 6.dp, bottom = 8.dp), style = cardHead, color = ink); Small("Then you see here whose fan you are, your top genre and your top song.", ink) }; return@Row }
        val genre = nameGenre(y.top); y.fan?.let { (a, h) -> Fan(a, h) }
        if (genre != "") YouCard(Color(0xFFD4380D), { Nav.go("music/mine/top") }) {
            Small("Your top genre", Color.White)
            if (genre == null) Box(Modifier.padding(top = 10.dp).size(150.dp, 30.dp).background(Color(0x47FFFFFF), RoundedCornerShape(10.dp))) else Text(genre, Modifier.padding(top = 6.dp), style = cardHead, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f).heightIn(min = 14.dp))
            Box { y.top.take(3).forEachIndexed { k, x -> Pic(x.s.art, Modifier.offset(x = (48 * k).dp, y = 4.dp).rotate(listOf(-8f, 3f, 11f)[k]).size(92.dp), RoundedCornerShape(16.dp), 300) } }
        }
        YouCard(Color(0xFF1C6B45), { Player.play(listOf(best.s), 0) }) {
            Small("Your top song", Color.White); Pic(best.s.art, Modifier.padding(top = 10.dp, bottom = 8.dp).size(118.dp), RoundedCornerShape(18.dp), 300)
            Text(best.s.title, style = Type.head.copy(fontSize = 21.sp), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis); Small(times(best.n), Color.White, Modifier.padding(top = 3.dp))
        }
        YouCard(Color(0xFFFFD75E), { Nav.go("music/stats") }) {
            Small("You listened for", ink); Text(longTime(y.all), Modifier.padding(top = 6.dp, bottom = 8.dp), style = cardHead, color = ink, maxLines = 3)
            val high = maxOf(y.week.max(), 60)
            Row(Modifier.fillMaxWidth().weight(1f).heightIn(min = 70.dp).padding(vertical = 6.dp), Arrangement.spacedBy(7.dp), Alignment.Bottom) { y.week.forEach { s -> Box(Modifier.weight(1f).fillMaxHeight((s.toFloat() / high).coerceIn(.05f, 1f)).background(ink, RoundedCornerShape(6.dp))) } }
            Small("The last 7 days", ink)
        }
    }
}
@Composable private fun Fan(a: Item, h: Heard) {
    // A song gives only its cover. The singer's own page has their photo.
    val pics = remember(Store["starPic"]) { Store.json("starPic", emptyMap<String, String>()) }
    LaunchedEffect(a.id, Net.online) { if (a.id !in pics && Net.online) Tunes.browse(a.id).art.takeIf { it.isNotEmpty() }?.let { Store.put("starPic", Store.json("starPic", emptyMap<String, String>()) + (a.id to sized(it, 544))) } }
    Box(Modifier.width(224.dp).heightIn(min = 276.dp).fillMaxHeight().tap(shape = RoundedCornerShape(26.dp)) { Nav.go("music/open/${a.id}") }.background(Color(0xFF26232F))) {
        Pic(pics[a.id] ?: a.art, Modifier.matchParentSize(), RoundedCornerShape(26.dp), 544)
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(0f to Color.Transparent, .62f to Color(0xD9000000), 1f to Color(0xD9000000))).padding(start = 18.dp, end = 18.dp, top = 84.dp, bottom = 16.dp)) {
            Small("You’re a fan of", Color.White); Text(a.title, Modifier.padding(vertical = 4.dp), style = cardHead, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis); Small(times(h.n), Color.White)
        }
    }
}
/** YouTube has no genres, so Apple's open catalogue names them. Null while it is asked, empty when nobody knows. The names are kept as SAM 2 kept them. */
@Composable private fun nameGenre(top: List<Heard>): String? {
    val known = remember(Store["genreOf"]) { Store.json("genreOf", emptyMap<String, String>()) }
    var asked by remember { mutableStateOf(false) }; val wants = top.filter { it.s.src + it.s.id !in known }
    LaunchedEffect(wants.map { it.s.key }, Net.online) {
        if (wants.isNotEmpty() && Net.online) {
            val new = coroutineScope { wants.map { h -> async { runCatching {
                val u = Net.url("https://itunes.apple.com/search", "country" to "IN", "term" to (Tunes.plainName(h.s) + " " + h.s.by.split(Regex(", | & "))[0]).take(90), "entity" to "song", "limit" to "1")
                J.parseToJsonElement(Net.kept(u, 7 * 86400_000L)).list("results").firstOrNull().str("primaryGenreName").ifEmpty { "Music" }.let { (h.s.src + h.s.id) to it }
            }.getOrNull() } }.awaitAll().filterNotNull() }
            if (new.isNotEmpty()) Store.put("genreOf", (Store.json("genreOf", emptyMap<String, String>()) + new).entries.toList().takeLast(300).associate { it.toPair() })
        }
        asked = true
    }
    val name = top.mapNotNull { h -> known[h.s.src + h.s.id]?.takeIf { it != "Music" }?.let { it to h.n + h.sec / 240.0 } }.groupBy({ it.first }, { it.second }).maxByOrNull { it.value.sum() }?.key
    return name ?: if (asked || wants.isEmpty()) "" else null
}
