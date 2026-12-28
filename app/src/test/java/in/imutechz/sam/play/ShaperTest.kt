package `in`.imutechz.sam.play

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/** SAM's own equaliser: what a knob says is what comes out. */
class ShaperTest {
    /** How many decibels louder a pure tone comes out. */
    private fun gain(hertz: Double, rate: Int = 44100, vararg bands: Band): Double {
        var sum = 0.0; var was = 0.0
        for (n in 0 until rate) { val x = .1 * sin(2 * PI * hertz * n / rate); var y = x; bands.forEach { y = it.pass(y, 0) }; if (n > rate / 2) { sum += y * y; was += x * x } }
        return 20 * log10(sqrt(sum / was))
    }
    private fun band(f: Double, kind: Band.Kind, db: Double, rate: Int = 44100) = Band(f, kind).apply { tune(db, rate) }
    @Test fun aBellLiftsItsOwnTonesAndLeavesFarOnesAlone() {
        assertEquals(6.0, gain(910.0, 44100, band(910.0, Band.Kind.BELL, 6.0)), .1); assertEquals(-6.0, gain(910.0, 44100, band(910.0, Band.Kind.BELL, -6.0)), .1)
        assertTrue(abs(gain(40.0, 44100, band(910.0, Band.Kind.BELL, 6.0))) < .3); assertTrue(abs(gain(12000.0, 44100, band(910.0, Band.Kind.BELL, 6.0))) < .5)
    }
    @Test fun bassLiftsEverythingDeep() { assertEquals(9.0, gain(20.0, 44100, band(60.0, Band.Kind.LOW, 9.0)), 1.0); assertTrue(abs(gain(3000.0, 44100, band(60.0, Band.Kind.LOW, 9.0))) < .2) }
    @Test fun theTopLiftsEverythingHigh() { assertTrue(gain(18000.0, 48000, band(14000.0, Band.Kind.HIGH, 8.0, 48000)) > 5.5); assertTrue(abs(gain(200.0, 48000, band(14000.0, Band.Kind.HIGH, 8.0, 48000))) < .2) }
    @Test fun alsoWithSlowSpeechRates() { val b = band(14000.0, Band.Kind.HIGH, 8.0, 16000); var y = 0.0; repeat(16000) { y = b.pass(sin(it * .7), 0) }; assertTrue(abs(y) < 5) }
    @Test fun loudPartsAreRoundedNeverCut() { assertEquals(.5, soft(.5), 0.0); assertTrue(soft(3.0) < 1 && soft(3.0) > soft(1.5) && soft(1.5) > soft(.9)); assertEquals(-soft(1.2), soft(-1.2), 1e-12) }
    @Test fun nothingSetChangesNothing() { val b = band(910.0, Band.Kind.BELL, 0.0); assertTrue(b.flat); assertEquals(.3, b.pass(.3, 0), 0.0) }
}
