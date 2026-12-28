package `in`.imutechz.sam.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.chat.tutor
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.JobNews
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Sketch
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap

private val years = listOf("All years", "Year 3 · GATE", "Final semester", "Degree by cutoff", "Graduate only")
private val orders = listOf("Shortlist order", "Higher pay", "Fewer steps")
private fun steps(n: Int) = "$n step" + if (n == 1) "" else "s"
/** "11 mo|Final result" becomes "11 mo" and "Final result". */
private fun Job.milestone() = time.split('|').let { it[0] to it.getOrElse(1) { "" } }

/** The government jobs. [savedOnly] shows the bookmarked ones on a page of their own. */
@Composable fun JobsPage(savedOnly: Boolean) {
    var find by rememberSaveable { mutableStateOf("") }; var year by rememberSaveable { mutableIntStateOf(0) }; var order by rememberSaveable { mutableIntStateOf(0) }
    val mine by fromStore("examFav") { Jobs.saved }; val news = notices()
    val q = find.trim().lowercase()
    val rows = remember(q, year, order, mine, news, savedOnly) { Jobs.all.filter { j -> (!savedOnly || j.i in mine) && (year == 0 || Notices.applies(j) == year || year == 1 && j.i == 8) && q in "${j.name} ${j.org}".lowercase() }
        .let { l -> when (order) { 1 -> l.sortedByDescending { it.low }; 2 -> l.sortedBy { it.steps }; else -> l } } }
    Column(Modifier.fillMaxSize()) {
        if (savedOnly) TopBar("Saved jobs")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Side, end = Side, top = 6.dp, bottom = bottomRoom()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item("find") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FindField(find, Modifier.weight(1f)) { find = it }
                    if (!savedOnly) { Spacer(Modifier.width(9.dp)); SavedKey(mine.count { it in Jobs.all.indices }) }
                }
            }
            if (!savedOnly && q.isEmpty() && year == 0 && !news.isNullOrEmpty()) item("news") { Fresh(news) }
            item("menus") { Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { Menu("When can I apply?", years, year, Modifier.weight(1f)) { year = it }; Menu("Order", orders, order, Modifier.weight(1f)) { order = it } } }
            item("count") { FlowRow(Modifier.fillMaxWidth().padding(horizontal = 2.dp), Arrangement.SpaceBetween) { Text("${rows.size} role" + if (rows.size == 1) "" else "s", style = Type.small, color = look.muted); Text("Est. take-home / month", style = Type.small, color = look.muted) } }
            items(rows, key = { it.i }, contentType = { "job" }) { j -> JobCard(j, j.i in mine, Modifier.animateItem()) }
            if (rows.isEmpty()) item("none") { val none = savedOnly && mine.isEmpty()
                Quiet(if (none) "Bookmark a job to save it here." else "No matching jobs", if (none) "" else "Try another word or another year.", icon = if (none) Icons.Bookmark else Icons.Find, key = "Show all jobs") { find = ""; year = 0; order = 0; if (savedOnly) Nav.go("careers") }
            }
        }
    }
}

/** The three newest notices, those for the person's own jobs first. */
@Composable private fun Fresh(news: List<Notice>) { val c = LocalContext.current; val mine by fromStore("examFav", "coursesV1", "me") { JobNews.mine() }
    val top = remember(news, mine) { Jobs.order(news.filter { it.url.startsWith("https://") && it.video == null }, mine).take(3) }; if (top.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(start = 2.dp), verticalAlignment = Alignment.CenterVertically) { Text("Latest notices", Modifier.weight(1f).semantics { heading() }, style = Type.head); WordLink("See all") { Nav.go("updates") } }
        top.forEach { n -> CardLine(n.title, sub = listOf(n.head, dayText(n.date)).filter { it.isNotEmpty() }.joinToString(" · "), strong = false, end = { Ico(Icons.Out, 17.dp, look.muted) }) { Account.browse(c, n.url) } }
    }
}
@Composable private fun FindField(text: String, modifier: Modifier, onText: (String) -> Unit) {
    val focus = LocalFocusManager.current; val shape = RoundedCornerShape(27.dp)
    BasicTextField(text, { onText(it.take(80)) }, modifier.heightIn(min = 54.dp).background(look.card, shape).border(1.dp, look.line, shape).semantics { contentDescription = "Search jobs or exams" }, singleLine = true, textStyle = Type.body.copy(color = look.ink), cursorBrush = SolidColor(look.link),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() })) { field ->
        Row(Modifier.padding(start = 14.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Sketch("search", 30.dp); Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), Alignment.CenterStart) { if (text.isEmpty()) Text("Search jobs or exams", style = Type.body, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis); field() }
            if (text.isNotEmpty()) RoundKey(Icons.Close, "Clear", icon = 19.dp, tint = look.muted) { onText("") }
        }
    }
}
@Composable private fun SavedKey(n: Int) = Box {
    RoundKey(Icons.Bookmark, if (n > 0) "Saved jobs, $n" else "Saved jobs", size = 54.dp, back = look.card) { Nav.go("saved") }
    if (n > 0) Text("$n", Modifier.align(Alignment.TopEnd).offset(2.dp, (-2).dp).background(look.main, CircleShape).widthIn(min = 20.dp).padding(horizontal = 5.dp, vertical = 1.dp), style = Type.small.copy(fontSize = 12.sp), color = Color.White, textAlign = TextAlign.Center)
}

