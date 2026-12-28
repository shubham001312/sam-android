package `in`.imutechz.sam.piku

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import java.time.LocalDate
import java.time.YearMonth

// ---- The first questions, and changing the usual lengths later
@Composable internal fun Setup(c: CycleData?, today: LocalDate, onDone: () -> Unit) {
    var start by rememberSaveable { mutableStateOf<String?>(null) }; var length by rememberSaveable { mutableIntStateOf(c?.length ?: 5) }; var cycle by rememberSaveable { mutableIntStateOf(c?.cycle ?: 28) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Side)) {
        Text(if (c != null) "Your usual lengths" else "Keep track of your period", Modifier.padding(top = 18.dp).semantics { heading() }, style = Type.big)
        Text(if (c != null) "SAM uses these until it learns from your own dates." else "See what’s coming, and mark how you feel. Only on this phone.", Modifier.padding(top = 10.dp, bottom = 12.dp), color = look.muted)
        val from = start?.let(LocalDate::parse); val day = if (from == null) null else (apart(from, today) % cycle)
        Wheel(List(cycle) { k -> if (k < length) Kind.Period else if (k in cycle - 19..cycle - 14) Kind.Fertile else if (k >= cycle - 4) Kind.Pms else Kind.None }, day ?: 0, if (day == null) Words("One cycle", "$cycle days", "Pick your last period below") else Words("Next period in", daysWord(cycle - day), "Around ${today.plusDays((cycle - day).toLong()).short()}"), Modifier.padding(horizontal = 26.dp).padding(bottom = 16.dp), done = day ?: 0)
        Panel(pad = 20.dp) {
            if (c == null) {
                Text("When did your last period start?", style = Type.strong)
                Row(Modifier.padding(top = 9.dp, bottom = 18.dp).fillMaxWidth().tap(shape = RoundedCornerShape(18.dp)) { Sheet.open { DayPicker(start?.let(LocalDate::parse), today) { start = "$it" } } }.border(1.dp, look.line, RoundedCornerShape(18.dp)).heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(start?.let { LocalDate.parse(it).format(dayYear) } ?: "Choose the day", Modifier.weight(1f), color = if (start == null) look.muted else look.ink); Ico(Dates, 22.dp, look.link)
                }
            }
            Count("A period lasts", length, 2..10) { length = it }; Spacer(Modifier.height(18.dp)); Count("From one start to the next", cycle, 18..45) { cycle = it }
            if (c == null) Text("Not sure? Leave these as they are.", Modifier.padding(top = 16.dp), style = Type.small, color = look.muted)
        }
        Spacer(Modifier.height(18.dp))
        Key(if (c != null) "Save" else "Start", Modifier.fillMaxWidth()) {
            val from = start?.let(LocalDate::parse)
            if (c != null) { Cycle.lengths(length, cycle); onDone() } else if (from == null) Toast.say("Choose the day your last period started") else Cycle.begin(from, length, cycle)
        }
        if (c != null) { Spacer(Modifier.height(9.dp)); Key("Cancel", Modifier.fillMaxWidth(), quiet = true, onClick = onDone) }
        else Text("The dates PIKU shows are estimates. They are not birth control.", Modifier.padding(top = 16.dp), style = Type.small, color = look.muted)
        Spacer(Modifier.height(bottomRoom()))
    }
}
internal val Dates = Icons.line("M6 5.500h12a2 2 0 0 1 2 2V18a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V7.500a2 2 0 0 1 2-2ZM4 10h16M8 3.500v4M16 3.500v4")
@Composable private fun Count(label: String, n: Int, range: IntRange, onChange: (Int) -> Unit) = Column {
    Text(label, style = Type.strong)
    Row(Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundKey(Minus, "Less", back = look.soft, tint = look.link, enabled = n > range.first) { onChange(n - 1) }
        Row(Modifier.weight(1f).semantics(mergeDescendants = true) { }, Arrangement.Center, Alignment.CenterVertically) { Text("$n", style = Type.title); Text("days", Modifier.padding(start = 9.dp), style = Type.small, color = look.muted) }
        RoundKey(Icons.Plus, "More", back = look.soft, tint = look.link, enabled = n < range.last) { onChange(n + 1) }
    }
}
private val Minus = Icons.line("M5 12h14")
/** The last four months, up to today. */
@Composable private fun DayPicker(now: LocalDate?, today: LocalDate, onPick: (LocalDate) -> Unit) = Column {
    val first = today.minusDays(120); var month by remember { mutableStateOf(YearMonth.from(now ?: today)) }
    Text("When did it start?", Modifier.padding(bottom = 6.dp), style = Type.title)
    MonthName(month, month > YearMonth.from(first), month < YearMonth.from(today)) { month = month.plusMonths(it) }
    Month(month, today, { it in first..today }, { if (it == now) Kind.Period else Kind.None }, { false }) { onPick(it); Sheet.close() }
}
