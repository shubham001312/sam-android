package `in`.imutechz.sam.me

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Person
import `in`.imutechz.sam.ui.Art
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Mark
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.SketchDisc
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** What a person can pick in the welcome steps, made by tools/assets-me.mjs. */
@Serializable internal data class Goal(val key: String, val name: String, val line: String = "", val icon: String = "", val soft: String = "#ffffff", val strong: String = "#000000", val soon: Boolean = false)
@Serializable internal data class FieldWords(val key: String, val words: String = "")
@Serializable internal data class FieldGroup(val name: String, val fields: List<FieldWords> = emptyList())
internal object Choices {
    val goals: List<Goal> by lazy { J.decodeFromString(Art.asset("goals.json")) }
    val groups: List<FieldGroup> by lazy { J.decodeFromString(Art.asset("groups.json")) }
}
internal fun hex(s: String) = Color(android.graphics.Color.parseColor(s))

/** The soft discs behind the drawings, one colour for each group of settings. */
internal object Tone { const val you = 0xFFE4DBFF; const val feed = 0xFFFFDCC8; const val bell = 0xFFFFE9B8; const val music = 0xFFFFD0E8; const val lock = 0xFFCDF1DC; const val app = 0xFFCFE0FF; const val gone = 0xFFFFD2D2 }

/** SAM's mark, alive: it floats, turns once when [happy] becomes true or when it is touched, and keeps turning while [busy]. */
@Composable internal fun Cloud(size: Dp, modifier: Modifier = Modifier, happy: Boolean = false, busy: Boolean = false, floats: Boolean = true) {
    val turn = remember { Animatable(0f) }; val hop = remember { Animatable(0f) }; val scope = rememberCoroutineScope()
    suspend fun swirl() { scope.launch { hop.snapTo(0f); hop.animateTo(1f, tween(320, easing = FastOutSlowInEasing)); hop.animateTo(0f, tween(430, easing = CubicBezierEasing(.3f, 1.6f, .5f, 1f))) }; turn.snapTo(0f); turn.animateTo(360f, tween(1100, easing = CubicBezierEasing(.3f, .9f, .3f, 1f))) }
    LaunchedEffect(happy) { if (happy) swirl() }
    val t = rememberInfiniteTransition(label = "cloud")
    val spin = if (busy) t.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "busy") else null
    val sway = if (floats) t.animateFloat(4f, -6f, infiniteRepeatable(tween(if (busy) 1100 else 3600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "float") else null
    Mark(size, modifier.pointerInput(Unit) { detectTapGestures { scope.launch { swirl() } } }.graphicsLayer { rotationZ = turn.value + (spin?.value ?: 0f); translationY = ((sway?.value ?: 0f) - hop.value * 18f * (size / 116.dp)) * density })
}

private val googleG by lazy {
    ImageVector.Builder("google", 24.dp, 24.dp, 48f, 48f)
        .addPath(addPathNodes("M45.1 24.5c0-1.6-.1-3.1-.4-4.5H24v8.5h11.8a10.1 10.1 0 0 1-4.4 6.6v5.5h7.1c4.2-3.8 6.600-9.500 6.600-16.100Z"), fill = SolidColor(Color(0xFF4285F4)))
        .addPath(addPathNodes("M24 46c5.900 0 10.900-2 14.500-5.300l-7.100-5.500c-2 1.300-4.500 2.100-7.400 2.100-5.700 0-10.600-3.900-12.300-9.100H4.300v5.700A22 22 0 0 0 24 46Z"), fill = SolidColor(Color(0xFF34A853)))
        .addPath(addPathNodes("M11.700 28.200a13.200 13.200 0 0 1 0-8.400v-5.700H4.300a22 22 0 0 0 0 19.800l7.400-5.700Z"), fill = SolidColor(Color(0xFFFBBC05)))
        .addPath(addPathNodes("M24 10.700c3.200 0 6.100 1.100 8.400 3.300l6.300-6.300A22 22 0 0 0 4.300 14.100l7.400 5.700C13.400 14.600 18.300 10.700 24 10.700Z"), fill = SolidColor(Color(0xFFEA4335))).build()
}
/** Google's button always looks the same: white, dark words, its own mark. */
@Composable internal fun GoogleKey(text: String, modifier: Modifier = Modifier, tall: Dp = 52.dp, enabled: Boolean = true, onClick: () -> Unit) {
    val s = RoundedCornerShape(tall / 2)
    Row(modifier.heightIn(min = tall).tap(enabled = enabled, shape = s, onClick = onClick).background(Color.White).border(1.dp, Color(0xFFC9C5D8), s).padding(horizontal = 20.dp, vertical = 10.dp), Arrangement.Center, Alignment.CenterVertically) {
        Image(googleG, null, Modifier.size(20.dp)); Spacer(Modifier.width(11.dp)); Text(text, style = Type.strong, color = Color(0xFF1F1F1F), textAlign = TextAlign.Center)
    }
}

/** The largest size that fits, asked from the top: nearly every word fits at once, so one measuring is enough instead of five. */
private data class Fitting(val most: Float) : TextAutoSize {
    override fun androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope.getFontSize(constraints: androidx.compose.ui.unit.Constraints, text: androidx.compose.ui.text.AnnotatedString): TextUnit {
        var s = most; while (s > 6.5f) { val r = performLayout(constraints, text, s.sp); if (!r.didOverflowWidth && !r.didOverflowHeight) break; s -= .5f }; return maxOf(s, 6.5f).sp
    }
}
/** One line of text that gets smaller instead of being cut. */
@Composable internal fun FitText(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = look.ink, style: TextStyle = Type.strong) =
    BasicText(text, modifier, style.copy(color = color, textAlign = TextAlign.Center, lineHeight = size * 1.3f), maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, autoSize = remember(size) { Fitting(size.value) })

/** A card of setting lines. Put [Rule] between them. */
@Composable internal fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Panel(modifier, 0.dp, content)
@Composable internal fun Rule() = Box(Modifier.fillMaxWidth().height(1.dp).background(look.line))
private val edge = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
/** One setting: like [`in`.imutechz.sam.ui.Line], but its words are never cut, however large the phone writes them. */
@Composable internal fun SetLine(name: String, line: String?, modifier: Modifier = edge, end: (@Composable () -> Unit)? = { Ico(Icons.Chevron, 19.dp, look.muted) }, onClick: (() -> Unit)? = null, lead: @Composable () -> Unit) =
    Row(modifier.fillMaxWidth().then(if (onClick != null) Modifier.tap(shape = RoundedCornerShape(18.dp), onClick = onClick) else Modifier).heightIn(min = 58.dp).padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        lead(); Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) { Text(name, style = Type.strong); if (!line.isNullOrBlank()) Text(line, style = Type.small, color = look.muted) }
        if (end != null) { Spacer(Modifier.width(10.dp)); end() }
    }
