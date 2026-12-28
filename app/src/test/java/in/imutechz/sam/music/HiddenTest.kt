package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenTest {
    private val song = Item(id = "aaa", title = "Tum Se (From \"Teri Baaton\")", by = "Sachin-Jigar, Varun Jain", byId = "UC1")
    private val bangla = Item(id = "bbb", title = "আমার সোনার বাংলা", by = "রবীন্দ্রনাথ ঠাকুর")

    @Test fun hidesTheSongAndTheSameSongInAnotherVideo() {
        val h = Hidden.Set(listOf("UC9", Hidden.line(song), Hidden.line(bangla)))
        assertTrue(song in h); assertTrue(bangla in h); assertTrue(song.copy(id = "zzz", title = "Tum Se") in h); assertTrue(song.copy(id = "zzz", title = "Tum Se", by = "Varun Jain & Sachin-Jigar") in h)
        assertFalse(song.copy(id = "zzz", title = "Chaleya") in h); assertFalse(song.copy(id = "zzz", by = "Somebody Else") in h); assertFalse(Item(id = "ccc", title = "আমি তোমায়", by = "রবীন্দ্রনাথ ঠাকুর") in h)
    }
    @Test fun aSongWithoutNamesHidesOnlyItself() { val h = Hidden.Set(listOf(Hidden.line(Item(id = "x")))); assertTrue(Item(id = "x") in h); assertFalse(Item(id = "y") in h) }
    @Test fun oneEpisodeDoesNotHideTheSeries() {
        fun show(id: String, t: String) = Item(id = id, title = t, by = "Radio Mirchi")
        val a = show("a", "Sunday Suspense | Byomkesh Bakshi | Mirchi Bangla"); val m = show("m", "Mashup (Sad)"); val h = Hidden.Set(listOf(Hidden.line(a), Hidden.line(m)))
        assertTrue(a in h); assertTrue(m in h); assertFalse(show("b", "Sunday Suspense | Feluda | Satyajit Ray") in h); assertFalse(show("c", "Sunday Suspense") in h); assertFalse(show("n", "Mashup (Arijit Singh)") in h)
    }
    @Test fun theNewestStandFirstAndArtistsStay() {
        var l = listOf("UC1"); for (k in 0..200) { l = Hidden.with(l, Item(id = "s$k", title = "Song number $k", by = "A")) }
        assertEquals(151, l.size); assertTrue("UC1" in l); assertTrue(Item(id = "s200") in Hidden.Set(l.take(1))); assertEquals(l, Hidden.with(l, Item(id = "s200", title = "Song number 200", by = "A")))
    }
    @Test fun artistsAloneHideNoSong() = assertFalse(song in Hidden.Set(listOf("UC1", "UC2")))
    @Test fun bringingItBackLeavesTheRest() {
        val l = listOf("UC1", Hidden.line(song), Hidden.line(bangla)); assertEquals(listOf("UC1", Hidden.line(bangla)), Hidden.without(l, song.copy(id = "zzz", title = "Tum Se")))
    }
}
