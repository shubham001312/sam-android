package `in`.imutechz.sam.music

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.play.TickRing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Line
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.delay

/** Asks for a name and makes a playlist, with [first] in it when given. */
fun newList(first: Item? = null) = newListOf(listOfNotNull(first))
internal fun newListOf(songs: List<Item>, name: String = "") = askName("New playlist", name, "Create") { n -> Lists.make(n, songs.distinctBy { it.key }); Toast.say(if (songs.isEmpty()) "Playlist created" else "$n created with ${songCount(songs.distinctBy { it.key }.size)}") }
/** The playlists with a tick where the song already is. One tap puts it in and closes, a tap on a tick takes it out again. */
fun addToList(s: Item) = Sheet.open {
    val scope = rememberCoroutineScope(); val lists = Lists.mine; val last = remember { Store["listUsed"] }; val order = remember(lists.size) { lists.sortedByDescending { it.id == last }.map { it.id } }; var closing by remember { mutableStateOf(false) }
    Text("Add to playlist", style = Type.title); Text(s.title, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(8.dp))
    Option(Icons.Plus, "New playlist", close = false) { newListOf(listOf(s)) }
    for (id in order) { val l = lists.firstOrNull { it.id == id } ?: continue; val here = l.songs.any { it.same(s) }
        Line(l.name, Modifier.semantics { selected = here }, sub = songCount(l.songs.size), lead = { Pic(l.songs.firstOrNull()?.art, Modifier.size(46.dp), RoundedCornerShape(12.dp), 160) }, end = { TickRing(here) }) {
            if (closing) return@Line
            if (here) { Lists.mine = Lists.mine.map { if (it.id == id) it.copy(songs = it.songs.filterNot { x -> x.same(s) }) else it }; Toast.say("Removed from ${l.name}") }
            else { closing = true; Lists.add(id, s); scope.launch { delay(380); Sheet.close() } }
        } }
}
internal fun addAllToList(songs: List<Item>, then: () -> Unit = {}) { if (songs.isNotEmpty()) Sheet.open {
    Text("Add to playlist", style = Type.title); Spacer(Modifier.height(8.dp))
    Option(Icons.Plus, "New playlist", close = false) { newListOf(songs); then() }
    val mine = worked("myLists") { Lists.mine } ?: emptyList()
    mine.forEach { l -> Line(l.name, sub = songCount(l.songs.size), lead = { Pic(l.songs.firstOrNull()?.art, Modifier.size(46.dp), RoundedCornerShape(12.dp), 160) }, end = null) { Sheet.close(); putInto(l.id, songs); then() } }
} }
private fun putInto(id: String, songs: List<Item>) {
    if (songs.size == 1) return Lists.add(id, songs[0])
    val l = Lists.mine.firstOrNull { it.id == id } ?: return; val new = songs.distinctBy { it.key }.filter { s -> l.songs.none { it.same(s) } }
    if (new.isEmpty()) return Toast.say("Already in ${l.name}")
    Lists.mine = Lists.mine.map { if (it.id == id) it.copy(songs = it.songs + new) else it }; Toast.say("Added ${songCount(new.size)} to ${l.name}")
}

