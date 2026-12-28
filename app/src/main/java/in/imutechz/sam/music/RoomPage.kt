package `in`.imutechz.sam.music

import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.core.Account
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import android.os.SystemClock
import `in`.imutechz.sam.me.Calm
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Pop
import `in`.imutechz.sam.ui.SongRow
import `in`.imutechz.sam.ui.Spot
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.spot
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.launch

internal fun myName() = Me.now?.name?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.take(24)?.ifEmpty { null } ?: "You"

/** "Listen together": one picture that changes when a friend comes, and under it what the room needs. */
@Composable internal fun RoomPart() {
    val on = Room.on; val s = if (Room.host) Player.current else Room.beat?.song; val crowd = Room.crowd; val mate = Room.partner; val wears = remember(crowd) { dress(crowd.map { it.name }) }
    fun soul(p: Friendly?, name: String) = Soul(name, p?.let { wears.getOrNull(crowd.indexOf(it)) } ?: dress(listOf(myName()))[0], asleep = p != null && p.host && Room.away)
    val hue = if (on && s != null) hueOf(s.key) else if (on) hueOf(Room.code) else 0; val name = mate?.name ?: "your friend"
    // The host sees a friend finding the place too. An older SAM doesn’t tell, so after a while nobody is waited for.
    var soon by remember { mutableStateOf(false) }; LaunchedEffect(Room.cameAt) { if (Room.cameAt > 0) { soon = true; delay(maxOf(0L, 9000 - (SystemClock.elapsedRealtime() - Room.cameAt))) }; soon = false }
    val search = on && Player.playing && mate != null && (Room.syncing || Room.host && soon && !mate.step); val door = Room.waits
    // "In step" stays for a moment, then the song's name comes back.
    var just by remember { mutableStateOf(false) }; val was = remember { booleanArrayOf(false) }; LaunchedEffect(search) { if (was[0] && !search && mate != null) { just = true; delay(2600); just = false }; was[0] = search }
    Stage(soul(Room.mine, "You"), mate?.let { soul(it, it.name) }, hue, on && Player.playing && !Player.tuning && !search, Room.touch, "Heart. Tap to send one to $name, hold it to hold it together.", search = search, knock = door != null, onHold = Room::hold, onTap = Room::heart) {
        if (!on && Room.busy) Say("Making your room…", "One moment.")
        else if (!on) Outside(skies[0].back)
        else if (door != null) AtTheDoor(door, skies[hue].back)
        else if (search) Say("Getting in step…", if (Room.host) "$name finds your place in the song." else "The sound starts when you are both at the same moment.")
        else if (just) Say("In step", "You and $name hear the same moment now.")
        else Say(state(s?.title, name), if (mate == null) "" else feeling(name))
    }
    LaunchedEffect(on) { if (on) Together.seen() }
    if (on && door == null) { Spacer(Modifier.height(12.dp)); Inside() }
}
private fun state(title: String?, name: String) = when { !Room.open -> if (Room.who.isEmpty()) "Opening the room…" else "The line broke. Finding it again…"; Room.partner == null && Room.host -> "The other earphone is free"; Room.away -> "$name lost the line. The room waits."; Room.missing -> "This song doesn’t play here"; Room.still -> "Paused only for you"; title == null -> if (Room.host) "Play something for the two of you" else "$name chooses the music"; else -> title }
private fun feeling(name: String) = when { !Room.open -> if (Player.playing) "The song goes on meanwhile." else "One moment."; Room.missing -> "You are together again with the next one."; Room.touch.both -> "You are both holding on."; Room.touch.theirs.isNotEmpty() -> "$name holds the heart. Hold it too."; Room.touch.mine -> "$name can feel it now."; else -> "Hold the heart, $name feels it." }

