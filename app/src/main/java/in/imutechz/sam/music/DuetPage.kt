package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.same
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SongRow
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Makes the invite and opens the phone's own share window. */
@Composable private fun sender(): Pair<Boolean, () -> Unit> {
    val c = LocalContext.current; val scope = rememberCoroutineScope(); var busy by remember { mutableStateOf(false) }
    return busy to { if (!busy) { busy = true; scope.launch {
        try { val l = Duet.invite(); if (l == null) Toast.say(if (Net.online) "Couldn’t make the invite. Try again." else "No internet. Try again when you are online.") else if (l.isEmpty()) Toast.say("Play or like a few more songs first, then SAM knows what to send.") else share(c, "Let’s make a mix of our songs in SAM", l) } finally { busy = false }
    } } }
}
private const val SEES = "They see your first name and up to 50 songs you like. Anyone with the link can open it."

/** "With friends": listening together now, and the mixes made with each friend. */
@Composable fun DuetsPage() {
    val list = remember(Store["friends"]) { Duet.friends }; val (busy, send) = sender()
    Column(Modifier.fillMaxSize()) {
        TopBar("Music")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomRoom())) {
            item("top") { Column(Modifier.fillMaxWidth().padding(horizontal = Side).padding(bottom = 18.dp)) {
                Text("With friends", style = Type.big); Spacer(Modifier.height(14.dp)); PalCalls(); if (Linked.link != null) LinkedPart() else RoomPart(); Spacer(Modifier.height(26.dp)); PalsPart(); Spacer(Modifier.height(28.dp))
                Text("Duet mix", style = Type.head); Spacer(Modifier.height(4.dp))
                Text("Your songs and a friend’s in one mix, new every day. Send your invite; when your friend sends theirs back, you both hear the same mix.", color = look.muted); Spacer(Modifier.height(16.dp))
                Key(if (busy) "One moment…" else "Invite a friend", Modifier.fillMaxWidth(), quiet = true, icon = Icons.Share, enabled = !busy, back = look.card) { send() }; Spacer(Modifier.height(8.dp))
                Text(SEES, style = Type.small, color = look.muted)
            } }
            items(list, { it.id }) { f -> Entry("You and ${f.name}", "New mix every day", { Twins(myName(), f.name, 62.dp, 17.dp) }, onLong = { friendMenu(f) }, end = { RoundKey(Icons.Dots, "More for ${f.name}", tint = look.muted) { friendMenu(f) } }) { Nav.go("music/duet/${f.id}") } }
        }
    }
}
private fun friendMenu(f: Friend) = Sheet.open {
    Text("You and ${f.name}", style = Type.title, maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(8.dp))
    Option(Icons.Bin, "Remove this duet", close = false) { sure("Remove the duet with ${f.name}?", "Your own songs and playlists stay. A new invite from ${f.name} brings it back.", "Remove") { Duet.leave(f); if (Nav.here.path == "music/duet/${f.id}") Nav.back() } }
}

/** The two of a duet, dressed alike on both phones. */
private fun pair(friend: String): Pair<Soul, Soul> { val me = myName(); val w = dress(listOf(me, friend).sorted()); return if (me <= friend) Soul("You", w[0]) to Soul(friend, w[1]) else Soul("You", w[1]) to Soul(friend, w[0]) }

/** The mix of one friend and you. */
@Composable fun DuetPage(id: String) {
    val f = remember(Store["friends"], id) { Duet.friend(id) } ?: return Column(Modifier.fillMaxSize()) { TopBar("Music"); Quiet("This duet is gone", "Ask your friend for a new invite.", icon = Icons.Person, key = "Your duets") { Nav.go("music/duet") } }
    val no = Store["blockedArtists"]; val not = Store["silentSongs"]
    val made by produceState<Pair<List<Item>, String>?>(null, f, Store["duetSent"], today()) { val mine = Duet.mine(); value = withContext(Dispatchers.Default) { Duet.mix(mine, f.songs, today()) to Duet.words(Duet.common(mine, f.songs)) } }
    val songs = remember(made, no, not) { made?.first?.filter(Tunes::fine).orEmpty() }; val lines = remember(songs) { lineKeys(songs) }; val (busy, send) = sender()
    Column(Modifier.fillMaxSize()) {
        TopBar("Music") { RoundKey(Icons.Dots, "More about this duet") { friendMenu(f) } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomRoom())) {
            item("lead") { Column(Modifier.padding(horizontal = Side).padding(bottom = 16.dp)) {
                val here = Player.current?.let { p -> songs.any { it.same(p) } } == true; val touch = remember { Touch() }; val (me, you) = pair(f.name)
                Stage(me, you, hueOf(listOf(myName(), f.name).sorted().joinToString("+")), here && Player.playing, touch, "Heart. Tap to play your mix.", solo = true, onHold = { touch.mine = it }, onTap = { touch.sent++; touch.got++; if (songs.isNotEmpty() && !(here && Player.playing)) Player.play(songs, 0, whole = true) }) {
                    Say("You and ${f.name}", made?.second.orEmpty().ifEmpty { "One mix out of your songs and theirs, new every day." }) }
                Spacer(Modifier.height(12.dp)); if (songs.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { PlayKeys(songs) }
            } }
            if (!Duet.invited) item("send") { Column(Modifier.padding(horizontal = Side).padding(bottom = 16.dp)) {
                Key(if (busy) "One moment…" else "Send ${f.name} your songs", Modifier.fillMaxWidth(), icon = Icons.Share, enabled = !busy) { send() }; Spacer(Modifier.height(8.dp))
                Text("Then ${f.name} hears the same mix. $SEES", style = Type.small, color = look.muted)
            } }
            itemsIndexed(songs, key = { k, _ -> "s" + lines[k] }, contentType = { _, _ -> "song" }) { k, x -> SongRow(x, songs, Modifier.padding(horizontal = Side).padding(bottom = 9.dp), boxed = true, onClick = { Player.play(songs, k) }) }
        }
    }
}

/** A friend's invite was opened. */
@Composable internal fun DuetInvite(id: String, host: String, songs: List<Item>) = Column(Modifier.fillMaxSize()) {
    TopBar("Music")
    if (Duet.isMine(id)) Quiet("This is your own invite", "Send it to a friend. When they open it in SAM, they can mix their songs with yours.", icon = Icons.Person, key = "Your duets") { Nav.replace("music/duet") }
    else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Side).padding(bottom = bottomRoom())) {
        // They come in from the side with the other earphone.
        var here by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { kotlinx.coroutines.delay(500); here = true }; val touch = remember { Touch() }; val (me, you) = pair(host)
        Stage(me, if (here) you else null, hueOf(listOf(myName(), host).sorted().joinToString("+")), false, touch, "Heart", solo = true, onHold = { touch.mine = it }, onTap = { touch.sent++; touch.got++ }) {
            Say("$host wants a duet with you", "SAM mixes $host’s favourite songs with yours. You get a new mix every day."); Spacer(Modifier.height(18.dp))
            Key("Make our mix", Modifier.fillMaxWidth(), back = Color.White, ink = skies[hueOf(listOf(myName(), host).sorted().joinToString("+"))].back) { Duet.meet(id, host, songs); Nav.replace("music/duet/$id") } }
    }
}
