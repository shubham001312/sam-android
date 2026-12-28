package `in`.imutechz.sam.music

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SongRow
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface Gift { data object Wait : Gift; class No(val gone: Boolean, val away: Boolean = false) : Gift; class Here(val l: SharedList) : Gift }
private suspend fun gift(id: String): SharedList {
    val read = { t: String -> J.decodeFromString(SharedList.serializer(), t) }
    return withContext(Dispatchers.Default) { read(Net.kept("$SITE/list?id=$id", 86400_000L, { t -> runCatching { read(t).songs.isNotEmpty() }.getOrDefault(false) })).let { l -> l.copy(songs = l.songs.map { if (it.art.isEmpty()) it.copy(art = SamLinks.spare(it.src, it.id, it.live)) else it }) } }
}

/** A playlist somebody shared with a link: play it, or keep it as an own one. */
@Composable fun SharedListPage(id: String) {
    var tries by remember { mutableIntStateOf(0) }
    val got by produceState<Gift>(Gift.Wait, id, tries, Net.online) {
        if (value is Gift.Here) return@produceState; value = Gift.Wait
        if (!Regex("[\\w-]{12}").matches(id)) { value = Gift.No(true); return@produceState }
        val l = try { gift(id) } catch (e: CancellationException) { throw e } catch (e: Exception) { val gone = e.message == "404"; value = Gift.No(gone, !gone && !Net.works()); return@produceState }
        value = Gift.Here(l); val whole = SamLinks.whole(l.songs); if (whole != l.songs) value = Gift.Here(l.copy(songs = whole))
    }
    when (val g = got) {
        Gift.Wait -> Column(Modifier.fillMaxSize()) { TopBar("Music"); Column(Modifier.verticalScroll(rememberScrollState())) { GhostPage() } }
        is Gift.No -> Column(Modifier.fillMaxSize()) { TopBar("Music")
            if (g.gone) Quiet("This link no longer works", "It may be cut off, or nobody opened it for six months. Ask your friend to share the playlist again.", icon = Icons.Library, key = "Open Music") { Nav.root("music") }
            else if (g.away || !Net.online) Quiet("No internet", "This playlist opens when you are online again. Songs on your phone still play.", icon = Icons.Save, key = "Try again") { tries++ }
            else Quiet("Couldn’t open this playlist", "SAM’s server didn’t answer. Try again in a moment.", icon = Icons.Library, key = "Try again") { tries++ }
        }
        is Gift.Here -> Duet.hostOf(g.l.name)?.let { DuetInvite(id, it, g.l.songs) } ?: Here(g.l)
    }
}
@Composable private fun Here(l: SharedList) {
    val no = Store["blockedArtists"]; val not = Store["silentSongs"]; val songs = remember(l, no, not) { l.songs.filter(Tunes::fine) }; val lines = remember(songs) { lineKeys(songs) }
    val list = rememberLazyListState(); val past by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }; val c = LocalContext.current
    // Saved before: the same name and the same songs.
    val mine = remember(Store["myLists"], songs) { Lists.mine.firstOrNull { m -> m.name == l.name && m.songs.size == songs.size && m.songs.map { it.key } == songs.map { it.key } } }
    Column(Modifier.fillMaxSize()) {
        TopBar(if (past) l.name else "Music") { if (songs.isNotEmpty()) RoundKey(Icons.Share, "Share ${l.name}") { shareCard(c, l.name, songs) }; if (songs.isNotEmpty()) RoundKey(Icons.Dots, "More about ${l.name}") { Sheet.open {
            Text(l.name, style = Type.title, maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(8.dp))
            Option(Icons.Next, "Play next") { nextAll(songs) }
            Option(Icons.Queue, if (Room.guest) "Add all to the room’s queue" else "Add all to queue") { queueAll(songs, l.name) }
            Option(Icons.Library, "Add all to a playlist", close = false) { addAllToList(songs) }
            val can = remember { SaveAll.left(songs) }; if (can.isNotEmpty()) Option(Icons.Save, "Download ${songCount(can.size)}") { SaveAll.ask(l.name, can) }
        } } }
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = bottomRoom())) {
            item("lead", "lead") { Lead(songs.firstOrNull()?.art ?: "/art-mix.jpg", "Shared playlist", l.name, songCount(songs.size)) {
                if (songs.isNotEmpty()) { PlayKeys(songs)
                    LeadKey(if (mine != null) "Saved" else "Save", if (mine != null) Icons.Check else Icons.Plus) { if (mine != null) Nav.go("music/mine/list-${mine.id}") else { Lists.make(l.name, songs); Toast.say("Saved to your playlists") } } }
            } }
            itemsIndexed(songs, key = { k, _ -> "s" + lines[k] }, contentType = { _, _ -> "song" }) { k, x -> SongRow(x, songs, Modifier.padding(horizontal = Side).padding(bottom = 9.dp), boxed = true, onClick = { Player.play(songs, k) }) }
            if (songs.isEmpty()) item("none") { Quiet("Nothing to play here", "You asked SAM never to play these artists.", icon = Icons.Ban) }
        }
    }
}
