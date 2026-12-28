package `in`.imutechz.sam.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WireTest {
    @Test fun nobodyWearsTheSameColour() { val all = dress(listOf("Asha", "Rafi", "asha", "Lata", "Om", "Zoya")); assertEquals(6, all.map { it.skin }.toSet().size); assertEquals(8, dress(List(8) { "P$it" }).size); assertEquals(dress(listOf("Asha", "Rafi")), dress(listOf("Asha", "Rafi"))) }
    @Test fun aSongKeepsItsColour() { assertEquals(hueOf("yt:60ItHLz5WEA"), hueOf("yt:60ItHLz5WEA")); assertEquals(0, hueOf(null)); assertTrue((0..200).map { hueOf("yt:$it") }.toSet() == skies.indices.toSet()) }
    @Test fun whoHoldsTheHeart() {
        val t = Touch(); t.heard("a", "hold", 1000); assertFalse(t.both); t.mine = true; assertTrue(t.both); t.heard("a", "off", 1500); assertFalse(t.both); t.heard("a", "tap", 1600); t.heard("a", "tap", 1700); assertEquals(2, t.got)
        t.heard("a", "hold", 2000); t.heard("b", "hold", 9000); t.tidy(11_500, listOf("a", "b")); assertEquals(setOf("b"), t.theirs.keys.toSet()); t.tidy(11_600, listOf("a")); assertTrue(t.theirs.isEmpty())
    }
}