@Composable internal fun SetRow(mark: String, tone: Long, name: String, line: String? = null, end: (@Composable () -> Unit)? = { Ico(Icons.Chevron, 19.dp, look.muted) }, onClick: (() -> Unit)? = null) =
    SetLine(name, line, end = end, onClick = onClick) { SketchDisc(mark, Color(tone), 42.dp) }
@Composable internal fun SetSwitch(mark: String, tone: Long, name: String, line: String, on: Boolean, onChange: (Boolean) -> Unit) =
    SetLine(name, line, Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange).then(edge), {
        Switch(on, null, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = look.main, checkedBorderColor = Color.Transparent, uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0xFF8F8B9F), uncheckedBorderColor = Color.Transparent))
    }) { SketchDisc(mark, Color(tone), 42.dp) }
/** A line that opens to show more. */
@Composable internal fun SetFold(mark: String, tone: Long, name: String, line: String, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }; val turn by animateFloatAsState(if (open) 90f else 0f, label = "fold")
    Column {
        SetLine(name, line, edge.semantics { stateDescription = if (open) "Open" else "Closed" }, { Ico(Icons.Chevron, 19.dp, look.muted, modifier = Modifier.graphicsLayer { rotationZ = turn }) }, { open = !open }) { SketchDisc(mark, Color(tone), 42.dp) }
        AnimatedVisibility(open) { Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 18.dp), Arrangement.spacedBy(11.dp), content = content) }
    }
}
/** A question before something that can't be taken back. */
internal fun askFirst(title: String, text: String, yes: String, onYes: () -> Unit) = Sheet.open {
    Text(title, style = Type.title); Spacer(Modifier.height(8.dp)); Text(text, color = look.muted); Spacer(Modifier.height(20.dp))
    Key(yes, Modifier.fillMaxWidth(), back = Color(0xFFB3123F)) { Sheet.close(); onYes() }; Spacer(Modifier.height(10.dp))
    Key("Cancel", Modifier.fillMaxWidth(), quiet = true) { Sheet.close() }
}
