package `in`.imutechz.sam.play

import `in`.imutechz.sam.core.Item
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which songs YouTube's player may go on to without SAM. */
class ComingTest {
    private fun yt(k: Int) = Item(id = "abcdefghi" + k.toString().padStart(2, '0'), title = "Song $k", by = "A")
    private val queue = List(40) { yt(it) }
    @Test fun theNextOnesInOrder() = assertEquals(listOf(yt(4).id, yt(5).id), Clips.coming(queue, 3, 2) { true })
    @Test fun notMoreThanTwentyFive() = assertEquals(25, Clips.coming(queue, 0) { true }.size)
    @Test fun itStopsWhereSamIsNeeded() {
        assertEquals(listOf(yt(1).id), Clips.coming(listOf(yt(0), yt(1), Item(src = "au", id = "x1y2z"), yt(3)), 0) { true })
        assertEquals(listOf(yt(1).id), Clips.coming(listOf(yt(0), yt(1), Item(id = "apple-12345"), yt(3)), 0) { true })
        assertEquals(listOf(yt(1).id), Clips.coming(queue, 0) { it.id != yt(2).id })
    }
    @Test fun theLastSongHasNone() = assertEquals(emptyList<String>(), Clips.coming(queue, 39) { true })
}
