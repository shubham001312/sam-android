package `in`.imutechz.sam.play

import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import `in`.imutechz.sam.core.Item
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import `in`.imutechz.sam.core.Store
import kotlinx.serialization.Serializable
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

/** Five gains in decibels and "moves around you". Saved as `soundShape`, as in SAM 2. */
@Serializable internal data class Shape(val gains: List<Double> = List(5) { 0.0 }, val round: Boolean = false)

/**
 * The equaliser, only for the songs SAM plays itself: YouTube's player keeps its sound to itself. The sound is shaped by [Shaper], not by the phone,
 * so it is the same everywhere and nothing else the phone plays is touched.
 */
internal object Tone {
    val hertz = listOf(60.0, 230.0, 910.0, 3600.0, 14000.0)
    val presets = linkedMapOf("Normal" to listOf(0.0, 0.0, 0.0, 0.0, 0.0), "Bass" to listOf(9.0, 6.0, 0.0, 0.0, 1.0), "Vocal" to listOf(-4.0, -1.0, 5.0, 4.0, 0.0), "Bright" to listOf(-2.0, 0.0, 1.0, 5.0, 8.0), "Party" to listOf(7.0, 3.0, -1.0, 3.0, 7.0), "Night" to listOf(-6.0, -2.0, 2.0, -1.0, -5.0))
    var shape by mutableStateOf(Shape()); private set
    /** Sound is only offered for a song it really changes. */
    fun fits(s: Item?) = s != null && !s.isYt

    fun start() { shape = Store.json("soundShape", Shape()).takeIf { it.gains.size == 5 } ?: Shape(); Around.on = shape.round }
    /** Heard at once. Saved when [keep]: while a knob moves nothing is written. */
    fun set(gains: List<Double> = shape.gains, round: Boolean = shape.round, keep: Boolean = true) { shape = Shape(gains, round); Around.on = round; if (keep) Store.put("soundShape", shape); follow() }

    /** The player calls this whenever something changed. */
    fun follow() {
        Shaper.gains = shape.gains
    }
}

/** Lets the sound walk slowly from ear to ear ("8D"). It is always in the chain, so the switch works in the middle of a song. */
internal class Around : BaseAudioProcessor() {
    companion object { @Volatile var on = false }
    private var turn = 0.0; private var depth = 0.0

    override fun onConfigure(f: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (f.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(f)
        return if (f.channelCount in 1..2) AudioProcessor.AudioFormat(f.sampleRate, 2, C.ENCODING_PCM_16BIT) else AudioProcessor.AudioFormat.NOT_SET
    }
    override fun queueInput(i: ByteBuffer) {
        val mono = inputAudioFormat.channelCount == 1; val frames = i.remaining() / inputAudioFormat.bytesPerFrame; if (frames == 0) return
        val o = replaceOutputBuffer(frames * 4)
        if (!on && depth == 0.0 && !mono) { o.put(i); o.flip(); return }
        var left = frames
        while (left > 0) {
            val n = minOf(64, left); left -= n
            depth += ((if (on) .85 else 0.0) - depth) * .035; if (!on && depth < .002) depth = 0.0
            turn = (turn + 2 * PI * .12 * n / inputAudioFormat.sampleRate) % (2 * PI)
            val p = sin(turn) * depth; val x = (if (p <= 0) p + 1 else p) * PI / 2; val a = cos(x); val b = sin(x); val soft = 1 - .3 * depth
            repeat(n) {
                val l = i.short.toDouble(); val r = if (mono) l else i.short.toDouble()
                val toL = if (p <= 0) l + r * a else l * a; val toR = if (p <= 0) r * b else r + l * b
                o.putShort((toL * soft).toInt().coerceIn(-32768, 32767).toShort()); o.putShort((toR * soft).toInt().coerceIn(-32768, 32767).toShort())
            }
        }
        o.flip()
    }
    override fun onReset() { turn = 0.0; depth = 0.0 }
}
/** Twice the usual sound in hand, so a busy phone is not heard as a gap. */
internal class Voices(c: Context) : DefaultRenderersFactory(c) {
    override fun buildAudioSink(c: Context, float: Boolean, params: Boolean): AudioSink = DefaultAudioSink.Builder(c).setAudioTrackBufferSizeProvider(DefaultAudioTrackBufferSizeProvider.Builder().setMinPcmBufferDurationUs(500_000).setMaxPcmBufferDurationUs(1_000_000).build()).setEnableAudioTrackPlaybackParams(params).setAudioProcessors(arrayOf(Shaper(), Around())).build()
}