/** I stand in front of a door that the host opens by hand. */
@Composable private fun ColumnScope.AtTheDoor(host: String, back: Color) {
    var long by remember { mutableStateOf(false) }; var times by remember { mutableIntStateOf(0) }; LaunchedEffect(host, times) { long = false; delay(20_000); long = true }
    Say(if (long) "Still waiting for $host" else "$host opens the door", if (long) "They may not have seen it yet." else "They got a note. You come in by yourself, just stay here."); Spacer(Modifier.height(18.dp))
    if (long) { Key("Knock again", Modifier.fillMaxWidth(), back = Color.White, ink = back) { Room.knock(); times++; Toast.say("$host was asked again") }; Spacer(Modifier.height(4.dp)) }
    Text("Go away from the door", Modifier.tap(shape = RoundedCornerShape(16.dp)) { Room.leave() }.padding(horizontal = 18.dp, vertical = 12.dp), style = Type.strong, color = Color.White)
}
@Composable private fun Outside(back: Color) {
    val scope = rememberCoroutineScope(); val c = LocalContext.current; val busy = Room.busy; var words by rememberSaveable { mutableStateOf("") }; val focus = LocalFocusManager.current
    fun enter(t: String) { val c = Room.codeIn(t); if (c == null) Toast.say("A room code has six letters or numbers.") else if (!Net.online) Toast.say("No internet. Try again when you are online.") else { focus.clearFocus(); words = ""; Room.join(c) } }
    Say("One pair of earphones for the two of you", "The same song at the same moment, however far apart."); Spacer(Modifier.height(18.dp))
    Key(if (busy) "One moment…" else "Make a room", Modifier.fillMaxWidth(), enabled = !busy, back = Color.White, ink = back) { Together.start(c, null) }
    Spacer(Modifier.height(18.dp)); Text("Or type your friend’s code", style = Type.small, color = Color.White); Spacer(Modifier.height(8.dp))
    // Six places for six signs. A whole link can be pasted too.
    BasicTextField(words, { t -> if (Room.codeIn(t) != null && t.length != 6) enter(t) else { words = t.filter { it.isLetterOrDigit() }.uppercase().take(6); if (words.length == 6) enter(words) } }, Modifier.fillMaxWidth().semantics { contentDescription = "Room code, six letters or numbers" }, singleLine = true, cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Transparent), textStyle = Type.body.copy(color = Color.Transparent, fontSize = 1.sp),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { enter(words) })) { field ->
        Box { Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp)) { for (k in 0..5) { val shape = RoundedCornerShape(15.dp); val next = k == words.length
            Box(Modifier.weight(1f).heightIn(min = 54.dp).background(lerp(back, Color(0xFF1A0610), .3f), shape).border(if (next) 2.dp else 1.dp, Color.White.copy(alpha = if (next) .95f else .4f), shape), Alignment.Center) { Text(words.getOrNull(k)?.toString() ?: "", style = Type.title, color = Color.White, maxLines = 1) } } }
            Box(Modifier.size(1.dp)) { field() } }
    }
}

