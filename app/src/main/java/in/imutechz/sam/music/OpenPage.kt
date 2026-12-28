package `in`.imutechz.sam.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Page
import `in`.imutechz.sam.core.Section
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.songMenu
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.ItemCard
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SongRow
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.openItem

private suspend fun load(id: String, params: String?): Page = when {
    id.startsWith("ia-") -> Tunes.openAlbum(id.removePrefix("ia-"))
    id.startsWith("apple-") -> Tunes.appleAlbum(id.removePrefix("apple-"))
    id.startsWith("show-") -> Tunes.ask("episodes", "id" to id.removePrefix("show-"))
    // A playlist from a link comes with its bare id. The catalogue wants "VL" before it.
    id.startsWith("PL") || id.startsWith("OLAK5uy") -> whole("VL$id")
    id.startsWith("VL") && params.isNullOrEmpty() -> whole(id)
    else -> Tunes.browse(id, params)
}
/** All songs of a playlist. When that fails, its first part. */
private suspend fun whole(id: String): Page = Tunes.ask("playlist", "id" to id).takeIf { it.good } ?: Tunes.browse(id)
private fun kindOf(id: String) = when { id.startsWith("show-") -> "Podcast"; id.startsWith("MPRE") || id.startsWith("apple-") || id.startsWith("ia-") -> "Album"; id.startsWith("UC") || id.startsWith("MPLAUC") -> "Artist"; id.startsWith("FE") -> ""; else -> "Playlist" }

/** What the page shows, worked out once from the catalogue's answer. */
private class Opened(val page: Page, val id: String) {
    val kind = kindOf(id)
    val first: Section? = page.sections.firstOrNull { it.items.firstOrNull()?.isSong == true }
    val art = page.art.ifEmpty { first?.items?.firstOrNull()?.art ?: page.sections.firstOrNull()?.items?.firstOrNull()?.art ?: "" }
    /** The songs of an album know their album, so the player and the lists can show it. */
    val songs: List<Item> = first?.items.orEmpty().filter { it.isSong }.map { if (kind == "Album") it.copy(art = page.art.ifEmpty { it.art }, by = it.by.ifEmpty { page.sub }, byId = it.byId ?: page.byId, album = page.title, albumId = id) else it }
    val lines = lineKeys(songs)
    val item = Item(t = when (kind) { "Podcast" -> "show"; "Album" -> "album"; "Artist" -> "artist"; else -> "list" }, id = id.removePrefix("show-"), title = page.title, by = page.sub.ifEmpty { kind }, art = art)
    val sub = listOfNotNull(page.sub.ifEmpty { null }, songCount(songs.size).takeIf { kind == "Playlist" && songs.isNotEmpty() && !Regex("\\d+ songs?\\b").containsMatchIn(page.sub) }).joinToString(" · ")
}

/** One album, artist, playlist, mood or podcast. */
@Composable fun OpenPage(id: String, params: String?) {
    if (id == MOOD) return MoodPage(params)
    var open by remember { mutableStateOf<Opened?>(null) }; var bad by remember { mutableStateOf(false) }; var tries by remember { mutableIntStateOf(0) }
    LaunchedEffect(tries, Net.online) {
        if (open != null) return@LaunchedEffect; bad = false
        val p = runCatching { load(id, params) }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; Page(failed = true) }
        if (p.sections.isEmpty()) bad = true else open = Opened(p, id)
    }
    // A song hidden from here leaves the page at once.
    val hidden = Store["blockedArtists"]; LaunchedEffect(hidden) { open?.let { o -> if (o.songs.any(Tunes::hides)) open = Opened(o.page.copy(sections = o.page.sections.map { s -> s.copy(items = s.items.filterNot(Tunes::hides)) }), id) } }
    val list = rememberLazyListState(); val past by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }; val o = open; val c = LocalContext.current; val wide = LocalConfiguration.current.screenWidthDp.dp - Side * 2
    Column(Modifier.fillMaxSize()) {
        TopBar(if (past && o != null) o.page.title else "Music") { if (o != null && o.kind.isNotEmpty()) { if (o.songs.isNotEmpty()) RoundKey(Icons.Share, "Share ${o.page.title}") { shareCard(c, o.page.title, o.songs, o.art) }; RoundKey(Icons.Dots, "More about ${o.page.title}") { pageMenu(o) } } }
        val blocked = remember(Store["blockedArtists"]) { id in Lists.blocked }
        when {
            blocked -> Quiet("You won’t hear this artist", "You asked SAM never to play them.", icon = Icons.Ban, key = "Allow again") { Lists.blocked = Lists.blocked - id; open = null; tries++ }
            o != null -> LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = bottomRoom())) { opened(o, wide) }
            bad && !Net.online -> Quiet("No internet", "This page opens when you are online again. Songs on your phone still play.", icon = Icons.Save, key = "My downloads") { Nav.go("music/mine/downloads") }
            bad -> Quiet("Couldn’t open this", if (kindOf(id) == "Playlist") "The playlist may be private or gone. Check the link, or try again." else "It may be gone, or the catalogue is busy. Try again in a moment.", icon = Icons.Music, key = "Try again") { tries++ }
            else -> Column(Modifier.verticalScroll(rememberScrollState())) { GhostPage() }
        }
    }
}
private fun pageMenu(o: Opened) = Sheet.open {
    Text(o.page.title, style = Type.title, maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(8.dp))
    if (o.songs.isNotEmpty()) {
        Option(Icons.Next, "Play next") { nextAll(o.songs) }
        Option(Icons.Queue, if (Room.guest) "Add all to the room’s queue" else "Add all to queue") { queueAll(o.songs, o.page.title) }
        Option(Icons.Library, "Add all to a playlist", close = false) { addAllToList(o.songs) }
    }
    if (o.kind == "Album") o.page.byId?.let { by -> Option(Icons.Person, "Go to artist") { Nav.go("music/open/$by") } }
    if (o.id.startsWith("ia-")) o.songs.firstOrNull()?.lic?.let { l -> val c = LocalContext.current; Option(Icons.Out, "Licence: " + Tunes.licenceName(l)) { runCatching { c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(l))) } } }
}

