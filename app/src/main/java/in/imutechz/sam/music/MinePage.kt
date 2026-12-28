package `in`.imutechz.sam.music

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.feed.Taste
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.songMenu
import `in`.imutechz.sam.ui.GhostRows
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Shelf
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SongRow
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.launch

/** One of the person's own lists, ready to show. [songs] is null while the internet is asked. */
private class Mine(val title: String, val art: String, val kind: String, val songs: List<Item>?, val empty: String, val gone: Boolean = false) { val lines = lineKeys(songs.orEmpty()) }
private const val FILL = "Play a few songs and this fills up."
private val openShelves = listOf("Open albums" to "", "Hip hop and beats" to "hip hop", "Ambient" to "ambient", "Electronic" to "electronic", "Jazz" to "jazz")

/** Which saved value a list comes from. */
private fun keyOf(id: String) = when { id.startsWith("list-") -> "myLists"; id == "liked" -> "likedSongs"; id == "history" -> "playedSongs"; id == "youtube" || id == "yt" -> "ytTaste"; id == "files" -> "ownFiles"; id == "downloads" -> "savedFiles"; id == "top" || id == "forgotten" -> "heardSongs"; else -> "" }
private fun read(id: String): Mine = when {
    id.startsWith("list-") -> Lists.mine.firstOrNull { "list-${it.id}" == id }?.let { Mine(it.name, it.songs.firstOrNull()?.art ?: "/art-mix.jpg", "Playlist", it.songs, "Open any song’s menu and choose Add to playlist.") } ?: Mine("", "", "", emptyList(), "", true)
    id.startsWith("artist-") -> topArtists().firstOrNull { "artist-${it.first.id}" == id }?.first.let { Mine(it?.let { a -> "${a.title} mix" } ?: "Artist mix", it?.art ?: "/art-mix.jpg", "Mix", null, "") }
    else -> when (id) {
        "youtube", "yt" -> Mine("From your YouTube", "/art-mix.jpg", "Playlist", Taste.songs(), "Bring your YouTube file in your profile and the songs you play there land here.")
        "liked" -> Mine("Liked songs", "/art-liked.jpg", "Playlist", Lists.liked, "Tap the heart on a song and it lands here.")
        "top" -> Mine("My top 50", "/art-top.jpg", "Most played", Lists.seen().take(50).map { it.s }, FILL)
        "history" -> Lists.played.let { Mine("History", "/art-history.jpg", if (it.isEmpty()) "Played before" else "Last ${it.size}", it, FILL) }
        "forgotten" -> Mine("Forgotten favourites", "/art-history.jpg", "You used to love these", forgotten(), "Songs you played a lot and then left alone land here after two weeks.")
        "mix" -> Mine("Daily mix", "/art-mix.jpg", "Made for you", null, "")
        "files" -> Mine("On this phone", "/art-files.jpg", "Plays with the screen off", Saved.mine.map { it.song }, "Add songs saved on your phone. They stay on it.")
        "downloads" -> Mine("Downloads", "/art-files.jpg", "Plays without internet", Saved.downloads.map { it.song }, "Tap Download on a podcast or a free song and it plays here without internet.")
        else -> Mine("", "", "", emptyList(), "", true)
    }
}
private suspend fun mixOf(id: String): List<Item> {
    if (id == "mix") return tasteMix()
    val a = id.removePrefix("artist-"); val own = Tunes.browse(a).songs; val best = Lists.seen().firstOrNull { it.s.byId == a }?.s ?: own.firstOrNull() ?: return emptyList()
    return Tunes.weave(listOf(own, Tunes.radioOf(best))).let { l -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { l.filterNot(Rank::odd).distinctBy(Likes::nameOf) } }
}

