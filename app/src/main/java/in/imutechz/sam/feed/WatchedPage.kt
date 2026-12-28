package `in`.imutechz.sam.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.clock
import `in`.imutechz.sam.learn.ClipThumb
import `in`.imutechz.sam.learn.fromStore
import `in`.imutechz.sam.learn.tapped
import `in`.imutechz.sam.me.askFirst
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun dayName(d: LocalDate): String { val now = LocalDate.now(); return when (d) { now -> "Today"; now.minusDays(1) -> "Yesterday"; else -> d.format(DateTimeFormatter.ofPattern(if (d.year == now.year) "d MMMM" else "d MMMM yyyy", Locale.ENGLISH)) } }
private fun clip(v: Seen) = Clip(v.id, v.title, v.channel, v.short)
/** A Short opens in the Feed, a long video on its own page, where it was left. */
private fun again(v: Seen) { if (v.short) Videos.show(clip(v)) else { tapped = clip(v); Nav.go("clip/${v.id}") } }

/** What was watched, day by day: long videos one below the other, the Shorts of the day in one row. */
@Composable fun WatchedPage() {
    // The last few seconds may not be written yet.
    LaunchedEffect(Unit) { Past.keep() }
    val list by fromStore("watched") { Past.saved.distinctBy { it.id }.filter { !Videos.isBad(it.id) } }
    val days = remember(list) { list.groupBy { Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).toLocalDate() }.toList() }
    Column(Modifier.fillMaxSize()) {
        TopBar("Watch history") { if (list.isNotEmpty()) RoundKey(Icons.Bin, "Clear watch history") { askFirst("Clear your watch history?", "The list is emptied here and, when you are signed in, on your other phones. The feed still knows which Shorts not to show again.", "Clear it") { Past.clear(); Toast.say("Watch history cleared") } } }
        if (list.isEmpty()) Box(Modifier.fillMaxSize().padding(bottom = 60.dp).verticalScroll(rememberScrollState()), Alignment.Center) { Quiet("Nothing watched yet", "Lessons and Shorts you watch in SAM are listed here.", icon = Icons.Reel, key = "Open the feed") { Nav.go("feed") } }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = bottomRoom()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEach { (day, l) ->
                item("d$day", "day") { Text(dayName(day), Modifier.padding(start = Side + 2.dp, end = Side, top = 10.dp).semantics { heading() }, style = Type.head) }
                items(l.filter { !it.short }, { it.id }, { "long" }) { LongRow(it, Modifier.animateItem()) }
                val shorts = l.filter { it.short }
                if (shorts.isNotEmpty()) item("s$day", "shorts") { LazyRow(contentPadding = PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(shorts, { it.id }) { ShortCard(it, Modifier.animateItem()) } } }
            }
        }
    }
}
@Composable private fun LongRow(v: Seen, modifier: Modifier) = Row(modifier.fillMaxWidth().padding(horizontal = Side).tap(shape = RoundedCornerShape(18.dp)) { again(v) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    ClipThumb(v.id, Modifier.width(126.dp).aspectRatio(16 / 9f)); Spacer(Modifier.width(13.dp))
    Column(Modifier.weight(1f)) {
        Text(v.title.ifEmpty { "YouTube video" }, style = Type.strong, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(v.t?.let { t -> "At " + clock(t) + (v.d?.let { " of " + clock(it) } ?: "") }, v.channel.ifEmpty { null }).joinToString(" · "), style = Type.small, color = look.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    RoundKey(Icons.Close, "Remove ${v.title} from the history", icon = 19.dp, tint = look.muted) { Past.remove(v.id) }
}
@Composable private fun ShortCard(v: Seen, modifier: Modifier) = Column(modifier.width(112.dp).tap(shape = RoundedCornerShape(16.dp)) { again(v) }) {
    Box { ClipThumb(v.id, Modifier.fillMaxWidth().aspectRatio(3 / 4f), mark = false)
        Box(Modifier.align(Alignment.TopEnd).size(44.dp).tap("Remove ${v.title} from the history", shape = CircleShape) { Past.remove(v.id) }, Alignment.Center) { Box(Modifier.size(28.dp).background(Color(0x99000000), CircleShape), Alignment.Center) { Ico(Icons.Close, 16.dp, Color.White) } } }
    Text(v.title.replace(Regex("\\s*#\\S+"), "").trim().ifEmpty { "Short" }, Modifier.padding(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 4.dp), style = Type.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
}
