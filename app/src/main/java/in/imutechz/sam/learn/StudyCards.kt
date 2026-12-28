package `in`.imutechz.sam.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import `in`.imutechz.sam.R
import `in`.imutechz.sam.start
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap

/** The drawable of a job. Written out, so the build keeps every picture. */
internal val Job.photo: Int get() = when (pic) {
    "city1" -> R.drawable.city1; "rail4" -> R.drawable.rail4; "ship4" -> R.drawable.ship4; "tax1" -> R.drawable.tax1; "library4" -> R.drawable.library4
    "rail13" -> R.drawable.rail13; "law4" -> R.drawable.law4; "airport4" -> R.drawable.airport4; "bridge16" -> R.drawable.bridge16; "bridge7" -> R.drawable.bridge7; else -> R.drawable.coding10
}
@Composable internal fun JobPhoto(j: Job, modifier: Modifier = Modifier, round: Dp = 14.dp, back: Color = look.soft) = AsyncImage(j.photo, null, modifier.clip(RoundedCornerShape(round)).background(back), contentScale = ContentScale.Crop)

/** A card with one line: picture, name, a smaller line. */
@Composable internal fun CardLine(title: String, modifier: Modifier = Modifier, sub: String? = null, late: Boolean = false, strong: Boolean = true, lead: (@Composable () -> Unit)? = null, end: (@Composable () -> Unit)? = { Ico(Icons.Chevron, 19.dp, look.muted) }, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(22.dp)
    Row(modifier.fillMaxWidth().then(if (onClick != null) Modifier.tap(shape = shape, onClick = onClick) else Modifier.clip(shape)).background(look.card).border(1.dp, look.line, shape).heightIn(min = 62.dp).padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        if (lead != null) { lead(); Spacer(Modifier.width(13.dp)) }
        Column(Modifier.weight(1f)) { Text(title, style = if (strong) Type.strong else Type.body, maxLines = 3, overflow = TextOverflow.Ellipsis); if (!sub.isNullOrBlank()) Text(sub, Modifier.padding(top = 2.dp), style = Type.small, color = if (late) look.alert else look.muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        if (end != null) { Spacer(Modifier.width(10.dp)); end() }
    }
}
/** Words that can be tapped, 44 dp high. */
@Composable internal fun WordLink(text: String, modifier: Modifier = Modifier, out: Boolean = false, onClick: () -> Unit) =
    Row(modifier.heightIn(min = 44.dp).tap(shape = RoundedCornerShape(12.dp), onClick = onClick).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Type.strong.copy(fontSize = Type.small.fontSize * 1.1f), color = look.link); if (out) { Spacer(Modifier.width(6.dp)); Ico(Icons.Out, 16.dp, look.link) }
    }
/** The name of a part of the page with a link at the end. */
@Composable internal fun Part(title: String, link: String? = null, modifier: Modifier = Modifier, onLink: () -> Unit = {}) =
    Row(modifier.fillMaxWidth().padding(start = Side + 2.dp, end = Side - 8.dp).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = Type.head, maxLines = 2, overflow = TextOverflow.Ellipsis); if (link != null) WordLink(link, onClick = onLink)
    }

/** YouTube's picture of a video with a small play [mark]. */
@Composable internal fun ClipThumb(id: String, modifier: Modifier = Modifier, mark: Boolean = true) = Box(modifier.clip(RoundedCornerShape(14.dp)).background(look.soft), Alignment.BottomStart) {
    AsyncImage("https://i.ytimg.com/vi/$id/mqdefault.jpg", null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
    if (mark) Box(Modifier.padding(7.dp).size(28.dp).background(Color.White, CircleShape), Alignment.Center) { Ico(Icons.Play, 16.dp, Color(0xFF1D1C22)) }
}
