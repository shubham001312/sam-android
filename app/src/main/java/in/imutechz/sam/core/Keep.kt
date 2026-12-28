package `in`.imutechz.sam.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.feed.Clip
import `in`.imutechz.sam.feed.WatchLog
import `in`.imutechz.sam.music.Heard
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.MyList
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put

/**
 * The account copy: text in, text out, nothing of Android, so it can be checked on a computer.
 * Two phones are joined, one never replaces the other. Lists: everything of both, without what was taken out on either ([Marks.gone]).
 * Counts: the higher one, so joining twice changes nothing. Settings and the profile: the newer one.
 * "me", "liked", "myLists", "kept" and "tongues" have the shape SAM 2 and 3.0 to 3.2 know. "more" is known since 3.3. Everything newer is in "plus":
 * the server keeps it when an older SAM saves without it.
 * Notes and reminders go along only while "notesKept" is "on", what the person brought from YouTube only while "tubeKept" is "on". Entries of PIKU ([Entry.cycle]) and the gender never do.
 */
internal object Keep {
    /** Changes with every song or video, so it alone is sent less often. */
    val history = setOf("heardSongs", "heardDays", "videoSeen", "playedSongs", "refusedSongs", "watched", "lastVideo", "lastQueue", "feedTaste", "songSearches")
    private val settings = listOf("look", "tint", "soundShape", "autoRadio", "reviewFeed", "activeCourse")
    /** Newer ones, kept in "plus": plain settings, and values of which the newer one counts. */
    private val plain = listOf("sleepMinutes", "jobNotes", "notesKept", "tubeKept", "songLine"); private val single = listOf("lastVideo", "lastQueue", "feedTaste", "ytTaste") + plain
    private val newMarks = setOf("q", "n")
    val names = listOf("me", "likedSongs", "myLists", "keptMusic", "tongues", "blockedArtists", "savedVideos", "coursesV1", "examFav", "done", "entries", "ytTaste") + history + settings + plain

    @Serializable private data class Rest(val heard: List<Heard> = emptyList(), val days: Map<String, Int> = emptyMap(), val cleared: Long = 0, val blocked: List<String> = emptyList(), val refused: List<String> = emptyList(), val videos: List<Clip> = emptyList(), val seen: List<String> = emptyList(),
        val courses: JsonObject = JsonObject(emptyMap()), val exams: List<Int> = emptyList(), val done: List<Int> = emptyList(), val set: Map<String, String> = emptyMap(), val at: Map<String, Long> = emptyMap(), val gone: Map<String, Map<String, Long>> = emptyMap())
    /** "lastQueue", as the player writes it. */
    @Serializable private data class Row(val queue: List<Item> = emptyList(), val at: Int = -1, val t: Double = 0.0)
    /** "feedTaste": what Shorts taught (feed/Likes.kt). It fades by 3 % a day. */
    @Serializable private data class Liked(val day: Long = 0, val who: Map<String, Float> = emptyMap(), val what: Map<String, Float> = emptyMap())
    /** "ytTaste", as feed/Taste.kt writes it: channels [id, name, weight] and songs [id, title, by, weight], the most watched first. */
    @Serializable private data class Tube(val at: Double = 0.0, val channels: List<JsonArray> = emptyList(), val songs: List<JsonArray> = emptyList())
    @Serializable private data class Plus(val watched: WatchLog? = null, val last: Clip? = null, val queue: Row? = null, val taste: Liked? = null, val searches: List<String> = emptyList(), val notes: List<Entry> = emptyList(), val tube: Tube? = null,
        val set: Map<String, String> = emptyMap(), val at: Map<String, Long> = emptyMap(), val gone: Map<String, Map<String, Long>> = emptyMap(), /** What the phone that wrote this knows, see [NOW]: from an older one the server keeps the newer parts. */ val v: Int = 0)
    @Serializable private data class Whole(val me: Person?, val liked: List<Item>, val myLists: List<MyList>, val kept: List<Item>, val tongues: List<String>?, val more: Rest)
    /**
     * What this phone knew when it last looked. [keys] and [forms]: what the lists held, to see what came and went. [gone]: by list, when a thing was
     * taken out (seconds) or put in (the same, below zero). [at]: when a setting changed. [cleared]: when the history was cleared. [rev], [sum]: the copy the server has.
     */
    @Serializable data class Marks(val rev: Long = 0, val sum: Long = 0, val keys: Map<String, List<String>> = emptyMap(), val forms: Map<String, Int> = emptyMap(), val set: Map<String, Int> = emptyMap(), val at: Map<String, Long> = emptyMap(), val gone: Map<String, Map<String, Long>> = emptyMap(), val heard: Boolean = false, val cleared: Long = 0, val v: Int = 0) {
        /** Written by a SAM that knew less than this one ("plus" came with 1, "songLine" and "tubeKept" with 2): the whole copy is read again, else its new part would be overwritten unseen. */
        fun ready() = if (v >= NOW) this else copy(rev = 0, sum = 0, v = NOW)
    }
    private const val NOW = 2
    /** [changes]: saved values that are different now. */
    class Joined(val changes: Map<String, String?>, val marks: Marks)

