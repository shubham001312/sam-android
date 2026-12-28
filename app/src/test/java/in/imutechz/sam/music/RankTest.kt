package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Search order and repeats, on answers YouTube Music gave on 25 Dec 2026 (src/test/resources/search, cut down to what is read). */
class RankTest {
    private fun found(name: String, kind: String): Found = javaClass.classLoader!!.getResource("search/$name-$kind.json")?.let { Catalog.found(Json.parseToJsonElement(it.readText())) } ?: Found()
    /** As Hunt.kt puts them together. */
    private fun songs(q: String, name: String): List<Item> {
        val all = found(name, "all"); val a = Rank.songs(q, found(name, "songs").hits + all.hits + listOfNotNull(all.top) + if (Rank.wantsVideo(q)) found(name, "videos").hits else emptyList(), all.top)
        return a + Rank.songs(q, found(name, "videos").hits, all.top, a)
    }

    @Test fun reads() {
        val f = found("tum-hi-ho", "songs"); assertEquals(20, f.hits.size); assertNotNull(f.next)
        val x = f.hits[0].x; assertEquals("Tum Hi Ho", x.title); assertEquals("Arijit Singh", x.by); assertEquals("Aashiqui 2", x.album); assertEquals(262.0, x.d, 0.0); assertEquals("1.3B plays", x.count); assertEquals("song", f.hits[0].kind)
        // Labels' videos come as "episodes" with a date where the singer usually stands.
        val v = found("tum-hi-ho", "videos").hits[0]; assertEquals("episode", v.kind); assertEquals("Arijit Singh", v.x.by); assertEquals(1, v.x.v)
        assertEquals("artist", found("arijit-singh", "all").top?.x?.t); assertEquals("album", found("aashiqui-2", "all").top?.x?.t)
        assertTrue(found("tum-hi-ho", "albums").hits.all { it.kind == "single" })
    }
    @Test fun original() {
        val l = songs("tum hi ho", "tum-hi-ho"); assertEquals("fsiPzT50ZiM", l[0].id); assertTrue("${l.size}", l.size >= 20)
        val slowed = l.indexOfFirst { Rank.odd(it) }; assertTrue(slowed < 0 || slowed > 5)
    }
    @Test fun noRepeats() {
        for ((q, n) in listOf("tum hi ho" to "tum-hi-ho", "arijit singh" to "arijit-singh", "aashiqui 2" to "aashiqui-2", "kesriya tera ishq" to "kesriya")) {
            val l = songs(q, n); assertEquals(l.size, l.map { it.key }.toSet().size)
            val plain = l.filter { !Rank.odd(it) && it.title.none { c -> c in "([" } }.map { Rank.bare(it.title) + Rank.singers(it.by).sorted() }; assertEquals(q, plain.size, plain.toSet().size)
        }
    }
    @Test fun onlySongs() {
        for ((q, n) in listOf("tum hi ho" to "tum-hi-ho", "arijit singh" to "arijit-singh", "aashiqui 2" to "aashiqui-2", "kesriya tera ishq" to "kesriya")) for (x in songs(q, n)) {
            assertTrue(x.isSong); assertTrue(x.title, x.d <= 1800); assertFalse(x.title, Regex("jukebox|tutorial|reaction|podcast|dance cover|trailer", RegexOption.IGNORE_CASE).containsMatchIn(x.title))
        }
        val long = Hit(Item(id = "a", title = "Tum Hi Ho", by = "X", d = 3700.0, count = "9M plays"), "song"); val talk = Hit(Item(id = "b", title = "Tum Hi Ho podcast", by = "Y", count = "9M plays"), "song"); val part = Hit(Item(id = "c", title = "Tum Hi Ho", by = "Z", count = "9M plays"), "episode")
        assertTrue(Rank.songs("tum hi ho", listOf(long, talk, part)).isEmpty())
    }
    @Test fun film() { val l = songs("aashiqui 2", "aashiqui-2"); assertTrue(l.take(8).all { it.album == "Aashiqui 2" }); assertEquals("Aashiqui 2", Rank.top("aashiqui 2", found("aashiqui-2", "all"), emptyList(), l)?.title) }
    @Test fun singer() { val l = songs("arijit singh", "arijit-singh"); assertTrue(l.take(15).all { "arijit singh" in (it.by + it.title).lowercase() }); assertEquals("artist", Rank.top("arijit singh", found("arijit-singh", "all"), emptyList(), l)?.t) }
    @Test fun ownScript() { val l = songs("আমার সোনার বাংলা", "amar-sonar-bangla"); assertTrue(l.take(4).any { it.title == "Amar Sonar Bangla" }); assertTrue(l.size > 10) }
    @Test fun misspelt() = assertEquals("Arijit Singh", songs("kesriya tera ishq", "kesriya")[0].by)
    @Test fun lineOfLyrics() = assertEquals("fsiPzT50ZiM", songs("hum tere bin ab reh nahi sakte", "line")[0].id)
    @Test fun askedVersion() { val l = songs("tum hi ho karaoke", "karaoke"); assertTrue(l.take(5).all { "karaoke" in (it.title + it.by + it.album).lowercase() }); assertTrue(Rank.wantsVideo("tum hi ho karaoke")); assertFalse(Rank.wantsVideo("tum hi ho")) }

