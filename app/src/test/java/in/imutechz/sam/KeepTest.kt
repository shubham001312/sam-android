package `in`.imutechz.sam

import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Keep
import `in`.imutechz.sam.feed.Seen
import `in`.imutechz.sam.feed.WatchLog
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** One account, two phones and a server that keeps the newest copy, like app/worker/index.js. */
class KeepTest {
    private var copy: JsonObject? = null
    private inner class Phone(vararg start: Pair<String, String>) {
        val has = start.toMap().toMutableMap(); var marks: Keep.Marks? = null
        fun raw() = Keep.names.associateWith { has[it] }
        operator fun set(k: String, v: String?) { if (v == null) has.remove(k) else has[k] = v }
        /** Looks at the server, joins, saves: what Account does, at the second [now]. */
        fun sync(now: Long) { val m = Keep.note(raw(), marks, now); val j = Keep.join(raw(), m, copy ?: JsonObject(emptyMap())); j.changes.forEach { (k, v) -> this[k] = v }; marks = Keep.note(raw(), j.marks, now); copy = J.parseToJsonElement(sent()).jsonObject }
        fun sent() = Keep.pack(raw(), marks!!)
        val watched get() = J.decodeFromString<WatchLog>(has["watched"] ?: "{}")
        val titles get() = J.parseToJsonElement(has["entries"] ?: "[]").jsonArray.map { it.jsonObject["title"]!!.jsonPrimitive.content }
        val searches get() = J.decodeFromString<List<String>>(has["songSearches"] ?: "[]")
    }
    private fun log(vararg s: Seen) = J.encodeToString(WatchLog(s.sortedByDescending { it.at }))
    private fun ids(p: Phone) = p.watched.list.map { it.id }
    private val note = """{"title":"Buy pens","body":"blue ones","kind":0}"""; private val piku = """{"title":"Pack your essentials","kind":1,"when":"2027-01-09T09:00","cycle":true}"""

    // ---- Watch history
    @Test fun twoPhonesWatch() {
        val a = Phone("watched" to log(Seen("one", "One", at = 1000), Seen("two", "Two", at = 3000, t = 60.0))); val b = Phone("watched" to log(Seen("three", at = 2000), Seen("two", at = 4000, t = 90.0)))
        a.sync(10); b.sync(11); a.sync(12); assertEquals(listOf("two", "three", "one"), ids(a)); assertEquals(a.watched, b.watched); assertEquals(90.0, a.watched.list[0].t!!, 0.0); assertEquals("Two", a.watched.list[0].title)
    }
    @Test fun takenOutStaysOut() {
        val a = Phone("watched" to log(Seen("one", at = 1000), Seen("two", at = 2000))); val b = Phone(); a.sync(10); b.sync(11)
        a["watched"] = J.encodeToString(a.watched.without("one", 5000)); a.sync(12); b.sync(13); a.sync(14); assertEquals(listOf("two"), ids(b)); assertEquals(listOf("two"), ids(a))
        b["watched"] = J.encodeToString(b.watched.saw(Seen("one", at = 9000))); b.sync(15); a.sync(16); assertEquals(listOf("one", "two"), ids(a))
    }
    @Test fun clearedIsClearedEverywhere() {
        val a = Phone("watched" to log(Seen("one", at = 1000))); val b = Phone(); a.sync(10); b.sync(11); b["watched"] = J.encodeToString(b.watched.saw(Seen("late", at = 9000)))
        a["watched"] = J.encodeToString(a.watched.clear(5000)); a.sync(12); b.sync(13); a.sync(14); assertEquals(listOf("late"), ids(a)); assertEquals(listOf("late"), ids(b))
    }
    @Test fun aWrongClockHidesNothingNew() { val l = WatchLog().clear(9_000_000).saw(Seen("new", at = 5000)); assertEquals(listOf("new"), l.with(WatchLog()).list.map { it.id }) }
    @Test fun joiningTwiceChangesNothing() { val a = WatchLog(listOf(Seen("x", at = 5), Seen("y", at = 3)), mapOf("z" to 9L), 1); val b = WatchLog(listOf(Seen("y", at = 7), Seen("z", at = 8))); assertEquals(a.with(b), a.with(b).with(b)); assertEquals(a.with(b), b.with(a)); assertEquals(listOf("y", "x"), a.with(b).list.map { it.id }) }
    @Test fun neverMoreThan300() { var l = WatchLog(); repeat(400) { l = l.saw(Seen("v$it", at = it.toLong())) }; assertEquals(300, l.list.size); assertEquals("v399", l.list[0].id) }

