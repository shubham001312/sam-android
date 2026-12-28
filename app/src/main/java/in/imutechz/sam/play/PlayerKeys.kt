package `in`.imutechz.sam.play

import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.music.Together
import `in`.imutechz.sam.music.Room
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay

@Composable internal fun Keys(low: Boolean) = Row(Modifier.fillMaxWidth().padding(top = if (low) 2.dp else 6.dp, bottom = if (low) 12.dp else 18.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Way(Icons.Shuffle, "Shuffle", Player.shuffle) { Player.flipShuffle() }
    RoundKey(Icons.Prev, "Previous song", size = 52.dp, icon = 29.dp, tint = Color.White) { Player.prev() }
    val side = if (low) 66.dp else 76.dp
    Box(Modifier.size(side + 14.dp).background(Color(0x2BFFFFFF), CircleShape), Alignment.Center) {
        Box(Modifier.size(side).tap(if (Player.playing) "Pause" else "Play", shape = CircleShape) { Player.toggle() }.background(Color.White, CircleShape), Alignment.Center) { Ico(if (Player.playing) Icons.Pause else Icons.Play, 37.dp, Night) }
        if (Player.tuning) CircularProgressIndicator(Modifier.size(side + 14.dp), Color.White, 4.dp)
    }
    RoundKey(Icons.Next, "Next song", size = 52.dp, icon = 29.dp, tint = Color.White) { Player.next() }
    Way(Icons.Repeat, "Repeat", Player.repeat != "off", if (Player.repeat == "one") "1" else null, when (Player.repeat) { "all" -> "the list"; "one" -> "this song"; else -> "off" }) { Player.turnRepeat() }
}
/** Shuffle and repeat: a dot below says that it is on. */
@Composable private fun Way(icon: ImageVector, label: String, on: Boolean, mark: String? = null, state: String = if (on) "on" else "off", onClick: () -> Unit) = Box(Modifier.size(52.dp).semantics { stateDescription = state }.tap(label, shape = CircleShape, onClick = onClick), Alignment.Center) {
    Ico(icon, 23.dp, if (on) Color.White else Color(0xA6FFFFFF)); if (on) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(5.dp).background(Color(0xFFFF8BB8), CircleShape))
    if (mark != null) Text(mark, Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 8.dp), style = Type.strong.copy(fontSize = 11.sp, lineHeight = 13.sp), color = Color.White)
}
@Composable internal fun Tools(tab: String, tall: Dp, onTab: (String) -> Unit) = Row(Modifier.fillMaxWidth().background(Color(0x24FFFFFF), RoundedCornerShape(24.dp)).border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(24.dp)).padding(5.dp)) {
    val at = Player.sleepAt; val left by produceState(0, at) { while (at > 0) { value = minutesTo(at, System.currentTimeMillis()).toInt(); delay(10_000) } }
    Tool(Icons.Queue, "Up next", tab == QUEUE, tall) { onTab(if (tab == QUEUE) SONG else QUEUE) }; Tool(Icons.Words, "Lyrics", tab == WORDS, tall) { onTab(if (tab == WORDS) SONG else WORDS) }
    // Hearing a song is the moment to think of somebody.
    val c = LocalContext.current; val s = Player.current; if (Room.on || s != null && Together.fits(s)) Tool(Icons.Person, if (Room.on) "Room" else "Duet", Room.on, tall) { if (Room.on) { Player.open = false; Nav.go("music/duet") } else Together.start(c, s) }
    if (Tone.fits(Player.current)) Tool(Icons.Sound, "Sound", false, tall) { soundMenu() }
    Tool(Icons.Moon, if (at > 0 && left > 0) "$left min" else "Sleep", at != 0L, tall) { sleepMenu() }
}
@Composable private fun androidx.compose.foundation.layout.RowScope.Tool(icon: ImageVector, name: String, on: Boolean, tall: Dp, onClick: () -> Unit) = Column(Modifier.weight(1f).semantics { selected = on }.tap(role = Role.Tab, shape = RoundedCornerShape(19.dp), onClick = onClick).background(if (on) Color(0x38FFFFFF) else Color.Transparent).heightIn(min = tall).padding(vertical = 5.dp), Arrangement.Center, Alignment.CenterHorizontally) {
    Ico(icon, 22.dp, Color.White); Spacer(Modifier.height(3.dp)); Text(name, style = Type.small.copy(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = Type.strong.fontWeight), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
