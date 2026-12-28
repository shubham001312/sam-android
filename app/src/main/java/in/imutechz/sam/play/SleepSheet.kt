package `in`.imutechz.sam.play

import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.me.Calm
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The longest sleep timer, in minutes. Once round the dial is one hour. */
internal const val Longest = 240

/** 85 → "1 hour 25 minutes" */
internal fun lasting(m: Int): String {
    val h = m / 60; val r = m % 60; val a = if (h == 1) "1 hour" else "$h hours"; val b = if (r == 1) "1 minute" else "$r minutes"
    return if (h == 0) b else if (r == 0) a else "$a $b"
}

/** A night sky to turn: the moon goes round, one minute at a time. While the timer runs it travels back by itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SleepSheet() {
    val at = Player.sleepAt; val song = Player.current?.live == false; val on = at != 0L
    val c = LocalContext.current; val clock = remember { DateFormat.getTimeFormat(c) }; val view = LocalView.current; val scope = rememberCoroutineScope(); val life = LocalLifecycleOwner.current.lifecycle
    var min by remember { mutableIntStateOf((Store["sleepMinutes"]?.toIntOrNull() ?: 30).coerceIn(1, Longest)) }
    /** "After this song" is chosen. */
    var after by remember { mutableStateOf(false) }
    /** A finger holds the moon. */
    var held by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    /** Where the moon is, in minutes. */
    var spot by remember { mutableFloatStateOf(0f) }
    val slide = remember { arrayOfNulls<Job>(1) }
    LaunchedEffect(song) { if (!song) after = false }

    fun alone() = !held && (Player.sleepAt != 0L || after)
    fun left(): Float = when { Player.sleepAt > 0 -> (Player.sleepAt - now) / 60_000f; Player.sleepAt < 0 || after -> if (Player.length > 0) ((Player.length - Player.now()) / Player.speed / 60).toFloat() else 0f; else -> min.toFloat() }.coerceIn(0f, Longest.toFloat())
    fun glide(to: Float) { slide[0]?.cancel(); slide[0] = scope.launch { animate(spot, to, animationSpec = spring(1f, 95f, .01f)) { v, _ -> spot = v } } }
    fun tick(strong: Boolean) { view.performHapticFeedback(if (strong) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.CLOCK_TICK) }
    /** A new time without the finger: with a running timer it counts at once. */
    fun pick(m: Int) { min = m.coerceIn(1, Longest); after = false; if (Player.sleepAt != 0L) Player.sleepIn(min, false) else glide(min.toFloat()) }
    LaunchedEffect(at, after) { if (!held) { now = System.currentTimeMillis(); glide(left()) } }
    LaunchedEffect(on || after, Calm.on) { life.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { now = System.currentTimeMillis(); if (alone() && slide[0]?.isActive != true) spot = left(); delay(if ((on || after) && !Calm.on) 1000 else 10_000) } } }

    val byTime = held || at > 0 || at == 0L && !after
    // What a screen reader hears changes once a minute, not once a second.
    val whole by remember { derivedStateOf { if (held || Player.sleepAt == 0L && !after) min else ceil(left()).toInt() } }
    val end by remember { derivedStateOf { val e = if (Player.sleepAt > 0 && !held) Player.sleepAt else now + ((if (held || !after && Player.sleepAt == 0L) min.toFloat() else left()) * 60_000).toLong(); clock.format(Date(e)) } }
    val known = byTime || Player.length > 0
    val dial: @Composable (Dp) -> Unit = { wide ->
        val said = if (byTime) lasting(whole) + (if (on && !held) " left" else "") + ", stops at $end" else "After this song" + if (known) ", about $end" else ""
        Box(Modifier.size(wide).semantics(true) {
            contentDescription = "Sleep timer"; stateDescription = said; progressBarRangeInfo = ProgressBarRangeInfo(whole.toFloat().coerceIn(0f, Longest.toFloat()), 0f..Longest.toFloat(), Longest / 5 - 1)
            setProgress { pick((it / 5).roundToInt() * 5); true }
            customActions = listOf(CustomAccessibilityAction("One minute more") { pick(whole + 1); true }, CustomAccessibilityAction("One minute less") { pick(whole - 1); true })
        }.sky(look.main).drawBehind { ring(spot) }.pointerInput(Unit) {
            turning({ spot }, { Player.sleepAt == 0L }, { held = true; min = spot.roundToInt().coerceIn(1, Longest) }, { to, jump ->
                val m = to.roundToInt().coerceIn(1, Longest); if (m != min || after) { if (m != min) tick(m % 5 == 0); min = m; after = false }
                if (jump) glide(m.toFloat()) else { slide[0]?.cancel(); spot = to.coerceIn(1f, Longest.toFloat()) }
            }) { moved -> held = false; if (moved && Player.sleepAt != 0L) Player.sleepIn(min, false) else glide(left()) }
        }, Alignment.Center) { Middle(wide, { if (!byTime) null else if (on && !held && !Calm.on) running(ceil(left() * 60).toInt()) else words(whole) }, if (byTime) "Stops at $end" else if (known) "About $end" else "") }
    }
    val keys: @Composable () -> Unit = {
        if (on) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            if (at > 0) Key("+ 5 min", Modifier.weight(1f).semantics { contentDescription = "Add 5 minutes" }, enabled = whole <= Longest - 5) { tick(true); Player.sleepMore(5) }
            Key("Turn off", Modifier.weight(1f), quiet = true) { Player.sleepIn(0, false) }
        } else {
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Arrangement.spacedBy(8.dp)) {
                for (m in listOf(15, 30, 45, 60)) Chip("$m", !after && min == m, Modifier.heightIn(min = 44.dp).semantics { contentDescription = lasting(m) }) { tick(true); pick(m) }
                if (song) Chip("After this song", after, Modifier.heightIn(min = 44.dp)) { tick(true); after = true }
            }
            Key("Start", Modifier.padding(top = 14.dp).fillMaxWidth(), icon = Icons.Moon) { Sheet.close(); if (!after) Store["sleepMinutes"] = "$min"; Player.sleepIn(if (after) -1 else min) }
        }
    }
    val name: @Composable () -> Unit = {
        Text("Sleep timer", Modifier.semantics { heading() }, style = Type.title)
        if (Player.current == null) Text("Nothing is playing yet. The timer also stops music you start later.", Modifier.padding(top = 4.dp), style = Type.small, color = look.muted)
    }
    val room = LocalConfiguration.current
    if (room.screenHeightDp < 480 && room.screenWidthDp >= 540) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(22.dp), Alignment.CenterVertically) {
        dial((room.screenHeightDp - 120).coerceIn(190, 280).dp); Column(Modifier.weight(1f)) { name(); Column(Modifier.padding(top = 16.dp)) { keys() } }
    } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth()) { name() }
        Box(Modifier.padding(vertical = 18.dp)) { dial(minOf(room.screenWidthDp - 40f, room.screenHeightDp * .42f, 310f).coerceAtLeast(200f).dp) }; keys()
    }
}

