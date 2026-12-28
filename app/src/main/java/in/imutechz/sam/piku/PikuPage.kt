package `in`.imutechz.sam.piku

import `in`.imutechz.sam.ui.Pop
import `in`.imutechz.sam.ui.spot
import `in`.imutechz.sam.ui.Spot
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import `in`.imutechz.sam.learn.askToRing
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

internal val Sun = Icons.line("M8.500 12a3.500 3.500 0 1 0 7 0a3.500 3.500 0 1 0-7 0ZM12 3v2M12 19v2M3 12h2M19 12h2M5.600 5.600 7 7M17 17l1.400 1.400M5.600 18.400 7 17M17 7l1.400-1.400")
internal val Round = Icons.line("M20 12a8 8 0 1 1-2.500-5.800M20 3v4h-4"); private val Lock = Icons.line("M7.500 11h9a2.500 2.500 0 0 1 2.500 2.500v4a2.500 2.500 0 0 1-2.500 2.500h-9a2.500 2.500 0 0 1-2.500-2.500v-4a2.500 2.500 0 0 1 2.500-2.500ZM8 11V8a4 4 0 0 1 8 0v3")

/** PIKU: a private period diary (web: cycle.js). Only for people who chose Female. Its colours come from [pikuLook]. */
@Composable fun PikuPage() {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) { today = LocalDate.now(); onPauseOrDispose { } }
    val c = Cycle.now; var setup by rememberSaveable { mutableStateOf(false) }
    if (c == null) Setup(null, today) { } else if (setup) { BackHandler { setup = false }; Setup(c, today) { setup = false } } else Diary(c, today) { setup = true }
}

@Composable private fun Diary(c: CycleData, today: LocalDate, onLengths: () -> Unit) {
    val facts = remember(c, today) { Facts(c, today) }; val context = LocalContext.current; val scope = rememberCoroutineScope()
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }; var open by rememberSaveable { mutableStateOf<String?>(null) }; var asked by remember { mutableIntStateOf(0) }
    val show: (LocalDate) -> Unit = { open = "$it"; month = YearMonth.from(it).toString(); asked++ }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Side), Arrangement.spacedBy(13.dp)) {
        Hero(facts)
        Now(c, facts)
        Coming(facts)
        Calendar(c, facts, remember(month) { YearMonth.parse(month) }, remember(open) { open?.let(LocalDate::parse) }, asked, { month = "$it"; open = null }, show)
        About(c, facts, show)
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(9.dp), Arrangement.spacedBy(9.dp)) {
            Key("Remind me", Modifier.weight(1f), back = look.card, ink = look.ink) { if (facts.last == null) Toast.say("Mark a period first") else scope.launch {
                val rings = askToRing(context); val d = Cycle.remind(facts) ?: return@launch
                Toast.say(if (rings) "I’ll remind you on ${d.short()}" else "Saved for ${d.short()}. Allow notifications for SAM so it can ring.")
            } }
            Key("Change lengths", Modifier.weight(1f), back = look.card, ink = look.ink, onClick = onLengths)
        }
        Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(9.dp)) { Ico(Lock, 19.dp, look.link); Text("Only on this phone. Your dates are never sent anywhere, and SAM’s AI never sees them.", style = Type.small.copy(fontWeight = FontWeight(650))) }
        Text("Dates are estimates. They are not birth control, so don’t use them to prevent pregnancy. See a doctor if your period is very painful, very heavy, or more than 3 months late.", style = Type.small, color = look.muted)
        Erase()
        Spacer(Modifier.height(bottomRoom()))
    }
}

/** The middle of the wheel for today. */
internal fun words(f: Facts): Words = when {
    f.last == null || f.next == null -> Words("PIKU", "Hello", "Tap below when your period starts")
    f.on -> Words("Period", "Day ${f.day}", "Next around ${f.next.short()}")
    f.late > 0 -> Words("Period late by", daysWord(f.late), "That can happen")
    f.late == 0 -> Words("Your period", "may start today", "Cycle day ${f.day}")
    else -> Words("Next period in", daysWord(-f.late), "Around ${f.next.short()}")
}
/** The middle of the wheel for another day. */
internal fun words(f: Facts, d: LocalDate, k: Kind): Words = Words(d.format(weekdayLong), d.short(), when (k) { Kind.Period -> "Period"; Kind.Expected -> "Period expected"; Kind.Fertile -> if (f.ahead.any { it.egg == d }) "Ovulation likely" else "Fertile"; Kind.Pms -> "PMS days"; else -> "Cycle day ${apart(f.last!!.from, d) + 1}" })

@Composable private fun Hero(f: Facts) {
    val from = f.last?.from; val many = if (from == null) f.every else maxOf(f.every, f.day).coerceAtMost(75); val now = if (from == null) 0 else (f.day - 1).coerceIn(0, many - 1)
    val kinds = remember(f) { if (from == null) List(many) { Kind.None } else List(many) { f.kind(from.plusDays(it.toLong())) } }
    // Another day can be looked at. After a moment the wheel goes back to today.
    var other by remember(f) { mutableStateOf<Int?>(null) }; LaunchedEffect(other) { if (other != null) { delay(3500); other = null } }
    val at = other ?: now
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Wheel(kinds, at, if (from == null || at == now) words(f) else words(f, from.plusDays(at.toLong()), kinds[at]), done = now, again = from, onPick = if (from == null) null else { k -> other = k })
        val lastDay = f.on && f.today == f.last?.to
        Key(if (!f.on) "My period started today" else if (lastDay) "Still going tomorrow" else "It ended today", Modifier.fillMaxWidth().padding(top = 6.dp)) {
            if (f.on) Toast.say(if (Cycle.ends(f.today)) "Added one more day" else "Marked as ended") else { Cycle.starts(f.today); Toast.say("Marked. Tap any day to change it.") }
        }
    }
}

