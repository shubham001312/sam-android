package `in`.imutechz.sam.music

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Section
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.GhostRows
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SongRow
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.bottomRoom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The page of one mood or genre in the catalogue. Which one stands in its params. */
internal const val MOOD = MOODS + "_category"
/** So many songs stand there before "Show all". */
private const val FEW = 8

/**
 * The pages as they stood when the person went on to a playlist. The list finds its place again only when the songs and the rows are there from the first
 * moment: with grey rows it is too short, and jumps to the top.
 */
internal object Stood {
    class Look(val tile: Item?, val made: List<Item>?, val rows: List<Section>?)
    private val had = object : LinkedHashMap<String, Look>(16, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Look>?) = size > 12 }
    private fun key(params: String?) = "$tasteTurn/${Store["tongues"]}/${today()}/$params"
    operator fun get(params: String?): Look? = had[key(params)]
    operator fun set(params: String?, l: Look) { had[key(params)] = l }
    fun clear() = had.clear()
}

/** The tile that leads to this page: the tapped one, or the one with these [params] when the page was opened from somewhere else. */
private suspend fun tileOf(params: String?): Item? = Tunes.browse(MOODS).sections.flatMap { it.items }.firstOrNull { Uri.decode(it.params.orEmpty()) == params.orEmpty() }

/** One mood, genre or language: first the songs made for the person, new every day, then YouTube's lists, the fitting ones on top. */
@Composable fun MoodPage(params: String?) {
    var met by rememberSaveable { mutableStateOf(false) }; val stood = remember { if (met) Stood[params] else null }   // only on the way back: a new visit asks as always
    var tile by remember { mutableStateOf(stood?.tile ?: Tiles.last?.takeIf { Uri.decode(it.params.orEmpty()) == params.orEmpty() }) }
    remember { TileArt.start(); 0 }
    var made by remember { mutableStateOf(stood?.made) }; var rows by remember { mutableStateOf(stood?.rows) }; var tries by remember { mutableIntStateOf(0) }
    LaunchedEffect(tries, Net.online) {
        // What came once stays. After a failure it is asked again, also by itself when the internet is back.
        if (tile == null) tile = tileOf(params); val x = tile ?: Item(t = "mood", id = MOOD, params = params)
        if (rows.isNullOrEmpty()) { rows = null; val p = Tunes.browse(x.id, x.params); val langs = knownTongues(); val likes = tasted(); if (tile == null && p.title.isNotEmpty()) tile = x.copy(title = p.title); rows = withContext(Dispatchers.Default) { MoodFit.rows(p.sections, tile?.title ?: p.title, langs, likes) } }
        if (!met) { met = true; tile?.let { Tiles.opened(it.title) } }; Stood[params] = Stood.Look(tile, made, rows)
        if (made.isNullOrEmpty()) { made = null; made = tile?.let { madeOf(it) }.orEmpty(); Stood[params] = Stood.Look(tile, made, rows) }
    }
    val songs = remember(made, Store["blockedArtists"], Store["silentSongs"]) { made?.filter(Tunes::fine) }; val below = rows; val name = tile?.title ?: ""; val c = LocalContext.current
    val list = rememberLazyListState(); val past by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }; var whole by rememberSaveable { mutableStateOf(false) }
    val lines = remember(songs) { lineKeys(songs.orEmpty()) }; val art = remember(name, songs) { TileArt.url(name) ?: songs?.firstOrNull()?.art ?: "" }
    Column(Modifier.fillMaxSize()) {
        TopBar(if (past && name.isNotEmpty()) name else "Music") { if (!songs.isNullOrEmpty()) RoundKey(Icons.Share, "Share these songs") { shareCard(c, name, songs, art) } }
        if (songs?.isEmpty() == true && below?.isEmpty() == true) {
            if (Net.online) Quiet("Couldn’t open this", "Try again in a moment.", icon = Icons.Music, key = "Try again") { tries++ }
            else Quiet("No internet", "This page opens when you are online again. Songs on your phone still play.", icon = Icons.Save, key = "My downloads") { Nav.go("music/mine/downloads") }
        } else LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = bottomRoom())) {
            item("lead", "lead") {
                Lead(art, if (songs?.isEmpty() == true) "Moods and genres" else "Made for you", name.ifEmpty { "Music" }, if (songs == null) "Finding songs you may like" else if (songs.isEmpty()) "" else "${songCount(songs.size)}, new every day") { if (!songs.isNullOrEmpty()) PlayKeys(songs) }
            }
            if (songs == null) item("wait", "wait") { GhostRows(FEW - 2) } else made(songs, lines, whole) { whole = !whole }
            below?.forEachIndexed { k, s -> item("r$k", "cards") { Column(Modifier.padding(top = if (k == 0) 14.dp else 10.dp)) { Heading(s.title.ifEmpty { "More" }); CardRow(s.items, round = s.items.first().t == "artist") } } }
        }
    }
}
private fun LazyListScope.made(songs: List<Item>, lines: List<String>, whole: Boolean, onWhole: () -> Unit) {
    val some = if (whole || songs.size <= FEW + 3) songs else songs.take(FEW)
    itemsIndexed(some, key = { k, _ -> "s" + lines[k] }, contentType = { _, _ -> "song" }) { k, x -> SongRow(x, songs, Modifier.padding(horizontal = Side).padding(bottom = 9.dp), boxed = true, onClick = { Player.play(songs, k) }) }
    if (songs.size > FEW + 3) item("all", "all") { Key(if (whole) "Show fewer" else "Show all ${songs.size} songs", Modifier.fillMaxWidth().padding(horizontal = Side).padding(top = 4.dp), quiet = true, onClick = onWhole) }
}
