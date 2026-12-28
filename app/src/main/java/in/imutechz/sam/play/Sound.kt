package `in`.imutechz.sam.play

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import kotlin.math.roundToInt

/** The equaliser: presets and five bands. Used in the player and on [SoundPage]. */
@Composable fun SoundBox() = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
    val now = Tone.shape
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Tone.presets.forEach { (name, g) -> Chip(name, g == now.gains) { Tone.set(g) } } }
    Row(Modifier.fillMaxWidth()) { Tone.hertz.forEachIndexed { k, f -> Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        Knob(now.gains[k].toFloat(), "${f.toInt()} hertz", { v -> Tone.set(Tone.shape.gains.mapIndexed { j, g -> if (j == k) v.toDouble() else g }, keep = false) }) { Tone.set() }
        Text(if (f > 999) (f / 1000).let { if (it == it.toInt().toDouble()) "${it.toInt()}k" else "${it}k" } else "${f.toInt()}", style = Type.small, color = look.muted, maxLines = 1)
    } } }
    Flip("Sound moves around you (8D)", now.round) { Tone.set(round = it) }
    Text("This works on free songs, podcasts and your own files.", style = Type.small, color = look.muted)
}
/** One standing slider, from -10 to 10 decibels. */
@Composable private fun Knob(v: Float, label: String, onMove: (Float) -> Unit, onEnd: () -> Unit) {
    val move by rememberUpdatedState(onMove); val end by rememberUpdatedState(onEnd); val track = look.ink.copy(alpha = .14f); val main = look.main
    Canvas(Modifier.size(48.dp, 140.dp).semantics { contentDescription = label; stateDescription = "${v.roundToInt()} decibels"; progressBarRangeInfo = ProgressBarRangeInfo(v, -10f..10f, 19); setProgress { move(it.coerceIn(-10f, 10f).roundToInt().toFloat()); end(); true } }
        .pointerInput(Unit) {
            val pad = 12.dp.toPx(); fun at(y: Float) = (10 - 20 * ((y - pad) / (size.height - 2 * pad)).coerceIn(0f, 1f)).roundToInt().toFloat()
            awaitEachGesture { val d = awaitFirstDown(); d.consume(); move(at(d.position.y)); while (true) { val c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break; if (c.positionChanged()) { move(at(c.position.y)) }; c.consume(); if (!c.pressed) break }; end() }
        }) {
        val pad = 12.dp.toPx(); val w = 7.dp.toPx(); val x = size.width / 2; val y = pad + (10 - v) / 20 * (size.height - 2 * pad)
        drawRoundRect(track, Offset(x - w / 2, 0f), Size(w, size.height), CornerRadius(w / 2))
        drawCircle(Color(0x33000000), 12.5.dp.toPx(), Offset(x, y + 1.dp.toPx())); drawCircle(Color.White, 11.5.dp.toPx(), Offset(x, y)); drawCircle(main, 8.5.dp.toPx(), Offset(x, y))
    }
}
internal fun soundMenu() = Sheet.open { Text("Sound", style = Type.title); Spacer(Modifier.height(14.dp)); SoundBox() }