    @Test fun versions() {
        fun s(id: String, title: String, by: String, n: String, d: Double = 200.0) = Hit(Item(id = id, title = title, by = by, count = n, d = d), "song")
        val l = Rank.songs("perfect", listOf(s("1", "Perfect (Karaoke Version)", "Sing King", "9M plays"), s("2", "Perfect", "Nobody", "2K plays"), s("3", "Perfect (Slowed)", "X", "5M plays"), s("4", "Perfect", "Ed Sheeran", "6B plays"), s("5", "Perfect", "Ed Sheeran & Beyoncé", "900M plays"), s("6", "Perfect [Karaoke]", "Party Tyme", "3M plays")))
        assertEquals("4", l[0].id); assertFalse("the same singer again", l.any { it.id == "5" }); assertEquals("one karaoke", 1, l.count { "arao" in it.title }); assertTrue(l.any { it.id == "3" })
    }
    @Test fun words() {
        assertEquals("mr", Rank.bones("আমার")); assertEquals(Rank.bones("amar"), Rank.bones("আমার")); assertEquals(Rank.bones("bangla"), Rank.bones("বাংলা")); assertEquals(Rank.bones("arijit"), Rank.bones("अरिजीत"))
        assertEquals(Rank.fold("aashiqui"), Rank.fold("ashiqui")); assertEquals("kesariya", Rank.bare("Kesariya (From \"Brahmastra\")")); assertEquals(1.3e9, Rank.count("1.3B plays"), 1.0); assertEquals(646607.0, Rank.count("646,607 views"), 0.0); assertEquals(0.0, Rank.count("No views"), 0.0)
        assertEquals("despacito", Rank.ask("Despacito lyrics").lowercase()); assertEquals("song", Rank.ask("song"))
    }
    @Test fun albums() { val l = songs("tum hi ho", "tum-hi-ho"); assertEquals("Aashiqui 2", Rank.albums("tum hi ho", found("tum-hi-ho", "albums").hits, l)[0].title) }
    @Test fun top() { assertNull(Rank.top("rowdy baby", null, listOf(Item(t = "artist", id = "UC1", title = "Rowdy Baby")), listOf(Item(title = "Rowdy Baby")))); assertEquals("UC2", Rank.top("ed sheeran", null, listOf(Item(t = "artist", id = "UC2", title = "Ed Sheeran")))?.id) }
    @Test fun onPhone() { val l = Rank.mine("tum hi", listOf(Item(src = "file", id = "1", title = "Tum Hi Ho", by = "Arijit Singh"), Item(src = "file", id = "2", title = "Hello", by = "Adele"))); assertEquals(listOf("1"), l.map { it.id }) }
    // ---- All of YouTube
    private fun video(id: String, title: String, by: String, time: String, views: String) = """{"videoRenderer":{"videoId":"$id","title":{"runs":[{"text":"$title"}]},"ownerText":{"runs":[{"text":"$by","navigationEndpoint":{"browseEndpoint":{"browseId":"UC$id"}}}]}""" + (if (time.isEmpty()) "" else ""","lengthText":{"simpleText":"$time"}""") + ""","viewCountText":{"simpleText":"$views"}}}"""
    private fun tube(vararg v: String, fixed: String = "") = Catalog.tube(Json.parseToJsonElement("""{"contents":{"a":[${if (fixed.isEmpty()) "" else """{"showingResultsForRenderer":{"correctedQuery":{"runs":[{"text":"$fixed"}]}}},"""}${v.joinToString(",")},{"reelShelfRenderer":{"items":[${video("short", "tum hi ho short", "X", "0:50", "5 views")}]}},{"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"NEXT"}}}}]}}"""))
    @Test fun readsTube() {
        val f = tube(video("a", "Tum Hi Ho", "T-Series - Topic", "4:28", "517,116,937 views"), video("b", "Live now", "T", "", "12 watching"), fixed = "tum hi ho aashiqui")
        assertEquals("NEXT", f.next); assertEquals("tum hi ho aashiqui", f.fixed); assertEquals("no Shorts, nothing live", listOf("a"), f.hits.map { it.x.id })
        val x = f.hits[0].x; assertEquals("T-Series", x.by); assertEquals("517M views", x.count); assertEquals(268.0, x.d, 0.0); assertEquals("tube", f.hits[0].kind)
        assertEquals("next pages come in another place", 1, Catalog.tube(Json.parseToJsonElement("""{"onResponseReceivedCommands":[${video("c", "Song", "Y", "3:00", "9 views")}]}""")).hits.size)
    }
    /** A song only its singer has put on YouTube, with hardly any views, is found and stands first. */
    @Test fun smallSongs() {
        val f = tube(video("a", "Nodir Pare Eka Bose | New Bangla Song", "Rahul Das", "4:10", "312 views"), video("b", "Nodir Pare natok episode 4", "Drama BD", "22:00", "9,000,000 views"), video("c", "River bank erosion explained", "Geo", "6:00", "2,000,000 views"), video("d", "Nodir Pare Eka Bose Karaoke", "K", "4:10", "50 views"))
        val music = listOf(Hit(Item(id = "m", title = "Eka", by = "Someone", count = "20M plays", d = 200.0), "song"))
        assertFalse(Rank.has("nodir pare eka bose", music[0].x)); val l = Rank.songs("nodir pare eka bose", music + f.hits); assertEquals("a", l[0].id); assertFalse(l.any { it.id == "b" || it.id == "c" })
        val more = Rank.songs("nodir pare eka bose", f.hits, null, listOf(l[0]), wide = true); assertEquals("only new ones", listOf("d"), more.map { it.id })
    }
    @Test fun live() { val l = Rank.songs("abhi mujhme kahin", listOf(Hit(Item(id = "l", title = "Abhi Mujh Me Kahin : Live", by = "Choir", count = "12M views", d = 300.0), "tube"), Hit(Item(id = "o", title = "Abhi Mujh Mein Kahin", by = "Sonu Nigam", count = "282M plays", d = 360.0), "song"))); assertEquals("o", l[0].id) }
    @Test fun spelling() {
        assertEquals("kala chasma song", Rank.forTube("kala chasma")); assertEquals("kala chasma song", Rank.forTube("kala chasma song")); assertEquals("tum hi ho aashiqui", Rank.forTube("tum hi ho aashiqui"))
        assertEquals("kala chashma", Rank.spelled("kala chasma", "kala chashma song")); assertEquals("same", Rank.spelled("same", null)); assertEquals("kala chashma song", Rank.spelled("kala chasma song", "kala chashma song"))
    }
}
