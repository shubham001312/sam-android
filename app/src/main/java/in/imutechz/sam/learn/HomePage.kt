package `in`.imutechz.sam.learn

import `in`.imutechz.sam.feed.Cinema
import `in`.imutechz.sam.ui.Whirl
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.clock
import `in`.imutechz.sam.feed.Clip
import `in`.imutechz.sam.feed.VideoBox
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.me.MadeBy
import `in`.imutechz.sam.me.PromoSpot
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Sketch
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import `in`.imutechz.sam.feed.Taste

/** One next step first, then dates, reminders, saved jobs and official updates. */
@Composable fun HomePage() {
    val scroll = rememberScrollState(); val scope = rememberCoroutineScope()
    val goals by fromStore("me") { Me.now?.goals.orEmpty() }; val now = rememberNow(); val news = if ("job" in goals) notices() else null
    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
        Greeting(now)
        val video = @Composable { HomeVideo { scope.launch { scroll.animateScrollTo(0) } } }
        if (goals.firstOrNull() == "job") { NextStep(); if ("explore" in goals) Directions(); Spacer(Modifier.height(20.dp)); video() }
        else { video(); if ("explore" in goals) { Directions(); Spacer(Modifier.height(20.dp)) }; if ("job" in goals) NextStep() }
        PromoSpot()
        ExamDates(news); Due(now); SavedJobs(); Latest(news)
        Spacer(Modifier.height(18.dp)); MadeBy(); Spacer(Modifier.height(bottomRoom()))
    }
}

