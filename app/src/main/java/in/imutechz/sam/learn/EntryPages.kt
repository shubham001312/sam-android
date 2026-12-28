package `in`.imutechz.sam.learn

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import `in`.imutechz.sam.core.Entries
import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.feed.Clip
import `in`.imutechz.sam.feed.VideoBox
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.ui.Else
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Mark
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SketchDisc
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.launch

@Composable private fun listPad() = PaddingValues(start = Side, end = Side, top = 4.dp, bottom = bottomRoom())

/** Reminders, the next one first. */
@Composable fun AlertsPage() {
    val now = rememberNow()
    // Sorted by the time that was read once, not read again for every comparison.
    val list by fromStore("entries") { myEntries.mapIndexedNotNull { i, x -> x.at?.let { Triple(i, x, it) } }.sortedBy { it.third } }; val names = remember(list) { namesOf(list.map { it.second }) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Reminders") { if (list.isNotEmpty()) RoundKey(Icons.Plus, "Add a reminder") { newEntry(Entry(kind = 1)) } }
        if (list.isEmpty()) Box(Modifier.fillMaxSize().padding(bottom = 60.dp).verticalScroll(rememberScrollState()), Alignment.Center) { Quiet("No notifications", "All quiet for now. Enjoy the calm.", icon = Icons.Bell, key = "Add a reminder") { newEntry(Entry(kind = 1)) } }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = listPad(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item("ring") { RingCard() }
            item("count") { Text("${list.size} reminder" + if (list.size == 1) "" else "s", Modifier.padding(start = 2.dp), style = Type.head) }
            itemsIndexed(list, key = { k, _ -> names[k] }, contentType = { _, _ -> "entry" }) { _, (i, x) -> EntryCard(x, i, now, Modifier.animateItem()) { Entries.all = Entries.all.filterIndexed { k, e -> k != i || e != x } } }
        }
    }
}
/** Shown only while the phone would stay silent. */
@Composable private fun RingCard() {
    val c = LocalContext.current; val allow by fromStore("allow") { Store["allow"] == "yes" }
    var phone by remember { mutableStateOf(mayRing(c)) }; var wanted by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) { phone = mayRing(c); if (wanted && phone) { wanted = false; Store["allow"] = "yes" }; onPauseOrDispose { } }
    if (allow && phone) return
    Panel { Text("Alerts are off", style = Type.strong); Text("Turn them on and your phone rings for a reminder, also when SAM is closed.", Modifier.padding(top = 3.dp, bottom = 12.dp), style = Type.small, color = look.muted)
        Key("Turn on alerts", icon = Icons.Bell) { main.launch { if (askToRing(c)) { phone = true; Toast.say("Alerts are on") } else if (settingsNeeded(c)) { wanted = true; Toast.say("Turn on notifications for SAM here"); openNoteSettings(c) } } } }
}

/** Saved videos, notes and reminders. */
@Composable fun SavesPage() {
    val now = rememberNow(); val clips by fromStore("savedVideos") { Videos.saved.distinctBy { it.id } }; val list by fromStore("entries") { myEntries }; val names = remember(list) { namesOf(list) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Saved") { if (clips.isNotEmpty() || list.isNotEmpty()) RoundKey(Icons.Plus, "Add a note") { newEntry() } }
        if (clips.isEmpty() && list.isEmpty()) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = bottomRoom()), horizontalAlignment = Alignment.CenterHorizontally) { WatchedLine(Modifier.padding(horizontal = Side).padding(bottom = 40.dp)); Mark(118.dp); Quiet("Nothing saved yet", "Save a video or write a note. It will wait for you here.", key = "Add a note") { newEntry() } }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = listPad(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item("watched") { WatchedLine() }
            item("head") { Text("Your saved things", Modifier.padding(start = 2.dp), style = Type.head) }
            items(clips, key = { "v" + it.id }, contentType = { "clip" }) { v -> ClipRow(v, Modifier.animateItem()) }
            itemsIndexed(list, key = { i, _ -> "e" + names[i] }, contentType = { _, _ -> "entry" }) { i, x -> EntryCard(x, i, now, Modifier.animateItem()) }
        }
    }
}
/** The way to the watch history. */
@Composable private fun WatchedLine(modifier: Modifier = Modifier) = CardLine("Watch history", modifier, "Lessons and Shorts you watched", lead = { SketchDisc("inbox", Color(0xFFFFDCC8), 42.dp) }) { Nav.go("watched") }
@Composable private fun ClipRow(v: Clip, modifier: Modifier) = Row(modifier.fillMaxWidth().tap(shape = RoundedCornerShape(18.dp)) { openClip(v) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    ClipThumb(v.id, Modifier.width(126.dp).aspectRatio(16 / 9f)); Spacer(Modifier.width(13.dp))
    Column(Modifier.weight(1f)) { Text(v.channel.ifEmpty { "Saved video" }, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(v.title.ifEmpty { "YouTube video" }, style = Type.strong, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    RoundKey(Icons.Close, "Remove ${v.title} from saved", icon = 19.dp, tint = look.muted) { Videos.save(v) }
}
/** A Short opens in the Feed, a long video on a page of its own. */
private fun openClip(v: Clip) = if (v.short) Videos.show(v) else { tapped = v; Nav.go("clip/${v.id}") }

/** Every official update, newest first. */
@Composable fun UpdatesPage() {
    val list = notices()
    Column(Modifier.fillMaxSize()) {
        TopBar("Updates")
        when {
            list == null -> Column(Modifier.padding(horizontal = Side), Arrangement.spacedBy(12.dp)) { repeat(3) { Ghost(Modifier.fillMaxWidth().height(190.dp), RoundedCornerShape(24.dp)) } }
            list.isEmpty() -> Quiet("No source updates available.", if (Net.online) "New ones appear here by themselves." else "They appear here when you are online again.", icon = Icons.Words)
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = listPad(), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(list, contentType = { "notice" }) { NoticeCard(it) } }
        }
    }
}

/** The video of entry number [i]. */
@Composable fun EntryVideoPage(i: Int) {
    val x = remember { Entries.all.getOrNull(i) }; val id = x?.video?.takeIf { Regex("[\\w-]{11}").matches(it) } ?: return Else("saves")
    Column(Modifier.fillMaxSize()) {
        TopBar("My video")
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Side)) {
            VideoBox(id, x.title, Modifier.fillMaxWidth().padding(top = 4.dp)); Text(x.title, Modifier.padding(start = 2.dp, end = 2.dp, top = 14.dp), style = Type.title)
            if (x.body.isNotBlank()) Text(x.body, Modifier.padding(start = 2.dp, end = 2.dp, top = 8.dp), style = Type.body)
            Spacer(Modifier.height(bottomRoom()))
        }
    }
}
