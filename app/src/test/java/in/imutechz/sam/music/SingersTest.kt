package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** The owner, 26 Dec 2026, about telling SAM one's taste: "users will not do all this, they will do it in some clicks in the app". */
class SingersTest {
    /** The file that is in the app. */
    private val book = J.decodeFromString(Singers.serializer(), File("src/main/assets/singers.json").readText())
    private fun star(n: String) = Singers.star("UC$n", n, "")
    private fun song(id: String, by: String) = Item(id = id, title = "Song $id", by = by, d = 220.0)

    @Test fun facesInEveryLanguage() = tongues.keys.forEach { k ->
        val l = book.first(listOf(k)); assertTrue("$k has ${l.size}", l.size >= 15); assertEquals(l.size, l.map { it.id }.toSet().size); assertEquals("$k: each name once", l.size, l.map { Rank.singers(it.title) }.toSet().size)
        assertTrue(k, l.all { it.id.startsWith("UC") && it.t == "artist" && it.art.startsWith("https://") && it.art.endsWith("=w544-h544-p-l90-rj") && listOf("lh3.googleusercontent.com", "yt3.googleusercontent.com", "yt3.ggpht.com").any { h -> it.art.startsWith("https://$h/") } })
    }
    @Test fun languagesTakeTurns() { val l = book.first(listOf("bangla", "english")); val a = book.first(listOf("bangla")).map { it.id }.toSet(); val b = book.first(listOf("english")).map { it.id }.toSet(); assertEquals(l[0].title, "Anupam Roy"); assertTrue(l[0].id in a && l[1].id in b && l[2].id in a && l[3].id in b); assertEquals((a + b).size, l.size); assertTrue(book.first(listOf("nothing")).isEmpty()) }
    @Test fun whoIsLikeWhom() {
        val all = book.first(listOf("hindi")); val arijit = all.first { it.title == "Arijit Singh" }; val like = book.beside(arijit, listOf("hindi")); assertTrue("Atif Aslam" in like.map { it.title }); assertFalse("Arijit Singh" in like.map { it.title }); assertFalse("Kishore Kumar" in like.take(8).map { it.title })
        assertEquals("in Bengali he stands beside others", "Anupam Roy", book.beside(arijit, listOf("bangla")).first().title); assertTrue("a singer nobody knows here", book.beside(star("Nobody"), listOf("hindi")).isEmpty())
        // Everybody on the first page has somebody to bring.
        tongues.keys.forEach { k -> book.first(listOf(k)).forEach { assertTrue("$k ${it.title}", book.beside(it, listOf(k)).size >= 3) } }
    }
    @Test fun rightBesideTheTappedOneAndNobodyTwice() {
        val l = listOf("A", "B", "C").map(::star); assertEquals(listOf("A", "X", "Y", "B", "C"), Singers.put(l, l[0], listOf(star("X"), star("C"), star("Y"), star("X"))).map { it.title }); assertEquals(l, Singers.put(l, l[1], emptyList()))
    }
    @Test fun whatIsKept() {
        val album = Item(t = "album", id = "MPRE1", title = "Album"); val (a, b, c) = listOf("A", "B", "C").map(::star); val kept = listOf(a, album, b)
        assertEquals("newest first, the rest stays", listOf("C", "A", "Album", "B"), Singers.joined(kept, listOf(a, b), listOf(a, b, c)).map { it.title }); assertEquals("taken back", listOf("Album", "B"), Singers.joined(kept, listOf(a, b), listOf(b)).map { it.title })
        assertEquals("nothing changed", kept, Singers.joined(kept, listOf(a, b), listOf(a, b))); assertEquals("followed elsewhere meanwhile", listOf("C", "A", "Album", "B"), Singers.joined(listOf(c) + kept, listOf(a, b), listOf(a, b)).map { it.title })
    }
    /** Three taps and nothing played: the first songs come from those singers, not from everybody's hits. */
    @Test fun theFirstSongsStartFromThem() {
        val follows = listOf("Asha", "Rafi", "Geeta").map(::star); val likes = Likes(emptyList(), emptyList(), emptyList(), kept = follows); assertFalse(likes.empty); assertTrue(Likes(emptyList(), emptyList(), emptyList(), kept = listOf(Item(t = "album", id = "x"))).empty)
        assertEquals(3, Likes.startsWith(follows, emptyList(), 5, Random(1)).size); assertTrue("enough songs to start from", Likes.startsWith(follows, List(5) { song("$it", "S$it") }, 5).isEmpty()); assertEquals("not one who is there already", 2, Likes.startsWith(follows, listOf(song("a", "Asha")), 5).size)
        val near = listOf("Asha", "Rafi", "Geeta").map { by -> List(8) { song("$by$it", by) } + List(6) { song("$by-like$it", "Like $by$it") } }; val hits = listOf(List(40) { song("hit$it", "Stranger $it") })
        repeat(10) { k -> val l = likes.pick(18, near, hits, listOf("hindi"), by = Random(k)); assertEquals(18, l.size); assertTrue(l.none { it.by.startsWith("Stranger") }); assertTrue("${l.count { likes.knows(it) }} known", l.count { likes.knows(it) } >= 12); assertTrue(likes.because(l.first { likes.knows(it) }) != null) }
    }
}