/** The current choice; a tap opens the others. */
@Composable private fun Menu(name: String, all: List<String>, on: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(modifier.tap(shape = shape) { Sheet.open {
        Text(name, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = Type.title)
        all.forEachIndexed { k, t -> Row(Modifier.fillMaxWidth().tap(shape = RoundedCornerShape(16.dp)) { Sheet.close(); onPick(k) }.heightIn(min = 54.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t, Modifier.weight(1f), style = Type.strong, color = if (k == on) look.link else look.ink); if (k == on) Ico(Icons.Check, 20.dp, look.link, "Chosen") } }
    } }.semantics { stateDescription = name }.background(look.card).border(1.dp, look.line, shape).heightIn(min = 46.dp).padding(start = 15.dp, end = 11.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(all[on], Modifier.weight(1f), style = Type.strong.copy(fontSize = 14.5.sp, lineHeight = 19.sp), maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.width(6.dp)); Ico(Icons.Down, 17.dp, look.muted)
    }
}

private val bookmarkFull = Icons.line("", 1f, "M5 21V5Q5 3 7 3H17Q19 3 19 5V21L12 16Z")
/** Saves job [j] for later, or takes it off the list. */
@Composable private fun StarKey(j: Job, on: Boolean) = Box(Modifier.size(46.dp).tap(if (on) "Remove ${j.name} from saved" else "Save ${j.name}", shape = CircleShape) { Jobs.star(j.i) }, Alignment.Center) { if (on) Ico(bookmarkFull, 25.dp, Color(0xFFFFAF68)); Ico(Icons.Bookmark, 25.dp) }

@Composable private fun JobCard(j: Job, on: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(24.dp); val (time, what) = j.milestone()
    Column(modifier.fillMaxWidth().tap(shape = shape) { Nav.go("role/${j.i}") }.background(look.card).border(1.dp, look.line, shape).padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            JobPhoto(j, Modifier.size(54.dp), 17.dp); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text(j.org, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(j.name, style = Type.strong.copy(fontSize = 17.sp, lineHeight = 21.sp), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            StarKey(j, on)
        }
        FlowRow(Modifier.padding(top = 10.dp, end = 6.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) {
            Tag(j.pay, true); Tag(if (j.i == 8) "Year 3 · GATE only" else eligibility[Notices.applies(j)]); Tag(steps(j.steps)); Tag(if (j.i == 9) "Interview" else "No interview"); Tag(if (time == "Unknown") what else "$time to ${what.lowercase()}")
        }
    }
}
@Composable private fun Tag(text: String, strong: Boolean = false) = Text(text, Modifier.background(if (strong) look.soft2 else look.soft, RoundedCornerShape(14.dp)).padding(horizontal = 11.dp, vertical = 6.dp), style = Type.small.copy(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = Type.strong.fontWeight), color = if (strong) look.ink else look.muted)

/** Everything about one job. */
@Composable fun RolePage(i: Int) {
    val j = Jobs.all[i]; val c = LocalContext.current; val on by fromStore("examFav") { i in Jobs.saved }; val course by fromStore("coursesV1") { Courses.has(i) }; val news = notices()
    val (time, what) = j.milestone(); val apply = Notices.applies(j)
    Column(Modifier.fillMaxSize()) {
        TopBar("Role details") { StarKey(j, on) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Side)) {
            JobPhoto(j, Modifier.padding(top = 4.dp).fillMaxWidth().aspectRatio(2.4f), 24.dp)
            Text(j.org, Modifier.padding(start = 2.dp, top = 18.dp), style = Type.strong.copy(fontSize = 14.5.sp), color = look.link)
            Text(j.name, Modifier.padding(start = 2.dp, top = 2.dp).semantics { heading() }, style = Type.title.copy(fontSize = 27.sp, lineHeight = 32.sp))
            FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(9.dp), Arrangement.spacedBy(9.dp)) {
                Key(if (course) "Open course" else "Build course") { Courses.build(i) }
                Key("Watch guide", quiet = true, icon = Icons.Play) { Nav.go("lesson/$i") }
            }
            Panel(Modifier.padding(top = 18.dp)) { Row(Modifier.height(IntrinsicSize.Min)) {
                Fact(j.pay, "Est. take-home / month", Modifier.weight(1f)); Box(Modifier.padding(end = 16.dp).width(1.dp).fillMaxHeight().background(look.line)); Fact(time, if (time == "Unknown") what else "To ${what.lowercase()}", Modifier.weight(1f))
            } }
            Text("Historical milestone. Joining time is unverified.", Modifier.padding(start = 2.dp, top = 8.dp), style = Type.small, color = look.muted)
            Text("What you’ll do", Modifier.padding(start = 2.dp, top = 22.dp, bottom = 5.dp).semantics { heading() }, style = Type.head)
            Text(j.about, Modifier.padding(horizontal = 2.dp), style = Type.body)
            Panel(Modifier.padding(top = 18.dp)) {
                Text("${j.steps} selection step" + if (j.steps > 1) "s" else "", style = Type.head); Text(j.stages, Modifier.padding(top = 6.dp), style = Type.body)
                Text(if (i == 9) "30-mark interview. Practise discussing a policing decision in Bengali and explaining current affairs." else "No conventional interview in the referenced cycle.", Modifier.padding(top = 8.dp), style = Type.small, color = look.muted)
            }
            Panel(Modifier.padding(top = 12.dp)) {
                Text("When can you apply?", style = Type.head)
                Text("Year 3 · ${if (i == 8) "GATE only" else "No"}\nYear 4 · ${eligibility[apply]}", Modifier.padding(top = 6.dp), style = Type.body)
                Text(when (apply) { 2 -> "Final results must meet the notice deadline."; 3 -> "Your degree must be complete by the cutoff."; else -> "Plan to apply after your result is declared." } + " Recheck the next notice.", Modifier.padding(top = 8.dp), style = Type.body)
                if (j.seats != null) Text("2025 SC vacancies · ${j.seats}" + if (j.marks != null) "\nFirst tentative allocation · ${j.marks} marks" else "", Modifier.padding(top = 8.dp), style = Type.body)
                if (JobNews.of(i).isEmpty()) Text("SAM can’t read this office’s notices by itself. Look at its site now and then.", Modifier.padding(top = 8.dp), style = Type.small, color = look.muted)
                WordLink("Official notice", Modifier.offset((-8).dp).padding(top = 4.dp), out = true) { Account.browse(c, j.notice) }
            }
            CardLine("Ask about this role", Modifier.padding(top = 12.dp), lead = { Sketch("agent", 34.dp) }) { tutor("Explain the selection stages and main trade-offs for ${j.name}") }
            val related = remember(news) { val on = JobNews.of(i); news.orEmpty().filter { n -> n.role == i || n.on.any { it in on } } }
            if (related.isNotEmpty()) { Text("Updates", Modifier.padding(start = 2.dp, top = 24.dp, bottom = 8.dp).semantics { heading() }, style = Type.head); Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { related.forEach { NoticeCard(it) } } }
            Spacer(Modifier.height(bottomRoom()))
        }
    }
}
@Composable private fun Fact(big: String, small: String, modifier: Modifier) = Column(modifier) { Text(big, style = Type.head.copy(fontSize = 21.sp)); Text(small, Modifier.padding(top = 4.dp, end = 8.dp), style = Type.small, color = look.muted) }
