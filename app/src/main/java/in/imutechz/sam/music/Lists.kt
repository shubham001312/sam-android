package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Keep
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.JsonArray
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.core.main
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.LocalDate

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@Serializable data class MyList(val id: String, val name: String, @kotlinx.serialization.EncodeDefault val songs: List<Item> = emptyList())
/** [n] plays of more than half a minute, [full] of them to the end, [skip] times left before half a minute. The last two are new in SAM 3.3 and only written when they are not zero. */
@Serializable data class Heard(val s: Item, val n: Int = 0, val sec: Int = 0, val last: Long = 0, val full: Int = 0, val skip: Int = 0)

/** The value behind a saved text, read once after each change: a song start alone asked for the same long lists five times on the screen's thread. */
internal class Known<T>(val key: String, val read: () -> T) { @Volatile private var had: Pair<String?, T>? = null; fun get(): T { val t = Store[key]; had?.let { if (it.first === t) return it.second }; return read().also { had = t to it } } }
/** The person's own music: liked songs, playlists, what they played and for how long. Same names and shapes in [Store] as SAM 2. Reading in a composable keeps it fresh. */
object Lists {
    var liked: List<Item> get() = likedNow.get(); set(v) = Store.put("likedSongs", v)
    var played: List<Item> get() = playedNow.get(); set(v) { turned(playedNow.get(), v); Store.put("playedSongs", v) }
    var mine: List<MyList> get() = mineNow.get(); set(v) = Store.put("myLists", v)
    /** Artists, albums and lists the person keeps in the library. */
    var kept: List<Item> get() = keptNow.get(); set(v) = Store.put("keptMusic", v)
    var heard: Map<String, Heard> get() = heardNow.get(); set(v) = Store.put("heardSongs", v)
    /** Seconds listened by day, "2026-12-25". */
    var days: Map<String, Int> get() = Store.json("heardDays", emptyMap()); set(v) = Store.put("heardDays", v)
    var blocked: List<String> get() = Store.json("blockedArtists", emptyList()); set(v) = Store.put("blockedArtists", v)

    private val likedNow = Known("likedSongs") { rows<Item>("likedSongs") }; private val playedNow = Known("playedSongs") { rows<Item>("playedSongs") }
    private val mineNow = Known("myLists") { rows<MyList>("myLists").distinctBy { it.id } }; private val keptNow = Known("keptMusic") { rows<Item>("keptMusic").distinctBy { it.id } }
    private val heardNow = Known("heardSongs") { Store.json("heardSongs", emptyMap<String, Heard>()) }

    /** One odd line must not cost the person the whole list: then every line is read alone and only the odd one is left out. */
    private inline fun <reified T> rows(key: String): List<T> { val t = Store[key] ?: return emptyList(); return runCatching { J.decodeFromString<List<T>>(t) }.getOrElse { (runCatching { J.parseToJsonElement(t) }.getOrNull() as? JsonArray).orEmpty().mapNotNull { runCatching { J.decodeFromJsonElement<T>(it) }.getOrNull() } } }
    fun isLiked(s: Item?) = s != null && liked.any { it.same(s) }
    fun like(s: Item) { val on = isLiked(s); liked = if (on) liked.filter { !it.same(s) } else listOf(s) + liked; Toast.say(if (on) "Removed from liked songs" else "Saved to liked songs") }
    fun make(name: String, songs: List<Item> = emptyList()): MyList { val l = MyList(System.currentTimeMillis().toString(36), name, songs); mine = listOf(l) + mine; return l }
    fun add(id: String, s: Item) { val l = mine.firstOrNull { it.id == id } ?: return; if (l.songs.any { it.same(s) }) return Toast.say("Already in ${l.name}"); mine = mine.map { if (it.id == id) it.copy(songs = it.songs + s) else it }; Store["listUsed"] = id; Toast.say("Added to ${l.name}") }
    /** Puts [s] into the playlist used last. Without one the person chooses. */
    fun again(s: Item) { val l = mine.firstOrNull { it.id == Store["listUsed"] }; if (l == null) addToList(s) else add(l.id, s) }
    fun drop(id: String, k: Int) { mine = mine.map { if (it.id == id) it.copy(songs = it.songs.filterIndexed { j, _ -> j != k }) else it } }
    fun rename(id: String, n: String) { mine = mine.map { if (it.id == id) it.copy(name = n) else it } }
    fun delete(id: String) { mine = mine.filter { it.id != id } }
    fun isKept(x: Item) = kept.any { it.id == x.id }
    /** Artists the person follows: the ones in their library. They travel with the account. */
    val follows: List<Item> get() = kept.filter { it.t == "artist" }
    fun keep(x: Item) { val on = isKept(x); kept = if (on) kept.filter { it.id != x.id } else listOf(x) + kept; Toast.say(if (x.t == "artist") (if (on) "You don’t follow ${x.title} any more" else "Following ${x.title}. New songs come to your home page.") else if (on) "Removed from your library" else "Saved to your library") }

