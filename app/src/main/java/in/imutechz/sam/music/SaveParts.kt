package `in`.imutechz.sam.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.play.songMenu
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.launch

private var savedRaw: String? = null; private var savedSet: Set<String> = emptySet()
/** The keys of all downloads, read once after each change. Main thread. */
internal fun savedKeys(): Set<String> { val raw = Store["savedFiles"]; if (raw != savedRaw) { savedSet = Saved.downloads.map { it.song.key }.toSet(); savedRaw = raw }; return savedSet }
/** Download, how far it is, or done. Only for songs whose owner allows a copy. */
@Composable internal fun SaveKey(s: Item) {
    val part = Saved.busy[s.key]; val have = s.key in savedKeys()
    when {
        part != null -> Box(Modifier.size(44.dp).semantics { contentDescription = "Downloading ${s.title}" }, Alignment.Center) { CircularProgressIndicator({ part.coerceIn(.04f, 1f) }, Modifier.size(24.dp), look.link, 2.5.dp, look.soft2) }
        have -> RoundKey(Icons.Check, "${s.title} is saved. More", tint = look.link, icon = 22.dp) { songMenu(s) }
        Tunes.maySave(s) -> RoundKey(Icons.Save, "Download ${s.title}", icon = 22.dp) { main.launch { Saved.toggle(s) } }
        else -> RoundKey(Icons.Dots, "More about ${s.title}", tint = look.muted) { songMenu(s) }
    }
}

/** Downloads a whole list, one song after another. It goes on when the page is left. */
internal object SaveAll {
    var at by mutableIntStateOf(0); private set
    var of by mutableIntStateOf(0); private set
    var name by mutableStateOf(""); private set
    val busy get() = of > 0
    private var end = false
    /** Stops after the song that is on its way. */
    fun stop() { if (busy) { end = true; Toast.say("Stopping after this song") } }

    fun left(songs: List<Item>) = savedKeys().let { k -> songs.filter { Tunes.maySave(it) && it.key !in k } }
    fun ask(title: String, songs: List<Item>) {
        if (busy) return Toast.say("Another list is still downloading. Try again when it is done.")
        val l = left(songs); if (l.isEmpty()) return Toast.say("Already saved.")
        if (!Net.online) return Toast.say("No internet. Try again when you are online.")
        if (Net.metered) Sheet.open {
            Text("Use mobile data?", style = Type.title); Spacer(Modifier.height(6.dp))
            Text(songCount(l.size) + l.sumOf { it.d }.let { if (it > 0) ", roughly ${maxOf(1, (it * 28 / 1024).toInt())} MB." else "." } + " You can also wait for Wi-Fi.", color = look.muted); Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Key("Wait", Modifier.weight(1f), quiet = true) { Sheet.close() }; Key("Download", Modifier.weight(1f)) { Sheet.close(); run(title, l) } }
        } else run(title, l)
    }
    private fun run(title: String, l: List<Item>) {
        if (busy) return; of = l.size; at = 1; name = title; end = false
        main.launch {
            // One song that can't be saved does not hold up the rest. Three in a row: the phone is full or the internet is gone.
            var n = 0; var bad = 0
            try { for ((k, s) in l.withIndex()) { if (end || bad > 2 || !Net.online) break; at = k + 1; if (s.key in savedKeys()) n++ else if (s.key in Saved.busy) continue else if (Saved.toggle(s, true)) { n++; bad = 0 } else bad++ } } finally { of = 0; at = 0; name = "" }
            Toast.say(if (n == l.size) "${songCount(n)} saved" else if (end) "Saved $n of ${l.size}." else "Saved $n of ${l.size}. Try again for the rest.")
        }
    }
}
/** "Download all", then "3 of 12", then "Saved". Tapping while it works stops it. */
@Composable internal fun SaveAllKey(title: String, songs: List<Item>) {
    val mine = SaveAll.busy && SaveAll.name == title; val done = SaveAll.left(songs).isEmpty()
    LeadKey(if (mine) "${SaveAll.at} of ${SaveAll.of}" else if (done) "Saved" else "Download all", if (done) Icons.Check else if (mine) Icons.Stop else Icons.Save, enabled = !SaveAll.busy || mine) { if (mine) SaveAll.stop() else SaveAll.ask(title, songs) }
}
