package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Section
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner, 26 Dec 2026: "chill, focus and all the other categories should also be personalised for the user, not random, the images should update for the user too". */
class MoodFitTest {
    private val now = 1_800_000_000_000L; private val day = 86400_000L; private val today = 20_813
    private fun song(id: String, by: String, title: String = "Song $id") = Item(id = id, title = title, by = by, d = 220.0, art = "https://lh3.googleusercontent.com/$id=w544-h544-l90-rj")
    private fun list(title: String, by: String = "") = Item(t = "list", id = "VL$title", title = title, by = by)
    private fun page(vararg titles: String) = listOf(Section("Lists", titles.map { list(it) }))
    private fun of(vararg by: String) = Likes(by.flatMap { b -> List(3) { Heard(song("$b-old$it", b), n = 5, sec = 900, last = now - 5 * day, full = 4) } }, emptyList(), emptyList(), now = now)
    private val likes = of("Arijit Singh", "Shreya Ghoshal", "Anupam Roy"); private val nobody = of()
    /** The real names of lists on YouTube's page "Romance", 26 Dec 2026. */
    private val romance = page("Bollywood Romantic Moments", "Bollywood Romance Hitlist", "Kollywood Romance Hitlist", "Punjabi Romance Essentials", "Tollywood Romance Hitlist", "90s Bollywood Romance", "Love at First Sight: Telugu", "Slow Romantic Punjabi Songs", "Bollywood Love Aaj Kal", "Sweetheart Pop", "Cuffin' Season", "Ultimate Love Songs", "Bachata Romántica", "Turkish Love Songs", "Khaleeji Love Songs", "Love Songs Japan", "OPM Romance", "Mellow K-Pop Ballads", "Romantic Brazilian Music", "Pop Ballads")