private fun askName(title: String, was: String, key: String, done: (String) -> Unit) = Sheet.open { NameForm(title, was, key, done) }
@Composable private fun NameForm(title: String, was: String, key: String, done: (String) -> Unit) {
    var v by remember { mutableStateOf(TextFieldValue(was, TextRange(0, was.length))) }; val focus = remember { FocusRequester() }
    val go = { val n = v.text.trim(); if (n.isNotEmpty()) { Sheet.close(); done(n) } }
    LaunchedEffect(Unit) { delay(300); runCatching { focus.requestFocus() } }
    Text(title, style = Type.title); Spacer(Modifier.height(14.dp))
    BasicTextField(v, { if (it.text.length <= 60) v = it }, Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Playlist name" }, textStyle = Type.body.copy(color = look.ink), singleLine = true, cursorBrush = SolidColor(look.link),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { go() }) { field ->
        Box(Modifier.background(look.soft, RoundedCornerShape(18.dp)).heightIn(min = 54.dp).padding(horizontal = 18.dp, vertical = 15.dp), Alignment.CenterStart) { if (v.text.isEmpty()) Text("Playlist name", color = look.muted, maxLines = 1); field() }
    }
    Spacer(Modifier.height(14.dp)); Key(key, Modifier.fillMaxWidth(), enabled = v.text.isNotBlank()) { go() }
}
/** A question with one way to say yes. */
internal fun sure(title: String, text: String, yes: String, no: String = "Keep", then: () -> Unit) = Sheet.open {
    Text(title, style = Type.title); Spacer(Modifier.height(6.dp)); Text(text, color = look.muted); Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Key(no, Modifier.weight(1f), quiet = true) { Sheet.close() }; Key(yes, Modifier.weight(1f)) { Sheet.close(); then() } }
}

/** What can be done with a playlist of the person's own. [onPick] is there when the list is open: it starts choosing and moving songs. */
internal fun listMenu(id: String, onPick: (() -> Unit)? = null) {
    val l = Lists.mine.firstOrNull { it.id == id } ?: return
    Sheet.open {
        Text(l.name, style = Type.title, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis); Spacer(Modifier.height(8.dp))
        if (l.songs.isNotEmpty()) {
            if (onPick == null) Option(Icons.Play, "Play") { playMine(id) }
            Option(Icons.Queue, if (Room.guest) "Add all to the room’s queue" else "Add all to queue") { queueAll(l.songs, l.name) }
            if (onPick != null) Option(Icons.Grip, "Move or choose songs") { onPick() }
            Option(Icons.Library, "Add all to another playlist", close = false) { addAllToList(l.songs) }
            if (onPick == null && l.songs.any { it.src != "file" }) { val c = androidx.compose.ui.platform.LocalContext.current; Option(Icons.Share, "Share") { shareCard(c, l.name, l.songs) } }
            val can = remember { SaveAll.left(l.songs) }; if (can.isNotEmpty()) Option(Icons.Save, "Download ${songCount(can.size)}") { SaveAll.ask(l.name, can) }
        }
        Option(Icons.Pen, "Rename", close = false) { askName("Rename", l.name, "Save") { Lists.rename(id, it) } }
        Option(Icons.Bin, "Delete playlist", tint = look.alert, close = false) { sure("Delete this playlist?", "The songs stay where they are. Only your list goes.", "Delete", "Keep it") { if (Nav.here.path == "music/mine/list-$id") Nav.back(); Lists.delete(id); Toast.say("Playlist deleted") } }
    }
}
/** Brings music into the room: a search, or a whole playlist at once. */
internal fun bringToRoom() = Sheet.open {
    Text("Add to the room", style = Type.title); Spacer(Modifier.height(8.dp))
    Option(Icons.Find, "Search for a song") { Toast.say("Open a song’s menu and tap “${if (Room.host) "Add to queue" else "Add to the room’s queue"}”."); Search.open() }
    val liked = Lists.liked; if (liked.isNotEmpty()) Line("Liked", sub = songCount(liked.size), lead = { Pic(liked.first().art, Modifier.size(46.dp), RoundedCornerShape(12.dp), 160) }, end = null) { Sheet.close(); queueAll(liked, "Liked") }
    Lists.mine.filter { it.songs.isNotEmpty() }.forEach { l -> Line(l.name, sub = songCount(l.songs.size), lead = { Pic(l.songs.firstOrNull()?.art, Modifier.size(46.dp), RoundedCornerShape(12.dp), 160) }, end = null) { Sheet.close(); queueAll(l.songs, l.name) } }
}
internal fun playMine(id: String) { val l = Lists.mine.firstOrNull { it.id == id }; if (l == null || l.songs.isEmpty()) Toast.say("This playlist is empty.") else `in`.imutechz.sam.play.Player.play(l.songs, 0, whole = true) }
