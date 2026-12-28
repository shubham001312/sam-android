package `in`.imutechz.sam.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Pull
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.delay

private val kinds = tongues.map { it.key to it.value.name } + listOf("tag:news" to "News", "tag:chillout" to "Chill", "tag:classical" to "Classical", "tag:jazz" to "Jazz")
/** Stays while SAM is open, so Radio is where you left it. */
private var picked by mutableStateOf<String?>(null)
/** The languages at that moment. With other languages the page starts again from the first one. */
private var pickedWith: String? = null

/** Live radio, podcasts and free songs: everything that plays with the screen off. */
@Composable fun RadioPage() {
    val first = remember(Store["tongues"]) { myTongues().firstOrNull() ?: "hindi" }
    val pick = picked?.takeIf { pickedWith == Store["tongues"] } ?: first; var again by remember { mutableIntStateOf(0) }
    val found = loaded("fm-$pick", again) { stationsFor(pick) }; val n = columns(145)
    var busy by remember { mutableStateOf(false) }; LaunchedEffect(busy) { if (busy) { delay(1500); busy = false } }
    Pull(busy, { if (Net.online) { busy = true; Tunes.renew(); Ready.renew() } else Toast.say("No internet. Live radio needs it.") }, Modifier.fillMaxSize()) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = bottomRoom())) {
        item("top") { Banner() }
        item("kinds") {
            LazyRow(Modifier.padding(vertical = 16.dp), rememberLazyListState(kinds.indexOfFirst { it.first == pick }.coerceAtLeast(0)), PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(kinds, { it.first }) { (k, name) -> Chip(name, k == pick) { pickedWith = Store["tongues"]; picked = k } }
            }
        }
        if (found?.isEmpty() == true) item("none") {
            if (Net.online) Quiet("No stations here right now", "Try another language, or look again in a moment.", icon = Icons.Radio, key = "Try again") { again++ }
            else Quiet("No internet", "Live radio needs internet. Your downloads still play.", icon = Icons.Radio, key = "Open downloads") { Nav.go("music/mine/downloads") }
        } else cardGrid("fm-$pick", found?.take(24), n, found.orEmpty())
        item("keepers") { Band("Free to download", "keepers") { Tunes.keepers() } }
        item("open") { Band("Open albums", "open") { Tunes.openAlbums() } }
        items(listOf("Lofi study" to "lofi study", "Sleep and rain" to "sleep ambient", "Piano" to "piano", "Popular this week" to ""), { "free" + it.first }) { (name, q) -> Band(name, "free-$q") { Tunes.free(q).filter(Tunes::fine) } }
        items(listOf("Story podcasts" to if (first == "bangla") "bengali stories" else "hindi stories", "Learn something" to "explained india", "Motivation" to "motivation hindi"), { "pod" + it.first }) { (name, q) -> Band(name, "pod-$q") { Tunes.ask("podcasts", "q" to q).items } }
    } }
}

@Composable private fun Banner() {
    val back = lerp(Color.Black, look.main, .9f)
    Box(Modifier.fillMaxWidth().padding(horizontal = Side).clip(RoundedCornerShape(26.dp)).background(back)) {
        // Read beside the screen's thread and only as big as it is shown.
        AsyncImage(R.drawable.art_radio, null, Modifier.matchParentSize(), alignment = BiasAlignment(0f, .16f), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to back, .45f to back.copy(alpha = .82f), .85f to back.copy(alpha = 0f))))
        Column(Modifier.fillMaxWidth(.62f).heightIn(min = 124.dp).padding(start = 18.dp, top = 16.dp, bottom = 16.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
            Text("Lock the phone, it keeps playing", style = Type.head, color = Color.White)
            Text("Live radio, podcasts and free songs", style = Type.small, color = Color(0xFFF0EBFF))
        }
    }
}
