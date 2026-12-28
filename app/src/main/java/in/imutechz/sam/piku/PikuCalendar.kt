package `in`.imutechz.sam.piku

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth

// ---- The calendar
/** One month. [draw] gives each day its look; days outside [allowed] can't be tapped. */
@Composable internal fun Month(month: YearMonth, today: LocalDate, allowed: (LocalDate) -> Boolean, kind: (LocalDate) -> Kind, noted: (LocalDate) -> Boolean, onDay: (LocalDate) -> Unit) = Column {
    val lead = month.atDay(1).dayOfWeek.value % 7; val count = month.lengthOfMonth()
    Row { listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { Text(it, Modifier.weight(1f).padding(vertical = 5.dp), style = Type.small.copy(fontSize = 12.sp), color = look.muted, textAlign = TextAlign.Center, maxLines = 1) } }
    for (row in 0 until (lead + count + 6) / 7) Row { for (col in 0..6) {
        val n = row * 7 + col - lead + 1
        if (n !in 1..count) Spacer(Modifier.weight(1f)) else {
            val d = month.atDay(n); Day(d.toEpochDay(), n, kind(d), allowed(d), d == today, noted(d), Modifier.weight(1f), onDay)
        }
    } }
}
private val dayStyle = Type.body.copy(fontWeight = FontWeight(570))
/** One day. It takes plain values only, so after a tap just the days that changed are made again and not the whole month. */
@Composable internal fun Day(at: Long, n: Int, k: Kind, can: Boolean, today: Boolean, noted: Boolean, modifier: Modifier, onDay: (LocalDate) -> Unit) {
    val d = remember(at) { LocalDate.ofEpochDay(at) }; val t = toneOf(k); val ring = look.ink
    val ink = when (k) { Kind.None -> if (can) look.ink else look.muted.copy(alpha = .45f); Kind.Period -> Color.White; else -> t.ink }
    Box(modifier.heightIn(min = 46.dp).tap(remember(d) { d.short() } + (if (k == Kind.None) "" else ", " + word(k)) + (if (today) ", today" else "") + if (noted) ", has notes" else "", enabled = can, shape = CircleShape) { onDay(d) }.drawBehind {
        val r = minOf(size.minDimension / 2 - 3.dp.toPx(), 21.dp.toPx())
        when (k) { Kind.Period -> drawCircle(t.fill, r); Kind.Expected -> drawCircle(t.dot, r - 1.dp.toPx(), style = Stroke(2.dp.toPx())); Kind.Fertile, Kind.Pms -> drawCircle(t.soft, r); Kind.None -> {} }
        if (today) drawCircle(ring, r + 2.dp.toPx(), style = Stroke(1.8.dp.toPx()))
        if (noted) drawCircle(ink, 2.3.dp.toPx(), Offset(center.x, center.y + r - 5.5.dp.toPx()))
    }.clearAndSetSemantics { }, Alignment.Center) { Text("$n", style = dayStyle, color = ink, maxLines = 1) }
}
@Composable internal fun MonthName(month: YearMonth, before: Boolean = true, after: Boolean = true, onMove: (Long) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(month.format(monthYear), Modifier.weight(1f).semantics { heading() }, style = Type.head); RoundKey(Icons.Back, "Month before", tint = look.link, icon = 21.dp, enabled = before) { onMove(-1) }; RoundKey(Icons.Chevron, "Month after", tint = look.link, icon = 21.dp, enabled = after) { onMove(1) }
}
@Composable internal fun Calendar(c: CycleData, f: Facts, month: YearMonth, open: LocalDate?, asked: Int, onMonth: (YearMonth) -> Unit, show: (LocalDate) -> Unit) = Panel {
    var only by rememberSaveable { mutableStateOf("all") }; val into = remember { BringIntoViewRequester() }; var box by remember { mutableStateOf(Size.Zero) }
    val room = with(LocalDensity.current) { bottomRoom().toPx() }; var seen by remember { mutableIntStateOf(asked) }
    // The opened day may not hide behind the small player.
    LaunchedEffect(asked) { if (asked != seen) { seen = asked; delay(60); into.bringIntoView(Rect(0f, 0f, box.width, box.height + room)) } }
    val kinds = remember(f, month) { (1..month.lengthOfMonth()).map { f.kind(month.atDay(it)) } }
    MonthName(month) { onMonth(month.plusMonths(it)) }
    Month(month, f.today, { true }, { d -> kinds[d.dayOfMonth - 1].takeIf { k -> when (only) { "all" -> true; "period" -> k == Kind.Period || k == Kind.Expected; "fertile" -> k == Kind.Fertile; else -> k == Kind.Pms } } ?: Kind.None }, { "$it" in c.notes }, show)
    FlowRow(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
        listOf(Triple("period", "Period", Kind.Period), Triple("fertile", "Fertile", Kind.Fertile), Triple("pms", "PMS", Kind.Pms), Triple("all", "All", Kind.None)).forEach { (key, name, k) ->
            val on = only == key; val t = toneOf(k); val ink = if (k == Kind.None) look.muted else t.ink; val shape = RoundedCornerShape(22.dp)
            Box(Modifier.weight(1f).heightIn(min = 44.dp).tap(role = Role.Tab, shape = shape) { only = key }.background(if (!on) Color.Transparent else if (k == Kind.None) Color(0xFF5A4650) else t.fill).border(1.5.dp, if (on) Color.Transparent else ink, shape).semantics { selected = on }.padding(horizontal = 6.dp), Alignment.Center) { Text(name, style = Type.strong.copy(fontSize = 14.5.sp), color = if (on) Color.White else ink, maxLines = 1) }
        }
    }
    Box(Modifier.bringIntoViewRequester(into).onSizeChanged { box = Size(it.width.toFloat(), it.height.toFloat()) }) { if (open == null) Text("Tap a day to mark your period or how you feel.", style = Type.small, color = look.muted) else DayBox(c, open, f.today) }
}
@Composable private fun DayBox(c: CycleData, d: LocalDate, today: LocalDate) = Column(Modifier.fillMaxWidth().background(look.soft.copy(alpha = .6f), RoundedCornerShape(20.dp)).padding(13.dp)) {
    val on = "$d" in c.days; val notes = c.notes["$d"].orEmpty()
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(9.dp), itemVerticalAlignment = Alignment.CenterVertically) { Text(d.format(wholeDay), Modifier.padding(end = 8.dp), style = Type.strong); Pick(if (on) "Period day" else "Mark as period", on, Icons.Drop) { Cycle.flip(d) } }
    if (d <= today) FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) { feelings.forEach { x -> Pick(x, x in notes) { Cycle.feel(d, x) } } }
}
@Composable internal fun Pick(text: String, on: Boolean, icon: ImageVector? = null, back: Color = look.card, modifier: Modifier = Modifier, onClick: () -> Unit) = Row(modifier.heightIn(min = 44.dp).tap(role = Role.Checkbox, shape = RoundedCornerShape(22.dp), onClick = onClick).background(if (on) look.main else back).semantics { selected = on }.padding(horizontal = 14.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    if (icon != null) Ico(icon, 17.dp, if (on) Color.White else look.link); Text(text, style = Type.strong.copy(fontSize = 14.5.sp), color = if (on) Color.White else look.ink, maxLines = 1)
}
