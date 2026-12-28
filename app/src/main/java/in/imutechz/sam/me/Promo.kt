package `in`.imutechz.sam.me

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.io
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Serializable internal data class Ad(val id: String = "", val title: String = "", val text: String = "", val go: String = "", val pic: String? = null)
@Serializable private data class Ads(val ads: List<Ad> = emptyList(), val say: List<Say> = emptyList())
internal class Shown(val ad: Ad, val pic: ImageBitmap?)

/** Ads chosen by SAM's owner. None are shown until the owner turns them on, and each one says "Ad". Main thread only. */
internal object Promos {
    /** The owner's announcement, when there is one now. */
    private var word: Pair<Say, ImageBitmap?>? = null
    suspend fun word(): Pair<Say, ImageBitmap?>? { ask(); return word }
    private var list = emptyList<Shown>(); private var at = 0L; private var turn = 0; private var asking: CompletableDeferred<Unit>? = null
    private val seen = HashSet<String>()
    private fun picture(s: String?): ImageBitmap? {
        if (s == null || s.length > 3_000_000 || !Regex("^data:image/(webp|png|jpeg);base64,").containsMatchIn(s.take(40))) return null
        return runCatching { val b = Base64.decode(s.substringAfter(','), Base64.DEFAULT); val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(b, 0, b.size, o)
            o.inSampleSize = 1; while (minOf(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= 200) o.inSampleSize *= 2; o.inJustDecodeBounds = false; BitmapFactory.decodeByteArray(b, 0, b.size, o)?.asImageBitmap() }.getOrNull()
    }
    /** At most once an hour. A failed try doesn't count. */
    private suspend fun ask() {
        asking?.let { return it.await() }
        if (System.currentTimeMillis() - at < 3600_000 || !Net.online) return
        val mine = CompletableDeferred<Unit>(); asking = mine
        try { withContext(Dispatchers.IO) { runCatching { J.decodeFromString<Ads>(Net.get("/promo")).also { a -> word = a.say.firstOrNull { it.title.isNotBlank() && Regex("\\d{16}").matches(it.id) }?.let { it to picture(it.pic) } }.ads.filter { Regex("\\d{16}").matches(it.id) && it.go.startsWith("https://") }.map { Shown(it, picture(it.pic)) } }.getOrNull() }?.let { list = it; at = System.currentTimeMillis() } }
        finally { asking = null; mine.complete(Unit) }
    }
    /** The next one without asking, when the list is here already: then it is part of the page from the start. */
    fun ready(): Shown? = if (list.isEmpty() || System.currentTimeMillis() - at >= 3600_000) null else list[turn++ % list.size]
    suspend fun next(): Shown? { ask(); return if (list.isEmpty()) null else list[turn++ % list.size] }
    private fun tell(id: String, tap: Boolean) { io.launch { runCatching { Net.post("/promo", buildJsonObject { put("id", id); put("tap", tap) }.toString()) } } }
    fun saw(id: String) { if (seen.add(id)) tell(id, false) }
    fun tapped(id: String) = tell(id, true)
}

/** One ad chosen by the owner, with the page's side margin around it. Draws nothing until the owner turns ads on. */
@Composable fun PromoSpot() {
    var x by remember { mutableStateOf(Promos.ready()) }; LaunchedEffect(Unit) { if (x == null) x = Promos.next() }
    // One that comes later opens softly, so the page below it doesn't jump.
    AnimatedVisibility(x != null, enter = expandVertically(tween(260)) + fadeIn(tween(260))) { x?.let { Spot(it) } }
}
@Composable private fun Spot(s: Shown) {
    val c = LocalContext.current; val a = s.ad; val shape = RoundedCornerShape(20.dp)
    Row(Modifier.fillMaxWidth().padding(horizontal = Side, vertical = 8.dp).onVisibilityChanged(minFractionVisible = .6f) { if (it) Promos.saw(a.id) }
        .tap(shape = shape) { Promos.tapped(a.id); Account.browse(c, a.go) }.background(look.card).border(1.dp, look.line, shape).padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        s.pic?.let { Image(it, null, Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop); Spacer(Modifier.width(13.dp)) }
        Column(Modifier.weight(1f)) { Text(a.title, style = Type.strong, maxLines = 2, overflow = TextOverflow.Ellipsis); if (a.text.isNotBlank()) Text(a.text, Modifier.padding(top = 2.dp), style = Type.small, color = look.muted, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        Spacer(Modifier.width(9.dp)); Text("Ad", Modifier.align(Alignment.Top).background(look.soft, RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 2.dp), style = Type.small.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight(650)), color = look.muted)
    }
}
