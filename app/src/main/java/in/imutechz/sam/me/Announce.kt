package `in`.imutechz.sam.me

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.music.today
import `in`.imutechz.sam.music.Desk
import `in`.imutechz.sam.music.Linked
import `in`.imutechz.sam.music.Pals
import `in`.imutechz.sam.music.Room
import `in`.imutechz.sam.music.Together
import `in`.imutechz.sam.music.Two
import `in`.imutechz.sam.music.myName
import `in`.imutechz.sam.music.paper
import `in`.imutechz.sam.music.skies
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Type
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

/** What SAM's owner wants everybody to know. Written, switched on and off in the admin; the server sends at most one. [every]: once, day, or start (each time SAM opens). */
@Serializable internal data class Say(val id: String = "", val title: String = "", val text: String = "", val key: String = "", val go: String = "", val every: String = "once", val pic: String? = null)

private object Said {
    private const val KEPT = "said"
    /** One card for each time SAM is opened, however often the screen is turned. */
    var now = false
    fun due(s: Say): Boolean { val (id, day) = Store[KEPT]?.split('|')?.takeIf { it.size == 2 } ?: listOf("", "")
        // Who has been in a room knows already.
        if (s.go == TOGETHER && s.every == "once" && Together.known) return false
        return s.every == "start" || id != s.id || s.every == "day" && day != "${today()}" }
    fun mark(s: Say) { now = true; Store[KEPT] = "${s.id}|${today()}" }
    const val TOGETHER = "music/duet"
}
/** Something else has the person's eyes: the first pages, the player, a panel, a room, a friend's link. */
private fun busy() = Me.now == null || Nav.here.path !in Nav.roots || Nav.here.path == "welcome" || Player.open || Player.floating || !Player.seen || Sheet.content != null || Desk.work != null || Room.on || Linked.link != null

/** The announcement: one card in the middle of the screen a moment after SAM opened. The cross, Back or a tap beside it closes it. */
@Composable internal fun Announcement() {
    var x by remember { mutableStateOf<Pair<Say, ImageBitmap?>?>(null) }
    LaunchedEffect(Unit) { if (Said.now) return@LaunchedEffect; delay(2200); val w = Promos.word() ?: (if (`in`.imutechz.sam.BuildConfig.DEBUG) Say("0000000000000001", "Listen together", "You press play, and a friend far away hears the same song at the same moment.", "Show me", "music/duet") to null else null) ?: return@LaunchedEffect; if (!Said.due(w.first)) return@LaunchedEffect
        var calm = 0; while (calm < 2) { calm = if (busy()) 0 else calm + 1; delay(500) }; if (!Said.now) { Said.mark(w.first); Promos.saw(w.first.id); x = w } }
    // A note or a link that leads somewhere else comes first.
    val here = Nav.here.path; val on = remember(x) { Nav.here.path }; LaunchedEffect(here, x) { if (x != null && here != on) x = null }
    x?.let { (s, pic) -> val c = LocalContext.current; Card(s, pic, { x = null }) { x = null; Promos.tapped(s.id); if (s.go.startsWith("https://")) Account.browse(c, s.go) else if (Regex("[\\w/-]{1,80}").matches(s.go)) Nav.go(s.go) } }
}
@Composable private fun Card(s: Say, pic: ImageBitmap?, close: () -> Unit, go: () -> Unit) = Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
    val come = remember { Animatable(0f) }; LaunchedEffect(Unit) { come.animateTo(1f, tween(420, easing = CubicBezierEasing(.3f, 1.35f, .5f, 1f))) }
    Box(Modifier.padding(horizontal = 26.dp, vertical = 30.dp).widthIn(max = 380.dp).fillMaxWidth().graphicsLayer { val p = come.value; scaleX = .88f + .12f * p; scaleY = scaleX; alpha = (p * 2).coerceIn(0f, 1f) }.paper(skies[0], 32.dp)) {
        // On a small screen with large letters the words scroll and the key stays in sight.
        val low = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 640
        Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 22.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(top = if (low) 26.dp else 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (pic != null) Image(pic, null, Modifier.size(150.dp).clip(RoundedCornerShape(28.dp)), contentScale = ContentScale.Crop) else Two(myName(), Pals.circle.friends.firstOrNull()?.first, if (low) Modifier.size(150.dp, 114.dp) else Modifier.size(226.dp, 172.dp))
            Spacer(Modifier.height(14.dp)); Text(s.title, style = Type.big, color = Color.White, textAlign = TextAlign.Center)
            if (s.text.isNotBlank()) { Spacer(Modifier.height(7.dp)); Text(s.text, color = Color.White.copy(alpha = .95f), textAlign = TextAlign.Center) } }
            Spacer(Modifier.height(if (low) 14.dp else 20.dp)); Key(s.key.ifBlank { "Show me" }, Modifier.fillMaxWidth(), back = Color.White, ink = skies[0].back, onClick = go)
        }
        RoundKey(Icons.Close, "Close", Modifier.align(Alignment.TopEnd).padding(8.dp), size = 44.dp, icon = 22.dp, tint = Color.White, onClick = close)
    }
}