    // ---- The video, the queue, searches, settings
    @Test fun aNewPhoneGetsEverything() {
        val a = Phone("watched" to log(Seen("one", "One", at = 1000)), "lastVideo" to """{"id":"vid","title":"Long","channel":"C","t":125.0}""", "songSearches" to """["arijit","lofi"]""", "sleepMinutes" to "45", "jobNotes" to "off",
            "feedTaste" to """{"day":20000,"who":{"C":3.5},"what":{"math":1.5}}""", "lastQueue" to """{"queue":[{"t":"song","src":"yt","id":"s1","title":"S1"},{"t":"song","src":"file","id":"f","title":"F"},{"t":"song","src":"yt","id":"s2","title":"S2"}],"at":2,"t":33.0}""")
        a.sync(10); val b = Phone(); b.sync(20)
        for (k in listOf("watched", "lastVideo", "songSearches", "sleepMinutes", "jobNotes", "feedTaste")) assertEquals(k, a.has[k], b.has[k])
        val q = J.parseToJsonElement(b.has["lastQueue"]!!).jsonObject; assertEquals(listOf("s1", "s2"), q["queue"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }); assertEquals("1", q["at"].toString()); assertEquals("33.0", q["t"].toString())
        val before = copy; b.sync(30); a.sync(31); assertEquals(before!!["plus"]!!.jsonObject["last"], copy!!["plus"]!!.jsonObject["last"])
    }
    @Test fun aFinishedVideoIsFinishedEverywhere() {
        val a = Phone("lastVideo" to """{"id":"vid","t":125.0}"""); val b = Phone(); a.sync(10); b.sync(11); assertNotNull(b.has["lastVideo"]); b["lastVideo"] = null; b.sync(12); a.sync(13); assertNull(a.has["lastVideo"])
        a["lastVideo"] = """{"id":"new","t":5.0}"""; a.sync(14); b.sync(15); assertTrue("new" in b.has["lastVideo"]!!)
    }
    @Test fun searchesJoinAndDeletedOnesStayAway() {
        val a = Phone("songSearches" to """["one","two"]"""); val b = Phone("songSearches" to """["three"]"""); a.sync(10); b.sync(11); a.sync(12); assertEquals(setOf("one", "two", "three"), a.searches.toSet())
        a["songSearches"] = "[]"; a.sync(13); b.sync(14); assertEquals(emptyList<String>(), b.searches); assertFalse("three" in copy.toString())
        b["songSearches"] = """["four"]"""; b.sync(15); a["songSearches"] = null; a.sync(16); assertEquals(listOf("four"), a.searches)
    }
    @Test fun bothTastesCount() {
        val a = Phone("feedTaste" to """{"day":20000,"who":{"A":4.0,"C":2.0}}"""); val b = Phone(); a.sync(10); b.sync(11); a["feedTaste"] = """{"day":20001,"who":{"A":4.0,"C":2.0,"D":1.0}}"""; b["feedTaste"] = """{"day":20001,"who":{"A":-1.0,"C":2.0}}"""
        a.sync(12); b.sync(13); a.sync(14); val t = J.parseToJsonElement(a.has["feedTaste"]!!).jsonObject["who"]!!.jsonObject; assertEquals("-1.0", t["A"].toString()); assertEquals("1.0", t["D"].toString()); assertEquals(a.has["feedTaste"]!!.length, b.has["feedTaste"]!!.length)
    }