    // ---- Reading. One odd line never costs the whole list, but then nothing in that list counts as taken out.
    private class Part<T>(val all: List<T>, val sure: Boolean)
    private fun tree(t: String?): JsonElement? = t?.let { runCatching { J.parseToJsonElement(it) }.getOrNull() }
    private inline fun <reified T> part(e: JsonElement?): Part<T> { val a = e as? JsonArray ?: return Part(emptyList(), false); val l = a.mapNotNull { x -> runCatching { J.decodeFromJsonElement<T>(x) }.getOrNull() }; return Part(l, l.size == a.size) }
    private inline fun <reified T> thing(e: JsonElement?): T? = e?.let { runCatching { J.decodeFromJsonElement<T>(it) }.getOrNull() }
    private class Here(raw: Map<String, String?>) {
        val liked = part<Item>(tree(raw["likedSongs"])); val lists = part<MyList>(tree(raw["myLists"])); val kept = part<Item>(tree(raw["keptMusic"])); val videos = part<Clip>(tree(raw["savedVideos"]))
        val blocked = part<String>(tree(raw["blockedArtists"])); val exams = part<Int>(tree(raw["examFav"])); val done = part<Int>(tree(raw["done"]))
        val searches = part<String>(tree(raw["songSearches"])).let { Part(it.all.take(10), it.sure || raw["songSearches"] == null) }
        val entries = part<Entry>(tree(raw["entries"])); val notes = Part(entries.all.filter { !it.piku }, entries.sure)
    }
    /** PIKU's own reminder. SAM 2 lost the mark when one was changed by hand, so its name counts too. */
    private val Entry.piku get() = cycle || title == "Pack your essentials"
    /** Songs from this phone's own files mean nothing on another one. */
    private fun travels(s: Item) = s.src != "file" && s.id.isNotEmpty()
    /** Searches and notes are told apart by a number made from their words, so a list of what was deleted holds no words. The server cuts long ones: a cut one is still the same. */
    private fun code(s: String) = ((s.hashCode().toLong() shl 32) or (s.reversed().hashCode().toLong() and 0xFFFFFFFFL)).toString(36)
    private fun code(x: Entry) = code("${x.kind}|${x.`when`.orEmpty()}|${x.title.take(200)}|${x.body.take(5000)}|${x.video.orEmpty()}")
    private fun asked(s: String) = code(s.take(120).trim().lowercase())
    private fun keysOf(h: Here): Map<String, List<String>?> { fun <T> of(p: Part<T>, key: (T) -> String) = if (p.sure) p.all.map(key).distinct() else null
        return mapOf("l" to of(Part(h.liked.all.filter(::travels), h.liked.sure)) { it.key }, "k" to of(h.kept) { it.id }, "v" to of(h.videos) { it.id }, "b" to of(h.blocked) { it }, "e" to of(h.exams) { "$it" }, "d" to of(h.done) { "$it" }, "q" to of(h.searches, ::asked), "n" to of(h.notes, ::code),
            "p" to if (h.lists.sure) h.lists.all.flatMap { l -> listOf(l.id) + l.songs.filter(::travels).map { l.id + "|" + it.key } }.distinct() else null) }
    private fun person(t: String?) = thing<Person>(tree(t))?.copy(gender = null)
    /** The person's songs by name. SAM 2 used other keys, so a song can be there twice: it counts as one. */
    private fun heardIn(t: String?): Map<String, Heard> { val out = LinkedHashMap<String, Heard>()
        for (e in (tree(t) as? JsonObject)?.values.orEmpty()) { val x = thing<Heard>(e) ?: continue; val w = out[x.s.key]; out[x.s.key] = if (w == null) x else (if (w.last >= x.last) w else x).copy(n = w.n + x.n, sec = w.sec + x.sec, full = w.full + x.full, skip = w.skip + x.skip) }
        return out }