/** How today feels, one tap each, and a word about these days. */
@Composable private fun Now(c: CycleData, f: Facts) = Panel {
    val notes = c.notes["${f.today}"].orEmpty(); val kind = remember(f) { f.kind(f.today) }
    Text("How do you feel today?", Modifier.semantics { heading() }, style = Type.head)
    FlowRow(Modifier.padding(top = 11.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) { (if (f.on) feelings.sortedByDescending { "flow" in it } else feelings.filterNot { "flow" in it && it !in notes }).forEach { x -> val spot = remember { Spot() }; Pick(x, x in notes, back = look.soft, modifier = Modifier.spot(spot)) { if (x == "Happy" && x !in notes) Pop.drops(spot); Cycle.feel(f.today, x) } } }
    val tip = when {
        f.last == null -> null
        f.on -> "Warmth on your belly, rest or a slow walk can ease cramps."
        f.late > 0 -> "Stress, travel or illness can move a period. If you could be pregnant, a test can tell."
        kind == Kind.Fertile -> "These are the days when getting pregnant is most likely."
        kind == Kind.Pms -> "Sleep, water and a little movement can make these days easier."
        else -> "Many people have more energy on these days."
    }
    if (tip != null) Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(9.dp)) { Ico(if (kind == Kind.Pms) Icons.Moon else if (f.on) Icons.Drop else Sun, 19.dp, toneOf(kind).ink); Text(tip, style = Type.small, color = look.muted) }
}

internal class Coming(val kind: Kind, val from: LocalDate, val to: LocalDate, val name: String, val text: String)
internal fun coming(f: Facts): List<Coming> = buildList {
    val last = f.last ?: return@buildList
    if (f.on) add(Coming(Kind.Period, f.today, last.to, "Period", "Day ${f.day} of about ${last.days}"))
    for (a in f.ahead.take(2)) {
        val p = a.period
        if (a.egg >= f.today) add(Coming(Kind.Fertile, a.egg.minusDays(5), a.egg, "Fertile days", "Ovulation around ${a.egg.short()}"))
        if (p.from.minusDays(1) >= f.today) add(Coming(Kind.Pms, p.from.minusDays(4), p.from.minusDays(1), "PMS days", "You may feel tired or low"))
        add(Coming(Kind.Expected, p.from, p.to, "Period", "About ${daysWord(f.lasts)}"))
    }
}.take(4)
@Composable private fun Coming(f: Facts) = Panel {
    val rows = remember(f) { coming(f) }; val first = Type.strong.copy(fontSize = 15.sp)
    val dates = maxOf(56.dp, widest(rows.map { it.from.short() }, first), widest(rows.map { it.to.short() }, Type.small)); val dot = 9.dp + with(LocalDensity.current) { first.lineHeight.toDp() } / 2
    Text("Coming up", Modifier.padding(bottom = 6.dp).semantics { heading() }, style = Type.head)
    if (rows.isEmpty()) Text("Mark a period to see what’s next.", color = look.muted)
    rows.forEachIndexed { k, r ->
        val t = toneOf(r.kind); val back = look.card; val thread = look.soft2
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Column(Modifier.width(dates).padding(top = 9.dp)) { Text(r.from.short(), style = first, maxLines = 1); Text(r.to.short(), style = Type.small, color = look.muted, maxLines = 1) }
            Canvas(Modifier.padding(horizontal = 8.dp).width(14.dp).fillMaxHeight()) {
                val x = size.width / 2; val y = dot.toPx(); val w = 2.dp.toPx()
                if (k > 0) drawLine(thread, Offset(x, 0f), Offset(x, y), w); if (k < rows.lastIndex) drawLine(thread, Offset(x, y), Offset(x, size.height), w)
                drawCircle(back, 6.dp.toPx(), Offset(x, y)); drawCircle(t.dot, 5.dp.toPx(), Offset(x, y), style = Stroke(3.dp.toPx()))
            }
            Row(Modifier.weight(1f).padding(bottom = 8.dp).background(look.soft.copy(alpha = if (look.dark) .55f else .5f), RoundedCornerShape(20.dp)).padding(11.dp), Arrangement.spacedBy(11.dp), Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).background(t.soft, CircleShape), Alignment.Center) { Ico(when (r.kind) { Kind.Fertile -> Sun; Kind.Pms -> Icons.Moon; else -> Icons.Drop }, 21.dp, t.ink) }
                Column(Modifier.weight(1f)) { Text(r.name, style = Type.strong, color = t.ink); Text(r.text, style = Type.small, color = look.muted) }
            }
        }
    }
}

/** Asks twice before everything goes. */
@Composable private fun Erase() {
    var sure by remember { mutableStateOf(false) }; if (sure) LaunchedEffect(Unit) { delay(4000); sure = false }
    Text(if (sure) "Tap again to delete everything" else "Delete all my cycle data", Modifier.tap(shape = RoundedCornerShape(14.dp)) { if (sure) { sure = false; Cycle.erase(); Toast.say("All cycle data deleted") } else sure = true }.heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 13.dp), style = Type.strong, color = look.alert)
}
