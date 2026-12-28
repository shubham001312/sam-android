package `in`.imutechz.sam.learn

import `in`.imutechz.sam.chat.Chat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Entries
import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val tube = Regex("(?:^|v=|youtu\\.be/|shorts/|live/|embed/)([\\w-]{11})(?:$|[?&#/])")
/** After saving, the list the entry belongs to; not a second copy of it when it is already below. */
private fun leaveTo(path: String) { if (Nav.stack.getOrNull(Nav.stack.lastIndex - 1)?.path == path) Nav.back() else Nav.replace(path) }

/** The place of [x], which was number [i]. Meanwhile it may have come due ("sent"), or moved when another phone's notes arrived. */
private fun whereIs(x: Entry, i: Int, all: List<Entry>): Int { val same = { e: Entry? -> e?.copy(sent = false) == x.copy(sent = false) }; return if (same(all.getOrNull(i))) i else all.indexOfFirst(same) }

/** Writes a new entry ([i] below 0) or changes entry number [i]. */
@Composable fun EditPage(i: Int) {
    val c = LocalContext.current; val focus = LocalFocusManager.current
    val old = remember { Entries.all.getOrNull(i) }; val first = remember { old ?: Draft.take() }
    var kind by rememberSaveable { mutableIntStateOf(first.kind.coerceIn(0, 3)) }; var title by rememberSaveable { mutableStateOf(first.title) }; var body by rememberSaveable { mutableStateOf(first.body) }
    var video by rememberSaveable { mutableStateOf(first.video.orEmpty()) }; val ai by rememberSaveable { mutableStateOf(first.ai) }
    val start = remember { runCatching { LocalDateTime.parse(first.`when`.orEmpty()) }.getOrNull() }
    var day by rememberSaveable { mutableStateOf(start?.toLocalDate()?.toString()) }; var hour by rememberSaveable { mutableStateOf(start?.toLocalTime()?.withSecond(0)?.withNano(0)?.toString()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }; var ask by rememberSaveable { mutableIntStateOf(0) }; var gone by remember { mutableStateOf(false) }

    fun save() {
        if (gone) return
        val at = if (kind == 1 && day != null && hour != null) "${day}T$hour" else null; val id = if (kind == 2) tube.find(video.trim())?.groupValues?.get(1) else null
        val moment = at?.let { Entry(`when` = it).at }; val same = at != null && at == old?.`when`
        error = when {
            title.isBlank() -> "Give it a title first."
            kind == 1 && at == null -> "Choose a date and a time."
            kind == 1 && !same && (moment ?: 0) <= System.currentTimeMillis() -> "That time has passed. Choose a later one."
            kind == 2 && id == null -> "Paste the link of a YouTube video."
            else -> null
        }
        if (error != null) return
        gone = true; focus.clearFocus(); if (old == null && ai) Chat.proposal = null
        val new = Entry(title.trim(), body.trim(), kind, id, at, ai, same && old?.sent == true, old?.cycle == true); val all = Entries.all; val k = if (old == null) -1 else whereIs(old, i, all)
        Entries.all = if (k < 0) listOf(new) + all else all.mapIndexed { n, x -> if (n == k) new else x }
        leaveTo(if (kind == 1) "alerts" else "saves")
        if (moment != null && moment > System.currentTimeMillis()) {
            if (Store["allow"] == null) main.launch { if (askToRing(c)) Toast.say("Reminder set for ${timeText(c, moment)}") } else Toast.say("Reminder set for ${timeText(c, moment)}")
        } else Toast.say("Saved")
    }
    fun delete() { if (gone) return; gone = true; val k = old?.let { whereIs(it, i, Entries.all) } ?: -1; Entries.all = Entries.all.filterIndexed { n, _ -> n != k }; leaveTo(if (old?.at != null) "alerts" else "saves"); Toast.say("Deleted") }

    val dirty = title != first.title || body != first.body || video != first.video.orEmpty() || kind != first.kind.coerceIn(0, 3) || day != start?.toLocalDate()?.toString() || hour != start?.toLocalTime()?.withSecond(0)?.withNano(0)?.toString()
    fun leave() { focus.clearFocus(); Sheet.open {
        Text("Leave without saving?", style = Type.title); Text("What you wrote here will be lost.", Modifier.padding(top = 6.dp, bottom = 18.dp), color = look.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Key("Keep writing", Modifier.weight(1f), quiet = true) { Sheet.close() }; Key("Leave", Modifier.weight(1f)) { gone = true; Sheet.close(); if (!Nav.back()) Nav.root("music") } }
    } }
    BackHandler(dirty && !gone) { leave() }

    Column(Modifier.fillMaxSize()) {
        TopBar(if (old == null) "New " + kinds[kind].lowercase() else "Edit " + kinds[kind].lowercase(), onBack = { if (dirty && !gone) leave() else if (!Nav.back()) Nav.root("music") }) {
            if (old != null) RoundKey(Icons.Bin, "Delete") { focus.clearFocus(); Sheet.open {
                Text("Delete this ${kinds[old.kind.coerceIn(0, 3)].lowercase()}?", style = Type.title); Text(old.title, Modifier.padding(top = 6.dp, bottom = 18.dp), color = look.muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Key("Keep it", Modifier.weight(1f), quiet = true) { Sheet.close() }; Key("Delete", Modifier.weight(1f), back = Color(0xFFB3123F), ink = Color.White) { Sheet.close(); delete() } }
            } }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Side)) {
            Panel(Modifier.padding(top = 4.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { kinds.forEachIndexed { k, t -> Chip(t, kind == k) { kind = k; error = null } } }
                Spacer(Modifier.height(16.dp)); Field(title, "Title", KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)) { title = it.take(150).replace('\n', ' '); error = null }
                if (kind == 1) { Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Made once, not at every letter that is typed.
                    When("Date", remember(day) { day?.let { shortDay(it) } }, Modifier.weight(1f)) { focus.clearFocus(); ask = 1 }
                    When("Time", remember(hour) { hour?.let { h -> timeText(c, LocalDate.now().atTime(LocalTime.parse(h)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()).substringAfter(", ") } }, Modifier.weight(1f)) { focus.clearFocus(); ask = 2 }
                } }
                if (kind == 2) { Spacer(Modifier.height(12.dp)); Field(video, "YouTube link", KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)) { video = it.trim().take(300); error = null } }
                Spacer(Modifier.height(12.dp)); Field(body, "Details", KeyboardOptions(KeyboardCapitalization.Sentences), lines = 4) { body = it.take(5000) }
                error?.let { Text(it, Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = Type.strong, color = look.alert) }
                Spacer(Modifier.height(18.dp)); Key("Save", Modifier.fillMaxWidth()) { save() }
            }
            Spacer(Modifier.height(bottomRoom()))
        }
    }
    if (ask == 1) AskDay(day, if (hour == null) "Next" else "OK", { ask = 0 }) { day = it; error = null; ask = if (hour == null) 2 else 0 }
    if (ask == 2) AskHour(hour, { ask = 0 }) { hour = it; error = null; ask = 0 }
}
private fun shortDay(d: String): String { val x = LocalDate.parse(d); return when (daysTo(d)) { 0L -> "Today"; 1L -> "Tomorrow"; else -> x.format(DateTimeFormatter.ofPattern(if (x.year == LocalDate.now().year) "EEE, d MMM" else "d MMM yyyy", Locale.ENGLISH)) } }

