package `in`.imutechz.sam.music

import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.songMenu
import `in`.imutechz.sam.ui.Bars
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.GhostRows
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Pull
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SongRow
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.openItem
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val kinds = listOf("all" to "All", "songs" to "Songs", "artists" to "Artists", "albums" to "Albums", "playlists" to "Playlists", "free" to "Free", "podcasts" to "Podcasts")

@Composable fun ExplorePage() {
    val q = Search.text.trim(); val focus = LocalFocusManager.current
    BackHandler(q.isNotEmpty()) { focus.clearFocus(); Search.clear() }
    Column(Modifier.fillMaxSize()) {
        Field()
        Box(Modifier.weight(1f)) {
            when {
                q.isEmpty() -> Browse()
                q != Search.asked -> Guesses(q)
                Search.videoIn(q) != null -> FromLink(Search.videoIn(q) ?: "")
                else -> Results(q)
            }
        }
    }
}

/** Whether this phone can listen. Asked once: Android takes a moment to answer. */
private var listens: Boolean? = null
@Composable private fun Field() {
    val focus = LocalFocusManager.current; val c = LocalContext.current; val bangla = remember(Store["tongues"]) { myTongues().firstOrNull() == "bangla" }
    val ask = remember(bangla) { Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (bangla) "bn-IN" else "en-IN").putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a song or an artist") }
    val hears = remember { listens ?: (ask.resolveActivity(c.packageManager) != null).also { listens = it } }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull { it.isNotBlank() }
        if (said != null) lookUp(said) else if (r.resultCode != Activity.RESULT_CANCELED) Toast.say("Couldn’t hear that. Try again.")
    }
    fun listen() { focus.clearFocus(); try { voice.launch(ask) } catch (e: ActivityNotFoundException) { Toast.say("This phone can’t listen. Type it instead.") } }
    val here = remember { FocusRequester() }; LaunchedEffect(Search.type) { if (Search.type) { delay(120); runCatching { here.requestFocus() }; Search.type = false } }
    LaunchedEffect(Search.hear) { if (Search.hear) { Search.hear = false; listen() } }
    Row(Modifier.fillMaxWidth().padding(horizontal = Side).padding(top = 4.dp, bottom = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        val shape = RoundedCornerShape(18.dp)
        Row(Modifier.weight(1f).heightIn(min = 52.dp).background(look.card, shape).border(1.dp, look.line, shape).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Ico(Icons.Find, 20.dp, look.muted); Spacer(Modifier.width(10.dp))
            BasicTextField(Search.text, { t -> val pasted = t.length > Search.text.length + 8; Search.text = t; if (pasted && Search.isLink(t)) { focus.clearFocus(); Search.go(t) } }, Modifier.weight(1f).focusRequester(here).semantics { contentDescription = "Search music" },
                textStyle = Type.body.copy(color = look.ink), singleLine = true, cursorBrush = SolidColor(look.link),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); Search.go() })) { field ->
                Box(Modifier.padding(vertical = 14.dp), Alignment.CenterStart) { if (Search.text.isEmpty()) Text("Song, artist or link", color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis); field() }
            }
            if (Search.text.isNotEmpty()) RoundKey(Icons.Close, "Clear", icon = 19.dp, tint = look.muted) { Search.clear() } else Spacer(Modifier.width(12.dp))
        }
        if (hears) Box(Modifier.size(52.dp).tap("Search by voice", shape = shape) { listen() }.background(look.soft2).border(1.dp, look.line, shape), Alignment.Center) { Ico(Icons.Mic, 21.dp) }
    }
}

