package `in`.imutechz.sam.piku

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Line
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import java.time.LocalDate

@Composable internal fun About(c: CycleData, f: Facts, show: (LocalDate) -> Unit) = Panel {
    Text("About your cycle", Modifier.semantics { heading() }, style = Type.head)
    Row(Modifier.padding(vertical = 12.dp).height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) { listOf(Triple(Round, "Usual cycle", f.every), Triple(Icons.Drop, "Usual period", f.lasts)).forEach { (i, name, n) ->
        Column(Modifier.weight(1f).fillMaxHeight().background(look.soft.copy(alpha = .6f), RoundedCornerShape(20.dp)).padding(15.dp)) { Ico(i, 22.dp, look.link); Text(name, Modifier.padding(top = 7.dp, bottom = 8.dp), style = Type.small, color = look.muted); Text(daysWord(n), style = Type.title, color = look.link) }
    } }
    Text(if (f.known > 0) "Worked out from your last ${if (f.known == 1) "cycle" else "${f.known} cycles"}." else "This gets more exact after you mark your next period.", style = Type.small, color = look.muted)
    Bars(f); Habits(c, f)
    val past = remember(f) { f.periods.filter { it.from <= f.today }.reversed() }
    if (past.isNotEmpty()) Line("Past periods", Modifier.padding(top = 6.dp), sub = if (past.size == 1) "1 marked" else "${past.size} marked") { Sheet.open { Past(f, past, show) } }
}
/** The last cycles as bars: how long each was, with its period in front. */
@Composable private fun Bars(f: Facts) {
    val rows = remember(f) { f.periods.zipWithNext { a, b -> a to apart(a.from, b.from) }.filter { it.second in 15..60 }.takeLast(6).reversed() }; if (rows.isEmpty()) return
    val dates = maxOf(58.dp, widest(rows.map { it.first.from.short() }, Type.small) + 9.dp); val ends = maxOf(34.dp, widest(rows.map { "${it.second}" }, Type.strong) + 9.dp)
    val most = rows.maxOf { it.second }; val t = toneOf(Kind.Period); val back = look.soft2
    Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(9.dp)) { rows.forEach { (p, long) ->
        Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "From ${p.from.short()}: ${daysWord(long)}, period ${daysWord(p.days)}" }, verticalAlignment = Alignment.CenterVertically) {
            Text(p.from.short(), Modifier.width(dates), style = Type.small, color = look.muted, maxLines = 1)
            Box(Modifier.weight(1f)) { Box(Modifier.fillMaxWidth(long / most.toFloat()).height(16.dp).drawBehind { val r = CornerRadius(size.height / 2); drawRoundRect(back, cornerRadius = r); drawRoundRect(t.dot, size = Size((size.width * p.days / long).coerceAtLeast(size.height), size.height), cornerRadius = r) }) }
            Text("$long", Modifier.width(ends), style = Type.strong, textAlign = TextAlign.End, maxLines = 1)
        }
    } }
}
@Composable private fun Habits(c: CycleData, f: Facts) {
    val rows = remember(c, f) { habits(c.notes, f) }; if (rows.isEmpty()) return
    Text("What you often feel", Modifier.padding(top = 18.dp, bottom = 2.dp).semantics { heading() }, style = Type.strong)
    rows.forEach { Row(Modifier.fillMaxWidth().padding(top = 7.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Box(Modifier.size(8.dp).background(look.main, CircleShape)); Text(it.word, style = Type.body); Text(it.text, Modifier.weight(1f), style = Type.small, color = look.muted, textAlign = TextAlign.End) } }
}
@Composable private fun Past(f: Facts, past: List<Span>, show: (LocalDate) -> Unit) = Column {
    Text("Past periods", Modifier.padding(start = 6.dp).semantics { heading() }, style = Type.title); Text("Tap one to change its days in the calendar.", Modifier.padding(start = 6.dp, bottom = 6.dp), style = Type.small, color = look.muted)
    past.take(24).forEachIndexed { k, p -> val gap = past.getOrNull(k + 1)?.let { apart(it.from, p.from) }
        Line(if (p.days == 1) p.from.format(dayYear) else "${p.from.short()} to ${p.to.format(dayYear)}", sub = daysWord(p.days) + (if (p.contains(f.today)) ", going on now" else "") + if (gap != null) " · came after ${daysWord(gap)}" else "") { Sheet.close(); show(p.from) }
    }
}