    // ---- Notes and reminders
    @Test fun notesOnlyAfterAYes() {
        val a = Phone("entries" to "[$note]"); a.sync(10); assertFalse("Buy pens" in a.sent()); a["notesKept"] = "off"; a.sync(11); assertFalse("Buy pens" in a.sent())
        a["notesKept"] = "on"; a.sync(12); assertTrue("Buy pens" in a.sent()); val b = Phone(); b.sync(13); assertEquals("on", b.has["notesKept"]); assertEquals(listOf("Buy pens"), b.titles)
    }
    @Test fun switchedOffTheCopyForgetsThem() {
        val a = Phone("entries" to "[$note]", "notesKept" to "on"); val b = Phone(); a.sync(10); b.sync(11); b["entries"] = """[{"title":"Second"},$note]"""; b.sync(12); a["notesKept"] = "off"; a.sync(13)
        val plus = copy!!["plus"]!!.jsonObject; assertNull(plus["notes"]); assertNull(plus["gone"]?.jsonObject?.get("n")); assertFalse("Buy pens" in copy.toString() || "Second" in copy.toString())
        // The other phone hears of it, stops sending, and keeps its own.
        b.sync(14); assertEquals("off", b.has["notesKept"]); assertFalse("Buy pens" in b.sent()); assertEquals(2, b.titles.size)
        b["notesKept"] = "on"; b.sync(15); a.sync(16); assertEquals(setOf("Second", "Buy pens"), a.titles.toSet())
    }
    @Test fun deletedAndChangedNotes() {
        val a = Phone("entries" to """[$note,{"title":"Old"}]""", "notesKept" to "on"); val b = Phone(); a.sync(10); b.sync(11); a["entries"] = """[{"title":"Buy pens","body":"red ones"}]"""; a.sync(12); b.sync(13); a.sync(14)
        assertEquals(listOf("Buy pens"), b.titles); assertTrue("red ones" in b.has["entries"]!!); assertEquals(1, a.titles.size)
    }
    @Test fun whatIsOverDoesNotRingAgain() { val a = Phone("entries" to """[{"title":"Past","kind":1,"when":"2020-01-01T09:00"},{"title":"Next","kind":1,"when":"2099-01-01T09:00"}]""", "notesKept" to "on"); a.sync(10); val b = Phone(); b.sync(11); val l = J.parseToJsonElement(b.has["entries"]!!).jsonArray.associate { it.jsonObject["title"]!!.jsonPrimitive.content to it.jsonObject["sent"]?.toString() }; assertEquals("true", l["Past"]); assertNull(l["Next"]) }
    @Test fun pikuNeverLeaves() {
        val a = Phone("entries" to "[$piku,$note]", "notesKept" to "on", "cycle" to """{"days":["2026-12-01"]}""", "chats" to """["secret talk"]""", "conversation" to "secret talk", "me" to """{"name":"Asha","goals":[],"fields":[],"gender":"female"}"""); a.sync(10)
        a["entries"] = "[$note]"; a.sync(11); a["entries"] = "[$piku,$note]"; a.sync(12); val t = a.sent(); for (x in listOf("essentials", "cycle", "2026-12-01", "secret", "female", "gender")) assertFalse(x, x in t); assertTrue("Buy pens" in t)
        assertEquals(1, copy!!["plus"]!!.jsonObject["gone"]?.jsonObject?.get("n")?.jsonObject?.size ?: 1)   // not even a number of it
        // Whatever a server sends, PIKU's reminders are not taken from there, and the ones here stay.
        copy = JsonObject(copy!! + ("plus" to JsonObject(copy!!["plus"]!!.jsonObject + ("notes" to J.parseToJsonElement("[$piku]"))))); val b = Phone(); b.sync(13); assertFalse("essentials" in (b.has["entries"] ?: "")); a.sync(14); assertEquals(listOf("Pack your essentials", "Buy pens"), a.titles)
    }

