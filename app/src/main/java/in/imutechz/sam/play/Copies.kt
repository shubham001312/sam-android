package `in`.imutechz.sam.play

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.music.Rank
import `in`.imutechz.sam.music.Tunes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.log10

/**
 * Some owners let their video play only on YouTube itself. Nearly always somebody put the same song up openly, and YouTube's player may play that one.
 * The song stays what it is in the queue, the likes and the history; only the video behind it is another, and SAM remembers which.
 */
internal object Copies {
    /** [level] 0: the same recording, 1: perhaps cut differently, 2: live or changed, 3: sung by somebody else. */
    class Copy(val x: Item, val level: Int)
    private const val KEPT = "openCopies"
    /** Songs without any copy that plays here. Only these are left out of lists; a tap on one in the search looks again. */
    const val SILENT = "silentSongs"
    private fun silent() = Store.json(SILENT, emptyList<String>())
    fun none(id: String) = Store.put(SILENT, (silent() - id + id).takeLast(200))
    private var from: String? = null; private var map = emptyMap<String, String>()
    @Synchronized private fun all(): Map<String, String> { val t = Store[KEPT]; if (t !== from) { map = runCatching { Store.json(KEPT, emptyMap<String, String>()) }.getOrDefault(emptyMap()); from = t }; return map }
    /** The open copy of the video [id], when one was needed and found. */
    fun known(id: String): String? = all()[id]
    /** The video that really plays for the video [id]. */
    fun of(id: String) = known(id) ?: id
    fun learn(id: String, copy: String) { val m = LinkedHashMap(all()); m.remove(id); m[id] = copy; if (id in silent()) Store.put(SILENT, silent() - id); while (m.size > 300) m.remove(m.keys.first()); Store.put(KEPT, m.toMap()) }
    fun forget(id: String) { if (known(id) != null) Store.put(KEPT, all() - id) }

    private val asked = ConcurrentHashMap<String, Boolean>()
    /** Does the owner let this video play outside YouTube? YouTube says so to anybody who wants to show it. Null when there was no clear answer. */
    suspend fun open(id: String): Boolean? = asked[id] ?: withContext(Dispatchers.IO) { withTimeoutOrNull(3000) { runCatching {
        Net.http.newCall(Request.Builder().url("https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=$id").build()).execute().use { r -> when (r.code) { 200 -> true; 401, 404 -> false; else -> null } } }.getOrNull() } }?.also { asked[id] = it }

    /** Copies of [bad] that may play here, the best first. Null when the search did not answer. */
    suspend fun find(bad: Item): List<Copy>? = coroutineScope {
        val who = bad.by.split(Clips.and)[0].takeIf { it != "YouTube" }.orEmpty(); val q = (Rank.short(bad.title) + " " + who).trim()
        val looks = listOf<suspend () -> List<Item>>({ Tunes.match(q) }, { hits("songs", q) }, { hits("videos", q) }, { hits("tube", q) }, { hits("tube", "$q lyrics") })
        val l = looks.map { a -> async { try { withTimeoutOrNull(5000) { a() } } catch (e: CancellationException) { throw e } catch (e: Exception) { null } ?: emptyList() } }.awaitAll().flatten(); if (l.isEmpty()) return@coroutineScope null
        val no = Store.json("refusedSongs", emptyList<String>()).toHashSet(); val out = ArrayList<Copy>()
        for (some in withContext(Dispatchers.Default) { rank(known(bad, l), l.filter { it.id !in no }) }.take(32).chunked(8)) { val may = some.map { async { open(it.x.id) } }.awaitAll(); some.filterIndexedTo(out) { k, _ -> may[k] != false }; if (out.size > 3) break }
        out.sortedBy { it.level }.take(8)
    }
    /** A song from a bare link has no singer and no length. The search found the blocked video too, and that says both. */
    internal fun known(bad: Item, l: List<Item>): Item { if (bad.by.isNotEmpty() && bad.by != "YouTube" && bad.d > 0) return bad; val me = l.filter { it.id == bad.id }; return bad.copy(by = bad.by.takeIf { it.isNotEmpty() && it != "YouTube" } ?: me.firstOrNull { it.by.isNotEmpty() }?.by.orEmpty(), d = if (bad.d > 0) bad.d else me.maxOfOrNull { it.d } ?: 0.0) }
    private suspend fun hits(kind: String, q: String) = Tunes.look(kind, q)?.let { f -> listOfNotNull(f.top?.x) + f.hits.map { it.x } }.orEmpty()
    /** The next song is looked at while this one still plays, so nobody waits for a blocked one. True when a copy will play instead. */
    suspend fun ahead(s: Item): Boolean { if (!s.isYt || s.id.length != 11 || known(s.id) != null || open(s.id) != false) return false; val x = find(s)?.firstOrNull() ?: return false; learn(s.id, x.x.id); return true }

