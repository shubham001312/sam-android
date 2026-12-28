package `in`.imutechz.sam.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlin.math.PI
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.draw.drawWithCache

internal val SESSIONS = Curriculum.outline.size
internal fun percent(done: Int) = (done * 100f / SESSIONS).roundToInt()
internal fun two(n: Int) = n.toString().padStart(2, '0')
private val DarkInk = Color(0xFF1D1C22)

/** The card "in progress": job, progress ring, Continue and View plan. It brings its own side margin. */
@Composable fun ResumeCard(i: Int) = key(i) { Resume(i) }
@Composable private fun Resume(i: Int) {
    val plan by fromStore("coursesV1") { Courses.plans[i] }; val p = plan ?: return; val j = Jobs.all[i]; val done = p.count; val next = p.next
    Column(Modifier.padding(horizontal = Side).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(look.main).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${j.org} · ${if (next < 0) "Complete" else "In progress"}", style = Type.small, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(4.dp))
                Text(j.name, Modifier.semantics { heading() }, style = Type.title, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(6.dp))
                Text("$done of $SESSIONS sessions done", style = Type.small, color = Color.White)
            }
            Spacer(Modifier.width(12.dp)); Ring(percent(done))
        }
        Spacer(Modifier.height(16.dp))
        // Below each other when large text leaves no room side by side.
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            if (next < 0) Key("See results", back = Color.White, ink = DarkInk) { Nav.go("course/$i") }
            else {
                Key("Continue", back = Color.White, ink = DarkInk) { Nav.go("session/$i/$next") }
                Key("View plan", Modifier.border(1.dp, Color.White.copy(alpha = .5f), RoundedCornerShape(26.dp)), back = Color.Transparent, ink = Color.White) { Nav.go("course/$i") }
            }
        }
    }
}
/** A white disc with a ring around it: how much of the course is done. */
@Composable private fun Ring(share: Int, side: Dp = 100.dp) = Box(Modifier.size(side).clearAndSetSemantics {}, Alignment.Center) {
    Spacer(Modifier.size(side).drawWithCache {
        val one = size.width / 100; val r = 36 * one; val w = 5 * one; val dots = 46 * one; val step = (2 * PI * dots / 72).toFloat()
        val dotted = Stroke(1.8f * one, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(.1f, step - .1f))); val thin = Stroke(1.4f * one); val thick = Stroke(w, cap = StrokeCap.Round)
        onDrawBehind {
            drawCircle(Color.White.copy(alpha = .85f), dots, style = dotted); drawCircle(Color.White.copy(alpha = .4f), r, style = thin)
            if (share > 0) drawArc(Color.White, -90f, 3.6f * share, false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = thick)
        }
    })
    // The disc cannot grow with the phone's text size, so neither does the number on it.
    Box(Modifier.size(side * .54f).background(Color.White, CircleShape), Alignment.Center) { Text("$share%", style = Type.strong.copy(fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { 14.5.dp.toSp() }, lineHeight = 18.sp, fontWeight = FontWeight(720)), color = DarkInk, maxLines = 1, softWrap = false) }
}

/** The first step for somebody without a course: the job's photo, its name and one button. */
@Composable internal fun StartCard(j: Job, over: String, button: String, onClick: () -> Unit) = Box(Modifier.padding(horizontal = Side).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(DarkInk), Alignment.BottomStart) {
    JobPhoto(j, Modifier.matchParentSize(), 0.dp, DarkInk)
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color(0x26151110), .45f to Color(0x99151110), 1f to Color(0xF0171310))))
    Column(Modifier.fillMaxWidth().heightIn(min = 240.dp).padding(22.dp), Arrangement.Bottom) {
        Text(over, style = Type.small, color = Color.White); Spacer(Modifier.height(4.dp))
        Text(j.name, Modifier.semantics { heading() }, style = Type.big.copy(fontSize = 31.sp, lineHeight = 34.sp), color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(16.dp))
        Key(button, back = Color.White, ink = DarkInk, onClick = onClick)
    }
}
/** "3 / 14 sessions", the share, and a bar. */
@Composable internal fun CourseBar(done: Int, modifier: Modifier = Modifier) = Column(modifier.semantics(mergeDescendants = true) { progressBarRangeInfo = ProgressBarRangeInfo(done.toFloat(), 0f..SESSIONS.toFloat()) }) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("$done / $SESSIONS sessions", style = Type.small, color = look.muted); Text("${percent(done)}%", style = Type.strong.copy(fontSize = 15.sp)) }
    Spacer(Modifier.height(6.dp))
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(look.soft2)) { if (done > 0) Box(Modifier.fillMaxWidth(done.toFloat() / SESSIONS).fillMaxHeight().background(look.link, CircleShape)) }
}
/** The name of a part of the page, with a short remark at the end. */
@Composable internal fun PartWith(title: String, note: String, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth().padding(horizontal = Side + 2.dp).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = Type.head); Spacer(Modifier.width(10.dp)); Text(note, style = Type.small, color = look.muted)
}
