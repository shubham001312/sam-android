package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The owner, 26 Dec 2026: "it repeats very much, and now and then songs come that have nothing to do with me". */
class PicksTest {
    private val now = 1_800_000_000_000L; private val day = 86400_000L
    private fun song(id: String, by: String, title: String = "Song $id") = Item(id = id, title = title, by = by, d = 220.0)
    private fun list(by: String, n: Int) = List(n) { song("$by$it", by) }
    private val heard = listOf("Asha", "Rafi", "Geeta", "Kishore", "Lata").flatMap { by -> List(4) { Heard(song("$by-old$it", by), n = 5, sec = 1000, last = now - (4 + it) * day, full = 4) } } +
        Heard(song("yesterday", "Asha"), n = 3, sec = 600, last = now - day, full = 3) + List(3) { Heard(song("bad$it", "Loud"), skip = 3, last = now - day) }
    private val likes = Likes(heard, liked = emptyList(), played = emptyList(), now = now)
    /** Songs like theirs: known singers, and new ones that stand beside them. */
    private val near = listOf(list("Asha", 12) + list("Kumar", 6) + list("Rafi", 8), list("Geeta", 10) + list("Kumar", 6) + list("Lata", 10), list("Kishore", 10) + list("Manna", 6))
    /** What everybody plays, by singers that have nothing to do with them. */
    private val hits = listOf(List(40) { song("hit$it", "Stranger $it") })
    private fun pick(n: Int = 27, shown: Set<String> = emptySet(), near: List<List<Item>> = this.near, seed: Int = 1) = likes.pick(n, near, hits, listOf("hindi"), shown, emptyList(), Random(seed))

    @Test fun noStrangersWhileThereAreSongsLikeTheirs() = repeat(20) { k -> assertTrue(pick(seed = k).none { it.by.startsWith("Stranger") }) }
    @Test fun aFewNewSingersButNotMore() = repeat(20) { k -> val l = pick(20, seed = k); val new = l.count { !likes.knows(it) }; assertTrue("$new new of 20", new in 2..4) }
    @Test fun theFirstOnesAreFamiliar() = repeat(20) { k -> assertTrue(pick(seed = k).take(4).all { likes.knows(it) }) }
    @Test fun heardYesterdayRests() = repeat(20) { k -> assertTrue(pick(seed = k, near = near + listOf(listOf(song("yesterday", "Asha")))).none { it.id == "yesterday" }) }
    @Test fun anotherVideoOfAShownSongIsTheSameSong() {
        val first = pick(seed = 1); val names = first.map { Likes.nameOf(it) }.toSet()
        val again = near.map { l -> l.map { it.copy(id = "video-" + it.id) } }
        assertTrue(pick(10, Likes.seenOf(first).toSet(), again, 2).none { Likes.nameOf(it) in names })
    }
    @Test fun whenAllWasShownTheOldestComesBackFirst() {
        val l = list("Asha", 6) + list("Rafi", 6) + list("Geeta", 6); val shown = l.flatMap { Likes.seenOf(listOf(it)) }   // the newest first
        val got = likes.pick(6, listOf(l), emptyList(), listOf("hindi"), shown.toSet(), emptyList(), Random(3)); assertEquals(6, got.size); assertTrue(got.map { l.indexOf(it) }.average() > 8.5)
    }
    @Test fun neverTheSameSingerTwiceInARow() = repeat(20) { k -> pick(seed = k).windowed(2).forEach { (a, b) -> assertTrue(a.by != b.by) } }
    @Test fun aFreshPlayerQueueLeavesOutWhatTheyDislikeOrJustHeard() {
        val l = list("Asha", 8) + list("Loud", 8) + song("k", "Rafi", "Tune (Karaoke Version)"); val got = likes.follow(l, listOf(song("Asha0", "Asha")))
        assertEquals((1..7).map { "Asha$it" }, got.map { it.id })
    }
    @Test fun aQueueNeverRunsOutBecauseEverythingWasHeard() { val l = list("Asha", 6); assertEquals(6, likes.follow(l, l).size); assertTrue(likes.follow(list("Loud", 6), emptyList()).isEmpty()) }
    @Test fun aSongPlayedOnPurposeMayBringItsOwnKind() {
        val l = List(6) { song("k$it", "Minji", "노래 $it") }; assertTrue(likes.follow(l, emptyList(), listOf("hindi")).isEmpty()); assertEquals(6, likes.follow(l, emptyList(), listOf("hindi"), song("k", "Minji", "노래")).size)
        assertEquals(6, likes.follow(list("Loud", 6), emptyList(), listOf("hindi"), song("x", "Loud")).size)
    }
    @Test fun aTitleInBracketsIsNotEverySong() {
        val s = Item(id = "a", title = "(I Can't Get No) Satisfaction", by = "Stones", d = 220.0); assertTrue(Tunes.plainName(s).isNotEmpty()); assertTrue(Tunes.plainName(Item(id = "b", title = "[Untitled]", by = "X")).isNotEmpty())
    }
    /** The owner, 26 Dec 2026: "the songs the user likes or usually hears should come in the suggestions". */
    @Test fun theirOwnSongsComeToo() = repeat(20) { k ->
        val own = likes.favourites(9, by = Random(k)); assertTrue("${own.size}", own.size >= 8); assertTrue(own.none { it.id.startsWith("bad") }); own.groupBy { it.by }.values.forEach { assertTrue(it.size <= 2) }
        val new = likes.pick(18, near, hits, listOf("hindi"), emptySet(), own, Random(k)); val l = likes.blend(new, own)
        assertEquals(new.size + own.size, l.size); assertEquals(l.size, l.map { Likes.nameOf(it) }.toSet().size); assertTrue("two of the first six", l.take(6).count { it in own } == 2); assertTrue(l.take(21).windowed(3).all { w -> w.any { it in own } })
    }
    @Test fun favouritesTakeTurns() {
        val many = Likes(List(60) { Heard(song("f$it", "Singer ${'A' + it % 26}${it / 26}", "Tune ${'a' + it % 26}${"xyz"[it / 26]}"), n = 4, sec = 900, last = now - (3 + it % 9) * day, full = 3) }, emptyList(), emptyList(), now = now)
        var shown = emptyList<String>(); val rounds = List(3) { k -> many.favourites(9, shown, by = Random(k)).also { shown = Likes.seenOf(it) + List(36) { x -> "other$k-$x" } + shown } }
        assertEquals("no favourite twice in three rounds", 27, rounds.flatten().map { it.key }.toSet().size)
    }
    @Test fun heardTodayRestsAndSkippedStaysAway() {
        val l = Likes(listOf(Heard(song("today", "Asha"), n = 9, sec = 1800, last = now - day / 8, full = 9), Heard(song("yes", "Rafi"), n = 6, sec = 1200, last = now - day, full = 5), Heard(song("once", "Lata"), n = 1, sec = 40, last = now - 4 * day)), listOf(song("heart", "Geeta")), emptyList(), now = now)
        assertEquals(setOf("yes", "heart"), l.favourites(9, by = Random(1)).map { it.id }.toSet()); assertEquals("You play this a lot", l.mine(song("yes", "Rafi"))); assertEquals("You liked this", l.mine(song("heart", "Geeta"))); assertEquals(null, l.mine(song("once", "Lata")))
        assertTrue("may follow in the queue", l.follow(list("Rafi", 9) + song("yes", "Rafi") + song("today", "Asha"), emptyList()).map { it.id }.let { "yes" in it && "today" !in it })
    }
}