    // ---- What changed on this phone
    private fun seen(raw: Map<String, String?>, h: Here, m: Marks): Marks = m.copy(v = NOW, keys = keysOf(h).mapValues { (c, l) -> l ?: m.keys[c].orEmpty() }, heard = raw["heardSongs"] != null,
        forms = h.lists.all.associate { l -> l.id to (l.name + l.songs.filter(::travels).joinToString { it.key }).hashCode() },
        set = (settings + "tongues").mapNotNull { k -> raw[k]?.let { k to it.hashCode() } }.toMap() + single.associateWith { raw[it]?.hashCode() ?: 0 } + listOfNotNull(person(raw["me"])?.let { "me" to it.hashCode() }))
    /** Compares with what was known and writes down what came, went or changed. Seen for the first time, nothing counts as changed. */
    fun note(raw: Map<String, String?>, old: Marks?, now: Long): Marks {
        val h = Here(raw); val new = seen(raw, h, old ?: Marks()); if (old == null) return new
        val gone = old.gone.toMutableMap(); val keys = keysOf(h)
        for ((c, l) in keys) { val was = old.keys[c]; if (l == null || was == null || l == was) continue
            val here = l.toHashSet(); val before = was.toHashSet(); val lost = was.filter { it !in here && ('|' !in it || c != "p" || it.substringBefore('|') in here) }; val came = l.filter { it !in before }
            if (lost.isNotEmpty() || came.isNotEmpty()) gone[c] = short(gone[c].orEmpty() + lost.associateWith { now } + came.associateWith { -now }) }
        val moved = new.forms.filter { (id, f) -> old.forms[id].let { it != null && it != f } }.keys; if (moved.isNotEmpty() && keys["p"] != null) gone["p"] = short(gone["p"].orEmpty() + moved.associateWith { -now })
        return new.copy(gone = gone, // What an older SAM didn't write down is as good as very old: another phone may know better.
            at = old.at + new.set.filter { (k, v) -> old.set[k] != v && (v != 0 || k in old.set) }.mapValues { (k, _) -> if (k in single && k !in old.set) 1 else now }, cleared = if (old.heard && raw["heardSongs"] == null) now else old.cleared)
    }
    private fun short(m: Map<String, Long>): Map<String, Long> = if (m.size <= 200) m else (m.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(200) + m.entries.filter { it.value < 0 }.sortedBy { it.value }.take(120)).associate { it.key to it.value }

