package `in`.imutechz.sam.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.feed.Taste
import `in`.imutechz.sam.me.Portrait
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap

/** SAM knows nothing about this person yet: no singers, hardly a song played or liked, no file, and they did not say "Not now". The long lists are not read for it. */
@Composable internal fun tasteless(): Boolean = remember(Store["keptMusic"], Store["likedSongs"], Store["playedSongs"], Store["ytTaste"], Store["tasteCard"]) {
    Store["tasteCard"] != "off" && (Store["playedSongs"]?.length ?: 0) < 4000 && (Store["likedSongs"]?.length ?: 0) < 2000 && !Taste.connected && Lists.follows.isEmpty() && Lists.liked.size < 3 && Lists.played.size < 8
}
/** The way to "Singers you like" from the music home, as long as SAM has no taste to go by. Draws nothing afterwards. A tapped face is chosen already when the page opens. */
@Composable internal fun TasteCard() {
    if (!tasteless()) return; val langs = remember(Store["tongues"]) { knownTongues() }; val faces by produceState<List<Item>?>(null, langs) { value = Singers.get().first(langs).take(4) }
    if (faces?.isEmpty() == true) return
    Panel(Modifier.padding(horizontal = Side).padding(top = 18.dp)) {
        Text("Who do you like to hear?", Modifier.semantics { heading() }, style = Type.head); Text("Tap a few singers, and the songs here become yours.", Modifier.padding(top = 3.dp), style = Type.small, color = look.muted); Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) { val l = faces
            if (l == null) repeat(4) { Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Ghost(Modifier.fillMaxWidth().aspectRatio(1f), CircleShape); Box(Modifier.fillMaxWidth().padding(top = 6.dp), Alignment.Center) { Text("", style = Type.small); Ghost(Modifier.fillMaxWidth(.7f).height(12.dp)) } } }
            else l.forEach { x -> Column(Modifier.weight(1f).tap(shape = RoundedCornerShape(16.dp)) { Wall.tapped = x; Nav.go("youtube") }, horizontalAlignment = Alignment.CenterHorizontally) { Portrait(x, Modifier.fillMaxWidth().aspectRatio(1f)); Text(x.title, Modifier.padding(top = 6.dp), style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) } }
        }
        Spacer(Modifier.height(14.dp)); Key("Choose singers", Modifier.fillMaxWidth()) { Nav.go("youtube") }
        Box(Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 44.dp).tap(shape = RoundedCornerShape(14.dp)) { Store["tasteCard"] = "off" }, Alignment.Center) { Text("Not now", style = Type.small, color = look.muted) }
    }
}