/** A mix belongs to one person and their languages. */
private fun mixKey(id: String) = "mine-$id-${today()}-$tasteTurn-${Store["tongues"]}"
/** liked | top | history | mix | files | downloads | forgotten | youtube | artist-ID | list-ID */
@Composable fun MinePage(id: String) {
    val fresh = worked(keyOf(id)) { read(id) }; var last by remember { mutableStateOf<Mine?>(null) }
    // A playlist that was just deleted stays on screen while the page slides away.
    val base = if (fresh?.gone == true && last != null) last else fresh
    LaunchedEffect(fresh) { if (fresh != null && !fresh.gone) last = fresh }
    val made = id == "mix" || id.startsWith("artist-"); var tries by remember { mutableIntStateOf(0) }
    val mix by produceState<List<Item>?>(null, id, tries, Net.online) {
        if (!made || !value.isNullOrEmpty()) return@produceState; value = null
        // The same mix all day, until SAM closes or the person asks for a new one.
        if (id == "mix" && Store["dailyMix"] == null && Net.had<List<Item>>(mixKey(id)) != null) Net.forget(mixKey(id))   // the history was cleared
        value = Net.once<List<Item>>(mixKey(id), { it.isNotEmpty() }) { mixOf(id) } ?: emptyList()
    }
    val songs = if (made) remember(mix, Store["blockedArtists"], Store["silentSongs"]) { mix?.filter(Tunes::fine) } else base?.songs; val lines = remember(songs) { lineKeys(songs.orEmpty()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    when {
        base == null || songs == null -> Column(Modifier.fillMaxSize()) { TopBar("Music"); Column(Modifier.verticalScroll(rememberScrollState())) { GhostPage() } }
        base.gone -> Column(Modifier.fillMaxSize()) { TopBar("Music"); Quiet("This playlist is gone", "It may have been deleted.", icon = Icons.Library, key = "Open library") { Nav.root("music/library") } }
        picking && songs.isNotEmpty() -> Picking(id, songs) { picking = false }
        else -> Showing(id, base, songs, lines, made, { picking = true }) { Net.forget(mixKey(id)); if (id == "mix") Store["dailyMix"] = null; tries++ }
    }
}

@Composable private fun Showing(id: String, m: Mine, songs: List<Item>, lines: List<String>, made: Boolean, onPick: () -> Unit, onAgain: () -> Unit) {
    val list = rememberLazyListState(); val past by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    val menu = { if (id.startsWith("list-")) listMenu(id.removePrefix("list-"), onPick) else mineMenu(m.title, songs, onPick) }; val c = LocalContext.current; val mayShare = id != "files" && id != "history" && songs.any { it.src != "file" }
    Column(Modifier.fillMaxSize()) {
        TopBar(if (past) m.title else "Music") { if (mayShare) RoundKey(Icons.Share, "Share ${m.title}") { shareCard(c, m.title, songs) }; if (songs.isNotEmpty() || id.startsWith("list-")) RoundKey(Icons.Dots, "More about ${m.title}", onClick = menu) }
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = bottomRoom())) {
            item("lead", "lead") {
                Lead(m.art, m.kind, m.title, songCount(songs.size)) { if (songs.isNotEmpty()) PlayKeys(songs); if (id == "files") AddFiles() }
            }
            if (id == "downloads" && (SaveAll.busy || Saved.busy.isNotEmpty())) item("busy") { Coming() }
            itemsIndexed(songs, key = { k, _ -> "s" + (lines.getOrNull(k) ?: k) }, contentType = { _, _ -> "song" }) { k, x -> SongRow(x, songs, Modifier.animateItem().padding(horizontal = Side).padding(bottom = 9.dp), boxed = true, onClick = { Player.play(songs, k) }) }
            if (songs.isEmpty()) item("none") { when {
                made && !Net.online -> Quiet("No internet", "Your mix is made when you are online. Songs on your phone still play.", icon = Icons.Save, key = "My downloads") { Nav.go("music/mine/downloads") }
                made -> Quiet("Couldn’t make this mix", "Try again in a moment.", icon = Icons.Shuffle, key = "Try again", onKey = onAgain)
                id == "youtube" || id == "yt" -> Quiet("Nothing here yet", m.empty, icon = Icons.Music, key = "Bring your YouTube") { Nav.go("youtube/file") }
                id == "files" || id == "downloads" -> Text(m.empty, Modifier.padding(horizontal = Side + 2.dp).padding(bottom = 18.dp), color = look.muted)
                else -> Quiet("Nothing here yet", m.empty, icon = if (id == "liked") Icons.Heart else Icons.Music, key = "Find songs") { Nav.root("music/search") }
            } }
            if (id == "downloads") {
                if (!Net.online) item("off") { Text("Songs you can save show here when you are online.", Modifier.padding(horizontal = Side + 2.dp, vertical = 12.dp), color = look.muted) }
                else { item("keepers") { Keepers() }; items(openShelves, key = { "o" + it.second }) { (n, q) -> Column(Modifier.padding(top = 10.dp)) { Shelf(n, q) { Tunes.openAlbums(q) } } } }
            }
        }
    }
}
private fun mineMenu(title: String, songs: List<Item>, onPick: () -> Unit) = Sheet.open {
    Text(title, style = Type.title); Spacer(Modifier.height(8.dp))
    Option(Icons.Queue, if (Room.guest) "Add all to the room’s queue" else "Add all to queue") { queueAll(songs, title) }
    Option(Icons.Check, "Choose songs") { onPick() }
    Option(Icons.Library, "Make a playlist of these", close = false) { newListOf(songs, title) }
    val can = remember { SaveAll.left(songs) }; if (can.isNotEmpty()) Option(Icons.Save, "Download ${songCount(can.size)}") { SaveAll.ask(title, can) }
}

