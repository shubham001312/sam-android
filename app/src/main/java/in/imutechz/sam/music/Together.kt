package `in`.imutechz.sam.music

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.ui.chalk
import `in`.imutechz.sam.ui.chalkRound
import `in`.imutechz.sam.ui.pens
import `in`.imutechz.sam.ui.specks
import `in`.imutechz.sam.ui.wall
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The quick way to listen with somebody: one tap on a song makes the room, plays the song in it and asks who should come. */
internal object Together {
    private const val SEEN = "roomSeen"
    /** Somebody who never was in a room sees the bigger card. */
    val known get() = Store[SEEN] != null
    fun seen() { if (!known) Store[SEEN] = "1" }
    /** Songs everybody can open. */
    fun fits(s: Item) = s.isSong && !s.live && s.src != "file" && !s.id.startsWith("apple-")

    fun start(c: Context, s: Item?) = main.launch {
        if (!Net.online) { Toast.say("No internet. Try again when you are online."); return@launch }
        Player.open = false; Nav.go("music/duet")
        if (Room.guest) { if (s != null) Room.wish(s); return@launch }
        // Still in front of somebody's door: a room of my own is a goodbye there.
        if (Room.waits != null) Room.leave(); Linked.done()
        // The song first: it loads while the room is made.
        if (s != null) { if (!s.same(Player.current)) if (s.isYt) Player.radio(s, show = false) else Player.play(listOf(s), 0, show = false) else if (!Player.playing) Player.resume() }
        if (!Room.on && !Room.make()) { Toast.say(if (Net.online) "Couldn’t make a room. Try again in a moment." else "No internet. Try again when you are online."); return@launch }
        if (Room.who.size < 2) whoComes(c)
    }
    /** Friends one tap away, everybody else by the link. Without friends the link goes out at once. */
    fun whoComes(c: Context) { val code = Room.code ?: return; if (Pals.circle.friends.isEmpty()) return link(c, code)
        Sheet.open {
            Text("Who listens with you?", style = Type.title); Spacer(Modifier.height(4.dp)); Text("They get a note. One tap and they hear your song.", color = look.muted); Spacer(Modifier.height(14.dp))
            Faces(); Spacer(Modifier.height(16.dp)); Key("Send the link to somebody else", Modifier.fillMaxWidth(), quiet = true, icon = Icons.Share) { Sheet.close(); link(c, code) }
        } }
    fun link(c: Context, code: String) = share(c, "I saved you an earphone. Listen with me in SAM, room code: $code", Room.linkOf(code))
}

/** Friends as faces. A tap calls one into the room. */
@Composable internal fun Faces() {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) { for (p in Pals.circle.friends) { val here = Room.who.any { it.uid == p.uid }; val asked = Room.code != null && Pals.called[p.uid] == Room.code
        Column(Modifier.width(78.dp).tap("Invite ${p.name}", enabled = !here && !asked, shape = RoundedCornerShape(20.dp)) { Pals.call(p.uid, p.first) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box { PalFace(p.name, 58.dp); if (here || asked) Box(Modifier.align(Alignment.BottomEnd).size(22.dp).background(look.main, CircleShape).border(2.dp, look.card, CircleShape), Alignment.Center) { Ico(Icons.Check, 12.dp, Color.White) } }
            Text(p.first, style = Type.strong.copy(fontSize = Type.small.fontSize), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center); Text(if (here) "Here" else if (asked) "Called" else "Invite", style = Type.small, color = if (here || asked) look.muted else look.link, maxLines = 1)
        } } }
}

/**
 * Listening together, high up on the music page, while something is going on: a friend who calls, or the open room. Otherwise nothing is here: new people hear of it from the announcement (me/Announce.kt).
 * A still picture: it costs nothing while the page moves.
 */
@Composable internal fun TogetherCard() {
    val call = Pals.circle.calls.firstOrNull { it.code.isNotEmpty() && it.code != Room.code }; val mate = Room.partner?.name; val on = Room.on; if (!on && call == null) return
    val friend = call?.first ?: mate ?: Pals.circle.friends.firstOrNull()?.first
    val title = when { call != null -> "${call.first} saved you an earphone"; mate != null -> "You and $mate"; else -> "Your room is open" }
    val words = when { call != null -> "Tap and you hear the same song."; mate != null -> "The same song at the same moment."; else -> "Send the code ${Room.code?.chunked(3)?.joinToString(" ") ?: ""} to a friend." }
    val sky = skies[if (on) hueOf(Room.code) else 0]
    Row(Modifier.padding(horizontal = Side).padding(top = 18.dp).fillMaxWidth().tap(title, shape = RoundedCornerShape(28.dp)) { if (call != null) Pals.enter(call.code) else Nav.go("music/duet") }.paper(sky).heightIn(min = 112.dp).padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.title, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(4.dp)); Text(words, style = Type.small, color = Color.White.copy(alpha = .92f), maxLines = 4, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(11.dp)); Box(Modifier.background(Color.White, RoundedCornerShape(18.dp)).padding(horizontal = 15.dp, vertical = 7.dp)) { Text(if (call != null) "Join" else "Open the room", style = Type.strong.copy(fontSize = Type.small.fontSize), color = sky.back, maxLines = 1) }
        }
        Spacer(Modifier.width(8.dp)); Two(myName(), friend, Modifier.size(132.dp, 104.dp))
    }
}
/** The chalk paper of the room, behind anything. Its grain is made beside the screen. */
@Composable internal fun Modifier.paper(sky: Sky, round: androidx.compose.ui.unit.Dp = 28.dp): Modifier { val den = LocalDensity.current; var size by remember { mutableStateOf(IntSize.Zero) }
    val brush by produceState<ShaderBrush?>(null, sky, size) { if (size.width > 0) value = withContext(Dispatchers.Default) { wall(size.width, size.height, den, sky.back, sky.blush, specks(260, 11)) } }
    return onSizeChanged { size = it }.clip(RoundedCornerShape(round)).drawWithCache { onDrawBehind { drawRect(sky.back); brush?.let { drawRect(it) } } } }
/** Two faces with one pair of earphones. Without a [friend] the second one is still a dotted place. */
@Composable internal fun Two(me: String, friend: String?, modifier: Modifier) { val (a, b) = remember(me, friend) { dress(listOf(me, friend ?: "?")).let { it[0] to it[1] } }
    Canvas(modifier.semantics { contentDescription = "" }.drawWithCache {
        val x = size.width; val h = size.height; val p = h * .255f; val w = h * .038f; val pens = pens(w); val y = h * .36f; val la = Offset(p * 1.12f, y); val lb = Offset(x - p * 1.12f, y); val ea = Offset(la.x + p * .97f, y); val eb = Offset(lb.x - p * .97f, y); val c = Offset(x * .5f, h * .72f); val s = h * .17f
        val line = Path().also { wire(it, ea, eb, c, s, h * .3f, 0f, .5f) }; val heart = Path().apply { moveTo(c.x, c.y + .9f * s); heartLine(c, s); close() }; val ring = chalkRound(lb, p * .96f)
        onDrawBehind { drawPath(heart, Color(0xFFFF6F91)); chalk(line, w, Color.White, pens); person(la, p, a, null, Feel(1f, .4f), 4f, 1); if (friend != null) person(lb, p, b, null, Feel(1f, .4f), -4f, -1) else chalk(ring, w * .8f, Color.White.copy(alpha = .85f), pens) }
    }) {}
}
