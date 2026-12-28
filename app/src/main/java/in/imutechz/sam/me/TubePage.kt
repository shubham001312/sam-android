package `in`.imutechz.sam.me

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.feed.Taste
import `in`.imutechz.sam.music.Fronts
import `in`.imutechz.sam.music.Wall
import `in`.imutechz.sam.music.knownTongues
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import `in`.imutechz.sam.ui.typing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * "Singers you like": a few taps, and SAM knows where to start. The path is still "youtube", because older SAMs and links know it.
 * Behind the small line at the end is the way with the person's own file from Google ("youtube/file").
 */
@Composable fun TubePage() {
    var file by rememberSaveable { mutableStateOf(Nav.here.path == "youtube/file") }; val alone = rememberSaveable { file }; val wall = remember { Wall() }
    if (file) { BackHandler(!alone) { file = false }; FilePage { if (alone) { if (!Nav.back()) Nav.root("music") } else file = false } } else StarPage(wall) { file = true }
}
@Composable private fun StarPage(w: Wall, onFile: () -> Unit) {
    val tapped = remember { Wall.tapped.also { Wall.tapped = null } }; val had = remember { w.chosen.isNotEmpty() }; val n = w.chosen.size
    fun keep() { if (w.keep()) {
        // Without internet the new songs come as soon as it is back.
        if (Net.online) Fronts.refresh(knownTongues()) else main.launch { snapshotFlow { Net.online }.first { it }; Fronts.refresh(knownTongues()) }
        Toast.say(if (!Net.online) "Kept. New songs come when you are online." else if (n == 0) "Kept" else "New songs from your singers are on the way")
    } }
    // Who goes back without "Done" keeps what they tapped.
    fun leave() { keep(); if (!Nav.back()) Nav.root("music") }
    BackHandler { leave() }
    Column(Modifier.fillMaxSize()) {
        TopBar("Singers you like", onBack = ::leave)
        SingerWall(w, Modifier.weight(1f), tapped, {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp).tap(shape = RoundedCornerShape(14.dp), onClick = onFile).padding(horizontal = 10.dp, vertical = 8.dp), Alignment.Center) { Text(if (Taste.connected) "Your YouTube file: ${Taste.line}" else "Or bring your YouTube history from a file", style = Type.small, color = look.link, textAlign = TextAlign.Center) }
        }) {
            Column(Modifier.padding(top = 2.dp, bottom = 8.dp)) { Text("Who do you like to hear?", Modifier.semantics { heading() }, style = Type.title.copy(fontSize = 27.sp, lineHeight = 32.sp)); Text("Tap a few. Today’s picks, your mixes and the moods start from them.", Modifier.padding(top = 5.dp), color = look.muted) }
        }
        if (!typing()) Box(Modifier.navigationBarsPadding().padding(horizontal = Side).padding(top = 8.dp, bottom = if (Player.current != null) 82.dp else 12.dp)) {
            Key(if (n == 0) (if (had) "Done" else "Tap the singers you like") else if (n < 3) "Go on with $n" else "Done", Modifier.fillMaxWidth(), quiet = n < 3, enabled = n > 0 || had) { keep(); Nav.root("music") }
        }
    }
}

/** The person's own YouTube file from Google: how to get it, what SAM took from it, and how to take that back. */
@Composable private fun FilePage(onBack: () -> Unit) {
    val c = LocalContext.current; val on = Taste.connected; val reading = Taste.busy; val mine = Taste.all
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) main.launch { Taste.file(u) } }
    Column(Modifier.fillMaxSize()) {
        TopBar("YouTube", onBack = onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = bottomRoom())) {
            item("state") { Column(Modifier.padding(horizontal = Side).semantics { liveRegion = LiveRegionMode.Polite }) {
                if (reading) Row(Modifier.heightIn(min = 84.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(28.dp), look.link, 3.dp); Spacer(Modifier.width(14.dp)); Column { Text("Reading your YouTube", style = Type.head); Text("This takes a moment. It stays on this phone.", color = look.muted) } }
                else {
                    Text(if (on) "Connected" else "Bring your YouTube", Modifier.semantics { heading() }, style = Type.title.copy(fontSize = 27.sp, lineHeight = 32.sp)); Spacer(Modifier.height(8.dp))
                    Text(if (on) "${Taste.line}. Your Shorts and My mix now use them." else "Give SAM your own YouTube file from Google. It brings the channels you follow and what you watch, and it needs no permission to your account.", color = look.muted)
                }
                Spacer(Modifier.height(16.dp))
                if (Taste.DIRECT) GoogleKey(if (on) "Update from YouTube" else "Connect YouTube", enabled = !reading) { if (Net.online) Account.google(c, "tube") else Toast.say("No internet. Connect and try again.") }
                Spacer(Modifier.height(18.dp))
            } }
            item("file") { Group(Modifier.padding(horizontal = Side)) { SetFold("calendar", Tone.feed, "Bring your YouTube", "Follows and history. Takes a few minutes") {
                listOf("Open Google Takeout with the button below.", "Keep only “history” and “subscriptions” and make the export.", "Google emails you a ZIP. Download it.", "Choose that ZIP here.").forEachIndexed { k, s -> Row { Text("${k + 1}.", Modifier.width(24.dp), style = Type.strong, color = look.link); Text(s, Modifier.weight(1f)) } }
                Key("Open Google Takeout", Modifier.fillMaxWidth(), quiet = true) { Account.browse(c, "https://takeout.google.com/settings/takeout/custom/youtube") }
                Key("Choose the file", Modifier.fillMaxWidth(), enabled = !reading) { runCatching { pick.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/json", "text/html", "text/csv", "text/comma-separated-values", "application/octet-stream")) }.onFailure { Toast.say("This phone has no app to choose files.") } }
                Text("The file is read on this phone and is not uploaded.", style = Type.small, color = look.muted)
            } } }
            if (mine.isNotEmpty()) item("channels") { Column { Spacer(Modifier.height(14.dp)); Heading("Channels in your feed"); Group(Modifier.padding(horizontal = Side)) {
                mine.take(40).forEachIndexed { k, x -> val name = x.name.ifEmpty { "YouTube channel" }; if (k > 0) Rule(); Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(start = 17.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f), style = Type.strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.heightIn(min = 44.dp).tap("Remove $name", shape = RoundedCornerShape(12.dp)) { Taste.drop(x.id) }.padding(horizontal = 10.dp), Alignment.Center) { Text("Remove", style = Type.small, color = look.muted) }
                } }
            } } }
            if (on) item("end") { Column(Modifier.padding(horizontal = Side).padding(top = 20.dp)) {
                Key("Remove YouTube from SAM", Modifier.fillMaxWidth(), quiet = true, enabled = !reading) { askFirst("Remove YouTube from SAM?", "SAM forgets the channels and songs it read. Nothing changes on your YouTube.", "Remove") { Taste.forget() } }
                Spacer(Modifier.height(10.dp)); Text("Did you connect with Google before? You can also take back the permission in your Google account.", style = Type.small, color = look.muted); Spacer(Modifier.height(10.dp))
                Key("Open my Google account", Modifier.fillMaxWidth(), quiet = true) { Account.browse(c, "https://myaccount.google.com/connections") }
            } }
            item("by") { MadeBy() }
        }
    }
}