@Composable private fun Field(text: String, name: String, keys: KeyboardOptions, lines: Int = 1, onText: (String) -> Unit) = OutlinedTextField(text, onText, Modifier.fillMaxWidth(), label = { Text(name) }, textStyle = Type.body, keyboardOptions = keys, singleLine = lines == 1, minLines = lines, maxLines = if (lines == 1) 1 else 12, shape = RoundedCornerShape(18.dp),
    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = look.link, focusedLabelColor = look.link, cursorColor = look.link, unfocusedBorderColor = look.muted.copy(alpha = .4f)))
/** A field that opens a picker. */
@Composable private fun When(name: String, value: String?, modifier: Modifier, onClick: () -> Unit) = Column(modifier.tap(shape = RoundedCornerShape(18.dp), onClick = onClick).background(look.soft).padding(horizontal = 15.dp, vertical = 10.dp)) { Text(name, style = Type.small, color = look.muted); Text(value ?: "Choose", style = Type.strong, color = if (value == null) look.link else look.ink, maxLines = 2) }

@Composable private fun Word(text: String, enabled: Boolean = true, onClick: () -> Unit) = TextButton(onClick, enabled = enabled) { Text(text, style = Type.strong, color = if (enabled) look.link else look.muted) }
private object Coming : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) = !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(LocalDate.now())
    override fun isSelectableYear(year: Int) = year >= LocalDate.now().year
}
@Composable private fun AskDay(day: String?, ok: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    val y = LocalDate.now().year; val had = day?.let { LocalDate.parse(it).year } ?: y; val s = rememberDatePickerState((day?.let(LocalDate::parse) ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), yearRange = minOf(y, had)..maxOf(y + 10, had), selectableDates = Coming)
    val k = DatePickerDefaults.colors(containerColor = look.card, todayContentColor = look.link, todayDateBorderColor = look.link, currentYearContentColor = look.link)
    DatePickerDialog(onClose, { Word(ok, s.selectedDateMillis != null) { s.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) } } }, dismissButton = { Word("Cancel", onClick = onClose) }, colors = k) { DatePicker(s, Modifier.verticalScroll(rememberScrollState()), colors = k) }
}
@Composable private fun AskHour(hour: String?, onClose: () -> Unit, onPick: (String) -> Unit) {
    val at = remember { hour?.let(LocalTime::parse) ?: LocalTime.now().plusHours(1).withMinute(0) }; val s = rememberTimePickerState(at.hour, at.minute)
    val k = TimePickerDefaults.colors(clockDialColor = look.soft, clockDialSelectedContentColor = Color.White, clockDialUnselectedContentColor = look.ink, selectorColor = look.main, containerColor = look.card, periodSelectorBorderColor = look.muted, periodSelectorSelectedContainerColor = look.main, periodSelectorSelectedContentColor = Color.White, periodSelectorUnselectedContentColor = look.ink,
        timeSelectorSelectedContainerColor = look.main, timeSelectorSelectedContentColor = Color.White, timeSelectorUnselectedContainerColor = look.soft, timeSelectorUnselectedContentColor = look.ink)
    TimePickerDialog(onClose, { Word("OK") { onPick(LocalTime.of(s.hour, s.minute).toString()) } }, { Text("Time", style = Type.head) }, dismissButton = { Word("Cancel", onClick = onClose) }, containerColor = look.card) { TimePicker(s, colors = k) }
}
