package `in`.imutechz.sam.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.learn.Courses
import `in`.imutechz.sam.learn.Jobs
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Mark
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Sketch
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import `in`.imutechz.sam.learn.Notices
import `in`.imutechz.sam.learn.fromStore

/** Opens the AI helper and asks [question]. */
fun tutor(question: String) {
    if (Chat.busy) return Toast.say("A reply is already in progress.")
    Nav.go("chat"); if (!Net.online || !Chat.askNow(question)) { if (Chat.draft.text.isBlank()) Chat.write(question) }
}

internal val Again = Icons.line("M19.500 12a7.500 7.500 0 1 1-2.300-5.400M19.500 3.500v4h-4")
private val Away = Icons.line("M8 16 16 8M9.500 8H16v6.500")

@Composable fun ChatPage() {
    val c = LocalContext.current
    LaunchedEffect(Net.online) { if (Net.online || Chat.line == null) Chat.look() }
    LaunchedEffect(Unit) { if (Notices.all == null) Notices.load() }
    DisposableEffect(Unit) { onDispose { Voice.close() } }
    val empty by remember { derivedStateOf { Chat.history.isEmpty() && !Chat.busy } }; val some by remember { derivedStateOf { !empty || Chat.anyOld } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Lesson help") {
            if (!empty) RoundKey(Icons.Plus, "New chat") { Chat.new() }
            if (some) RoundKey(Icons.Dots, "Chat options") { Sheet.open { ChatMenu() } }
        }
        if (empty) Intro(Modifier.weight(1f)) else androidx.compose.runtime.key(Chat.turn) { Talk(Modifier.weight(1f)) }
        Footer(c)
    }
}

// ---- The welcome
internal class Ask(val art: String, val text: String, val run: () -> Unit)
@Composable private fun Intro(modifier: Modifier) {
    val first by fromStore("me") { Me.now?.name?.trim()?.substringBefore(' ').orEmpty() }
    val from by fromStore("me", "examFav", "coursesV1", "activeCourse") { listOf(Store["me"], Store["examFav"], Store["coursesV1"], Store["activeCourse"]) }; val asks = remember(from) { suggestions() }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Side, vertical = 12.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Mark(116.dp)
        Text(if (first.isNotEmpty()) "Hi $first, what should we study?" else "What should we study?", Modifier.widthIn(max = 300.dp).padding(top = 14.dp, bottom = 20.dp).semantics { heading() }, style = Type.title, textAlign = TextAlign.Center)
        Column(Modifier.widthIn(max = 480.dp), Arrangement.spacedBy(10.dp)) {
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) { asks.take(2).forEach { a ->
                Column(Modifier.weight(1f).fillMaxHeight().tap(shape = RoundedCornerShape(24.dp), onClick = a.run).background(look.card).padding(14.dp), Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Sketch(a.art, 34.dp); Ico(Away, 18.dp, look.muted) }
                    Text(a.text, Modifier.padding(top = 12.dp), style = Type.strong)
                }
            } }
            asks.drop(2).forEach { a -> Row(Modifier.fillMaxWidth().tap(shape = RoundedCornerShape(24.dp), onClick = a.run).background(look.card).heightIn(min = 62.dp).padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Sketch(a.art, 34.dp); Text(a.text, Modifier.weight(1f), style = Type.strong); Ico(Away, 18.dp, look.muted)
            } }
        }
    }
}
private fun suggestions(): List<Ask> {
    val me = Me.now; val jobs = Jobs.all; val saved = Jobs.saved.filter { it in jobs.indices }
    fun ask(art: String, text: String, question: String) = Ask(art, text) { tutor(question) }
    if (me?.goals?.firstOrNull() == "job") {
        val i = Courses.active().firstOrNull { it in jobs.indices } ?: saved.firstOrNull() ?: 8; val org = jobs.getOrNull(i)?.org ?: return emptyList(); val many = saved.size > 1
        return listOf(ask("pencil", "Quiz me on $org", "Give me one beginner-level practice problem for $org and wait for my answer."),
            ask("compare", if (many) "Compare saved roles" else "Compare GATE and SSC", "Compare ${if (many) "my saved roles" else "GATE CS and SSC CGL"} by eligibility and working conditions."),
            Ask("learn", "${if (Courses.has(i)) "Open" else "Build"} $org course") { Courses.build(i) })
    }
    val topics = Me.fields.filter { it != "jobs" && it != "other" }.mapNotNull { Me.allFields[it]?.topic }; val a = topics.firstOrNull() ?: "general knowledge"; val b = topics.getOrNull(1) ?: a
    return listOfNotNull(ask("pencil", "Quiz me on $a", "Give me one beginner-level practice question on $a and wait for my answer."), ask("learn", "Teach me something in $b", "Teach me one important idea in $b with a simple example."),
        ask("signpost", "Help me find a direction", "Help me find a direction. Ask me three short questions about what I enjoy, one at a time.").takeIf { me?.goals?.contains("explore") == true })
}

// ---- Panels
@Composable internal fun ColumnScope.Name(text: String) = Text(text, Modifier.padding(start = 10.dp, bottom = 6.dp).semantics { heading() }, style = Type.head)
@Composable private fun ChatMenu() = Column {
    val open = Chat.history; val old = Chat.old.orEmpty(); val reading = Chat.anyOld && Chat.old == null
    LaunchedEffect(reading) { if (reading) Chat.readOld() }
    Name("Chat")
    if (open.isNotEmpty()) { Option(Icons.Plus, "New chat") { Chat.new() }; Option(Icons.Share, "Share this chat") { Sheet.open { ShareSheet(open) } } }
    if (old.isNotEmpty() || reading) Text("Earlier chats", Modifier.padding(start = 10.dp, top = 14.dp, bottom = 4.dp).semantics { heading() }, style = Type.small, color = look.muted)
    if (reading) repeat(3) { Ghost(Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth().height(40.dp)) }
    old.forEach { o -> androidx.compose.runtime.key(o.id) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).tap(shape = RoundedCornerShape(16.dp)) { Sheet.close(); Chat.open(o.id) }.heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 6.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Ico(Icons.Words, 21.dp, look.muted); Column(Modifier.weight(1f)) { Text(o.title, style = Type.strong, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(remember(o.at) { SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(o.at)) }, style = Type.small, color = look.muted) }
        }
        RoundKey(Icons.Bin, "Delete this chat", icon = 20.dp, tint = look.muted) { Chat.drop(o.id) { if (Chat.old.isNullOrEmpty() && Chat.history.isEmpty()) Sheet.close() } }
    } } }
    if (open.isEmpty() && old.isEmpty() && !reading) Text("No chats yet.", Modifier.padding(10.dp), color = look.muted)
}
