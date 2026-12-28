package `in`.imutechz.sam.music

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.GhostRows
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.ItemCard
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The last seven days, today last: the day and the seconds listened. */
internal fun lastWeek(days: Map<String, Int> = Lists.days): List<Pair<LocalDate, Int>> { val t = LocalDate.now(); return (6L downTo 0L).map { t.minusDays(it) }.map { it to (days[it.toString()] ?: 0) } }
/** "50 minutes", "3 hours" */
internal fun longTime(sec: Long): String { val m = Math.round(sec / 60.0); return when { m == 1L -> "1 minute"; m < 120 -> "$m minutes"; else -> "${Math.round(m / 60.0)} hours" } }

private class Told(val week: List<Pair<LocalDate, Int>>, val all: Long, val stars: List<Item>, val top: List<Heard>)

@Composable fun StatsPage() {
    val t = worked("heardSongs", "heardDays") { val seen = Lists.seen(); val days = Lists.days; Told(lastWeek(days), days.values.sumOf { it.toLong() }, topArtists(seen).take(10).map { it.first }, seen.take(15)) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Your listening")
        if (t == null) { Ghost(Modifier.padding(horizontal = Side).fillMaxWidth().height(270.dp), RoundedCornerShape(24.dp)); Spacer(Modifier.height(24.dp)); GhostRows(4) }
        else { val songs = remember(t) { t.top.map { it.s } }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = bottomRoom())) {
                item("week") { WeekCard(t) }
                if (t.stars.isNotEmpty()) { item("ha") { Spacer(Modifier.height(16.dp)); Heading("Top artists") }; item("stars") { LazyRow(contentPadding = PaddingValues(horizontal = Side), horizontalArrangement = Arrangement.spacedBy(13.dp)) { items(t.stars, key = { it.id }) { ItemCard(it, side = 116.dp) } } } }
                if (t.top.isEmpty()) item("none") { Quiet("No songs yet", "Play a few songs and your favourites show up here.", icon = Icons.Chart, key = "Find songs") { Nav.root("music/search") } }
                else item("hs") { Spacer(Modifier.height(10.dp)); Heading("Top songs") }
                itemsIndexed(t.top, key = { _, h -> h.s.key }, contentType = { _, _ -> "song" }) { k, h ->
                    TrackRow(h.s, listOfNotNull("${h.n} ${if (h.n == 1) "play" else "plays"}", h.s.by.ifEmpty { null }).joinToString(" · "), Modifier.animateItem().padding(horizontal = Side).padding(bottom = 9.dp), { Pic(h.s.art, Modifier.size(52.dp), RoundedCornerShape(13.dp), 160) }) { Player.play(songs, k) }
                }
            }
        }
    }
}
@Composable private fun WeekCard(t: Told) = Panel(Modifier.padding(horizontal = Side), 20.dp) {
    val week = Math.round(t.week.sumOf { it.second } / 60.0).toInt(); val high = maxOf(t.week.maxOf { it.second }, 60); var day by rememberSaveable { mutableIntStateOf(-1) }
    val up = remember { Animatable(0f) }; LaunchedEffect(Unit) { up.animateTo(1f, tween(750, easing = FastOutSlowInEasing)) }
    Text("This week you listened for", style = Type.small, color = look.muted)
    Row(Modifier.clearAndSetSemantics { contentDescription = "$week minutes" }) { Text("${(week * up.value).toInt()}", Modifier.alignByBaseline(), style = Type.big.copy(fontSize = 52.sp, lineHeight = 58.sp)); Text(" min", Modifier.alignByBaseline(), style = Type.head) }
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { t.week.forEachIndexed { k, (d, s) ->
        Column(Modifier.weight(1f).selectable(day == k, remember { MutableInteractionSource() }, null) { day = if (day == k) -1 else k }.semantics(mergeDescendants = true) { contentDescription = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + ", " + longTime(s.toLong()) }, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(88.dp), Alignment.BottomCenter) { Box(Modifier.widthIn(max = 30.dp).fillMaxWidth().fillMaxHeight((s.toFloat() / high).coerceIn(.06f, 1f)).graphicsLayer { scaleY = up.value; transformOrigin = TransformOrigin(.5f, 1f) }.background(if (day == -1 || day == k) look.link else look.soft2, RoundedCornerShape(9.dp))) }
            Spacer(Modifier.height(6.dp)); Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), Modifier.clearAndSetSemantics { }, style = Type.small, color = if (day == k) look.ink else look.muted, maxLines = 1)
        } } }
    Spacer(Modifier.height(12.dp))
    val d = t.week.getOrNull(day)
    Text(if (d != null) "${d.first.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}: ${longTime(d.second.toLong())}" else "${longTime(t.all)} since you started", style = Type.small, color = look.muted)
}