    private val never = Regex("kara?oke|instrumental|ringtone|\\bbgm\\b|without vocals?|reaction|\\bstatus\\b|tutorial|lesson|\\bchords?\\b|\\bhours?\\b", RegexOption.IGNORE_CASE)
    /** Two songs in one, or one of them made new. */
    private val mixed = Regex("\\bx\\b|\\bmash-?\\s?up\\b|\\bmedley\\b|\\bmix\\b|\\bvs\\b", RegexOption.IGNORE_CASE)
    /** Words around a name that say nothing about the version. */
    private val plainWords = "official video audio music lyrics lyrical lyric full song hd hq 4k ost with by the feat ft original visualizer soundtrack version new".split(" ").mapTo(HashSet(), Rank::fold)
    private fun joined(t: String) = Rank.words(t).joinToString("") { Rank.fold(it) }
    /** Which of [l] is the song [bad], judged by its name, its singer and its length. */
    fun rank(bad: Item, l: List<Item>): List<Copy> {
        val whole = Rank.words(Rank.short(bad.title)).map(Rank::fold).filter { it.isNotEmpty() }; val name = whole.filter { w -> w.length > 1 && w.any { !it.isDigit() } }.ifEmpty { whole }; if (name.isEmpty()) return emptyList()
        val who = Rank.singers(bad.by).filter { it != Rank.fold("youtube") }; val plain = joined(Rank.short(bad.title)); val changed = Rank.odd(bad)
        return l.distinctBy { it.id }.mapNotNull { x ->
            if (!x.isSong || !x.isYt || x.live || x.id.length != 11 || x.id == bad.id || never.containsMatchIn(x.title) && !never.containsMatchIn(bad.title)) return@mapNotNull null
            val said = (Rank.words(x.title) + Rank.words(x.by)).mapTo(HashSet(), Rank::fold); if (!name.all { it in said }) return@mapNotNull null
            val far = if (bad.d > 0 && x.d > 0) abs(x.d - bad.d) else null; if (far != null && far > maxOf(60.0, bad.d * .5)) return@mapNotNull null
            val everything = joined(x.title) + "|" + joined(x.by); val sung = who.isEmpty() || who.any { it in everything }; val odd = !changed && (Rank.odd(x) || mixed.containsMatchIn(x.title) && !mixed.containsMatchIn(bad.title))
            // Every word nobody expected makes it less likely to be the same song.
            val strange = Rank.words(x.title).map(Rank::fold).count { w -> w.isNotEmpty() && w !in name && w !in plainWords && who.none { w in it } && !w.all(Char::isDigit) }
            val level = if (sung && !odd && (far == null || far <= 20)) 0 else if (sung && !odd) 1 else if (sung) 2 else if (!odd && Rank.bare(x.title) == plain) 3 else return@mapNotNull null
            Copy(x, level) to (far ?: 9.0) * .12 - .5 * log10(Rank.count(x.count) + 10) + strange * .35 - if (x.v == 0) 1.0 else 0.0
        }.sortedWith(compareBy({ it.first.level }, { it.second })).map { it.first }
    }
}
