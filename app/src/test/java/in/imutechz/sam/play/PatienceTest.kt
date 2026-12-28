package `in`.imutechz.sam.play

import org.junit.Assert.*
import org.junit.Test

class PatienceTest {
    /** Every look until SAM gives up: the second, and what is done. */
    private fun run(began: Boolean): List<Pair<Int, Patience.Do>> { val out = ArrayList<Pair<Int, Patience.Do>>(); var t = 0; var k = 0; while (k < 100) { val was = t; t += Patience.pause(k++); val d = Patience.decide(was, t, began); out += t to d; if (d == Patience.Do.STOP) break }; return out }
    @Test fun aSongInTheMiddleKeepsWhatItLoaded() { val l = run(true); assertTrue(l.filter { it.first < 40 }.all { it.second == Patience.Do.ASK }); assertEquals(2, l.count { it.second == Patience.Do.RELOAD }); assertTrue(l.last().first >= 120) }
    @Test fun aNewSongIsNotStartedAgainAllTheTime() { val l = run(false); assertTrue(l.filter { it.first < 20 }.all { it.second == Patience.Do.ASK }); assertEquals(2, l.count { it.second == Patience.Do.RELOAD }); assertEquals(Patience.Do.STOP, l.last().second) }
    @Test fun breaksAreCountedTogether() {
        assertNull(Breaks.title(300, true, false, false))
        assertEquals("Song broke for under 5 s, YouTube, SAM in the background", Breaks.title(1200, true, true, false))
        assertEquals(Breaks.title(6000, false, false, true), Breaks.title(19_000, false, false, true))
    }
}
