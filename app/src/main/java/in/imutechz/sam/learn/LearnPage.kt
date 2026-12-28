package `in`.imutechz.sam.learn

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.feed.Clip
import `in`.imutechz.sam.feed.Past
import `in`.imutechz.sam.feed.VideoBox
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.ui.Else
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.SymbolDisc
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import `in`.imutechz.sam.ui.Quiet
import androidx.compose.runtime.snapshots.Snapshot

/** Guide videos this person has watched, by job number. */
internal object Watched {
    var all: List<Int> get() = Store.json("done", emptyList()); set(v) = Store.put("done", v)
    fun turn(i: Int) { all = if (i in all) all - i else all + i }
}
/** Learn: videos of the person's subjects, the course in use, the other courses, new ones, and the video guides. */
@Composable fun LearnPage() {
    val active by fromStore("coursesV1", "activeCourse") { Courses.active() }; val stars by fromStore("examFav") { Jobs.saved }; val seen by fromStore("done") { Watched.all }; val jobs by fromStore("me") { Me.wantsJobs }
    val subjects by fromStore("me") { if (Me.now?.goals?.firstOrNull() == "job") emptyList() else Me.fields.filter { it != "jobs" } }
    var open by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(subjects, Net.online) { if (subjects.isNotEmpty()) Videos.load(force = Net.online && Videos.nothing) }
    val lists = remember(subjects, Videos.version) { subjects.associateWith { Videos.lessons(it) } }; val ready = Videos.loaded
    val free = remember(stars, active) { (stars + 8 + 0 + Jobs.all.indices).distinct().filter { it in Jobs.all.indices && it !in active } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = bottomRoom())) {
        if (!jobs && active.isNotEmpty()) item("now") { Box(Modifier.padding(bottom = 10.dp)) { ResumeCard(active[0]) } }
        subjects.forEach { f -> subject(f, lists[f].orEmpty(), ready, subjects.size > 1 && f !in open) { open = if (f in open) open - f else open + f } }
        if (!jobs) {
            // Somebody who only studies, without a field that has lessons.
            if (subjects.isEmpty() && active.isEmpty()) item("none") { Quiet("No subjects yet", "Add a field and its lessons appear here.", icon = Icons.Book, key = "Add a field") { Nav.go("welcome/3") } }
            return@LazyColumn
        }
        item("now") { Box(Modifier.padding(top = if (subjects.isEmpty()) 0.dp else 10.dp)) {
            if (active.isNotEmpty()) ResumeCard(active[0]) else free.firstOrNull()?.let { i -> val j = Jobs.all[i]; StartCard(j, "${j.org} · $SESSIONS sessions", "Build course") { Courses.build(i) } }
        } }
        if (active.size > 1) {
            item("mine") { Title("My courses") }
            active.drop(1).forEach { i -> item("mine$i", "mine") { MyCourse(i) } }
        }
        val more = if (active.isEmpty()) free.drop(1) else free
        if (more.isNotEmpty()) {
            item("build") { Spacer(Modifier.height(14.dp)); PartWith("Build a course", "$SESSIONS sessions · 53 questions") }
            more.forEach { i -> item("build$i", "build") { val j = Jobs.all[i]
                CardLine(j.name, Modifier.padding(horizontal = Side, vertical = 4.dp), sub = j.org, lead = { JobPhoto(j, Modifier.size(54.dp)) }, end = { Text("Build", Modifier.background(look.soft, CircleShape).padding(horizontal = 15.dp, vertical = 9.dp), style = Type.strong.copy(fontSize = Type.small.fontSize), color = look.link) }) { Courses.build(i) }
            } }
        }
        item("guides") { Spacer(Modifier.height(14.dp)); PartWith("Video guides", "${seen.count { it in Jobs.all.indices }} / ${Jobs.all.size} watched") }
        pairs("guide", Jobs.all) { j, m -> Guide(j, j.i in seen, m) }
    }
}
@Composable private fun Title(text: String) { Spacer(Modifier.height(14.dp)); Part(text) }
/** Two cards beside each other, row by row. */
private fun <T> LazyListScope.pairs(key: String, all: List<T>, card: @Composable (T, Modifier) -> Unit) = all.chunked(2).forEachIndexed { k, two ->
    item("$key-$k", key.substringBefore('-')) { Row(Modifier.padding(horizontal = Side, vertical = 6.dp), Arrangement.spacedBy(12.dp)) { two.forEach { card(it, Modifier.weight(1f)) }; if (two.size == 1) Spacer(Modifier.weight(1f)) } }
}
private fun LazyListScope.subject(f: String, clips: List<Clip>, ready: Boolean, short: Boolean, onMore: () -> Unit) {
    Me.allFields[f]?.let { x -> item("s-$f", "subject") {
        Row(Modifier.fillMaxWidth().padding(start = Side, end = Side - 8.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            SymbolDisc(x.icon, Color(x.soft), Color(x.strong), 34.dp); Spacer(Modifier.width(9.dp)); Text(x.topic, Modifier.weight(1f).semantics { heading() }, style = Type.head, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (clips.size > 4 && short) WordLink("See all", onClick = onMore)
        }
    } }
    when {
        clips.isNotEmpty() -> pairs("s-$f", if (short) clips.take(4) else clips) { v, m -> LessonCard(v, m) }
        !ready -> item("w-$f") { Row(Modifier.padding(horizontal = Side, vertical = 6.dp).semantics(mergeDescendants = true) { contentDescription = "Getting lessons" }, Arrangement.spacedBy(12.dp)) { repeat(2) { Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) { Ghost(Modifier.fillMaxWidth().aspectRatio(16f / 9)); Ghost(Modifier.fillMaxWidth(.85f).height(13.dp)); Ghost(Modifier.fillMaxWidth(.5f).height(13.dp)) } } } }
        else -> item("n-$f") { Panel(Modifier.padding(horizontal = Side)) { Text(if (Net.online) "No new lessons right now." else "You are offline. Lessons come back with the internet.", color = look.muted) } }
    }
}
@Composable private fun LessonCard(v: Clip, modifier: Modifier) = Column(modifier.tap(shape = RoundedCornerShape(16.dp)) { tapped = v; Nav.go("clip/${Uri.encode(v.id)}") }.padding(bottom = 6.dp)) {
    Pic("https://i.ytimg.com/vi/${v.id}/mqdefault.jpg", Modifier.fillMaxWidth().aspectRatio(16f / 9), spare = `in`.imutechz.sam.R.drawable.library4); Spacer(Modifier.height(8.dp))
    Text(v.title, Modifier.padding(horizontal = 3.dp), style = Type.strong.copy(fontSize = Type.small.fontSize * 1.1f, lineHeight = Type.small.lineHeight * 1.08f), maxLines = 2, overflow = TextOverflow.Ellipsis)
}
@Composable private fun MyCourse(i: Int) { val j = Jobs.all[i]; val done by fromStore("coursesV1") { Courses.finished(i) }; val shape = RoundedCornerShape(22.dp)
    Row(Modifier.padding(horizontal = Side, vertical = 4.dp).fillMaxWidth().tap(shape = shape) { Courses.build(i) }.background(look.card).border(1.dp, look.line, shape).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        JobPhoto(j, Modifier.size(58.dp)); Spacer(Modifier.width(13.dp)); Column(Modifier.weight(1f)) { Text(j.name, style = Type.strong, maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(3.dp)); CourseBar(done) }; Spacer(Modifier.width(10.dp)); Ico(Icons.Chevron, 19.dp, look.muted)
    }
}
@Composable private fun Guide(j: Job, seen: Boolean, modifier: Modifier) { val shape = RoundedCornerShape(22.dp)
    Column(modifier.tap(shape = shape) { Nav.go("lesson/${j.i}") }.background(look.card).border(1.dp, look.line, shape)) {
        JobPhoto(j, Modifier.fillMaxWidth().aspectRatio(1.65f), 0.dp)
        Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.Top) { Ico(if (seen) Icons.Check else Icons.Play, 18.dp, look.link, if (seen) "Watched" else null, Modifier.padding(top = 1.dp)); Spacer(Modifier.width(7.dp)); Text(j.name, style = Type.strong.copy(fontSize = Type.small.fontSize * 1.08f, lineHeight = Type.small.lineHeight)) }
    }
}

