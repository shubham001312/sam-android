package `in`.imutechz.sam.feed

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import coil3.compose.AsyncImage
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * A YouTube video inside a page: a 16:9 box with its picture until it is tapped. Music pauses while it plays.
 * [onTime] is told about once a second; hand it to [Videos.place] to remember the place. [onBad]: the owner allows this one only on YouTube.
 */
@Composable fun VideoBox(id: String, title: String = "", modifier: Modifier = Modifier, from: Double = 0.0, auto: Boolean = false, onBad: (() -> Unit)? = null, onTime: (now: Double, length: Double) -> Unit = { _, _ -> }) = key(id) { Screen(id, title, modifier, from, auto, onBad, onTime) }

@Composable private fun Screen(id: String, title: String, modifier: Modifier, from: Double, auto: Boolean, onBad: (() -> Unit)?, onTime: (Double, Double) -> Unit) {
    val c = LocalContext.current; val frame = remember { FrameLayout(c) }; val tell by rememberUpdatedState(onTime); val refuse by rememberUpdatedState(onBad)
    var asked by remember { mutableStateOf(auto) }; var shown by remember { mutableStateOf(false) }; var bad by remember { mutableStateOf(false) }; var turn by remember { mutableIntStateOf(0) }
    var at by rememberSaveable { mutableDoubleStateOf(from) }; var told by remember { mutableDoubleStateOf(-9.0) }; var length by remember { mutableDoubleStateOf(0.0) }
    val mine = Cinema.owner === frame

    var left by remember { mutableStateOf(false) }; var had by remember { mutableStateOf(false) }
    LifecycleStartEffect(Unit) {
        if (left) { left = false; Cinema.wake(frame); if (asked && !Cinema.has(frame, id)) turn++ }
        onStopOrDispose { if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) { left = true; Cinema.sleep(frame); Videos.keep() } }
    }
    DisposableEffect(Unit) { onDispose { Cinema.release(frame) } }
    // Another video on the page took the player: the picture comes back.
    LaunchedEffect(mine) { if (mine) had = true else if (had) { had = false; asked = false; shown = false } }
    LaunchedEffect(Player.playing) { if (Player.playing && asked && shown) Cinema.pause(frame) }
    // The music player covers the page: nothing goes on behind it.
    // One that had not begun yet shows its picture again, else its waiting ring would turn for ever.
    LaunchedEffect(Player.open) { if (Player.open && asked) { Cinema.pause(frame); if (!Cinema.has(frame, id)) { asked = false; shown = false } } }
    LaunchedEffect(asked, turn) {
        if (!asked) return@LaunchedEffect
        if (!Net.online) { asked = false; Toast.say("No internet. Videos need it."); return@LaunchedEffect }
        if (Player.playing) Player.pause(); Videos.saw(id); Past.saw((Videos.known(id) ?: Clip(id)).let { if (title.isEmpty()) it else it.copy(title = title) }); told = -9.0
        // The first video of a session needs a web view, which takes a moment to make. The waiting ring is drawn before that.
        if (!Cinema.made) delay(if (auto) 300 else 60)
        Cinema.play(frame, id, at, false, true, Ear(
            now = { state, t, d ->
                if (d != null) length = d
                // A video that only starts now, while something else is in front, stays still.
                if (state == 1 && (left || Player.open)) Cinema.pause(frame) else if (state == 1) { shown = true; if (Player.playing) Player.pause() }
                if (state == 0) at = 0.0
                else if (t != null) { if (t > 0) at = t; if (abs(t - told) >= 1) { told = t; Past.place(id, t, length); tell(t, length) } }
            },
            bad = { code -> if (!Net.online) { asked = false; shown = false; Cinema.again(frame); Toast.say("No internet. Videos need it.") } else { bad = true; asked = false; shown = false; Videos.bad(id, code); Cinema.release(frame); refuse?.invoke() } },
            gone = { asked = false; shown = false; Toast.say("The video stopped. Tap to play it again.") }))
        // YouTube's own buttons must be reachable, also when the video doesn't start by itself.
        delay(3500); if (Cinema.has(frame, id)) shown = true
    }
    Box(modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)).background(Color.Black), Alignment.Center) {
        if (asked) AndroidView({ (frame.parent as? ViewGroup)?.removeView(frame); frame }, Modifier.fillMaxSize())
        if (!shown) {
            var small by remember { mutableStateOf(false) }
            AsyncImage(if (small) "https://i.ytimg.com/vi/$id/mqdefault.jpg" else "https://i.ytimg.com/vi/$id/hq720.jpg", null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, onError = { small = true })
            if (bad) Column(Modifier.fillMaxSize().background(Color(0xCC000000)).padding(16.dp), Arrangement.spacedBy(10.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Text("This video can’t play here.", style = Type.strong, color = Color.White, textAlign = TextAlign.Center)
            } else Box(Modifier.fillMaxSize().tap(if (title.isEmpty()) "Play video" else "Play $title", enabled = !asked) { asked = true; turn++ }, Alignment.Center) {
                Box(Modifier.size(62.dp).background(Color(0xB3000000), CircleShape), Alignment.Center) { if (asked) CircularProgressIndicator(Modifier.size(28.dp), color = Color.White, strokeWidth = 3.dp) else Ico(Icons.Play, 30.dp, Color.White) }
            }
        }
    }
}