    /** Most played first. SAM 2 used other keys, so the same song can be here twice: it counts as one. */
    fun seen(all: Map<String, Heard> = heard): List<Heard> = all.values.groupBy { it.s.key }.values.map { l -> l.reduce { a, b -> (if (a.last >= b.last) a else b).copy(n = a.n + b.n, sec = a.sec + b.sec, full = a.full + b.full, skip = a.skip + b.skip) } }.filter { it.n > 0 && it.s.title.isNotEmpty() }.sortedWith(compareByDescending<Heard> { it.n }.thenByDescending { it.sec })

    // ---- What is heard, in memory. The player writes it now and then.
    private var hot: MutableMap<String, Heard>? = null; private var hotDays: MutableMap<String, Int>? = null
    /** The saved texts [hot] and [hotDays] stand for. Others there: somebody else wrote (another account, history cleared), and they are read again. */
    private var from: String? = null; private var fromDays: String? = null
    private var changed = false; private var turn = 0; private var wrote = 0
    private fun songs(): MutableMap<String, Heard> { val t = Store["heardSongs"]; hot?.let { if (t === from) return it }; from = t; return heard.toMutableMap().also { hot = it } }
    private fun daysNow(): MutableMap<String, Int> { val t = Store["heardDays"]; hotDays?.let { if (t === fromDays) return it }; fromDays = t; return days.toMutableMap().also { hotDays = it } }

    /** The song that plays: since when, and how many seconds of it were heard. */
    private class Run(val s: Item, val at: Long) { var sec = 0; var full = false }
    private var run: Run? = null
    /** Five more seconds of [s]; [counts] when it now counts as one play. */
    fun listen(s: Item, sec: Int, counts: Boolean) {
        val r = run?.takeIf { it.s.key == s.key } ?: Run(s, 0).also { run = it }; if (counts && r.sec > 30) { r.sec = 30; r.full = false }   // the same song once more
        r.sec += sec; val long = if (s.d > 0) s.d else Player.length; val whole = !r.full && long > 0 && r.sec >= long * .85; if (whole) r.full = true
        val h = songs(); val was = h[s.key] ?: Heard(s); h[s.key] = was.copy(s = s, n = was.n + if (counts) 1 else 0, sec = was.sec + sec, last = System.currentTimeMillis(), full = was.full + if (whole) 1 else 0)
        val d = daysNow(); val k = LocalDate.now().toString(); d[k] = (d[k] ?: 0) + sec; changed = true
    }
    /** Another song begins. When the one before really sounded and was left within half a minute, that counts against it. */
    private fun turned(old: List<Item>, new: List<Item>) {
        val r = run; val s = new.firstOrNull() ?: return
        // A shorter list: a song that would not play was taken out, or the person cleaned the history.
        if (new.size < old.size) { if (r != null && new.none { it.key == r.s.key }) run = null; return }
        if (s.key == old.firstOrNull()?.key && s.key == r?.s?.key) return
        if (r != null && r.s.key != s.key && !r.full && r.sec < 30 && (r.sec > 0 || r.at > 0 && Player.soundFrom > r.at - 1500)) { val h = songs(); val was = h[r.s.key] ?: Heard(r.s); h[r.s.key] = was.copy(skip = was.skip + 1, last = System.currentTimeMillis()); changed = true }
        run = Run(s, android.os.SystemClock.elapsedRealtime())   // the player tells it about a second after the song began
    }
    private var writing: Job? = null
    /** When the history was cleared, in the phone's running time. */
    internal var clearedAt = 0L; private set
    /** Saves what was heard. The list can be long, so its text is made away from the screen's thread: who needs it saved waits for the [Job]. */
    fun writeHeard(): Job? {
        if (!changed) return writing; changed = false; val all = songs()
        if (all.size > 400) { val keep = Keep.worthKeeping(all).keys.toHashSet(); all.keys.retainAll(keep) }
        val h = all.toMap(); val d = daysNow().toMap(); val n = ++turn
        return main.launch {
            val (t, u) = withContext(Dispatchers.Default) { J.encodeToString(h) to J.encodeToString(d) }
            if (n < wrote) return@launch; wrote = n   // a newer one was faster, or the history was cleared
            if (Store["heardSongs"] === from) { from = t; Store["heardSongs"] = t } else changed = true
            if (Store["heardDays"] === fromDays) { fromDays = u; Store["heardDays"] = u } else changed = true
        }.also { writing = it }
    }
    fun forgetHistory() { clearedAt = android.os.SystemClock.elapsedRealtime(); hot = null; hotDays = null; run = null; changed = false; wrote = ++turn; for (k in listOf("playedSongs", "heardSongs", "heardDays", "songSearches", "musicHome", "dailyMix", "tileOpens", "tileArt")) Store[k] = null; tasteChanged() }
}
