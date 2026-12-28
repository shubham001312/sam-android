package `in`.imutechz.sam.play

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.sized
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.localArt
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.delay

/** The same song, also after its YouTube version was found and its number changed. */
internal val Item.face get() = "$src/$title/$by"

/** The running time in seconds. It is asked only while the song runs and the screen is seen. */
@Composable internal fun songClock(every: Long = 250, active: Boolean = true): State<Double> {
    if (!active || !Player.playing || Player.tuning || Player.held) return rememberUpdatedState(Player.spot)
    val t = remember { mutableDoubleStateOf(Snapshot.withoutReadObservation { Player.now() }) }; val life = LocalLifecycleOwner.current
    LaunchedEffect(every) { life.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { t.doubleValue = Player.now(); delay(every) } } }
    return t
}

/** A switch with its name. */
@Composable internal fun Flip(text: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) =
    Row(modifier.clip(RoundedCornerShape(14.dp)).toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        val x by animateDpAsState(if (on) 21.dp else 3.dp, tween(180), label = "switch")
        Box(Modifier.size(46.dp, 28.dp).background(if (on) look.main else look.ink.copy(alpha = .2f), CircleShape), Alignment.CenterStart) { Box(Modifier.offset(x).size(22.dp).background(Color.White, CircleShape)) }
        Spacer(Modifier.width(11.dp)); Text(text, Modifier.weight(1f, false), style = Type.strong)
    }

/** The cover's colours behind the player: a tiny copy of the picture, melted and stretched over the screen, under a dark layer. */
@Composable internal fun Glow(s: Item) {
    val c = LocalContext.current; val u: Any = localArt(s.art) ?: s.art.takeIf { it.startsWith("http") }?.let { sized(it, 120) } ?: R.drawable.art_mix
    Box(Modifier.fillMaxSize().background(Color(0xFF17151F))) {
        Crossfade(u, animationSpec = tween(700), label = "glow") { v ->
            AsyncImage(remember(v) { ImageRequest.Builder(c).data(v).size(64).allowHardware(false).transformations(Melt).crossfade(400).build() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
        }
        Box(Modifier.fillMaxSize().background(Shade))
    }
}
private val Shade = Brush.verticalGradient(0f to Color(0x9917151F), .62f to Color(0xE0121116), 1f to Color(0xF2121116))
private object Melt : Transformation() {
    private const val N = 36
    override val cacheKey = "sam-melt"
    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val small = Bitmap.createScaledBitmap(input, N, N, true); val p = IntArray(N * N); small.getPixels(p, 0, N, 0, 0, N, N)
        for (shift in intArrayOf(16, 8, 0)) {
            var a = FloatArray(N * N) { ((p[it] shr shift) and 255).toFloat() }
            repeat(3) { for (across in booleanArrayOf(true, false)) { val b = FloatArray(N * N)
                for (y in 0 until N) for (x in 0 until N) { var sum = 0f; for (d in -4..4) sum += if (across) a[y * N + (x + d).coerceIn(0, N - 1)] else a[(y + d).coerceIn(0, N - 1) * N + x]; b[y * N + x] = sum / 9 }; a = b } }
            for (k in p.indices) p[k] = p[k] and (255 shl shift).inv() or (a[k].toInt().coerceIn(0, 255) shl shift)
        }
        // A little more colour, because blurring takes some away.
        for (k in p.indices) { val r = p[k] shr 16 and 255; val g = p[k] shr 8 and 255; val b = p[k] and 255; val m = r * .3f + g * .59f + b * .11f; val f = { v: Int -> (m + (v - m) * 1.35f).toInt().coerceIn(0, 255) }; p[k] = (255 shl 24) or (f(r) shl 16) or (f(g) shl 8) or f(b) }
        return Bitmap.createBitmap(p, N, N, Bitmap.Config.ARGB_8888)
    }
}
