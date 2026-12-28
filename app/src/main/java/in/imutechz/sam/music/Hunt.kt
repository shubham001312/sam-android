package `in`.imutechz.sam.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Section
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One search and what it has found so far. Every search has its own, so a slow answer never lands in the list of a newer one.
 * What stands on screen stays where it is: more is only added below. [run] and [more] can be stopped anywhere and called again.
 */
internal class Hunt(val q: String, val kind: String) {
    /** The artist or album the words name. Null when they mean a song: then the first song is the best match. */
    var top by mutableStateOf<Item?>(null); private set
    var songs by mutableStateOf<List<Item>>(emptyList()); private set
    /** How many of [songs] stand above the artists and albums. */
    var above by mutableStateOf(0); private set
    /** Artists, albums and playlists by the names of the kinds, or the one list that was asked for. */
    var rows by mutableStateOf<List<Section>>(emptyList()); private set
    /** Songs like the best match, when there is nothing more with these words. */
    var alike by mutableStateOf<List<Item>>(emptyList()); private set
    /** What is on the phone and fits. */
    var mine by mutableStateOf<List<Item>>(emptyList()); private set
    /** The first look is over. */
    var done by mutableStateOf(false); private set
    var end by mutableStateOf(true); private set
    /** The words as YouTube spells them, when the person typed a mistake. The order goes by these. */
    var said by mutableStateOf(q); private set
    /** The next songs did not come. */
    var stuck by mutableStateOf(false); private set
    /** It was looked for without internet: worth another look when it is back. */
    var alone = false; private set
    val none get() = songs.isEmpty() && rows.isEmpty()
    private var ticket: String? = null; private var tubeTicket: String? = null; private var tubeOn = true; private var dry = 0; private var pages = 0; private var weak = 0; private var card: Hit? = null; private var spare = false; private var named: Item? = null

    suspend fun run() {
        if (done) return; alone = !Net.online
        val saved = Saved.everything(); if (saved.isNotEmpty()) mine = calm { Rank.mine(q, saved) }
        try { if (kind == "all" || kind == "songs") find() else { rows = row(kind).let { if (it.items.isEmpty()) emptyList() else listOf(it) }; done = true } }
        catch (e: CancellationException) { throw e } catch (e: Exception) { `in`.imutechz.sam.core.Log.bad("Search failed", e); done = true }
    }
    private suspend fun <T> calm(work: () -> T): T = withContext(Dispatchers.Default) { work() }

