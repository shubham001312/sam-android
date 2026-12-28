package `in`.imutechz.sam.play

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One band of the equaliser for two ears: a bell around [hertz], its gain in decibels. The well-known formulas of Robert Bristow-Johnson.
 * The outer bands are shelves: "Bass" lifts everything below, "14k" everything above.
 */
internal class Band(private val hertz: Double, private val kind: Kind) {
    enum class Kind { LOW, BELL, HIGH }
    private var b0 = 1.0; private var b1 = 0.0; private var b2 = 0.0; private var a1 = 0.0; private var a2 = 0.0
    private val x1 = DoubleArray(2); private val x2 = DoubleArray(2); private val y1 = DoubleArray(2); private val y2 = DoubleArray(2)
    var flat = true; private set

    fun tune(decibels: Double, rate: Int) {
        flat = abs(decibels) < .05; if (flat) { b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0; return }
        // Above a third of the rate there is nothing left to shape.
        val w = 2 * PI * hertz.coerceAtMost(rate / 3.0) / rate; val a = 10.0.pow(decibels / 40); val c = cos(w); val s = sin(w)
        val a0: Double
        if (kind == Kind.BELL) { val q = s / (2 * .9); a0 = 1 + q / a; b0 = 1 + q * a; b1 = -2 * c; b2 = 1 - q * a; a1 = -2 * c; a2 = 1 - q / a }
        else {
            val k = s / 2 * sqrt(2.0) * 2 * sqrt(a) / 1.0; val m = if (kind == Kind.LOW) 1 else -1
            b0 = a * ((a + 1) - m * (a - 1) * c + k); b1 = m * 2 * a * ((a - 1) - m * (a + 1) * c); b2 = a * ((a + 1) - m * (a - 1) * c - k)
            a0 = (a + 1) + m * (a - 1) * c + k; a1 = -m * 2 * ((a - 1) + m * (a + 1) * c); a2 = (a + 1) + m * (a - 1) * c - k
        }
        b0 /= a0; b1 /= a0; b2 /= a0; a1 /= a0; a2 /= a0
    }
    fun pass(x: Double, ear: Int): Double {
        val y = b0 * x + b1 * x1[ear] + b2 * x2[ear] - a1 * y1[ear] - a2 * y2[ear]
        x2[ear] = x1[ear]; x1[ear] = x; y2[ear] = y1[ear]; y1[ear] = if (abs(y) < 1e-9) 0.0 else y; return y
    }
    fun rest() { x1.fill(0.0); x2.fill(0.0); y1.fill(0.0); y2.fill(0.0) }
}

/** SAM's own equaliser, part of the sound itself: the same on every phone. Always in the chain, so a knob is heard at once and nothing clicks. */
internal class Shaper : BaseAudioProcessor() {
    companion object { @Volatile var gains: List<Double> = List(5) { 0.0 } }
    private val bands = Tone.hertz.mapIndexed { k, f -> Band(f, if (k == 0) Band.Kind.LOW else if (k == Tone.hertz.lastIndex) Band.Kind.HIGH else Band.Kind.BELL) }
    /** Where the gains are now: they walk to the wanted ones, a little with every piece. */
    private val at = DoubleArray(5); private var rate = 0
    /** A boost gets half of its room by making the music quieter first; [soft] takes the rest. */
    private fun room() = 10.0.pow(-maxOf(0.0, at.max()) / 40)

    override fun onConfigure(f: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (f.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(f)
        return if (f.channelCount in 1..2) f else AudioProcessor.AudioFormat.NOT_SET
    }
    override fun queueInput(i: ByteBuffer) {
        val size = i.remaining(); if (size == 0) return; val o = replaceOutputBuffer(size); val want = gains
        if (at.all { it == 0.0 } && want.all { it == 0.0 }) { o.put(i); o.flip(); return }
        val ears = inputAudioFormat.channelCount; if (rate != inputAudioFormat.sampleRate) { rate = inputAudioFormat.sampleRate; bands.forEachIndexed { k, b -> b.tune(at[k], rate) } }
        var left = size / inputAudioFormat.bytesPerFrame
        while (left > 0) {
            val n = minOf(256, left); left -= n
            for (k in 0..4) if (at[k] != want[k]) { at[k] = if (abs(want[k] - at[k]) < .06) want[k] else at[k] + (want[k] - at[k]) * .12; bands[k].tune(at[k], rate) }
            val room = room()
            repeat(n) { for (e in 0 until ears) { var v = i.short / 32768.0 * room; for (b in bands) if (!b.flat) v = b.pass(v, e); o.putShort((soft(v) * 32767).toInt().toShort()) } }
        }
        o.flip()
    }
    override fun onFlush() { bands.forEach { it.rest() } }
    override fun onReset() { at.fill(0.0); rate = 0; bands.forEach { it.rest() } }
}
/** Loud parts are rounded, never cut: a cut is heard as crackle. Below four fifths nothing changes. */
internal fun soft(v: Double): Double { val a = abs(v); if (a <= .8) return v; val r = .8 + .2 * (1 - 1 / (1 + (a - .8) / .2)); return if (v < 0) -r else r }
