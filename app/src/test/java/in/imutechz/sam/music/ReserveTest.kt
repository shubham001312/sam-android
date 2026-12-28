package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner, 26 Dec 2026: "at least 40 minutes should play when the internet is gone", without storing YouTube's songs. */
class ReserveTest {
    private fun free(k: Int, by: String = "Singer $k", d: Double = 240.0) = Item(src = "au", id = "a$k", title = "Tune number $k", by = by, d = d, keep = true)
    @Test fun aboutFortyMinutes() { val sec = Reserve.choose(listOf(List(60) { free(it) })).sumOf { it.d }; assertTrue(sec >= 2400 && sec < 2400 + 900) }
    @Test fun whatWasHeardComesFirst() = assertEquals(listOf("a70", "a71"), Reserve.choose(listOf(listOf(free(70), free(71)), List(60) { free(it) })).take(2).map { it.id })
    @Test fun notTheSameSingerAgainAndAgain() = assertEquals(2, Reserve.choose(listOf(List(20) { free(it, "One") })).size)
    @Test fun nothingTooShortTooLongOrTwice() = assertEquals(1, Reserve.choose(listOf(listOf(free(1), free(1), free(2, d = 20.0), free(3, d = 3000.0)))).size)
    @Test fun youTubeIsNeverKept() { assertFalse(Tunes.maySave(Item(id = "dQw4w9WgXcQ", title = "x", by = "y"))); assertFalse(Tunes.maySave(free(1).copy(keep = false))); assertTrue(Tunes.maySave(free(1))) }
}
