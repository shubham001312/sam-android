package `in`.imutechz.sam.play

import `in`.imutechz.sam.music.RoomFace
import `in`.imutechz.sam.music.Room
import `in`.imutechz.sam.music.savedKeys
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.music.Tunes
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.LocalLook
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap

internal const val SONG = "song"; internal const val QUEUE = "queue"; internal const val WORDS = "words"
internal val Night = Color(0xFF1D1C22); private val Pink = Color(0xFFEC3F83)

/** How far the big player is pulled down, in pixels. The page under it is only drawn when some of it can be seen. */
internal var playerPulled by mutableFloatStateOf(0f); private set
/** The big player. It is dark in every look, with the cover's colours behind it. Pull it down to close. */
@Composable fun PlayerSheet() {
    val last = remember { arrayOf(Player.current) }; val s = Player.current ?: last[0] ?: return; SideEffect { last[0] = s }
    var tab by remember { mutableStateOf(SONG) }; BackHandler(tab != SONG) { tab = SONG }
    val l = look; val dark = remember(l) { l.let { it.copy(dark = true, card = Color(0x1CFFFFFF), ink = Color.White, muted = Color(0xFFDCD7EA), link = lerp(Color.White, it.main, .42f), soft = Color(0x1FFFFFFF), soft2 = Color(0x38FFFFFF), line = Color(0x24FFFFFF)) } }
    var tall by remember { mutableFloatStateOf(1f) }; val pull = rememberDraggableState { d -> playerPulled = maxOf(0f, playerPulled + d) }
    // Opened again while it was still sliding away: it goes back up.
    LaunchedEffect(Player.open) { if (Player.open && playerPulled > 0) animate(playerPulled, 0f, animationSpec = spring(.9f, 420f)) { n, _ -> playerPulled = n } }
    DisposableEffect(Unit) { onDispose { playerPulled = 0f } }
    CompositionLocalProvider(LocalLook provides dark, LocalContentColor provides Color.White) {
        Box(Modifier.fillMaxSize().graphicsLayer { val y = playerPulled; tall = size.height; translationY = y; if (y > 0) { clip = true; shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp) } }
            .draggable(pull, Orientation.Vertical, onDragStopped = { v -> if (playerPulled > tall * .2f || v > 1300 && playerPulled > 0) Player.open = false else animate(playerPulled, 0f, animationSpec = spring(.9f, 420f)) { n, _ -> playerPulled = n } })) {
            Glow(s)
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)), Alignment.TopCenter) {
                val lying = maxWidth > maxHeight && maxHeight < 560.dp; val low = maxHeight < 700.dp; val film = s.isYt && Player.video
                if (lying) Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), Arrangement.spacedBy(22.dp)) {
                    Box(Modifier.weight(.85f).fillMaxHeight().padding(vertical = 12.dp), Alignment.Center) { if (film) Film(s, Modifier.fillMaxWidth(), 0.dp) else { Covers(s, Modifier.fillMaxSize()); if (Room.on) RoomFace(Modifier.align(Alignment.BottomEnd).padding(10.dp)) } }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Top(s, tab)
                        when (tab) {
                            SONG -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.Center) { if (s.isYt) Kind(Modifier.align(Alignment.CenterHorizontally)); Name(s, true); Seek(s); Keys(true) }
                            QUEUE -> QueuePane(Modifier.weight(1f)); else -> LyricsPane(s, Modifier.weight(1f))
                        }
                        Tools(tab, 44.dp) { tab = it }; Spacer(Modifier.height(8.dp))
                    }
                } else Column(Modifier.widthIn(max = 474.dp).fillMaxSize().padding(start = 22.dp, end = 22.dp, bottom = 12.dp)) {
                    Top(s, tab)
                    if (s.isYt && tab == SONG) Kind(Modifier.padding(top = 4.dp).align(Alignment.CenterHorizontally))
                    if (film) { if (tab == SONG) Spacer(Modifier.weight(1f)); Film(s, Modifier.fillMaxWidth(), 200.dp); if (tab == SONG) Spacer(Modifier.weight(1f)) }
                    else if (tab == SONG) Box(Modifier.weight(1f).padding(top = 14.dp, bottom = if (low) 12.dp else 20.dp)) { Covers(s, Modifier.fillMaxSize()); if (Room.on) RoomFace(Modifier.align(Alignment.BottomEnd).padding(10.dp)) }
                    when (tab) { SONG -> Name(s, low); QUEUE -> QueuePane(Modifier.weight(1f).padding(top = 8.dp)); else -> LyricsPane(s, Modifier.weight(1f).padding(top = 8.dp)) }
                    Seek(s); Keys(low); Tools(tab, if (low) 50.dp else 56.dp) { tab = it }
                }
            }
        }
    }
}

@Composable private fun Top(s: Item, tab: String) = Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
    RoundKey(Icons.Down, "Close the player", Modifier.graphicsLayer { translationX = -10.dp.toPx() }, 46.dp) { Player.open = false }
    val from = if (s.live) "Live radio" else s.album.orEmpty()
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (tab != SONG) s.title else if (Room.on) (if (Room.host) "Your room · ${Room.who.size}" else "With ${Room.hostName}") else "Now playing", Modifier.semantics { heading() }, style = Type.strong, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (from.isNotEmpty()) Text(from, style = Type.small.copy(fontSize = 13.sp), color = Color(0xFFE4DEFC), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
    RoundKey(Icons.Dots, "More about this song", Modifier.graphicsLayer { translationX = 10.dp.toPx() }, 46.dp) { songMenu(s) }
}
/** Audio shows the cover, Video shows YouTube's picture. */
@Composable private fun Kind(modifier: Modifier) = Row(modifier.background(Color(0x26FFFFFF), RoundedCornerShape(26.dp)).border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(26.dp)).padding(4.dp)) {
    for (film in booleanArrayOf(false, true)) { val on = Player.video == film; Box(Modifier.semantics { selected = on }.tap(role = Role.Tab, shape = RoundedCornerShape(22.dp)) { Player.showVideo(film) }.background(if (on) Color.White else Color.Transparent).heightIn(min = 44.dp).widthIn(min = 92.dp).padding(horizontal = 16.dp), Alignment.Center) { Text(if (film) "Video" else "Audio", style = Type.strong.copy(fontSize = 15.sp), color = if (on) Night else Color.White, maxLines = 1) } }
}

/** The title has the whole width, so long words fit with large text too. The keys stand beside the singer. */
@Composable private fun Name(s: Item, low: Boolean) = Column(Modifier.fillMaxWidth().padding(bottom = if (low) 0.dp else 4.dp)) {
    Text(s.title, style = Type.title.copy(fontSize = if (low) 21.sp else 25.sp, lineHeight = if (low) 25.sp else 29.sp), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
        val id = s.byId
        Box(Modifier.weight(1f)) { if (s.by.isNotEmpty()) Text(s.by, (if (id != null) Modifier.tap(shape = RoundedCornerShape(10.dp)) { toPage(id) } else Modifier).padding(vertical = 8.dp), style = Type.body, color = Color(0xFFEAE4FF), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        if (Tunes.maySave(s) || s.key in savedKeys()) KeepKey(s); if (!s.live) { ListKey(s); LikeKey(s) }
    }
}
