package `in`.imutechz.sam.learn

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.SketchDisc
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

internal val kinds = listOf("Note", "Reminder", "Video", "Exam update")

internal fun daysTo(day: String?): Long? = runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(day)) }.getOrNull()
private val whole = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
internal fun dayText(day: String): String = runCatching { LocalDate.parse(day).format(whole) }.getOrDefault(day)
/** "25 Dec, 6:30 pm", or with a 24 hour clock when the phone uses one. */
private val clock24 = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH); internal val clock12 = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)
internal fun timeText(c: Context, at: Long): String = (if (DateFormat.is24HourFormat(c)) clock24 else clock12).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())).replace("AM", "am").replace("PM", "pm")

/** Opens the form for a new entry, filled with [x]. Also for what the AI suggests. */
fun newEntry(x: Entry = Entry()) { Draft.next = x; Nav.go("edit/-1") }
internal object Draft { var next: Entry? = null; fun take(): Entry = (next ?: Entry()).also { next = null } }

private val tones = listOf(Color(0xFFE4DBFF), Color(0xFFFFE9B8), Color(0xFFFFDCC8), Color(0xFFCFE0FF))
private val drawings = listOf("pencil", "bell", "learn", "signpost")
/** Names for entries in a list. They have no number of their own, and their place changes when another one goes. */
internal fun namesOf(l: List<Entry>): List<String> { val met = HashMap<String, Int>(); return l.map { x -> val k = "${x.kind}|${x.`when`}|${x.title}|${x.body.hashCode()}"; val n = (met[k] ?: 0) + 1; met[k] = n; "$k|$n" } }
/** One of the person's own entries, number [i]. [onDone] is offered on a reminder that is due. */
@Composable internal fun EntryCard(x: Entry, i: Int, now: State<Long>, modifier: Modifier = Modifier, onDone: (() -> Unit)? = null) {
    val c = LocalContext.current; val at = remember(x) { x.at }; val late by remember(at, now) { derivedStateOf { at != null && at <= now.value } }; val day = remember(at) { at?.let { timeText(c, it) } }
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SketchDisc(drawings.getOrElse(x.kind) { "pencil" }, tones.getOrElse(x.kind) { tones[0] }, 48.dp); Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(listOfNotNull(if (late) "Due" else kinds.getOrElse(x.kind) { "Note" }, day, "AI-assisted".takeIf { x.ai }).joinToString(" · "), style = Type.small, color = if (late) look.alert else look.muted)
                Text(x.title, style = Type.strong, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            WordLink("Edit") { Nav.go("edit/$i") }
        }
        if (x.body.isNotBlank()) { Spacer(Modifier.height(10.dp)); Text(x.body, style = Type.body) }
        if (!x.video.isNullOrBlank()) { Spacer(Modifier.height(12.dp)); Key("Watch video", quiet = true, icon = Icons.Play) { Nav.go("video/$i") } }
        if (late && onDone != null) { Spacer(Modifier.height(12.dp)); Key("Done", quiet = true, icon = Icons.Check, onClick = onDone) }
    }
}
