package `in`.imutechz.sam.play

import `in`.imutechz.sam.music.Room
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.music.Hidden
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.Saved
import `in`.imutechz.sam.music.Tunes
import `in`.imutechz.sam.music.addToList
import `in`.imutechz.sam.music.Together
import `in`.imutechz.sam.music.shareCard
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.launch

/** The sheet with everything that can be done with a song. */
fun songMenu(s: Item) {
    val now = Player.open && s.same(Player.current); val place = Nav.here.path.takeIf { !Player.open }
    Sheet.open {
        val c = LocalContext.current; val kept = Saved.has(s); val liked = Hearts.has(Player.real(s)); val file = s.src == "file"
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Pic(s.art, Modifier.size(54.dp), RoundedCornerShape(15.dp), 160); Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) { Text(s.title, style = Type.strong.copy(fontSize = Type.strong.fontSize * 1.06f), maxLines = 2, overflow = TextOverflow.Ellipsis); if (s.by.isNotEmpty()) Text(s.by, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Box(Modifier.padding(top = 12.dp, bottom = 6.dp).fillMaxWidth().height(1.dp).background(look.line))
        if (Room.guest) { if (s.isSong && !now) Option(Icons.Queue, "Add to the room’s queue") { Room.wish(s) } } else if (!now) { Option(Icons.Queue, "Play next") { Player.playNext(s) }; Option(Icons.Plus, "Add to queue") { Player.addLast(s) } }
        if (Together.fits(s) && (!Room.on || Room.host && !now)) Option(Icons.Person, if (Room.on) "Play it for both of you" else "Listen together") { Together.start(c, s) }
        if (s.isYt) Option(Icons.Wave, "Start radio from this song") { Player.radioFrom(s) }
        if (!now) Option(if (liked) Icons.HeartFull else Icons.Heart, if (liked) "Remove from liked" else "Like", liked) { Lists.like(Player.real(s)) }
        if (kept || Tunes.maySave(s)) Option(if (kept) Icons.Check else Icons.Save, if (kept) "Remove download" else if (Saved.busy.containsKey(s.key)) "Downloading…" else "Download", kept) { keep(s) }
        if (!s.live) Option(Icons.Library, "Add to playlist", close = false) { addToList(s) }
        s.byId?.let { id -> Option(Icons.Person, "Go to artist") { toPage(id) } }
        s.albumId?.let { id -> Option(Icons.Disc, "Go to album") { toPage(id) } }
        if (now && !s.live) Option(Icons.Speed, "Speed" + if (Player.speed != 1f) " · ${times(Player.speed)}" else "", close = false) { speedMenu() }
        if (now && s.isYt && Player.video) Option(Icons.Out, "Full screen") { Player.wide = true }
        if (!file) Option(Icons.Share, "Share") { main.launch { shareCard(c, Tunes.settle(s) ?: s) } }
        s.lic?.takeIf { it.startsWith("http") }?.let { l -> Option(Icons.Out, "Licence: ${Tunes.licenceName(l)}") { openOut(c, l) } }
        place?.takeIf { it.startsWith("music/mine/list-") }?.removePrefix("music/mine/list-")?.let { id ->
            val k = Lists.mine.firstOrNull { it.id == id }?.songs?.indexOfFirst { it.same(s) } ?: -1
            if (k >= 0) Option(Icons.Bin, "Remove from this playlist") { Lists.drop(id, k); Toast.say("Removed from this playlist") }
        }
        if (file) Option(Icons.Bin, "Remove from SAM") { if (s.same(Player.current)) { if (Player.queue.size > 1) Player.next() else Player.stop() }; Saved.remove(s); Toast.say("Removed. The original file is untouched.") }
        if (s.isSong && !s.live && !file) { if (Tunes.hides(s)) Option(Icons.Eye, "Show this song again") { Lists.blocked = Hidden.without(Lists.blocked, s); Toast.say("SAM may play this song again") } else Option(Icons.Hide, "Hide this song") { Player.hide(s); Toast.say("Hidden. Search for it to bring it back.") } }
        s.byId?.let { id -> Option(Icons.Ban, "Never play this artist") { Player.forgetArtist(id); Toast.say("${s.by.split(Regex(", | & "))[0].ifEmpty { "This artist" }} won’t come up again") } }
    }
}
internal fun keep(s: Item) { main.launch { Saved.toggle(s) } }
/** Opens an artist or album under the player. */
internal fun toPage(id: String) { Player.open = false; Nav.go("music/open/$id") }
private fun times(v: Float) = (if (v == v.toInt().toFloat()) "${v.toInt()}" else "$v") + "×"
internal fun openOut(c: Context, u: String) { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { Toast.say("No app on this phone opens this link.") } }

internal fun speedMenu() = Sheet.open {
    Text("Speed", style = Type.title); Spacer(Modifier.height(8.dp))
    for (v in listOf(.5f, .75f, 1f, 1.25f, 1.5f, 2f)) Option(Icons.Speed, if (v == 1f) "Normal" else times(v), v == Player.speed) { Player.changeSpeed(v); Toast.say(if (v == 1f) "Normal speed" else "${times(v)} speed") }
}
internal fun sleepMenu() = Sheet.open { SleepSheet() }
/** A begun minute counts as a whole one, as in the sleep timer itself. */
internal fun minutesTo(at: Long, now: Long) = maxOf(1L, (at - now + 59_999) / 60_000)
