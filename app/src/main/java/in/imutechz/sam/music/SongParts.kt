package `in`.imutechz.sam.music

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.clock
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.songMenu
import `in`.imutechz.sam.ui.Bars
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.GhostRows
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun songCount(n: Int) = "$n ${if (n == 1) "song" else "songs"}"
internal fun times(n: Int) = when (n) { 1 -> "Played once"; 2 -> "Played twice"; else -> "Played $n times" }
/** A name for each line of a list, also when the same song is in it twice. */
internal fun lineKeys(songs: List<Item>): List<String> { val met = HashMap<String, Int>(); return songs.map { s -> val n = met.merge(s.key, 1, Int::plus) ?: 1; if (n == 1) s.key else "${s.key}#$n" } }

/** Something made from saved values. It is made away from the screen, again whenever [keys] of the [Store] change; null only before the first time. */
@Composable internal fun <T> worked(vararg keys: String, make: () -> T): T? {
    val seen = keys.map { Store[it] }
    return produceState<T?>(null, seen) { value = withContext(Dispatchers.Default) { make() } }.value
}

/** The top of a list's page: its picture, what it is, its name, and the keys below. */
@Composable internal fun Lead(art: String, kind: String, title: String, sub: String = "", round: Boolean = false, onSub: (() -> Unit)? = null, keys: @Composable FlowRowScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = Side).padding(top = 4.dp, bottom = 16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Pic(art, Modifier.size(128.dp), if (round) CircleShape else RoundedCornerShape(26.dp), 544); Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(kind, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(title, Modifier.padding(vertical = 2.dp).semantics { heading() }, style = Type.title, maxLines = 4, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, if (onSub != null) Modifier.tap(shape = RoundedCornerShape(10.dp), onClick = onSub).heightIn(min = 44.dp).padding(vertical = 12.dp) else Modifier, style = Type.small, color = if (onSub != null) look.link else look.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    Spacer(Modifier.height(16.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = keys)
}
@Composable internal fun PlayKeys(songs: List<Item>) {
    LeadKey("Play", Icons.Play, main = true) { Player.play(songs, 0, whole = true) }
    LeadKey("Shuffle", Icons.Shuffle) { Player.play(songs.shuffled(), 0, whole = true) }
}
@Composable internal fun LeadKey(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, main: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val ink = if (main) Color.White else look.ink
    Row(Modifier.defaultMinSize(minHeight = 48.dp).tap(enabled = enabled, shape = RoundedCornerShape(24.dp), onClick = onClick).background(if (main) look.main else look.card).border(1.dp, if (main) Color.Transparent else look.line, RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 9.dp), Arrangement.Center, Alignment.CenterVertically) {
        Ico(icon, 20.dp, ink); Spacer(Modifier.width(8.dp)); Text(text, style = Type.strong.copy(fontSize = 15.sp), color = ink, maxLines = 1)
    }
}
@Composable internal fun LeadRound(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean = false, onClick: () -> Unit) =
    RoundKey(icon, label, Modifier.border(1.dp, if (on) Color.Transparent else look.line, CircleShape), 48.dp, 21.dp, if (on) Color.White else look.ink, if (on) look.main else look.card, onClick = onClick)

/** The grey shape of a list's page. */
@Composable internal fun GhostPage() = Column(Modifier.fillMaxWidth()) {
    Row(Modifier.padding(horizontal = Side).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Ghost(Modifier.size(128.dp), RoundedCornerShape(26.dp)); Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(11.dp)) { Ghost(Modifier.fillMaxWidth(.44f).height(14.dp)); Ghost(Modifier.fillMaxWidth(.9f).height(26.dp)); Ghost(Modifier.fillMaxWidth(.62f).height(14.dp)) }
    }
    Spacer(Modifier.height(88.dp)); GhostRows(6)
}

/** A song line without SongRow's fixed parts: [lead] stands before the name, [sub] replaces the second line. */
@Composable internal fun TrackRow(s: Item, sub: String, modifier: Modifier = Modifier, lead: @Composable () -> Unit, end: (@Composable () -> Unit)? = { RoundKey(Icons.Dots, "More about ${s.title}", tint = look.muted) { songMenu(s) } }, chosen: Boolean = false, onLong: (() -> Unit)? = { songMenu(s) }, onClick: () -> Unit) {
    val on = Player.plays(s)
    Row(modifier.fillMaxWidth().tap(shape = RoundedCornerShape(18.dp), onLong = onLong, onClick = onClick).background(if (chosen) look.soft2 else look.card).border(1.dp, look.line, RoundedCornerShape(18.dp)).heightIn(min = 60.dp).padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        lead(); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(s.title, style = Type.strong, color = if (on) look.link else look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis); if (sub.isNotEmpty()) Text(sub, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        end?.invoke()
    }
}
/** The number of a song on its album, or the dancing bars while it plays. */
@Composable internal fun TrackNumber(s: Item, n: Int) = Box(Modifier.width(34.dp), Alignment.Center) {
    if (!Player.plays(s)) Text("$n", style = Type.small, color = look.muted, textAlign = TextAlign.Center, maxLines = 1)
    else if (Player.tuning) CircularProgressIndicator(Modifier.size(20.dp), look.link, 2.dp) else Bars(tint = look.link)
}
internal fun subOf(s: Item, by: String = s.by) = listOfNotNull(by.ifEmpty { null }, clock(s.d).takeIf { s.d > 0 && !s.live }).joinToString(" · ")

internal fun queueAll(songs: List<Item>, name: String = "") { if (songs.isEmpty()) return; if (Room.guest) return Room.wish(songs, name); if (Player.current == null) return Player.play(songs, 0, false); songs.forEach(Player::addLast); Toast.say("Added ${songCount(songs.size)} to the queue") }
internal fun nextAll(songs: List<Item>) { if (songs.isEmpty()) return; if (Room.guest) return Room.wish(songs, ""); if (Player.current == null) return Player.play(songs, 0, false); songs.reversed().forEach(Player::playNext); Toast.say(if (songs.size == 1) "Plays next" else "${songCount(songs.size)} play next") }
internal fun share(c: Context, title: String, url: String) { runCatching { c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, "$title\n$url"), "Share")) }.onFailure { Toast.say("Couldn’t open the share menu.") } }