    private suspend fun find() = coroutineScope {
        val ask = Rank.ask(q)
        // Everything starts at once and is shown from the top down.
        val best = async { Tunes.look("all", q) }; val first = async { Tunes.look("songs", ask) }
        // The label's own videos are asked for only when they are needed: fewer questions, and YouTube stays patient.
        suspend fun videos() = withTimeoutOrNull(4000) { Tunes.look("videos", if (Rank.wantsVideo(q)) q else ask) }
        val tube = async { Tunes.look("tube", Rank.forTube(q)) }
        if (kind == "all") { for (k in listOf("artists", "albums", "editors", "people")) async { Tunes.look(k, q) }; async { Tunes.free(q) } }
        if (songs.isEmpty()) {
            val a = first.await(); val b = withTimeoutOrNull(if (a == null) 8000 else 1500) { best.await() }
            // All of YouTube knows every upload, and what the person meant to type.
            val all = withTimeoutOrNull(if (a == null) 6000 else 1800) { tube.await() }; val c = if (Rank.wantsVideo(q)) videos() else null; val right = Rank.spelled(q, all?.fixed); val typo = !right.equals(q.trim(), true)
            if (typo) said = right
            val a2 = if (typo) withTimeoutOrNull(2500) { Tunes.look("songs", Rank.ask(right)) } else null
            card = b?.top
            if (a == null && b == null && c == null && all == null) { songs = Tunes.spare("songs", q).distinctBy { it.key }; spare = true }
            else songs = calm {
                val known = a2?.hits.orEmpty() + a?.hits.orEmpty() + b?.hits.orEmpty() + listOfNotNull(b?.top) + c?.hits.orEmpty(); val l = Rank.songs(right, known, card)
                // The catalogue has it: its own recordings stand first. If not, the best of both.
                if (l.firstOrNull()?.let { Rank.has(right, it) } == true) l else Rank.songs(right, known + all?.hits.orEmpty(), card)
            }
            named = Rank.top(right, b, b?.hits.orEmpty().map { it.x }.filter { it.t == "artist" }, songs); top = named
            ticket = (a2 ?: a)?.next; end = false
        }
        // At least twenty when there are that many: the next pages first, then all of YouTube. A singer's name brings only other people's copies.
        var tries = 0; while (songs.size < 20 && ticket != null && weak < 2 && tries++ < 3) if (!page()) break
        tries = 0; while (songs.size < 20 && !spare && named == null && tubeOn && tries++ < 3) if (!tubePage()) break
        if (above == 0) above = songs.size
        if (kind == "all") for (k in listOf("artists", "albums", "playlists", "free")) if (rows.none { it.title == k }) withTimeoutOrNull(if (k == "free") 5000 else 10_000) { row(k) }?.let { if (it.items.isNotEmpty()) rows = rows + it }
        done = true
    }
    /** The next page of songs. False when it did not come. */
    private suspend fun page(): Boolean {
        val t = ticket ?: return false; val p = Tunes.look("songs", said, t); if (p == null) { if (Net.online) ticket = null; return false }
        val had = songs; val l = calm { Rank.songs(said, p.hits, card, had) }
        ticket = p.next; pages++; if (l.size < 3) weak++; songs = had + l; return true
    }
    /** The next page of all of YouTube. It ends when four pages in a row had nothing that fits. */
    private suspend fun tubePage(): Boolean {
        val p = Tunes.look("tube", Rank.forTube(q), tubeTicket); if (p == null) { if (Net.online) tubeOn = false; return false }
        val had = songs; val l = calm { Rank.songs(said, p.hits, card, had, wide = true) }
        tubeTicket = p.next; dry = if (l.isEmpty()) dry + 1 else 0; if (p.next == null || dry >= 4) tubeOn = false; songs = had + l; return true
    }
    /** Called when the end of the list comes near. */
    suspend fun more() {
        if (!done || end) return; stuck = false; val had = songs.size
        while (songs.size < had + 6 && ticket != null && weak < 2 && pages < 12) if (!page()) break
        if (songs.size >= had + 6) return
        if (!Net.online) { stuck = true; return }
        if (ticket != null && weak < 2 && pages < 12) return
        // The music catalogue has no more: on with everything else on YouTube.
        while (songs.size < had + 6 && tubeOn && !spare) if (!tubePage()) break
        if (songs.size > had && tubeOn) return
        if (!Net.online) { stuck = true; return }
        songs.firstOrNull { it.isYt }?.let { s -> val l = Tunes.radioOf(s); val on = songs; alike = calm { val keys = on.mapTo(HashSet()) { it.key }; val names = on.mapTo(HashSet()) { Likes.nameOf(it) }; l.filter { it.key !in keys && names.add(Likes.nameOf(it)) && !Rank.odd(it) } } }
        end = true
    }

    private suspend fun row(kind: String): Section = Section(kind, when (kind) {
        "artists" -> Tunes.look("artists", said)?.let { f -> calm { Rank.artists(f.hits) } } ?: Tunes.spare("artists", q)
        "albums" -> Tunes.look("albums", said).let { f -> val best = songs; f?.let { calm { Rank.albums(said, it.hits, best) } } ?: Tunes.spare("albums", q) }
        "playlists" -> coroutineScope { listOf("editors", "people").map { async { Tunes.look(it, said)?.hits.orEmpty() } }.awaitAll().flatten().let { l -> if (l.isEmpty()) Tunes.spare("lists", q) else calm { Rank.lists(said, l) } } }
        "podcasts" -> Tunes.ask("podcasts", "q" to q).items
        // Next to other results only what fits the words; asked for by itself, everything.
        else -> if (this.kind == "all") Tunes.free(q).let { l -> calm { Rank.mine(q, l) } } else searchOpen(q)
    })

    companion object {
        // The last searches stay while SAM is open: opening an album and coming back shows the same list at the same place.
        private val had = object : LinkedHashMap<String, Hunt>(16, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Hunt>?) = size > 12 }
        fun of(q: String, kind: String) = had.getOrPut("$kind/$q") { Hunt(q, kind) }
        fun forget(h: Hunt) { had.remove("${h.kind}/${h.q}") }
    }
}
