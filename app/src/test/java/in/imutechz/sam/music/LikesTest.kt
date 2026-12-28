package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.random.Random

/** What is offered must follow the person, and never repeat itself. */
class LikesTest {
    private val now = 1_800_000_000_000L; private val day = 86400_000L
    private fun song(id: String, by: String, title: String = "Song $id") = Item(id = id, title = title, by = by, d = 220.0)
    private fun list(by: String, n: Int, from: Int = 0) = List(n) { song("$by${from + it}", by) }
    private fun many(tag: String, n: Int, each: Int = 1) = List(n) { song("$tag$it", "$tag singer ${it / each}") }
    private val heard = List(8) { Heard(song("love$it", "Asha"), n = 6, sec = 1400, last = now - it * day, full = 5) } + List(4) { Heard(song("some$it", "Rafi"), n = 2, sec = 400, last = now - it * day, full = 1) } + Heard(song("old", "Kishore"), n = 6, sec = 1400, last = now - 200 * day, full = 5) + List(3) { Heard(song("bad$it", "Loud"), skip = 3, last = now - day) }
    private val likes = Likes(heard, liked = listOf(song("love1", "Asha"), song("heart", "Geeta")), played = List(12) { song("love$it", "Asha") }, now = now)
    private val near = listOf(list("Asha", 30, 100) + many("n", 20, 2), many("m", 25, 2) + list("Rafi", 15, 100) + list("Geeta", 10, 100)); private val hits = listOf(many("h", 30, 2), many("p", 30, 2))
    private fun pick(l: Likes = likes, n: Int = 27, shown: Set<String> = emptySet(), not: List<Item> = emptyList(), seed: Int = 1, near: List<List<Item>> = this.near) = l.pick(n, near, hits, listOf("hindi"), shown, not, Random(seed))