    /** The server cuts long texts: the cut one that comes back is no second note. */
    @Test fun aCutNoteIsNoSecondNote() {
        val long = "x".repeat(6000); val ask = "y".repeat(150); val a = Phone("entries" to """[{"title":"Long","body":"$long"}]""", "songSearches" to """["$ask"]""", "notesKept" to "on"); a.sync(10)
        copy = J.parseToJsonElement(copy.toString().replace(long, long.take(5000))).jsonObject; a.sync(11); assertEquals(listOf("Long"), a.titles); assertEquals(listOf(ask), a.searches)
    }
    /** SAM 2 lost the mark of PIKU's reminder when it was changed by hand. */
    @Test fun pikuWithoutItsMark() { val a = Phone("entries" to """[{"title":"Pack your essentials","kind":1,"when":"2027-01-09T10:00"},$note]""", "notesKept" to "on"); a.sync(10); assertFalse("essentials" in a.sent()); a.sync(11); assertEquals(2, a.titles.size) }

    // ---- Older apps, room, coming back
    /** Clearing or removing while signed out is about what was watched then, not about the account's history. */
    @Test fun clearedWithoutAnAccount() {
        val guest = mapOf("watched" to J.encodeToString(WatchLog(listOf(Seen("two", at = 1500))).clear(5000).saw(Seen("new", at = 6000)))); val kept = mapOf("watched" to log(Seen("one", at = 1000)))
        val b = J.decodeFromString<WatchLog>(Keep.back(kept, guest, 9)["watched"]!!); assertEquals(listOf("new", "one"), b.list.map { it.id }); assertEquals(0L, b.cleared)
        assertEquals(0L, J.decodeFromString<WatchLog>(Keep.back(mapOf("look" to "dark"), guest, 9)["watched"]!!).cleared)
        val a = Phone("watched" to kept["watched"]!!); a.sync(10); val n = Phone("watched" to Keep.fresh(guest["watched"]!!)); n.sync(11); a.sync(12); assertEquals(listOf("new", "one"), ids(n)); assertEquals(listOf("new", "one"), ids(a))
    }
    @Test fun anOlderCopyTakesNothingAway() {
        val a = Phone("watched" to log(Seen("one", at = 1000)), "songSearches" to """["one"]""", "entries" to "[$note]", "notesKept" to "on", "lastVideo" to """{"id":"vid","t":125.0}"""); a.sync(10); val had = a.has.toMap()
        copy = JsonObject(copy!! - "plus"); a.sync(11); assertEquals(had, a.has.toMap()); assertTrue("Buy pens" in copy.toString())
    }
    @Test fun afterTheUpdateTheWholeCopyIsReadAgain() { val m = J.decodeFromString<Keep.Marks>("""{"rev":7,"sum":5,"set":{"look":1}}""").ready(); assertEquals(0L, m.rev); assertEquals(7L, m.copy(rev = 7).ready().rev) }
    @Test fun anUpdatedPhoneThatWasAwayDoesNotWin() {
        val a = Phone("lastVideo" to """{"id":"fresh","t":9.0}"""); a.marks = Keep.Marks(v = 1, set = mapOf("lastVideo" to 0)); a.sync(1000)
        val b = Phone("lastVideo" to """{"id":"stale","t":9.0}"""); b.marks = Keep.Marks(set = mapOf("look" to 1)).ready(); b.sync(2000); assertTrue("fresh" in b.has["lastVideo"]!!)
    }
    @Test fun itFits() {
        fun song(k: Int) = """{"src":"yt","id":"song$k","title":"${"T".repeat(60)}$k","by":"${"B".repeat(30)}","art":"https://x/${"a".repeat(80)}"}"""
        val l = WatchLog(List(300) { Seen("video-id-$it", "ক".repeat(120), "C".repeat(60), at = 1000L + it, t = 1.0) }); val p = Phone("likedSongs" to (0..3000).joinToString(",", "[", "]", transform = ::song), "keptMusic" to (0..400).joinToString(",", "[", "]", transform = ::song), "myLists" to """[{"id":"m","name":"M","songs":${(0..2000).joinToString(",", "[", "]", transform = ::song)}}]""",
            "watched" to J.encodeToString(l), "notesKept" to "on", "entries" to List(100) { """{"title":"n$it","body":"${"x".repeat(5000)}"}""" }.joinToString(",", "[", "]")); p.sync(10)
        assertTrue("${p.sent().length}", p.sent().length < 590_000); val plus = copy!!["plus"].toString().length; assertTrue("$plus", plus in 50_000..140_000); assertEquals(300, p.watched.list.size); assertEquals(100, p.titles.size); p.sync(11); assertEquals(100, p.titles.size)
    }
    @Test fun signingOutAndIn() {
        val kept = mapOf("watched" to log(Seen("one", at = 1000)), "lastVideo" to """{"id":"mine","t":5.0}""", "songSearches" to """["a"]""", "entries" to "[$piku,$note]", "notesKept" to "on")
        val b = Keep.back(kept, mapOf("watched" to log(Seen("guest", at = 2000)), "lastVideo" to """{"id":"guest","t":5.0}""", "songSearches" to """["b"]""", "entries" to """[{"title":"G"}]"""), 1000)
        assertEquals(listOf("guest", "one"), J.decodeFromString<WatchLog>(b["watched"]!!).list.map { it.id }); assertEquals(kept["lastVideo"], b["lastVideo"]); assertEquals(setOf("a", "b"), J.decodeFromString<List<String>>(b["songSearches"]!!).toSet())
        assertEquals(3, J.parseToJsonElement(b["entries"]!!).jsonArray.size); assertTrue("cycle" in b["entries"]!!)
    }