    // ---- What goes to the server, newest first, in at most about 550,000 letters
    private inline fun <reified T> size(x: T) = J.encodeToString(x).length + 1
    private inline fun <reified T> fit(l: List<T>, most: Int): List<T> { var n = 0; return l.takeWhile { n += size(it); n <= most } }
    private fun Item.light() = copy(count = null, tries = 0)
    private fun Item.slim() = copy(count = null, tries = 0, album = null, albumId = null, clip = null, params = null, color = null)
    private fun songs(l: List<Item>, most: Int): List<Item> { val full = l.map { it.light() }; return if (size(full) <= most) full else fit(l.map { it.slim() }, most) }
    /** Playlists in at most [most] letters. When they don't fit, short ones stay whole and the long ones share what is left, so none arrives empty. */
    private fun share(l: List<MyList>, most: Int): List<MyList> {
        if (size(l) <= most) return l; val slim = l.map { x -> x.copy(songs = x.songs.map { it.slim() }) }; val sizes = slim.map { size(it) }; var left = most; var rest = l.size; var each = 0
        for (n in sizes.sorted()) { each = left / rest; if (n > each) break; left -= n; rest-- }
        return slim.mapIndexed { k, x -> if (sizes[k] <= each) x else x.copy(songs = fit(x.songs, each - size(x.copy(songs = emptyList())))) }
    }
    /** What is remembered of what was heard, when it gets too much: the 120 songs played most, however long ago, and the newest ones. */
    fun worthKeeping(all: Map<String, Heard>): Map<String, Heard> = if (all.size <= 400) all else (all.entries.filter { it.value.n > 1 }.sortedByDescending { it.value.n }.take(120).map { it.key } + all.entries.sortedByDescending { it.value.last }.map { it.key }).asSequence().distinct().take(350).toHashSet().let { k -> all.filterKeys { it in k } }
    fun pack(raw: Map<String, String?>, m: Marks, room: Double = 1.0): String {
        val h = Here(raw); fun most(n: Int) = (n * room).toInt()
        // Likes and playlists share one room: who has few likes can have long playlists, and the other way round.
        val likes = h.liked.all.filter(::travels); val own = h.lists.all.map { l -> l.copy(songs = l.songs.filter(::travels).map { it.light() }) }.take(300)
        val lists = share(own, maxOf(most(120_000), most(320_000) - size(likes.map { it.light() }))); val liked = songs(likes, maxOf(most(200_000), most(320_000) - size(lists)))
        val played = heardIn(raw["heardSongs"]).values.filter { travels(it.s) && it.s.title.isNotEmpty() && (it.n > 0 || it.sec >= 30) }
        val best = (played.sortedByDescending { it.n }.take(120) + played.sortedByDescending { it.last }).distinctBy { it.s.key }.take(320).mapIndexed { k, x -> x.copy(s = x.s.slim().let { if (k < 60 || !it.isYt) it else it.copy(art = "") }) }
        // Songs they always leave early are never played long enough to be among those. Without them another phone would offer them again.
        val left = heardIn(raw["heardSongs"]).values.filter { it.n == 0 && it.sec < 30 && it.skip > 1 && travels(it.s) && it.s.title.isNotEmpty() }.sortedByDescending { it.last }.take(60).map { it.copy(s = Item(src = it.s.src, id = it.s.id, title = it.s.title, by = it.s.by, byId = it.s.byId)) }
        val courses = (tree(raw["coursesV1"]) as? JsonObject).orEmpty().entries.sortedByDescending { (_, p) -> number(p, "start") }; var room2 = most(45_000)
        val rest = Rest((fit(best, most(85_000)) + fit(left, most(10_000))).sortedByDescending { it.last }, thing<Map<String, Int>>(tree(raw["heardDays"])).orEmpty().entries.sortedByDescending { it.key }.take(370).associate { it.toPair() }, m.cleared,
            fit(h.blocked.all.asReversed().take(300), most(25_000)).asReversed(), part<String>(tree(raw["refusedSongs"])).all.takeLast(300), fit(h.videos.all, most(25_000)), part<String>(tree(raw["videoSeen"])).all.take(1000),
            JsonObject(courses.takeWhile { (_, p) -> room2 -= p.toString().length; room2 > 0 }.associate { it.toPair() }), h.exams.all.take(300), h.done.all.take(300),
            settings.mapNotNull { k -> raw[k]?.takeIf { it.length < 400 }?.let { k to it } }.toMap(), m.at - single.toSet(), (m.gone - newMarks).mapValues { (_, l) -> some(l, most(14_000)) })
        val old = J.encodeToString(Whole(person(raw["me"]), liked, lists, fit(h.kept.all, most(45_000)), if (raw["tongues"] == null) null else part<String>(tree(raw["tongues"])).all, rest))
        // The new part never takes room from the old one: it gets what is left, and what doesn't fit is the oldest.
        return old.dropLast(1) + ",\"plus\":" + J.encodeToString(plus(raw, h, m, minOf(room, (580_000.0 - old.length) / 170_000).coerceAtLeast(.02))) + "}"
    }
    private fun some(l: Map<String, Long>, most: Int): Map<String, Long> { var n = 0; return l.entries.sortedByDescending { it.value }.takeWhile { n += it.key.length + 16; n <= most }.associate { it.toPair() } }
    private fun few(m: Map<String, Float>, n: Int) = if (m.size <= n) m else m.entries.sortedByDescending { kotlin.math.abs(it.value) }.take(n).associate { it.toPair() }
    private fun plus(raw: Map<String, String?>, h: Here, m: Marks, room: Double): Plus {
        fun most(n: Int) = (n * room).toInt()
        val with = raw["notesKept"] == "on"
        // The song it stands at goes first, then what comes after it, then what was before.
        val queue = thing<Row>(tree(raw["lastQueue"]))?.let { q -> val now = q.queue.getOrNull(q.at)?.takeIf(::travels) ?: return@let null
            val next = fit((listOf(now) + q.queue.drop(q.at + 1).filter(::travels)).take(41).map { it.slim() }, most(12_000)); if (next.isEmpty()) return@let null
            val before = fit(q.queue.take(q.at).filter(::travels).takeLast(5).map { it.slim() }.asReversed(), most(12_000) - size(next)).asReversed(); Row(before + next, before.size, q.t) }
        return Plus(thing<WatchLog>(tree(raw["watched"]))?.let { it.copy(list = fit(it.list, most(38_000))) }, thing<Clip>(tree(raw["lastVideo"]))?.takeIf { it.id.isNotEmpty() }, queue,
            thing<Liked>(tree(raw["feedTaste"]))?.let { Liked(it.day, few(it.who, most(150)), few(it.what, most(200))) }, fit(h.searches.all.map { it.take(120) }, most(1500)),
            if (with) fit(h.notes.all.map { it.copy(sent = false) }, most(60_000)) else emptyList(),
            if (raw["tubeKept"] != "on") null else thing<Tube>(tree(raw["ytTaste"]))?.let { t -> Tube(t.at, fit(t.channels.take(300), most(16_000)), fit(t.songs.take(200), most(20_000))) },
            plain.mapNotNull { k -> raw[k]?.takeIf { it.length < 40 }?.let { k to it } }.toMap(), m.at.filterKeys { it in single }, (if (with) newMarks else newMarks - "n").mapNotNull { c -> m.gone[c]?.let { c to some(it, most(6000)) } }.toMap(), v = NOW)
    }
    fun sum(t: String): Long = (t.hashCode().toLong() shl 32) or (t.length.toLong() and 0xFFFFFFFFL)

