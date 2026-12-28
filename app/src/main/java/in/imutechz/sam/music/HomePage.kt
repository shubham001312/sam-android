package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.same
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import `in`.imutechz.sam.play.Tube
import `in`.imutechz.sam.me.Calm
import kotlinx.coroutines.delay
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.feed.Taste
import `in`.imutechz.sam.me.PromoSpot
import `in`.imutechz.sam.me.askTongues
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.songMenu
import `in`.imutechz.sam.ui.Bars
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.GhostRows
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.ItemCard
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Pull
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SongRow
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What Home knows from the person's own listening. The last one stays, so coming back shows it at once. Equal ones change nothing on screen. */
private data class Own(val recent: List<Item> = emptyList(), val mixes: List<Mix> = emptyList(), val old: List<Item> = emptyList(), val seeds: List<Item> = emptyList(), val stars: List<Item> = emptyList(), val follows: List<Item> = emptyList())
private var own by mutableStateOf(Own())

/** Worked out again when a song starts or the likes change, not each time the listening time is saved. */
@Composable private fun KeepOwn() {
    val played = Store["playedSongs"]; val liked = Store["likedSongs"]; val tube = Store["ytTaste"]; val keeps = Store["keptMusic"]
    LaunchedEffect(played, liked, tube, keeps) {
        val t = Taste.songs(); val follows = Lists.follows; val f = Fronts.now
        own = withContext(Dispatchers.Default) {
            val all = Lists.heard; val seen = Lists.seen(all); val p = Lists.played
            val likes = Likes(all.values, Lists.liked, p, t, Lists.kept); val stars = topArtists(seen).filter { likes.of(it.first.title) > 0 }.sortedByDescending { likes.of(it.first.title) }.map { it.first }.take(12)
            // The names are worked out here, beside the screen: the page asks for them while it moves.
            Own(p.take(12), mixes(seen, Lists.liked, p, t, likes), forgotten(seen), reasons(likes), stars, follows).also { o -> Likes.seenOf(o.recent + o.old + f?.picks.orEmpty() + f?.quick.orEmpty()) }
        }
    }
}
/** One row of the page without what stands on it already: no song is there twice. */
@Composable private fun without(l: List<Item>, f: Front?, n: Int): List<Item> = remember(l, f, n, Store["blockedArtists"]) { if (l.isEmpty()) l else { val on = Likes.seenOf(f?.picks.orEmpty() + f?.quick.orEmpty()).toHashSet(); l.filter { it.key !in on && Likes.nameOf(it) !in on && !Tunes.hides(it) }.take(n) } }