@Composable private fun Inside() = Column {
    val code = Room.code ?: return@Column; val c = LocalContext.current; val alone = Room.who.size < 2; val clip = androidx.compose.ui.platform.LocalClipboardManager.current; val line = look.line
    // Whoever knocks stands on top: they wait for me.
    for (p in Room.knocks) key(p.id) { AtMyDoor(p) }
    // The code as a ticket for two, torn in the middle.
    Row(Modifier.fillMaxWidth().tap("Copy the code", shape = RoundedCornerShape(24.dp)) { clip.setText(androidx.compose.ui.text.AnnotatedString(code)); Toast.say("Code copied") }.background(look.card).drawWithCache {
        val r = 9.dp.toPx(); val dots = PathEffect.dashPathEffect(floatArrayOf(.1f, 8.dp.toPx())); val x = size.width / 2
        onDrawBehind { drawLine(line.copy(alpha = 1f).let { if (it == Color.White) Color(0x66FFFFFF) else it }, Offset(x, r * 1.6f), Offset(x, size.height - r * 1.2f), 3.dp.toPx(), StrokeCap.Round, dots) }
    }.border(1.dp, look.line, RoundedCornerShape(24.dp)).semantics(mergeDescendants = true) { contentDescription = "Room code " + code.toList().joinToString(" ") }.padding(vertical = 16.dp)) {
        for (half in code.chunked(3)) Box(Modifier.weight(1f), Alignment.Center) { Signs(half) }
    }
    Spacer(Modifier.height(10.dp)); Key("Send the link", Modifier.fillMaxWidth(), quiet = !alone, back = if (alone) look.main else look.card, icon = Icons.Share) { share(c, "I saved you an earphone. Listen with me in SAM, room code: $code", Room.linkOf(code)) }
    if (Room.host && alone && Pals.circle.friends.isNotEmpty()) { Spacer(Modifier.height(12.dp)); Column(Modifier.fillMaxWidth().background(look.card, RoundedCornerShape(24.dp)).border(1.dp, look.line, RoundedCornerShape(24.dp)).padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 8.dp)) { Text("Who listens with you?", Modifier.padding(start = 4.dp, bottom = 4.dp), style = Type.head); Faces() } }
    People(); if (Room.host) DoorChoice()
    // One queue for everybody. The host leads, friends add to it.
    val next = if (Room.host) Player.queue.drop(Player.at + 1) else Room.beat?.next.orEmpty(); val few = next.take(4)
    Spacer(Modifier.height(12.dp)); Column(Modifier.fillMaxWidth().background(look.card, RoundedCornerShape(24.dp)).border(1.dp, look.line, RoundedCornerShape(24.dp)).padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 10.dp)) {
        Text("Next in the room", Modifier.padding(start = 4.dp, bottom = 6.dp), style = Type.head)
        if (few.isEmpty()) Text(if (Room.host) "Nothing yet. Add songs, your friends can add some too." else "Nothing yet. Add the first song.", Modifier.padding(start = 4.dp, bottom = 8.dp), color = look.muted)
        few.forEachIndexed { k, x -> SongRow(x, few) { Player.jump(Player.at + 1 + k) } }
        Key("Add songs or a playlist", Modifier.fillMaxWidth().padding(top = 6.dp), quiet = true, icon = Icons.Plus) { bringToRoom() }
    }
    Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Key(if (Room.host) "Close room" else "Leave the room", Modifier.weight(1f), quiet = true, back = look.card) { if (Room.host) sure("Close the room?", "The music stops following you on your friends’ phones.", "Close") { Room.leave() } else { Room.leave(); if (Player.playing) Player.pause() } }
    }
}
/** The code's signs drop in one after the other when the room is ready. */
@Composable private fun Signs(half: String) = Row { half.forEachIndexed { k, x -> val come = remember(half) { Animatable(if (Calm.scaleFactor == 0f) 1f else 0f) }; LaunchedEffect(half) { delay(60L * k); come.animateTo(1f, spring(.55f, 380f)) }
    Text(x.toString(), Modifier.graphicsLayer { alpha = come.value.coerceIn(0f, 1f); translationY = (1 - come.value) * -18.dp.toPx() }.padding(horizontal = 2.dp), style = Type.big, maxLines = 1) } }