/** The phone's own file window. SAM copies what the person picks. */
@Composable private fun AddFiles() {
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { l ->
        if (l.isNotEmpty()) { busy = true; main.launch {
            val n = runCatching { Saved.add(l) }.getOrDefault(0); busy = false
            Toast.say(when { n == 0 -> "Couldn’t add that. Check the free space and try again."; n < l.size -> "Added $n of ${l.size}. The others couldn’t be read."; else -> "${songCount(n)} added" })
        } }
    }
    LeadKey(if (busy) "Adding…" else "Add songs", Icons.Plus, enabled = !busy) { runCatching { pick.launch(arrayOf("audio/*", "application/ogg")) }.onFailure { Toast.say("This phone has no file picker.") } }
}
/** What is on its way to this phone. */
@Composable private fun Coming() = Row(Modifier.padding(horizontal = Side).padding(bottom = 12.dp).fillMaxWidth().background(look.soft, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
    val part = Saved.busy.values.let { if (it.isEmpty()) 0f else it.sum() / it.size }
    CircularProgressIndicator({ part.coerceIn(.04f, 1f) }, Modifier.size(26.dp), look.link, 3.dp, look.soft2); Spacer(Modifier.width(13.dp))
    Text(if (SaveAll.busy) "Downloading ${SaveAll.name}: ${SaveAll.at} of ${SaveAll.of}" else "Downloading ${songCount(Saved.busy.size)}", Modifier.weight(1f), style = Type.strong, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (SaveAll.busy) RoundKey(Icons.Close, "Stop after this song", icon = 20.dp) { SaveAll.stop() }
}
/** Songs whose artist lets everybody keep them. */
@Composable private fun Keepers() {
    val all by produceState<List<Item>?>(null) { value = Tunes.keepers().filter(Tunes::fine) }; var more by rememberSaveable { mutableStateOf(false) }; val l = all
    if (l?.isEmpty() == true) return
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Heading("Songs I can save", more = if (more) "Show less" else "See all", onMore = if ((l?.size ?: 0) > 5) ({ more = !more }) else null)
        if (l == null) GhostRows(3) else (if (more) l else l.take(5)).forEach { x -> SongRow(x, l, Modifier.padding(horizontal = Side).padding(bottom = 9.dp), boxed = true, end = { SaveKey(x); RoundKey(Icons.Dots, "More about ${x.title}", tint = look.muted) { songMenu(x) } }) }
    }
}