/** What people usually mean, while typing. */
@Composable private fun Guesses(q: String) {
    val focus = LocalFocusManager.current; var words by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(q) { delay(220); words = Tunes.ask("suggest", "q" to q.take(100)).words }
    val all = remember(q, words) { (listOf(q) + words).distinctBy { it.lowercase() }.take(8) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Side, end = Side, bottom = bottomRoom())) {
        items(all, { it }) { w ->
            Row(Modifier.fillMaxWidth().tap(shape = RoundedCornerShape(14.dp)) { focus.clearFocus(); lookUp(w) }.heightIn(min = 52.dp).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Ico(Icons.Find, 19.dp, look.muted); Spacer(Modifier.width(14.dp)); Text(w, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** One song from a pasted link, with its real name when YouTube Music knows it. */
@Composable private fun FromLink(id: String) {
    val found = loaded("link-$id") { val s = Item(id = id, title = "Song from your link", by = "YouTube", art = "https://i.ytimg.com/vi/$id/mqdefault.jpg"); listOf(Tunes.radioOf(s).firstOrNull { it.id == id } ?: s) }
    Column(Modifier.fillMaxSize()) { Heading("Your link"); if (found == null) GhostRows(1) else Column(Modifier.padding(horizontal = Side - 8.dp)) { found.forEach { s -> SongRow(s, found) { playFound(s, found) } } } }
}

/** The last search that showed something: it stays, paler, until the new one has its first songs. */
private var before: Hunt? = null
@Composable private fun Results(q: String) {
    val kind = Search.kind; var again by remember(q, kind) { mutableIntStateOf(0) }; var pulled by remember(q, kind) { mutableStateOf(false) }
    val h = remember(q, kind, again) { Hunt.of(q, kind) }
    val anew = { pull: Boolean -> if (!Net.online && pull) Toast.say("No internet. Search again when you are online.") else { if (pull) Tunes.renew(); pulled = pull; Hunt.forget(h); again++ } }
    LaunchedEffect(h, Net.online) { if (h.done && h.alone && Net.online) anew(false) else h.run() }
    LaunchedEffect(h, h.done) { if (h.done) pulled = false }
    val waits = h.none && !h.done; val old = before?.takeIf { waits && it !== h && !it.none }; val shown = old ?: h
    SideEffect { if (!h.none) before = h }
    Column(Modifier.fillMaxSize()) {
        LazyRow(Modifier.padding(bottom = 8.dp), rememberLazyListState(kinds.indexOfFirst { it.first == kind }.coerceAtLeast(0)), PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(kinds, { it.first }) { (k, name) -> Chip(name, k == kind) { Search.kind = k } } }
        Pull(pulled && waits, { anew(true) }, Modifier.weight(1f)) { Found(shown, Modifier.graphicsLayer { alpha = if (old != null && !pulled) .45f else 1f }) { anew(false) } }
    }
}
/** What one search found, from the top down. */
@Composable private fun Found(h: Hunt, modifier: Modifier, onAgain: () -> Unit) {
    val no = Store["blockedArtists"]; val not = Store["silentSongs"]; val all = h.kind == "all"; val n = columns(145)
    val songs = remember(h.songs, no, not) { h.songs.filter(Tunes::found) }; val alike = remember(h.alike, no, not) { h.alike.filter(Tunes::fine) }
    val best = if (all) h.top ?: songs.firstOrNull() else null; val cut = if (h.above > 0) h.above else songs.size
    val above = remember(songs, best, cut) { (if (all) songs.take(cut) else songs).filter { it !== best } }; val below = remember(songs, cut) { if (all) songs.drop(cut) else emptyList() }
    LazyColumn(modifier.fillMaxSize(), rememberSearchState(h.q, h.kind), PaddingValues(bottom = bottomRoom())) {
        if (!Net.online && h.mine.isNotEmpty()) { item("on-phone", "head") { Heading("On this phone") }; songRows("m", h.mine) { Player.play(h.mine, h.mine.indexOf(it)) } }
        if (h.said != h.q && !h.none) item("said", "said") { Text("Showing results for “${h.said}”", Modifier.padding(horizontal = Side).padding(bottom = 10.dp), style = Type.small, color = look.muted) }
        if (best != null) { item("best-head", "head") { Heading("Top match") }; item("best", "best") { Best(best, songs) } }
        if (above.isNotEmpty()) { if (all) item("songs-head", "head") { Heading("Songs", Modifier.padding(top = 8.dp)) { Search.kind = "songs" } }; songRows("s", above) { playFound(it, songs) } }
        for (r in h.rows) if (!all) { if (r.title == "free") songRows("f", r.items) { playFound(it, r.items) } else cardGrid(r.title, r.items, n) }
        else {
            item("head-${r.title}", "head") { Heading(if (r.title == "free") "Plays with the screen off" else kinds.first { it.first == r.title }.second, Modifier.padding(top = 12.dp)) { Search.kind = r.title } }
            if (r.title == "free") songRows("f", r.items.take(4)) { playFound(it, r.items) } else item("row-${r.title}", "cards") { CardRow(remember(r) { r.items.take(12) }, if (r.title == "artists") 118.dp else 142.dp, r.title == "artists") }
        }
        if (below.isNotEmpty()) { item("more-head", "head") { Heading("More songs", Modifier.padding(top = 12.dp)) }; songRows("s", below) { playFound(it, songs) } }
        if (alike.isNotEmpty()) { item("alike-head", "head") { Heading("Songs like these", Modifier.padding(top = 12.dp)) }; songRows("a", alike) { playFound(it, alike) } }
        // Two names: the list holds on to the line it stands on, and would follow the grey lines down when the first songs come.
        if (!h.done) item(if (h.none) "wait-first" else "wait", "wait") { Column(Modifier.padding(top = 14.dp)) { GhostRows(if (h.none) 7 else 2) } }
        else if (h.none && !(h.mine.isNotEmpty() && !Net.online)) item("none") {
            if (Net.online) Quiet("Nothing found", "Try another spelling, or fewer words.", icon = Icons.Find, key = "Try again", onKey = onAgain)
            else Quiet("No internet", "Search needs internet. Your downloads still play.", icon = Icons.Find, key = "Open downloads") { Nav.go("music/mine/downloads") }
        }
        else if (!h.end && songs.isNotEmpty()) item("next", "wait") {
            // On screen: the end of the list is near.
            LaunchedEffect(h, h.songs.size, Net.online) { h.more() }
            if (h.stuck) Text("More songs come with your internet.", Modifier.padding(horizontal = Side, vertical = 16.dp), color = look.muted) else Column(Modifier.padding(top = 14.dp)) { GhostRows(2) }
        }
    }
}
/** A new search starts at the top; the same one keeps its place. */
@Composable private fun rememberSearchState(q: String, kind: String) = androidx.compose.runtime.saveable.rememberSaveable(q, kind, saver = androidx.compose.foundation.lazy.LazyListState.Saver) { androidx.compose.foundation.lazy.LazyListState() }
private fun LazyListScope.songRows(name: String, l: List<Item>, onPlay: (Item) -> Unit) = items(l, { name + it.key }, { "song" }) { x -> Box(Modifier.padding(horizontal = Side - 8.dp)) { SongRow(x, l) { onPlay(x) } } }

/** The best match, a little bigger: a song plays, an artist or album opens. */
@Composable private fun Best(x: Item, songs: List<Item>) {
    val on = x.isSong && Player.plays(x); val round = x.t == "artist"; val shape = if (round) CircleShape else RoundedCornerShape(18.dp)
    val sub = when (x.t) { "artist" -> "Artist"; "album" -> listOf("Album", x.by).filter { it.isNotEmpty() }.joinToString(" · "); else -> listOf("Song", x.by).filter { it.isNotEmpty() }.joinToString(" · ") }
    Row(Modifier.padding(horizontal = Side).fillMaxWidth().tap(shape = RoundedCornerShape(24.dp), onLong = if (x.isSong) ({ songMenu(x) }) else null) { if (x.isSong) playFound(x, songs) else openItem(x) }.background(look.card).border(1.dp, look.line, RoundedCornerShape(24.dp)).padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) { Pic(x.art, Modifier.size(84.dp), shape, 300); if (on) Box(Modifier.size(84.dp).background(Color(0x99121116), shape), Alignment.Center) { Bars(Modifier.size(26.dp)) } }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { Text(x.title, style = Type.head, color = if (on) look.link else look.ink, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(sub, Modifier.padding(top = 2.dp), style = Type.small, color = look.muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        if (x.isSong) RoundKey(Icons.Dots, "More about ${x.title}", tint = look.muted) { songMenu(x) } else Ico(Icons.Chevron, 19.dp, look.muted, modifier = Modifier.padding(end = 6.dp))
    }
}