@Composable fun MusicHome() {
    val langs = remember(Store["tongues"]) { knownTongues() }; val three = remember(langs) { langs.take(3) }
    val front = remember(Store["musicHome"], Store["blockedArtists"], Store["silentSongs"]) { Fronts.now?.let { f -> f.picks.indices.filter { Tunes.fine(f.picks[it]) }.let { ok -> f.copy(picks = ok.map(f.picks::get), why = ok.map { f.why.getOrElse(it) { "Today’s pick" } }) }.copy(quick = f.quick.filter(Tunes::fine)) } }
    val duets = remember(Store["friends"]) { Duet.friends }; val recent = without(own.recent, front, 3); val old = without(own.old, front, 30)
    // What stands in the rows below isn't offered again as something similar.
    val on = remember(recent, old) { Likes.seenOf(recent + old).toHashSet() }
    KeepOwn(); var near by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(Unit) { Fronts.arrive() }
    LaunchedEffect(langs, Net.online) { if (Net.online || front == null) Fronts.open(langs) }
    LaunchedEffect(Unit) { askTongues() }
    // YouTube's player takes a moment to come up. It waits behind the screens, so the first song starts sooner.
    LaunchedEffect(Unit) { delay(4000); if (!Calm.on) Looper.myQueue().addIdleHandler { Tube.warm(); false } }
    val feel = Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); Fronts.touched = true } }
    Pull(Fronts.busy, { Fronts.refresh(langs) }, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().then(feel), contentPadding = PaddingValues(bottom = bottomRoom())) {
            item("top", "top") { Top { Fronts.refresh(langs) } }
            item("picks", "picks") { Picks(front) { Fronts.open(langs) } }
            item("taste", "taste") { TasteCard() }
            item("together", "together") { TogetherCard() }
            item("quick", "quick") { Quick(front) }
            own.seeds.getOrNull(0)?.let { s -> item("because", "band") { Alike("Because you played ${Rank.short(s.title)}", s, front, on) { near = it } } }
            if (own.follows.isNotEmpty()) item("news", "band") { Band("New from artists you follow", "news-${today()}-${own.follows.joinToString { it.id }.hashCode()}") { newsOf(own.follows) } }
            if (own.mixes.isNotEmpty()) item("mixes", "mixes") {
                Column(Modifier.padding(top = 18.dp)) {
                    Heading("Made for you")
                    LazyRow(contentPadding = PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(13.dp)) { items(duets, { "duet" + it.id }, { "card" }) { f -> TwinCard(f.name) { Nav.go("music/duet/${f.id}") } }; items(own.mixes, { it.go }, { "card" }) { m -> ItemCard(remember(m) { Item(t = "list", title = m.title, by = m.by, art = m.art) }) { Nav.go("music/mine/${m.go}") } } }
                }
            }
            if (recent.isNotEmpty()) item("recent", "recent") {
                Column(Modifier.padding(top = 18.dp)) {
                    Heading("Recently played") { Nav.go("music/mine/history") }
                    Column(Modifier.padding(horizontal = Side - 8.dp)) { recent.forEach { s -> key(s.key) { SongRow(s, recent) { playFound(s, recent) } } } }
                }
            }
            own.seeds.getOrNull(1)?.let { s -> item("more", "band") { Alike("More like ${s.by.split(Regex(", | & "))[0]}", s, front, near + on) {} } }
            item("promo", "promo") { PromoSpot() }
            if (own.stars.size > 3) item("mine", "band") { Column(Modifier.padding(top = 18.dp)) { Heading("Your artists"); CardRow(own.stars, 118.dp, true) } }
            // One row for all languages: three rows of playlists looked like the same thing three times.
            item("lists", "band") { Band("Playlists for you", "lists-${three.joinToString("-")}-$tasteTurn") { theirsFirst(coroutineScope { Tunes.weave(three.map { l -> async { hitLists(l) } }.awaitAll()) }.distinctBy { it.id }).take(24) } }
            if (old.size > 2) item("old", "band") { Column(Modifier.padding(top = 18.dp)) { Heading("Forgotten favourites") { Nav.go("music/mine/forgotten") }; CardRow(old) } }
            item("fresh", "band") { Band("New albums", "fresh-$tasteTurn") { theirsFirst(Tunes.browse("FEmusic_new_releases_albums").sections.flatMap { it.items }.distinctBy { it.id }).take(20) } }
            item("fm", "band") { Band("Live radio", "fm-home-${langs[0]}", onMore = { Nav.root("music/radio") }) { stationsFor(langs[0]).take(14) } }
        }
    }
}
private val renew = Icons.line("M20 11A8 8 0 1 0 19 16M20 5v6h-6")
/** The page's name, new songs at a touch, and the search. */
@Composable private fun Top(onNew: () -> Unit) = Row(Modifier.fillMaxWidth().padding(start = Side, end = Side - 10.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("Today’s picks", Modifier.weight(1f).semantics { heading() }, style = Type.head, maxLines = 1)
    RoundKey(Icons.Person, "With friends", size = 48.dp, icon = 22.dp) { Nav.go("music/duet") }
    RoundKey(renew, "Get new songs", size = 48.dp, icon = 21.dp, tint = look.muted, enabled = !Fronts.busy, onClick = onNew)
    RoundKey(Icons.Find, "Search music", size = 48.dp, icon = 23.dp) { Search.open() }
}
/** Songs like [s] that stand nowhere else on the page. [onShown] tells the next row which ones they are. */
@Composable private fun Alike(title: String, s: Item, f: Front?, not: Set<String>, onShown: (Set<String>) -> Unit) {
    val all = loaded("because-${s.id}") { val got = suited(Tunes.radioOf(s), s); withContext(Dispatchers.Default) { got.filter { !it.same(s) }.distinctBy(Likes::nameOf).take(40) } }
    val fit = all?.let { without(it, f, 40) }; val l = remember(fit, not) { fit?.filter { x -> x.key !in not && Likes.nameOf(x) !in not }?.take(18) }
    LaunchedEffect(l) { if (l != null) onShown(l.flatMapTo(HashSet()) { listOf(it.key, Likes.nameOf(it)) }) }
    if (l == null || l.size > 3) Column(Modifier.fillMaxWidth().padding(top = 18.dp)) { Heading(title); CardRow(l) }
}

/** Six songs, one card at a time. */
@Composable private fun Picks(f: Front?, onAgain: () -> Unit) {
    val items = f?.picks.orEmpty()
    if (items.isEmpty()) {
        if (Net.online && !Fronts.failed) Ghost(Modifier.padding(horizontal = Side).fillMaxWidth().height(208.dp), RoundedCornerShape(26.dp))
        else Panel(Modifier.padding(horizontal = Side), 0.dp) {
            if (Net.online) Quiet("Couldn’t load today’s picks", "Check your internet and try again.", icon = Icons.Music, key = "Try again", onKey = onAgain)
            else Quiet("No internet", "Your downloads still play.", icon = Icons.Save, key = "Open downloads") { Nav.go("music/mine/downloads") }
        }
        return
    }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    // New songs start at the first card.
    key(f?.at) { HorizontalPager(rememberPagerState { items.size }, contentPadding = PaddingValues(horizontal = Side), pageSpacing = 12.dp, pageSize = if (wide) PageSize.Fixed(460.dp) else PageSize.Fill, key = { items[it].key }) { k -> Pick(items[k], items, f?.why?.getOrNull(k) ?: "") } }
}
@Composable private fun Pick(s: Item, list: List<Item>, why: String) {
    val back = lerp(Color.Black, look.main, .86f); val shade = Shadow(Color(0x801D1050), Offset(0f, 2f), 10f); val on = Player.plays(s)
    Box(Modifier.fillMaxWidth().tap(shape = RoundedCornerShape(26.dp), onLong = { songMenu(s) }) { playFound(s, list) }.background(back)) {
        Box(Modifier.matchParentSize()) {
            Pic(s.art, Modifier.align(Alignment.CenterEnd).fillMaxWidth(.68f).fillMaxHeight(), RectangleShape, 544)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to back, .33f to back, .66f to back.copy(alpha = 0f))))
        }
        Column(Modifier.fillMaxWidth(.68f).heightIn(min = 208.dp).padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text(why.ifEmpty { "Today’s pick" }, style = Type.small.copy(fontSize = 14.sp, shadow = shade), color = Color(0xFFF0EBFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.title, Modifier.padding(top = 4.dp, bottom = 5.dp), style = Type.title.copy(fontSize = 25.sp, lineHeight = 28.sp, shadow = shade), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(s.by, style = Type.small.copy(fontSize = 14.sp, shadow = shade), color = Color(0xFFF0EBFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.size(46.dp).background(Color(0x40FFFFFF), CircleShape).border(1.dp, Color(0x80FFFFFF), CircleShape), Alignment.Center) {
                if (!on) Ico(Icons.Play, 21.dp, Color.White) else if (Player.tuning) CircularProgressIndicator(Modifier.size(24.dp), Color.White, 2.5.dp) else Bars()
            }
        }
    }
}

/** Songs for the person, three under each other, sliding sideways. */
@Composable private fun Quick(f: Front?) {
    val songs = f?.quick.orEmpty(); if (songs.isEmpty() && (f != null || !Net.online || Fronts.failed)) return
    Column(Modifier.padding(top = 18.dp)) {
        Heading("Quick picks")
        if (songs.isEmpty()) GhostRows(3) else key(f?.at) {
            val s = rememberLazyListState(); val threes = remember(songs) { songs.chunked(3) }
            LazyRow(state = s, flingBehavior = rememberSnapFlingBehavior(s, androidx.compose.foundation.gestures.snapping.SnapPosition.Start), contentPadding = PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(threes, key = { k, l -> "$k${l[0].key}" }) { _, l -> Column(Modifier.widthIn(max = 360.dp).fillParentMaxWidth(.88f), Arrangement.spacedBy(9.dp)) { l.forEach { s -> SongRow(s, songs, boxed = true) { playFound(s, songs) } } } }
            }
        }
    }
}
