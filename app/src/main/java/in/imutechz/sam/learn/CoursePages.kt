package `in`.imutechz.sam.learn

import `in`.imutechz.sam.ui.Pop
import `in`.imutechz.sam.ui.spot
import `in`.imutechz.sam.ui.Spot
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.chat.tutor
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.ui.Else
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Sketch
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** From a session to its plan: back to the plan it was opened from, or the plan in its place. */
private fun toPlan(i: Int) { if (Nav.stack.getOrNull(Nav.stack.lastIndex - 1)?.path == "course/$i") Nav.back() else Nav.replace("course/$i") }

@Composable fun CoursePage(i: Int) {
    val plan by fromStore("coursesV1") { Courses.plans[i] }; val p = plan ?: return Else("courses"); val j = Jobs.all[i]; val c = LocalContext.current
    LaunchedEffect(i) { Courses.use(i) }
    val scores = remember(p) { Curriculum.outline.indices.map { if (p.answers[it].isNullOrEmpty()) 0 else Curriculum.score(Jobs.all, i, p, it) } }
    val total = p.answers.values.sumOf { it.size }; val right = scores.sum(); val next = p.next
    Column(Modifier.fillMaxSize()) {
        TopBar("My course")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(horizontal = Side, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                JobPhoto(j, Modifier.size(66.dp), 18.dp); Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) { Text("${j.org} · Foundation", style = Type.small, color = look.link); Text(j.name, Modifier.semantics { heading() }, style = Type.title, maxLines = 3, overflow = TextOverflow.Ellipsis) }
            }
            CourseBar(p.count, Modifier.padding(horizontal = Side, vertical = 10.dp)); Spacer(Modifier.height(8.dp))
            if (next < 0) Result(i, p, right, total, scores[Curriculum.FINAL]) else Panel(Modifier.padding(horizontal = Side), 20.dp) {
                Text("Up next · ${two(next + 1)} / $SESSIONS", style = Type.small, color = look.link); Spacer(Modifier.height(5.dp))
                Text(Curriculum.title(i, p, next), style = Type.title); Spacer(Modifier.height(6.dp))
                Text(when (next) {
                    Curriculum.QUIZ -> "Five questions to set the lesson order."; Curriculum.ROLE -> "Watch the guide and check the selection process."; Curriculum.REVISION -> "Revisit the topics you missed."
                    Curriculum.FINAL -> "Ten questions. Solutions unlock when you finish."; else -> bank.getValue(Curriculum.order(i, p)[next - 2]).area + " · Example and three questions"
                }, color = look.muted); Spacer(Modifier.height(16.dp))
                Key(if (p.answers[next].isNullOrEmpty()) "Start" else "Resume") { Nav.go("session/$i/$next") }
            }
            Spacer(Modifier.height(16.dp)); PartWith("Course plan", if (total > 0) "$right / $total correct" else "53 questions")
            Panel(Modifier.padding(horizontal = Side), 0.dp) { Curriculum.outline.indices.forEach { d ->
                if (d > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(look.line))
                PlanLine(d, Curriculum.title(i, p, d), p.done(d), d == next, when { p.done(d) -> "${scores[d]}/${p.sets[d]?.size}"; d == next -> "Start"; d == Curriculum.QUIZ || d == Curriculum.REVISION -> "5 Q"; d == Curriculum.FINAL -> "10 Q"; else -> "3 Q" }) { Nav.go((if (p.done(d)) "review" else "session") + "/$i/$d") }
            } }
            Spacer(Modifier.height(14.dp))
            Text("Your progress is saved. This foundation course uses original exercises. Check the official notice for the full syllabus.", Modifier.padding(horizontal = Side + 4.dp), style = Type.small, color = look.muted)
            WordLink("Official notice", Modifier.padding(horizontal = Side - 4.dp), out = true) { Account.browse(c, j.notice) }
            Spacer(Modifier.height(bottomRoom()))
        }
    }
}
@Composable private fun Result(i: Int, p: Plan, right: Int, total: Int, final: Int) = Panel(Modifier.padding(horizontal = Side), 20.dp) {
    val weak = remember(p) { Curriculum.misses(p).take(3).map { bank.getValue(it).title } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Sketch("trophy", 64.dp); Spacer(Modifier.height(8.dp)); Text("Course complete", style = Type.title); Spacer(Modifier.height(4.dp))
        Text("$right of $total correct · Final test $final/10", textAlign = TextAlign.Center)
        if (weak.isNotEmpty()) { Spacer(Modifier.height(4.dp)); Text("Revisit ${weak.joinToString(" · ")}", color = look.muted, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(16.dp)); Key("Review final test", Modifier.fillMaxWidth()) { Nav.go("review/$i/${Curriculum.FINAL}") }
        Spacer(Modifier.height(8.dp)); Key("New test", Modifier.fillMaxWidth(), quiet = true) { Courses.retryFinal(i) }
    }
}
@Composable private fun PlanLine(d: Int, title: String, done: Boolean, now: Boolean, end: String, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().tap(enabled = done || now, onClick = onClick).background(if (now) look.soft else Color.Transparent).heightIn(min = 58.dp).padding(horizontal = 15.dp, vertical = 10.dp).semantics { stateDescription = if (done) "Done" else if (now) "Up next" else "Locked" }, verticalAlignment = Alignment.CenterVertically) {
        Badge(two(d + 1), now, if (done) look.soft2 else look.soft, Icons.Check.takeIf { done }); Spacer(Modifier.width(13.dp))
        Text(title, Modifier.weight(1f), style = Type.strong, color = if (done || now) look.ink else look.muted); Spacer(Modifier.width(10.dp))
        Text(end, style = Type.small, color = if (now) look.link else look.muted)
    }
/** The small square with a number or letter. [on] fills it with the main colour. */
@Composable private fun Badge(text: String, on: Boolean, back: Color = look.soft, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) =
    Box(Modifier.sizeIn(minWidth = 34.dp, minHeight = 34.dp).background(if (on) look.main else back, RoundedCornerShape(10.dp)).padding(horizontal = 5.dp), Alignment.Center) {
        val ink = if (on) Color.White else look.ink; if (icon != null) Ico(icon, 19.dp, ink) else Text(text, style = Type.small.copy(fontWeight = Type.strong.fontWeight), color = ink, maxLines = 1)
    }

/** One session, question by question, or its answers again with [review]. */
@Composable fun SessionPage(i: Int, d: Int, review: Boolean) {
    val path = (if (review) "review" else "session") + "/$i/$d"
    val plan by fromStore("coursesV1") { Courses.plans[i] }; val kept = plan
    if (kept == null || i !in Jobs.all.indices) return Else("courses")
    val fits = d in Curriculum.outline.indices && if (kept.done(d)) review || d != Curriculum.FINAL else !review && d == kept.next
    if (!fits) return LaunchedEffect(path) { if (Nav.here.path == path) toPlan(i) }
    // Choosing the questions gives the same ones every time, so they can be shown before they are saved.
    LaunchedEffect(path) { Courses.open(i, d) }
    val p = remember(kept) { Curriculum.withSet(i, kept, d) }; val size = p.sets.getValue(d).size; val answers = p.answers[d].orEmpty()
    var at by rememberSaveable { mutableIntStateOf(if (review) 0 else answers.size.coerceAtMost(size - 1)) }
    val n = at.coerceIn(0, minOf(answers.size, size - 1)); val scroll = rememberScrollState(); val run = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        TopBar(if (review) "Review answers" else "Study") { WordLink("Plan") { toPlan(i) } }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = Side)) {
            Text("${Jobs.all[i].org} · Session ${two(d + 1)}", style = Type.small, color = look.muted); Spacer(Modifier.height(3.dp))
            Text(Curriculum.title(i, p, d), Modifier.semantics { heading() }, style = Type.title); Spacer(Modifier.height(14.dp))
            if (n == 0) Intro(i, d, p)
            androidx.compose.runtime.key(n) {
                Exercise(i, d, n, p, review, onAnswer = { choice ->
                    Courses.answer(i, d, n, choice)
                    // The last answer of a session that went well: chalk pieces fly.
                    if (n == size - 1) Courses.plans[i]?.let { if (it.done(d) && Curriculum.score(Jobs.all, i, it, d) * 10 >= size * 6) Pop.party() }
                    // In the final test the next question follows at once and the answers wait for the end.
                    if (d == Curriculum.FINAL && n < size - 1) { at = n + 1; run.launch { scroll.scrollTo(0) } }
                }, onNext = { at = n + 1; run.launch { scroll.scrollTo(0) } })
            }
            if (answers.size > n && n == size - 1) { Spacer(Modifier.height(12.dp)); Panel { Row(verticalAlignment = Alignment.CenterVertically) {
                Sketch("done", 40.dp); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text("${remember(p) { Curriculum.score(Jobs.all, i, p, d) }} / $size correct", style = Type.strong); Text(if (d == Curriculum.QUIZ) "Lesson order saved. Missed topics come first." else "Session saved.", style = Type.small, color = look.muted) }
            } } }
            Spacer(Modifier.height(bottomRoom()))
        }
    }
}
/** Before the first question: the idea and a worked example, or the job itself. */
@Composable private fun ColumnScope.Intro(i: Int, d: Int, p: Plan) {
    val j = Jobs.all[i]; val c = LocalContext.current
    if (d == Curriculum.ROLE) Panel {
        Text(j.name, style = Type.strong); Spacer(Modifier.height(5.dp)); Text(j.about); Spacer(Modifier.height(8.dp)); Text("${j.org} · ${j.stages}", color = look.muted); Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) { Key("Video guide", quiet = true, icon = Icons.Play) { Nav.go("lesson/$i") }; WordLink("Notice", out = true) { Account.browse(c, j.notice) } }
    }
    if (d in Curriculum.lessons) {
        val t = bank.getValue(p.sets.getValue(d)[0].topic); val clip = remember(t.key) { Videos.picks.indexOfFirst { it.topic == t.key } }
        Panel {
            Text(t.area, style = Type.small, color = look.link); Spacer(Modifier.height(5.dp)); Text(t.rule); Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().background(look.soft, RoundedCornerShape(16.dp)).padding(14.dp)) { Text("Worked example", style = Type.strong); Spacer(Modifier.height(3.dp)); Text(t.example) }
        }
        if (clip >= 0) { Spacer(Modifier.height(10.dp)); CardLine(Videos.picks[clip].title, sub = "Video lesson", lead = { Sketch("learn", 38.dp) }, end = { Ico(Icons.Play, 22.dp, look.link) }) { Nav.go("watch/$clip") } }
    }
    if (d == Curriculum.ROLE || d in Curriculum.lessons) Spacer(Modifier.height(12.dp))
}
@Composable private fun Exercise(i: Int, d: Int, n: Int, p: Plan, review: Boolean, onAnswer: (Int) -> Unit, onNext: () -> Unit) {
    val q = remember(i, d, n, p.sets[d]) { Curriculum.question(Jobs.all, i, p, d, n) }; val size = p.sets.getValue(d).size; val mine = p.answers[d]?.getOrNull(n)
    val show = mine != null && (d != Curriculum.FINAL || review); val next = p.next
    // A second tap meant for the last button must not answer the new question.
    val born = remember { SystemClock.uptimeMillis() }; var fresh by remember { mutableStateOf(false) }
    val below = remember { BringIntoViewRequester() }; var wide by remember { mutableIntStateOf(0) }; var high by remember { mutableIntStateOf(0) }; val room = with(LocalDensity.current) { bottomRoom().toPx() }
    LaunchedEffect(show, fresh) { if (show && fresh) { delay(80); below.bringIntoView(Rect(0f, 0f, wide.toFloat(), high + room)) } }
    Panel {
        Text((if (review) "Review · " else "") + "Question ${n + 1} / $size" + if (d == Curriculum.FINAL && !review) " · Answers after the test" else "", style = Type.small, color = look.muted); Spacer(Modifier.height(7.dp))
        Text(q.prompt, Modifier.semantics { heading() }, style = Type.strong.copy(fontSize = 17.sp, lineHeight = 25.sp)); Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { q.choices.forEachIndexed { k, a ->
            Choice('A' + k, a, right = show && k == q.answer, picked = k == mine, wrong = show && k == mine && k != q.answer, enabled = mine == null, cheer = fresh && show && k == mine && k == q.answer) { if (SystemClock.uptimeMillis() - born > 350) { fresh = true; onAnswer(k) } }
        } }
        Column(Modifier.bringIntoViewRequester(below).onSizeChanged { wide = it.width; high = it.height }) {
            AnimatedVisibility(show, enter = fadeIn(tween(220))) { Column(Modifier.padding(top = 13.dp).fillMaxWidth().background(look.soft, RoundedCornerShape(16.dp)).padding(14.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(if (mine == q.answer) "Correct" else "Answer · ${'A' + q.answer}", style = Type.strong); Spacer(Modifier.height(3.dp)); Text(q.why)
            } }
            if (mine != null && (show || n == size - 1)) FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                when {
                    n < size - 1 -> Key("Next question", onClick = onNext)
                    d == Curriculum.QUIZ -> Key("View my plan") { toPlan(i) }
                    review || next < 0 -> Key("Back to course") { toPlan(i) }
                    else -> Key("Next session") { Nav.replace("session/$i/$next") }
                }
                if (show && mine != null) Key("Explain", quiet = true, icon = Icons.Words) {
                    tutor("Teach this exercise step by step in plain English. ${q.prompt}\nAnswer: ${q.choices[q.answer]}. My choice: ${q.choices.getOrElse(mine) { "none" }}. ${q.why}")
                }
            }
        }
    }
}
@Composable private fun Choice(letter: Char, text: String, right: Boolean, picked: Boolean, wrong: Boolean, enabled: Boolean, cheer: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp); val spot = remember { Spot() }; LaunchedEffect(cheer) { if (cheer) Pop.drops(spot) }
    Row(Modifier.fillMaxWidth().tap(enabled = enabled, shape = shape, onClick = onClick).background(if (right) look.soft2 else if (picked) look.soft else Color.Transparent).border(if (right || picked) 1.5.dp else 1.dp, if (right) look.link else if (wrong) look.alert else if (picked) look.link else look.line, shape).heightIn(min = 54.dp).padding(9.dp)
        .semantics(mergeDescendants = true) { contentDescription = "$letter. $text"; if (right) stateDescription = if (picked) "Your answer, correct" else "Correct answer" else if (picked) stateDescription = if (wrong) "Your answer, not correct" else "Your answer" }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.spot(spot)) { Badge("$letter", right) }; Spacer(Modifier.width(12.dp)); Text(text, Modifier.weight(1f), style = Type.strong)
        if (right || wrong) { Spacer(Modifier.width(8.dp)); Ico(if (right) Icons.Check else Icons.Close, 20.dp, if (right) look.link else look.alert); Spacer(Modifier.width(5.dp)) }
    }
}