    // ---- what a person would miss on another phone
    private fun heard(id: String, n: Int, last: Long, skip: Int = 0, sec: Int = n * 200) = """"yt:$id":{"s":{"t":"song","src":"yt","id":"$id","title":"Song $id","by":"Singer $id","art":"https://x/$id.jpg"},"n":$n,"sec":$sec,"last":$last,"full":$n,"skip":$skip}"""
    private fun names(p: Phone, k: String) = J.parseToJsonElement(p.has[k] ?: "[]").jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
    @Test fun whatTheyAlwaysSkipStaysAwayOnANewPhone() {
        val a = Phone("heardSongs" to "{" + heard("good", 5, 9000) + "," + heard("never", 0, 8000, 4, 9) + "," + heard("once", 0, 7000, 1, 5) + "}"); a.sync(10); val b = Phone(); b.sync(11)
        val h = J.parseToJsonElement(b.has["heardSongs"]!!).jsonObject; assertEquals(setOf("yt:good", "yt:never"), h.keys); assertEquals("4", h["yt:never"]!!.jsonObject["skip"].toString()); assertEquals("not in the history", listOf("good"), names(b, "playedSongs"))
    }
    @Test fun nearlyTheWholeHistoryTravels() {
        val a = Phone("heardSongs" to List(320) { heard("song%07d".format(it), 1 + it % 9, 1000L + it) }.joinToString(",", "{", "}")); a.sync(10); val b = Phone(); b.sync(11); val h = J.parseToJsonElement(b.has["heardSongs"]!!).jsonObject
        assertTrue("${h.size}", h.size > 290); assertTrue("every song has a picture", h.values.all { it.jsonObject["s"]!!.jsonObject["art"]!!.jsonPrimitive.content.startsWith("https://") })
        val art = a.has["heardSongs"]; a.sync(12); assertEquals("and here nothing changes", J.parseToJsonElement(art!!), J.parseToJsonElement(a.has["heardSongs"]!!))
    }
    @Test fun anOldFavouriteIsNotForgotten() {
        val all = (List(420) { "n$it" to `in`.imutechz.sam.music.Heard(`in`.imutechz.sam.core.Item(id = "n$it"), n = 1, last = 1000L + it) } + ("old" to `in`.imutechz.sam.music.Heard(`in`.imutechz.sam.core.Item(id = "old"), n = 40, last = 1))).toMap()
        val k = Keep.worthKeeping(all); assertEquals(350, k.size); assertTrue("old" in k && "n419" in k && "n0" !in k)
    }
    @Test fun longPlaylistsShareTheRoom() {
        fun list(id: String, n: Int) = """{"id":"$id","name":"$id","songs":${List(n) { """{"src":"yt","id":"$id-$it","title":"${"T".repeat(40)}","by":"${"B".repeat(20)}","art":"https://x/${"a".repeat(60)}"}""" }.joinToString(",", "[", "]")}}"""
        val a = Phone("myLists" to "[" + list("huge", 1500) + "," + list("small", 30) + "," + list("big", 900) + "," + list("tiny", 3) + "]"); a.sync(10); val b = Phone(); b.sync(11)
        val n = J.parseToJsonElement(b.has["myLists"]!!).jsonArray.associate { it.jsonObject["id"]!!.jsonPrimitive.content to it.jsonObject["songs"]!!.jsonArray.size }; assertEquals(30, n["small"]); assertEquals(3, n["tiny"]); assertTrue("$n", n["huge"]!! > 500 && n["big"]!! > 500); assertTrue("${b.sent().length}", b.sent().length < 590_000)
    }
    @Test fun aYouTubeListBroughtInBeforeSigningInIsJoined() {
        fun one(c: Char, n: Int) = """["UC${"$c".repeat(22)}","Channel $c",$n]"""
        val a = Phone("ytTaste" to """{"at":5000.0,"channels":[${one('a', 7)},${one('b', 2)}],"songs":[]}"""); a.sync(10); a["tubeKept"] = "on"; a.sync(20)
        val b = Phone("ytTaste" to """{"at":9000.0,"channels":[${one('b', 5)},${one('c', 3)}],"songs":[]}"""); b.sync(30)
        assertEquals(listOf("a", "b", "c").map { "Channel $it" }, Regex("Channel \\w").findAll(b.has["ytTaste"]!!).map { it.value }.toList())
        a.sync(31); assertEquals(b.has["ytTaste"], a.has["ytTaste"])
        // One channel is taken out: it stays away, on both.
        a["ytTaste"] = """{"at":9500.0,"channels":[${one('a', 7)}],"songs":[]}"""; a.sync(40); b.sync(41); a.sync(42); assertFalse("Channel b" in b.has["ytTaste"]!!); assertFalse("Channel b" in a.has["ytTaste"]!!); assertFalse("Channel c" in copy.toString())
    }
    @Test fun aListIsNotMissedWhenKeepingIsSwitchedOnLater() {
        val a = Phone("ytTaste" to """{"at":1.0,"channels":[["UC${"a".repeat(22)}","Channel a",7]],"songs":[]}"""); a.sync(10); a["ytTaste"] = """{"at":2.0,"channels":[["UC${"d".repeat(22)}","Channel d",7]],"songs":[]}"""; a.sync(100)
        val b = Phone("ytTaste" to """{"at":1.0,"channels":[["UC${"b".repeat(22)}","Channel b",3]],"songs":[]}"""); b.sync(101); a["tubeKept"] = "on"; a.sync(110); b.sync(111); a.sync(112)
        for (x in listOf(a, b)) { assertTrue("Channel d" in x.has["ytTaste"]!!); assertTrue("Channel b" in x.has["ytTaste"]!!) }
    }
    @Test fun theYouTubeListOnlyAfterAYes() {
        val tube = """{"at":5000.0,"channels":[["UC${"a".repeat(22)}","Channel",7]],"songs":[["abcdefghijk","Song","By",3]]}"""; val a = Phone("ytTaste" to tube); a.sync(10); assertFalse("abcdefghijk" in copy.toString())
        a["tubeKept"] = "on"; a.sync(20); val b = Phone(); b.sync(21); assertEquals(J.parseToJsonElement(tube), J.parseToJsonElement(b.has["ytTaste"]!!)); assertEquals("on", b.has["tubeKept"])
        b["tubeKept"] = "off"; b.sync(30); a.sync(31); assertFalse("abcdefghijk" in copy.toString()); assertNotNull("switched off, it stays on both", a.has["ytTaste"]); assertNotNull(b.has["ytTaste"])
        a["tubeKept"] = "on"; a.sync(40); b.sync(41); a["ytTaste"] = null; a.sync(50); b.sync(51); assertNull("taken out, it goes on both", b.has["ytTaste"])
    }
    @Test fun theSongLineTravels() { val a = Phone("songLine" to "string"); a.sync(10); val b = Phone(); b.sync(11); assertEquals("string", b.has["songLine"]) }
}
