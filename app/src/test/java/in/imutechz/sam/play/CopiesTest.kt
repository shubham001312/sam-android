package `in`.imutechz.sam.play

import `in`.imutechz.sam.core.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner, 26 Dec 2026: "why did it say Kahani Suno won't play here, every song should play". What YouTube answered that day. */
class CopiesTest {
    private fun v(id: String, title: String, by: String, d: Double = 0.0, count: String? = null, v: Int = 1) = Item(id = id.padEnd(11, '_'), title = title, by = by, d = d, count = count, v = v)
    private val bad = Item(id = "_XBVWlI8TsQ", title = "Kahani Suno", by = "kaifi khalil", d = 174.0)
    private val found = listOf(v("_XBVWlI8TsQ", "Kaifi Khalil - Kahani Suno 2.0 [Official Music Video]", "Kaifi Khalil", 174.0, "780M views"), v("4FrNiFoa3x0", "Kahani Suno 2.0", "Kaiffi Khalil", 0.0, "510K plays", 0), v("lyrics", "Kaifi Khalil - Kahani Suno 2.0 (Lyrics)", "LyricsZone", 172.0, "20M views"),
        v("meri", "Kahani Meri Official Lyrical Video | Kaifi Khalil", "Novice Records", 138.0), v("wedding", "Kaifi Khalil - Kahani Suno 2.0 LIVE // TWSF", "The Wedding Story Films", 258.0, "841K views"), v("hour", "1 Hour Kahani Suno 2.0 | Kaifi Khalil | Sad Song", "Music & Karaoke", 3498.0),
        v("slow", "Kahani Suno 2.0 | Kaifi Khalil I Slowed Reverb", "Slow Reverb Abhi", 218.0), v("cover", "Kahani Suno", "Rakesh rafukiya", 180.0, "39K plays", 0), v("karaoke", "Kahani Suno Karaoke Kaifi Khalil", "Sing", 174.0), v("other", "Baba Jumdevji Ki Kahani Suno", "ROOP KUMAR", 200.0), v("talk", "Unplugged with Kaifi Khalil | Kahani Suno 2.0", "FUCHSIA Magazine", 969.0))
    private fun ids(b: Item, l: List<Item> = found) = Copies.rank(b, l).map { it.x.id.trimEnd('_') to it.level }

    @Test fun theSameRecordingComesFirst() { val l = ids(bad); assertEquals("lyrics" to 0, l[0]); assertEquals(setOf("lyrics", "slow", "cover"), l.map { it.first }.filter { it in setOf("lyrics", "slow", "cover") }.toSet()); assertTrue(l.map { it.second } == l.map { it.second }.sorted()) }
    @Test fun nothingElseIsTakenForIt() { val l = ids(bad).map { it.first }; for (no in listOf("_XBVWlI8TsQ", "meri", "hour", "karaoke", "other", "talk")) assertTrue(no, no !in l) }
    @Test fun aChangedOrStrangeVersionOnlyAtTheEnd() { val l = ids(bad).toMap(); assertEquals(2, l["slow"]); assertEquals(3, l["cover"]) }
    @Test fun withoutALengthOrASingerToo() { assertTrue(ids(bad.copy(d = 0.0)).take(2).any { it.first == "lyrics" }); assertTrue(ids(Item(id = "x", title = "Kaifi Khalil - Kahani Suno 2.0 [Official Music Video]", by = "YouTube")).any { it.first == "lyrics" }) }
    @Test fun aBareLinkLearnsItsSingerFromTheSearch() {
        val link = Item(id = "_XBVWlI8TsQ", title = "Kahani Suno"); val l = found + v("mix", "Kahani Suno X Dil De Diya Hai", "Loster Boy", 180.0, "9M plays", 0) + v("dey", "Kahani Suno 2.0", "Arijit Dey", 174.0, "2M plays", 0)
        val me = Copies.known(link, l); assertEquals("Kaifi Khalil" to 174.0, me.by to me.d); val r = ids(me, l); assertEquals("lyrics" to 0, r[0]); assertTrue(r.none { it.first == "mix" || it.first == "dey" && it.second < 3 })
    }
    @Test fun aNameMadeOfNumbers() { val b = Item(id = "a", title = "295", by = "Sidhu Moose Wala", d = 270.0); assertEquals(listOf("ok" to 0), ids(b, listOf(v("ok", "295 (Lyrics) Sidhu Moose Wala", "Lyrics", 268.0), v("no", "Levels Sidhu Moose Wala", "Lyrics", 270.0)))) }
}