    @Test fun languagesOfLists() {
        val all = mapOf("Uncut Bollywood" to "hindi", "HIIT Desi Pop" to "hindi", "Morning Commute: Hindi" to "hindi", "Chill with Punjabi Pop" to "punjabi", "Tamil Romantic Kuthu" to "tamil", "Iconic Kollywood Hits" to "tamil", "Soulful Tollywood" to "telugu", "Best Bengali Sad Song | SVF Music" to "bangla", "পুরনো বাংলা গান" to "bangla", "Timeless 80s & 90s Korean Ballad" to "kpop", "Funny K-Pop Dance" to "kpop",
            "Mollywood Unwind" to "other", "Bhojpuri Party" to "other", "Mellow Turkish Indie" to "other", "Romantic Sertanejo" to "other", "Coffee Shop Blend" to "", "Kick-Back Country" to "", "Beast Mode" to "", "Late Night Jazz" to "")
        assertEquals(all, all.keys.associateWith(MoodFit::tongue))
    }
    @Test fun theirLanguagesOnly() = repeat(12) { d ->
        val l = MoodFit.sources(romance, "Romance", listOf("hindi", "punjabi"), likes, today + d); assertEquals(5, l.size); assertEquals(5, l.map { it.id }.toSet().size)
        assertTrue(l.all { MoodFit.tongue(it.title) in setOf("hindi", "punjabi") }); assertEquals("two in the first language", listOf("hindi", "hindi", "punjabi"), l.take(3).map { MoodFit.tongue(it.title) })
        assertTrue(MoodFit.sources(romance, "Romance", listOf("english"), nobody, today + d).all { MoodFit.tongue(it.title).isEmpty() })
    }
    @Test fun otherListsEachDayAndTheSameAllDay() {
        fun ids(d: Int) = MoodFit.sources(romance, "Romance", listOf("hindi"), likes, d, 3).map { it.id }
        assertEquals(ids(today), ids(today)); assertNotEquals(ids(today), ids(today + 1)); assertTrue((0..7).flatMap { ids(today + it) }.toSet().size >= 4)
    }
    @Test fun aMoodWithoutListsInTheirLanguageLooksForPeoplesLists() {
        assertEquals(listOf("bangla"), MoodFit.missing(romance, listOf("bangla", "hindi", "english"))); assertEquals(emptyList<String>(), MoodFit.missing(romance, listOf("hindi", "english", "bangla"))); assertEquals("Bengali sad songs", MoodFit.ask("Sad", "bangla"))
        fun found(t: String, n: String) = list(t).copy(count = n)
        val hits = listOf(found("Bengali Sad Songs 2026 | Heart Touching", "105 views"), found("Best Bengali Sad Song | SVF Music", "9.5M views"), found("Kishore Kumar Bengali Hit Songs", "164K views"), found("Punjabi sad song", "8.5M views"), found("Bangla Sad Songs Special", "150K views"))
        assertEquals(setOf("Best Bengali Sad Song | SVF Music", "Bangla Sad Songs Special"), MoodFit.named(hits, "Sad", "bangla", today).map { it.title }.toSet())
        assertTrue("those are enough, English ones stay out", MoodFit.sources(romance, "Romance", listOf("bangla"), likes, today, more = true).isEmpty()); assertTrue("better English than nothing", MoodFit.sources(romance, "Romance", listOf("bangla"), likes, today).isNotEmpty())
    }
    @Test fun aGenreIsSungInItsOwnLanguage() {
        val bengali = listOf(Section("Featured playlists", listOf(list("Bengali Retro Essentials", "Hemanth Kumar, Manna Dey"), list("Durga Pujo", "Raghab Chatterjee, Arijit Singh"), list("'00s Bengali", "Shreya Ghoshal, Babul Supriyo"))), Section("Community playlists", listOf(list("Taste of Bengal", "Kamal"))))
        val l = MoodFit.sources(bengali, "Bengali", listOf("hindi", "bangla"), likes, 0); assertEquals(3, l.size); assertTrue(l.none { it.title == "Taste of Bengal" })
        assertTrue(MoodFit.list(l.first { it.title == "Durga Pujo" }, "Bengali", listOf("bangla"), likes) > MoodFit.list(l.first { it.title == "Bengali Retro Essentials" }, "Bengali", listOf("bangla"), likes))
        val rock = page("Classic Rock Party", "Hard Rock", "Indian Rock", "Turkish Rock"); assertEquals(setOf("Classic Rock Party", "Hard Rock", "Indian Rock"), MoodFit.sources(rock, "Rock", listOf("hindi"), nobody, today).map { it.title }.toSet())
    }
    private val lists = listOf(List(30) { song("a$it", if (it % 5 == 0) "Arijit Singh" else "Singer ${'A' + it % 26}", "Tune ${'a' + it % 26}$it") }, List(30) { song("s$it", if (it % 6 == 0) "Shreya Ghoshal" else "Voice ${'A' + it % 26}", "Air ${'a' + it % 26}$it") })
    private fun songs(d: Int = today, l: Likes = likes, shown: Set<String> = emptySet(), from: List<List<Item>> = lists, tile: String = "Chill") = MoodFit.songs(25, from, tile, listOf("hindi", "english"), l, d, shown).map { it.id }
    /** From YouTube's page "Party": the row knows what the list does not say. */
    @Test fun theRowTellsTheLanguage() {
        val party = listOf(Section("Indian party", listOf(list("DJ Tod Party"), list("Khadke Glassy"), list("Kollywood Party"))), Section("Party today", listOf(list("Champagne Diet"), list("The Throwdown"), list("Mandopop Dance Music"), list("DJ Tod Party"))))
        assertEquals(setOf("Champagne Diet", "The Throwdown"), MoodFit.sources(party, "Party", listOf("english"), nobody, today).map { it.title }.toSet()); assertEquals(setOf("DJ Tod Party", "Khadke Glassy"), MoodFit.sources(party, "Party", listOf("hindi"), nobody, today).map { it.title }.toSet())
        assertEquals(listOf("bangla"), MoodFit.missing(party, listOf("hindi", "bangla")))
    }
    @Test fun songsForThisPerson() {
        val mine = songs(); assertEquals(25, mine.size); assertEquals(25, mine.toSet().size); val known = lists.flatten().filter { it.by == "Arijit Singh" || it.by == "Shreya Ghoshal" }.map { it.id }
        assertTrue("singers they like first", mine.take(8).count { it in known } >= 5); assertTrue("somebody else gets others", songs(l = of("Voice B", "Singer C")) != mine); assertEquals("a new person gets songs too", 25, songs(l = nobody).size)
    }
    @Test fun theSameAllDayAndOthersTomorrow() {
        val a = songs(); assertEquals(a, songs())
        val shown = Likes.seenOf(lists.flatten().filter { it.id in a }).toSet(); val b = songs(today + 1, shown = shown)
        assertTrue("${b.count { it in a }} again", b.take(20).none { it in a })
    }
    @Test fun lofiBelongsToFocusAndKaraokeNowhere() {
        val l = listOf(List(12) { song("l$it", "Beat ${'A' + it}", "Night ${'a' + it} (Lofi)") } + List(5) { song("k$it", "Star ${'A' + it}", "Hit ${'a' + it} (Karaoke Version)") } + List(12) { song("r$it", "DJ ${'A' + it}", "Fire ${'a' + it} (Remix)") })
        assertEquals(setOf('l'), songs(tile = "Focus", from = l).map { it[0] }.toSet()); assertEquals(setOf('r'), songs(tile = "Party", from = l).map { it[0] }.toSet()); assertTrue(songs(tile = "Romance", from = l).isEmpty())
    }
    @Test fun whoOpensAnotherLanguageMeantIt() {
        val l = listOf(List(12) { song("k$it", "Singer ${'A' + it}", "ಹಾಡು ${'a' + it}") }); assertEquals(12, songs(tile = "Kannada", from = l).size); assertTrue(songs(tile = "Chill", from = l).isEmpty())
    }
    /** All tiles find their picture one after the other, as on the phone: their songs overlap a lot. */
    @Test fun noPictureTwice() {
        val all = lists.flatten(); val shown = HashMap<String, String>(); val worn = HashMap<String, Int>()
        for (tile in listOf("Chill", "Focus", "Party", "Romance", "Sad", "Sleep", "Hindi", "Pop")) { val x = MoodFit.free(MoodFit.covers(all, tile, likes, today, worn), shown.values)!!; assertTrue(x.by == "Arijit Singh" || x.by == "Shreya Ghoshal"); shown[tile] = x.art; worn.merge(MoodFit.who(x), 1, Int::plus) }
        assertEquals(8, shown.values.toSet().size); assertTrue("not one singer everywhere", worn.values.all { it in 3..5 })
        assertEquals("the same picture in another size", null, MoodFit.free(listOf(song("a0", "Arijit Singh")), listOf("https://lh3.googleusercontent.com/a0=w300-h300-l90-rj")))
        fun best(d: Int) = MoodFit.covers(all, "Chill", likes, d).first().id
        assertEquals(best(today), best(today)); assertTrue("others on other days", (0..6).map { best(today + it) }.toSet().size > 2); assertTrue("a new person has no singers yet", MoodFit.covers(all, "Chill", nobody, today).isEmpty())
    }
    @Test fun orderOfTiles() {
        val tiles = listOf("African", "Bengali", "Hindi", "Indian pop", "Jazz", "Pop", "Rock").map { Item(t = "mood", id = "m", title = it) }; fun names(o: Map<String, Visits>, l: List<String> = listOf("bangla", "hindi"), d: Int = today) = MoodFit.order(tiles, o, l, d).map { it.title }
        assertEquals(listOf("Bengali", "Hindi", "Indian pop", "African", "Jazz", "Pop", "Rock"), names(emptyMap())); var o = MoodFit.opened(emptyMap(), "Jazz", today); assertEquals("once is not often", "Bengali", names(o).first()); o = MoodFit.opened(o, "Jazz", today); assertEquals("Jazz", names(o).first())
        assertEquals("it fades", "Bengali", names(o, d = today + 60).first()); assertEquals(tiles.map { it.title }, names(emptyMap(), emptyList())); assertEquals("Pop", names(emptyMap(), listOf("english")).first())
        val many = (1..90).fold(emptyMap<String, Visits>()) { m, k -> MoodFit.opened(m, "Tile $k", today + k) }; assertTrue(many.size <= 40 && "Tile 90" in many)
    }
    @Test fun listsBelowTheSongs() {
        val s = romance + Section("Latin romance", listOf(list("Romantic Salsa"), list("Romantic Cumbias"))) + Section("Community playlists", listOf(list("Bollywood mine"))); val r = MoodFit.rows(s, "Romance", listOf("hindi"), likes)
        assertEquals("Playlists for you", r[0].title); assertTrue(r[0].items.all { MoodFit.tongue(it.title) == "hindi" }); assertEquals(4, r[0].items.size); assertEquals("Community playlists", r.last().title); assertEquals("Latin romance", r[r.size - 2].title)
        assertEquals("nothing is lost and nothing is there twice", s.flatMap { it.items }.map { it.id }.sorted(), r.flatMap { it.items }.map { it.id }.sorted())
    }
    @Test fun singersTheyLikeFirst() {
        val stars = listOf("Shilpi Raj", "Udit Narayan", "Arijit Singh").map { Item(t = "artist", id = it, title = it, by = "2M") }; assertEquals("Arijit Singh", MoodFit.first(stars, listOf("hindi"), likes)[0].title); assertEquals(stars, MoodFit.first(stars, listOf("hindi"), nobody))
        val charts = listOf("Trending 20 India", "Top Weekly Videos Tamil", "Top Weekly Videos Punjabi").map { list(it) }; assertEquals("Top Weekly Videos Punjabi", MoodFit.first(charts, listOf("punjabi"), nobody)[0].title); assertFalse(MoodFit.first(charts, listOf("punjabi"), nobody).size != 3)
    }
}