private fun LazyListScope.opened(o: Opened, wide: Dp) {
    val p = o.page; val names = p.sections.map { it.title }.distinct().size
    item("lead", "lead") {
        if (o.kind.isEmpty()) Text(p.title.ifEmpty { "Music" }, Modifier.padding(horizontal = Side, vertical = 8.dp).semantics { heading() }, style = Type.big)
        else {
            val byId = p.byId?.takeIf { o.kind == "Album" }
            Lead(o.art, o.kind, p.title, o.sub, o.kind == "Artist", byId?.let { { Nav.go("music/open/$it") } }) {
                if (o.songs.isNotEmpty()) PlayKeys(o.songs)
                if (o.id.startsWith("ia-")) SaveAllKey(p.title, o.songs)
                val has = remember(Store["keptMusic"]) { Lists.isKept(o.item) }
                if (o.kind == "Artist") LeadKey(if (has) "Following" else "Follow", if (has) Icons.Check else Icons.Plus) { Lists.keep(o.item) }
                else LeadRound(if (has) Icons.Check else Icons.Plus, if (has) "Remove from your library" else "Keep in your library", has) { Lists.keep(o.item) }
            }
        }
    }
    p.sections.forEachIndexed { n, s ->
        if (s === o.first) {
            if (names > 1 && o.kind != "Album") item("h$n", "head") { Heading(s.title, onMore = s.more?.let { m -> { openItem(Item(t = "list", id = m.id, params = m.params)) } }) }
            itemsIndexed(o.songs, key = { k, _ -> "s" + o.lines[k] }, contentType = { _, _ -> "song" }) { k, x ->
                val m = Modifier.padding(horizontal = Side).padding(bottom = 9.dp)
                if (o.kind == "Album") TrackRow(x, subOf(x, x.by.takeIf { it != p.sub && !p.sub.startsWith("$it ·") } ?: ""), m, { TrackNumber(x, k + 1) }, end = { Ends(x) }) { Player.play(o.songs, k) }
                else SongRow(x, o.songs, m, boxed = true, end = if (o.kind == "Podcast") ({ Ends(x) }) else null, onClick = { Player.play(o.songs, k) })
            }
            item("e$n") { Spacer(Modifier.height(8.dp)) }
        } else {
            item("h$n", "head") { Heading(s.title) }
            if (p.sections.size == 1 || o.kind.isEmpty() && p.sections.size < 3) {
                // As many cards beside each other as fit.
                val fit = maxOf(2, ((wide + 13.dp) / 158.dp).toInt()); val side = (wide - 13.dp * (fit - 1)) / fit
                itemsIndexed(s.items.chunked(fit), key = { k, _ -> "g$n-$k" }, contentType = { _, _ -> "grid" }) { _, l -> Row(Modifier.padding(horizontal = Side).padding(bottom = 14.dp), Arrangement.spacedBy(13.dp)) { l.forEach { x -> ItemCard(x, side = side, list = s.items) } } }
            } else item("r$n", "cards") { LazyRow(Modifier.padding(bottom = 10.dp), contentPadding = PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(13.dp)) { itemsIndexed(s.items, key = { k, x -> "$k${x.key}" }) { _, x -> ItemCard(x, list = s.items) } } }
        }
    }
}
/** Download, when the owner allows it, and the three dots. */
@Composable private fun Ends(x: Item) { if (Tunes.maySave(x)) SaveKey(x); RoundKey(Icons.Dots, "More about ${x.title}", tint = look.muted) { songMenu(x) } }
