package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomTest {
    private val song = Item(id = "abcdefghi01", title = "One", by = "Asha", d = 200.0); private val two = song.copy(id = "abcdefghi02")
    @Test fun aCodeTypedOrPasted() {
        assertEquals("ABC234", Room.codeIn(" abc 234 ")); assertEquals("ABC234", Room.codeIn("ABC-234")); assertEquals("ABC234", Room.codeIn("Listen with me: https://sam.example.com/s/j/ABC234"))
        assertEquals("ABC234", Room.codeIn("/s/j/abc234?x=1")); listOf("", "ABC23", "ABC2345", "ABCI10", "hello friend", "https://sam.example.com/s/j/ABC2345").forEach { assertNull(it, Room.codeIn(it)) }
    }
    @Test fun whereTheSongIsNow() { assertEquals(15.0, Beat(song, on = true, t = 10.0, at = 1000).spot(6000), 1e-9); assertEquals(10.0, Beat(song, on = false, t = 10.0, at = 1000).spot(6000), 1e-9); assertEquals(10.0, Beat(song, on = true, wait = true, t = 10.0, at = 1000).spot(6000), 1e-9); assertEquals(16.0, Beat(song, on = true, t = 10.0, at = 1000, v = 1.2f).spot(6000), 1e-5) }
    @Test fun onlyRealNewsIsSent() {
        val a = Beat(song, on = true, t = 10.0, at = 1000); assertTrue(Room.news(null, a)); assertFalse(Room.news(a, a.copy(t = 15.3, at = 6000))); assertTrue(Room.news(a, a.copy(t = 60.0, at = 6000)))
        assertTrue(Room.news(a, a.copy(on = false))); assertTrue(Room.news(a, a.copy(wait = true))); assertTrue(Room.news(a, a.copy(song = two))); assertTrue(Room.news(a, a.copy(next = listOf(two))))
    }
    @Test fun aSmallDifferenceIsClosedWithoutAJump() {
        assertFalse(Room.off(1.0, 60_000)); assertTrue(Room.off(-2.0, 60_000)); assertFalse(Room.off(9.0, 3000))
        assertEquals(1f, Room.glide(.03, false), 0f); assertEquals(.95f, Room.glide(.03, true), 1e-6f); assertEquals(.95f, Room.glide(.3, false), 1e-6f); assertEquals(1.1f, Room.glide(-.9, false), 1e-6f)
        // From 0.4 seconds behind, looked at ten times a second: together after eight seconds, and it stays there.
        var apart = -.4; var gliding = false; repeat(90) { val v = Room.glide(apart, gliding); gliding = v != 1f; apart += (v - 1) * .1 }; assertTrue("$apart", kotlin.math.abs(apart) < .03); assertFalse(gliding)
    }
    /** A line that breaks is tried at once, then soon again, later less often: a dozen tries a minute at most, because many phones share one address. */
    @Test fun itCallsAgainSoon() { assertEquals(0L, Room.again(0)); assertTrue((0..6).all { Room.again(it) <= 3000 }); var at = 0L; var n = 0; while (at < 60_000) { at += Room.again(n); n++ }; assertTrue("$n", n in 8..17); assertEquals(10_000L, Room.again(99)) }
    @Test fun aJumpLearnsWhatItCosts() { assertEquals(.67, Room.learn(.15, -.65), 1e-9); assertEquals(.11, Room.learn(.15, .05), 1e-9); assertEquals(0.0, Room.learn(.1, .9), 1e-9); assertEquals(4.0, Room.learn(3.0, -2.0), 1e-9) }
    /** Ahead it waits, behind it runs, and it gets there without a jump. Nobody hears this part. From very far away the sound comes when a fifth of a second is left; the glide makes up the rest. */
    @Test fun itFindsThePlaceSilently() {
        for (start in listOf(4.6, 1.2, .3, -.2, -.9, -1.3)) { var apart = start; var ms = 0L; while (kotlin.math.abs(apart) > Room.near(ms)) { apart += (Room.chase(apart) - 1) * .1; ms += 100 }; assertTrue("$start took $ms", ms <= if (start > 2) 7000 else 2700); assertTrue("$start ended at $apart", kotlin.math.abs(apart) <= if (start > 2) .22 else .1) }
        assertEquals(.05, Room.near(0), 0.0); assertTrue(Room.near(8000) > 10)
    }
}