    // ---- Joining
    private fun later(a: Long, b: Long) = if (kotlin.math.abs(b) > kotlin.math.abs(a) || a > 0 && b == -a) b else a
    private fun number(e: JsonElement?, k: String) = thing<Double>((e as? JsonObject)?.get(k)) ?: 0.0
    /** How far a course is: tries of the final test first, then answers given. */
    private fun far(p: JsonElement) = number(p, "attempt") * 1000 + ((p as? JsonObject)?.get("answers") as? JsonObject)?.values.orEmpty().sumOf { (it as? JsonArray)?.size ?: 0 }
    private fun <T> both(here: List<T>, there: List<T>, at: Map<String, Long>, dates: Boolean = true, key: (T) -> String): List<T> {
        val has = here.mapTo(HashSet(), key); val new = there.filter { has.add(key(it)) }
        fun stays(x: T) = (at[key(x)] ?: 0) <= 0
        if (new.isEmpty()) return here.filter(::stays); if (!dates) return new.filter(::stays) + here.filter(::stays)
        // What was added lately stands first, whichever phone it came from. Without [dates] the order here stays, after the new ones.
        val (dated, rest) = (here + new).filter(::stays).partition { (at[key(it)] ?: 0) < 0 }; return dated.sortedBy { at[key(it)] } + rest
    }
    /** [raw] and [mine] are this phone's, with [note] just done. [data] is the server's copy. */
    fun join(raw: Map<String, String?>, mine: Marks, data: JsonObject): Joined {
        val h = Here(raw); val more = data["more"] as? JsonObject; val out = LinkedHashMap<String, String?>()
        val plus = data["plus"] as? JsonObject
        val theirs = thing<Map<String, Map<String, Long>>>(more?.get("gone")).orEmpty() + thing<Map<String, Map<String, Long>>>(plus?.get("gone")).orEmpty(); val at = thing<Map<String, Long>>(more?.get("at")).orEmpty() + thing<Map<String, Long>>(plus?.get("at")).orEmpty()
        val gone = (mine.gone.keys + theirs.keys).associateWith { c -> val a = mine.gone[c].orEmpty(); val b = theirs[c].orEmpty(); short((a.keys + b.keys).associateWith { later(a[it] ?: 0, b[it] ?: 0) }) }
        fun of(c: String) = gone[c].orEmpty()

        both(h.liked.all, part<Item>(data["liked"]).all.filter { travels(it) && it.isSong }, of("l")) { it.key }.let { if (it != h.liked.all) out["likedSongs"] = J.encodeToString(it) }
        both(h.kept.all, part<Item>(data["kept"]).all.filter { it.id.isNotEmpty() }, of("k")) { it.id }.let { if (it != h.kept.all) out["keptMusic"] = J.encodeToString(it) }
        both(h.videos.all, part<Clip>(more?.get("videos")).all.filter { it.id.isNotEmpty() }, of("v")) { it.id }.let { if (it != h.videos.all) out["savedVideos"] = J.encodeToString(it) }
        both(h.blocked.all, part<String>(more?.get("blocked")).all, of("b")) { it }.let { if (it != h.blocked.all) out["blockedArtists"] = J.encodeToString(it) }
        both(h.exams.all, part<Int>(more?.get("exams")).all, of("e")) { "$it" }.let { if (it != h.exams.all) out["examFav"] = J.encodeToString(it) }
        both(h.done.all, part<Int>(more?.get("done")).all, of("d")) { "$it" }.let { if (it != h.done.all) out["done"] = J.encodeToString(it) }

        // Playlists: the order and the name of the newer one, the songs of both.
        val p = of("p"); val far = part<MyList>(data["myLists"]).all.filter { it.id.isNotEmpty() && it.name.isNotBlank() }.map { l -> l.copy(songs = l.songs.filter(::travels)) }; val byId = far.associateBy { it.id }
        fun live(l: MyList, s: Item) = (p[l.id + "|" + s.key] ?: 0) <= 0
        both(h.lists.all.distinctBy { it.id }, far, p, false) { it.id }.map { l ->
            val o = byId[l.id]?.takeIf { it !== l }; val newer = o != null && kotlin.math.abs(theirs["p"]?.get(l.id) ?: 0) > kotlin.math.abs(mine.gone["p"]?.get(l.id) ?: 0)
            val a = if (newer) o!! else l; val b = if (newer) l else o; val has = a.songs.mapTo(HashSet()) { it.key }
            a.copy(songs = a.songs.filter { live(l, it) } + b?.songs.orEmpty().filter { it.key !in has && live(l, it) })
        }.let { if (it != h.lists.all) out["myLists"] = J.encodeToString(it) }

        // What was heard. A history cleared on one phone is cleared on the other, up to that moment.
        val cleared = maxOf(mine.cleared, thing<Long>(more?.get("cleared")) ?: 0); fun stays(last: Long) = cleared == 0L || last > cleared * 1000
        val before = heardIn(raw["heardSongs"]); val heard = before.filterValues { stays(it.last) }.toMutableMap()
        val there = part<Heard>(more?.get("heard")).all.map { x -> if (x.s.isYt && x.s.art.isEmpty()) x.copy(s = x.s.copy(art = before[x.s.key]?.s?.art?.ifEmpty { null } ?: "https://i.ytimg.com/vi/${x.s.id}/mqdefault.jpg")) else x }
        for (x in there) if (travels(x.s) && x.s.title.isNotEmpty() && stays(x.last)) heard[x.s.key] = heard[x.s.key]?.let { it.copy(s = if (it.s.art.isEmpty()) it.s.copy(art = x.s.art) else it.s, n = maxOf(it.n, x.n), sec = maxOf(it.sec, x.sec), last = maxOf(it.last, x.last), full = maxOf(it.full, x.full), skip = maxOf(it.skip, x.skip)) } ?: x
        if (heard != before) out["heardSongs"] = J.encodeToString(worthKeeping(heard))
        val day = if (cleared == 0L) "" else java.time.Instant.ofEpochSecond(cleared).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        val days = thing<Map<String, Int>>(tree(raw["heardDays"])).orEmpty(); val all = days.filterKeys { it >= day }.toMutableMap()
        for ((d, n) in thing<Map<String, Int>>(more?.get("days")).orEmpty()) if (d > day) all[d] = maxOf(all[d] ?: 0, n)
        if (all != days) out["heardDays"] = J.encodeToString(all.toSortedMap().toMap())
        if (raw["playedSongs"] == null) { if (heard.isNotEmpty()) out["playedSongs"] = J.encodeToString(heard.values.filter { it.n > 0 || it.sec >= 30 }.sortedByDescending { it.last }.take(100).map { it.s }) }
        else if (cleared > mine.cleared) { val l = part<Item>(tree(raw["playedSongs"])).all; val stay = l.filter { it.key in heard }; if (stay != l) out["playedSongs"] = J.encodeToString(stay) }
        fun ids(k: String, name: String, take: (List<String>) -> List<String>) { val l = part<String>(tree(raw[k])).all; val n = take((l + part<String>(more?.get(name)).all).distinct()); if (n.size > l.size) out[k] = J.encodeToString(n) }
        ids("refusedSongs", "refused") { it.take(500) }; ids("videoSeen", "seen") { it.take(3000) }

        // Of every course the one that got further.
        val here = tree(raw["coursesV1"]) as? JsonObject ?: JsonObject(emptyMap()); val further = (more?.get("courses") as? JsonObject).orEmpty().filter { (k, c) -> c is JsonObject && here[k].let { it == null || far(c) > far(it) } }
        if (further.isNotEmpty()) out["coursesV1"] = JsonObject(here + further).toString()

        // Profile, languages and settings: the newer one. What this phone doesn't have yet is taken.
        fun newer(k: String) = raw[k] == null && (at[k] ?: 0) >= (mine.at[k] ?: 0) || (at[k] ?: 0) > (mine.at[k] ?: 0)
        if (newer("me")) thing<Person>(data["me"])?.let { m -> val now = thing<Person>(tree(raw["me"])); val new = m.copy(gender = now?.gender); if (new != now) out["me"] = J.encodeToString(new) }
        if (newer("tongues")) part<String>(data["tongues"]).let { t -> if (t.sure && t.all.isNotEmpty()) J.encodeToString(t.all).let { if (it != raw["tongues"]) out["tongues"] = it } }
        val set = (more?.get("set") as? JsonObject).orEmpty(); for (k in settings) if (newer(k)) (set[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.let { if (it != raw[k]) out[k] = it }
        // 1 is what "never compared" gets, see [note].
        val looked = if (plus == null) 0 else take(raw, h, plus, out, ::of, ::newer, { raw[it] != null && (mine.at[it] ?: 0) <= 1 }) { (at[it] ?: 0) > (mine.at[it] ?: 0) }

        val new = raw + out
        return Joined(out, seen(new, Here(new), mine).copy(gone = gone, cleared = cleared, at = (mine.at.keys + at.keys).associateWith { maxOf(mine.at[it] ?: 0, at[it] ?: 0) }.let { all ->
            // The YouTube list only counts as compared when it was in the copy: its time alone says nothing. A joined list is newer than both.
            if (looked > 0) all + ("ytTaste" to maxOf(2, all["ytTaste"] ?: 0) + looked - 1) else mine.at["ytTaste"].let { t -> if (t == null) all - "ytTaste" else all + ("ytTaste" to t) } }))
    }

    /** What is in "plus". [newer]: the server's value counts. [later]: it was even changed after the one here. */
    private fun take(raw: Map<String, String?>, h: Here, plus: JsonObject, out: MutableMap<String, String?>, of: (String) -> Map<String, Long>, newer: (String) -> Boolean, first: (String) -> Boolean, later: (String) -> Boolean): Int {
        var looked = 0
        val set = (plus["set"] as? JsonObject).orEmpty(); for (k in plain) if (newer(k)) (set[k] as? JsonPrimitive)?.takeIf { it.isString }?.content?.let { if (it != raw[k]) out[k] = it }
        val log = thing<WatchLog>(tree(raw["watched"])) ?: WatchLog(); thing<WatchLog>(plus["watched"])?.let { log.with(it) }?.let { if (it != log) out["watched"] = J.encodeToString(it) }
        both(h.searches.all, part<String>(plus["searches"]).all.filter { it.isNotBlank() }, of("q"), key = ::asked).take(10).let { if (it != h.searches.all) out["songSearches"] = J.encodeToString(it) }
        // A video that was finished on the other phone is not unfinished here any more.
        val video = thing<Clip>(plus["last"])?.takeIf { it.id.isNotEmpty() }
        if (video != null && newer("lastVideo")) J.encodeToString(video).let { if (it != raw["lastVideo"]) out["lastVideo"] = it } else if (video == null && raw["lastVideo"] != null && later("lastVideo")) out["lastVideo"] = null
        if (newer("lastQueue")) thing<Row>(plus["queue"])?.takeIf { it.at in it.queue.indices && it.queue.all { s -> travels(s) && s.isSong } }?.let { J.encodeToString(it) }?.let { if (it != raw["lastQueue"]) out["lastQueue"] = it }
        // What came from YouTube: only while they want it in the account. Taken out on the other phone, it goes here too; switched off there, it stays here.
        if ((if ("tubeKept" in out) out["tubeKept"] else raw["tubeKept"]) == "on") { val tube = thing<Tube>(plus["tube"])
            if (tube != null && (newer("ytTaste") || first("ytTaste"))) J.encodeToString(if (first("ytTaste")) both(thing<Tube>(tree(raw["ytTaste"])), tube) else tube).let { if (it != raw["ytTaste"]) out["ytTaste"] = it } else if (tube == null && raw["ytTaste"] != null && !first("ytTaste") && later("ytTaste")) out["ytTaste"] = null
            looked = if (tube != null && first("ytTaste") && out["ytTaste"].let { it != null && it != J.encodeToString(tube) }) 2 else if (tube != null || out.containsKey("ytTaste")) 1 else 0 }
        thing<Liked>(plus["taste"])?.let { b -> val a = thing<Liked>(tree(raw["feedTaste"])); val new = if (a == null) b else liked(a, b, later("feedTaste")); if (new != a && (new.who.isNotEmpty() || new.what.isNotEmpty())) out["feedTaste"] = J.encodeToString(new) }
        // Notes only while the person wants them in the account. A reminder that is over doesn't come up again on a new phone.
        if ((if ("notesKept" in out) out["notesKept"] else raw["notesKept"]) != "on" || !h.entries.sure && raw["entries"] != null) return looked
        val now = System.currentTimeMillis(); val there = part<Entry>(plus["notes"]).all.filter { !it.piku && it.title.isNotBlank() }.map { x -> if ((x.at ?: Long.MAX_VALUE) <= now) x.copy(sent = true) else x }
        both(h.entries.all, there, of("n")) { if (it.piku) "piku" else code(it) }.let { if (it != h.entries.all) out["entries"] = J.encodeToString(it) }
        return looked
    }
    /** A list that was brought in here before signing in, and the one in the account: every channel and song once, with the higher number. */
    private fun both(a: Tube?, b: Tube): Tube {
        if (a == null) return b; fun num(x: JsonArray) = (x.lastOrNull() as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
        fun mix(x: List<JsonArray>, y: List<JsonArray>, n: Int) = (x + y).filter { it.isNotEmpty() }.sortedByDescending(::num).distinctBy { it[0] }.take(n)
        return Tube(maxOf(a.at, b.at), mix(a.channels, b.channels, 300), mix(a.songs, b.songs, 200))
    }
    /** Both tastes, faded to the same day. What both know counts as in the newer one. */
    private fun liked(a: Liked, b: Liked, theirs: Boolean): Liked {
        val day = maxOf(a.day, b.day); fun old(m: Map<String, Float>, d: Long) = if (d == day) m else { val k = Math.pow(.97, (day - d).coerceAtMost(365).toDouble()).toFloat(); m.mapValues { it.value * k }.filterValues { kotlin.math.abs(it) >= .05f } }
        fun mix(x: Map<String, Float>, y: Map<String, Float>, n: Int) = few(if (theirs) old(x, a.day) + old(y, b.day) else old(y, b.day) + old(x, a.day), n)
        return Liked(day, mix(a.who, b.who, 150), mix(a.what, b.what, 200))
    }

    // ---- Coming back after signing out
    private fun fileOf(x: JsonElement) = (x as? JsonObject)?.takeIf { (it["src"] as? JsonPrimitive)?.content == "file" }?.let { (it["id"] as? JsonPrimitive)?.content }
    /** Songs from the phone's own files are never sent to the account, so its way of joining leaves them out. Here they are put back into the likes and playlists a guest made. */
    private fun ownSongs(guest: Map<String, String>, kept: Map<String, String>, out: MutableMap<String, String>) {
        fun list(t: String?) = tree(t) as? JsonArray
        fun missing(from: List<JsonElement>, there: List<JsonElement>) = there.mapNotNull(::fileOf).toSet().let { had -> from.filter { x -> fileOf(x)?.let { it !in had } == true } }
        list(guest["likedSongs"])?.let { g -> val now = list(out["likedSongs"]).orEmpty(); val add = missing(g, now); if (add.isNotEmpty()) out["likedSongs"] = JsonArray(add + now).toString() }
        val now = list(out["myLists"]) ?: return; val theirs = list(guest["myLists"])?.mapNotNull { it as? JsonObject }?.associateBy { it["id"] } ?: return; val mine = list(kept["myLists"]).orEmpty().mapNotNull { (it as? JsonObject)?.get("id") }.toSet(); var changed = false
        val new = now.map { x -> val o = x as? JsonObject ?: return@map x; val g = theirs[o["id"]]?.get("songs") as? JsonArray ?: return@map x; val has = (o["songs"] as? JsonArray).orEmpty(); val add = missing(g, has); if (add.isEmpty()) return@map x
            changed = true; JsonObject(o + ("songs" to if (o["id"] in mine) JsonArray(has + add) else g)) }
        if (changed) out["myLists"] = JsonArray(new).toString()
    }
    /** What was taken out of the watch history without an account says nothing about the history in the account. */
    fun fresh(watched: String): String = thing<WatchLog>(tree(watched))?.let { J.encodeToString(WatchLog(it.list)) } ?: watched
    /** [kept] was put away when the person signed out, [guest_] is what this phone got since then without an account. Lists are joined; for one single value the person's own stays. */
    fun back(kept: Map<String, String>, guest_: Map<String, String>, now: Long): Map<String, String> {
        val guest = guest_["watched"]?.let { guest_ + ("watched" to fresh(it)) } ?: guest_; val out = (guest + kept).toMutableMap(); val raw = names.associateWith { kept[it] }; val new = names.associateWith { guest[it] }
        val mine = note(raw, kept["accountMarks"]?.let { runCatching { J.decodeFromString<Marks>(it).ready() }.getOrNull() }, now)
        val j = join(raw, mine, J.parseToJsonElement(pack(new, note(new, null, now))) as JsonObject)
        j.changes.forEach { (k, v) -> if (v == null) out.remove(k) else out[k] = v }; out["accountMarks"] = J.encodeToString(j.marks)
        ownSongs(guest, kept, out)
        // These never leave the phone, so the account's way of joining doesn't know them.
        for (k in listOf("entries", "savedFiles", "ownFiles", "chats")) { val a = tree(kept[k]) as? JsonArray ?: continue; val b = tree(guest[k]) as? JsonArray ?: continue
            out[k] = JsonArray((a + b).distinctBy { x -> ((x as? JsonObject)?.get("song") as? JsonObject)?.let { "${it["src"]} ${it["id"]}" } ?: x }).toString() }
        val a = tree(kept["cycle"]) as? JsonObject; val b = tree(guest["cycle"]) as? JsonObject
        if (a != null && b != null) out["cycle"] = JsonObject(b + a + mapOf(
            "days" to JsonArray(((a["days"] as? JsonArray).orEmpty() + (b["days"] as? JsonArray).orEmpty()).distinct().sortedBy { it.toString() }),
            "notes" to JsonObject((b["notes"] as? JsonObject).orEmpty() + (a["notes"] as? JsonObject).orEmpty()))).toString()
        return out
    }
}