/** Somebody at my door: let in, or not now. */
@Composable private fun AtMyDoor(p: Friendly) = Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).background(look.card, RoundedCornerShape(24.dp)).border(2.dp, look.main, RoundedCornerShape(24.dp)).padding(14.dp)) {
    val knock = remember { Animatable(0f) }; if (Calm.scaleFactor > 0f) LaunchedEffect(p.id) { repeat(3) { repeat(2) { knock.animateTo(1f, tween(90)); knock.animateTo(0f, tween(150)) }; delay(900) } }
    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.graphicsLayer { translationX = knock.value * 7.dp.toPx(); rotationZ = knock.value * 7 }) { PalFace(p.name, 54.dp) }; Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("${p.name} is at the door", style = Type.strong); Text(if (p.friend) "Your friend" else if (p.uid.isNotEmpty()) p.uid else "Has your link", style = Type.small, color = look.muted) } }; Spacer(Modifier.height(11.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Key("Not now", Modifier.weight(1f), quiet = true) { Room.answer(p, false) }; Key("Let in", Modifier.weight(1f)) { Room.answer(p, true) } }
}
/** Everybody in the room, and what they can be asked. */
@Composable private fun People() { val l = Room.crowd.filter { it != Room.mine }; if (l.isEmpty()) return; val friends = Pals.circle.friends.map { it.uid }.toSet(); val scope = rememberCoroutineScope()
    Spacer(Modifier.height(12.dp)); Column(Modifier.fillMaxWidth().animateContentSize().background(look.card, RoundedCornerShape(24.dp)).border(1.dp, look.line, RoundedCornerShape(24.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        for (p in l) key(p.id) { var asked by remember { mutableStateOf(false) }; val asks = Pals.circle.asks.firstOrNull { it.uid == p.uid }; val mine = p.uid.isNotEmpty() && p.uid in friends
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) { PalFace(p.name, 46.dp); Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) { Text(p.name, style = Type.strong, maxLines = 1, overflow = TextOverflow.Ellipsis); val sub = listOfNotNull(if (p.host) "Leads the music" else if (p.step) "In step" else null, if (mine) "Friend" else null).joinToString(" · "); if (sub.isNotEmpty()) Text(sub, style = Type.small, color = look.muted, maxLines = 1) }
                // Both must want it. When the other one asked already, my tap is the answer.
                if (p.uid.isNotEmpty() && !mine) Box(Modifier.heightIn(min = 44.dp).tap("Be friends with ${p.name}", enabled = !asked, shape = RoundedCornerShape(22.dp)) { if (Account.user == null) Linked.open(p.uid, "", p.name) else { asked = true; scope.launch { if (Pals.befriend(Pal(p.uid, p.name))) Room.nudge(p) else asked = false } } }.background(if (asks != null) look.main else look.soft).padding(horizontal = 15.dp, vertical = 10.dp), Alignment.Center) { Text(if (asked) "Asked" else if (asks != null) "Yes, friends" else "Be friends", style = Type.strong.copy(fontSize = Type.small.fontSize), color = if (asks != null) Color.White else look.ink, maxLines = 1) }
                if (Room.host) RoundKey(Icons.Close, "Take ${p.name} out of the room", icon = 17.dp, tint = look.muted) { sure("Take ${p.name} out?", "The music stops following you on their phone. After that new people have to ask before they come in.", "Take out") { Room.takeOut(p) } } } }
    }
}
private val doors = listOf(Triple("open", "Everybody", "Whoever has the link or the code comes straight in."), Triple("friends", "Friends", "Only your friends in SAM can come in."), Triple("ask", "I decide", "People knock, and you let them in."))
/** The host's door. */
@Composable private fun DoorChoice() { val signed = Account.user != null; val l = if (signed) doors else doors.filter { it.first != "friends" }
    Spacer(Modifier.height(12.dp)); Column(Modifier.fillMaxWidth().background(look.card, RoundedCornerShape(24.dp)).border(1.dp, look.line, RoundedCornerShape(24.dp)).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
        Text("Who can come in", style = Type.head); Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for ((k, name, _) in l) Chip(name, Room.door == k) { if (Room.door != k) Room.door(k) } }
        Spacer(Modifier.height(9.dp)); Text(doors.first { it.first == Room.door }.third, style = Type.small, color = look.muted)
    }
}

/** The friend's face on the cover of the big player. A tap sends a small heart, a long press holds on to them: then a ring closes around the face, and it closes its eyes when they hold on too. */
@Composable internal fun RoomFace(modifier: Modifier) {
    val mate = Room.partner ?: return; val t = Room.touch; val at = remember { Spot() }; val near by androidx.compose.animation.core.animateFloatAsState(if (t.mine) 1f else 0f, androidx.compose.animation.core.tween(420), label = "mine"); val warm by androidx.compose.animation.core.animateFloatAsState(if (t.theirs.isNotEmpty()) 1f else 0f, androidx.compose.animation.core.tween(420), label = "theirs")
    val crowd = Room.crowd; val wears = remember(crowd) { dress(crowd.map { it.name }) }; val mine = wears.getOrNull(crowd.indexOf(Room.mine))?.skin ?: Color.White; val wear = wears.getOrNull(crowd.indexOf(mate)) ?: return
    val seen = remember { intArrayOf(t.got, t.sent) }; val view = LocalView.current; LaunchedEffect(t.got, t.sent) { if (t.got != seen[0]) { Pop.hearts(at, wear.skin); if (Player.open) view.feel(false) } else if (t.sent != seen[1]) { Pop.hearts(at, mine); if (Player.open && Calm.scaleFactor == 0f) view.feel(false) }; seen[0] = t.got; seen[1] = t.sent }; Heartbeat(t, Player.open)
    Canvas(modifier.spot(at).size(60.dp).background(Color(0xFF1D1C22), CircleShape).semantics { contentDescription = "${mate.name}. Tap to send a heart, hold to hold on together."; role = Role.Button; onClick { Room.heart(); true } }.press(Room::hold, Room::heart)) {
        person(Offset(size.width / 2, size.height * .56f), size.width * .27f, wear, null, Feel(if (Player.playing) 1f else .3f, warm), -6f * warm, 1)
        if (near > 0f) { val w = 3.dp.toPx(); drawArc(mine, -90f, 360 * near, false, Offset(w / 2, w / 2), androidx.compose.ui.geometry.Size(size.width - w, size.height - w), style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = StrokeCap.Round)) }
    }
}
