package `in`.imutechz.sam.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay

@Composable private fun styled(t: String): AnnotatedString {
    val c = LocalContext.current; val link = look.link; val back = look.soft2
    return remember(t, link, back) { buildAnnotatedString { Writer(this, link, back) { Account.browse(c, it.replaceFirst("http://", "https://")) }.line(t) } }
}

// ---- The parts
private val answer = Type.body.copy(fontSize = 16.5.sp, lineHeight = 25.5.sp)
@Composable fun Answer(text: String, modifier: Modifier = Modifier) { val b = remember(text) { cut(text) }; Parts(b, modifier) }
@Composable fun Parts(parts: List<Block>, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth()) { parts.forEachIndexed { k, b -> Part(b, k == 0) } }
@Composable private fun Part(b: Block, first: Boolean) {
    val top = if (first) 0.dp else 11.dp
    when (b) {
        is Block.Head -> Text(styled(b.text), Modifier.padding(top = if (first) 0.dp else 19.dp).semantics { heading() }, style = Type.head.copy(fontSize = when (b.level) { 1 -> 22.sp; 2 -> 20.sp; else -> 18.sp }, lineHeight = 1.28.em))
        is Block.Para -> Text(styled(b.text), Modifier.padding(top = top), style = answer)
        is Block.Bullets -> Bullets(b, Modifier.padding(top = top))
        is Block.Code -> Code(b, Modifier.padding(top = top))
        is Block.Table -> Table(b, Modifier.padding(top = top))
        is Block.Quote -> Parts(b.parts, Modifier.padding(top = top).background(look.soft, RoundedCornerShape(16.dp)).padding(horizontal = 15.dp, vertical = 11.dp))
        Block.Rule -> Box(Modifier.padding(top = 16.dp, bottom = 5.dp).fillMaxWidth().height(1.dp).background(look.main.copy(alpha = .3f)))
    }
}
@Composable private fun Bullets(l: Block.Bullets, modifier: Modifier = Modifier): Unit = Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
    l.items.forEachIndexed { k, p ->
        Row(Modifier.fillMaxWidth()) {
            Text(when (p.tick) { true -> "☑"; false -> "☐"; else -> if (l.start != null) "${l.start + k}." else "•" }, Modifier.widthIn(min = if (l.start != null) 26.dp else 18.dp).padding(end = 7.dp), style = answer.copy(fontWeight = FontWeight(700)), color = look.link)
            Column(Modifier.weight(1f)) { Text(styled(p.text), style = answer); if (p.kids != null) Bullets(p.kids, Modifier.padding(top = 5.dp)) }
        }
    }
}
@Composable private fun Code(b: Block.Code, modifier: Modifier = Modifier) {
    val c = LocalContext.current; var done by remember { mutableStateOf(false) }; if (done) LaunchedEffect(Unit) { delay(1600); done = false }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF231C47))) {
        DisableSelection { Row(Modifier.fillMaxWidth().background(Color(0x14FFFFFF)).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(b.lang, Modifier.weight(1f), style = Type.small, color = Color(0xFFCFC6F2), maxLines = 1)
            Box(Modifier.heightIn(min = 44.dp).tap("Copy this code", shape = RoundedCornerShape(12.dp)) { done = copyText(c, b.body) }.padding(horizontal = 14.dp), Alignment.Center) { Text(if (done) "Copied" else "Copy", style = Type.small, color = Color.White) }
        } }
        Text(b.body, Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 13.dp), style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 21.sp), color = Color(0xFFF2EEFF), softWrap = false)
    }
}
/** Each column is as wide as its words need, up to a limit; a wide table moves sideways. */
@Composable private fun Table(t: Block.Table, modifier: Modifier = Modifier) {
    val cols = t.top.size; val shape = RoundedCornerShape(16.dp); val line = look.line; val headBack = look.soft2
    Box(modifier.fillMaxWidth().clip(shape).background(look.card).border(1.dp, line, shape).horizontalScroll(rememberScrollState()), propagateMinConstraints = true) {
        Layout({
            Box(Modifier.background(headBack)); repeat(t.rows.size) { Box(Modifier.background(line)) }
            t.top.forEach { Text(styled(it), Modifier.padding(horizontal = 13.dp, vertical = 10.dp), style = Type.strong.copy(fontSize = 15.sp, lineHeight = 20.sp)) }
            t.rows.forEach { r -> r.forEach { Text(styled(it), Modifier.padding(horizontal = 13.dp, vertical = 10.dp), style = Type.body.copy(fontSize = 15.sp, lineHeight = 21.sp)) } }
        }) { all, room ->
            val marks = all.take(1 + t.rows.size); val cells = all.drop(1 + t.rows.size)
            val low = 72.dp.roundToPx(); val high = 230.dp.roundToPx(); val hair = 1.dp.roundToPx()
            val wide = IntArray(cols) { c -> (c until cells.size step cols).maxOf { cells[it].maxIntrinsicWidth(Constraints.Infinity) }.coerceIn(low, high) }
            val spare = room.minWidth - wide.sum(); if (spare > 0) for (c in 0 until cols) wide[c] += spare / cols + if (c < spare % cols) 1 else 0
            val put = cells.mapIndexed { k, m -> m.measure(Constraints.fixedWidth(wide[k % cols])) }; val rows = put.chunked(cols); val tall = rows.map { r -> r.maxOf { it.height } }; val w = wide.sum()
            val drawn = marks.mapIndexed { k, m -> m.measure(Constraints.fixed(w, if (k == 0) tall[0] else hair)) }
            layout(w, tall.sum()) {
                drawn[0].place(0, 0); var y = 0
                rows.forEachIndexed { r, line -> if (r > 0) drawn[r].place(0, y); var x = 0; line.forEachIndexed { c, p -> p.place(x, y); x += wide[c] }; y += tall[r] }
            }
        }
    }
}