/** The time in the middle. Only this is made anew when a second passes. */
@Composable private fun Middle(wide: Dp, big: () -> AnnotatedString?, under: String) = Column(Modifier.padding(horizontal = wide * .19f).clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally) {
    // As large as the dial allows, so it fits with every text size.
    val d = LocalDensity.current; val t = big(); val h = with(d) { (wide * if (t == null) .088f else .168f).toSp() }
    Text(t ?: AnnotatedString("After this song"), style = Type.big.copy(fontSize = h, lineHeight = h * 1.15f, fontFeatureSettings = "tnum"), color = Color.White, textAlign = TextAlign.Center, maxLines = if (t == null) 2 else 1, softWrap = t == null)
    if (under.isNotEmpty()) { val s = with(d) { (wide * .062f).toSp() }; Text(under, Modifier.padding(top = 3.dp), style = Type.strong.copy(fontSize = s, lineHeight = s * 1.3f), color = Color(0xFFE4DDFF), textAlign = TextAlign.Center) }
}
private fun words(m: Int) = buildAnnotatedString {
    fun small(s: String) = withStyle(SpanStyle(fontSize = .44.em)) { append(s) }
    if (m >= 60) { append("${m / 60}"); small(" h") }; if (m >= 60 && m % 60 > 0) append(" "); if (m < 60 || m % 60 > 0) { append("${m % 60}"); small(" min") }
}
private fun running(s: Int) = AnnotatedString(if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60))