@Composable private fun Greeting(now: State<Long>) {
    val name by fromStore("me") { Me.now?.name?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.ifEmpty { null } ?: "SAM" }
    val times by fromStore("entries") { myEntries.mapNotNull { it.at } }; val due by remember { derivedStateOf { times.any { it <= now.value } } }
    val part by remember { derivedStateOf { now.value; when (LocalTime.now().hour) { in 0..4 -> "Good night"; in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" } } }
    Row(Modifier.fillMaxWidth().padding(start = Side + 2.dp, end = Side - 8.dp, top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(part, style = Type.small, color = look.muted); Text(name, style = Type.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box { RoundKey(Icons.Bell, if (due) "Reminders, one is due" else "Reminders") { Nav.go("alerts") }
            if (due) Box(Modifier.align(Alignment.TopEnd).offset((-10).dp, 9.dp).size(11.dp).background(look.page, CircleShape).padding(1.5.dp).background(Color(0xFFE5484D), CircleShape)) }
        RoundKey(Icons.Gear, "Settings") { Nav.go("settings") }
    }
}

@Serializable private data class Chosen(val key: String = "", val clips: List<Clip> = emptyList(), val day: Long = 0)
/** The chosen videos belong to these fields and this reading of YouTube. */
private fun spotKey() = Me.fields.joinToString(",") + (Taste.at.takeIf { it > 0 } ?: "")

/** The long video the person was watching, or the next one for them. It plays right here, and three more wait below. */
@Composable private fun HomeVideo(up: () -> Unit) {
    val last = remember { Snapshot.withoutReadObservation { Videos.last }?.takeIf { it.id.isNotEmpty() && !Videos.isBad(it.id) } }
    var pool by remember { mutableStateOf(Snapshot.withoutReadObservation { Store.json("homeVideo", Chosen()).takeIf { it.key == spotKey() }?.clips.orEmpty().filterNot { Videos.isBad(it.id) } }) }
    var clip by remember { mutableStateOf(last ?: pool.firstOrNull()) }; var picked by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }; val online = Net.online
    fun choose() {
        val all = Videos.pool(false); val seen = Videos.seen.toHashSet(); val fresh = all.filter { it.id !in seen }
        val next = (if (fresh.size > 3) fresh else all).take(5).map { Clip(it.id, it.title, it.channel) }
        if (next.isNotEmpty()) { pool = next; Store.put("homeVideo", Chosen(spotKey(), next)) }
        if (clip == null) clip = next.firstOrNull()
    }
    // The logo was tapped: other videos than the ones here. One that is playing stays.
    val turn = Whirl.fresh; val first = remember { turn }
    LaunchedEffect(turn) { if (turn != first) {
        val here = (pool.map { it.id } + listOfNotNull(clip?.id)).toSet(); val seen = Videos.seen.toHashSet(); val all = Videos.pool(false).filter { it.id !in here }; val new = all.filter { it.id !in seen }
        val next = (if (new.size > 3) new else all).take(24).shuffled().take(5).map { Clip(it.id, it.title, it.channel) }
        Whirl.found = next.isNotEmpty()
        // They stay for today, also when the page is opened again.
        if (next.isNotEmpty()) { pool = next; Store.put("homeVideo", Chosen(spotKey(), next, LocalDate.now().toEpochDay())); if (Cinema.owner == null) { picked = false; clip = next.first() } }
    } }
    LaunchedEffect(online) {
        // The first time there is nothing from before: the first channels that answer are enough to start.
        val early = launch { snapshotFlow { Videos.some }.first { it }; if (pool.isEmpty()) choose() }
        try { Videos.load() } catch (e: CancellationException) { throw e } catch (e: Exception) { /* the chosen ones and the last ones are still there */ }
        early.cancel(); val kept = Store.json("homeVideo", Chosen())
        if (clip == null || pool.size < 4 || kept.day != LocalDate.now().toEpochDay() || kept.key != spotKey()) choose(); loaded = true
    }
    val v = clip
    Column(Modifier.fillMaxWidth().padding(horizontal = Side)) {
        if (v == null) {
            if (!loaded) { Ghost(Modifier.fillMaxWidth().aspectRatio(16 / 9f), RoundedCornerShape(20.dp)); Spacer(Modifier.height(12.dp)); Ghost(Modifier.fillMaxWidth(.75f).height(18.dp)); Spacer(Modifier.height(24.dp)) }
            else { CardLine(if (online) "No videos right now" else "No internet", sub = if (online) "Look again later, or add a field in Settings." else "Your videos appear here when you are online again.", lead = { Sketch("learn", 38.dp) }, end = null); Spacer(Modifier.height(20.dp)) }
            return@Column
        }
        val at = if (v.id == last?.id) last.t ?: 0.0 else -1.0
        VideoBox(v.id, v.title, Modifier.fillMaxWidth(), at.coerceAtLeast(0.0), picked, onBad = {
            pool = pool.filterNot { it.id == v.id || Videos.isBad(it.id) }; picked = false; clip = pool.firstOrNull(); if (clip == null) choose()
            if (clip != null) Toast.say("That video can’t play here. Here is another.")
        }) { t, length -> Videos.place(v, t, length) }
        Text(v.title, Modifier.padding(start = 2.dp, end = 2.dp, top = 12.dp), style = Type.head.copy(fontSize = 20.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text((when { at > 4 -> "Continue from ${clock(at)}"; at >= 0 -> "Watch again"; else -> "For you" }) + " · " + v.channel.ifEmpty { "YouTube" }, Modifier.padding(horizontal = 2.dp, vertical = 4.dp), style = Type.small, color = look.muted)
        Spacer(Modifier.height(14.dp))
        pool.filter { it.id != v.id }.take(3).forEach { n -> key(n.id) {
            Row(Modifier.fillMaxWidth().tap(shape = RoundedCornerShape(16.dp)) { picked = true; clip = n; up() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                ClipThumb(n.id, Modifier.width(132.dp).aspectRatio(16 / 9f), mark = false); Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) { Text(n.title, style = Type.strong.copy(fontSize = 15.sp, lineHeight = 20.sp), maxLines = 2, overflow = TextOverflow.Ellipsis); Text(n.channel.ifEmpty { "YouTube" }, Modifier.padding(top = 2.dp), style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        } }
        Spacer(Modifier.height(14.dp))
    }
}

/** The course in progress, or the job to start with. */
@Composable private fun NextStep() {
    val active by fromStore("coursesV1", "activeCourse") { Courses.active().firstOrNull() }
    active?.let { ResumeCard(it); return }
    val first by fromStore("examFav") { Jobs.saved.firstOrNull { it in Jobs.all.indices } ?: 8 }; val j = Jobs.all[first]; val white = Color.White
    Box(Modifier.padding(horizontal = Side).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Color(0xFF1C1915)), Alignment.BottomStart) {
        JobPhoto(j, Modifier.matchParentSize(), 0.dp, Color(0xFF1C1915))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color(0x2615110D), .45f to Color(0x9E15110D), 1f to Color(0xE6171310))))
        Column(Modifier.fillMaxWidth().heightIn(min = 234.dp).padding(22.dp), Arrangement.Bottom) {
            Text("Start here · ${j.org}", style = Type.small.copy(fontSize = 14.sp), color = Color(0xFFFFEBCF))
            Text(j.name, Modifier.padding(top = 5.dp, bottom = 16.dp), style = Type.big.copy(fontSize = 30.sp, lineHeight = 33.sp), color = white)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Key("Build my course", back = white, ink = Color(0xFF1D1C22)) { Courses.build(j.i) }
                Key("Choose another job", Modifier.border(1.dp, Color(0x99FFFFFF), RoundedCornerShape(26.dp)), back = Color(0x33000000), ink = white) { Nav.go("careers") }
            }
        }
    }
}

@Composable private fun Directions() {
    Part("Find your direction")
    Stack {
        CardLine("See what government jobs are like", sub = "Work, pay and when you can apply", lead = { Sketch("business", 40.dp) }) { Nav.go("careers") }
        CardLine("Try a short course", sub = "A five-question start shows your level", lead = { Sketch("learn", 40.dp) }) { Nav.go("courses") }
    }
}
@Composable private fun Stack(content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = Side), Arrangement.spacedBy(9.dp)) { content() }

@Composable private fun ExamDates(news: List<Notice>?) {
    val c = LocalContext.current
    val dates = remember(news, LocalDate.now()) { news.orEmpty().mapNotNull { a -> daysTo(a.event)?.takeIf { it >= 0 }?.let { a to it } }.sortedBy { it.second }.take(3) }
    if (dates.isEmpty()) return
    Spacer(Modifier.height(14.dp)); Part("Exam dates")
    Stack { dates.forEach { (a, n) ->
        val open = a.url.startsWith("https://")
        CardLine(a.eventName ?: a.title, sub = listOfNotNull(dayText(a.event.orEmpty()), "Tentative".takeIf { a.tentative }, "Notice".takeIf { open }).joinToString(" · "), strong = false,
            lead = { Column(Modifier.width(54.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(if (n == 0L) "Today" else "$n", style = if (n == 0L) Type.strong else Type.head.copy(fontSize = 21.sp), maxLines = 1, textAlign = TextAlign.Center); if (n > 0) Text(if (n == 1L) "day" else "days", style = Type.small, color = look.muted) } },
            end = if (open) ({ Ico(Icons.Out, 18.dp, look.muted) }) else null, onClick = if (open) ({ Account.browse(c, a.url) }) else null)
    } }
}

@Composable private fun Due(now: State<Long>) {
    val c = LocalContext.current
    val list by fromStore("entries") { myEntries.mapIndexedNotNull { i, x -> x.at?.let { Triple(i, x.title, it) } }.sortedBy { it.third }.take(3) }
    if (list.isEmpty()) return
    Spacer(Modifier.height(14.dp)); Part("Reminders", "+ Add") { newEntry(Entry(kind = 1)) }
    Stack { list.forEach { (i, title, at) -> val late by remember(at) { derivedStateOf { at <= now.value } }
        CardLine(title, sub = (if (late) "Due · " else "") + remember(at) { timeText(c, at) }, late = late, lead = { Sketch("bell", 34.dp) }) { Nav.go("edit/$i") } } }
}

@Composable private fun SavedJobs() {
    val list by fromStore("me", "examFav") { if (Me.wantsJobs) Jobs.saved.filter { it in Jobs.all.indices }.take(3) else emptyList() }
    if (list.isEmpty()) return
    Spacer(Modifier.height(14.dp)); Part("Saved jobs", "See all") { Nav.go("saved") }
    Stack { list.forEach { i -> val j = Jobs.all[i]; CardLine(j.name, sub = "${j.org} · ${j.pay}", lead = { JobPhoto(j, Modifier.size(46.dp)) }) { Nav.go("role/$i") } } }
}

@Composable private fun Latest(news: List<Notice>?) {
    if (news.isNullOrEmpty()) return
    Spacer(Modifier.height(14.dp)); Part("Latest updates", "See all") { Nav.go("updates") }
    Stack { news.take(3).forEach { a -> CardLine(a.title, sub = dayText(a.date), end = null) { Nav.go("updates") } } }
}
