package `in`.imutechz.sam.play

import `in`.imutechz.sam.music.Reserve
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.music.Hidden
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.myTongues
import `in`.imutechz.sam.music.sure
import `in`.imutechz.sam.music.tongues
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.launch

@Composable fun SoundPage() = Column(Modifier.fillMaxSize()) {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> if (u != null) scope.launch { Toast.say(if (MusicCopy.write(c, u)) "Backed up. Keep the file safe." else "Couldn’t write the file. Try another place.") } }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) scope.launch { Toast.say(if (MusicCopy.read(c, u)) "Music restored" else "That isn’t a SAM music backup.") } }
    TopBar("Sound and settings")
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Side), Arrangement.spacedBy(16.dp)) {
        Panel { Name("Equaliser"); SoundBox() }
        Panel {
            Name("Your languages"); val mine = myTongues()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { tongues.forEach { (k, t) -> Chip(t.name, k in mine) { val next = if (k in mine) mine - k else mine + k; if (next.isEmpty()) Toast.say("Keep at least one.") else Store.put("tongues", next) } } }
        }
        Panel { Flip("Music without internet", Reserve.on) { Reserve.on = it }; Text("SAM keeps about 40 minutes of free songs ready, up to 100 MB, only over Wi-Fi. They play when the internet goes.", style = Type.small, color = look.muted) }
        Panel { Flip("Never-ending radio", Store["autoRadio"] != "off") { Player.endless(it) }; Text("When a list ends, similar songs keep coming.", style = Type.small, color = look.muted) }
        Panel {
            Name("Your music data"); Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Key("Back up", Modifier.fillMaxWidth(), quiet = true, icon = Icons.Up) { runCatching { save.launch("sam-music.json") }.onFailure { Toast.say("This phone has no app to save files.") } }
                Key("Restore", Modifier.fillMaxWidth(), quiet = true, icon = Icons.Down) { runCatching { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }.onFailure { Toast.say("This phone has no app to open files.") } }
                Key("Clear history", Modifier.fillMaxWidth(), quiet = true, icon = Icons.Bin) { sure("Clear history and stats?", "Liked songs and playlists stay.", "Clear") { Lists.forgetHistory(); Toast.say("History cleared") } }
            }
            val (songs, artists) = Lists.blocked.partition(Hidden::isSong)
            if (artists.isNotEmpty()) Again("Unblock ${artists.size} ${if (artists.size == 1) "artist" else "artists"}") { Lists.blocked = Lists.blocked.filter(Hidden::isSong); Toast.say("All artists can play again") }
            if (songs.isNotEmpty()) Again("Show ${songs.size} hidden ${if (songs.size == 1) "song" else "songs"} again") { Lists.blocked = Lists.blocked.filterNot(Hidden::isSong); Toast.say("Hidden songs can come again") }
        }
        Spacer(Modifier.height(bottomRoom()))
    }
}
@Composable private fun Again(text: String, onTap: () -> Unit) = Text(text, Modifier.padding(top = 6.dp).tap(shape = RoundedCornerShape(12.dp), onClick = onTap).padding(horizontal = 8.dp, vertical = 13.dp), style = Type.strong, color = look.link)
@Composable private fun Name(text: String) { Text(text, Modifier.semantics { heading() }, style = Type.head); Spacer(Modifier.height(12.dp)) }