/** An opened page with one video: small line, title, the video, and what belongs to it. */
@Composable private fun VideoPage(bar: String, over: String, title: String, id: String, auto: Boolean, from: Double = 0.0, onTime: (Double, Double) -> Unit = { _, _ -> }, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize()) {
    TopBar(bar)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Side)) {
        if (over.isNotEmpty()) { Text(over, style = Type.small, color = look.link); Spacer(Modifier.height(2.dp)) }
        if (title.isNotEmpty()) { Text(title, Modifier.semantics { heading() }, style = Type.title); Spacer(Modifier.height(12.dp)) }
        VideoBox(id, title, Modifier.fillMaxWidth(), from, auto, onTime = onTime)
        content(); Spacer(Modifier.height(bottomRoom()))
    }
}
private val videoId = Regex("[\\w-]{11}")
/** The video whose card was tapped last, so its page knows it at once. */
internal var tapped: Clip? = null

/** The guide video of job [i], what the work is, and the mark "watched". */
@Composable fun LessonPage(i: Int) {
    val j = Jobs.all.getOrNull(i) ?: return Else("careers"); val c = LocalContext.current; val seen by fromStore("done") { i in Watched.all }; val has by fromStore("coursesV1") { Courses.has(i) }
    LaunchedEffect(Unit) { if (Notices.all == null) Notices.load() }
    VideoPage("Video guide", j.org, j.name, Notices.guide(j), false) {
        Spacer(Modifier.height(4.dp)); Text(j.about); Spacer(Modifier.height(14.dp))
        Panel { Text("Selection", style = Type.small, color = look.muted); Spacer(Modifier.height(2.dp)); Text(j.stages) }; Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Key(if (seen) "Watched" else "Mark watched", quiet = true, icon = Icons.Check.takeIf { seen }) { Watched.turn(i) }; Key(if (has) "Open course" else "Build course") { Courses.build(i) }
        }
        Spacer(Modifier.height(12.dp)); Text("Independent video. Verify requirements in the official notice.", style = Type.small, color = look.muted); WordLink("Official notice", out = true) { Account.browse(c, j.notice) }
    }
}
/** Lesson video [i] of SAM's own picks, opened from a session. */
@Composable fun WatchPage(i: Int) {
    val v = Videos.picks.getOrNull(i) ?: return Else("courses")
    VideoPage("Video lesson", v.channel, v.title, v.id, true) { Spacer(Modifier.height(8.dp)); Key("Return to lesson") { if (!Nav.back()) Nav.root("courses") } }
}
/** Any long video on a page of its own. Its place is remembered, so Home can go on with it. */
@Composable fun ClipPage(id: String) {
    if (!id.matches(videoId)) return Else("courses")
    val last = remember(id) { Snapshot.withoutReadObservation { Videos.last?.takeIf { it.id == id } } }
    val from = remember(id) { Snapshot.withoutReadObservation { last?.t ?: Past.placeOf(id) ?: 0.0 } }
    // One place after the other: making the whole list of videos takes long, and it is hardly ever needed.
    val v = remember(id) { Snapshot.withoutReadObservation {
        val same = { x: Clip -> x.id == id }
        last ?: tapped?.takeIf(same) ?: Videos.saved.firstOrNull(same) ?: Videos.picks.firstOrNull(same) ?: Videos.pool(false).firstOrNull(same) ?: Videos.pool(true).firstOrNull(same) ?: Clip(id)
    } }
    VideoPage("Video", v.channel, v.title, id, true, from, { t, d -> Videos.place(v, t, d) }) {}
}