    @Test fun weights() { assertTrue(likes.of("Asha") > likes.of("Rafi")); assertTrue("newer counts more", likes.of("Rafi") > likes.of("Kishore")); assertTrue(likes.of("Loud") < 0); assertEquals(0.0, likes.of("Nobody"), 0.0) }
    @Test fun unique() = repeat(20) { k -> val l = pick(seed = k); assertEquals(27, l.size); assertEquals(27, l.map { it.key }.toSet().size); assertEquals(27, l.map { Likes.nameOf(it) }.toSet().size) }
    @Test fun neverThreeInARow() = repeat(20) { k -> pick(seed = k, n = 50).windowed(3).forEach { w -> assertTrue(w.map { it.by }.toSet().size > 1) } }
    @Test fun mostlyClose() = repeat(20) { k -> val l = pick(seed = k, n = 10); val close = l.count { likes.knows(it) }; assertTrue("$close of ${l.size}", close in 6..8) }
    @Test fun skippedStayAway() { val l = pick(near = near + listOf(list("Loud", 20, 100) + heard.filter { it.skip > 0 }.map { it.s })); assertTrue(l.none { it.by == "Loud" }) }
    @Test fun notWhatJustPlayed() { val l = pick(near = near + listOf(heard.map { it.s })); assertTrue(l.none { x -> (0..7).any { x.id == "love$it" } }) }
    @Test fun newEachTime() { val a = pick(seed = 1); val b = pick(seed = 2, shown = a.map { it.key }.toSet()); assertTrue(b.none { x -> a.any { it.key == x.key } }) }
    @Test fun notTwiceOnThePage() { val on = near[0].take(5); assertTrue(pick(not = on).none { x -> on.any { it.key == x.key } }) }
    @Test fun otherLanguages() {
        val l = pick(near = near + listOf(List(20) { song("th$it", "Asha", "เพลง $it") } + List(5) { song("hi$it", "Asha", "गाना $it") })); assertTrue(l.none { it.title.startsWith("เ") })
    }
    @Test fun versionsStayOut() { val l = pick(near = near + listOf(List(20) { song("k$it", "Asha", "Tune $it (Karaoke Version)") } + List(9) { song("s$it", "Asha", "Tune $it [Slowed + Reverb]") })); assertTrue(l.none { Rank.odd(it) }) }
    @Test fun newPerson() { val l = Likes(emptyList(), emptyList(), emptyList(), now = now); assertTrue(l.empty); assertTrue(l.seeds(5, Random(1)).isEmpty()); val p = pick(l, near = emptyList()); assertEquals(27, p.size); assertTrue(p.take(6).map { it.by }.toSet().size >= 4) }
    @Test fun seeds() { val s = List(40) { likes.seeds(3, Random(it)) }; assertTrue(s.all { l -> l.map { it.by }.toSet().size == l.size && l.none { it.by == "Loud" } }); assertTrue(s.count { l -> l.any { it.by == "Asha" } } > 25); assertTrue("not always the same", s.map { l -> l.map { it.id } }.toSet().size > 5) }
    @Test fun oldShape() { val j = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = false }
        assertEquals("""{"s":{"t":"song","src":"yt","id":"x","title":"G"},"n":3}""", j.encodeToString(Heard(Item(id = "x", title = "G"), 3))); assertFalse("full" in j.encodeToString(Heard(Item(id = "x"), 1))) }
    /** Two people get other reasons and other songs, and somebody new gets none of their singers. */
    @Test fun personal() {
        val now = System.currentTimeMillis()
        fun song(id: String, by: String) = Item(id = id, title = "Song $id", by = by, d = 200.0)
        fun heard(id: String, by: String) = Heard(song(id, by), n = 9, last = now, full = 6)
        val a = Likes(listOf(heard("a1", "Arijit Singh"), heard("a2", "Arijit Singh & Pritam")), emptyList(), emptyList(), now = now); val b = Likes(listOf(heard("b1", "Ed Sheeran"), heard("b2", "Adele")), emptyList(), emptyList(), now = now)
        val x = song("x", "Shreya Ghoshal, Arijit Singh"); assertEquals("Arijit Singh", a.because(x)); assertNull(b.because(x)); assertEquals("b1", b.loved(3).first { it.by == "Ed Sheeran" }.id); assertTrue(Likes(emptyList(), emptyList(), emptyList(), now = now).loved(3).isEmpty())
        val hits = listOf((1..40).map { song("h$it", listOf("Arijit Singh", "Ed Sheeran", "Nobody $it", "Adele")[it % 4]) }); val pa = a.pick(6, emptyList(), hits, listOf("hindi")); val pb = b.pick(6, emptyList(), hits, listOf("hindi"))
        assertTrue(pa.count { it.by == "Arijit Singh" } >= 2); assertTrue(pb.count { it.by == "Ed Sheeran" || it.by == "Adele" } >= 2); assertNotEquals(pa.map { it.id }, pb.map { it.id })
    }
    @Test fun strangersUploadsComeLast() {
        val real = List(15) { song("r$it", "Singer ${'a' + it}", "Tune ${'a' + it}") }; val up = List(10) { song("u$it", "DJ Nobody ${'a' + it}", "Beat ${'a' + it}").copy(v = Likes.UPLOAD) }; val after = song("x", "Rafi", "Now"); val known = song("k", "Asha", "Live at home").copy(v = Likes.UPLOAD)
        val l = likes.follow(up + real + known, emptyList(), after = after); assertTrue(l.none { it.id.startsWith("u") }); assertTrue("a singer they like", l.any { it.id == "k" }); assertEquals(16, l.size)
        assertEquals("nothing better there", 14, likes.follow(up + real.take(4), emptyList(), after = after).size); assertTrue("they chose an upload", likes.follow(up + real, emptyList(), after = after.copy(v = Likes.UPLOAD)).any { it.id == "u0" })
        repeat(10) { n -> assertTrue(pick(near = listOf(real + up), seed = n, n = 12).none { it.id.startsWith("u") }) }
    }
    @Test fun copiesHardlyAnybodyWatchesComeLast() {
        val real = List(14) { song("r$it", "Singer ${'a' + it}", "Tune ${'a' + it}").copy(count = "${200 + it * 90}M views") }; val copy = song("copy", "Archy", "Archy - Tune").copy(count = "517K views"); val home = song("home", "Asha", "Small one").copy(count = "90K views"); val l = real.take(5) + copy + home + real.drop(5)
        assertEquals(setOf("yt:copy", "yt:home"), Likes.weak(l)); val got = likes.follow(l, emptyList(), after = song("x", "Rafi", "Now")).map { it.id }; assertFalse("copy" in got); assertTrue("a singer they like", "home" in got)
        repeat(10) { n -> assertTrue(pick(near = listOf(l), seed = n, n = 10).none { it.id == "copy" }) }; assertTrue("a list of small songs is a list of small songs", Likes.weak(real.map { it.copy(count = "20K views") }).isEmpty())
    }
}
